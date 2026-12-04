package com.example.smartroomv2;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationManagerCompat;
import com.google.firebase.auth.FirebaseAuth;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

public class ScheduleReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "class_reminders";
    static final String EXTRA_SCHEDULE_ID = "schedule_id";
    static final String EXTRA_SUBJECT = "subject";
    static final String EXTRA_ROOM = "room";
    static final String EXTRA_START_TIME = "start_time";

    @Override
    public void onReceive(Context context, Intent intent) {
        String scheduleId = intent.getStringExtra(EXTRA_SCHEDULE_ID);
        long startAt = intent.getLongExtra(EXTRA_START_TIME, 0L);
        if (scheduleId == null || scheduleId.isEmpty() || startAt <= 0) return;

        String subject = intent.getStringExtra(EXTRA_SUBJECT);
        String room = intent.getStringExtra(EXTRA_ROOM);
        if (subject == null || subject.trim().isEmpty()) {
            subject = context.getString(R.string.notifications_schedule_unavailable);
        }
        if (room == null || room.trim().isEmpty()) {
            room = context.getString(R.string.notifications_room_unavailable);
        }
        com.google.firebase.auth.FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user == null ? null : user.getUid();
        if (uid == null) return;
        String id = "schedule:" + scheduleId + ":" + startAt;
        List<SmartNotification> notifications = NotificationStore.load(context, uid);
        NotificationStore.addIfMissing(notifications, new SmartNotification(id,
                SmartNotification.SCHEDULE,
                context.getString(R.string.notifications_category_schedule),
                context.getString(R.string.notifications_class_reminder, subject, room,
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(startAt))),
                System.currentTimeMillis(), false, false, "", scheduleId));
        NotificationStore.save(context, uid, notifications);
        context.getSharedPreferences(HomeActivity.NOTIFICATION_PREFS_PREFIX + uid, Context.MODE_PRIVATE)
                .edit().putLong("last_schedule_reminder_start", startAt)
                .putString("last_schedule_reminder_id", id).apply();

        createChannel(context);
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return;

        Intent open = new Intent(context, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(HomeActivity.EXTRA_TAB, 2)
                .putExtra(HomeActivity.EXTRA_SCHEDULE_ID, scheduleId);
        PendingIntent contentIntent = PendingIntent.getActivity(context, scheduleId.hashCode(), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID) : new Notification.Builder(context);
        builder.setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(context.getString(R.string.notifications_category_schedule))
                .setContentText(context.getString(R.string.notifications_class_reminder, subject, room,
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(startAt))))
                .setStyle(new Notification.BigTextStyle().bigText(
                        context.getString(R.string.notifications_class_reminder, subject, room,
                                DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(startAt)))))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH);
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.notify(id.hashCode(), builder.build());
    }

    private void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.notifications_category_schedule),
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(context.getString(R.string.notifications_reminder_channel_description));
        manager.createNotificationChannel(channel);
    }
}
