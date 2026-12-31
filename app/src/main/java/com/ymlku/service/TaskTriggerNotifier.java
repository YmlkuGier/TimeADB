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
import android.util.Log;

import com.ymlku.R;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.data.model.TimerTask;
import com.ymlku.ui.main.MainActivity;

public final class TaskTriggerNotifier {
    private static final String CHANNEL = "task_triggers";

    private TaskTriggerNotifier() {
    }

    public static void showTimer(Context context, TimerTask task) {
        show(context, "timer_trigger_" + task.id, task.title,
                R.string.timer_trigger_notification_title);
    }

    public static void showCountdown(Context context, CountdownTask task) {
        show(context, "countdown_trigger_" + task.id, task.title,
                R.string.countdown_trigger_notification_title);
    }

    private static void show(Context context, String tag, String taskTitle, int titleResId) {
        try {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                    context.getString(R.string.task_trigger_channel), NotificationManager.IMPORTANCE_HIGH));
            if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) || !manager.areNotificationsEnabled()) {
                return;
            }
            PendingIntent openApp = PendingIntent.getActivity(context, 0,
                    new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            Notification notification = new Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_schedule)
                    .setContentTitle(context.getString(titleResId))
                    .setContentText(taskTitle)
                    .setStyle(new Notification.BigTextStyle().bigText(taskTitle))
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .setContentIntent(openApp)
                    .setAutoCancel(true)
                    .build();
            manager.notify(tag, 0, notification);
        } catch (RuntimeException exception) {
            Log.w("TimeADB", "Unable to show task trigger notification", exception);
        }
    }
}
