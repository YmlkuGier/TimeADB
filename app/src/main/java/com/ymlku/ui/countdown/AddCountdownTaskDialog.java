package com.ymlku.ui.countdown;

import com.ymlku.R;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.model.CountdownTask;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Objects;

public class AddCountdownTaskDialog extends DialogFragment {
    static final String TAG = "add_countdown_task";
    static final String RESULT_KEY = "countdown_task_added";
    private static final String DURATION_SECONDS = "duration_seconds";

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        FrameLayout container = new FrameLayout(requireContext());
        getLayoutInflater().inflate(R.layout.dialog_add_countdown_task, container, true);
        long duration = savedInstanceState == null ? 0 : savedInstanceState.getLong(DURATION_SECONDS);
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
                .setTitle(R.string.add_countdown_task)
                .setView(container)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.add_task, null)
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
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (getDialog() != null) {
            outState.putLong(DURATION_SECONDS, selectedDuration(requireDialog()));
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) requireDialog();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> submitTask(dialog));
    }

    private void submitTask(AlertDialog dialog) {
        String title = readText(dialog, R.id.task_title_input).trim();
        String command = readText(dialog, R.id.task_command_input);
        TextInputLayout titleLayout = dialog.findViewById(R.id.task_title_layout);
        TextInputLayout commandLayout = dialog.findViewById(R.id.task_command_layout);
        Objects.requireNonNull(titleLayout).setError(title.isEmpty() ? getString(R.string.task_title_required) : null);
        Objects.requireNonNull(commandLayout).setError(command.trim().isEmpty()
                ? getString(R.string.task_command_required) : null);

        View durationError = dialog.findViewById(R.id.task_duration_error);
        long durationSeconds = selectedDuration(dialog);
        Objects.requireNonNull(durationError).setVisibility(durationSeconds == 0 ? View.VISIBLE : View.GONE);
        if (durationSeconds == 0 || title.isEmpty() || command.trim().isEmpty()) {
            return;
        }

        CountdownTask task = new CountdownTask(title, readText(dialog, R.id.task_subtitle_input),
                readText(dialog, R.id.task_notes_input), durationSeconds, command);
        if (!new CountdownTaskStore(requireContext()).addTask(task)) {
            Toast.makeText(requireContext(), R.string.countdown_save_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        getParentFragmentManager().setFragmentResult(RESULT_KEY, Bundle.EMPTY);
        dismiss();
    }

    private String readText(AlertDialog dialog, int inputId) {
        TextView input = dialog.findViewById(inputId);
        return Objects.requireNonNull(input).getText().toString();
    }
}
