package com.ymlku;

import android.app.Application;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.data.local.TimerTaskStore;
import com.ymlku.service.ActiveTaskNotifier;

public final class TimeAdbApplication extends Application {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refreshNotification = () -> ActiveTaskNotifier.refresh(this);
    private final SharedPreferences.OnSharedPreferenceChangeListener taskListener =
            (preferences, key) -> scheduleNotificationRefresh();

    @Override
    public void onCreate() {
        super.onCreate();
        for (String name : new String[]{TimerTaskStore.PREFERENCES_NAME,
                TaskExecutionStore.PREFERENCES_NAME, CountdownTaskStore.PREFERENCES_NAME}) {
            getSharedPreferences(name, MODE_PRIVATE)
                    .registerOnSharedPreferenceChangeListener(taskListener);
        }
        scheduleNotificationRefresh();
    }

    private void scheduleNotificationRefresh() {
        main.removeCallbacks(refreshNotification);
        main.postDelayed(refreshNotification, 300);
    }
}
