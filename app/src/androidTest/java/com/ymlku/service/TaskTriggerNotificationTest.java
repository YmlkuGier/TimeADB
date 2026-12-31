package com.ymlku.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;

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
import com.ymlku.receiver.CountdownAlarmReceiver;
import com.ymlku.receiver.TimerAlarmReceiver;
import com.ymlku.scheduler.CountdownTaskScheduler;
import com.ymlku.scheduler.TimerTaskScheduler;
import com.ymlku.ui.main.MainActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDateTime;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class TaskTriggerNotificationTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final NotificationManager notifications = context.getSystemService(NotificationManager.class);
    private final TimerTaskStore timers = new TimerTaskStore(context);
    private final TaskExecutionStore timerExecutions = new TaskExecutionStore(context);
    private final CountdownTaskStore countdowns = new CountdownTaskStore(context);
    private final CountdownExecutionStore countdownExecutions = new CountdownExecutionStore(context);
    private final String taskId = "notification-test-" + UUID.randomUUID();

    @Before
    public void requireNotifications() {
        assumeTrue("需要允许任务通知", notifications.areNotificationsEnabled());
    }

    @After
    public void cleanUp() {
        timers.deleteTask(taskId);
        countdowns.deleteTask(taskId);
        notifications.cancel("timer_trigger_" + taskId, 0);
        notifications.cancel("countdown_trigger_" + taskId, 0);
    }

    @Test
    public void triggeredTasksKeepSeparateRemindersAfterExecutionAndIgnoreRepeatedDelivery() {
        TimerTask timer = new TimerTask(taskId, "定时通知测试", "", "",
                LocalDateTime.now().minusSeconds(1), "echo timer-notification");
        CountdownTask countdown = new CountdownTask(taskId, "倒计时通知测试", "", "", 1,
                "echo countdown-notification");
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            timers.addTask(timer);
            assertTrue(timerExecutions.set(timer, TaskExecutionStore.WAITING, ""));
            assertTrue(countdowns.addTask(countdown));
            CountdownRun run = new CountdownRun(UUID.randomUUID().toString(), taskId,
                    countdown.command, countdown.durationSeconds, 0,
                    countdownExecutions.currentBootCount());
            assertTrue(countdownExecutions.prepare(run));

            Intent timerIntent = timerIntent(timer);
            Intent countdownIntent = countdownIntent(run);
            new TimerAlarmReceiver().onReceive(context, timerIntent);
            new CountdownAlarmReceiver().onReceive(context, countdownIntent);

            StatusBarNotification timerReminder = awaitReminder("timer_trigger_" + taskId);
            StatusBarNotification countdownReminder = awaitReminder("countdown_trigger_" + taskId);
            assertReminder(timerReminder, R.string.timer_trigger_notification_title, timer.title);
            assertReminder(countdownReminder, R.string.countdown_trigger_notification_title, countdown.title);

            long deadline = SystemClock.elapsedRealtime() + 25000;
            while (SystemClock.elapsedRealtime() < deadline
                    && (!isFinished(timerExecutions.status(timer))
                    || !isFinished(countdownExecutions.status(taskId))
                    || hasExecutionNotification())) {
                SystemClock.sleep(50);
            }
            assertTrue(timerExecutions.output(timer), isFinished(timerExecutions.status(timer)));
            assertTrue(countdownExecutions.output(taskId), isFinished(countdownExecutions.status(taskId)));
            assertFalse(hasExecutionNotification());
            assertNotNull(findReminder("timer_trigger_" + taskId));
            assertNotNull(findReminder("countdown_trigger_" + taskId));

            new TimerAlarmReceiver().onReceive(context, timerIntent);
            new CountdownAlarmReceiver().onReceive(context, countdownIntent);
            assertEquals(timerReminder.getPostTime(), findReminder("timer_trigger_" + taskId).getPostTime());
            assertEquals(countdownReminder.getPostTime(),
                    findReminder("countdown_trigger_" + taskId).getPostTime());
        }
    }

    @Test
    public void earlyDeliveriesDoNotShowReminders() {
        TimerTask timer = new TimerTask(taskId, "未来定时", "", "",
                LocalDateTime.now().plusDays(1), "echo future");
        CountdownTask countdown = new CountdownTask(taskId, "未来倒计时", "", "", 60, "echo future");
        timers.addTask(timer);
        assertTrue(timerExecutions.set(timer, TaskExecutionStore.WAITING, ""));
        assertTrue(countdowns.addTask(countdown));
        CountdownRun run = new CountdownRun(UUID.randomUUID().toString(), taskId,
                countdown.command, countdown.durationSeconds, SystemClock.elapsedRealtime() + 60000,
                countdownExecutions.currentBootCount());
        assertTrue(countdownExecutions.prepare(run));

        new TimerAlarmReceiver().onReceive(context, timerIntent(timer));
        new CountdownAlarmReceiver().onReceive(context, countdownIntent(run));

        assertNull(findReminder("timer_trigger_" + taskId));
        assertNull(findReminder("countdown_trigger_" + taskId));
        assertEquals(TaskExecutionStore.WAITING, timerExecutions.status(timer));
        assertEquals(CountdownExecutionStore.WAITING, countdownExecutions.status(taskId));
    }

    private Intent timerIntent(TimerTask task) {
        return new Intent(context, TimerAlarmReceiver.class)
                .setAction(TimerTaskScheduler.ACTION_EXECUTE)
                .putExtra(TimerTaskScheduler.EXTRA_ID, task.id)
                .putExtra(TimerTaskScheduler.EXTRA_REVISION, TaskExecutionStore.revision(task));
    }

    private Intent countdownIntent(CountdownRun run) {
        return new Intent(context, CountdownAlarmReceiver.class)
                .setAction(CountdownTaskScheduler.ACTION_EXECUTE)
                .putExtra(CountdownTaskScheduler.EXTRA_ID, run.taskId)
                .putExtra(CountdownTaskScheduler.EXTRA_TOKEN, run.token);
    }

    private StatusBarNotification awaitReminder(String tag) {
        long deadline = SystemClock.elapsedRealtime() + 5000;
        StatusBarNotification reminder;
        do {
            reminder = findReminder(tag);
            if (reminder != null) {
                return reminder;
            }
            SystemClock.sleep(50);
        } while (SystemClock.elapsedRealtime() < deadline);
        assertNotNull("未收到任务触发通知：" + tag, reminder);
        return reminder;
    }

    private StatusBarNotification findReminder(String tag) {
        for (StatusBarNotification notification : notifications.getActiveNotifications()) {
            if (tag.equals(notification.getTag())) {
                return notification;
            }
        }
        return null;
    }

    private void assertReminder(StatusBarNotification reminder, int titleResId, String taskTitle) {
        Notification notification = reminder.getNotification();
        assertEquals(context.getString(titleResId), notification.extras.getString(Notification.EXTRA_TITLE));
        assertEquals(taskTitle, notification.extras.getString(Notification.EXTRA_TEXT));
        assertEquals(NotificationManager.IMPORTANCE_HIGH,
                notifications.getNotificationChannel(notification.getChannelId()).getImportance());
        assertTrue((notification.flags & Notification.FLAG_AUTO_CANCEL) != 0);
        assertFalse((notification.flags & Notification.FLAG_ONGOING_EVENT) != 0);
        assertNotNull(notification.contentIntent);
    }

    private boolean isFinished(String status) {
        return TaskExecutionStore.SUCCESS.equals(status) || TaskExecutionStore.FAILED.equals(status);
    }

    private boolean hasExecutionNotification() {
        for (StatusBarNotification notification : notifications.getActiveNotifications()) {
            if (notification.getTag() == null && (notification.getId() == 1 || notification.getId() == 2)) {
                return true;
            }
        }
        return false;
    }
}
