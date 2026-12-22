package com.ymlku.ui.countdown;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.NumberPicker;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ymlku.R;
import com.ymlku.data.model.CountdownTask;

public class CountdownDurationPickerDialog extends DialogFragment {
    static final String RESULT_KEY = "countdown_duration_selected";
    static final String DURATION_SECONDS = "duration_seconds";

    static CountdownDurationPickerDialog forDuration(long durationSeconds) {
        CountdownDurationPickerDialog dialog = new CountdownDurationPickerDialog();
        Bundle arguments = new Bundle();
        arguments.putLong(DURATION_SECONDS, durationSeconds);
        dialog.setArguments(arguments);
        return dialog;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        FrameLayout container = new FrameLayout(requireContext());
        getLayoutInflater().inflate(R.layout.dialog_countdown_duration, container, true);
        Bundle arguments = getArguments();
        long duration = arguments == null ? 0 : arguments.getLong(DURATION_SECONDS);
        if (savedInstanceState != null) {
            duration = savedInstanceState.getLong(DURATION_SECONDS, duration);
        }
        View error = container.findViewById(R.id.task_duration_error);
        NumberPicker.OnValueChangeListener clearError = (picker, previous, current) ->
                error.setVisibility(View.GONE);
        configurePicker(container.findViewById(R.id.task_hours_picker),
                99, (int) (duration / 3600), false, clearError);
        configurePicker(container.findViewById(R.id.task_minutes_picker),
                59, (int) (duration / 60 % 60), true, clearError);
        configurePicker(container.findViewById(R.id.task_seconds_picker),
                59, (int) (duration % 60), true, clearError);
        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.countdown_duration)
                .setView(container)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, null)
                .create();
    }

    private void configurePicker(NumberPicker picker, int maximum, int value, boolean wrap,
            NumberPicker.OnValueChangeListener listener) {
        picker.setSaveFromParentEnabled(false);
        picker.setMinValue(0);
        picker.setMaxValue(maximum);
        picker.setWrapSelectorWheel(wrap);
        picker.setFormatter(number -> number < 10 ? "0" + number : Integer.toString(number));
        picker.setValue(value);
        picker.setOnValueChangedListener(listener);
    }

    private long selectedDuration(Dialog dialog) {
        NumberPicker hours = dialog.findViewById(R.id.task_hours_picker);
        NumberPicker minutes = dialog.findViewById(R.id.task_minutes_picker);
        NumberPicker seconds = dialog.findViewById(R.id.task_seconds_picker);
        return CountdownTask.durationSeconds(hours.getValue(), minutes.getValue(), seconds.getValue());
    }

    @Override
    public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) requireDialog();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            long duration = selectedDuration(dialog);
            dialog.findViewById(R.id.task_duration_error)
                    .setVisibility(duration == 0 ? View.VISIBLE : View.GONE);
            if (duration == 0) {
                return;
            }
            Bundle result = new Bundle();
            result.putLong(DURATION_SECONDS, duration);
            getParentFragmentManager().setFragmentResult(RESULT_KEY, result);
            dismiss();
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (getDialog() != null) {
            outState.putLong(DURATION_SECONDS, selectedDuration(requireDialog()));
        }
    }
}
