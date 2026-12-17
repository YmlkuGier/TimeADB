package com.ymlku.data.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CountdownRunTest {
    @Test
    public void runCapturesCommandAndAbsoluteElapsedTrigger() {
        CountdownTask task = new CountdownTask("任务", "", "", 30, "echo hello");
        CountdownState state = CountdownState.initial(30, 4).start(1000);
        CountdownRun run = CountdownRun.create(task, state);
        assertEquals(task.id, run.taskId);
        assertEquals(task.command, run.command);
        assertEquals(31000, run.triggerAtElapsedMillis);
        assertEquals(4, run.bootCount);
        assertTrue(run.isDue(31000));
        assertFalse(run.isDue(30999));
    }

    @Test
    public void eachStartGetsAnIndependentToken() {
        CountdownTask task = new CountdownTask("任务", "", "", 30, "echo hello");
        CountdownRun first = CountdownRun.create(task, CountdownState.initial(30, 1).start(10));
        CountdownRun second = CountdownRun.create(task, CountdownState.initial(30, 1).start(20));
        assertNotEquals(first.token, second.token);
    }

    @Test
    public void runRejectsChangedTaskDefinitionOrBoot() {
        CountdownTask task = new CountdownTask("任务", "", "", 30, "echo hello");
        CountdownRun run = CountdownRun.create(task, CountdownState.initial(30, 1).start(10));
        assertTrue(run.matches(task, 1));
        assertFalse(run.matches(new CountdownTask(task.id, task.title, "", "", 60,
                task.command), 1));
        assertFalse(run.matches(task, 2));
    }

    @Test(expected = IllegalArgumentException.class)
    public void pausedStateCannotCreateRun() {
        CountdownTask task = new CountdownTask("任务", "", "", 30, "echo hello");
        CountdownRun.create(task, CountdownState.initial(30, 1));
    }
}
