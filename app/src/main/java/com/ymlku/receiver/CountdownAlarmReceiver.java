package com.ymlku.receiver;

import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.scheduler.CountdownTaskScheduler;
import com.ymlku.service.CountdownExecutionService;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class CountdownAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!CountdownTaskScheduler.ACTION_EXECUTE.equals(intent.getAction())) {
            return;
        }
        String taskId = intent.getStringExtra(CountdownTaskScheduler.EXTRA_ID);
        String token = intent.getStringExtra(CountdownTaskScheduler.EXTRA_TOKEN);
        if (taskId == null || token == null) {
            return;
        }
        for (CountdownTask task : new CountdownTaskStore(context).loadTasks()) {
            if (!task.id.equals(taskId)) {
                continue;
            }
            CountdownExecutionStore executions = new CountdownExecutionStore(context);
            if (!executions.isDue(task.id, token)) {
                return;
            }
            Intent service = new Intent(context, CountdownExecutionService.class)
                    .putExtra(CountdownTaskScheduler.EXTRA_ID, taskId)
                    .putExtra(CountdownTaskScheduler.EXTRA_TOKEN, token);
            try {
                context.startForegroundService(service);
            } catch (RuntimeException exception) {
                executions.failWaiting(task.id, token, "无法启动后台执行：" + exception.getMessage());
            }
            return;
        }
    }
}
