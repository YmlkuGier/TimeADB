package com.ymlku.ui.countdown;

import com.ymlku.R;

import android.os.Bundle;
import android.view.View;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;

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

        View card = getLayoutInflater().inflate(R.layout.item_countdown_task, taskGrid, false);
        ((TextView) card.findViewById(R.id.task_command_type)).setText(R.string.command_type_root);
        ((TextView) card.findViewById(R.id.task_title)).setText(R.string.task_network_title);
        ((TextView) card.findViewById(R.id.task_subtitle)).setText(R.string.task_network_subtitle);
        ((TextView) card.findViewById(R.id.task_duration)).setText(R.string.countdown_example_duration);
        ((TextView) card.findViewById(R.id.task_execution_status)).setText(R.string.execution_example);
        taskGrid.addView(card);

        TextView summary = view.findViewById(R.id.task_summary);
        int exampleCount = taskGrid.getChildCount();
        summary.setText(exampleCount == 0
                ? getString(R.string.countdown_task_summary, 0)
                : getString(R.string.countdown_task_summary_with_examples,
                        exampleCount, exampleCount));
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
