package com.example.smartroomv2;

import android.content.res.ColorStateList;
import android.widget.TextView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.ServerValue;
import java.util.HashMap;
import java.util.Map;

final class RoomSession {
    static final String PATH = "currentSession";
    static final String OCCUPIED = "occupied";
    static final String VACANT = "vacant";

    final String status;
    final Integer headcount;
    final String professor;
    final Long updatedAt;

    private RoomSession(DataSnapshot session) {
        status = field(session, "status");
        headcount = session == null ? null : wholeNumber(session.child("headcount").getValue());
        professor = field(session, "professor");
        Object timestamp = session == null ? null : session.child("updatedAt").getValue();
        updatedAt = timestamp instanceof Long ? (Long) timestamp : null;
    }

    static RoomSession fromRoom(DataSnapshot room) {
        return new RoomSession(room.child(PATH));
    }

    static RoomSession unknown() {
        return new RoomSession(null);
    }

    boolean isOccupied() {
        return OCCUPIED.equals(status);
    }

    boolean isVacant() {
        return VACANT.equals(status);
    }

    void showBadge(TextView badge) {
        badge.setText(isOccupied() ? R.string.classroom_occupied
                : isVacant() ? R.string.classroom_vacant : R.string.room_details_status_unknown);
        badge.setBackgroundTintList(ColorStateList.valueOf(badge.getContext().getColor(
                isOccupied() ? R.color.classroom_occupied_background : R.color.classroom_neutral_background)));
        badge.setTextColor(badge.getContext().getColor(
                isOccupied() ? R.color.classroom_occupied_ink : R.color.classroom_neutral_ink));
    }

    static Integer wholeNumber(Object value) {
        if (!(value instanceof Number)) return null;
        double number = ((Number) value).doubleValue();
        return number >= 0 && number <= Integer.MAX_VALUE && number == Math.floor(number)
                ? (int) number : null;
    }

    static int parseHeadcount(String text, Integer capacity) {
        int count = Integer.parseInt(text.trim());
        if (count < 0 || (capacity != null && count > capacity)) throw new NumberFormatException();
        return count;
    }

    static Map<String, Object> update(boolean occupied, int headcount, String professor) {
        Map<String, Object> session = new HashMap<>();
        session.put("status", occupied ? OCCUPIED : VACANT);
        session.put("headcount", occupied ? headcount : 0);
        session.put("professor", occupied ? professor.trim() : "");
        session.put("updatedAt", ServerValue.TIMESTAMP);
        return session;
    }

    static String field(DataSnapshot snapshot, String name) {
        Object value = snapshot == null ? null : snapshot.child(name).getValue();
        return value instanceof String ? ((String) value).trim() : "";
    }
}
