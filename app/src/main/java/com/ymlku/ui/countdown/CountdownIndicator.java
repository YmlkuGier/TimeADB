package com.ymlku.ui.countdown;

import androidx.annotation.ColorRes;

import com.ymlku.R;
import com.ymlku.data.local.CountdownExecutionStore;
import com.ymlku.data.model.CountdownState;

final class CountdownIndicator {
    private CountdownIndicator() {
    }

    @ColorRes
    static int colorResId(CountdownState state, String executionStatus) {
        if (CountdownExecutionStore.FAILED.equals(executionStatus)) {
            return R.color.countdown_execution_indicator_red;
        }
        if (state.isRunning() || CountdownExecutionStore.WAITING.equals(executionStatus)
                || CountdownExecutionStore.RUNNING.equals(executionStatus)
                || CountdownExecutionStore.SUCCESS.equals(executionStatus)) {
            return R.color.countdown_execution_indicator_green;
        }
        return R.color.countdown_execution_indicator_yellow;
    }
}
