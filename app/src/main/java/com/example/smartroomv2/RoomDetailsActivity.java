package com.example.smartroomv2;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class RoomDetailsActivity extends AppCompatActivity {
    static final String EXTRA_ROOM_ID = "com.example.smartroomv2.room.ID";
    static final String EXTRA_STATUS = "com.example.smartroomv2.room.STATUS";
    static final String EXTRA_SECTION = "com.example.smartroomv2.room.SECTION";
    static final String EXTRA_INSTRUCTOR = "com.example.smartroomv2.room.INSTRUCTOR";
    static final String EXTRA_OCCUPANCY = "com.example.smartroomv2.room.OCCUPANCY";

    // Home currently exposes one room and uses its room number as its identifier.
    private static final String HOME_ROOM_ID = "MH 202";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_room_details);

        View root = findViewById(R.id.roomDetailsRoot);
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

        Toolbar toolbar = findViewById(R.id.roomDetailsToolbar);
        toolbar.setNavigationOnClickListener(view -> finish());

        Intent intent = getIntent();
        String roomId = intent.getStringExtra(EXTRA_ROOM_ID);
        if (!HOME_ROOM_ID.equals(roomId)) {
            findViewById(R.id.roomDetailsContent).setVisibility(View.GONE);
            findViewById(R.id.roomDetailsUnavailable).setVisibility(View.VISIBLE);
            return;
        }

        setText(R.id.detailsRoomNumber, roomId);
        String status = readValue(intent, EXTRA_STATUS, R.string.room_details_status_unknown);
        setText(R.id.detailsRoomStatus, status);
        if (!getString(R.string.room_details_in_class).equalsIgnoreCase(status)
                && !getString(R.string.room_details_available).equalsIgnoreCase(status)) {
            TextView badge = findViewById(R.id.detailsRoomStatus);
            badge.setBackgroundTintList(getColorStateList(R.color.home_soft));
            badge.setTextColor(getColor(R.color.home_ink));
        }

        setText(R.id.detailsClassSection, getString(R.string.room_details_section_format,
                readValue(intent, EXTRA_SECTION, R.string.room_details_field_unknown)));
        setText(R.id.detailsInstructor, getString(R.string.room_details_instructor_format,
                readValue(intent, EXTRA_INSTRUCTOR, R.string.room_details_field_unknown)));
        String occupancy = readValue(intent, EXTRA_OCCUPANCY,
                R.string.room_details_occupancy_unknown);
        setText(R.id.detailsOccupancy, occupancy);
        // The Home summary includes both the headcount and the capacity.
        if (!getString(R.string.room_details_occupancy_unknown).equals(occupancy)) {
            findViewById(R.id.detailsCapacityUnknown).setVisibility(View.GONE);
        }
    }

    private String readValue(Intent intent, String key, int fallback) {
        String value = intent.getStringExtra(key);
        return TextUtils.isEmpty(value) || value.trim().isEmpty() ? getString(fallback) : value.trim();
    }

    private void setText(int viewId, String value) {
        TextView text = findViewById(viewId);
        text.setText(value);
    }
}
