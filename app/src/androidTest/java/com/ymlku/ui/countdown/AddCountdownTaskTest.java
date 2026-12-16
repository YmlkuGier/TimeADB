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
import android.view.View;
import android.widget.GridLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ymlku.R;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.model.CountdownTask;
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

                NumberPicker hours = dialog.findViewById(R.id.task_hours_picker);
                hours.setValue(100);
                assertEquals(99, hours.getValue());
                hours.setValue(25);
                ((NumberPicker) dialog.findViewById(R.id.task_minutes_picker)).setValue(5);
                ((NumberPicker) dialog.findViewById(R.id.task_seconds_picker)).setValue(9);
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                assertEquals(25, ((NumberPicker) dialog.findViewById(R.id.task_hours_picker)).getValue());
                assertEquals(5, ((NumberPicker) dialog.findViewById(R.id.task_minutes_picker)).getValue());
                assertEquals(9, ((NumberPicker) dialog.findViewById(R.id.task_seconds_picker)).getValue());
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

    private AlertDialog currentDialog(MainActivity activity) {
        Fragment page = activity.getSupportFragmentManager().findFragmentById(R.id.page_container);
        AddCountdownTaskDialog form = (AddCountdownTaskDialog) page.getChildFragmentManager()
                .findFragmentByTag(AddCountdownTaskDialog.TAG);
        return (AlertDialog) form.requireDialog();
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
                assertEquals(25, ((NumberPicker) dialog.findViewById(R.id.task_hours_picker)).getValue());
                assertEquals(5, ((NumberPicker) dialog.findViewById(R.id.task_minutes_picker)).getValue());
                assertEquals(9, ((NumberPicker) dialog.findViewById(R.id.task_seconds_picker)).getValue());
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("修改任务");
                ((TextView) dialog.findViewById(R.id.task_subtitle_input)).setText("");
                ((TextView) dialog.findViewById(R.id.task_notes_input)).setText("修改备注");
                ((TextView) dialog.findViewById(R.id.task_command_input)).setText(command);
                ((NumberPicker) dialog.findViewById(R.id.task_hours_picker)).setValue(99);
            });
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                AlertDialog dialog = currentDialog(activity);
                assertEquals("修改任务", text(dialog, R.id.task_title_input));
                assertEquals("", text(dialog, R.id.task_subtitle_input));
                assertEquals("修改备注", text(dialog, R.id.task_notes_input));
                assertEquals(command, text(dialog, R.id.task_command_input));
                assertEquals(99, ((NumberPicker) dialog.findViewById(R.id.task_hours_picker)).getValue());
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
                ((NumberPicker) dialog.findViewById(R.id.task_minutes_picker)).setValue(0);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertTrue(dialog.isShowing());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_title_layout)).getError());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_command_layout)).getError());
                assertEquals(View.VISIBLE, dialog.findViewById(R.id.task_duration_error).getVisibility());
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
}
