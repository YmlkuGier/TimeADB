package com.ymlku.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ymlku.data.model.CountdownState;
import com.ymlku.data.model.CountdownTask;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CountdownTaskStoreTest {
    @Before
    @After
    public void clearCountdownTasks() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertTrue(context.getSharedPreferences(CountdownTaskStore.PREFERENCES_NAME,
                Context.MODE_PRIVATE).edit().clear().commit());
    }

    @Test
    public void runningAndPausedStatesSurviveNewStoreInstances() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore store = new CountdownTaskStore(context);
        CountdownTask task = new CountdownTask("保存进度", "", "", 60, "echo hello");
        assertTrue(store.addTask(task));
        int bootCount = store.loadState(task).bootCount;
        long now = SystemClock.elapsedRealtime();
        store.saveState(task.id, new CountdownState(60, 55000, now, bootCount));
        CountdownState restored = new CountdownTaskStore(context).loadState(task);
        assertTrue(restored.isRunning());
        assertEquals(now, restored.startedAtElapsedMillis);
        assertTrue(restored.remainingMillisAt(SystemClock.elapsedRealtime()) <= 55000);
        store.saveState(task.id, new CountdownState(60, 48750, -1, bootCount));
        CountdownState paused = new CountdownTaskStore(context).loadState(task);
        assertFalse(paused.isRunning());
        assertEquals(48750, paused.remainingMillisAt(SystemClock.elapsedRealtime() + 100000));
    }

    @Test
    public void metadataEditsPreserveProgressWhileDurationEditsDiscardOldProgress() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore store = new CountdownTaskStore(context);
        CountdownTask original = new CountdownTask("原任务", "", "", 60, "echo original");
        assertTrue(store.addTask(original));
        store.saveState(original.id, new CountdownState(60, 12500, -1,
                store.loadState(original).bootCount));
        CountdownTask edited = new CountdownTask(original.id, "修改标题", "副标题", "备注", 60,
                "echo edited");
        assertTrue(store.updateTask(edited));
        assertEquals(12500, new CountdownTaskStore(context).loadState(edited).remainingMillis);
        CountdownTask longer = new CountdownTask(original.id, edited.title, "", "", 120, edited.command);
        assertTrue(store.updateTask(longer));
        CountdownState reset = new CountdownTaskStore(context).loadState(longer);
        assertFalse(reset.isRunning());
        assertEquals(120000, reset.remainingMillis);
        assertTrue(store.updateTask(original));
        assertEquals(60000, new CountdownTaskStore(context).loadState(original).remainingMillis);
    }

    @Test
    public void deletingATaskAlsoRemovesItsCountdownStateAndKeepsOtherTasks() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTaskStore store = new CountdownTaskStore(context);
        CountdownTask removed = new CountdownTask("删除任务", "", "", 60, "echo remove");
        CountdownTask kept = new CountdownTask("保留任务", "", "", 60, "echo keep");
        assertTrue(store.addTask(removed));
        assertTrue(store.addTask(kept));
        int bootCount = store.loadState(removed).bootCount;
        store.saveState(removed.id, new CountdownState(60, 10000, -1, bootCount));
        store.saveState(kept.id, new CountdownState(60, 20000, -1, bootCount));
        assertTrue(store.deleteTask(removed.id));
        CountdownTaskStore reopened = new CountdownTaskStore(context);
        assertEquals(1, reopened.loadTasks().size());
        assertEquals(kept.id, reopened.loadTasks().get(0).id);
        assertEquals(60000, reopened.loadState(removed).remainingMillis);
        assertEquals(20000, reopened.loadState(kept).remainingMillis);
    }

    @Test
    public void invalidStoredStateFallsBackToPausedFullDuration() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountdownTask task = new CountdownTask("损坏进度", "", "", 60, "echo hello");
        assertTrue(context.getSharedPreferences(CountdownTaskStore.PREFERENCES_NAME,
                Context.MODE_PRIVATE).edit().putString("state_" + task.id, "invalid json").commit());
        CountdownState state = new CountdownTaskStore(context).loadState(task);
        assertFalse(state.isRunning());
        assertEquals(60000, state.remainingMillis);
    }
}
