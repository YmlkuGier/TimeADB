package com.ymlku.ui.countdown;

import static org.junit.Assert.assertEquals;

import com.ymlku.R;
import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.model.CountdownState;

import org.junit.Test;

public class CountdownIndicatorTest {
    @Test
    public void preparingCountingPausingResumingAndResettingUpdateColor() {
        CountdownState state = CountdownState.initial(60, 1);
        assertEquals(R.color.countdown_execution_indicator_yellow,
                CountdownIndicator.colorResId(state, ""));

        state = state.start(1000);
        assertEquals(R.color.countdown_execution_indicator_green,
                CountdownIndicator.colorResId(state, CountdownExecutionStore.WAITING));

        state = state.pause(2000);
        assertEquals(R.color.countdown_execution_indicator_yellow,
                CountdownIndicator.colorResId(state, ""));

        state = state.start(3000);
        assertEquals(R.color.countdown_execution_indicator_green,
                CountdownIndicator.colorResId(state, CountdownExecutionStore.WAITING));

        state = state.reset();
        assertEquals(R.color.countdown_execution_indicator_yellow,
                CountdownIndicator.colorResId(state, ""));
    }

    @Test
    public void reachingZeroKeepsGreenWhileWaitingForCommandResult() {
        CountdownState state = CountdownState.initial(1, 1).start(1000).restore(1, 2000, 1);
        assertEquals(R.color.countdown_execution_indicator_green,
                CountdownIndicator.colorResId(state, CountdownExecutionStore.WAITING));
        assertEquals(R.color.countdown_execution_indicator_green,
                CountdownIndicator.colorResId(state, CountdownExecutionStore.RUNNING));
    }

    @Test
    public void completionUsesCommandResultAndNotJustZeroRemainingTime() {
        CountdownState state = CountdownState.initial(1, 1).start(1000).restore(1, 2000, 1);
        assertEquals(R.color.countdown_execution_indicator_green,
                CountdownIndicator.colorResId(state, CountdownExecutionStore.SUCCESS));
        assertEquals(R.color.countdown_execution_indicator_red,
                CountdownIndicator.colorResId(state, CountdownExecutionStore.FAILED));
        assertEquals(R.color.countdown_execution_indicator_yellow,
                CountdownIndicator.colorResId(state, ""));
    }

    @Test
    public void schedulingFailureOverridesRunningCountdown() {
        CountdownState state = CountdownState.initial(60, 1).start(1000);
        assertEquals(R.color.countdown_execution_indicator_red,
                CountdownIndicator.colorResId(state, CountdownExecutionStore.FAILED));
    }

}
