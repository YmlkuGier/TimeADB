package com.ymlku.data.model;

import android.os.Bundle;

import java.util.Locale;
import java.util.UUID;

public final class CountdownTask {
    public final String id;
    public final String title;
    public final String subtitle;
    public final String notes;
    public final long durationSeconds;
    public final String command;

    public CountdownTask(String title, String subtitle, String notes, long durationSeconds,
            String command) {
        this(UUID.randomUUID().toString(), title, subtitle, notes, durationSeconds, command);
    }

    public CountdownTask(String id, String title, String subtitle, String notes, long durationSeconds,
            String command) {
        if (title.trim().isEmpty() || command.trim().isEmpty() || durationSeconds <= 0) {
            throw new IllegalArgumentException("Missing countdown task details");
        }
        this.id = id;
        this.title = title.trim();
        this.subtitle = subtitle.trim();
        this.notes = notes.trim();
        this.durationSeconds = durationSeconds;
        this.command = command;
    }

    public static long durationSeconds(int hours, int minutes, int seconds) {
        if (hours < 0 || minutes < 0 || minutes > 59 || seconds < 0 || seconds > 59) {
            throw new IllegalArgumentException("Invalid countdown duration");
        }
        return hours * 3600L + minutes * 60L + seconds;
    }

    public Bundle toBundle() {
        Bundle result = new Bundle();
        result.putString("id", id);
        result.putString("title", title);
        result.putString("subtitle", subtitle);
        result.putString("notes", notes);
        result.putLong("duration_seconds", durationSeconds);
        result.putString("command", command);
        return result;
    }

    public static CountdownTask fromBundle(Bundle result) {
        return new CountdownTask(result.getString("id", UUID.randomUUID().toString()),
                result.getString("title", ""), result.getString("subtitle", ""),
                result.getString("notes", ""), result.getLong("duration_seconds"),
                result.getString("command", ""));
    }

    public String formattedDuration() {
        return formatDuration(durationSeconds);
    }

    public static String formatDuration(long seconds) {
        return String.format(Locale.ROOT, "%02d:%02d:%02d",
                seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
