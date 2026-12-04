package com.example.smartroomv2;

import org.json.JSONException;
import org.json.JSONObject;

final class SmartNotification {
    static final String UPDATE = "update";
    static final String CLASSROOM = "classroom";
    static final String SCHEDULE = "schedule";

    final String id;
    final String category;
    final String title;
    final String message;
    final long timestamp;
    final String roomId;
    final String scheduleId;
    boolean read;
    boolean dismissed;

    SmartNotification(String id, String category, String title, String message, long timestamp,
                      boolean read, boolean dismissed, String roomId, String scheduleId) {
        this.id = id;
        this.category = category;
        this.title = title;
        this.message = message;
        this.timestamp = timestamp;
        this.read = read;
        this.dismissed = dismissed;
        this.roomId = roomId;
        this.scheduleId = scheduleId;
    }

    JSONObject toJson() throws JSONException {
        JSONObject value = new JSONObject();
        value.put("id", id);
        value.put("category", category);
        value.put("title", title);
        value.put("message", message);
        value.put("timestamp", timestamp);
        value.put("read", read);
        value.put("dismissed", dismissed);
        value.put("roomId", roomId);
        value.put("scheduleId", scheduleId);
        return value;
    }

    static SmartNotification fromJson(JSONObject value, int index) throws JSONException {
        long timestamp = value.getLong("timestamp");
        String title = value.optString("title", "SmartRoom update");
        return new SmartNotification(
                value.optString("id", "legacy:" + index + ":" + timestamp),
                value.optString("category", CLASSROOM),
                title,
                value.optString("message", value.optString("body", "")),
                timestamp,
                value.optBoolean("read", false),
                value.optBoolean("dismissed", false),
                value.optString("roomId", ""),
                value.optString("scheduleId", ""));
    }

    int iconResource() {
        if (CLASSROOM.equals(category)) return R.drawable.ic_home_school;
        if (SCHEDULE.equals(category)) return R.drawable.schedule_clock;
        return R.drawable.ic_notifications;
    }
}
