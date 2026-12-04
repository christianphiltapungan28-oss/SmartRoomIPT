package com.example.smartroomv2;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.List;

public class NotificationCenterActivity extends AppCompatActivity {
    private FirebaseUser user;
    private LinearLayout list;
    private View root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            openSignIn();
            return;
        }
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_notifications);
        root = findViewById(R.id.notificationsRoot);
        boolean light = SmartRoomApplication.isLightTheme(this);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(light);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(light);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
        ((Toolbar) findViewById(R.id.notificationsToolbar)).setNavigationOnClickListener(view -> finish());
        list = findViewById(R.id.notificationsList);

        TextView markAll = new TextView(this);
        markAll.setText(R.string.notifications_mark_all_read);
        markAll.setTextColor(getColor(R.color.home_primary));
        markAll.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        markAll.setTextSize(14);
        markAll.setClickable(true);
        markAll.setFocusable(true);
        markAll.setBackgroundResource(android.R.drawable.list_selector_background);
        markAll.setOnClickListener(view -> {
            List<SmartNotification> items = NotificationStore.load(this, user.getUid());
            for (SmartNotification item : items) item.read = true;
            NotificationStore.save(this, user.getUid(), items);
            render();
        });
        list.addView(markAll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, NotificationViews.dp(this, 44)));
        render();
    }

    private void render() {
        if (list == null || user == null) return;
        list.removeViews(1, Math.max(0, list.getChildCount() - 1));
        List<SmartNotification> items = NotificationStore.visible(
                NotificationStore.load(this, user.getUid()));
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.notifications_empty);
            empty.setTextColor(getColor(R.color.home_muted));
            empty.setTextSize(15);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, NotificationViews.dp(this, 40), 0, NotificationViews.dp(this, 40));
            list.addView(empty);
            return;
        }
        String currentGroup = null;
        for (SmartNotification item : items) {
            String group = NotificationViews.dateHeader(this, item.timestamp);
            if (!group.equals(currentGroup)) {
                currentGroup = group;
                TextView heading = new TextView(this);
                heading.setText(group);
                heading.setTextColor(getColor(R.color.home_muted));
                heading.setTextSize(13);
                heading.setTypeface(null, android.graphics.Typeface.BOLD);
                heading.setPadding(0, NotificationViews.dp(this, 14), 0, NotificationViews.dp(this, 8));
                list.addView(heading);
            }
            View row = NotificationViews.create(this, item, view -> openNotification(item));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = NotificationViews.dp(this, 10);
            list.addView(row, params);
            attachSwipe(row, item);
        }
    }

    private void openNotification(SmartNotification item) {
        List<SmartNotification> items = NotificationStore.load(this, user.getUid());
        SmartNotification stored = NotificationStore.find(items, item.id);
        if (stored != null) {
            stored.read = true;
            NotificationStore.save(this, user.getUid(), items);
        }
        if (!item.roomId.isEmpty()) {
            startActivity(new Intent(this, RoomDetailsActivity.class)
                    .putExtra(RoomDetailsActivity.EXTRA_ROOM_ID, item.roomId));
        } else if (SmartNotification.SCHEDULE.equals(item.category)) {
            startActivity(new Intent(this, HomeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(HomeActivity.EXTRA_TAB, 2)
                    .putExtra(HomeActivity.EXTRA_SCHEDULE_ID, item.scheduleId));
        }
        finish();
    }

    private void attachSwipe(View row, SmartNotification item) {
        final float[] downX = {0};
        row.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) downX[0] = event.getX();
            if (event.getAction() == MotionEvent.ACTION_UP
                    && Math.abs(event.getX() - downX[0]) > NotificationViews.dp(this, 72)) {
                dismiss(item);
                return true;
            }
            return false;
        });
    }

    private void dismiss(SmartNotification item) {
        List<SmartNotification> items = NotificationStore.load(this, user.getUid());
        SmartNotification stored = NotificationStore.find(items, item.id);
        if (stored == null) return;
        boolean wasDismissed = stored.dismissed;
        stored.dismissed = true;
        NotificationStore.save(this, user.getUid(), items);
        render();
        Snackbar.make(root, R.string.notifications_dismissed, Snackbar.LENGTH_LONG)
                .setAction(R.string.notifications_undo, view -> {
                    List<SmartNotification> updated = NotificationStore.load(this, user.getUid());
                    SmartNotification restored = NotificationStore.find(updated, item.id);
                    if (restored != null) restored.dismissed = wasDismissed;
                    NotificationStore.save(this, user.getUid(), updated);
                    render();
                }).show();
    }

    private void openSignIn() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
