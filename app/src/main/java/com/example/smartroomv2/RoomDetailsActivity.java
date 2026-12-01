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
import androidx.annotation.NonNull;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseException;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import java.text.DateFormat;
import java.util.Date;

public class RoomDetailsActivity extends AppCompatActivity {
    static final String EXTRA_ROOM_ID = "com.example.smartroomv2.room.ID";
    static final String EXTRA_ROOM_NUMBER = "com.example.smartroomv2.room.NUMBER";
    static final String EXTRA_SECTION = "com.example.smartroomv2.room.SECTION";

    private Query roomQuery;
    private ValueEventListener listener;
    private boolean lookupByNumber;
    private String homeRoomNumber;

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

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        Intent intent = getIntent();
        String roomId = intent.getStringExtra(EXTRA_ROOM_ID);
        homeRoomNumber = intent.getStringExtra(EXTRA_ROOM_NUMBER);
        lookupByNumber = !TextUtils.isEmpty(homeRoomNumber);
        if (!lookupByNumber && TextUtils.isEmpty(roomId)) {
            showUnavailable();
            return;
        }
        // Keep the existing home room usable before its matching directory record is added.
        if (lookupByNumber) showUnknownHomeRoom();
        try {
            DatabaseReference directory = FirebaseDatabase.getInstance().getReference("classrooms");
            roomQuery = lookupByNumber
                    ? directory.orderByChild("number").equalTo(homeRoomNumber).limitToFirst(2)
                    : directory.child(roomId);
        } catch (DatabaseException | IllegalStateException error) {
            if (!lookupByNumber) showUnavailable();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (roomQuery == null) return;
        listener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (lookupByNumber && snapshot.getChildrenCount() != 1) {
                    showUnknownHomeRoom();
                } else {
                    DataSnapshot room = lookupByNumber ? snapshot.getChildren().iterator().next() : snapshot;
                    if (room.exists() && !RoomSession.field(room, "number").isEmpty()) renderRoom(room);
                    else showUnavailable();
                }
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                if (lookupByNumber) showUnknownHomeRoom();
                else showUnavailable();
            }
        };
        roomQuery.addValueEventListener(listener);
    }

    @Override
    protected void onStop() {
        if (listener != null) {
            roomQuery.removeEventListener(listener);
            listener = null;
        }
        super.onStop();
    }

    private void showUnavailable() {
        findViewById(R.id.roomDetailsContent).setVisibility(View.GONE);
        findViewById(R.id.roomDetailsUnavailable).setVisibility(View.VISIBLE);
    }

    private void showUnknownHomeRoom() {
        findViewById(R.id.roomDetailsUnavailable).setVisibility(View.GONE);
        findViewById(R.id.roomDetailsContent).setVisibility(View.VISIBLE);
        setText(R.id.detailsRoomNumber, homeRoomNumber);
        setText(R.id.detailsLocation, getString(R.string.room_details_location));
        renderSession(RoomSession.unknown(), null);
    }

    private void renderRoom(DataSnapshot room) {
        findViewById(R.id.roomDetailsUnavailable).setVisibility(View.GONE);
        findViewById(R.id.roomDetailsContent).setVisibility(View.VISIBLE);
        setText(R.id.detailsRoomNumber, RoomSession.field(room, "number"));
        String building = RoomSession.field(room, "building");
        setText(R.id.detailsLocation, building.isEmpty() ? getString(R.string.room_details_location)
                : getString(R.string.classroom_location_format, building));
        renderSession(RoomSession.fromRoom(room), RoomSession.wholeNumber(room.child("capacity").getValue()));
    }

    private void renderSession(RoomSession session, Integer capacity) {
        session.showBadge(findViewById(R.id.detailsRoomStatus));
        String section = getIntent().getStringExtra(EXTRA_SECTION);
        TextView sectionView = findViewById(R.id.detailsClassSection);
        sectionView.setVisibility(session.isOccupied() && !TextUtils.isEmpty(section) ? View.VISIBLE : View.GONE);
        if (!TextUtils.isEmpty(section)) {
            sectionView.setText(getString(R.string.room_details_section_format, section));
        }

        TextView instructor = findViewById(R.id.detailsInstructor);
        instructor.setVisibility(session.isOccupied() && !session.professor.isEmpty() ? View.VISIBLE : View.GONE);
        instructor.setText(getString(R.string.classroom_professor_format, session.professor));

        String occupancy = getString(R.string.room_details_occupancy_unknown);
        if (session.isVacant()) {
            occupancy = getString(R.string.classroom_no_session);
        } else if (session.isOccupied() && session.headcount != null) {
            occupancy = getString(R.string.classroom_headcount_format, session.headcount);
        }
        setText(R.id.detailsOccupancy, occupancy);
        setText(R.id.detailsCapacityUnknown, capacity == null
                ? getString(R.string.room_details_capacity_unknown)
                : getString(R.string.classroom_capacity_format, capacity));
        setText(R.id.detailsUpdated, session.updatedAt == null ? getString(R.string.room_details_updated_unknown)
                : getString(R.string.classroom_updated_format,
                        DateFormat.getDateTimeInstance().format(new Date(session.updatedAt))));
    }

    private void setText(int viewId, String value) {
        TextView text = findViewById(viewId);
        text.setText(value);
    }
}
