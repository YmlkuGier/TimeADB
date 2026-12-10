package com.ymlku.scheduler;

import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.data.local.TimerTaskStore;
import com.ymlku.R;
import com.ymlku.data.model.TimerTask;
import com.ymlku.receiver.TimerAlarmReceiver;
import com.ymlku.service.TimerShellService;
import com.ymlku.shell.ShizukuShellClient;
import com.ymlku.ui.main.MainActivity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDateTime;

@RunWith(AndroidJUnit4.class)
public class TimerExecutionTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final TimerTaskStore tasks = new TimerTaskStore(context);
    private final TaskExecutionStore executions = new TaskExecutionStore(context);
    private final TimerTaskScheduler scheduler = new TimerTaskScheduler(context);

    @Before
    @After
    public void clearTasks() {
        for (TimerTask task : tasks.loadTasks()) {
            scheduler.cancel(task);
        }
        assertTrue(context.getSharedPreferences(TimerTaskStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().clear().commit());
        assertTrue(context.getSharedPreferences(TaskExecutionStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().clear().commit());
    }

    @Test
    public void duplicateDeliveriesAreClaimedOnceAndCompletedTasksAreNotRescheduled() {
        for (String command : new String[]{"adb shell echo hello", "su -c 'echo hello'",
                "echo first\nadb shell echo hello"}) {
            TimerTask task = futureTask(command);
            tasks.addTask(task);
            assertTrue(executions.set(task, TaskExecutionStore.WAITING, ""));
            assertTrue(executions.claim(task));
            assertFalse(executions.claim(task));
            assertTrue(executions.finish(task, TaskExecutionStore.SUCCESS, "hello"));
            scheduler.restore(false);
            assertEquals(TaskExecutionStore.SUCCESS, executions.status(task));
            assertEquals("hello", executions.output(task));
            assertFalse(executions.claim(task));
            assertFalse(hasOperation(task));
        }
    }

    @Test
    public void editedTaskRejectsStaleClaimsAndResultsAndCancelsOldAlarm() {
        TimerTask original = futureTask("adb shell echo original");
        tasks.addTask(original);
        executions.set(original, TaskExecutionStore.WAITING, "");
        assertTrue(executions.claim(original));
        TimerTask edited = new TimerTask(original.id, "已修改", "", "",
                original.executionTime.plusMinutes(1), "su -c 'echo edited'");
        tasks.updateTask(edited);
        String status = executions.status(edited);
        assertFalse(hasOperation(original));
        assertFalse(executions.claim(original));
        assertFalse(executions.finish(original, TaskExecutionStore.SUCCESS, "旧结果"));
        assertFalse(executions.set(original, TaskExecutionStore.FAILED, "旧失败"));
        assertEquals(status, executions.status(edited));
        assertEquals("", executions.output(edited));
    }

    @Test
    public void unsupportedCommandsAndExamplesAreNotScheduled() {
        TimerTask unsupported = futureTask("adb devices");
        tasks.addTask(unsupported);
        TimerTask example = new TimerTask("demo_0", "示例", "", "",
                unsupported.executionTime, "adb shell echo example");
        tasks.updateTask(example);
        assertFalse(hasOperation(unsupported));
        assertFalse(hasOperation(example));
        assertEquals("", executions.status(unsupported));
        assertEquals("", executions.status(example));
        TimerTask rootExample = new TimerTask("demo_1", "示例", "", "",
                unsupported.executionTime, "su -c id");
        tasks.updateTask(rootExample);
        assertFalse(TimerTaskScheduler.supports(rootExample));
        assertFalse(hasOperation(rootExample));
        assertEquals("", executions.status(rootExample));
        TimerTask interactiveRoot = futureTask("su");
        tasks.addTask(interactiveRoot);
        assertFalse(hasOperation(interactiveRoot));
        assertEquals(R.string.execution_unsupported, executions.label(interactiveRoot));
    }

    @Test
    public void supportedCommandTypesAreScheduledAndRestoredWithTheSamePermissionChecks() {
        for (String command : new String[]{"su -c 'echo root-task'", "echo custom-task",
                "\n \t\r\nadb shell echo blank-line-task\r\n",
                "adb shell echo first\nadb shell echo second"}) {
            TimerTask task = futureTask(command);
            tasks.addTask(task);
            assertTrue(TimerTaskScheduler.supports(task));
            if (scheduler.hasExactAlarmPermission()) {
                assertEquals(TaskExecutionStore.WAITING, executions.status(task));
                assertEquals(R.string.execution_waiting, executions.label(task));
                assertTrue(hasOperation(task));
                scheduler.cancel(task);
                scheduler.restore(false);
                assertTrue(hasOperation(task));
            } else {
                assertEquals(TaskExecutionStore.NEED_PERMISSION, executions.status(task));
                assertFalse(hasOperation(task));
            }
        }
    }

    @Test
    public void resumingDoesNotCancelDueAlarmButRebootMarksItMissed() {
        TimerTask overdue = new TimerTask("已到时", "", "", LocalDateTime.now().minusSeconds(1),
                "adb shell echo hello");
        tasks.addTask(overdue);
        executions.set(overdue, TaskExecutionStore.WAITING, "");
        createOperation(overdue);
        scheduler.restore(false);
        assertEquals(TaskExecutionStore.WAITING, executions.status(overdue));
        assertTrue(hasOperation(overdue));
        scheduler.restore(true);
        assertEquals(TaskExecutionStore.MISSED, executions.status(overdue));
        assertFalse(hasOperation(overdue));
    }

    @Test
    public void interruptedExecutionIsNotRetriedAfterProcessDeath() throws Exception {
        TimerTask task = futureTask("adb shell echo hello");
        tasks.addTask(task);
        JSONObject record = new JSONObject().put("revision", TaskExecutionStore.revision(task))
                .put("status", TaskExecutionStore.RUNNING).put("session", "previous-process");
        assertTrue(context.getSharedPreferences(TaskExecutionStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().putString(task.id, record.toString()).commit());
        scheduler.restore(false);
        assertEquals(TaskExecutionStore.FAILED, executions.status(task));
        assertFalse(hasOperation(task));
        assertFalse(executions.claim(task));
    }

    @Test
    public void shellCapturesOutputExitCodeAndLimitsLargeOutput() {
        TimerShellService shell = new TimerShellService();
        Bundle success = shell.execute("adb shell printf hello");
        assertEquals(0, success.getInt("exit_code"));
        assertEquals("hello", success.getString("output"));
        Bundle withBlankLines = shell.execute("\n \t\r\nadb shell printf hello\r\n\n");
        assertEquals(0, withBlankLines.getInt("exit_code"));
        assertEquals("hello", withBlankLines.getString("output"));
        Bundle failure = shell.execute("adb shell echo failure >&2; exit 7");
        assertEquals(7, failure.getInt("exit_code"));
        assertTrue(failure.getString("output").contains("failure"));
        Bundle large = shell.execute("adb shell head -c 40000 /dev/zero | tr '\\0' x");
        assertEquals(0, large.getInt("exit_code"));
        assertTrue(large.getString("output").endsWith("[输出已截断]"));
        assertTrue(large.getString("output").length() < 33000);
    }

    @Test
    public void customShellRunsOrdinaryCommandsVariablesLoopsAndAdbShellLines() {
        TimerShellService shell = new TimerShellService();
        Bundle result = shell.execute("\nname='TimeADB'\n"
                + "echo \"hello $name\"\n"
                + "for value in one two; do echo \"$value\"; done\n"
                + "adb shell printf '%s' device\n");
        assertEquals(0, result.getInt("exit_code"));
        assertEquals("hello TimeADB\none\ntwo\ndevice", result.getString("output"));
    }

    @Test
    public void customShellPreservesArgumentsHeredocsAndConditionalFailures() {
        Bundle result = new TimerShellService().execute("\r\n"
                + "adb shell printf '[%s]\\n' 'hello world'\r\n"
                + "adb shell 'printf quoted; echo payload'\r\n"
                + "if adb shell false; then echo wrong; else echo handled; fi\r\n"
                + "adb shell false || echo recovered\r\n"
                + "cat <<'EOF'\r\nadb shell literal\r\n\r\nEOF\r\n");
        assertEquals(result.getString("output"), 0, result.getInt("exit_code"));
        assertEquals("[hello world]\nquotedpayload\nhandled\nrecovered\nadb shell literal\n\n",
                result.getString("output"));
    }

    @Test
    public void customAdbShellCommandsRunInSeparateShellsAndKeepExitCodes() {
        TimerShellService shell = new TimerShellService();
        Bundle result = shell.execute("original=$PWD\nadb shell cd /\n"
                + "test \"$PWD\" = \"$original\"\nadb shell exit 0\necho retained");
        assertEquals(result.getString("output"), 0, result.getInt("exit_code"));
        assertEquals("retained\n", result.getString("output"));

        Bundle failure = shell.execute("echo before\nadb shell 'echo failure >&2; exit 7'\necho after");
        assertEquals(7, failure.getInt("exit_code"));
        assertEquals("before\nfailure\n", failure.getString("output"));
    }

    @Test
    public void customShellRejectsComputerAdbCommandsAndStopsAfterFailure() {
        TimerShellService shell = new TimerShellService();
        Bundle unsupported = shell.execute("adb install app.apk\necho should-not-run");
        assertEquals(2, unsupported.getInt("exit_code"));
        assertTrue(unsupported.getString("output").contains("仅支持本机 adb shell"));
        assertFalse(unsupported.getString("output").contains("should-not-run"));

        Bundle failure = shell.execute("echo before\nfalse\necho after");
        assertEquals(1, failure.getInt("exit_code"));
        assertTrue(failure.getString("output").contains("before"));
        assertFalse(failure.getString("output").contains("after"));
    }

    @Test
    public void customShellRejectsMissingPayloadOptionsAndEmptyScripts() {
        TimerShellService shell = new TimerShellService();
        for (String command : new String[]{"echo start\nadb", "echo start\nadb shell",
                "echo start\nadb shell ''", "echo start\nadb shell -T id",
                "echo start\nadb -s device shell id"}) {
            Bundle result = shell.execute(command + "\necho after");
            assertEquals(command + ": " + result.getString("output"), 2, result.getInt("exit_code"));
            assertFalse(result.getString("output").contains("after"));
        }
        for (String command : new String[]{null, "\n\t\n", "echo \0bad", "su -c id"}) {
            assertEquals(-1, shell.execute(command).getInt("exit_code"));
        }
    }

    @Test
    public void alarmTriggersForegroundServiceAndRecordsShizukuResult() {
        assertShizukuAlarm("\n \t\nadb shell echo timeadb-alarm-test\n", "timeadb-alarm-test");
    }

    @Test
    public void customAlarmTriggersForegroundServiceAndRecordsShizukuResult() {
        assertShizukuAlarm("name='timeadb-custom'\necho \"$name\"\n"
                + "adb shell echo first\nadb shell echo second", "timeadb-custom\nfirst\nsecond");
    }

    private void assertShizukuAlarm(String command, String expectedOutput) {
        assumeTrue("需要精确定时权限", scheduler.hasExactAlarmPermission());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            TimerTask task = new TimerTask("触发测试", "", "", LocalDateTime.now().plusSeconds(2),
                    command);
            boolean authorized = ShizukuShellClient.isAuthorized();
            tasks.addTask(task);
            assertEquals(TaskExecutionStore.WAITING, executions.status(task));
            long deadline = SystemClock.elapsedRealtime() + 25000;
            while (SystemClock.elapsedRealtime() < deadline
                    && !TaskExecutionStore.SUCCESS.equals(executions.status(task))
                    && !TaskExecutionStore.FAILED.equals(executions.status(task))) {
                SystemClock.sleep(100);
            }
            Log.i("TimeADBTest", "Shizuku 已授权：" + authorized + "，定时结果："
                    + executions.status(task) + "，输出：" + executions.output(task));
            if (authorized) {
                assertEquals(executions.output(task), TaskExecutionStore.SUCCESS, executions.status(task));
                assertTrue(executions.output(task).contains(expectedOutput));
            } else {
                assertEquals(executions.output(task), TaskExecutionStore.FAILED, executions.status(task));
                assertTrue(executions.output(task).contains("Shizuku"));
            }
        }
    }

    @Test
    public void rootAlarmTriggersForegroundServiceAndRecordsResultWithoutShizuku() {
        assumeTrue("需要精确定时权限", scheduler.hasExactAlarmPermission());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            TimerTask task = new TimerTask("Root 触发测试", "", "", LocalDateTime.now().plusSeconds(2),
                    "su -c 'printf timeadb-root-alarm-test; /system/bin/id -u'");
            tasks.addTask(task);
            assertEquals(TaskExecutionStore.WAITING, executions.status(task));
            long deadline = SystemClock.elapsedRealtime() + 40000;
            while (SystemClock.elapsedRealtime() < deadline
                    && !TaskExecutionStore.SUCCESS.equals(executions.status(task))
                    && !TaskExecutionStore.FAILED.equals(executions.status(task))) {
                SystemClock.sleep(100);
            }
            String output = executions.output(task);
            Log.i("TimeADBTest", "Root 定时结果：" + executions.status(task) + "，输出：" + output);
            if (TaskExecutionStore.SUCCESS.equals(executions.status(task))) {
                assertTrue(output, output.contains("退出码：0\ntimeadb-root-alarm-test0"));
            } else {
                assertEquals(output, TaskExecutionStore.FAILED, executions.status(task));
                assertTrue(output, output.contains("ROOT SHELL"));
                assertFalse(output, output.contains("Shizuku"));
            }
        }
    }

    @Test
    public void deletingTaskCancelsAlarmClearsRecordAndRejectsLateResults() {
        TimerTask task = futureTask("adb shell echo deleted");
        TimerTask neighbor = futureTask("su -c 'echo retained'");
        tasks.addTask(task);
        tasks.addTask(neighbor);
        createOperation(task);
        assertTrue(hasOperation(task));
        assertTrue(executions.set(task, TaskExecutionStore.WAITING, "old output"));
        assertTrue(executions.claim(task));

        tasks.deleteTask(task.id);

        assertEquals(1, tasks.loadTasks().size());
        assertEquals(neighbor.id, tasks.loadTasks().get(0).id);
        assertFalse(hasOperation(task));
        assertFalse(executions.isCurrent(task));
        assertEquals("", executions.status(task));
        assertEquals("", executions.output(task));
        assertFalse(executions.finish(task, TaskExecutionStore.SUCCESS, "late output"));
        assertFalse(executions.set(task, TaskExecutionStore.FAILED, "late error"));
        scheduler.restore(false);
        assertFalse(hasOperation(task));
        assertEquals("", executions.status(task));
    }

    private TimerTask futureTask(String command) {
        return new TimerTask("任务", "", "", LocalDateTime.now().plusDays(1), command);
    }

    private Intent alarmIntent(TimerTask task) {
        return new Intent(context, TimerAlarmReceiver.class).setAction(TimerTaskScheduler.ACTION_EXECUTE)
                .setData(new Uri.Builder().scheme("timeadb").authority("task").appendPath(task.id)
                        .appendQueryParameter("revision", TaskExecutionStore.revision(task)).build());
    }

    private boolean hasOperation(TimerTask task) {
        return PendingIntent.getBroadcast(context, 0, alarmIntent(task),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE) != null;
    }

    private void createOperation(TimerTask task) {
        PendingIntent.getBroadcast(context, 0, alarmIntent(task), PendingIntent.FLAG_IMMUTABLE);
    }
}
