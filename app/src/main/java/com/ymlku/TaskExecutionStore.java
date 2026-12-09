package com.ymlku;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

final class TaskExecutionStore {
    static final String PREFERENCES_NAME = "timer_execution";
    private static final String SESSION = UUID.randomUUID().toString();

    static final String WAITING = "waiting";
    static final String NEED_PERMISSION = "need_permission";
    static final String RUNNING = "running";
    static final String SUCCESS = "success";
    static final String FAILED = "failed";
    static final String MISSED = "missed";

    private final SharedPreferences preferences;
    private final Context context;

    TaskExecutionStore(Context context) {
        this.context = context.getApplicationContext();
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    static String revision(TimerTask task) {
        return task.executionTime + "\n" + task.command;
    }

    String status(TimerTask task) {
        synchronized (TimerTaskStore.LOCK) {
            JSONObject record = record(task);
            return record == null ? "" : record.optString("status");
        }
    }

    String output(TimerTask task) {
        synchronized (TimerTaskStore.LOCK) {
            JSONObject record = record(task);
            return record == null ? "" : record.optString("output");
        }
    }

    private JSONObject record(TimerTask task) {
        try {
            JSONObject record = new JSONObject(preferences.getString(task.id, "{}"));
            return revision(task).equals(record.optString("revision")) ? record : null;
        } catch (JSONException exception) {
            return null;
        }
    }

    boolean set(TimerTask task, String status, String output) {
        synchronized (TimerTaskStore.LOCK) {
            if (!isCurrent(task)) {
                return false;
            }
            try {
                JSONObject record = new JSONObject()
                        .put("revision", revision(task))
                        .put("status", status)
                        .put("output", output)
                        .put("session", SESSION)
                        .put("updated_at", System.currentTimeMillis());
                return preferences.edit().putString(task.id, record.toString()).commit();
            } catch (JSONException exception) {
                throw new IllegalStateException(exception);
            }
        }
    }

    boolean claim(TimerTask task) {
        synchronized (TimerTaskStore.LOCK) {
            String status = status(task);
            if (!WAITING.equals(status)) {
                return false;
            }
            return set(task, RUNNING, "");
        }
    }

    boolean finish(TimerTask task, String status, String output) {
        synchronized (TimerTaskStore.LOCK) {
            return RUNNING.equals(status(task)) && set(task, status, output);
        }
    }

    boolean wasInterrupted(TimerTask task) {
        synchronized (TimerTaskStore.LOCK) {
            JSONObject record = record(task);
            return record != null && RUNNING.equals(record.optString("status"))
                    && !SESSION.equals(record.optString("session"));
        }
    }

    boolean isCurrent(TimerTask task) {
        for (TimerTask saved : new TimerTaskStore(context).loadTasks()) {
            if (saved.id.equals(task.id)) {
                return revision(saved).equals(revision(task));
            }
        }
        return false;
    }

    int label(TimerTask task) {
        if (task.id.startsWith("demo_")) {
            return R.string.execution_example;
        }
        if (!AdbShellCommand.supports(task)) {
            return R.string.execution_unsupported;
        }
        switch (status(task)) {
            case WAITING:
                return R.string.execution_waiting;
            case NEED_PERMISSION:
                return R.string.execution_need_permission;
            case RUNNING:
                return R.string.execution_running;
            case SUCCESS:
                return R.string.execution_success;
            case FAILED:
                return R.string.execution_failed;
            case MISSED:
                return R.string.execution_missed;
            default:
                return R.string.execution_unscheduled;
        }
    }
}
