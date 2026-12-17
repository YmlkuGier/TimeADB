package com.ymlku.receiver;

import com.ymlku.scheduler.TimerTaskScheduler;
import com.ymlku.scheduler.CountdownTaskScheduler;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TimerRestoreReceiver extends BroadcastReceiver {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                && !Intent.ACTION_TIME_CHANGED.equals(action)
                && !Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                && !AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)) {
            return;
        }
        PendingResult result = goAsync();
        WORKER.execute(() -> {
            try {
                new TimerTaskScheduler(context).restore(Intent.ACTION_BOOT_COMPLETED.equals(action));
                new CountdownTaskScheduler(context).restore();
            } finally {
                result.finish();
            }
        });
    }
}
