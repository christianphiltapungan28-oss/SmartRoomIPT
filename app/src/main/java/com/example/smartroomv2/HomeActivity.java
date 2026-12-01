package com.example.smartroomv2;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class HomeActivity extends AppCompatActivity {
    static final String EXTRA_TAB = "com.example.smartroomv2.home.TAB";
    private static final int ACCOUNT_TAB = 3;

    private ScrollView homeScroll;
    private View homeContent;
    private LinearLayout tabContent;
    private View[] tabs;
    private View indicator;
    private int selectedTab;
    private View accountContent;
    private AccountPanel accountPanel;
    private ImageButton headerAction;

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
        tabContent = findViewById(R.id.tabContent);
        accountContent = findViewById(R.id.accountRoot);
        accountPanel = new AccountPanel(this);
        headerAction = findViewById(R.id.notificationsButton);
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
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.notifications_title)
                        .setMessage(R.string.notifications_empty)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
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
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (tabs != null && intent.hasExtra(EXTRA_TAB)) showTab(requestedTab(intent), true);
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
        ((TextView) findViewById(R.id.greetingText)).setText(name.isEmpty() ? "Welcome!" : "Hello, " + name + "!");
        ((TextView) findViewById(R.id.profileButton)).setText(AccountPanel.initials(name, user.getEmail()));
        accountPanel.refreshProfile(user);
        if (selectedTab == ACCOUNT_TAB) accountPanel.refreshRole();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("selectedTab", selectedTab);
    }

    private void showTab(int index, boolean animate) {
        boolean openingAccount = index == ACCOUNT_TAB && selectedTab != ACCOUNT_TAB;
        selectedTab = index;
        boolean account = index == ACCOUNT_TAB;
        headerAction.setImageResource(account ? R.drawable.ic_settings_gear : R.drawable.ic_notifications);
        headerAction.setContentDescription(getString(account ? R.string.settings_title : R.string.notifications_title));
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setSelected(i == index);
        }

        homeContent.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        tabContent.setVisibility(index == 1 || index == 2 ? View.VISIBLE : View.GONE);
        homeScroll.setVisibility(account ? View.GONE : View.VISIBLE);
        accountContent.setVisibility(account ? View.VISIBLE : View.GONE);
        if (openingAccount && animate) accountPanel.refreshRole();
        tabContent.removeAllViews();
        if (animate) {
            homeScroll.scrollTo(0, 0);
        }
        switch (index) {
            case 1:
                addText("Classroom Sessions", 22);
                addText("ADV 101 · Ongoing · Room 202", 16);
                addText("PROG 102 · Upcoming · Room 305", 16);
                addText("NET 103 · Completed · Room 401", 16);
                break;
            case 2:
                addText("Class Schedule", 22);
                addText("ADV 101 · MWF · 8:00–9:30 AM · Room 202", 16);
                addText("PROG 102 · TTh · 10:00–11:30 AM · Room 305", 16);
                addText("NET 103 · MWF · 1:00–2:30 PM · Room 401", 16);
                break;
            default:
                break;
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

    private void addText(String text, int size) {
        TextView item = new TextView(this);
        item.setText(text);
        item.setTextSize(size);
        item.setTextColor(getColor(R.color.home_ink));
        tabContent.addView(item);
    }

    private void openSignIn() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }



}
