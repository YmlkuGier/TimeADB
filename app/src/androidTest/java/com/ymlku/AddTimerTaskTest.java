package com.ymlku;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.timepicker.MaterialTimePicker;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.function.Consumer;

@RunWith(AndroidJUnit4.class)
public class AddTimerTaskTest {
    @Before
    public void clearSavedTasks() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertTrue(context.getSharedPreferences(TimerTaskStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().clear().commit());
    }

    @After
    public void cleanUpSavedTasks() {
        clearSavedTasks();
    }

    @Test
    public void missingRequiredFieldsKeepFormOpenAndCancelDoesNotAddTask() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openForm(scenario);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();

                assertTrue(dialog.isShowing());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_title_layout))
                        .getError());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_date_layout))
                        .getError());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_time_layout))
                        .getError());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_command_layout))
                        .getError());

                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                Fragment timer = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.page_container);
                assertNull(timer.getChildFragmentManager()
                        .findFragmentByTag(AddTimerTaskDialog.TAG));
                assertEquals(0, new TimerTaskStore(activity).loadTasks().size());
            });
        }
    }

    @Test
    public void taskWithOptionalFieldsSurvivesDraftRecreationAndNavigation() {
        String title = "测试定时任务";
        String subtitle = "测试副标题";
        String notes = "第一行备注\n第二行备注";
        String command = "  adb shell echo first\nadb shell echo second\n";
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openForm(scenario);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText(title);
                ((TextView) dialog.findViewById(R.id.task_subtitle_input)).setText(subtitle);
                ((TextView) dialog.findViewById(R.id.task_notes_input)).setText(notes);
                ((TextView) dialog.findViewById(R.id.task_command_input)).setText(command);
            });
            selectDateAndTime(scenario);

            scenario.recreate();

            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                assertEquals(title, ((TextView) dialog.findViewById(R.id.task_title_input))
                        .getText().toString());
                assertEquals(notes, ((TextView) dialog.findViewById(R.id.task_notes_input))
                        .getText().toString());
                assertEquals(command, ((TextView) dialog.findViewById(R.id.task_command_input))
                        .getText().toString());
                assertFalse(((TextView) dialog.findViewById(R.id.task_date_input))
                        .getText().toString().isEmpty());
                assertFalse(((TextView) dialog.findViewById(R.id.task_time_input))
                        .getText().toString().isEmpty());
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                List<TimerTask> tasks = new TimerTaskStore(activity).loadTasks();
                assertEquals(1, tasks.size());
                assertEquals(title, tasks.get(0).title);
                assertEquals(subtitle, tasks.get(0).subtitle);
                assertEquals(notes, tasks.get(0).notes);
                assertEquals(command, tasks.get(0).command);
                activity.findViewById(R.id.navigation_countdown).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> activity.findViewById(R.id.navigation_timer)
                    .performClick());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.recreate();
            scenario.onActivity(activity -> {
                GridLayout taskGrid = activity.findViewById(R.id.task_grid);
                assertEquals(7, taskGrid.getChildCount());
                assertEquals(title, ((TextView) taskGrid.getChildAt(0)
                        .findViewById(R.id.task_title)).getText().toString());
            });
        }
    }

    @Test
    public void subtitleAndNotesMayBeEmpty() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openForm(scenario);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("无可选字段");
                ((TextView) dialog.findViewById(R.id.task_command_input)).setText("echo hello");
            });
            selectDateAndTime(scenario);
            withForm(scenario, form -> ((AlertDialog) form.requireDialog())
                    .getButton(AlertDialog.BUTTON_POSITIVE).performClick());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                List<TimerTask> tasks = new TimerTaskStore(activity).loadTasks();
                assertEquals(1, tasks.size());
                assertEquals("", tasks.get(0).subtitle);
                assertEquals("", tasks.get(0).notes);
            });
        }
    }

    private void openForm(ActivityScenario<MainActivity> scenario) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        scenario.onActivity(activity -> activity.findViewById(R.id.add_timer_task).performClick());
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private void selectDateAndTime(ActivityScenario<MainActivity> scenario) {
        withForm(scenario, form -> form.requireDialog().findViewById(R.id.task_date_input)
                .performClick());
        withForm(scenario, form -> {
            MaterialDatePicker<?> picker = (MaterialDatePicker<?>) form.getChildFragmentManager()
                    .findFragmentByTag(AddTimerTaskDialog.DATE_PICKER_TAG);
            picker.requireDialog().findViewById(com.google.android.material.R.id.confirm_button)
                    .performClick();
        });
        withForm(scenario, form -> form.requireDialog().findViewById(R.id.task_time_input)
                .performClick());
        withForm(scenario, form -> {
            MaterialTimePicker picker = (MaterialTimePicker) form.getChildFragmentManager()
                    .findFragmentByTag(AddTimerTaskDialog.TIME_PICKER_TAG);
            picker.requireDialog()
                    .findViewById(com.google.android.material.R.id.material_timepicker_ok_button)
                    .performClick();
        });
    }

    private void withForm(ActivityScenario<MainActivity> scenario,
            Consumer<AddTimerTaskDialog> action) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        scenario.onActivity(activity -> {
            Fragment timer = activity.getSupportFragmentManager()
                    .findFragmentById(R.id.page_container);
            timer.getChildFragmentManager().executePendingTransactions();
            AddTimerTaskDialog form = (AddTimerTaskDialog) timer.getChildFragmentManager()
                    .findFragmentByTag(AddTimerTaskDialog.TAG);
            assertNotNull(form);
            form.getChildFragmentManager().executePendingTransactions();
            action.accept(form);
        });
    }
}
