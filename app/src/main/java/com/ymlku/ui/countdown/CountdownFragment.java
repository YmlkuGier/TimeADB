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

import java.util.List;

public class CountdownFragment extends Fragment {
    public CountdownFragment() {
        super(R.layout.fragment_countdown);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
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
        renderTasks(view);
    }

    private void renderTasks(View view) {
        GridLayout taskGrid = view.findViewById(R.id.task_grid);
        taskGrid.removeAllViews();
        List<CountdownTask> tasks = new CountdownTaskStore(requireContext()).loadTasks();
        for (CountdownTask task : tasks) {
            View card = addCard(taskGrid, task.title, task.subtitle, task.formattedDuration(),
                    TimerCommandType.fromCommand(task.command).labelResId(), R.string.countdown_saved);
            card.setTag(task.id);
        }
        addCard(taskGrid, getString(R.string.task_network_title),
                getString(R.string.task_network_subtitle), getString(R.string.countdown_example_duration),
                R.string.command_type_root, R.string.execution_example);
        sizeTaskCards(taskGrid);
        TextView summary = view.findViewById(R.id.task_summary);
        int exampleCount = taskGrid.getChildCount() - tasks.size();
        summary.setText(exampleCount == 0
                ? getString(R.string.countdown_task_summary, tasks.size())
                : getString(R.string.countdown_task_summary_with_examples,
                        taskGrid.getChildCount(), exampleCount));
    }

    private View addCard(GridLayout grid, String title, String subtitle, String duration,
            int commandType, int status) {
        View card = getLayoutInflater().inflate(R.layout.item_countdown_task, grid, false);
        ((TextView) card.findViewById(R.id.task_command_type)).setText(commandType);
        ((TextView) card.findViewById(R.id.task_title)).setText(title);
        ((TextView) card.findViewById(R.id.task_subtitle)).setText(subtitle);
        ((TextView) card.findViewById(R.id.task_duration)).setText(duration);
        ((TextView) card.findViewById(R.id.task_execution_status)).setText(status);
        grid.addView(card);
        return card;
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
