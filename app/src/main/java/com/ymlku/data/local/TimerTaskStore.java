package com.ymlku.data.local;

import com.ymlku.data.model.TimerTask;
import com.ymlku.scheduler.TimerTaskScheduler;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class TimerTaskStore {
    public static final Object LOCK = new Object();
    public static final String PREFERENCES_NAME = "timer_tasks";
    private static final String TASKS = "tasks";
    private static final String DELETED_EXAMPLES = "deleted_examples";

    private final SharedPreferences preferences;
    private final Context context;

    public TimerTaskStore(Context context) {
        this.context = context.getApplicationContext();
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    public List<TimerTask> loadTasks() {
        synchronized (LOCK) {
            return readTasks();
        }
    }

    private List<TimerTask> readTasks() {
        List<TimerTask> tasks = new ArrayList<>();
        JSONArray savedTasks;
        try {
            savedTasks = new JSONArray(preferences.getString(TASKS, "[]"));
        } catch (JSONException exception) {
            return tasks;
        }

        boolean needsMigration = false;
        for (int taskIndex = 0; taskIndex < savedTasks.length(); taskIndex++) {
            try {
                tasks.add(TimerTask.fromJson(savedTasks.getJSONObject(taskIndex)));
                needsMigration |= !savedTasks.getJSONObject(taskIndex).has("id");
            } catch (JSONException | DateTimeParseException exception) {
                continue;
            }
        }
        if (needsMigration) {
            writeTasks(tasks);
        }
        return tasks;
    }

    public void addTask(TimerTask task) {
        synchronized (LOCK) {
            List<TimerTask> tasks = loadTasks();
            tasks.add(0, task);
            writeTasks(tasks);
            new TimerTaskScheduler(context).schedule(task);
        }
    }

    public void updateTask(TimerTask task) {
        synchronized (LOCK) {
            List<TimerTask> tasks = loadTasks();
            for (int taskIndex = 0; taskIndex < tasks.size(); taskIndex++) {
                if (tasks.get(taskIndex).id.equals(task.id)) {
                    if (!TaskExecutionStore.revision(tasks.get(taskIndex))
                            .equals(TaskExecutionStore.revision(task))) {
                        new TimerTaskScheduler(context).cancel(tasks.get(taskIndex));
                    }
                    tasks.set(taskIndex, task);
                    writeTasks(tasks);
                    new TimerTaskScheduler(context).schedule(task);
                    return;
                }
            }
            tasks.add(task);
            writeTasks(tasks);
            new TimerTaskScheduler(context).schedule(task);
        }
    }

    public Set<String> loadDeletedExampleIds() {
        synchronized (LOCK) {
            return new HashSet<>(preferences.getStringSet(DELETED_EXAMPLES, new HashSet<>()));
        }
    }

    public void deleteTask(String taskId) {
        synchronized (LOCK) {
            List<TimerTask> tasks = loadTasks();
            List<TimerTask> removedTasks = new ArrayList<>();
            for (TimerTask task : tasks) {
                if (task.id.equals(taskId)) {
                    removedTasks.add(task);
                }
            }
            tasks.removeAll(removedTasks);
            SharedPreferences.Editor editor = preferences.edit();
            if (taskId.startsWith("demo_")) {
                Set<String> deletedExamples = loadDeletedExampleIds();
                deletedExamples.add(taskId);
                editor.putStringSet(DELETED_EXAMPLES, deletedExamples);
            }
            writeTasks(tasks, editor);
            TimerTaskScheduler scheduler = new TimerTaskScheduler(context);
            for (TimerTask task : removedTasks) {
                scheduler.cancel(task);
            }
            new TaskExecutionStore(context).remove(taskId);
        }
    }

    private void writeTasks(List<TimerTask> tasks) {
        writeTasks(tasks, preferences.edit());
    }

    private void writeTasks(List<TimerTask> tasks, SharedPreferences.Editor editor) {
        JSONArray savedTasks = new JSONArray();
        for (TimerTask savedTask : tasks) {
            try {
                savedTasks.put(savedTask.toJson());
            } catch (JSONException exception) {
                throw new IllegalStateException("Unable to serialize timer task", exception);
            }
        }
        if (!editor.putString(TASKS, savedTasks.toString()).commit()) {
            throw new IllegalStateException("Unable to save timer tasks");
        }
    }
}
