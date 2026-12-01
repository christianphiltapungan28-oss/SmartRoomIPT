package com.example.smartroomv2;

import android.content.Context;
import android.content.res.ColorStateList;
import android.widget.TextView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.ServerValue;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

final class RoomSession {
    static final String PATH = "currentSession";
    static final String OCCUPIED = "occupied";
    static final String VACANT = "vacant";

    final String status;
    final Integer headcount;
    final String professor;
    final String subject;
    final Integer startMinute;
    final Integer endMinute;
    final Long updatedAt;

    private RoomSession(DataSnapshot session) {
        status = OCCUPIED.equals(field(session, "status")) ? OCCUPIED : VACANT;
        headcount = session == null ? null : wholeNumber(session.child("headcount").getValue());
        professor = field(session, "professor");
        subject = field(session, "subject");
        startMinute = session == null ? null : readMinute(session.child("startMinute").getValue());
        endMinute = session == null ? null : readMinute(session.child("endMinute").getValue());
        Object timestamp = session == null ? null : session.child("updatedAt").getValue();
        updatedAt = timestamp instanceof Long ? (Long) timestamp : null;
    }

    static RoomSession fromRoom(DataSnapshot room) {
        return new RoomSession(room.child(PATH));
    }

    static RoomSession vacant() {
        return new RoomSession(null);
    }

    boolean isOccupied() {
        return OCCUPIED.equals(status);
    }

    boolean isVacant() {
        return VACANT.equals(status);
    }

    String subjectAndTime(Context context) {
        if (subject.isEmpty() || startMinute == null || endMinute == null
                || !validTimeRange(startMinute, endMinute)) {
            return context.getString(R.string.classroom_subject_or_time_missing);
        }
        return context.getString(R.string.classroom_subject_time_format, subject,
                formatMinute(context, startMinute), formatMinute(context, endMinute));
    }

    String lastUpdated(Context context) {
        if (updatedAt == null) return context.getString(R.string.room_details_updated_unknown);
        return context.getString(R.string.classroom_updated_format,
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(updatedAt)));
    }

    static String formatMinute(Context context, int minute) {
        // These are wall-clock times, independent of the device's date and DST.
        TimeZone timeZone = TimeZone.getTimeZone("UTC");
        DateFormat formatter = android.text.format.DateFormat.getTimeFormat(context);
        formatter.setTimeZone(timeZone);
        return formatter.format(new Date(minute * 60_000L));
    }

    static int currentMinute() {
        Calendar now = Calendar.getInstance();
        return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
    }

    private static Integer readMinute(Object value) {
        Integer minute = wholeNumber(value);
        return minute != null && minute < 1440 ? minute : null;
    }

    static boolean validTimeRange(int start, int end) {
        return start >= 0 && end < 1440 && end > start;
    }

    void showBadge(TextView badge) {
        badge.setText(isOccupied() ? R.string.classroom_occupied : R.string.classroom_vacant);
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

    static Map<String, Object> update(boolean occupied, int headcount, String professor,
                                      String subject, int startMinute, int endMinute) {
        String title = subject.trim();
        if (occupied && (title.isEmpty() || title.length() > 120 || !validTimeRange(startMinute, endMinute))) {
            throw new IllegalArgumentException("An occupied session needs a subject and a valid time range");
        }
        Map<String, Object> session = new HashMap<>();
        session.put("status", occupied ? OCCUPIED : VACANT);
        session.put("headcount", occupied ? headcount : 0);
        session.put("professor", occupied ? professor.trim() : "");
        session.put("updatedAt", ServerValue.TIMESTAMP);
        if (occupied) {
            session.put("subject", title);
            session.put("startMinute", startMinute);
            session.put("endMinute", endMinute);
        }
        return session;
    }

    static String field(DataSnapshot snapshot, String name) {
        Object value = snapshot == null ? null : snapshot.child(name).getValue();
        return value instanceof String ? ((String) value).trim() : "";
    }
}
