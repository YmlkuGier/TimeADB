package com.ymlku.service;

import com.ymlku.R;
import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.scheduler.CountdownTaskScheduler;
import com.ymlku.shell.RootShellClient;
import com.ymlku.shell.ShizukuShellClient;
import com.ymlku.shell.TimerCommandType;
import com.ymlku.ui.main.MainActivity;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CountdownExecutionService extends Service {
    private static final String CHANNEL = "countdown_execution";
    private final ExecutorService worker = Executors.newCachedThreadPool();
    private final Handler main = new Handler(Looper.getMainLooper());
    private int pendingTasks;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                getString(R.string.countdown_execution_channel), NotificationManager.IMPORTANCE_LOW));
        PendingIntent openApp = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_schedule)
                .setContentTitle(getString(R.string.countdown_execution_notification_title))
                .setContentText(getString(R.string.execution_notification_text))
                .setContentIntent(openApp)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(2, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE);
        } else {
            startForeground(2, notification);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        pendingTasks++;
        worker.execute(() -> {
            try {
                executeTask(intent);
            } finally {
                main.post(() -> {
                    pendingTasks--;
                    if (pendingTasks == 0) {
                        ActiveTaskNotifier.refresh(this);
                        stopForeground(STOP_FOREGROUND_REMOVE);
                        stopSelf();
                    }
                });
            }
        });
        return START_NOT_STICKY;
    }

    private void executeTask(Intent intent) {
        if (intent == null) {
            return;
        }
        String taskId = intent.getStringExtra(CountdownTaskScheduler.EXTRA_ID);
        String token = intent.getStringExtra(CountdownTaskScheduler.EXTRA_TOKEN);
        if (taskId == null || token == null) {
            return;
        }
        CountdownExecutionStore executions = new CountdownExecutionStore(this);
        CountdownTask task = executions.claim(taskId, token);
        if (task == null) {
            return;
        }
        TaskTriggerNotifier.showCountdown(this, task);
        try {
            Bundle result = TimerCommandType.fromCommand(task.command) == TimerCommandType.ROOT_SHELL
                    ? new RootShellClient().execute(task.command)
                    : new ShizukuShellClient().execute(this, task.command);
            int exitCode = result.getInt("exit_code", -1);
            executions.finish(task.id, token, exitCode == 0,
                    "退出码：" + exitCode + "\n" + result.getString("output", ""));
        } catch (Exception exception) {
            executions.finish(task.id, token, false, exception.toString());
        }
    }

    @Override
    public void onTimeout(int startId) {
        worker.shutdownNow();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
