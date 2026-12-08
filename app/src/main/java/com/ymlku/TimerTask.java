package com.ymlku;

import android.os.Bundle;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDateTime;

final class TimerTask {
    final String title;
    final String subtitle;
    final String notes;
    final LocalDateTime executionTime;
    final String command;

    TimerTask(String title, String subtitle, String notes, LocalDateTime executionTime,
            String command) {
        this.title = title;
        this.subtitle = subtitle;
        this.notes = notes;
        this.executionTime = executionTime;
        this.command = command;
    }

    Bundle toBundle() {
        Bundle result = new Bundle();
        result.putString("title", title);
        result.putString("subtitle", subtitle);
        result.putString("notes", notes);
        result.putString("execution_time", executionTime.toString());
        result.putString("command", command);
        return result;
    }

    static TimerTask fromBundle(Bundle result) {
        return new TimerTask(result.getString("title", ""), result.getString("subtitle", ""),
                result.getString("notes", ""),
                LocalDateTime.parse(result.getString("execution_time", "")),
                result.getString("command", ""));
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("title", title)
                .put("subtitle", subtitle)
                .put("notes", notes)
                .put("execution_time", executionTime.toString())
                .put("command", command);
    }

    static TimerTask fromJson(JSONObject result) throws JSONException {
        return new TimerTask(result.getString("title"), result.optString("subtitle"),
                result.optString("notes"), LocalDateTime.parse(result.getString("execution_time")),
                result.getString("command"));
    }
}
