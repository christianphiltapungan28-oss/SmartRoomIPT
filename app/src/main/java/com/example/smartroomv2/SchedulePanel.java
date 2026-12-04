package com.example.smartroomv2;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Set;

final class SchedulePanel {
    private static final String DAY_STATE = "scheduleTuesdayThursday";

    private static final ClassEntry[] MWF_CLASSES = {
            new ClassEntry("8:00–9:30 AM", "ADV 101", "Room 202", null, false),
            new ClassEntry("1:00–2:30 PM", "NET 103", "Room 401", null, false)
    };
    private static final ClassEntry[] TTH_CLASSES = {
            new ClassEntry("01:00–03:30 PM", "IPT-TTH-1-3", "MH 202 - BSIT 2E",
                    "Prof. Maubert Fred Y.", true),
            new ClassEntry("3:30–05:00 PM", "P.E - 203", "Gym Main - BSIT 2E",
                    "Prof. Edcel Bybanez.", false),
            new ClassEntry("5:00–06:30 PM", "MS-102", "Gym Main - BSIT 2E",
                    "Prof. Edcel Bybanez.", false)
    };

    private final HomeActivity activity;
    private final View panel;
    private final TextView date;
    private final TextView mwf;
    private final TextView tth;
    private final LinearLayout cards;
    private final List<RemoteClass> remoteClasses = new ArrayList<>();
    private boolean tuesdayThursday;

    SchedulePanel(HomeActivity activity, Bundle state) {
        this.activity = activity;
        panel = activity.findViewById(R.id.scheduleContent);
        date = activity.findViewById(R.id.scheduleDate);
        mwf = activity.findViewById(R.id.scheduleMwf);
        tth = activity.findViewById(R.id.scheduleTth);
        cards = activity.findViewById(R.id.scheduleCards);
        mwf.setOnClickListener(view -> showClasses(false));
        tth.setOnClickListener(view -> showClasses(true));
        activity.findViewById(R.id.scheduleSection).setOnClickListener(view -> {
            PopupMenu menu = new PopupMenu(activity, view);
            menu.getMenu().add(R.string.schedule_section_value)
                    .setCheckable(true).setChecked(true);
            menu.show();
        });
        showClasses(state == null || state.getBoolean(DAY_STATE, true));
    }

    void setVisible(boolean visible) {
        panel.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) refreshDate();
    }

    void refreshDate() {
        date.setText(DateFormat.getDateInstance(DateFormat.FULL).format(new Date()));
    }

    void saveState(Bundle outState) {
        outState.putBoolean(DAY_STATE, tuesdayThursday);
    }

    void setRemoteClasses(List<RemoteClass> entries) {
        remoteClasses.clear();
        remoteClasses.addAll(entries);
        showClasses(tuesdayThursday);
    }

    void focusEntry(String id) {
        if (id == null || id.isEmpty()) return;
        for (RemoteClass entry : remoteClasses) {
            if (!entry.id.equals(id)) continue;
            boolean tthEntry = entry.days.contains(Calendar.TUESDAY)
                    || entry.days.contains(Calendar.THURSDAY);
            showClasses(tthEntry);
            for (int index = 0; index < cards.getChildCount(); index++) {
                View card = cards.getChildAt(index);
                if (id.equals(card.getTag())) {
                    card.setSelected(true);
                    card.setBackgroundResource(R.drawable.bg_notification_item);
                    card.requestFocus();
                    break;
                }
            }
            return;
        }
    }

    private void showClasses(boolean tuesdayThursday) {
        this.tuesdayThursday = tuesdayThursday;
        mwf.setSelected(!tuesdayThursday);
        tth.setSelected(tuesdayThursday);
        cards.removeAllViews();
        if (!remoteClasses.isEmpty()) {
            List<RemoteClass> displayed = new ArrayList<>();
            for (RemoteClass entry : remoteClasses) {
                boolean matches = false;
                for (Integer day : entry.days) {
                    if (tuesdayThursday
                            ? day == Calendar.TUESDAY || day == Calendar.THURSDAY
                            : day == Calendar.MONDAY || day == Calendar.WEDNESDAY || day == Calendar.FRIDAY) {
                        matches = true;
                        break;
                    }
                }
                if (matches) displayed.add(entry);
            }
            displayed.sort((first, second) -> Integer.compare(first.startMinute, second.startMinute));
            for (RemoteClass entry : displayed) {
                addCard(RoomSession.formatMinute(activity, entry.startMinute), entry.subject,
                        entry.room, entry.id);
            }
            if (displayed.isEmpty()) {
                TextView empty = new TextView(activity);
                empty.setText(R.string.schedule_no_classes_for_day);
                empty.setTextColor(activity.getColor(R.color.home_muted));
                empty.setTextSize(15);
                empty.setPadding(0, 20, 0, 20);
                cards.addView(empty);
            }
            return;
        }
        for (ClassEntry entry : tuesdayThursday ? TTH_CLASSES : MWF_CLASSES) {
            addCard(entry.time, entry.name, entry.room, null);
        }
    }

    private void addCard(String time, String name, String room, String id) {
            View card = activity.getLayoutInflater().inflate(R.layout.item_schedule_class, cards, false);
            card.setTag(id);
            ((TextView) card.findViewById(R.id.scheduleTime)).setText(time);
            ((TextView) card.findViewById(R.id.scheduleClassName)).setText(name);
            ((TextView) card.findViewById(R.id.scheduleRoom)).setText(room);
            TextView instructor = card.findViewById(R.id.scheduleInstructor);
            instructor.setVisibility(View.GONE);
            card.findViewById(R.id.scheduleAttendance).setVisibility(View.GONE);
            cards.addView(card);
    }

    static final class RemoteClass {
        final String id;
        final String subject;
        final String room;
        final Set<Integer> days;
        final int startMinute;

        RemoteClass(String id, String subject, String room, Set<Integer> days, int startMinute) {
            this.id = id;
            this.subject = subject;
            this.room = room;
            this.days = days;
            this.startMinute = startMinute;
        }
    }

    private static final class ClassEntry {
        final String time;
        final String name;
        final String room;
        final String instructor;
        final boolean attendance;

        ClassEntry(String time, String name, String room, String instructor, boolean attendance) {
            this.time = time;
            this.name = name;
            this.room = room;
            this.instructor = instructor;
            this.attendance = attendance;
        }
    }
}
