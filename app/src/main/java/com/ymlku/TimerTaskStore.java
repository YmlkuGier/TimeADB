package com.ymlku;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

final class TimerTaskStore {
    static final String PREFERENCES_NAME = "timer_tasks";
    private static final String TASKS = "tasks";

    private final SharedPreferences preferences;

    TimerTaskStore(Context context) {
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    List<TimerTask> loadTasks() {
        List<TimerTask> tasks = new ArrayList<>();
        JSONArray savedTasks;
        try {
            savedTasks = new JSONArray(preferences.getString(TASKS, "[]"));
        } catch (JSONException exception) {
            return tasks;
        }

        for (int taskIndex = 0; taskIndex < savedTasks.length(); taskIndex++) {
            try {
                tasks.add(TimerTask.fromJson(savedTasks.getJSONObject(taskIndex)));
            } catch (JSONException | DateTimeParseException exception) {
                continue;
            }
        }
        return tasks;
    }

    void addTask(TimerTask task) {
        List<TimerTask> tasks = loadTasks();
        tasks.add(0, task);
        JSONArray savedTasks = new JSONArray();
        for (TimerTask savedTask : tasks) {
            try {
                savedTasks.put(savedTask.toJson());
            } catch (JSONException exception) {
                throw new IllegalStateException("Unable to serialize timer task", exception);
            }
        }
        preferences.edit().putString(TASKS, savedTasks.toString()).apply();
    }
}
