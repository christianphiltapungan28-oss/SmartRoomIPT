package com.example.smartroomv2;

import android.content.Context;
import android.graphics.Typeface;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;

final class NotificationViews {
    private NotificationViews() {}

    static View create(Context context, SmartNotification notification, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_notification_item);
        row.setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 12));
        row.setClickable(listener != null);
        row.setFocusable(listener != null);
        if (listener != null) row.setOnClickListener(listener);

        ImageView icon = new ImageView(context);
        icon.setImageResource(notification.iconResource());
        icon.setColorFilter(context.getColor(R.color.home_primary));
        icon.setBackgroundResource(R.drawable.notification_icon_surface);
        icon.setPadding(dp(context, 9), dp(context, 9), dp(context, 9), dp(context, 9));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(context, 40), dp(context, 40));
        iconParams.gravity = Gravity.TOP;
        row.addView(icon, iconParams);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        contentParams.setMargins(dp(context, 12), 0, dp(context, 8), 0);
        row.addView(content, contentParams);

        TextView title = new TextView(context);
        title.setText(notification.title);
        title.setTextColor(context.getColor(R.color.home_ink));
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(title);

        TextView message = new TextView(context);
        message.setText(notification.message);
        message.setTextColor(context.getColor(R.color.home_muted));
        message.setTextSize(13);
        message.setMaxLines(2);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.topMargin = dp(context, 3);
        content.addView(message, messageParams);

        TextView timestamp = new TextView(context);
        timestamp.setText(relativeTime(context, notification.timestamp));
        timestamp.setTextColor(context.getColor(R.color.home_muted));
        timestamp.setTextSize(11);
        LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        timeParams.topMargin = dp(context, 5);
        content.addView(timestamp, timeParams);

        View unreadDot = new View(context);
        int dotSize = dp(context, 9);
        unreadDot.setBackgroundResource(R.drawable.bg_notification_unread_dot);
        unreadDot.setVisibility(!notification.read && !notification.dismissed ? View.VISIBLE : View.INVISIBLE);
        row.addView(unreadDot, new LinearLayout.LayoutParams(dotSize, dotSize));
        return row;
    }

    static String relativeTime(Context context, long timestamp) {
        long now = System.currentTimeMillis();
        if (timestamp <= now && now - timestamp < DateUtils.HOUR_IN_MILLIS) {
            long minutes = Math.max(1, (now - timestamp) / DateUtils.MINUTE_IN_MILLIS);
            return context.getString(R.string.notifications_minutes_ago, minutes);
        }
        Calendar nowCalendar = Calendar.getInstance();
        Calendar itemCalendar = Calendar.getInstance();
        itemCalendar.setTimeInMillis(timestamp);
        if (sameDay(nowCalendar, itemCalendar)) {
            return context.getString(R.string.notifications_today,
                    DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(timestamp)));
        }
        nowCalendar.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(nowCalendar, itemCalendar)) {
            return context.getString(R.string.notifications_yesterday,
                    DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(timestamp)));
        }
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(timestamp));
    }

    static String dateHeader(Context context, long timestamp) {
        Calendar now = Calendar.getInstance();
        Calendar item = Calendar.getInstance();
        item.setTimeInMillis(timestamp);
        if (sameDay(now, item)) return context.getString(R.string.notifications_today_header);
        now.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(now, item)) return context.getString(R.string.notifications_yesterday_header);
        return DateFormat.getDateInstance(DateFormat.FULL).format(new Date(timestamp));
    }

    private static boolean sameDay(Calendar first, Calendar second) {
        return first.get(Calendar.ERA) == second.get(Calendar.ERA)
                && first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
                && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
