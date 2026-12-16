package com.ymlku.ui.countdown;

import com.ymlku.R;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.shell.TimerCommandType;

import android.os.Bundle;
import android.view.View;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CountdownFragment extends Fragment {
    private static final String EXAMPLE_TASK_ID = "demo_countdown_0";
    private static final String START_BUTTON_TASK_IDS = "start_button_task_ids";
    private final Set<String> startButtonTaskIds = new HashSet<>();

    public CountdownFragment() {
        super(R.layout.fragment_countdown);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            ArrayList<String> savedTaskIds = savedInstanceState.getStringArrayList(START_BUTTON_TASK_IDS);
            if (savedTaskIds != null) {
                startButtonTaskIds.clear();
                startButtonTaskIds.addAll(savedTaskIds);
            }
        }
        ViewCompat.setAccessibilityHeading(view.findViewById(R.id.route_name), true);
        GridLayout taskGrid = view.findViewById(R.id.task_grid);
        taskGrid.addOnLayoutChangeListener((changedView, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> sizeTaskCards((GridLayout) changedView));

        view.findViewById(R.id.add_countdown_task).setOnClickListener(button -> {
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
        List<CountdownTask> tasks = new CountdownTaskStore(requireContext()).loadTasks();
        CountdownTask example = new CountdownTask(EXAMPLE_TASK_ID,
                getString(R.string.task_network_title), getString(R.string.task_network_subtitle),
                "", 1800, "su -c 'svc wifi disable'");
        for (CountdownTask task : tasks) {
            if (EXAMPLE_TASK_ID.equals(task.id)) {
                example = task;
            } else {
                addCard(taskGrid, task, R.string.countdown_saved);
            }
        }
        addCard(taskGrid, example, R.string.execution_example);
        sizeTaskCards(taskGrid);
        TextView summary = view.findViewById(R.id.task_summary);
        summary.setText(getString(R.string.countdown_task_summary_with_examples,
                taskGrid.getChildCount(), 1));
    }

    private void addCard(GridLayout grid, CountdownTask task, int status) {
        View card = getLayoutInflater().inflate(R.layout.item_countdown_task, grid, false);
        card.setTag(task.id);
        ((TextView) card.findViewById(R.id.task_command_type))
                .setText(TimerCommandType.fromCommand(task.command).labelResId());
        ((TextView) card.findViewById(R.id.task_title)).setText(task.title);
        ((TextView) card.findViewById(R.id.task_subtitle)).setText(task.subtitle);
        ((TextView) card.findViewById(R.id.task_duration)).setText(task.formattedDuration());
        ((TextView) card.findViewById(R.id.task_execution_status)).setText(status);
        MaterialButton startPause = card.findViewById(R.id.countdown_start_pause);
        startPause.setChecked(startButtonTaskIds.contains(task.id));
        updateStartPauseDescription(startPause);
        startPause.addOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                startButtonTaskIds.add(task.id);
            } else {
                startButtonTaskIds.remove(task.id);
            }
            updateStartPauseDescription(button);
        });
        card.setOnClickListener(clickedCard -> {
            if (getChildFragmentManager().findFragmentByTag(AddCountdownTaskDialog.TAG) == null) {
                AddCountdownTaskDialog.forTask(task)
                        .show(getChildFragmentManager(), AddCountdownTaskDialog.TAG);
            }
        });
        grid.addView(card);
    }

    private void updateStartPauseDescription(MaterialButton button) {
        String description = getString(button.isChecked()
                ? R.string.countdown_pause : R.string.countdown_start);
        button.setContentDescription(description);
        button.setTooltipText(description);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArrayList(START_BUTTON_TASK_IDS, new ArrayList<>(startButtonTaskIds));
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
