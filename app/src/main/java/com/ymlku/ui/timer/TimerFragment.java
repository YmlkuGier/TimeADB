package com.ymlku.ui.timer;

import com.ymlku.R;
import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.data.local.TimerTaskStore;
import com.ymlku.data.model.TimerTask;
import com.ymlku.shell.TimerCommandType;

import android.os.Bundle;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TimerFragment extends Fragment {
    private static final String DELETE_TASK_ID = "delete_task_id";
    private String deleteTaskId;
    private SharedPreferences executionPreferences;
    private final SharedPreferences.OnSharedPreferenceChangeListener executionListener =
            (preferences, key) -> {
                View view = getView();
                if (view != null) {
                    renderTasks(view);
                }
            };

    public TimerFragment() {
        super(R.layout.fragment_timer);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            deleteTaskId = savedInstanceState.getString(DELETE_TASK_ID);
        }
        ViewCompat.setAccessibilityHeading(view.findViewById(R.id.route_name), true);
        executionPreferences = requireContext().getSharedPreferences(
                TaskExecutionStore.PREFERENCES_NAME, Context.MODE_PRIVATE);
        executionPreferences.registerOnSharedPreferenceChangeListener(executionListener);
        GridLayout taskGrid = view.findViewById(R.id.task_grid);
        taskGrid.addOnLayoutChangeListener((changedView, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> sizeTaskCards((GridLayout) changedView));
        view.findViewById(R.id.add_timer_task).setOnClickListener(button -> {
            if (deleteTaskId != null) {
                clearDeleteMode();
                return;
            }
            if (getChildFragmentManager().findFragmentByTag(AddTimerTaskDialog.TAG) == null) {
                new AddTimerTaskDialog().show(getChildFragmentManager(), AddTimerTaskDialog.TAG);
            }
        });
        getChildFragmentManager().setFragmentResultListener(AddTimerTaskDialog.RESULT_KEY,
                getViewLifecycleOwner(), (requestKey, result) -> {
                    new TimerTaskStore(requireContext()).addTask(TimerTask.fromBundle(result));
                    renderTasks(view);
                });
        getChildFragmentManager().setFragmentResultListener(AddTimerTaskDialog.UPDATE_RESULT_KEY,
                getViewLifecycleOwner(), (requestKey, result) -> {
                    new TimerTaskStore(requireContext()).updateTask(TimerTask.fromBundle(result));
                    renderTasks(view);
                });
        renderTasks(view);
    }

    private void renderTasks(View view) {

        int[][] demoTasks = {
                {R.string.task_network_title, R.string.task_network_subtitle,
                        R.string.task_date_december_08, R.string.task_time_2300},
                {R.string.task_app_title, R.string.task_app_subtitle,
                        R.string.task_date_december_09, R.string.task_time_0800},
                {R.string.task_log_title, R.string.task_log_subtitle,
                        R.string.task_date_december_09, R.string.task_time_0930},
                {R.string.task_battery_title, R.string.task_battery_subtitle,
                        R.string.task_date_december_09, R.string.task_time_1200},
                {R.string.task_brightness_title, R.string.task_brightness_subtitle,
                        R.string.task_date_december_09, R.string.task_time_2030},
                {R.string.task_service_title, R.string.task_service_subtitle,
                        R.string.task_date_december_10, R.string.task_time_0300}
        };
        String[] demoCommands = {
                "su -c 'svc wifi disable'",
                "adb shell am start -a android.settings.SETTINGS",
                "adb logcat -d",
                "adb shell dumpsys battery",
                "su -c 'settings put system screen_brightness 30'",
                "su -c 'dumpsys activity services'"
        };
        Map<String, TimerTask> examples = new LinkedHashMap<>();
        DateTimeFormatter demoDateFormat = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm",
                Locale.ROOT);
        for (int taskIndex = 0; taskIndex < demoTasks.length; taskIndex++) {
            int[] demo = demoTasks[taskIndex];
            String taskId = "demo_" + taskIndex;
            examples.put(taskId, new TimerTask(taskId, getString(demo[0]), getString(demo[1]), "",
                    LocalDateTime.parse(getString(demo[2]) + " " + getString(demo[3]),
                            demoDateFormat), demoCommands[taskIndex]));
        }

        GridLayout taskGrid = view.findViewById(R.id.task_grid);
        taskGrid.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        TimerTaskStore store = new TimerTaskStore(requireContext());
        List<TimerTask> savedTasks = store.loadTasks();
        for (String taskId : store.loadDeletedExampleIds()) {
            examples.remove(taskId);
        }
        List<TimerTask> displayedTasks = new ArrayList<>();
        for (TimerTask task : savedTasks) {
            if (examples.containsKey(task.id)) {
                examples.put(task.id, task);
            } else {
                displayedTasks.add(task);
            }
        }
        displayedTasks.addAll(examples.values());
        for (TimerTask task : displayedTasks) {
            View card = inflater.inflate(R.layout.item_timer_task, taskGrid, false);
            card.setTag(task.id);
            ((TextView) card.findViewById(R.id.task_title)).setText(task.title);
            ((TextView) card.findViewById(R.id.task_subtitle)).setText(task.subtitle);
            ((TextView) card.findViewById(R.id.task_date)).setText(task.executionTime.format(
                    DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.getDefault())));
            ((TextView) card.findViewById(R.id.task_time)).setText(task.executionTime.format(
                    DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())));
            ((TextView) card.findViewById(R.id.task_command_type))
                    .setText(TimerCommandType.fromCommand(task.command).labelResId());
            ((TextView) card.findViewById(R.id.task_execution_status))
                    .setText(new TaskExecutionStore(requireContext()).label(task));
            card.findViewById(R.id.delete_timer_task)
                    .setContentDescription(getString(R.string.delete_timer_task, task.title));
            card.setOnLongClickListener(pressedCard -> {
                deleteTaskId = task.id;
                updateDeleteStyles(view);
                return true;
            });
            card.setOnClickListener(clickedCard -> {
                if (task.id.equals(deleteTaskId)) {
                    store.deleteTask(task.id);
                    deleteTaskId = null;
                    renderTasks(view);
                    return;
                }
                if (deleteTaskId != null) {
                    clearDeleteMode();
                    return;
                }
                if (getChildFragmentManager().findFragmentByTag(AddTimerTaskDialog.TAG) == null) {
                    AddTimerTaskDialog.forTask(task)
                            .show(getChildFragmentManager(), AddTimerTaskDialog.TAG);
                }
            });
            taskGrid.addView(card);
        }
        updateDeleteStyles(view);
        sizeTaskCards(taskGrid);
        TextView summary = view.findViewById(R.id.task_summary);
        summary.setText(getString(R.string.timer_task_summary,
                displayedTasks.size(), examples.size()));
    }

    private void sizeTaskCards(GridLayout taskGrid) {
        int availableWidth = taskGrid.getWidth() - taskGrid.getPaddingLeft()
                - taskGrid.getPaddingRight();
        if (availableWidth <= 0 || taskGrid.getChildCount() == 0) {
            return;
        }
        GridLayout.LayoutParams firstParams =
                (GridLayout.LayoutParams) taskGrid.getChildAt(0).getLayoutParams();
        int cardWidth = (availableWidth - 2 * (firstParams.leftMargin + firstParams.rightMargin)) / 2;
        if (cardWidth <= 0) {
            return;
        }
        for (int cardIndex = 0; cardIndex < taskGrid.getChildCount(); cardIndex++) {
            View card = taskGrid.getChildAt(cardIndex);
            GridLayout.LayoutParams params = (GridLayout.LayoutParams) card.getLayoutParams();
            if (params.width != cardWidth) {
                params.width = cardWidth;
                card.setLayoutParams(params);
            }
        }
    }

    private void updateDeleteStyles(View view) {
        GridLayout grid = view.findViewById(R.id.task_grid);
        for (int cardIndex = 0; cardIndex < grid.getChildCount(); cardIndex++) {
            MaterialCardView card = (MaterialCardView) grid.getChildAt(cardIndex);
            boolean deleting = card.getTag().equals(deleteTaskId);
            card.findViewById(R.id.task_content).setVisibility(deleting ? View.INVISIBLE : View.VISIBLE);
            View deleteLabel = card.findViewById(R.id.delete_timer_task);
            deleteLabel.setVisibility(deleting ? View.VISIBLE : View.GONE);
            card.setCardBackgroundColor(MaterialColors.getColor(card, deleting
                    ? com.google.android.material.R.attr.colorErrorContainer
                    : com.google.android.material.R.attr.colorSurfaceVariant));
            card.setContentDescription(deleting ? deleteLabel.getContentDescription() : null);
        }
    }

    private void clearDeleteMode() {
        deleteTaskId = null;
        View view = getView();
        if (view != null) {
            updateDeleteStyles(view);
        }
    }

    public boolean dismissDeleteModeOutside(float screenX, float screenY) {
        View view = getView();
        if (deleteTaskId == null || view == null) {
            return false;
        }
        GridLayout grid = view.findViewById(R.id.task_grid);
        Rect bounds = new Rect();
        for (int cardIndex = 0; cardIndex < grid.getChildCount(); cardIndex++) {
            View card = grid.getChildAt(cardIndex);
            if (deleteTaskId.equals(card.getTag()) && card.getGlobalVisibleRect(bounds)
                    && bounds.contains((int) screenX, (int) screenY)) {
                return false;
            }
        }
        clearDeleteMode();
        return true;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(DELETE_TASK_ID, deleteTaskId);
    }

    @Override
    public void onResume() {
        super.onResume();
        View view = getView();
        if (view != null) {
            renderTasks(view);
        }
    }

    @Override
    public void onDestroyView() {
        executionPreferences.unregisterOnSharedPreferenceChangeListener(executionListener);
        executionPreferences = null;
        super.onDestroyView();
    }
}
