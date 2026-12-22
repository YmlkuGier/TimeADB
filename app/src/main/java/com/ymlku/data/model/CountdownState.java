package com.ymlku.data.model;

public final class CountdownState {
    public final long durationSeconds;
    public final long remainingMillis;
    public final long startedAtElapsedMillis;
    public final int bootCount;

    public CountdownState(long durationSeconds, long remainingMillis, long startedAtElapsedMillis,
            int bootCount) {
        if (durationSeconds <= 0 || durationSeconds > Long.MAX_VALUE / 1000
                || remainingMillis < 0 || remainingMillis > durationSeconds * 1000
                || startedAtElapsedMillis < -1) {
            throw new IllegalArgumentException("Invalid countdown state");
        }
        this.durationSeconds = durationSeconds;
        this.remainingMillis = remainingMillis;
        this.startedAtElapsedMillis = remainingMillis == 0 ? -1 : startedAtElapsedMillis;
        this.bootCount = bootCount;
    }

    public static CountdownState initial(long durationSeconds, int bootCount) {
        return new CountdownState(durationSeconds, durationSeconds * 1000, -1, bootCount);
    }

    public boolean isRunning() {
        return startedAtElapsedMillis >= 0 && remainingMillis > 0;
    }

    public long remainingMillisAt(long elapsedRealtime) {
        if (!isRunning()) {
            return remainingMillis;
        }
        return Math.max(0, remainingMillis - Math.max(0, elapsedRealtime - startedAtElapsedMillis));
    }

    public String formattedRemaining(long elapsedRealtime) {
        long millis = remainingMillisAt(elapsedRealtime);
        long seconds = millis / 1000 + (millis % 1000 == 0 ? 0 : 1);
        return CountdownTask.formatDuration(seconds);
    }

    public CountdownState start(long elapsedRealtime) {
        if (isRunning()) {
            return this;
        }
        return new CountdownState(durationSeconds,
                remainingMillis == 0 ? durationSeconds * 1000 : remainingMillis,
                elapsedRealtime, bootCount);
    }

    public CountdownState pause(long elapsedRealtime) {
        return new CountdownState(durationSeconds, remainingMillisAt(elapsedRealtime), -1, bootCount);
    }

    public CountdownState reset() {
        return initial(durationSeconds, bootCount);
    }

    public CountdownState restore(long currentDurationSeconds, long elapsedRealtime, int currentBootCount) {
        if (durationSeconds != currentDurationSeconds
                || (isRunning() && (bootCount != currentBootCount
                        || elapsedRealtime < startedAtElapsedMillis))) {
            return initial(currentDurationSeconds, currentBootCount);
        }
        if (isRunning() && remainingMillisAt(elapsedRealtime) == 0) {
            return pause(elapsedRealtime);
        }
        if (bootCount != currentBootCount) {
            return new CountdownState(durationSeconds, remainingMillis, -1, currentBootCount);
        }
        return this;
    }
}
