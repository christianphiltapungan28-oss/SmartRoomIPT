package com.example.smartroomv2;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.android.material.snackbar.Snackbar;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class HomeActivity extends AppCompatActivity {
    private static final String TAG = "HomeActivity";
    static final String NOTIFICATION_PREFS_PREFIX = "room_notifications_";
    static final String EXTRA_TAB = "com.example.smartroomv2.home.TAB";
    static final String EXTRA_SCHEDULE_ID = "com.example.smartroomv2.home.SCHEDULE_ID";
    private static final int SESSIONS_TAB = 1;
    private static final int SCHEDULE_TAB = 2;
    private static final int ACCOUNT_TAB = 3;

    private ScrollView homeScroll;
    private View homeContent;
    private LinearLayout sessionsContent;
    private SchedulePanel schedulePanel;
    private View[] tabs;
    private View indicator;
    private int selectedTab;
    private View accountContent;
    private AccountPanel accountPanel;
    private ImageButton headerAction;
    private TextView notificationBadge;
    private final List<SmartNotification> roomNotifications = new ArrayList<>();
    private final Map<String, RoomState> previousRoomStates = new HashMap<>();
    private final Set<String> savedRoomIds = new HashSet<>();
    private final List<ScheduledClass> scheduledClasses = new ArrayList<>();
    private DatabaseReference notificationRoomsReference;
    private ValueEventListener notificationRoomsListener;
    private DatabaseReference savedRoomsReference;
    private ValueEventListener savedRoomsListener;
    private DatabaseReference announcementsReference;
    private ValueEventListener announcementsListener;
    private DatabaseReference scheduleReference;
    private ValueEventListener scheduleListener;
    private PopupWindow notificationPopup;
    private boolean hasInitialRoomSnapshot;
    private boolean hasInitialSavedRoomsSnapshot;
    private boolean notificationPermissionRequested;
    private String notificationErrorMessage;
    private String scheduleFingerprint;
    private long lastReminderStartAt;
    private final Handler scheduleHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingScheduleReminder;
    private String pendingReminderId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            openSignIn();
            return;
        }
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_home);
        View root = findViewById(R.id.main);
        boolean lightTheme = SmartRoomApplication.isLightTheme(this);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(lightTheme);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(lightTheme);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
        homeScroll = findViewById(R.id.homeScroll);
        homeContent = findViewById(R.id.homeContent);
        sessionsContent = findViewById(R.id.sessionsContent);
        addSessionCard("ADV 101", "Room 202", R.string.session_ongoing, true);
        addSessionCard("PROG 102", "Room 305", R.string.session_upcoming, false);
        addSessionCard("NET 103", "Room 401", R.string.session_completed, false);
        schedulePanel = new SchedulePanel(this, savedInstanceState);
        accountContent = findViewById(R.id.accountRoot);
        accountPanel = new AccountPanel(this);
        headerAction = findViewById(R.id.notificationsButton);
        notificationBadge = findViewById(R.id.notificationBadge);
        reloadNotifications();
        updateNotificationBadge();
        requestNotificationPermission();
        indicator = findViewById(R.id.navIndicator);
        tabs = new View[] {
                findViewById(R.id.navHome), findViewById(R.id.navSessions),
                findViewById(R.id.navSchedule), findViewById(R.id.navAccount)
        };

        TextView profile = findViewById(R.id.profileButton);
        View.OnClickListener openAccount = view -> showTab(ACCOUNT_TAB, true);
        profile.setOnClickListener(openAccount);
        findViewById(R.id.navAccountLabel).setOnClickListener(openAccount);
        headerAction.setOnClickListener(view -> {
            if (selectedTab == ACCOUNT_TAB) {
                startActivity(new Intent(this, SettingsActivity.class));
            } else {
                showNotificationBubble(view);
            }
        });

        for (int index = 0; index < tabs.length; index++) {
            int tab = index;
            tabs[index].setOnClickListener(view -> showTab(tab, true));
        }
        View navContainer = (View) indicator.getParent();
        navContainer.addOnLayoutChangeListener((view, left, top, right, bottom,
                                                oldLeft, oldTop, oldRight, oldBottom) ->
                positionIndicator(false));

        findViewById(R.id.viewAllButton).setOnClickListener(view -> showTab(2, true));
        findViewById(R.id.classroomsButton).setOnClickListener(view ->
                startActivity(new Intent(this, ClassroomsActivity.class)));
        findViewById(R.id.findRoomButton).setOnClickListener(view -> {
            TextView room = findViewById(R.id.roomNumberText);
            TextView section = findViewById(R.id.classSectionText);
            Intent intent = new Intent(this, RoomDetailsActivity.class);
            intent.putExtra(RoomDetailsActivity.EXTRA_ROOM_NUMBER, room.getText().toString());
            intent.putExtra(RoomDetailsActivity.EXTRA_SECTION, section.getText().toString());
            startActivity(intent);
        });
        int restoredTab = savedInstanceState == null ? requestedTab(getIntent())
                : savedInstanceState.getInt("selectedTab");
        showTab(restoredTab, false);
        if (getIntent().hasExtra(EXTRA_SCHEDULE_ID)) {
            schedulePanel.focusEntry(getIntent().getStringExtra(EXTRA_SCHEDULE_ID));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (headerAction != null && FirebaseAuth.getInstance().getCurrentUser() != null) {
            startRoomNotifications();
            startSavedRoomNotifications();
            startAnnouncementNotifications();
            startScheduleNotifications();
        }
    }

    @Override
    protected void onStop() {
        stopRoomNotifications();
        stopSavedRoomNotifications();
        stopAnnouncementNotifications();
        stopScheduleNotifications();
        if (notificationPopup != null && notificationPopup.isShowing()) {
            notificationPopup.dismiss();
        }
        notificationPopup = null;
        super.onStop();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (tabs != null && intent.hasExtra(EXTRA_TAB)) showTab(requestedTab(intent), true);
        if (schedulePanel != null && intent.hasExtra(EXTRA_SCHEDULE_ID)) {
            schedulePanel.focusEntry(intent.getStringExtra(EXTRA_SCHEDULE_ID));
        }
    }

    private int requestedTab(Intent intent) {
        int tab = intent.getIntExtra(EXTRA_TAB, 0);
        return tab >= 0 && tab < tabs.length ? tab : 0;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            openSignIn();
            return;
        }
        String name = user.getDisplayName() == null ? "" : user.getDisplayName().trim();
        String greeting = name.isEmpty()
                ? getString(R.string.home_greeting_default)
                : getString(R.string.home_greeting, name.split("\\s+", 2)[0]);
        ((TextView) findViewById(R.id.greetingText)).setText(greeting);
        ((TextView) findViewById(R.id.profileButton)).setText(AccountPanel.initials(name, user.getEmail()));
        accountPanel.refreshProfile(user);
        if (selectedTab == SCHEDULE_TAB) schedulePanel.refreshDate();
        if (selectedTab == ACCOUNT_TAB) accountPanel.refreshRole();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("selectedTab", selectedTab);
        if (schedulePanel != null) schedulePanel.saveState(outState);
    }

    private void showTab(int index, boolean animate) {
        boolean openingAccount = index == ACCOUNT_TAB && selectedTab != ACCOUNT_TAB;
        selectedTab = index;
        boolean account = index == ACCOUNT_TAB;
        headerAction.setImageResource(account ? R.drawable.ic_settings_gear : R.drawable.ic_notifications);
        if (account) {
            headerAction.setContentDescription(getString(R.string.settings_title));
            notificationBadge.setVisibility(View.GONE);
        } else {
            updateNotificationBadge();
        }
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setSelected(i == index);
        }

        homeContent.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        boolean sessions = index == SESSIONS_TAB;
        sessionsContent.setVisibility(sessions ? View.VISIBLE : View.GONE);
        applyClassTheme(sessions || index == SCHEDULE_TAB);
        schedulePanel.setVisible(index == SCHEDULE_TAB);
        homeScroll.setVisibility(account ? View.GONE : View.VISIBLE);
        accountContent.setVisibility(account ? View.VISIBLE : View.GONE);
        if (openingAccount && animate) accountPanel.refreshRole();
        if (animate) {
            homeScroll.scrollTo(0, 0);
        }
        positionIndicator(animate);
    }

    private void positionIndicator(boolean animate) {
        View tab = tabs[selectedTab];
        if (tab.getWidth() == 0 || indicator.getWidth() == 0) {
            return;
        }
        View row = (View) tab.getParent();
        float target = row.getLeft() + tab.getLeft()
                + (tab.getWidth() - indicator.getWidth()) / 2f;
        indicator.animate().cancel();
        if (animate && indicator.getVisibility() == View.VISIBLE) {
            indicator.animate().x(target).setDuration(250)
                    .setInterpolator(new AccelerateDecelerateInterpolator()).start();
        } else {
            indicator.setX(target);
            indicator.setVisibility(View.VISIBLE);
        }
    }

    private void applyClassTheme(boolean classTheme) {
        findViewById(R.id.main).setBackgroundResource(
                classTheme ? R.drawable.schedule_background : R.color.home_background);
        findViewById(R.id.homeHeader).setBackgroundColor(
                classTheme ? Color.TRANSPARENT : getColor(R.color.home_background));
        View scrollContent = findViewById(R.id.homeScrollContent);
        scrollContent.setPaddingRelative(
                classTheme ? 0 : getResources().getDimensionPixelSize(R.dimen.home_content_padding),
                classTheme ? 0 : getResources().getDimensionPixelSize(R.dimen.home_content_top_padding),
                classTheme ? 0 : getResources().getDimensionPixelSize(R.dimen.home_content_padding),
                classTheme ? 0 : getResources().getDimensionPixelSize(R.dimen.home_content_padding));
    }

    private void addSessionCard(String name, String room, int status, boolean ongoing) {
        View card = getLayoutInflater().inflate(R.layout.item_schedule_class, sessionsContent, false);
        TextView statusPill = card.findViewById(R.id.scheduleTime);
        statusPill.setText(status);
        statusPill.setMinWidth(0);
        statusPill.setCompoundDrawablesRelativeWithIntrinsicBounds(
                ongoing ? R.drawable.session_active_dot : R.drawable.schedule_clock, 0, 0, 0);
        if (ongoing) {
            statusPill.setBackgroundResource(R.drawable.home_status);
            statusPill.setTextColor(getColor(R.color.home_status_ink));
        }
        ((TextView) card.findViewById(R.id.scheduleClassName)).setText(name);
        ((TextView) card.findViewById(R.id.scheduleRoom)).setText(room);
        card.findViewById(R.id.scheduleInstructor).setVisibility(View.GONE);
        sessionsContent.addView(card);
    }

    private void showNotificationBubble(View anchor) {
        reloadNotifications();
        View popupView = getLayoutInflater().inflate(R.layout.popup_notifications_bubble, null);
        int popupWidth = Math.min(dp(340),
                getResources().getDisplayMetrics().widthPixels - dp(24));
        PopupWindow popupWindow = new PopupWindow(
                popupView,
                popupWidth,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );
        popupWindow.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        popupWindow.setOutsideTouchable(true);
        popupWindow.setElevation(24f);
        notificationPopup = popupWindow;
        popupView.findViewById(R.id.notificationMarkAllRead).setOnClickListener(view -> {
            markNotificationsRead();
            renderNotificationPopup(popupView);
        });
        popupView.findViewById(R.id.notificationViewAll).setOnClickListener(view -> {
            popupWindow.dismiss();
            startActivity(new Intent(this, NotificationCenterActivity.class));
        });
        popupWindow.setOnDismissListener(() -> {
            if (notificationPopup == popupWindow) notificationPopup = null;
        });
        renderNotificationPopup(popupView);
        popupWindow.showAsDropDown(anchor, anchor.getWidth() - popupWidth, dp(8));
    }

    private void startRoomNotifications() {
        if (notificationRoomsListener != null) return;
        previousRoomStates.clear();
        hasInitialRoomSnapshot = false;
        notificationRoomsReference = FirebaseDatabase.getInstance().getReference("classrooms");
        notificationRoomsListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                notificationErrorMessage = null;
                Map<String, RoomState> latestStates = new HashMap<>();
                for (DataSnapshot room : snapshot.getChildren()) {
                    String roomKey = room.getKey();
                    if (roomKey == null) continue;

                    RoomState current = new RoomState(RoomSession.fromRoom(room));
                    RoomState previous = previousRoomStates.get(roomKey);
                    if (hasInitialRoomSnapshot && hasInitialSavedRoomsSnapshot
                            && savedRoomIds.contains(roomKey)) {
                        addRoomChangeNotification(room, previous, current);
                    }
                    latestStates.put(roomKey, current);
                }
                previousRoomStates.clear();
                previousRoomStates.putAll(latestStates);
                hasInitialRoomSnapshot = true;
                refreshNotificationPopup();
            }

            @Override
            public void onCancelled(DatabaseError error) {
                notificationErrorMessage = getString(R.string.notifications_load_error);
                Log.e(TAG, "Could not listen for classroom notifications: " + error.getMessage(),
                        error.toException());
                refreshNotificationPopup();
            }
        };
        notificationRoomsReference.addValueEventListener(notificationRoomsListener);
    }

    private void stopRoomNotifications() {
        if (notificationRoomsReference != null && notificationRoomsListener != null) {
            notificationRoomsReference.removeEventListener(notificationRoomsListener);
        }
        notificationRoomsReference = null;
        notificationRoomsListener = null;
        previousRoomStates.clear();
        hasInitialRoomSnapshot = false;
    }

    private void startSavedRoomNotifications() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || savedRoomsListener != null) return;
        savedRoomIds.clear();
        hasInitialSavedRoomsSnapshot = false;
        savedRoomsReference = FirebaseDatabase.getInstance().getReference("users")
                .child(user.getUid()).child("savedClassrooms");
        savedRoomsListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                Set<String> latest = new HashSet<>();
                for (DataSnapshot room : snapshot.getChildren()) {
                    if (Boolean.TRUE.equals(room.getValue()) && room.getKey() != null) {
                        latest.add(room.getKey());
                    }
                }
                savedRoomIds.clear();
                savedRoomIds.addAll(latest);
                hasInitialSavedRoomsSnapshot = true;
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Could not read saved classrooms: " + error.getMessage(), error.toException());
            }
        };
        savedRoomsReference.addValueEventListener(savedRoomsListener);
    }

    private void stopSavedRoomNotifications() {
        if (savedRoomsReference != null && savedRoomsListener != null) {
            savedRoomsReference.removeEventListener(savedRoomsListener);
        }
        savedRoomsReference = null;
        savedRoomsListener = null;
        savedRoomIds.clear();
        hasInitialSavedRoomsSnapshot = false;
    }

    private void startAnnouncementNotifications() {
        if (announcementsListener != null) return;
        announcementsReference = FirebaseDatabase.getInstance().getReference("announcements");
        announcementsListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                notificationErrorMessage = null;
                for (DataSnapshot announcement : snapshot.getChildren()) {
                    if (Boolean.FALSE.equals(announcement.child("active").getValue())) continue;
                    String id = announcement.getKey();
                    if (id == null) continue;
                    String title = RoomSession.field(announcement, "title");
                    String message = RoomSession.field(announcement, "message");
                    Long published = number(announcement.child("publishedAt").getValue());
                    Long updated = number(announcement.child("updatedAt").getValue());
                    long timestamp = published != null ? published
                            : updated != null ? updated : System.currentTimeMillis();
                    String itemId = "announcement:" + id + (updated == null ? "" : ":" + updated);
                    addNotification(new SmartNotification(itemId, SmartNotification.UPDATE,
                            title.isEmpty() ? getString(R.string.notifications_category_update) : title,
                            message.isEmpty() ? getString(R.string.notifications_announcement_unavailable) : message,
                            timestamp, false, false, "", ""));
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                notificationErrorMessage = getString(R.string.notifications_load_error);
                Log.e(TAG, "Could not read announcements: " + error.getMessage(), error.toException());
                refreshNotificationPopup();
            }
        };
        announcementsReference.addValueEventListener(announcementsListener);
    }

    private void stopAnnouncementNotifications() {
        if (announcementsReference != null && announcementsListener != null) {
            announcementsReference.removeEventListener(announcementsListener);
        }
        announcementsReference = null;
        announcementsListener = null;
    }

    private void startScheduleNotifications() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || scheduleListener != null) return;
        scheduleReference = FirebaseDatabase.getInstance().getReference("users")
                .child(user.getUid()).child("schedule");
        scheduleListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                scheduledClasses.clear();
                for (DataSnapshot entry : snapshot.getChildren()) {
                    ScheduledClass scheduledClass = ScheduledClass.from(entry);
                    if (scheduledClass != null) scheduledClasses.add(scheduledClass);
                }
                scheduledClasses.sort((first, second) -> first.id.compareTo(second.id));
                String fingerprint = scheduleFingerprint(scheduledClasses);
                if (scheduleFingerprint != null && !scheduleFingerprint.equals(fingerprint)) {
                    if (pendingReminderId != null) removeNotification(pendingReminderId);
                    pendingReminderId = null;
                    lastReminderStartAt = 0;
                    FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
                    if (current != null) {
                        getSharedPreferences(NOTIFICATION_PREFS_PREFIX + current.getUid(), MODE_PRIVATE)
                                .edit().remove("last_schedule_reminder_start")
                                .remove("last_schedule_reminder_id").apply();
                    }
                }
                scheduleFingerprint = fingerprint;
                FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
                if (current != null) {
                    getSharedPreferences(NOTIFICATION_PREFS_PREFIX + current.getUid(), MODE_PRIVATE)
                            .edit().putString("schedule_fingerprint", fingerprint).apply();
                }
                List<SchedulePanel.RemoteClass> remote = new ArrayList<>();
                for (ScheduledClass entry : scheduledClasses) {
                    remote.add(new SchedulePanel.RemoteClass(entry.id, entry.subject, entry.room,
                            entry.days, entry.hour * 60 + entry.minute));
                }
                schedulePanel.setRemoteClasses(remote);
                if (getIntent().hasExtra(EXTRA_SCHEDULE_ID)) {
                    schedulePanel.focusEntry(getIntent().getStringExtra(EXTRA_SCHEDULE_ID));
                }
                rescheduleNextClassReminder();
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Could not read class schedule: " + error.getMessage(), error.toException());
            }
        };
        scheduleReference.addValueEventListener(scheduleListener);
    }

    private void stopScheduleNotifications() {
        if (scheduleReference != null && scheduleListener != null) {
            scheduleReference.removeEventListener(scheduleListener);
        }
        scheduleReference = null;
        scheduleListener = null;
        if (pendingScheduleReminder != null) scheduleHandler.removeCallbacks(pendingScheduleReminder);
        pendingScheduleReminder = null;
    }

    private void rescheduleNextClassReminder() {
        if (pendingScheduleReminder != null) scheduleHandler.removeCallbacks(pendingScheduleReminder);
        pendingScheduleReminder = null;
        ScheduleOccurrence next = findNextScheduleOccurrence();
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (next == null) {
            if (user != null) ClassReminderScheduler.cancel(this, user.getUid());
            return;
        }
        if (user != null) {
            ClassReminderScheduler.schedule(this, user.getUid(), next.entry.id, next.entry.subject,
                    next.entry.room, next.startAt);
        }
        long delay = Math.max(0, next.startAt - 15 * 60_000L - System.currentTimeMillis());
        pendingScheduleReminder = () -> {
            pendingScheduleReminder = null;
            String start = android.text.format.DateFormat.getTimeFormat(this)
                    .format(next.startAt);
            String subject = next.entry.subject.isEmpty()
                    ? getString(R.string.notifications_schedule_unavailable) : next.entry.subject;
            String room = next.entry.room.isEmpty()
                    ? getString(R.string.notifications_room_unavailable) : next.entry.room;
            String body = getString(R.string.notifications_class_reminder, subject, room, start);
            String id = "schedule:" + next.entry.id + ":" + next.startAt;
            pendingReminderId = id;
            lastReminderStartAt = next.startAt;
            FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
            if (current != null) {
                getSharedPreferences(NOTIFICATION_PREFS_PREFIX + current.getUid(), MODE_PRIVATE)
                        .edit().putLong("last_schedule_reminder_start", lastReminderStartAt)
                        .putString("last_schedule_reminder_id", id).apply();
            }
            addNotification(new SmartNotification(id, SmartNotification.SCHEDULE,
                    getString(R.string.notifications_category_schedule), body,
                    System.currentTimeMillis(), false, false, "", next.entry.id));
            rescheduleNextClassReminder();
        };
        scheduleHandler.postDelayed(pendingScheduleReminder, delay);
    }

    private String scheduleFingerprint(List<ScheduledClass> entries) {
        StringBuilder value = new StringBuilder();
        for (ScheduledClass entry : entries) {
            value.append(entry.id).append('|').append(entry.subject).append('|')
                    .append(entry.room).append('|').append(entry.hour).append(':')
                    .append(entry.minute).append('|');
            for (int day = Calendar.SUNDAY; day <= Calendar.SATURDAY; day++) {
                if (entry.days.contains(day)) value.append(day).append(',');
            }
            value.append(';');
        }
        return value.toString();
    }

    private ScheduleOccurrence findNextScheduleOccurrence() {
        long now = System.currentTimeMillis();
        ScheduleOccurrence best = null;
        for (ScheduledClass entry : scheduledClasses) {
            for (int offset = 0; offset <= 7; offset++) {
                Calendar start = Calendar.getInstance();
                start.set(Calendar.HOUR_OF_DAY, entry.hour);
                start.set(Calendar.MINUTE, entry.minute);
                start.set(Calendar.SECOND, 0);
                start.set(Calendar.MILLISECOND, 0);
                start.add(Calendar.DAY_OF_YEAR, offset);
                if (!entry.days.contains(start.get(Calendar.DAY_OF_WEEK))
                        || start.getTimeInMillis() <= now
                        || start.getTimeInMillis() == lastReminderStartAt) {
                    continue;
                }
                if (best == null || start.getTimeInMillis() < best.startAt) {
                    best = new ScheduleOccurrence(entry, start.getTimeInMillis());
                }
                break;
            }
        }
        return best;
    }

    private void addRoomChangeNotification(DataSnapshot room, RoomState previous, RoomState current) {
        if (previous == null || previous.hasSameSession(current)
                || !previous.isOccupied() || !current.isVacant()) return;
        String roomNumber = RoomSession.field(room, "number");
        if (roomNumber.isEmpty()) roomNumber = getString(R.string.notifications_room_unavailable);
        long timestamp = current.updatedAt == null ? System.currentTimeMillis() : current.updatedAt;
        addNotification(new SmartNotification("room-vacant:" + room.getKey() + ":" + timestamp,
                SmartNotification.CLASSROOM, getString(R.string.notifications_category_classroom),
                getString(R.string.notifications_room_available, roomNumber), timestamp,
                false, false, room.getKey(), ""));
    }

    private void addNotification(SmartNotification notification) {
        if (!NotificationStore.addIfMissing(roomNotifications, notification)) return;
        saveRoomNotifications();
        updateNotificationBadge();
        refreshNotificationPopup();
    }

    private void reloadNotifications() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        roomNotifications.clear();
        roomNotifications.addAll(NotificationStore.load(this, user.getUid()));
        android.content.SharedPreferences preferences = getSharedPreferences(
                NOTIFICATION_PREFS_PREFIX + user.getUid(), MODE_PRIVATE);
        lastReminderStartAt = preferences.getLong("last_schedule_reminder_start", 0L);
        pendingReminderId = preferences.getString("last_schedule_reminder_id", null);
        scheduleFingerprint = preferences.getString("schedule_fingerprint", null);
        updateNotificationBadge();
        refreshNotificationPopup();
    }

    private void saveRoomNotifications() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        NotificationStore.save(this, user.getUid(), roomNotifications);
    }

    private void markNotificationsRead() {
        for (SmartNotification notification : roomNotifications) notification.read = true;
        saveRoomNotifications();
        updateNotificationBadge();
    }

    private void updateNotificationBadge() {
        if (notificationBadge == null) return;
        int unread = NotificationStore.unreadCount(roomNotifications);
        boolean showBadge = selectedTab != ACCOUNT_TAB && unread > 0;
        notificationBadge.setVisibility(showBadge ? View.VISIBLE : View.GONE);
        if (showBadge) {
            notificationBadge.setText(unread > 9 ? "9+" : String.valueOf(unread));
        }
        headerAction.setContentDescription(selectedTab == ACCOUNT_TAB
                ? getString(R.string.settings_title)
                : unread == 0 ? getString(R.string.notifications_title)
                : getString(R.string.notifications_unread, unread));
    }

    private void refreshNotificationPopup() {
        if (notificationPopup == null || !notificationPopup.isShowing()) return;
        View popupView = notificationPopup.getContentView();
        if (popupView != null) renderNotificationPopup(popupView);
    }

    private void renderNotificationPopup(View popupView) {
        TextView error = popupView.findViewById(R.id.notificationError);
        TextView empty = popupView.findViewById(R.id.notificationEmpty);
        View scroll = popupView.findViewById(R.id.notificationScroll);
        LinearLayout items = popupView.findViewById(R.id.notificationItems);
        items.removeAllViews();

        boolean hasError = notificationErrorMessage != null;
        error.setText(hasError ? notificationErrorMessage : "");
        error.setVisibility(hasError ? View.VISIBLE : View.GONE);
        List<SmartNotification> visible = NotificationStore.visible(roomNotifications);
        empty.setVisibility(!hasError && visible.isEmpty() ? View.VISIBLE : View.GONE);
        scroll.setVisibility(!hasError && !visible.isEmpty() ? View.VISIBLE : View.GONE);
        if (hasError) return;

        for (int index = 0; index < Math.min(3, visible.size()); index++) {
            SmartNotification notification = visible.get(index);
            View row = NotificationViews.create(this, notification, view -> openNotification(notification));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(8);
            items.addView(row, params);
            attachNotificationSwipe(row, notification);
        }
    }

    private void openNotification(SmartNotification notification) {
        SmartNotification stored = NotificationStore.find(roomNotifications, notification.id);
        if (stored != null) {
            stored.read = true;
            saveRoomNotifications();
            updateNotificationBadge();
        }
        if (!notification.roomId.isEmpty()) {
            startActivity(new Intent(this, RoomDetailsActivity.class)
                    .putExtra(RoomDetailsActivity.EXTRA_ROOM_ID, notification.roomId));
        } else if (SmartNotification.SCHEDULE.equals(notification.category)) {
            startActivity(new Intent(this, HomeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(EXTRA_TAB, SCHEDULE_TAB)
                    .putExtra(EXTRA_SCHEDULE_ID, notification.scheduleId));
        }
        if (notificationPopup != null) notificationPopup.dismiss();
    }

    private void attachNotificationSwipe(View row, SmartNotification notification) {
        final float[] downX = {0};
        row.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) downX[0] = event.getX();
            if (event.getAction() == MotionEvent.ACTION_UP
                    && Math.abs(event.getX() - downX[0]) > dp(72)) {
                dismissNotification(notification);
                return true;
            }
            return false;
        });
    }

    private void dismissNotification(SmartNotification notification) {
        SmartNotification stored = NotificationStore.find(roomNotifications, notification.id);
        if (stored == null) return;
        boolean oldValue = stored.dismissed;
        stored.dismissed = true;
        saveRoomNotifications();
        updateNotificationBadge();
        refreshNotificationPopup();
        Snackbar.make(findViewById(R.id.main), R.string.notifications_dismissed, Snackbar.LENGTH_LONG)
                .setAction(R.string.notifications_undo, view -> {
                    SmartNotification restored = NotificationStore.find(roomNotifications, notification.id);
                    if (restored != null) restored.dismissed = oldValue;
                    saveRoomNotifications();
                    updateNotificationBadge();
                    refreshNotificationPopup();
                }).show();
    }

    private void removeNotification(String id) {
        SmartNotification stored = NotificationStore.find(roomNotifications, id);
        if (stored != null) {
            roomNotifications.remove(stored);
            saveRoomNotifications();
            updateNotificationBadge();
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33 || notificationPermissionRequested) return;
        notificationPermissionRequested = true;
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1001);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static Long number(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private static final class ScheduledClass {
        final String id;
        final String subject;
        final String room;
        final Set<Integer> days;
        final int hour;
        final int minute;

        private ScheduledClass(String id, String subject, String room, Set<Integer> days, int hour, int minute) {
            this.id = id;
            this.subject = subject;
            this.room = room;
            this.days = days;
            this.hour = hour;
            this.minute = minute;
        }

        static ScheduledClass from(DataSnapshot snapshot) {
            if (Boolean.FALSE.equals(snapshot.child("active").getValue())) return null;
            String id = snapshot.getKey();
            String subject = RoomSession.field(snapshot, "subject");
            String room = RoomSession.field(snapshot, "room");
            String startTime = RoomSession.field(snapshot, "startTime");
            String[] time = startTime.split(":");
            if (id == null || time.length != 2) return null;
            int hour;
            int minute;
            try {
                hour = Integer.parseInt(time[0]);
                minute = Integer.parseInt(time[1]);
            } catch (NumberFormatException exception) {
                return null;
            }
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return null;
            Set<Integer> days = new HashSet<>();
            for (DataSnapshot day : snapshot.child("days").getChildren()) {
                addDay(days, String.valueOf(day.getValue()));
            }
            Object rawDays = snapshot.child("days").getValue();
            if (rawDays instanceof String) {
                for (String day : ((String) rawDays).split("[, ]+")) addDay(days, day);
            }
            return days.isEmpty() ? null : new ScheduledClass(id, subject, room, days, hour, minute);
        }

        private static void addDay(Set<Integer> days, String value) {
            switch (value.trim().toUpperCase(Locale.ROOT)) {
                case "SUN": days.add(Calendar.SUNDAY); break;
                case "MON": days.add(Calendar.MONDAY); break;
                case "TUE": case "TUESDAY": days.add(Calendar.TUESDAY); break;
                case "WED": days.add(Calendar.WEDNESDAY); break;
                case "THU": case "THURSDAY": days.add(Calendar.THURSDAY); break;
                case "FRI": days.add(Calendar.FRIDAY); break;
                case "SAT": days.add(Calendar.SATURDAY); break;
                default: break;
            }
        }
    }

    private static final class ScheduleOccurrence {
        final ScheduledClass entry;
        final long startAt;

        ScheduleOccurrence(ScheduledClass entry, long startAt) {
            this.entry = entry;
            this.startAt = startAt;
        }
    }

    private static final class RoomState {
        final String status;
        final Integer headcount;
        final String professor;
        final String subject;
        final Integer startMinute;
        final Integer endMinute;
        final Long updatedAt;

        RoomState(RoomSession session) {
            status = session.status;
            headcount = session.headcount;
            professor = session.professor;
            subject = session.subject;
            startMinute = session.startMinute;
            endMinute = session.endMinute;
            updatedAt = session.updatedAt;
        }

        boolean isOccupied() {
            return RoomSession.OCCUPIED.equals(status);
        }

        boolean isVacant() {
            return RoomSession.VACANT.equals(status);
        }

        boolean hasSameSession(RoomState other) {
            return Objects.equals(status, other.status)
                    && Objects.equals(headcount, other.headcount)
                    && Objects.equals(professor, other.professor)
                    && Objects.equals(subject, other.subject)
                    && Objects.equals(startMinute, other.startMinute)
                    && Objects.equals(endMinute, other.endMinute)
                    && Objects.equals(updatedAt, other.updatedAt);
        }

        String details(HomeActivity activity) {
            List<String> details = new ArrayList<>();
            if (!subject.isEmpty()) details.add(subject);
            if (!professor.isEmpty()) details.add(professor);
            if (headcount != null) {
                details.add(activity.getString(R.string.notification_headcount, headcount));
            }
            return android.text.TextUtils.join(" · ", details);
        }
    }

    private void openSignIn() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }



}
