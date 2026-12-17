package com.ymlku.scheduler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.lifecycle.Lifecycle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.model.CountdownRun;
import com.ymlku.data.model.CountdownState;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.service.CountdownExecutionService;
import com.ymlku.service.TimerShellService;
import com.ymlku.shell.ShizukuShellClient;
import com.ymlku.ui.main.MainActivity;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.Assume;
import org.junit.runner.RunWith;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@RunWith(AndroidJUnit4.class)
public class CountdownExecutionTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final CountdownTaskStore tasks = new CountdownTaskStore(context);
    private final CountdownExecutionStore executions = new CountdownExecutionStore(context);
    private final CountdownTaskScheduler scheduler = new CountdownTaskScheduler(context);

    @Before
    @After
    public void clearTasks() {
        for (CountdownTask task : tasks.loadTasks()) {
            scheduler.cancelAndInvalidate(task.id);
        }
        context.stopService(new Intent(context, CountdownExecutionService.class));
        assertTrue(context.getSharedPreferences(CountdownTaskStore.PREFERENCES_NAME,
                Context.MODE_PRIVATE).edit().clear().commit());
    }

    @Test
    public void concurrentAndRepeatedTriggersCanOnlyClaimOnce() throws Exception {
        CountdownTask task = task("echo once");
        CountdownRun run = prepareDue(task);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<CountdownTask> first = workers.submit(() -> executions.claim(task.id, run.token));
            Future<CountdownTask> second = workers.submit(() -> executions.claim(task.id, run.token));
            int claims = (first.get(5, TimeUnit.SECONDS) == null ? 0 : 1)
                    + (second.get(5, TimeUnit.SECONDS) == null ? 0 : 1);
            assertEquals(1, claims);
        } finally {
            workers.shutdownNow();
        }
        assertNull(executions.claim(task.id, run.token));
        assertTrue(executions.finish(task.id, run.token, true, "退出码：0\nonce"));
        assertFalse(executions.finish(task.id, run.token, false, "重复结果"));
        assertEquals(CountdownExecutionStore.SUCCESS, executions.status(task.id));
        assertEquals("退出码：0\nonce", executions.output(task.id));
        assertFalse(executions.isDue(task.id, run.token));
    }

    @Test
    public void earlyStaleAndPreviousBootTriggersCannotClaim() {
        CountdownTask task = task("echo early");
        assertTrue(tasks.addTask(task));
        CountdownRun future = CountdownRun.create(task, CountdownState.initial(60,
                executions.currentBootCount()).start(SystemClock.elapsedRealtime()));
        assertTrue(executions.prepare(future));
        assertNull(executions.claim(task.id, future.token));
        assertNull(executions.claim(task.id, "old-token"));
        CountdownRun previousBoot = new CountdownRun(UUID.randomUUID().toString(), task.id,
                task.command, task.durationSeconds, 0, executions.currentBootCount() + 1);
        assertTrue(executions.prepare(previousBoot));
        assertFalse(executions.isDue(task.id, previousBoot.token));
        assertNull(executions.claim(task.id, previousBoot.token));
        scheduler.restore();
        assertNull(executions.loadRun(task.id));
    }

    @Test
    public void pauseResetAndDeleteInvalidateWaitingExecutions() {
        CountdownTask paused = task("echo paused");
        CountdownRun pausedRun = prepareDue(paused);
        scheduler.pause(paused);
        assertNull(executions.claim(paused.id, pausedRun.token));

        CountdownTask reset = task("echo reset");
        CountdownRun resetRun = prepareDue(reset);
        scheduler.reset(reset);
        assertNull(executions.claim(reset.id, resetRun.token));
        assertEquals(60000, tasks.loadState(reset).remainingMillis);

        CountdownTask deleted = task("echo deleted");
        CountdownRun deletedRun = prepareDue(deleted);
        assertTrue(tasks.deleteTask(deleted.id));
        assertNull(executions.claim(deleted.id, deletedRun.token));
        assertNull(executions.loadRun(deleted.id));
    }

    @Test
    public void titleEditKeepsRunButCommandAndDurationEditsInvalidateIt() {
        CountdownTask original = task("echo original");
        CountdownRun run = prepareDue(original);
        CountdownTask renamed = new CountdownTask(original.id, "新标题", "副标题", "备注",
                original.durationSeconds, original.command);
        assertTrue(tasks.updateTask(renamed));
        assertNotNull(executions.claim(original.id, run.token));
        CountdownTask changed = new CountdownTask(original.id, "新标题", "", "", 60, "echo edited");
        assertTrue(tasks.updateTask(changed));
        assertFalse(executions.finish(original.id, run.token, true, "旧命令结果"));
        assertNull(executions.loadRun(original.id));

        CountdownRun changedRun = prepareDue(changed);
        CountdownTask longer = new CountdownTask(original.id, "新标题", "", "", 120, changed.command);
        assertTrue(tasks.updateTask(longer));
        assertNull(executions.claim(original.id, changedRun.token));
        assertEquals(120000, tasks.loadState(longer).remainingMillis);
    }

    @Test
    public void oldResultsCannotOverwriteRestartedOrDeletedTasks() {
        CountdownTask task = task("echo results");
        CountdownRun oldRun = prepareDue(task);
        assertNotNull(executions.claim(task.id, oldRun.token));
        CountdownRun nextRun = prepareDue(task);
        assertFalse(executions.finish(task.id, oldRun.token, true, "旧结果"));
        assertEquals(CountdownExecutionStore.WAITING, executions.status(task.id));
        assertNotNull(executions.claim(task.id, nextRun.token));
        assertTrue(tasks.deleteTask(task.id));
        assertFalse(executions.finish(task.id, nextRun.token, true, "删除后的结果"));
        assertTrue(tasks.loadTasks().isEmpty());
        assertEquals("", executions.status(task.id));
    }

    @Test
    public void interruptedExecutionRecordsFailureWithoutRetry() throws Exception {
        CountdownTask task = task("echo interrupted");
        CountdownRun run = prepareDue(task);
        assertNotNull(executions.claim(task.id, run.token));
        android.content.SharedPreferences preferences = context.getSharedPreferences(
                CountdownTaskStore.PREFERENCES_NAME, Context.MODE_PRIVATE);
        String key = "execution_" + task.id;
        JSONObject record = new JSONObject(preferences.getString(key, "{}"));
        record.put("session", "previous-process");
        assertTrue(preferences.edit().putString(key, record.toString()).commit());
        executions.recoverInterrupted(task.id);
        assertEquals(CountdownExecutionStore.FAILED, executions.status(task.id));
        assertTrue(executions.output(task.id).contains("结果未知"));
        assertNull(executions.claim(task.id, run.token));
    }

    @Test
    public void foregroundServiceExecutesCustomScriptOrRecordsAuthorizationFailure() {
        String script = "name='TimeADB'\nprintf '%s\\n' \"$name\"\nadb shell printf countdown-done";
        CountdownTask task = task(script);
        CountdownRun run = prepareDue(task);
        boolean authorized = ShizukuShellClient.isAuthorized();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scheduler.dispatchIfDue(task.id);
            long deadline = SystemClock.elapsedRealtime() + 25000;
            while (SystemClock.elapsedRealtime() < deadline
                    && (CountdownExecutionStore.WAITING.equals(executions.status(task.id))
                    || CountdownExecutionStore.RUNNING.equals(executions.status(task.id)))) {
                SystemClock.sleep(50);
            }
            String output = executions.output(task.id);
            if (authorized) {
                assertEquals(output, CountdownExecutionStore.SUCCESS, executions.status(task.id));
                assertTrue(output.contains("TimeADB"));
                assertTrue(output.contains("countdown-done"));
            } else {
                assertEquals(output, CountdownExecutionStore.FAILED, executions.status(task.id));
                assertTrue(output, output.contains("Shizuku"));
            }
            assertNull(executions.claim(task.id, run.token));
            assertEquals(0, tasks.loadState(task).remainingMillis);
            scheduler.restore();
            assertEquals(output, executions.output(task.id));
        }
    }

    @Test
    public void customScriptUsesSharedShellSupportForVariablesLoopsAndAdb() {
        Bundle result = new TimerShellService().execute("name='countdown'\n"
                + "for n in 1 2; do printf '%s-%s\\n' \"$name\" \"$n\"; done\n"
                + "adb shell printf done");
        assertEquals(result.getString("output"), 0, result.getInt("exit_code"));
        assertEquals("countdown-1\ncountdown-2\ndone", result.getString("output"));
    }

    @Test
    public void exactAlarmExecutesCustomCommandWithActivityInBackground() {
        Assume.assumeTrue("精确闹钟集成测试需要闹钟和提醒权限", scheduler.hasExactAlarmPermission());
        CountdownTask task = new CountdownTask("后台命令", "", "", 1,
                "word='background'\nprintf '%s-countdown' \"$word\"");
        assertTrue(tasks.addTask(task));
        boolean authorized = ShizukuShellClient.isAuthorized();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> assertTrue(scheduler.start(task)));
            scenario.moveToState(Lifecycle.State.CREATED);
            long deadline = SystemClock.elapsedRealtime() + 25000;
            while (SystemClock.elapsedRealtime() < deadline
                    && (CountdownExecutionStore.WAITING.equals(executions.status(task.id))
                    || CountdownExecutionStore.RUNNING.equals(executions.status(task.id)))) {
                SystemClock.sleep(50);
            }
            String output = executions.output(task.id);
            if (authorized) {
                assertEquals(output, CountdownExecutionStore.SUCCESS, executions.status(task.id));
                assertTrue(output, output.contains("background-countdown"));
            } else {
                assertEquals(output, CountdownExecutionStore.FAILED, executions.status(task.id));
                assertTrue(output, output.contains("Shizuku"));
            }
            assertEquals(0, tasks.loadState(task).remainingMillis);
        }
    }

    private CountdownTask task(String command) {
        return new CountdownTask("测试倒计时", "", "", 60, command);
    }

    private CountdownRun prepareDue(CountdownTask task) {
        if (tasks.findTask(task.id) == null) {
            assertTrue(tasks.addTask(task));
        }
        CountdownRun run = new CountdownRun(UUID.randomUUID().toString(), task.id, task.command,
                task.durationSeconds, 0, executions.currentBootCount());
        assertTrue(executions.prepare(run));
        return run;
    }
}
