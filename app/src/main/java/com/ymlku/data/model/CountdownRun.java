package com.ymlku.data.model;

import java.util.UUID;

public final class CountdownRun {
    public final String token;
    public final String taskId;
    public final String command;
    public final long durationSeconds;
    public final long triggerAtElapsedMillis;
    public final int bootCount;

    public CountdownRun(String token, String taskId, String command, long durationSeconds,
            long triggerAtElapsedMillis, int bootCount) {
        if (token.isEmpty() || taskId.isEmpty() || durationSeconds <= 0 || triggerAtElapsedMillis < 0) {
            throw new IllegalArgumentException("Invalid countdown run");
        }
        this.token = token;
        this.taskId = taskId;
        this.command = command;
        this.durationSeconds = durationSeconds;
        this.triggerAtElapsedMillis = triggerAtElapsedMillis;
        this.bootCount = bootCount;
    }

    public static CountdownRun create(CountdownTask task, CountdownState state) {
        if (!state.isRunning() || state.durationSeconds != task.durationSeconds) {
            throw new IllegalArgumentException("Countdown must be running");
        }
        return new CountdownRun(UUID.randomUUID().toString(), task.id, task.command,
                task.durationSeconds, Math.addExact(state.startedAtElapsedMillis, state.remainingMillis),
                state.bootCount);
    }

    public boolean matches(CountdownTask task, int currentBootCount) {
        return taskId.equals(task.id) && command.equals(task.command)
                && durationSeconds == task.durationSeconds && bootCount == currentBootCount;
    }

    public boolean isDue(long elapsedRealtime) {
        return elapsedRealtime >= triggerAtElapsedMillis;
    }
}
