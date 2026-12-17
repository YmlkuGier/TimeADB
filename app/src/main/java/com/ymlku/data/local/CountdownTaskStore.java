package com.ymlku.data.local;

import com.ymlku.data.model.CountdownState;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.scheduler.CountdownTaskScheduler;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CountdownTaskStore {
    public static final String PREFERENCES_NAME = "countdown_tasks";
    private static final String TASKS = "tasks";
    private static final String DELETED_EXAMPLES = "deleted_examples";
    private static final String STATE_PREFIX = "state_";
    public static final Object LOCK = new Object();

    private final SharedPreferences preferences;
    private final Context context;

    public CountdownTaskStore(Context context) {
        this.context = context.getApplicationContext();
        preferences = this.context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    public List<CountdownTask> loadTasks() {
        List<CountdownTask> tasks = new ArrayList<>();
        JSONArray savedTasks;
        try {
            savedTasks = new JSONArray(preferences.getString(TASKS, "[]"));
        } catch (JSONException exception) {
            return tasks;
        }
        for (int index = savedTasks.length() - 1; index >= 0; index--) {
            try {
                JSONObject task = savedTasks.getJSONObject(index);
                tasks.add(new CountdownTask(task.getString("id"), task.getString("title"),
                        task.optString("subtitle"), task.optString("notes"),
                        task.getLong("duration_seconds"), task.getString("command")));
            } catch (JSONException | IllegalArgumentException ignored) {
            }
        }
        return tasks;
    }

    public CountdownTask findTask(String taskId) {
        for (CountdownTask task : loadTasks()) {
            if (task.id.equals(taskId)) {
                return task;
            }
        }
        return null;
    }

    public boolean addTask(CountdownTask task) {
        return saveTask(task, false);
    }

    public boolean updateTask(CountdownTask task) {
        synchronized (LOCK) {
            CountdownTask previous = null;
            for (CountdownTask saved : loadTasks()) {
                if (task.id.equals(saved.id)) {
                    previous = saved;
                    break;
                }
            }
            boolean saved = saveTask(task, true);
            if (saved && previous != null) {
                if (previous.durationSeconds != task.durationSeconds) {
                    new CountdownTaskScheduler(context).cancelAndInvalidate(task.id);
                    preferences.edit().remove(STATE_PREFIX + task.id).apply();
                } else if (!previous.command.equals(task.command)) {
                    new CountdownTaskScheduler(context).rescheduleAfterCommandChange(task);
                }
            }
            return saved;
        }
    }

    public CountdownState loadState(CountdownTask task) {
        synchronized (LOCK) {
            int bootCount = Settings.Global.getInt(context.getContentResolver(),
                    Settings.Global.BOOT_COUNT, 0);
            String savedState = preferences.getString(STATE_PREFIX + task.id, null);
            if (savedState != null) {
                try {
                    JSONObject json = new JSONObject(savedState);
                    CountdownState state = new CountdownState(json.getLong("duration_seconds"),
                            json.getLong("remaining_millis"), json.getLong("started_at_elapsed_millis"),
                            json.getInt("boot_count"));
                    CountdownState restored = state.restore(task.durationSeconds,
                            SystemClock.elapsedRealtime(), bootCount);
                    if (restored != state) {
                        saveState(task.id, restored);
                    }
                    return restored;
                } catch (JSONException | IllegalArgumentException ignored) {
                    preferences.edit().remove(STATE_PREFIX + task.id).apply();
                }
            }
            return CountdownState.initial(task.durationSeconds, bootCount);
        }
    }

    public void saveState(String taskId, CountdownState state) {
        synchronized (LOCK) {
            try {
                JSONObject savedState = new JSONObject()
                        .put("duration_seconds", state.durationSeconds)
                        .put("remaining_millis", state.remainingMillis)
                        .put("started_at_elapsed_millis", state.startedAtElapsedMillis)
                        .put("boot_count", state.bootCount);
                preferences.edit().putString(STATE_PREFIX + taskId, savedState.toString()).apply();
            } catch (JSONException exception) {
                throw new IllegalStateException("Unable to serialize countdown state", exception);
            }
        }
    }

    public Set<String> loadDeletedExampleIds() {
        synchronized (LOCK) {
            return new HashSet<>(preferences.getStringSet(DELETED_EXAMPLES, new HashSet<>()));
        }
    }

    public boolean deleteTask(String taskId) {
        synchronized (LOCK) {
            try {
                JSONArray savedTasks = new JSONArray(preferences.getString(TASKS, "[]"));
                JSONArray remainingTasks = new JSONArray();
                for (int index = 0; index < savedTasks.length(); index++) {
                    JSONObject task = savedTasks.optJSONObject(index);
                    if (task == null || !taskId.equals(task.optString("id"))) {
                        remainingTasks.put(savedTasks.get(index));
                    }
                }
                new CountdownTaskScheduler(context).cancelAndInvalidate(taskId);
                SharedPreferences.Editor editor = preferences.edit();
                if (taskId.startsWith("demo_countdown_")) {
                    Set<String> deletedExamples = loadDeletedExampleIds();
                    deletedExamples.add(taskId);
                    editor.putStringSet(DELETED_EXAMPLES, deletedExamples);
                }
                editor.remove(STATE_PREFIX + taskId)
                        .remove("execution_" + taskId)
                        .putString(TASKS, remainingTasks.toString()).apply();
                return true;
            } catch (JSONException exception) {
                return false;
            }
        }
    }

    private boolean saveTask(CountdownTask task, boolean update) {
        synchronized (LOCK) {
            try {
                JSONArray savedTasks = new JSONArray(preferences.getString(TASKS, "[]"));
                JSONObject savedTask = new JSONObject()
                        .put("id", task.id)
                        .put("title", task.title)
                        .put("subtitle", task.subtitle)
                        .put("notes", task.notes)
                        .put("duration_seconds", task.durationSeconds)
                        .put("command", task.command);
                int taskIndex = savedTasks.length();
                if (update) {
                    for (int index = 0; index < savedTasks.length(); index++) {
                        if (task.id.equals(savedTasks.getJSONObject(index).optString("id"))) {
                            taskIndex = index;
                            break;
                        }
                    }
                }
                savedTasks.put(taskIndex, savedTask);
                SharedPreferences.Editor editor = preferences.edit();
                String savedState = preferences.getString(STATE_PREFIX + task.id, null);
                if (savedState != null) {
                    try {
                        if (new JSONObject(savedState).getLong("duration_seconds") != task.durationSeconds) {
                            editor.remove(STATE_PREFIX + task.id);
                        }
                    } catch (JSONException ignored) {
                        editor.remove(STATE_PREFIX + task.id);
                    }
                }
                editor.putString(TASKS, savedTasks.toString()).apply();
                return true;
            } catch (JSONException exception) {
                return false;
            }
        }
    }
}
