package com.example.smartroomv2;

import android.content.Context;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.List;

final class NotificationStore {
    private static final String TAG = "NotificationStore";
    private static final int MAX_ITEMS = 200;
    private static final String ITEMS_KEY = "items";

    private NotificationStore() {}

    static List<SmartNotification> load(Context context, String uid) {
        String json = context.getSharedPreferences(HomeActivity.NOTIFICATION_PREFS_PREFIX + uid,
                Context.MODE_PRIVATE).getString(ITEMS_KEY, "[]");
        List<SmartNotification> result = new ArrayList<>();
        try {
            JSONArray values = new JSONArray(json);
            for (int index = 0; index < values.length(); index++) {
                result.add(SmartNotification.fromJson(values.getJSONObject(index), index));
            }
        } catch (JSONException exception) {
            Log.e(TAG, "Could not read saved notifications", exception);
        }
        return result;
    }

    static void save(Context context, String uid, List<SmartNotification> items) {
        JSONArray values = new JSONArray();
        int end = Math.min(items.size(), MAX_ITEMS);
        for (int index = 0; index < end; index++) {
            try {
                values.put(items.get(index).toJson());
            } catch (JSONException exception) {
                Log.e(TAG, "Could not save a notification", exception);
            }
        }
        context.getSharedPreferences(HomeActivity.NOTIFICATION_PREFS_PREFIX + uid,
                Context.MODE_PRIVATE).edit().putString(ITEMS_KEY, values.toString()).apply();
    }

    static boolean addIfMissing(List<SmartNotification> items, SmartNotification candidate) {
        if (find(items, candidate.id) != null) return false;
        items.add(0, candidate);
        if (items.size() > MAX_ITEMS) items.subList(MAX_ITEMS, items.size()).clear();
        return true;
    }

    static SmartNotification find(List<SmartNotification> items, String id) {
        for (SmartNotification item : items) {
            if (item.id.equals(id)) return item;
        }
        return null;
    }

    static int unreadCount(List<SmartNotification> items) {
        int count = 0;
        for (SmartNotification item : items) {
            if (!item.read && !item.dismissed) count++;
        }
        return count;
    }

    static List<SmartNotification> visible(List<SmartNotification> items) {
        List<SmartNotification> visible = new ArrayList<>();
        for (SmartNotification item : items) {
            if (!item.dismissed) visible.add(item);
        }
        return visible;
    }
}
