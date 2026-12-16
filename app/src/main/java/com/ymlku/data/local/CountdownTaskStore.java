package com.ymlku.data.local;

import com.ymlku.data.model.CountdownTask;

import android.content.Context;
import android.content.SharedPreferences;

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
    private static final Object LOCK = new Object();

    private final SharedPreferences preferences;

    public CountdownTaskStore(Context context) {
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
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

    public boolean addTask(CountdownTask task) {
        return saveTask(task, false);
    }

    public boolean updateTask(CountdownTask task) {
        return saveTask(task, true);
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
                SharedPreferences.Editor editor = preferences.edit();
                if (taskId.startsWith("demo_countdown_")) {
                    Set<String> deletedExamples = loadDeletedExampleIds();
                    deletedExamples.add(taskId);
                    editor.putStringSet(DELETED_EXAMPLES, deletedExamples);
                }
                editor.putString(TASKS, remainingTasks.toString()).apply();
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
                preferences.edit().putString(TASKS, savedTasks.toString()).apply();
                return true;
            } catch (JSONException exception) {
                return false;
            }
        }
    }
}
