package com.ymlku.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;

import com.ymlku.R;
import com.ymlku.data.model.CountdownRun;
import com.ymlku.data.model.CountdownState;
import com.ymlku.data.model.CountdownTask;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

public final class CountdownExecutionStore {
    private static final String PREFIX = "execution_";
    private static final String SESSION = UUID.randomUUID().toString();
    public static final String WAITING = "waiting";
    public static final String RUNNING = "running";
    public static final String SUCCESS = "success";
    public static final String FAILED = "failed";

    private final Context context;
    private final SharedPreferences preferences;

    public CountdownExecutionStore(Context context) {
        this.context = context.getApplicationContext();
        preferences = this.context.getSharedPreferences(CountdownTaskStore.PREFERENCES_NAME,
                Context.MODE_PRIVATE);
    }

    public int currentBootCount() {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
    }

    public boolean prepare(CountdownRun run) {
        synchronized (CountdownTaskStore.LOCK) {
            try {
                JSONObject json = new JSONObject()
                        .put("token", run.token).put("task_id", run.taskId)
                        .put("command", run.command).put("duration_seconds", run.durationSeconds)
                        .put("trigger_at_elapsed_millis", run.triggerAtElapsedMillis)
                        .put("boot_count", run.bootCount)
                        .put("status", WAITING).put("output", "").put("session", SESSION);
                return write(run.taskId, json);
            } catch (JSONException exception) {
                throw new IllegalStateException("Unable to serialize countdown run", exception);
            }
        }
    }

    public CountdownRun loadRun(String taskId) {
        synchronized (CountdownTaskStore.LOCK) {
            JSONObject json = record(taskId);
            if (json == null) {
                return null;
            }
            try {
                return new CountdownRun(json.getString("token"), taskId, json.getString("command"),
                        json.getLong("duration_seconds"), json.getLong("trigger_at_elapsed_millis"),
                        json.getInt("boot_count"));
            } catch (JSONException | IllegalArgumentException exception) {
                return null;
            }
        }
    }

    public String status(String taskId) {
        synchronized (CountdownTaskStore.LOCK) {
            JSONObject json = record(taskId);
            return json == null ? "" : json.optString("status");
        }
    }

    public String output(String taskId) {
        synchronized (CountdownTaskStore.LOCK) {
            JSONObject json = record(taskId);
            return json == null ? "" : json.optString("output");
        }
    }

    public boolean isDue(String taskId, String token) {
        synchronized (CountdownTaskStore.LOCK) {
            CountdownRun run = loadRun(taskId);
            CountdownTask task = new CountdownTaskStore(context).findTask(taskId);
            return run != null && run.token.equals(token) && task != null
                    && run.matches(task, currentBootCount()) && run.isDue(SystemClock.elapsedRealtime())
                    && WAITING.equals(status(taskId));
        }
    }

    public CountdownTask claim(String taskId, String token) {
        synchronized (CountdownTaskStore.LOCK) {
            if (!isDue(taskId, token)) {
                return null;
            }
            CountdownTaskStore tasks = new CountdownTaskStore(context);
            CountdownTask task = tasks.findTask(taskId);
            if (!transition(taskId, token, WAITING, RUNNING, "")) {
                return null;
            }
            if (task != null) {
                tasks.saveState(taskId, new CountdownState(task.durationSeconds, 0, -1, currentBootCount()));
            }
            return task;
        }
    }

    public boolean finish(String taskId, String token, boolean success, String output) {
        synchronized (CountdownTaskStore.LOCK) {
            CountdownRun run = loadRun(taskId);
            CountdownTask task = new CountdownTaskStore(context).findTask(taskId);
            return run != null && task != null && run.matches(task, currentBootCount())
                    && transition(taskId, token, RUNNING, success ? SUCCESS : FAILED, output);
        }
    }

    public boolean failWaiting(String taskId, String token, String output) {
        synchronized (CountdownTaskStore.LOCK) {
            return transition(taskId, token, WAITING, FAILED, output);
        }
    }

    public void recoverInterrupted(String taskId) {
        synchronized (CountdownTaskStore.LOCK) {
            JSONObject json = record(taskId);
            if (json != null && RUNNING.equals(json.optString("status"))
                    && !SESSION.equals(json.optString("session"))) {
                transition(taskId, json.optString("token"), RUNNING, FAILED,
                        "执行被中断，命令结果未知；未自动重试");
            }
        }
    }

    public void remove(String taskId) {
        synchronized (CountdownTaskStore.LOCK) {
            if (!preferences.edit().remove(PREFIX + taskId).commit()) {
                throw new IllegalStateException("Unable to remove countdown execution record");
            }
        }
    }

    public int activeTaskCount() {
        synchronized (CountdownTaskStore.LOCK) {
            int count = 0;
            int bootCount = currentBootCount();
            for (CountdownTask task : new CountdownTaskStore(context).loadTasks()) {
                CountdownRun run = loadRun(task.id);
                JSONObject record = record(task.id);
                if (run == null || !run.matches(task, bootCount) || record == null) {
                    continue;
                }
                String status = record.optString("status");
                if (WAITING.equals(status)
                        || (RUNNING.equals(status) && SESSION.equals(record.optString("session")))) {
                    count++;
                }
            }
            return count;
        }
    }

    public int label(String taskId) {
        switch (status(taskId)) {
            case WAITING: return R.string.countdown_execution_waiting;
            case RUNNING: return R.string.execution_running;
            case SUCCESS: return R.string.execution_success;
            default: return R.string.execution_failed;
        }
    }

    private boolean transition(String taskId, String token, String from, String to, String output) {
        JSONObject json = record(taskId);
        if (json == null || !token.equals(json.optString("token"))
                || !from.equals(json.optString("status"))) {
            return false;
        }
        try {
            json.put("status", to).put("output", output).put("session", SESSION);
            return write(taskId, json);
        } catch (JSONException exception) {
            throw new IllegalStateException("Unable to serialize countdown result", exception);
        }
    }

    private JSONObject record(String taskId) {
        try {
            String json = preferences.getString(PREFIX + taskId, null);
            return json == null ? null : new JSONObject(json);
        } catch (JSONException exception) {
            return null;
        }
    }

    private boolean write(String taskId, JSONObject record) {
        return preferences.edit().putString(PREFIX + taskId, record.toString()).commit();
    }
}
