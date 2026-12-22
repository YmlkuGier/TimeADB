package com.ymlku.ui.countdown;

import com.ymlku.R;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.model.CountdownState;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.scheduler.CountdownTaskScheduler;
import com.ymlku.shell.TimerCommandType;

import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.GridLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class CountdownFragment extends Fragment {
    private static final String EXAMPLE_TASK_ID = "demo_countdown_0";
    private static final String DELETE_TASK_ID = "delete_task_id";
    private final Map<String, CountdownTask> displayedTasks = new HashMap<>();
    private final Handler countdownHandler = new Handler(Looper.getMainLooper());
    private final Runnable countdownTick = this::updateCountdowns;
    private String deleteTaskId;

    public CountdownFragment() {
        super(R.layout.fragment_countdown);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            deleteTaskId = savedInstanceState.getString(DELETE_TASK_ID);
        }
        ViewCompat.setAccessibilityHeading(view.findViewById(R.id.route_name), true);
        GridLayout taskGrid = view.findViewById(R.id.task_grid);
        taskGrid.addOnLayoutChangeListener((changedView, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> sizeTaskCards((GridLayout) changedView));

        view.findViewById(R.id.add_countdown_task).setOnClickListener(button -> {
            if (deleteTaskId != null) {
                clearDeleteMode();
                return;
            }
            if (getChildFragmentManager().findFragmentByTag(AddCountdownTaskDialog.TAG) == null) {
                new AddCountdownTaskDialog().show(getChildFragmentManager(), AddCountdownTaskDialog.TAG);
            }
        });
        getChildFragmentManager().setFragmentResultListener(AddCountdownTaskDialog.RESULT_KEY,
                getViewLifecycleOwner(), (key, result) -> {
                    renderTasks(view);
                    view.findViewById(R.id.countdown_task_scroll).scrollTo(0, 0);
                });
        getChildFragmentManager().setFragmentResultListener(AddCountdownTaskDialog.UPDATE_RESULT_KEY,
                getViewLifecycleOwner(), (key, result) -> renderTasks(view));
        renderTasks(view);
    }

    private void renderTasks(View view) {
        GridLayout taskGrid = view.findViewById(R.id.task_grid);
        taskGrid.removeAllViews();
        displayedTasks.clear();
        CountdownTaskStore store = new CountdownTaskStore(requireContext());
        List<CountdownTask> tasks = store.loadTasks();
        boolean exampleDeleted = store.loadDeletedExampleIds().contains(EXAMPLE_TASK_ID);
        CountdownTask example = new CountdownTask(EXAMPLE_TASK_ID,
                getString(R.string.task_network_title), getString(R.string.task_network_subtitle),
                "", 1800, "su -c 'svc wifi disable'");
        for (CountdownTask task : tasks) {
            if (EXAMPLE_TASK_ID.equals(task.id)) {
                example = task;
            } else {
                addCard(taskGrid, task);
            }
        }
        if (!exampleDeleted) {
            addCard(taskGrid, example);
        }
        updateCountdowns();
        updateDeleteStyles(view);
        sizeTaskCards(taskGrid);
        TextView summary = view.findViewById(R.id.task_summary);
        summary.setText(exampleDeleted
                ? getString(R.string.countdown_task_summary, taskGrid.getChildCount())
                : getString(R.string.countdown_task_summary_with_examples, taskGrid.getChildCount(), 1));
    }

    private void addCard(GridLayout grid, CountdownTask task) {
        View card = getLayoutInflater().inflate(R.layout.item_countdown_task, grid, false);
        card.setTag(task.id);
        ((TextView) card.findViewById(R.id.task_command_type))
                .setText(TimerCommandType.fromCommand(task.command).labelResId());
        ((TextView) card.findViewById(R.id.task_title)).setText(task.title);
        ((TextView) card.findViewById(R.id.task_subtitle)).setText(task.subtitle);
        displayedTasks.put(task.id, task);
        card.findViewById(R.id.delete_countdown_task)
                .setContentDescription(getString(R.string.delete_countdown_task, task.title));
        MaterialButton startPause = card.findViewById(R.id.countdown_start_pause);
        startPause.setOnClickListener(button -> {
            if (deleteTaskId != null) {
                clearDeleteMode();
                updateCountdowns();
                return;
            }
            CountdownState state = new CountdownTaskStore(requireContext()).loadState(task);
            CountdownTaskScheduler scheduler = new CountdownTaskScheduler(requireContext());
            if (state.isRunning()) {
                scheduler.pause(task);
            } else if (!scheduler.start(task)) {
                Toast.makeText(requireContext(), R.string.countdown_start_failed,
                        Toast.LENGTH_LONG).show();
            } else if (!scheduler.hasExactAlarmPermission()) {
                Toast.makeText(requireContext(), R.string.countdown_alarm_permission_help,
                        Toast.LENGTH_LONG).show();
            }
            updateCountdowns();
        });
        card.findViewById(R.id.countdown_reset).setOnClickListener(button -> {
            if (deleteTaskId != null) {
                clearDeleteMode();
                return;
            }
            new CountdownTaskScheduler(requireContext()).reset(task);
            updateCountdowns();
        });
        card.setOnLongClickListener(pressedCard -> {
            deleteTaskId = task.id;
            updateDeleteStyles(requireView());
            return true;
        });
        card.setOnClickListener(clickedCard -> {
            if (task.id.equals(deleteTaskId)) {
                if (new CountdownTaskStore(requireContext()).deleteTask(task.id)) {
                    deleteTaskId = null;
                    renderTasks(requireView());
                }
                return;
            }
            if (deleteTaskId != null) {
                clearDeleteMode();
                return;
            }
            if (getChildFragmentManager().findFragmentByTag(AddCountdownTaskDialog.TAG) == null) {
                AddCountdownTaskDialog.forTask(task)
                        .show(getChildFragmentManager(), AddCountdownTaskDialog.TAG);
            }
        });
        grid.addView(card);
    }

    private void updateCountdowns() {
        countdownHandler.removeCallbacks(countdownTick);
        View view = getView();
        if (view == null) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        CountdownTaskStore tasks = new CountdownTaskStore(requireContext());
        CountdownExecutionStore executions = new CountdownExecutionStore(requireContext());
        boolean running = false;
        long nextUpdateDelay = 1000;
        GridLayout grid = view.findViewById(R.id.task_grid);
        for (int cardIndex = 0; cardIndex < grid.getChildCount(); cardIndex++) {
            View card = grid.getChildAt(cardIndex);
            String taskId = (String) card.getTag();
            CountdownState state = tasks.loadState(Objects.requireNonNull(displayedTasks.get(taskId)));
            if (getViewLifecycleOwner().getLifecycle().getCurrentState()
                    .isAtLeast(Lifecycle.State.RESUMED)) {
                new CountdownTaskScheduler(requireContext()).dispatchIfDue(taskId);
            }
            TextView duration = card.findViewById(R.id.task_duration);
            String remaining = state.formattedRemaining(now);
            if (!remaining.contentEquals(duration.getText())) {
                duration.setText(remaining);
            }
            MaterialButton startPause = card.findViewById(R.id.countdown_start_pause);
            startPause.setChecked(state.isRunning());
            String executionStatus = executions.status(taskId);
            boolean executing = CountdownExecutionStore.RUNNING.equals(executionStatus);
            startPause.setEnabled(!executing);
            card.findViewById(R.id.countdown_reset).setEnabled(!executing);
            card.findViewById(R.id.countdown_execution_indicator).setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(requireContext(),
                            CountdownIndicator.colorResId(state, executionStatus))));
            updateStartPauseDescription(startPause);
            if (state.isRunning()) {
                running = true;
                long millisUntilNextSecond = state.remainingMillisAt(now) % 1000;
                nextUpdateDelay = Math.min(nextUpdateDelay,
                        millisUntilNextSecond == 0 ? 1000 : millisUntilNextSecond);
            }
            running |= executing || CountdownExecutionStore.WAITING.equals(executionStatus);
        }
        if (running && getViewLifecycleOwner().getLifecycle().getCurrentState()
                .isAtLeast(Lifecycle.State.STARTED)) {
            countdownHandler.postDelayed(countdownTick, nextUpdateDelay);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        countdownHandler.post(countdownTick);
    }

    @Override
    public void onResume() {
        super.onResume();
        new CountdownTaskScheduler(requireContext()).restore();
        updateCountdowns();
    }

    @Override
    public void onStop() {
        countdownHandler.removeCallbacks(countdownTick);
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        countdownHandler.removeCallbacks(countdownTick);
        displayedTasks.clear();
        super.onDestroyView();
    }

    private void updateDeleteStyles(View view) {
        GridLayout grid = view.findViewById(R.id.task_grid);
        for (int cardIndex = 0; cardIndex < grid.getChildCount(); cardIndex++) {
            MaterialCardView card = (MaterialCardView) grid.getChildAt(cardIndex);
            boolean deleting = card.getTag().equals(deleteTaskId);
            card.findViewById(R.id.task_content).setVisibility(deleting ? View.INVISIBLE : View.VISIBLE);
            View deleteLabel = card.findViewById(R.id.delete_countdown_task);
            deleteLabel.setVisibility(deleting ? View.VISIBLE : View.GONE);
            card.setCardBackgroundColor(ContextCompat.getColor(card.getContext(), deleting
                    ? R.color.timer_task_delete_background : R.color.timer_task_background));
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

    private void updateStartPauseDescription(MaterialButton button) {
        String description = getString(button.isChecked()
                ? R.string.countdown_pause : R.string.countdown_start);
        if (!description.contentEquals(button.getContentDescription())) {
            button.setContentDescription(description);
            button.setTooltipText(description);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(DELETE_TASK_ID, deleteTaskId);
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
}
