package com.example.smartroomv2;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

final class ClassReminderScheduler {
    private static final long REMINDER_LEAD_TIME = 15 * 60_000L;

    private ClassReminderScheduler() {}

    static void schedule(Context context, String uid, String scheduleId, String subject,
                         String room, long classStartAt) {
        cancel(context, uid);
        long triggerAt = Math.max(System.currentTimeMillis(), classStartAt - REMINDER_LEAD_TIME);
        Intent intent = intent(context, uid)
                .putExtra(ScheduleReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
                .putExtra(ScheduleReminderReceiver.EXTRA_SUBJECT, subject)
                .putExtra(ScheduleReminderReceiver.EXTRA_ROOM, room)
                .putExtra(ScheduleReminderReceiver.EXTRA_START_TIME, classStartAt);
        PendingIntent alarm = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, alarm);
        } else {
            manager.set(AlarmManager.RTC_WAKEUP, triggerAt, alarm);
        }
    }

    static void cancel(Context context, String uid) {
        Intent intent = intent(context, uid);
        PendingIntent alarm = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (alarm == null) return;
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager != null) manager.cancel(alarm);
        alarm.cancel();
    }

    private static Intent intent(Context context, String uid) {
        return new Intent(context, ScheduleReminderReceiver.class)
                .setData(Uri.parse("smartroom://schedule-reminder/" + Uri.encode(uid)));
    }
}
