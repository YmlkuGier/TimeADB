package com.ymlku.scheduler;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;

import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.model.CountdownRun;
import com.ymlku.data.model.CountdownState;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.receiver.CountdownAlarmReceiver;
import com.ymlku.service.CountdownExecutionService;
import com.ymlku.shell.TimerCommandType;

public final class CountdownTaskScheduler {
    public static final String ACTION_EXECUTE = "com.ymlku.EXECUTE_COUNTDOWN_TASK";
    public static final String EXTRA_ID = "countdown_task_id";
    public static final String EXTRA_TOKEN = "countdown_token";
    private final Context context;
    private final AlarmManager alarms;
    private final CountdownTaskStore tasks;
    private final CountdownExecutionStore executions;

    public CountdownTaskScheduler(Context context) {
        this.context = context.getApplicationContext();
        alarms = this.context.getSystemService(AlarmManager.class);
        tasks = new CountdownTaskStore(this.context);
        executions = new CountdownExecutionStore(this.context);
    }

    public boolean hasExactAlarmPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms();
    }

    public boolean start(CountdownTask task) {
        synchronized (CountdownTaskStore.LOCK) {
            if (!TimerCommandType.supportsExecution(task.command)) {
                return false;
            }
            // Persist the built-in example only after an explicit start, so it can run in background.
            if (tasks.findTask(task.id) == null && !tasks.addTask(task)) {
                return false;
            }
            CountdownTask saved = tasks.findTask(task.id);
            if (saved == null || saved.durationSeconds != task.durationSeconds
                    || !saved.command.equals(task.command)) {
                return false;
            }
            CountdownState state = tasks.loadState(saved).start(SystemClock.elapsedRealtime());
            cancelAndInvalidate(task.id);
            return schedule(task, state);
        }
    }

    public void pause(CountdownTask task) {
        synchronized (CountdownTaskStore.LOCK) {
            CountdownState state = tasks.loadState(task).pause(SystemClock.elapsedRealtime());
            cancelAndInvalidate(task.id);
            tasks.saveState(task.id, state);
        }
    }

    public void reset(CountdownTask task) {
        synchronized (CountdownTaskStore.LOCK) {
            cancelAndInvalidate(task.id);
            tasks.saveState(task.id, tasks.loadState(task).reset());
        }
    }

    public void cancelAndInvalidate(String taskId) {
        synchronized (CountdownTaskStore.LOCK) {
            CountdownRun run = executions.loadRun(taskId);
            if (run != null) {
                cancelAlarm(run);
            }
            executions.remove(taskId);
        }
    }

    public void rescheduleAfterCommandChange(CountdownTask task) {
        synchronized (CountdownTaskStore.LOCK) {
            CountdownState state = tasks.loadState(task);
            cancelAndInvalidate(task.id);
            if (state.isRunning()) {
                schedule(task, state);
            }
        }
    }

    private boolean schedule(CountdownTask task, CountdownState state) {
        CountdownRun run = CountdownRun.create(task, state);
        tasks.saveState(task.id, state);
        if (!executions.prepare(run)) {
            tasks.saveState(task.id, state.pause(SystemClock.elapsedRealtime()));
            return false;
        }
        try {
            setAlarm(run);
            return true;
        } catch (RuntimeException exception) {
            tasks.saveState(task.id, state.pause(SystemClock.elapsedRealtime()));
            executions.failWaiting(task.id, run.token, exception.getMessage());
            return false;
        }
    }

    public void dispatchIfDue(String taskId) {
        synchronized (CountdownTaskStore.LOCK) {
            CountdownRun run = executions.loadRun(taskId);
            if (run == null || !executions.isDue(taskId, run.token)) {
                return;
            }
            try {
                context.startForegroundService(new Intent(context, CountdownExecutionService.class)
                        .putExtra(EXTRA_ID, taskId).putExtra(EXTRA_TOKEN, run.token));
            } catch (RuntimeException exception) {
                executions.failWaiting(taskId, run.token,
                        "无法启动后台执行：" + exception.getMessage());
            }
        }
    }

    public void restore() {
        synchronized (CountdownTaskStore.LOCK) {
            for (CountdownTask task : tasks.loadTasks()) {
                executions.recoverInterrupted(task.id);
                CountdownRun run = executions.loadRun(task.id);
                if (run == null || !CountdownExecutionStore.WAITING.equals(executions.status(task.id))) {
                    continue;
                }
                if (!run.matches(task, executions.currentBootCount())) {
                    cancelAndInvalidate(task.id);
                    tasks.loadState(task);
                    continue;
                }
                if (run.isDue(SystemClock.elapsedRealtime())) {
                    dispatchIfDue(task.id);
                } else {
                    try {
                        setAlarm(run);
                    } catch (RuntimeException exception) {
                        executions.failWaiting(task.id, run.token, "无法恢复倒计时闹钟：" + exception.getMessage());
                    }
                }
            }
        }
    }

    private void cancelAlarm(CountdownRun run) {
        PendingIntent operation = operation(run, PendingIntent.FLAG_NO_CREATE);
        if (operation != null) {
            alarms.cancel(operation);
            operation.cancel();
        }
    }

    private void setAlarm(CountdownRun run) {
        PendingIntent operation = operation(run, PendingIntent.FLAG_UPDATE_CURRENT);
        if (hasExactAlarmPermission()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        run.triggerAtElapsedMillis, operation);
                return;
            } catch (SecurityException ignored) {
                // Permission may be revoked between the check and registration.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                run.triggerAtElapsedMillis, operation);
    }

    private PendingIntent operation(CountdownRun run, int flags) {
        Intent intent = new Intent(context, CountdownAlarmReceiver.class).setAction(ACTION_EXECUTE)
                .setData(new Uri.Builder().scheme("timeadb").authority("countdown")
                        .appendPath(run.taskId).appendQueryParameter("token", run.token).build())
                .putExtra(EXTRA_ID, run.taskId).putExtra(EXTRA_TOKEN, run.token);
        return PendingIntent.getBroadcast(context, 0, intent, flags | PendingIntent.FLAG_IMMUTABLE);
    }
}
