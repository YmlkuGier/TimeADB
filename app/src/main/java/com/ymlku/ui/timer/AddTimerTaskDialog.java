package com.ymlku.ui.timer;

import com.ymlku.R;
import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.data.model.TimerTask;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class AddTimerTaskDialog extends DialogFragment {
    static final String TAG = "add_timer_task";
    static final String RESULT_KEY = "timer_task_added";
    static final String UPDATE_RESULT_KEY = "timer_task_updated";
    static final String DATE_PICKER_TAG = "timer_task_date_picker";
    static final String TIME_PICKER_TAG = "timer_task_time_picker";
    private static final String SELECTED_DATE = "selected_date";
    private static final String SELECTED_TIME = "selected_time";
    private static final String EDIT_TASK = "edit_task";

    private View formView;
    private LocalDate selectedDate;
    private LocalTime selectedTime;
    private TimerTask editingTask;

    static AddTimerTaskDialog forTask(TimerTask task) {
        AddTimerTaskDialog dialog = new AddTimerTaskDialog();
        Bundle arguments = new Bundle();
        arguments.putBundle(EDIT_TASK, task.toBundle());
        dialog.setArguments(arguments);
        return dialog;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle arguments = getArguments();
        Bundle editTask = arguments == null ? null : arguments.getBundle(EDIT_TASK);
        if (editTask != null) {
            editingTask = TimerTask.fromBundle(editTask);
            selectedDate = editingTask.executionTime.toLocalDate();
            selectedTime = editingTask.executionTime.toLocalTime();
        }
        if (savedInstanceState != null) {
            String date = savedInstanceState.getString(SELECTED_DATE);
            String time = savedInstanceState.getString(SELECTED_TIME);
            selectedDate = date == null ? null : LocalDate.parse(date);
            selectedTime = time == null ? null : LocalTime.parse(time);
        }
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        FrameLayout formContainer = new FrameLayout(requireContext());
        formView = getLayoutInflater()
                .inflate(R.layout.dialog_add_timer_task, formContainer, false);
        formContainer.addView(formView);
        if (editingTask != null) {
            ((TextView) formView.findViewById(R.id.task_title_input)).setText(editingTask.title);
            ((TextView) formView.findViewById(R.id.task_subtitle_input)).setText(editingTask.subtitle);
            ((TextView) formView.findViewById(R.id.task_notes_input)).setText(editingTask.notes);
            ((TextView) formView.findViewById(R.id.task_command_input)).setText(editingTask.command);
            TaskExecutionStore executions = new TaskExecutionStore(requireContext());
            TextView output = formView.findViewById(R.id.task_execution_output);
            output.setText(getString(R.string.execution_result,
                    getString(executions.label(editingTask)), executions.output(editingTask)));
            output.setVisibility(View.VISIBLE);
        }
        formView.findViewById(R.id.task_date_input).setOnClickListener(view -> showDatePicker());
        formView.findViewById(R.id.task_time_input).setOnClickListener(view -> showTimePicker());
        ((TextInputLayout) formView.findViewById(R.id.task_date_layout))
                .setEndIconOnClickListener(view -> showDatePicker());
        ((TextInputLayout) formView.findViewById(R.id.task_time_layout))
                .setEndIconOnClickListener(view -> showTimePicker());
        updateDateAndTime();

        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editingTask == null ? R.string.add_timer_task : R.string.edit_timer_task)
                .setView(formContainer)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(editingTask == null ? R.string.add_task : R.string.save_task, null)
                .create();
    }

    @Override
    public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) requireDialog();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> submitTask());

        Fragment datePicker = getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG);
        if (datePicker instanceof MaterialDatePicker<?>) {
            attachDatePicker((MaterialDatePicker<?>) datePicker);
        }
        Fragment timePicker = getChildFragmentManager().findFragmentByTag(TIME_PICKER_TAG);
        if (timePicker instanceof MaterialTimePicker) {
            attachTimePicker((MaterialTimePicker) timePicker);
        }
    }

    private void showDatePicker() {
        if (getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG) != null) {
            return;
        }
        LocalDate initialDate = selectedDate == null
                ? LocalDateTime.now().plusHours(1).toLocalDate() : selectedDate;
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.task_execution_date)
                .setSelection(initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
                .build();
        attachDatePicker(picker);
        picker.show(getChildFragmentManager(), DATE_PICKER_TAG);
    }

    private void attachDatePicker(MaterialDatePicker<?> picker) {
        picker.clearOnPositiveButtonClickListeners();
        picker.addOnPositiveButtonClickListener(selection -> {
            selectedDate = Instant.ofEpochMilli((Long) selection)
                    .atZone(ZoneOffset.UTC).toLocalDate();
            updateDateAndTime();
            setError(R.id.task_date_layout, null);
        });
    }

    private void showTimePicker() {
        if (getChildFragmentManager().findFragmentByTag(TIME_PICKER_TAG) != null) {
            return;
        }
        LocalTime initialTime = selectedTime == null
                ? LocalTime.now().plusHours(1).withSecond(0).withNano(0) : selectedTime;
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTitleText(R.string.task_execution_time)
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(initialTime.getHour())
                .setMinute(initialTime.getMinute())
                .build();
        attachTimePicker(picker);
        picker.show(getChildFragmentManager(), TIME_PICKER_TAG);
    }

    private void attachTimePicker(MaterialTimePicker picker) {
        picker.clearOnPositiveButtonClickListeners();
        picker.addOnPositiveButtonClickListener(view -> {
            selectedTime = LocalTime.of(picker.getHour(), picker.getMinute());
            updateDateAndTime();
            setError(R.id.task_time_layout, null);
        });
    }

    private void updateDateAndTime() {
        if (selectedDate != null) {
            ((TextView) formView.findViewById(R.id.task_date_input)).setText(
                    selectedDate.format(DateTimeFormatter.ofPattern("yyyy/MM/dd",
                            Locale.getDefault())));
        }
        if (selectedTime != null) {
            ((TextView) formView.findViewById(R.id.task_time_input)).setText(
                    selectedTime.format(DateTimeFormatter.ofPattern("HH:mm",
                            Locale.getDefault())));
        }
    }

    private void submitTask() {
        String title = readText(R.id.task_title_input).trim();
        String command = readText(R.id.task_command_input);
        boolean valid = true;
        setError(R.id.task_title_layout, null);
        setError(R.id.task_date_layout, null);
        setError(R.id.task_time_layout, null);
        setError(R.id.task_command_layout, null);

        if (title.isEmpty()) {
            setError(R.id.task_title_layout, getString(R.string.task_title_required));
            valid = false;
        }
        if (selectedDate == null) {
            setError(R.id.task_date_layout, getString(R.string.task_date_required));
            valid = false;
        }
        if (selectedTime == null) {
            setError(R.id.task_time_layout, getString(R.string.task_time_required));
            valid = false;
        }
        if (command.trim().isEmpty()) {
            setError(R.id.task_command_layout, getString(R.string.task_command_required));
            valid = false;
        }
        if (selectedDate != null && selectedTime != null
                && !LocalDateTime.of(selectedDate, selectedTime).isAfter(LocalDateTime.now())
                && (editingTask == null || !LocalDateTime.of(selectedDate, selectedTime)
                        .equals(editingTask.executionTime))) {
            setError(R.id.task_time_layout, getString(R.string.task_time_must_be_future));
            valid = false;
        }
        if (!valid) {
            return;
        }

        String subtitle = readText(R.id.task_subtitle_input).trim();
        String notes = readText(R.id.task_notes_input).trim();
        LocalDateTime executionTime = LocalDateTime.of(selectedDate, selectedTime);
        TimerTask task = editingTask == null
                ? new TimerTask(title, subtitle, notes, executionTime, command)
                : new TimerTask(editingTask.id, title, subtitle, notes, executionTime, command);
        getParentFragmentManager().setFragmentResult(
                editingTask == null ? RESULT_KEY : UPDATE_RESULT_KEY, task.toBundle());
        dismiss();
    }

    private String readText(int inputId) {
        return ((TextView) formView.findViewById(inputId)).getText().toString();
    }

    private void setError(int layoutId, @Nullable String error) {
        ((TextInputLayout) formView.findViewById(layoutId)).setError(error);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selectedDate != null) {
            outState.putString(SELECTED_DATE, selectedDate.toString());
        }
        if (selectedTime != null) {
            outState.putString(SELECTED_TIME, selectedTime.toString());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        formView = null;
    }
}
