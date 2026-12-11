package com.ymlku.scheduler;

import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.data.local.TimerTaskStore;
import com.ymlku.data.model.TimerTask;
import com.ymlku.receiver.TimerAlarmReceiver;
import com.ymlku.shell.TimerCommandType;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import java.time.ZoneId;

public final class TimerTaskScheduler {
    public static final String ACTION_EXECUTE = "com.ymlku.EXECUTE_TIMER_TASK";
    public static final String EXTRA_ID = "task_id";
    public static final String EXTRA_REVISION = "task_revision";
    private final Context context;
    private final AlarmManager alarmManager;
    private final TaskExecutionStore executions;

    public TimerTaskScheduler(Context context) {
        this.context = context.getApplicationContext();
        alarmManager = context.getSystemService(AlarmManager.class);
        executions = new TaskExecutionStore(context);
    }

    public boolean hasExactAlarmPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || alarmManager.canScheduleExactAlarms();
    }

    public static long triggerAt(TimerTask task) {
        return task.executionTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    public static boolean supports(TimerTask task) {
        return !task.id.startsWith("demo_") && TimerCommandType.supportsExecution(task.command);
    }

    public void schedule(TimerTask task) {
        schedule(task, false);
    }

    private void schedule(TimerTask task, boolean resetAlarms) {
        synchronized (TimerTaskStore.LOCK) {
            if (!executions.isCurrent(task)) {
                return;
            }
            if (!supports(task)) {
                cancel(task);
                return;
            }
            String status = executions.status(task);
            if (TaskExecutionStore.RUNNING.equals(status)
                    || TaskExecutionStore.SUCCESS.equals(status)
                    || TaskExecutionStore.FAILED.equals(status)
                    || TaskExecutionStore.MISSED.equals(status)) {
                cancel(task);
                return;
            }
            if (triggerAt(task) <= System.currentTimeMillis()) {
                if (!resetAlarms && TaskExecutionStore.WAITING.equals(status)
                        && operation(task, PendingIntent.FLAG_NO_CREATE) != null) {
                    return;
                }
                cancel(task);
                executions.set(task, TaskExecutionStore.MISSED, "执行时间已过，未补执行");
                return;
            }
            if (!hasExactAlarmPermission()) {
                cancel(task);
                executions.set(task, TaskExecutionStore.NEED_PERMISSION, "");
                return;
            }
            try {
                if (!executions.set(task, TaskExecutionStore.WAITING, "")) {
                    return;
                }
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                        triggerAt(task), operation(task, PendingIntent.FLAG_UPDATE_CURRENT));
            } catch (SecurityException exception) {
                executions.set(task, TaskExecutionStore.NEED_PERMISSION, "");
            }
        }
    }

    public void restore(boolean afterBoot) {
        synchronized (TimerTaskStore.LOCK) {
            for (TimerTask task : new TimerTaskStore(context).loadTasks()) {
                if ((afterBoot && TaskExecutionStore.RUNNING.equals(executions.status(task)))
                        || executions.wasInterrupted(task)) {
                    executions.set(task, TaskExecutionStore.FAILED, "执行被中断，命令结果未知；未自动重试");
                }
                schedule(task, afterBoot);
            }
        }
    }

    public void cancel(TimerTask task) {
        synchronized (TimerTaskStore.LOCK) {
            PendingIntent operation = operation(task, PendingIntent.FLAG_NO_CREATE);
            if (operation != null) {
                alarmManager.cancel(operation);
                operation.cancel();
            }
        }
    }

    private PendingIntent operation(TimerTask task, int flags) {
        Intent intent = new Intent(context, TimerAlarmReceiver.class)
                .setAction(ACTION_EXECUTE)
                .setData(new Uri.Builder().scheme("timeadb").authority("task")
                        .appendPath(task.id)
                        .appendQueryParameter("revision", TaskExecutionStore.revision(task)).build())
                .putExtra(EXTRA_ID, task.id)
                .putExtra(EXTRA_REVISION, TaskExecutionStore.revision(task));
        return PendingIntent.getBroadcast(context, 0, intent,
                flags | PendingIntent.FLAG_IMMUTABLE);
    }
}
