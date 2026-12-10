package com.ymlku.ui.timer;

import com.ymlku.R;
import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.data.local.TimerTaskStore;
import com.ymlku.data.model.TimerTask;
import com.ymlku.scheduler.TimerTaskScheduler;
import com.ymlku.ui.main.MainActivity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

@RunWith(AndroidJUnit4.class)
public class AddTimerTaskTest {
    @Before
    public void clearSavedTasks() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        TimerTaskScheduler scheduler = new TimerTaskScheduler(context);
        for (TimerTask task : new TimerTaskStore(context).loadTasks()) {
            scheduler.cancel(task);
        }
        assertTrue(context.getSharedPreferences(TaskExecutionStore.PREFERENCES_NAME,
                Context.MODE_PRIVATE).edit().clear().commit());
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
                assertEquals(2, taskGrid.getChildCount());
                assertEquals(activity.getString(R.string.timer_task_summary, 2, 1),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
                assertEquals(title, ((TextView) taskGrid.getChildAt(0)
                        .findViewById(R.id.task_title)).getText().toString());
                assertEquals(activity.getString(R.string.command_type_custom),
                        ((TextView) taskGrid.getChildAt(0).findViewById(R.id.task_command_type))
                                .getText().toString());
                assertTrue(TimerTaskScheduler.supports(new TimerTaskStore(activity).loadTasks().get(0)));
            });
        }
    }

    @Test
    public void leadingBlankLinesKeepAdbLabelAndCommandTextWhenEditing() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String command = "\n \t\r\nadb shell echo hello\r\n\n";
        TimerTask task = new TimerTask("开头空行", "", "", LocalDateTime.now().plusDays(1), command);
        new TimerTaskStore(context).addTask(task);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(activity.getString(R.string.command_type_adb),
                        ((TextView) grid.getChildAt(0).findViewById(R.id.task_command_type))
                                .getText().toString());
                assertTrue(TimerTaskScheduler.supports(task));
            });
            openCard(scenario, 0);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                assertEquals(command, readInput(dialog, R.id.task_command_input));
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.recreate();
            assertEquals(command, new TimerTaskStore(context).loadTasks().get(0).command);
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(activity.getString(R.string.command_type_adb),
                        ((TextView) grid.getChildAt(0).findViewById(R.id.task_command_type))
                                .getText().toString());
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

    @Test
    public void editingTaskUpdatesOriginalAndPreservesDraftAfterRecreation() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        TimerTaskStore store = new TimerTaskStore(context);
        LocalDateTime executionTime = LocalDateTime.now().plusDays(2).withSecond(0).withNano(0);
        TimerTask neighbor = new TimerTask("相同标题", "另一个任务", "", executionTime,
                "adb devices");
        TimerTask original = new TimerTask("相同标题", "原副标题", "原备注", executionTime,
                "adb shell echo original");
        store.addTask(neighbor);
        store.addTask(original);

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCard(scenario, 0);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                assertEquals(context.getString(R.string.save_task),
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
                assertEquals(original.title, readInput(dialog, R.id.task_title_input));
                assertEquals(original.subtitle, readInput(dialog, R.id.task_subtitle_input));
                assertEquals(original.notes, readInput(dialog, R.id.task_notes_input));
                assertEquals(original.command, readInput(dialog, R.id.task_command_input));
                assertEquals(executionTime.format(DateTimeFormatter.ofPattern("yyyy/MM/dd",
                        Locale.getDefault())), readInput(dialog, R.id.task_date_input));
                assertEquals(executionTime.format(DateTimeFormatter.ofPattern("HH:mm",
                        Locale.getDefault())), readInput(dialog, R.id.task_time_input));
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("已修改任务");
                ((TextView) dialog.findViewById(R.id.task_subtitle_input)).setText("");
                ((TextView) dialog.findViewById(R.id.task_notes_input)).setText("修改后的备注");
                ((TextView) dialog.findViewById(R.id.task_command_input)).setText("su -c id");
            });

            scenario.recreate();

            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                assertEquals("已修改任务", readInput(dialog, R.id.task_title_input));
                assertEquals("", readInput(dialog, R.id.task_subtitle_input));
                assertEquals("修改后的备注", readInput(dialog, R.id.task_notes_input));
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.recreate();
            scenario.onActivity(activity -> {
                List<TimerTask> tasks = store.loadTasks();
                assertEquals(2, tasks.size());
                assertEquals(original.id, tasks.get(0).id);
                assertEquals("已修改任务", tasks.get(0).title);
                assertEquals("", tasks.get(0).subtitle);
                assertEquals("修改后的备注", tasks.get(0).notes);
                assertEquals("su -c id", tasks.get(0).command);
                assertEquals(executionTime, tasks.get(0).executionTime);
                assertEquals(neighbor.id, tasks.get(1).id);
                assertEquals(neighbor.command, tasks.get(1).command);
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(3, grid.getChildCount());
                assertEquals(activity.getString(R.string.command_type_root),
                        ((TextView) grid.getChildAt(0).findViewById(R.id.task_command_type))
                                .getText().toString());
                Fragment timer = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.page_container);
                assertNull(timer.getChildFragmentManager()
                        .findFragmentByTag(AddTimerTaskDialog.TAG));
            });
        }
    }

    @Test
    public void invalidEditAndCancelLeaveTaskUnchanged() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        TimerTaskStore store = new TimerTaskStore(context);
        TimerTask original = new TimerTask("原任务", "", "", LocalDateTime.now().plusDays(1),
                "adb devices");
        store.addTask(original);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCard(scenario, 0);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("   ");
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertTrue(dialog.isShowing());
                assertNotNull(((TextInputLayout) dialog.findViewById(R.id.task_title_layout))
                        .getError());
                assertEquals(original.title, store.loadTasks().get(0).title);
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertEquals(1, store.loadTasks().size());
            assertEquals(original.id, store.loadTasks().get(0).id);
            assertEquals(original.title, store.loadTasks().get(0).title);
        }
    }

    @Test
    public void editingExampleUpdatesItsCardWithoutDuplicatingIt() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCard(scenario, 0);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                assertFalse(readInput(dialog, R.id.task_command_input).isEmpty());
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("修改示例");
                ((TextView) dialog.findViewById(R.id.task_command_input)).setText("adb devices");
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.recreate();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(1, grid.getChildCount());
                assertEquals("修改示例", ((TextView) grid.getChildAt(0)
                        .findViewById(R.id.task_title)).getText().toString());
                assertEquals(activity.getString(R.string.command_type_adb),
                        ((TextView) grid.getChildAt(0).findViewById(R.id.task_command_type))
                                .getText().toString());
            });
            openCard(scenario, 0);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                assertEquals("修改示例", readInput(dialog, R.id.task_title_input));
                assertEquals("adb devices", readInput(dialog, R.id.task_command_input));
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            });
        }
    }

    @Test
    public void tasksSavedWithoutIdsReceiveStableIdsAndRemainEditable() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        TimerTask original = new TimerTask("旧任务", "", "旧备注", LocalDateTime.now().plusDays(1),
                "adb devices");
        JSONObject legacyTask = original.toJson();
        legacyTask.remove("id");
        assertTrue(context.getSharedPreferences(TimerTaskStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().putString("tasks", new JSONArray().put(legacyTask).toString()).commit());
        TimerTaskStore store = new TimerTaskStore(context);
        TimerTask migrated = store.loadTasks().get(0);
        assertEquals(migrated.id, store.loadTasks().get(0).id);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openCard(scenario, 0);
            withForm(scenario, form -> {
                AlertDialog dialog = (AlertDialog) form.requireDialog();
                ((TextView) dialog.findViewById(R.id.task_title_input)).setText("已修改旧任务");
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertEquals(1, store.loadTasks().size());
            assertEquals(migrated.id, store.loadTasks().get(0).id);
            assertEquals("已修改旧任务", store.loadTasks().get(0).title);
            assertEquals(original.notes, store.loadTasks().get(0).notes);
        }
    }

    @Test
    public void longPressShowsDeleteButtonAndDeletingTaskRemovesItAndExecutionRecord() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        TimerTask task = new TimerTask("待删除任务", "", "", LocalDateTime.now().plusDays(1),
                "adb shell echo delete-me");
        TimerTaskStore store = new TimerTaskStore(context);
        store.addTask(task);
        TaskExecutionStore executions = new TaskExecutionStore(context);
        assertTrue(executions.set(task, TaskExecutionStore.WAITING, "旧执行记录"));

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(2, grid.getChildCount());
                assertEquals(View.GONE, grid.getChildAt(0)
                        .findViewById(R.id.delete_timer_task).getVisibility());
                assertTrue(grid.getChildAt(0).performLongClick());
                assertEquals(View.VISIBLE, grid.getChildAt(0)
                        .findViewById(R.id.delete_timer_task).getVisibility());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertTrue(grid.getChildAt(0).performClick());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertTrue(store.loadTasks().isEmpty());
            assertEquals("", executions.status(task));
            assertEquals("", executions.output(task));
            assertFalse(executions.claim(task));
            scenario.recreate();
            scenario.onActivity(activity -> assertEquals(1,
                    ((GridLayout) activity.findViewById(R.id.task_grid)).getChildCount()));
        }
    }

    @Test
    public void longPressCanDeleteExampleAndItStaysDeletedAfterRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(1, grid.getChildCount());
                assertEquals(activity.getString(R.string.timer_task_summary, 1, 1),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
                assertTrue(grid.getChildAt(0).performLongClick());
                assertEquals(View.VISIBLE, grid.getChildAt(0)
                        .findViewById(R.id.delete_timer_task).getVisibility());
                assertTrue(grid.getChildAt(0).performClick());
                assertEquals(0, grid.getChildCount());
                assertEquals(activity.getString(R.string.timer_task_summary_no_examples, 0),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.recreate();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(0, grid.getChildCount());
                assertTrue(new TimerTaskStore(activity).loadDeletedExampleIds().contains("demo_0"));
                assertEquals(activity.getString(R.string.timer_task_summary_no_examples, 0),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
            });
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            new TimerTaskStore(context).addTask(new TimerTask("普通任务", "", "",
                    LocalDateTime.now().plusDays(1), "adb devices"));
            scenario.recreate();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(1, grid.getChildCount());
                assertEquals(activity.getString(R.string.timer_task_summary_no_examples, 1),
                        ((TextView) activity.findViewById(R.id.task_summary)).getText().toString());
            });
        }
    }

    @Test
    public void deleteStyleKeepsCardSizeAndOutsideTapRestoresContent() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            int[] originalSize = new int[2];
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                View card = grid.getChildAt(0);
                originalSize[0] = card.getWidth();
                originalSize[1] = card.getHeight();
                assertTrue(originalSize[0] > 0);
                assertTrue(originalSize[1] > 0);
                assertTrue(card.performLongClick());
                assertEquals(card, grid.getChildAt(0));
                assertEquals(View.INVISIBLE, card.findViewById(R.id.task_content).getVisibility());
                assertEquals(View.VISIBLE, card.findViewById(R.id.delete_timer_task).getVisibility());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                View card = grid.getChildAt(0);
                assertEquals(originalSize[0], card.getWidth());
                assertEquals(originalSize[1], card.getHeight());
                assertEquals(card.getWidth(), card.findViewById(R.id.delete_timer_task).getWidth());
                assertEquals(card.getHeight(), card.findViewById(R.id.delete_timer_task).getHeight());
                tapView(activity, activity.findViewById(R.id.route_name));
                assertEquals(View.VISIBLE, card.findViewById(R.id.task_content).getVisibility());
                assertEquals(View.GONE, card.findViewById(R.id.delete_timer_task).getVisibility());
                assertEquals(1, grid.getChildCount());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                View card = ((GridLayout) activity.findViewById(R.id.task_grid)).getChildAt(0);
                assertEquals(originalSize[0], card.getWidth());
                assertEquals(originalSize[1], card.getHeight());
                assertEquals(activity.getString(R.string.task_network_title),
                        ((TextView) card.findViewById(R.id.task_title)).getText().toString());
            });
        }
    }

    @Test
    public void tappingAnotherCardOnlyDismissesDeleteModeAndSelectedCardTapDeletes() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        new TimerTaskStore(context).addTask(new TimerTask("邻居任务", "", "",
                LocalDateTime.now().plusDays(1), "adb devices"));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertTrue(grid.getChildAt(0).performLongClick());
                tapView(activity, grid.getChildAt(1));
                assertEquals(View.VISIBLE, grid.getChildAt(0)
                        .findViewById(R.id.task_content).getVisibility());
                assertEquals(2, grid.getChildCount());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                Fragment timer = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.page_container);
                timer.getChildFragmentManager().executePendingTransactions();
                assertNull(timer.getChildFragmentManager().findFragmentByTag(AddTimerTaskDialog.TAG));
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertTrue(grid.getChildAt(0).performLongClick());
                tapView(activity, grid.getChildAt(0));
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(1, grid.getChildCount());
                assertEquals("demo_0", grid.getChildAt(0).getTag());
                assertTrue(new TimerTaskStore(activity).loadTasks().isEmpty());
            });
        }
    }

    @Test
    public void cardsInSameRowKeepEqualSizeWhenContentHeightsDiffer() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        new TimerTaskStore(context).addTask(new TimerTask("邻居任务", "", "",
                LocalDateTime.now().plusDays(1), "adb devices"));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                ((TextView) grid.getChildAt(0).findViewById(R.id.task_execution_status))
                        .setText("等待执行\n等待授权\n状态说明");
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                View first = grid.getChildAt(0);
                View second = grid.getChildAt(1);
                assertTrue(first.getWidth() > 0);
                assertTrue(first.getHeight() > 0);
                assertTrue(Math.abs(first.getWidth() - second.getWidth()) <= 1);
                assertEquals(first.getHeight(), second.getHeight());
                assertTrue(second.performLongClick());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(grid.getChildAt(0).getHeight(), grid.getChildAt(1).getHeight());
            });
        }
    }

    @Test
    public void singleTaskCardKeepsHalfGridWidth() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        TimerTaskStore store = new TimerTaskStore(context);
        TimerTask task = new TimerTask("唯一任务", "", "", LocalDateTime.now().plusDays(1),
                "adb devices");
        store.addTask(task);
        store.deleteTask("demo_0");
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                View card = grid.getChildAt(0);
                GridLayout.LayoutParams params = (GridLayout.LayoutParams) card.getLayoutParams();
                int expectedWidth = (grid.getWidth() - grid.getPaddingLeft() - grid.getPaddingRight()
                        - 2 * (params.leftMargin + params.rightMargin)) / 2;
                assertEquals(1, grid.getChildCount());
                assertTrue(expectedWidth > 0);
                assertEquals(expectedWidth, card.getWidth());
                assertTrue(card.getRight() < grid.getWidth());
            });
            store.addTask(new TimerTask("待删除邻居", "", "", LocalDateTime.now().plusDays(1),
                    "adb devices"));
            scenario.recreate();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(2, grid.getChildCount());
                assertTrue(Math.abs(grid.getChildAt(0).getWidth() - grid.getChildAt(1).getWidth()) <= 1);
                assertTrue(grid.getChildAt(0).performLongClick());
                assertTrue(grid.getChildAt(0).performClick());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                GridLayout grid = activity.findViewById(R.id.task_grid);
                assertEquals(1, grid.getChildCount());
                View card = grid.getChildAt(0);
                GridLayout.LayoutParams params = (GridLayout.LayoutParams) card.getLayoutParams();
                int expectedWidth = (grid.getWidth() - grid.getPaddingLeft() - grid.getPaddingRight()
                        - 2 * (params.leftMargin + params.rightMargin)) / 2;
                assertEquals(expectedWidth, card.getWidth());
                assertEquals(task.title, ((TextView) card.findViewById(R.id.task_title))
                        .getText().toString());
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

    private String readInput(AlertDialog dialog, int inputId) {
        return ((TextView) dialog.findViewById(inputId)).getText().toString();
    }

    private void openCard(ActivityScenario<MainActivity> scenario, int cardIndex) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        scenario.onActivity(activity -> {
            GridLayout grid = activity.findViewById(R.id.task_grid);
            assertTrue(grid.getChildAt(cardIndex).performClick());
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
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
