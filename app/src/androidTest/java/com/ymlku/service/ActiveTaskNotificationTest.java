package com.ymlku.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ymlku.R;
import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.local.CountdownTaskStore;
import com.ymlku.data.local.TaskExecutionStore;
import com.ymlku.data.local.TimerTaskStore;
import com.ymlku.data.model.CountdownRun;
import com.ymlku.data.model.CountdownTask;
import com.ymlku.data.model.TimerTask;
import com.ymlku.scheduler.CountdownTaskScheduler;
import com.ymlku.ui.main.MainActivity;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class ActiveTaskNotificationTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final NotificationManager notifications = context.getSystemService(NotificationManager.class);
    private final TimerTaskStore timers = new TimerTaskStore(context);
    private final TaskExecutionStore timerExecutions = new TaskExecutionStore(context);
    private final CountdownTaskStore countdowns = new CountdownTaskStore(context);
    private final CountdownExecutionStore countdownExecutions = new CountdownExecutionStore(context);
    private final CountdownTaskScheduler scheduler = new CountdownTaskScheduler(context);
    private final List<String> taskIds = new ArrayList<>();
    private int initialTimers;
    private int initialCountdowns;

    @Before
    public void recordInitialCounts() {
        assumeTrue("需要允许任务通知", notifications.areNotificationsEnabled());
        initialTimers = timerExecutions.activeTaskCount();
        initialCountdowns = countdownExecutions.activeTaskCount();
    }

    @After
    public void cleanUp() {
        for (String taskId : taskIds) {
            timers.deleteTask(taskId);
            assertTrue(countdowns.deleteTask(taskId));
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    @Test
    public void countsFollowStartPauseResetEditAndDeleteInBackground() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            TimerTask timer = addTimer();
            CountdownTask countdown = addCountdown();
            assertCounts(1, 0);
            assertTrue(scheduler.start(countdown));
            assertCounts(1, 1);

            scenario.moveToState(Lifecycle.State.CREATED);
            scheduler.pause(countdown);
            assertCounts(1, 0);
            assertTrue(scheduler.start(countdown));
            assertCounts(1, 1);
            scheduler.reset(countdown);
            assertCounts(1, 0);
            assertTrue(scheduler.start(countdown));
            assertCounts(1, 1);

            CountdownTask edited = new CountdownTask(countdown.id, "修改时长", "", "", 1200,
                    countdown.command);
            assertTrue(countdowns.updateTask(edited));
            assertCounts(1, 0);
            assertTrue(scheduler.start(edited));
            assertCounts(1, 1);
            assertTrue(countdowns.deleteTask(edited.id));
            assertCounts(1, 0);
            timers.deleteTask(timer.id);
            assertCounts(0, 0);
        }
    }

    @Test
    public void executingTasksStayCountedUntilSuccessOrFailure() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            TimerTask timer = addTimer();
            CountdownTask countdown = addCountdown();
            CountdownRun run = prepareDue(countdown);
            assertCounts(1, 1);

            assertTrue(timerExecutions.claim(timer));
            assertNotNull(countdownExecutions.claim(countdown.id, run.token));
            assertCounts(1, 1);
            assertFalse(timerExecutions.claim(timer));
            assertNull(countdownExecutions.claim(countdown.id, run.token));
            assertCounts(1, 1);

            assertTrue(timerExecutions.finish(timer, TaskExecutionStore.SUCCESS, "done"));
            assertCounts(0, 1);
            assertTrue(countdownExecutions.finish(countdown.id, run.token, false, "failed"));
            assertCounts(0, 0);
        }
    }

    @Test
    public void interruptedAndPreviousBootTasksAreExcluded() throws Exception {
        TimerTask timer = addTimer();
        CountdownTask countdown = addCountdown();
        CountdownRun run = prepareDue(countdown);
        assertTrue(timerExecutions.claim(timer));
        assertNotNull(countdownExecutions.claim(countdown.id, run.token));
        assertCounts(1, 1);

        SharedPreferences timerPreferences = context.getSharedPreferences(
                TaskExecutionStore.PREFERENCES_NAME, Context.MODE_PRIVATE);
        JSONObject timerRecord = new JSONObject(timerPreferences.getString(timer.id, "{}"));
        assertTrue(timerPreferences.edit().putString(timer.id,
                timerRecord.put("session", "previous-process").toString()).commit());
        SharedPreferences countdownPreferences = context.getSharedPreferences(
                CountdownTaskStore.PREFERENCES_NAME, Context.MODE_PRIVATE);
        String key = "execution_" + countdown.id;
        JSONObject countdownRecord = new JSONObject(countdownPreferences.getString(key, "{}"));
        assertTrue(countdownPreferences.edit().putString(key,
                countdownRecord.put("session", "previous-process").toString()).commit());
        assertCounts(0, 0);

        CountdownRun previousBoot = new CountdownRun(UUID.randomUUID().toString(), countdown.id,
                countdown.command, countdown.durationSeconds, 0,
                countdownExecutions.currentBootCount() + 1);
        assertTrue(countdownExecutions.prepare(previousBoot));
        assertCounts(0, 0);
        assertTrue(timerExecutions.set(timer, TaskExecutionStore.NEED_PERMISSION, ""));
        assertCounts(0, 0);
    }

    @Test
    public void ongoingNotificationOpensAppAndRemainsUntilLastTaskIsRemoved() throws Exception {
        assumeTrue("零任务隐藏测试需要初始无进行中的任务", initialTimers + initialCountdowns == 0);
        CountdownTask countdown = addCountdown();
        assertTrue(scheduler.start(countdown));
        assertCounts(0, 1);
        StatusBarNotification active = findNotification();
        assertNotNull(active);
        Notification notification = active.getNotification();
        assertTrue((notification.flags & Notification.FLAG_ONGOING_EVENT) != 0);
        assertTrue((notification.flags & Notification.FLAG_ONLY_ALERT_ONCE) != 0);
        assertFalse((notification.flags & Notification.FLAG_AUTO_CANCEL) != 0);
        assertEquals(NotificationManager.IMPORTANCE_LOW,
                notifications.getNotificationChannel(notification.getChannelId()).getImportance());
        assertNotNull(notification.contentIntent);

        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(
                MainActivity.class.getName(), null, false);
        try {
            notification.contentIntent.send();
            Activity opened = instrumentation.waitForMonitorWithTimeout(monitor, 5000);
            assertNotNull(opened);
            instrumentation.runOnMainSync(opened::finish);
        } finally {
            instrumentation.removeMonitor(monitor);
        }
        assertCounts(0, 1);
        assertTrue(countdowns.deleteTask(countdown.id));
        assertCounts(0, 0);
        assertNull(findNotification());
    }

    private TimerTask addTimer() {
        String taskId = UUID.randomUUID().toString();
        taskIds.add(taskId);
        TimerTask task = new TimerTask(taskId, "持续通知定时测试", "", "",
                LocalDateTime.now().plusDays(1), "echo active-timer");
        timers.addTask(task);
        assertTrue(timerExecutions.set(task, TaskExecutionStore.WAITING, ""));
        return task;
    }

    private CountdownTask addCountdown() {
        String taskId = UUID.randomUUID().toString();
        taskIds.add(taskId);
        CountdownTask task = new CountdownTask(taskId, "持续通知倒计时测试", "", "", 600,
                "echo active-countdown");
        assertTrue(countdowns.addTask(task));
        return task;
    }

    private CountdownRun prepareDue(CountdownTask task) {
        CountdownRun run = new CountdownRun(UUID.randomUUID().toString(), task.id,
                task.command, task.durationSeconds, 0, countdownExecutions.currentBootCount());
        assertTrue(countdownExecutions.prepare(run));
        return run;
    }

    private void assertCounts(int addedTimers, int addedCountdowns) {
        int expectedTimers = initialTimers + addedTimers;
        int expectedCountdowns = initialCountdowns + addedCountdowns;
        int total = expectedTimers + expectedCountdowns;
        long deadline = SystemClock.elapsedRealtime() + 5000;
        String expectedText = context.getString(R.string.active_tasks_notification_text,
                expectedTimers, expectedCountdowns);
        do {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            StatusBarNotification notification = findNotification();
            if (total == 0 && notification == null) {
                return;
            }
            if (notification != null && total == notification.getNotification().number
                    && expectedText.equals(notification.getNotification().extras
                            .getString(Notification.EXTRA_TEXT))) {
                assertEquals(context.getString(R.string.active_tasks_notification_title, total),
                        notification.getNotification().extras.getString(Notification.EXTRA_TITLE));
                return;
            }
            SystemClock.sleep(50);
        } while (SystemClock.elapsedRealtime() < deadline);
        assertEquals(expectedTimers, timerExecutions.activeTaskCount());
        assertEquals(expectedCountdowns, countdownExecutions.activeTaskCount());
        if (total == 0) {
            assertNull(findNotification());
        } else {
            assertNotNull(findNotification());
            assertEquals(total, findNotification().getNotification().number);
            assertEquals(expectedText,
                    findNotification().getNotification().extras.getString(Notification.EXTRA_TEXT));
        }
    }

    private StatusBarNotification findNotification() {
        for (StatusBarNotification notification : notifications.getActiveNotifications()) {
            if ("active_tasks".equals(notification.getNotification().getChannelId())) {
                return notification;
            }
        }
        return null;
    }
}
