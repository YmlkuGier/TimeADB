package com.ymlku;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;

public class TimerFragment extends Fragment {
    public TimerFragment() {
        super(R.layout.fragment_timer);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ViewCompat.setAccessibilityHeading(view.findViewById(R.id.route_name), true);

        int[][] demoTasks = {
                {R.string.task_network_title, R.string.task_network_subtitle,
                        R.string.task_date_december_08, R.string.task_time_2300,
                        R.string.command_type_root},
                {R.string.task_app_title, R.string.task_app_subtitle,
                        R.string.task_date_december_09, R.string.task_time_0800,
                        R.string.command_type_adb},
                {R.string.task_log_title, R.string.task_log_subtitle,
                        R.string.task_date_december_09, R.string.task_time_0930,
                        R.string.command_type_adb},
                {R.string.task_battery_title, R.string.task_battery_subtitle,
                        R.string.task_date_december_09, R.string.task_time_1200,
                        R.string.command_type_adb},
                {R.string.task_brightness_title, R.string.task_brightness_subtitle,
                        R.string.task_date_december_09, R.string.task_time_2030,
                        R.string.command_type_root},
                {R.string.task_service_title, R.string.task_service_subtitle,
                        R.string.task_date_december_10, R.string.task_time_0300,
                        R.string.command_type_root}
        };

        TextView summary = view.findViewById(R.id.task_summary);
        summary.setText(getString(R.string.timer_task_summary, demoTasks.length));

        GridLayout taskGrid = view.findViewById(R.id.task_grid);
        LayoutInflater inflater = getLayoutInflater();
        for (int[] task : demoTasks) {
            View card = inflater.inflate(R.layout.item_timer_task, taskGrid, false);
            ((TextView) card.findViewById(R.id.task_title)).setText(task[0]);
            ((TextView) card.findViewById(R.id.task_subtitle)).setText(task[1]);
            ((TextView) card.findViewById(R.id.task_date)).setText(task[2]);
            ((TextView) card.findViewById(R.id.task_time)).setText(task[3]);
            ((TextView) card.findViewById(R.id.task_command_type)).setText(task[4]);
            taskGrid.addView(card);
        }
    }
}
