package com.ymlku.receiver;

import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.data.local.TimerTaskStore;
import com.ymlku.data.model.TimerTask;
import com.ymlku.scheduler.TimerTaskScheduler;
import com.ymlku.service.TimerExecutionService;
import com.ymlku.shell.AdbShellCommand;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class TimerAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!TimerTaskScheduler.ACTION_EXECUTE.equals(intent.getAction())) {
            return;
        }
        String taskId = intent.getStringExtra(TimerTaskScheduler.EXTRA_ID);
        String revision = intent.getStringExtra(TimerTaskScheduler.EXTRA_REVISION);
        if (taskId == null || revision == null) {
            return;
        }
        for (TimerTask task : new TimerTaskStore(context).loadTasks()) {
            if (task.id.equals(taskId) && TaskExecutionStore.revision(task).equals(revision)
                    && AdbShellCommand.supports(task)
                    && TimerTaskScheduler.triggerAt(task) <= System.currentTimeMillis()) {
                TaskExecutionStore executions = new TaskExecutionStore(context);
                if (!TaskExecutionStore.WAITING.equals(executions.status(task))) {
                    return;
                }
                Intent service = new Intent(context, TimerExecutionService.class)
                        .putExtra(TimerTaskScheduler.EXTRA_ID, taskId)
                        .putExtra(TimerTaskScheduler.EXTRA_REVISION, revision);
                try {
                    context.startForegroundService(service);
                } catch (RuntimeException exception) {
                    synchronized (TimerTaskStore.LOCK) {
                        if (TaskExecutionStore.WAITING.equals(executions.status(task))) {
                            executions.set(task, TaskExecutionStore.FAILED,
                                    "无法启动后台执行：" + exception.getMessage());
                        }
                    }
                }
                return;
            }
        }
    }
}
