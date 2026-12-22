package com.ymlku.ui.countdown;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.GridLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ymlku.R;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.model.CountdownRun;
import com.ymlku.data.model.CountdownState;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.scheduler.CountdownTaskScheduler;
import com.ymlku.ui.main.MainActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

@RunWith(AndroidJUnit4.class)
public class AddCountdownTaskTest {
    @Before
    @After
    public void clearCountdownTasks() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (CountdownTask task : new CountdownTaskStore(context).loadTasks()) {
            new CountdownTaskScheduler(context).cancelAndInvalidate(task.id);
        }
        assertTrue(context.getSharedPreferences(CountdownTaskStore.PREFERENCES_NAME,
                Context.MODE_PRIVATE).edit().clear().commit());
    }

    @Test
    public void invalidDurationKeepsDraftAndValidTaskSurvivesRecreation() {
        String command = "  echo first\necho second\n";
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> activity.findViewById(R.id.navigation_countdown).performClick());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> activity.findViewById(R.id.add_countdown_task).performClick());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("测试任务");
                ((TextView) dialog.findViewById(R.id.task_subtitle_input)).setText("副标题");
                ((TextView) dialog.findViewById(R.id.task_notes_input)).setText("备注");
                ((TextView) dialog.findViewById(R.id.task_command_input)).setText(command);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertTrue(dialog.isShowing());
                assertTrue(dialog.findViewById(R.id.task_duration_error).isShown());
                assertTrue(new CountdownTaskStore(activity).loadTasks().isEmpty());

                assertNull(currentForm(activity).getChildFragmentManager()
                        .findFragmentByTag(AddCountdownTaskDialog.DURATION_PICKER_TAG));
                assertNull(dialog.findViewById(R.id.task_hours_picker));
                AlertDialog picker = openDurationDialog(activity);
                NumberPicker hours = picker.findViewById(R.id.task_hours_picker);
                hours.setValue(100);
                assertEquals(99, hours.getValue());
                hours.setValue(25);
                ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).setValue(5);
                ((NumberPicker) picker.findViewById(R.id.task_seconds_picker)).setValue(9);
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                AlertDialog picker = currentDurationDialog(activity);
                assertEquals(25, ((NumberPicker) picker.findViewById(R.id.task_hours_picker)).getValue());
                assertEquals(5, ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).getValue());
                assertEquals(9, ((NumberPicker) picker.findViewById(R.id.task_seconds_picker)).getValue());
                assertEquals(activity.getString(R.string.countdown_duration_value, "00:00:00"),
                        text(dialog, R.id.task_duration_select));
                confirmDuration(picker);
                assertEquals(activity.getString(R.string.countdown_duration_value, "25:05:09"),
                        text(dialog, R.id.task_duration_select));
                assertEquals(View.GONE, dialog.findViewById(R.id.task_duration_error).getVisibility());
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertEquals(activity.getString(R.string.countdown_task_summary_with_examples, 2, 1),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                List<CountdownTask> tasks = new CountdownTaskStore(activity).loadTasks();
                assertEquals(1, tasks.size());
                CountdownTask task = tasks.get(0);
                assertEquals("测试任务", task.title);
                assertEquals("副标题", task.subtitle);
                assertEquals("备注", task.notes);
                assertEquals(90309L, task.durationSeconds);
                assertEquals(command, task.command);
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(2, grid.getChildCount());
                assertEquals(task.id, grid.getChildAt(0).getTag());
                assertEquals("25:05:09", ((TextView) grid.getChildAt(0)
                        .findViewById(R.id.task_duration)).getText().toString());
            });
        }
    }

    private AddCountdownTaskDialog currentForm(MainActivity activity) {
        Fragment page = activity.getSupportFragmentManager().findFragmentById(R.id.page_container);
        return (AddCountdownTaskDialog) page.getChildFragmentManager()
                .findFragmentByTag(AddCountdownTaskDialog.TAG);
    }

    private AlertDialog currentDialog(MainActivity activity) {
        return (AlertDialog) currentForm(activity).requireDialog();
    }

    private AlertDialog currentDurationDialog(MainActivity activity) {
        CountdownDurationPickerDialog picker = (CountdownDurationPickerDialog) currentForm(activity)
                .getChildFragmentManager()
                .findFragmentByTag(AddCountdownTaskDialog.DURATION_PICKER_TAG);
        return (AlertDialog) picker.requireDialog();
    }

    private AlertDialog openDurationDialog(MainActivity activity) {
        assertTrue(currentDialog(activity).findViewById(R.id.task_duration_select).performClick());
        currentForm(activity).getChildFragmentManager().executePendingTransactions();
        return currentDurationDialog(activity);
    }

    private void confirmDuration(AlertDialog picker) {
        picker.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
    }

    private void cancelDuration(AlertDialog picker) {
        picker.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
    }

    @Test
    public void editingTaskPreservesIdentityOrderAndDraftAcrossRecreation() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTask original = new CountdownTask("原任务", "原副标题", "原备注", 90309,
                "  adb shell echo original\n");
        CountdownTask other = new CountdownTask("其他任务", "", "", 60, "echo other");
        CountdownTaskStore store = new CountdownTaskStore(context);
        assertTrue(store.addTask(original));
        assertTrue(store.addTask(other));
        String command = "  echo edited\necho second\n";

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCard(scenario, 1);
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                assertEquals(activity.getString(R.string.save_task),
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
                assertEquals(original.title, text(dialog, R.id.task_title_input));
                assertEquals(original.subtitle, text(dialog, R.id.task_subtitle_input));
                assertEquals(original.notes, text(dialog, R.id.task_notes_input));
                assertEquals(original.command, text(dialog, R.id.task_command_input));
                assertEquals(activity.getString(R.string.countdown_duration_value, "25:05:09"),
                        text(dialog, R.id.task_duration_select));
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("修改任务");
                ((TextView) dialog.findViewById(R.id.task_subtitle_input)).setText("");
                ((TextView) dialog.findViewById(R.id.task_notes_input)).setText("修改备注");
                ((TextView) dialog.findViewById(R.id.task_command_input)).setText(command);
                AlertDialog picker = openDurationDialog(activity);
                assertEquals(25, ((NumberPicker) picker.findViewById(R.id.task_hours_picker)).getValue());
                assertEquals(5, ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).getValue());
                assertEquals(9, ((NumberPicker) picker.findViewById(R.id.task_seconds_picker)).getValue());
                ((NumberPicker) picker.findViewById(R.id.task_hours_picker)).setValue(99);
                confirmDuration(picker);
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                assertEquals("修改任务", text(dialog, R.id.task_title_input));
                assertEquals("", text(dialog, R.id.task_subtitle_input));
                assertEquals("修改备注", text(dialog, R.id.task_notes_input));
                assertEquals(command, text(dialog, R.id.task_command_input));
                assertEquals(activity.getString(R.string.countdown_duration_value, "99:05:09"),
                        text(dialog, R.id.task_duration_select));
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                List<CountdownTask> tasks = new CountdownTaskStore(activity).loadTasks();
                assertEquals(2, tasks.size());
                assertEquals(other.id, tasks.get(0).id);
                CountdownTask edited = tasks.get(1);
                assertEquals(original.id, edited.id);
                assertEquals("修改任务", edited.title);
                assertEquals("", edited.subtitle);
                assertEquals("修改备注", edited.notes);
                assertEquals(command, edited.command);
                assertEquals(356709L, edited.durationSeconds);
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(3, grid.getChildCount());
                assertEquals("修改任务", ((TextView) grid.getChildAt(1)
                        .findViewById(R.id.task_title)).getText().toString());
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> assertEquals("修改任务",
                    new CountdownTaskStore(activity).loadTasks().get(1).title));
        }
    }

    @Test
    public void invalidEditAndCancelKeepOriginalTask() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTask original = new CountdownTask("原任务", "", "", 60, "echo original");
        assertTrue(new CountdownTaskStore(context).addTask(original));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCard(scenario, 0);
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("");
                ((TextView) dialog.findViewById(R.id.task_command_input)).setText("");
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertTrue(dialog.isShowing());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_title_layout)).getError());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_command_layout)).getError());
                assertEquals(activity.getString(R.string.countdown_duration_value, "00:01:00"),
                        text(dialog, R.id.task_duration_select));
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
                CountdownTask saved = new CountdownTaskStore(activity).loadTasks().get(0);
                assertEquals(original.id, saved.id);
                assertEquals(original.title, saved.title);
                assertEquals(original.command, saved.command);
                assertEquals(original.durationSeconds, saved.durationSeconds);
            });
        }
    }

    @Test
    public void durationPickerCancelAndBackKeepDurationAndOneSecondCanBeConfirmed() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTask original = new CountdownTask("时长选择", "", "", 60, "echo original");
        CountdownTaskStore tasks = new CountdownTaskStore(context);
        assertTrue(tasks.addTask(original));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCard(scenario, 0);
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                AlertDialog picker = openDurationDialog(activity);
                ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).setValue(2);
                cancelDuration(picker);
                assertEquals(activity.getString(R.string.countdown_duration_value, "00:01:00"),
                        text(dialog, R.id.task_duration_select));
                currentForm(activity).getChildFragmentManager().executePendingTransactions();
                picker = openDurationDialog(activity);
                assertEquals(1, ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).getValue());
                ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).setValue(3);
                picker.cancel();
                currentForm(activity).getChildFragmentManager().executePendingTransactions();
                picker = openDurationDialog(activity);
                assertEquals(1, ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).getValue());
                ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).setValue(0);
                confirmDuration(picker);
                assertTrue(picker.isShowing());
                assertEquals(View.VISIBLE, picker.findViewById(R.id.task_duration_error).getVisibility());
                assertEquals(activity.getString(R.string.countdown_duration_value, "00:01:00"),
                        text(dialog, R.id.task_duration_select));
                assertEquals(original.durationSeconds, tasks.findTask(original.id).durationSeconds);
                ((NumberPicker) picker.findViewById(R.id.task_seconds_picker)).setValue(1);
                confirmDuration(picker);
                assertEquals(activity.getString(R.string.countdown_duration_value, "00:00:01"),
                        text(dialog, R.id.task_duration_select));
                assertEquals(View.GONE, dialog.findViewById(R.id.task_duration_error).getVisibility());
                assertEquals(original.durationSeconds, tasks.loadTasks().get(0).durationSeconds);
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
                assertEquals(original.durationSeconds, tasks.loadTasks().get(0).durationSeconds);
            });
        }
    }

    @Test
    public void existingHoursAndSecondsArePreservedWhenPickerIsCancelled() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore tasks = new CountdownTaskStore(context);
        for (long duration : new long[] {359999, 61}) {
            CountdownTask original = new CountdownTask("旧时长任务", "", "", duration, "echo original");
            assertTrue(tasks.addTask(original));
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                openCard(scenario, 0);
                scenario.onActivity(activity -> {
                    AlertDialog dialog = currentDialog(activity);
                    assertEquals(activity.getString(R.string.countdown_duration_value,
                            original.formattedDuration()), text(dialog, R.id.task_duration_select));
                    AlertDialog picker = openDurationDialog(activity);
                    assertEquals((int) (duration / 3600),
                            ((NumberPicker) picker.findViewById(R.id.task_hours_picker)).getValue());
                    assertEquals((int) (duration / 60 % 60),
                            ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).getValue());
                    assertEquals((int) (duration % 60),
                            ((NumberPicker) picker.findViewById(R.id.task_seconds_picker)).getValue());
                    cancelDuration(picker);
                    assertEquals(activity.getString(R.string.countdown_duration_value,
                            original.formattedDuration()), text(dialog, R.id.task_duration_select));
                    ((TextView) dialog.findViewById(R.id.task_title_input)).setText("仅修改标题");
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                    assertEquals(duration, tasks.findTask(original.id).durationSeconds);
                });
            }
        }
    }

    @Test
    public void editingExampleReplacesItsCardAndSurvivesRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCard(scenario, 0);
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                assertEquals("su -c 'svc wifi disable'", text(dialog, R.id.task_command_input));
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("修改示例");
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(1, grid.getChildCount());
                assertEquals("修改示例", ((TextView) grid.getChildAt(0)
                        .findViewById(R.id.task_title)).getText().toString());
                assertEquals(activity.getString(R.string.countdown_task_summary_with_examples, 1, 1),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
                assertTrue(grid.getChildAt(0).performClick());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                currentDialog(activity).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertEquals(1, new CountdownTaskStore(activity).loadTasks().size());
            });
        }
    }

    private void openCard(ActivityScenario<MainActivity> scenario, int index) {
        scenario.onActivity(activity -> activity.findViewById(R.id.navigation_countdown).performClick());
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        scenario.onActivity(activity -> {
            GridLayout grid = activity.findViewById(R.id.task_grid);
            assertTrue(grid.getChildAt(index).performClick());
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    @Test
    public void startPauseButtonChangesAppearanceIndependentlyAndSurvivesRefresh() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTask task = new CountdownTask("按钮测试", "", "", 60, "echo hello");
        assertTrue(new CountdownTaskStore(context).addTask(task));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> activity.findViewById(R.id.navigation_countdown).performClick());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                MaterialButton button = grid.getChildAt(0).findViewById(R.id.countdown_start_pause);
                MaterialButton exampleButton = grid.getChildAt(1).findViewById(R.id.countdown_start_pause);
                assertFalse(button.isChecked());
                assertFalse(exampleButton.isChecked());
                assertEquals(activity.getString(R.string.countdown_start), button.getContentDescription());
                Drawable initialIcon = button.getIcon().getCurrent();
                int initialColor = button.getBackgroundTintList().getColorForState(
                        button.getDrawableState(), 0);

                button.performClick();
                assertTrue(button.isChecked());
                assertFalse(exampleButton.isChecked());
                assertEquals(activity.getString(R.string.countdown_pause), button.getContentDescription());
                assertNotSame(initialIcon, button.getIcon().getCurrent());
                assertNotEquals(initialColor, button.getBackgroundTintList().getColorForState(
                        button.getDrawableState(), 0));

                button.performClick();
                assertFalse(button.isChecked());
                assertEquals(activity.getString(R.string.countdown_start), button.getContentDescription());
                assertEquals(initialColor, button.getBackgroundTintList().getColorForState(
                        button.getDrawableState(), 0));
                button.performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                Fragment page = activity.getSupportFragmentManager().findFragmentById(R.id.page_container);
                assertNull(page.getChildFragmentManager().findFragmentByTag(AddCountdownTaskDialog.TAG));
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertTrue(grid.getChildAt(0).performClick());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("修改标题");
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertTrue(((MaterialButton) grid.getChildAt(0)
                        .findViewById(R.id.countdown_start_pause)).isChecked());
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                MaterialButton button = grid.getChildAt(0).findViewById(R.id.countdown_start_pause);
                assertTrue(button.isChecked());
                assertEquals(activity.getString(R.string.countdown_pause), button.getContentDescription());
                assertFalse(((MaterialButton) grid.getChildAt(1)
                        .findViewById(R.id.countdown_start_pause)).isChecked());
                CountdownTask saved = new CountdownTaskStore(activity).loadTasks().get(0);
                assertEquals(task.durationSeconds, saved.durationSeconds);
                assertEquals(task.command, saved.command);
            });
        }
    }

    private String text(AlertDialog dialog, int inputId) {
        return ((TextView) dialog.findViewById(inputId)).getText().toString();
    }

    @Test
    public void longPressKeepsTaskUntilSelectedCardIsTappedAndDeletionSurvivesRecreation() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore store = new CountdownTaskStore(context);
        CountdownTask kept = new CountdownTask("保留任务", "副标题", "备注", 90, "echo keep");
        CountdownTask removed = new CountdownTask("删除任务", "", "", 60, "echo remove");
        assertTrue(store.addTask(kept));
        assertTrue(store.addTask(removed));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                View card = grid.getChildAt(0);
                ((MaterialButton) card.findViewById(R.id.countdown_start_pause)).performClick();
                assertTrue(card.performLongClick());
                assertEquals(2, store.loadTasks().size());
                assertEquals(View.INVISIBLE, card.findViewById(R.id.task_content).getVisibility());
                assertEquals(View.VISIBLE, card.findViewById(R.id.delete_countdown_task).getVisibility());
                assertFalse(card.findViewById(R.id.countdown_start_pause).isShown());
                assertFalse(card.findViewById(R.id.countdown_reset).isShown());
                assertEquals(activity.getString(R.string.delete_countdown_task, removed.title),
                        card.getContentDescription());
                tapView(activity, card);
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertEquals(1, store.loadTasks().size());
            assertEquals(kept.id, store.loadTasks().get(0).id);
            scenario.recreate();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(2, grid.getChildCount());
                assertEquals(kept.id, grid.getChildAt(0).getTag());
                assertFalse(((MaterialButton) grid.getChildAt(0)
                        .findViewById(R.id.countdown_start_pause)).isChecked());
                assertEquals(activity.getString(R.string.countdown_task_summary_with_examples, 2, 1),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
            });
        }
    }

    @Test
    public void deletedExampleStaysHiddenWithEmptyAndNonemptyTaskLists() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertTrue(grid.getChildAt(0).performLongClick());
                assertTrue(grid.getChildAt(0).performClick());
                assertEquals(0, grid.getChildCount());
                assertEquals(activity.getString(R.string.countdown_task_summary, 0),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
                assertTrue(new CountdownTaskStore(activity).loadDeletedExampleIds()
                        .contains("demo_countdown_0"));
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                assertEquals(0, ((GridLayout) activity.findViewById(R.id.task_grid)).getChildCount());
                assertTrue(new CountdownTaskStore(activity).addTask(
                        new CountdownTask("普通任务", "", "", 60, "echo hello")));
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(1, grid.getChildCount());
                assertEquals(activity.getString(R.string.countdown_task_summary, 1),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
            });
        }
    }

    @Test
    public void editedExampleIsRemovedFromStorageAsWellAsBuiltInCards() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore store = new CountdownTaskStore(context);
        assertTrue(store.updateTask(new CountdownTask("demo_countdown_0", "修改示例", "", "",
                120, "echo edited")));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertTrue(card.performLongClick());
                assertTrue(card.performClick());
                assertTrue(store.loadTasks().isEmpty());
            });
            scenario.recreate();
            scenario.onActivity(activity -> assertEquals(0,
                    ((GridLayout) activity.findViewById(R.id.task_grid)).getChildCount()));
        }
    }

    @Test
    public void deleteModeKeepsCardSizeAndSurvivesRecreationWhileOutsideTapRestoresButtons() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            int[] size = new int[2];
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                size[0] = card.getWidth();
                size[1] = card.getHeight();
                assertTrue(size[0] > 0);
                assertTrue(size[1] > 0);
                ((MaterialButton) card.findViewById(R.id.countdown_start_pause)).performClick();
                assertTrue(card.performLongClick());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertEquals(size[0], card.getWidth());
                assertEquals(size[1], card.getHeight());
                View label = card.findViewById(R.id.delete_countdown_task);
                assertEquals(card.getWidth(), label.getWidth());
                assertEquals(card.getHeight(), label.getHeight());
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertEquals(View.INVISIBLE, card.findViewById(R.id.task_content).getVisibility());
                assertEquals(View.VISIBLE, card.findViewById(R.id.delete_countdown_task).getVisibility());
                tapView(activity, activity.findViewById(R.id.route_name));
                assertEquals(View.VISIBLE, card.findViewById(R.id.task_content).getVisibility());
                assertEquals(View.GONE, card.findViewById(R.id.delete_countdown_task).getVisibility());
                assertTrue(card.findViewById(R.id.countdown_reset).isShown());
                assertTrue(((MaterialButton) card.findViewById(R.id.countdown_start_pause)).isChecked());
                assertEquals(size[0], card.getWidth());
                assertEquals(size[1], card.getHeight());
            });
        }
    }

    @Test
    public void outsideTapOnlyDismissesDeleteModeWithoutEditingAddingOrTogglingButtons() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertTrue(new CountdownTaskStore(context).addTask(
                new CountdownTask("邻居任务", "", "", 60, "echo hello")));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                View card = grid.getChildAt(0);
                assertTrue(card.performLongClick());
                tapView(activity, grid.getChildAt(1));
                assertEquals(View.VISIBLE, card.findViewById(R.id.task_content).getVisibility());
                assertTrue(card.performLongClick());
                tapView(activity, grid.getChildAt(1).findViewById(R.id.countdown_start_pause));
                assertFalse(((MaterialButton) grid.getChildAt(1)
                        .findViewById(R.id.countdown_start_pause)).isChecked());
                assertTrue(card.performLongClick());
                tapView(activity, activity.findViewById(R.id.add_countdown_task));
                assertEquals(View.VISIBLE, card.findViewById(R.id.task_content).getVisibility());
                assertEquals(2, grid.getChildCount());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                Fragment page = activity.getSupportFragmentManager().findFragmentById(R.id.page_container);
                assertNull(page.getChildFragmentManager().findFragmentByTag(AddCountdownTaskDialog.TAG));
                assertEquals(1, new CountdownTaskStore(activity).loadTasks().size());
            });
        }
    }

    private void openCountdown(ActivityScenario<MainActivity> scenario) {
        scenario.onActivity(activity -> activity.findViewById(R.id.navigation_countdown).performClick());
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    @Test
    public void buttonsCountDownPauseResumeAndResetWithoutOpeningEditForm() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore store = new CountdownTaskStore(context);
        CountdownTask task = new CountdownTask("实际倒计时", "", "", 60, "echo hello");
        assertTrue(store.addTask(task));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertIndicatorColor(card, R.color.countdown_execution_indicator_yellow);
                card.findViewById(R.id.countdown_start_pause).performClick();
                assertTrue(store.loadState(task).isRunning());
                assertIndicatorColor(card, R.color.countdown_execution_indicator_green);
            });
            SystemClock.sleep(1200);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            long[] pausedMillis = new long[1];
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                View card = grid.getChildAt(0);
                assertNotEquals("00:01:00", ((TextView) card.findViewById(R.id.task_duration))
                        .getText().toString());
                card.findViewById(R.id.countdown_start_pause).performClick();
                CountdownState paused = store.loadState(task);
                assertFalse(paused.isRunning());
                assertIndicatorColor(card, R.color.countdown_execution_indicator_yellow);
                pausedMillis[0] = paused.remainingMillis;
                assertTrue(pausedMillis[0] < 59000);
                assertTrue(pausedMillis[0] > 0);
                assertEquals("00:30:00", ((TextView) grid.getChildAt(1)
                        .findViewById(R.id.task_duration)).getText().toString());
            });
            SystemClock.sleep(200);
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertEquals(pausedMillis[0], store.loadState(task).remainingMillis);
                card.findViewById(R.id.countdown_start_pause).performClick();
                assertTrue(store.loadState(task).isRunning());
                assertIndicatorColor(card, R.color.countdown_execution_indicator_green);
                assertEquals(pausedMillis[0], store.loadState(task).remainingMillis);
                card.findViewById(R.id.countdown_reset).performClick();
                assertFalse(store.loadState(task).isRunning());
                assertIndicatorColor(card, R.color.countdown_execution_indicator_yellow);
                assertEquals(60000, store.loadState(task).remainingMillis);
                assertEquals("00:01:00", ((TextView) card.findViewById(R.id.task_duration))
                        .getText().toString());
                assertFalse(((MaterialButton) card.findViewById(R.id.countdown_start_pause)).isChecked());
                Fragment page = activity.getSupportFragmentManager().findFragmentById(R.id.page_container);
                assertNull(page.getChildFragmentManager().findFragmentByTag(AddCountdownTaskDialog.TAG));
            });
        }
    }

    @Test
    public void executionResultsUpdateIndicatorsAndSurviveRecreationUntilReset() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore tasks = new CountdownTaskStore(context);
        CountdownExecutionStore executions = new CountdownExecutionStore(context);
        CountdownTask succeeded = new CountdownTask("成功任务", "", "", 60, "echo success");
        CountdownTask failed = new CountdownTask("失败任务", "", "", 60, "echo failure");
        for (CountdownTask task : new CountdownTask[] {succeeded, failed}) {
            assertTrue(tasks.addTask(task));
            CountdownRun run = new CountdownRun("indicator_" + task.id, task.id, task.command,
                    task.durationSeconds, 0, executions.currentBootCount());
            assertTrue(executions.prepare(run));
            assertNotNull(executions.claim(task.id, run.token));
        }
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertIndicatorColor(grid.findViewWithTag(succeeded.id),
                        R.color.countdown_execution_indicator_green);
                assertIndicatorColor(grid.findViewWithTag(failed.id),
                        R.color.countdown_execution_indicator_green);
                assertTrue(executions.finish(succeeded.id, "indicator_" + succeeded.id, true, "成功"));
                assertTrue(executions.finish(failed.id, "indicator_" + failed.id, false, "失败"));
            });
            SystemClock.sleep(1200);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertIndicatorColor(grid.findViewWithTag(succeeded.id),
                        R.color.countdown_execution_indicator_green);
                assertIndicatorColor(grid.findViewWithTag(failed.id),
                        R.color.countdown_execution_indicator_red);
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                View succeededCard = grid.findViewWithTag(succeeded.id);
                View failedCard = grid.findViewWithTag(failed.id);
                assertIndicatorColor(succeededCard, R.color.countdown_execution_indicator_green);
                assertIndicatorColor(failedCard, R.color.countdown_execution_indicator_red);
                for (View card : new View[] {succeededCard, failedCard}) {
                    card.findViewById(R.id.countdown_reset).performClick();
                    assertIndicatorColor(card, R.color.countdown_execution_indicator_yellow);
                }
            });
        }
    }

    private void assertIndicatorColor(View card, int colorResId) {
        View indicator = card.findViewById(R.id.countdown_execution_indicator);
        assertNotNull(indicator.getBackgroundTintList());
        assertEquals(ContextCompat.getColor(card.getContext(), colorResId),
                indicator.getBackgroundTintList().getDefaultColor());
    }

    @Test
    public void switchingPagesAndRecreatingActivityKeepElapsedProgressAndDurationEditResetsIt() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore store = new CountdownTaskStore(context);
        CountdownTask task = new CountdownTask("后台倒计时", "", "", 60, "echo hello");
        assertTrue(store.addTask(task));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                card.findViewById(R.id.countdown_start_pause).performClick();
                activity.findViewById(R.id.navigation_timer).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            SystemClock.sleep(1200);
            openCountdown(scenario);
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            String[] restoredDisplay = new String[1];
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertTrue(((MaterialButton) card.findViewById(R.id.countdown_start_pause)).isChecked());
                restoredDisplay[0] = ((TextView) card.findViewById(R.id.task_duration)).getText().toString();
                assertNotEquals("00:01:00", restoredDisplay[0]);
                assertTrue(store.loadState(task).remainingMillisAt(SystemClock.elapsedRealtime()) < 59000);
            });
            SystemClock.sleep(1200);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertNotEquals(restoredDisplay[0], ((TextView) card.findViewById(R.id.task_duration))
                        .getText().toString());
                card.performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                AlertDialog picker = openDurationDialog(activity);
                ((NumberPicker) picker.findViewById(R.id.task_minutes_picker)).setValue(2);
                confirmDuration(picker);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertEquals("00:02:00", ((TextView) card.findViewById(R.id.task_duration))
                        .getText().toString());
                assertFalse(((MaterialButton) card.findViewById(R.id.countdown_start_pause)).isChecked());
                assertFalse(store.loadState(store.loadTasks().get(0)).isRunning());
            });
        }
    }

    @Test
    public void reachingZeroStopsAndStartOrResetCanBeginAgain() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore store = new CountdownTaskStore(context);
        CountdownTask task = new CountdownTask("归零任务", "", "", 1, "echo hello");
        assertTrue(store.addTask(task));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCountdown(scenario);
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                card.findViewById(R.id.countdown_start_pause).performClick();
            });
            SystemClock.sleep(1500);
            waitForCountdownExecution(task.id);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                MaterialButton startPause = card.findViewById(R.id.countdown_start_pause);
                assertEquals("00:00:00", ((TextView) card.findViewById(R.id.task_duration))
                        .getText().toString());
                assertFalse(startPause.isChecked());
                assertEquals(activity.getString(R.string.countdown_start), startPause.getContentDescription());
                assertFalse(store.loadState(task).isRunning());
                assertEquals(0, store.loadState(task).remainingMillis);
                startPause.performClick();
                assertTrue(startPause.isChecked());
                assertEquals("00:00:01", ((TextView) card.findViewById(R.id.task_duration))
                        .getText().toString());
                card.findViewById(R.id.countdown_reset).performClick();
                assertFalse(startPause.isChecked());
                assertEquals(1000, store.loadState(task).remainingMillis);
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertEquals("00:00:01", ((TextView) card.findViewById(R.id.task_duration))
                        .getText().toString());
                assertFalse(((MaterialButton) card.findViewById(R.id.countdown_start_pause)).isChecked());
            });
        }
    }

    private void tapView(MainActivity activity, View view) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        long downTime = SystemClock.uptimeMillis();
        float screenX = location[0] + view.getWidth() / 2f;
        float screenY = location[1] + view.getHeight() / 2f;
        MotionEvent down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN,
                screenX, screenY, 0);
        MotionEvent up = MotionEvent.obtain(downTime, downTime + 50, MotionEvent.ACTION_UP,
                screenX, screenY, 0);
        try {
            activity.dispatchTouchEvent(down);
            activity.dispatchTouchEvent(up);
        } finally {
            down.recycle();
            up.recycle();
        }
    }

    private void waitForCountdownExecution(String taskId) {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownExecutionStore executions = new CountdownExecutionStore(context);
        long deadline = SystemClock.elapsedRealtime() + 25000;
        while (SystemClock.elapsedRealtime() < deadline) {
            String status = executions.status(taskId);
            if (CountdownExecutionStore.SUCCESS.equals(status) || CountdownExecutionStore.FAILED.equals(status)) {
                return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("Countdown command did not finish");
    }
}
