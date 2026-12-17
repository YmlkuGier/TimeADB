package com.ymlku.data.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CountdownStateTest {
    @Test
    public void startUsesElapsedTimeWithoutDependingOnRefreshFrequency() {
        CountdownState state = CountdownState.initial(60, 1);
        assertFalse(state.isRunning());
        assertEquals(60000, state.remainingMillisAt(10000));
        state = state.start(10000);
        assertTrue(state.isRunning());
        assertEquals(60000, state.remainingMillisAt(10000));
        assertEquals(58750, state.remainingMillisAt(11250));
        assertEquals("00:00:59", state.formattedRemaining(11250));
        assertEquals(999, state.remainingMillisAt(69001));
        assertEquals("00:00:01", state.formattedRemaining(69001));
        assertEquals(0, state.remainingMillisAt(90000));
        assertEquals("00:00:00", state.formattedRemaining(90000));
    }

    @Test
    public void repeatedStartDoesNotExtendAnActiveCountdown() {
        CountdownState state = CountdownState.initial(60, 1).start(0);
        assertTrue(state.isRunning());
        assertSame(state, state.start(10000));
        assertEquals(50000, state.remainingMillisAt(10000));
    }

    @Test
    public void pauseAndResumePreserveFractionsOfASecondAcrossMultipleCycles() {
        CountdownState state = CountdownState.initial(10, 1).start(1000).pause(1250);
        assertFalse(state.isRunning());
        assertEquals(9750, state.remainingMillisAt(100000));
        state = state.start(100000).pause(100400);
        assertEquals(9350, state.remainingMillisAt(200000));
        state = state.start(200000);
        assertEquals(1, state.remainingMillisAt(209349));
        assertEquals(0, state.remainingMillisAt(209350));
    }

    @Test
    public void resetStopsBothRunningAndPausedCountdownsAndRestoresFullDuration() {
        CountdownState running = CountdownState.initial(60, 1).start(500);
        CountdownState paused = running.pause(2500);
        for (CountdownState state : new CountdownState[] {running, paused}) {
            CountdownState reset = state.reset();
            assertFalse(reset.isRunning());
            assertEquals(60000, reset.remainingMillisAt(90000));
            assertEquals("00:01:00", reset.formattedRemaining(90000));
        }
        assertEquals(58000, paused.remainingMillisAt(90000));
    }

    @Test
    public void completionStopsAtZeroAndStartBeginsANewCountdown() {
        CountdownState state = CountdownState.initial(1, 3).start(100);
        state = state.restore(1, 1100, 3);
        assertFalse(state.isRunning());
        assertEquals(0, state.remainingMillisAt(2000));
        assertEquals("00:00:00", state.formattedRemaining(2000));
        CountdownState restarted = state.start(2000);
        assertTrue(restarted.isRunning());
        assertEquals(1000, restarted.remainingMillisAt(2000));
        assertEquals(1, restarted.remainingMillisAt(2999));
        assertFalse(state.reset().isRunning());
        assertEquals(1000, state.reset().remainingMillisAt(3000));
    }

    @Test
    public void restoredStateAccountsForTimeAwayAndChangingDurationResetsIt() {
        CountdownState running = CountdownState.initial(60, 3).start(1000);
        CountdownState restored = new CountdownState(running.durationSeconds, running.remainingMillis,
                running.startedAtElapsedMillis, running.bootCount).restore(60, 41000, 3);
        assertTrue(restored.isRunning());
        assertEquals(20000, restored.remainingMillisAt(41000));
        assertFalse(restored.restore(60, 61000, 3).isRunning());
        assertEquals(0, restored.restore(60, 61000, 3).remainingMillisAt(61000));
        CountdownState edited = restored.restore(120, 41000, 3);
        assertFalse(edited.isRunning());
        assertEquals(120000, edited.remainingMillisAt(90000));
    }

    @Test
    public void rebootResetsRunningCountdownButKeepsPausedProgress() {
        CountdownState running = CountdownState.initial(60, 3).start(100000);
        CountdownState afterReboot = running.restore(60, 200000, 4);
        assertFalse(afterReboot.isRunning());
        assertEquals(60000, afterReboot.remainingMillisAt(200000));
        assertEquals(4, afterReboot.bootCount);
        assertFalse(running.restore(60, 500, 3).isRunning());
        CountdownState paused = running.pause(110500).restore(60, 2000, 4);
        assertFalse(paused.isRunning());
        assertEquals(49500, paused.remainingMillisAt(2000));
        assertEquals(4, paused.bootCount);
        assertEquals(49000, paused.start(2000).remainingMillisAt(2500));
    }

    @Test
    public void longCountdownsFormatHoursWithoutWrappingAndStayIndependent() {
        CountdownState longTask = CountdownState.initial(359999, 1).start(1000);
        CountdownState otherTask = CountdownState.initial(10, 1).start(1000).pause(2500).reset();
        assertEquals("99:59:59", longTask.formattedRemaining(1000));
        assertEquals("99:59:58", longTask.formattedRemaining(2000));
        assertTrue(longTask.isRunning());
        assertFalse(otherTask.isRunning());
        assertEquals("00:00:10", otherTask.formattedRemaining(100000));
    }

    @Test
    public void invalidPersistedStateIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> CountdownState.initial(0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new CountdownState(60, -1, -1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new CountdownState(60, 60001, -1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new CountdownState(60, 60000, -2, 1));
        assertThrows(IllegalArgumentException.class,
                () -> CountdownState.initial(Long.MAX_VALUE, 1));
    }
}
