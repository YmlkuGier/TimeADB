package com.ymlku.ui.countdown;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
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
}
