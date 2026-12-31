package com.ymlku.service;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import com.ymlku.R;
import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.ui.main.MainActivity;

public final class ActiveTaskNotifier {
    private static final String CHANNEL = "active_tasks";
    private static final int NOTIFICATION_ID = 3;

    private ActiveTaskNotifier() {
    }

    public static void refresh(Context context) {
        try {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            int timers = new TaskExecutionStore(context).activeTaskCount();
            int countdowns = new CountdownExecutionStore(context).activeTaskCount();
            int total = timers + countdowns;
            if (total == 0 || !manager.areNotificationsEnabled()
                    || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED)) {
                manager.cancel(NOTIFICATION_ID);
                return;
            }
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                    context.getString(R.string.active_tasks_channel), NotificationManager.IMPORTANCE_LOW));
            String text = context.getString(R.string.active_tasks_notification_text, timers, countdowns);
            for (StatusBarNotification active : manager.getActiveNotifications()) {
                if (active.getId() == NOTIFICATION_ID && active.getTag() == null
                        && CHANNEL.equals(active.getNotification().getChannelId())
                        && active.getNotification().number == total
                        && text.equals(active.getNotification().extras.getString(Notification.EXTRA_TEXT))) {
                    return;
                }
            }
            PendingIntent openApp = PendingIntent.getActivity(context, NOTIFICATION_ID,
                    new Intent(context, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE);
            Notification notification = new Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_schedule)
                    .setContentTitle(context.getString(R.string.active_tasks_notification_title, total))
                    .setContentText(text)
                    .setContentIntent(openApp)
                    .setCategory(Notification.CATEGORY_STATUS)
                    .setNumber(total)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .build();
            manager.notify(NOTIFICATION_ID, notification);
        } catch (RuntimeException exception) {
            Log.w("TimeADB", "Unable to update active task notification", exception);
        }
    }
}
