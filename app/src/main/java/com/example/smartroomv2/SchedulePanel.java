package com.example.smartroomv2;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Date;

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

    private void showClasses(boolean tuesdayThursday) {
        this.tuesdayThursday = tuesdayThursday;
        mwf.setSelected(!tuesdayThursday);
        tth.setSelected(tuesdayThursday);
        cards.removeAllViews();
        for (ClassEntry entry : tuesdayThursday ? TTH_CLASSES : MWF_CLASSES) {
            View card = activity.getLayoutInflater().inflate(R.layout.item_schedule_class, cards, false);
            ((TextView) card.findViewById(R.id.scheduleTime)).setText(entry.time);
            ((TextView) card.findViewById(R.id.scheduleClassName)).setText(entry.name);
            ((TextView) card.findViewById(R.id.scheduleRoom)).setText(entry.room);
            TextView instructor = card.findViewById(R.id.scheduleInstructor);
            instructor.setText(entry.instructor);
            instructor.setVisibility(entry.instructor == null ? View.GONE : View.VISIBLE);
            card.findViewById(R.id.scheduleAttendance).setVisibility(
                    entry.attendance ? View.VISIBLE : View.GONE);
            cards.addView(card);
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
