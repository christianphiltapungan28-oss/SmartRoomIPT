package com.example.smartroomv2;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class HomeActivity extends AppCompatActivity {
    private ScrollView homeScroll;
    private View homeContent;
    private LinearLayout tabContent;
    private TextView[] tabs;
    private View indicator;
    private int selectedTab;
    private final ActivityResultLauncher<Intent> accountLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() != RESULT_OK || data == null) return;
                int destination = data.getIntExtra(AccountActivity.EXTRA_DESTINATION_TAB, -1);
                if (destination >= 0 && destination < 3) showTab(destination, false);
            });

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
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(true);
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
        indicator = findViewById(R.id.navIndicator);
        tabs = new TextView[] {
                findViewById(R.id.navHome), findViewById(R.id.navSessions),
                findViewById(R.id.navSchedule), findViewById(R.id.navAccount)
        };

        TextView greeting = findViewById(R.id.greetingText);
        String displayName = user.getDisplayName();
        String name = displayName == null ? "" : displayName.trim();
        greeting.setText(name.isEmpty() ? "Welcome!" : "Hello, " + name + "!");
        TextView profile = findViewById(R.id.profileButton);
        String email = user.getEmail();
        String accountName = name.isEmpty() && email != null ? email : name;
        profile.setText(accountName.isEmpty() ? "?" :
                new String(Character.toChars(Character.toUpperCase(accountName.codePointAt(0)))));
        profile.setOnClickListener(view -> openAccount());

        for (int index = 0; index < tabs.length; index++) {
            int tab = index;
            tabs[index].setOnClickListener(view -> {
                if (tab == 3) {
                    openAccount();
                } else {
                    showTab(tab, true);
                }
            });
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
            TextView status = findViewById(R.id.roomStatusText);
            TextView section = findViewById(R.id.classSectionText);
            TextView instructor = findViewById(R.id.professorText);
            TextView occupancy = findViewById(R.id.attendanceText);
            Intent intent = new Intent(this, RoomDetailsActivity.class);
            intent.putExtra(RoomDetailsActivity.EXTRA_ROOM_ID, room.getText().toString());
            intent.putExtra(RoomDetailsActivity.EXTRA_STATUS, status.getText().toString());
            intent.putExtra(RoomDetailsActivity.EXTRA_SECTION, section.getText().toString());
            intent.putExtra(RoomDetailsActivity.EXTRA_INSTRUCTOR, instructor.getText().toString());
            intent.putExtra(RoomDetailsActivity.EXTRA_OCCUPANCY, occupancy.getText().toString());
            startActivity(intent);
        });
        int restoredTab = savedInstanceState == null ? 0 : savedInstanceState.getInt("selectedTab");
        showTab(restoredTab == 3 ? 0 : restoredTab, false);
    }

    private void openAccount() {
        accountLauncher.launch(new Intent(this, AccountActivity.class));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("selectedTab", selectedTab);
    }

    private void showTab(int index, boolean animate) {
        selectedTab = index;
        for (int i = 0; i < tabs.length; i++) {
            boolean active = i == index;
            int color = getColor(active ? R.color.home_primary : R.color.home_muted);
            tabs[i].setSelected(active);
            tabs[i].setTextColor(color);
            tabs[i].setCompoundDrawableTintList(ColorStateList.valueOf(color));
        }

        homeContent.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        tabContent.setVisibility(index == 0 ? View.GONE : View.VISIBLE);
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
        TextView tab = tabs[selectedTab];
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
