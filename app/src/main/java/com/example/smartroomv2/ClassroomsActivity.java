package com.example.smartroomv2;

import android.content.Intent;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseException;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Query;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;
import static com.example.smartroomv2.RoomSession.field;

public class ClassroomsActivity extends AppCompatActivity {
    static final String EXTRA_MANAGE = "com.example.smartroomv2.classrooms.MANAGE";

    private final List<DataSnapshot> rooms = new ArrayList<>();
    private DatabaseReference directory;
    private ValueEventListener listener;
    private Query roomsQuery;
    private EditText search;
    private LinearLayout rows;
    private TextView status;
    private boolean manage;
    private boolean loaded;
    private String professorName = "";
    private String statusFilter = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            finish();
            return;
        }

        setContentView(R.layout.activity_classrooms);
        configureScreen();
        search = findViewById(R.id.classroomSearch);
        rows = findViewById(R.id.classroomRows);
        status = findViewById(R.id.classroomStatus);
        Button filter = findViewById(R.id.classroomFilter);
        filter.setOnClickListener(view -> {
            String[] labels = getResources().getStringArray(R.array.classroom_filters);
            String[] filters = {"", RoomSession.OCCUPIED, RoomSession.VACANT};
            new AlertDialog.Builder(this).setTitle(R.string.classroom_filter_title)
                    .setItems(labels, (dialog, index) -> {
                        statusFilter = filters[index];
                        filter.setText(labels[index]);
                        if (loaded) render();
                    }).show();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (loaded) render();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        if (!getIntent().getBooleanExtra(EXTRA_MANAGE, false)) {
            setupDirectoryNavigation();
            loadRooms();
            return;
        }

        ((Toolbar) findViewById(R.id.classroomsToolbar)).setTitle("Manage Classrooms");
        findViewById(R.id.classroomsLogo).setVisibility(View.GONE);
        user.getIdToken(true).addOnCompleteListener(task -> {
            FirebaseUser current = auth.getCurrentUser();
            if (isFinishing() || isDestroyed() || current == null || !user.getUid().equals(current.getUid())) return;
            if (!task.isSuccessful() || !AccountPanel.canManage(task.getResult().getClaims())) {
                status.setText("Classroom management access unavailable.");
                return;
            }
            manage = true;
            if ("professor".equals(task.getResult().getClaims().get("role"))
                    && current.getDisplayName() != null) {
                professorName = current.getDisplayName().trim();
            }
            loadRooms();
        });
    }

    private void loadRooms() {
        try {
            directory = FirebaseDatabase.getInstance().getReference("classrooms");
        } catch (DatabaseException | IllegalStateException exception) {
            status.setText("The classroom database is unavailable.");
            return;
        }
        View add = findViewById(R.id.addClassroom);
        add.setOnClickListener(view -> editRoom(null));
        add.setVisibility(manage ? View.VISIBLE : View.GONE);
        listener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                rooms.clear();
                for (DataSnapshot room : snapshot.getChildren()) rooms.add(room);
                loaded = true;
                render();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                loaded = false;
                rows.removeAllViews();
                add.setVisibility(View.GONE);
                status.setVisibility(View.VISIBLE);
                status.setText("Could not load classrooms.");
            }
        };
        roomsQuery = directory.orderByChild("number");
        roomsQuery.addValueEventListener(listener);
    }

    @Override
    protected void onDestroy() {
        if (roomsQuery != null) roomsQuery.removeEventListener(listener);
        super.onDestroy();
    }

    private void render() {
        rows.removeAllViews();
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        for (DataSnapshot room : rooms) {
            String number = field(room, "number");
            String building = field(room, "building");
            if (number.isEmpty() || !(number + " " + building).toLowerCase(Locale.ROOT).contains(query)) continue;
            RoomSession session = RoomSession.fromRoom(room);
            if (!matchesFilter(session)) continue;
            View row = getLayoutInflater().inflate(R.layout.item_classroom, rows, false);
            ((TextView) row.findViewById(R.id.classroomNumber)).setText(number);
            TextView location = row.findViewById(R.id.classroomBuilding);
            location.setText(building.isEmpty() ? "Building unavailable" : building);
            session.showBadge(row.findViewById(R.id.classroomBadge));
            TextView subject = row.findViewById(R.id.classroomSubject);
            if (session.isOccupied()) {
                subject.setText(session.subjectAndTime(this));
                subject.setVisibility(View.VISIBLE);
            }
            TextView professor = row.findViewById(R.id.classroomProfessor);
            professor.setVisibility(session.isOccupied() && !session.professor.isEmpty() ? View.VISIBLE : View.GONE);
            professor.setText(getString(R.string.classroom_professor_format, session.professor));
            TextView count = row.findViewById(R.id.classroomHeadcount);
            count.setVisibility(session.isOccupied() ? View.VISIBLE : View.GONE);
            Integer capacity = RoomSession.wholeNumber(room.child("capacity").getValue());
            if (session.headcount == null) {
                count.setText(R.string.room_details_occupancy_unknown);
            } else {
                count.setText(capacity == null
                        ? getString(R.string.classroom_headcount_format, session.headcount)
                        : getString(R.string.classroom_headcount_capacity_format, session.headcount, capacity));
            }
            ((TextView) row.findViewById(R.id.classroomUpdated)).setText(session.lastUpdated(this));
            row.setOnClickListener(view -> {
                if (manage) editSession(room, session, capacity);
                else startActivity(new Intent(this, RoomDetailsActivity.class)
                        .putExtra(RoomDetailsActivity.EXTRA_ROOM_ID, room.getKey()));
            });
            rows.addView(row);
        }
        boolean empty = rows.getChildCount() == 0;
        status.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) status.setText(query.isEmpty() && statusFilter.isEmpty()
                ? "No classrooms yet." : "No matching classrooms.");
    }

    private boolean matchesFilter(RoomSession session) {
        return statusFilter.isEmpty() || statusFilter.equals(session.status);
    }

    private void setupDirectoryNavigation() {
        findViewById(R.id.classroomNavigation).setVisibility(View.VISIBLE);
        findViewById(R.id.directoryCurrent).setSelected(true);
        findViewById(R.id.directoryClasses).setOnClickListener(view -> openHomeTab(1));
        findViewById(R.id.directorySchedule).setOnClickListener(view -> openHomeTab(2));
    }

    private void openHomeTab(int tab) {
        startActivity(new Intent(this, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(HomeActivity.EXTRA_TAB, tab));
    }

    private void editSession(DataSnapshot room, RoomSession session, Integer capacity) {
        View form = getLayoutInflater().inflate(R.layout.dialog_room_session, null);
        RadioGroup choices = form.findViewById(R.id.sessionStatus);
        View fields = form.findViewById(R.id.occupiedSessionFields);
        EditText headcount = form.findViewById(R.id.sessionHeadcount);
        EditText professor = form.findViewById(R.id.sessionProfessor);
        EditText subject = form.findViewById(R.id.sessionSubject);
        Button start = form.findViewById(R.id.sessionStart);
        Button end = form.findViewById(R.id.sessionEnd);
        int[] times = {
            session.isOccupied() && session.startMinute != null ? session.startMinute : -1,
            session.isOccupied() && session.endMinute != null ? session.endMinute : -1
        };
        updateTimeButton(start, R.string.classroom_start_time, times[0]);
        updateTimeButton(end, R.string.classroom_end_time, times[1]);
        start.setOnClickListener(view -> pickTime(times[0], minute -> {
            times[0] = minute;
            updateTimeButton(start, R.string.classroom_start_time, minute);
            end.setError(null);
        }));
        end.setOnClickListener(view -> pickTime(times[1] >= 0 ? times[1] : times[0], minute -> {
            times[1] = minute;
            updateTimeButton(end, R.string.classroom_end_time, minute);
        }));
        TextView capacityLabel = form.findViewById(R.id.sessionCapacity);
        capacityLabel.setVisibility(capacity == null ? View.GONE : View.VISIBLE);
        if (capacity != null) capacityLabel.setText(getString(R.string.classroom_capacity_format, capacity));
        if (session.isOccupied()) {
            if (session.headcount != null) headcount.setText(String.valueOf(session.headcount));
            professor.setText(session.professor);
            subject.setText(session.subject);
        }
        if (professor.length() == 0) professor.setText(professorName);
        choices.check(session.isVacant() ? R.id.sessionVacant : R.id.sessionOccupied);
        fields.setVisibility(session.isVacant() ? View.GONE : View.VISIBLE);
        choices.setOnCheckedChangeListener((group, id) ->
                fields.setVisibility(id == R.id.sessionOccupied ? View.VISIBLE : View.GONE));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.classroom_session_title, field(room, "number")))
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setNeutralButton(R.string.classroom_edit_room, (window, which) -> editRoom(room))
                .setPositiveButton(R.string.classroom_save_session, null)
                .show();
        Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setOnClickListener(view -> {
            boolean occupied = choices.getCheckedRadioButtonId() == R.id.sessionOccupied;
            String title = subject.getText().toString().trim();
            if (occupied && title.isEmpty()) {
                subject.setError(getString(R.string.classroom_subject_required));
                subject.requestFocus();
                return;
            }
            if (occupied && !validateSessionTimes(start, end, times[0], times[1])) return;
            int count;
            try {
                count = occupied ? RoomSession.parseHeadcount(headcount.getText().toString(), capacity) : 0;
            } catch (NumberFormatException error) {
                headcount.setError(capacity == null ? getString(R.string.classroom_invalid_headcount)
                        : getString(R.string.classroom_headcount_limit, capacity));
                return;
            }
            String instructor = professor.getText().toString().trim();
            if (occupied && instructor.length() > 120) {
                professor.setError(getString(R.string.classroom_invalid_professor));
                return;
            }
            save.setEnabled(false);
            Map<String, Object> update = RoomSession.update(occupied, count, instructor, title, times[0], times[1]);
            room.getRef().runTransaction(new Transaction.Handler() {
                @NonNull @Override public Transaction.Result doTransaction(@NonNull MutableData data) {
                    if (!nonEmptyRoom(data)) return Transaction.abort();
                    Integer latestCapacity = RoomSession.wholeNumber(data.child("capacity").getValue());
                    if (latestCapacity != null && count > latestCapacity) return Transaction.abort();
                    data.child(RoomSession.PATH).setValue(update);
                    return Transaction.success(data);
                }

                @Override public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                    finishSave(dialog, save, error == null && committed, R.string.classroom_session_save_failed);
                }
            }, false);
        });
    }

    private boolean validateSessionTimes(Button start, Button end, int startMinute, int endMinute) {
        if (startMinute < 0) {
            start.setError(getString(R.string.classroom_start_required));
            start.requestFocus();
            return false;
        }
        if (!RoomSession.validTimeRange(startMinute, endMinute)) {
            end.setError(getString(endMinute < 0 ? R.string.classroom_end_required : R.string.classroom_end_after_start));
            end.requestFocus();
            return false;
        }
        return true;
    }

    private void pickTime(int initialMinute, IntConsumer onSelected) {
        int minute = initialMinute < 0 ? RoomSession.currentMinute() : initialMinute;
        new TimePickerDialog(this, (picker, hour, minutes) -> onSelected.accept(hour * 60 + minutes),
                minute / 60, minute % 60, android.text.format.DateFormat.is24HourFormat(this)).show();
    }

    private void updateTimeButton(Button button, int label, int minute) {
        button.setError(null);
        button.setText(minute < 0 ? getString(label)
                : getString(R.string.classroom_time_button_format, getString(label), RoomSession.formatMinute(this, minute)));
    }

    private static boolean nonEmptyRoom(MutableData data) {
        Object number = data.child("number").getValue();
        return number instanceof String && !((String) number).trim().isEmpty();
    }

    private void editRoom(DataSnapshot room) {
        View form = getLayoutInflater().inflate(R.layout.dialog_classroom, null);
        EditText number = form.findViewById(R.id.editClassroomNumber);
        EditText building = form.findViewById(R.id.editClassroomBuilding);
        EditText capacity = form.findViewById(R.id.editClassroomCapacity);
        number.setText(field(room, "number"));
        building.setText(field(room, "building"));
        Integer existingCapacity = room == null ? null : RoomSession.wholeNumber(room.child("capacity").getValue());
        if (existingCapacity != null) capacity.setText(String.valueOf(existingCapacity));
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(room == null ? "Add classroom" : "Edit classroom")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null);
        if (room != null) builder.setNeutralButton("Delete", (dialog, which) -> confirmDelete(room));
        AlertDialog dialog = builder.create();
        dialog.show();
        Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setOnClickListener(view -> {
            String roomNumber = number.getText().toString().trim();
            String roomBuilding = building.getText().toString().trim();
            if (roomNumber.isEmpty() || roomNumber.length() > 64) {
                number.setError("Enter a room number of up to 64 characters.");
                return;
            }
            if (roomBuilding.length() > 120) {
                building.setError("Use up to 120 characters.");
                return;
            }
            String capacityText = capacity.getText().toString().trim();
            Integer roomCapacity;
            try {
                roomCapacity = capacityText.isEmpty() ? null : RoomSession.parseHeadcount(capacityText, null);
            } catch (NumberFormatException error) {
                capacity.setError(getString(R.string.classroom_invalid_headcount));
                return;
            }
            save.setEnabled(false);
            if (room == null) {
                Map<String, Object> values = new HashMap<>();
                values.put("number", roomNumber);
                values.put("building", roomBuilding);
                if (roomCapacity != null) values.put("capacity", roomCapacity);
                directory.push().setValue(values)
                        .addOnCompleteListener(task -> finishSave(dialog, save, task.isSuccessful(),
                                R.string.classroom_room_save_failed));
            } else {
                room.getRef().runTransaction(new Transaction.Handler() {
                    @NonNull @Override public Transaction.Result doTransaction(@NonNull MutableData data) {
                        if (!nonEmptyRoom(data)) return Transaction.abort();
                        Integer present = RoomSession.wholeNumber(data.child(RoomSession.PATH)
                                .child("headcount").getValue());
                        if (present != null && roomCapacity != null && present > roomCapacity) {
                            return Transaction.abort();
                        }
                        data.child("number").setValue(roomNumber);
                        data.child("building").setValue(roomBuilding);
                        data.child("capacity").setValue(roomCapacity);
                        return Transaction.success(data);
                    }

                    @Override public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                        finishSave(dialog, save, error == null && committed, R.string.classroom_room_save_failed);
                    }
                }, false);
            }
        });
    }

    private void finishSave(AlertDialog dialog, Button save, boolean success, int failureMessage) {
        if (isFinishing() || isDestroyed()) return;
        if (success) {
            dialog.dismiss();
        } else {
            save.setEnabled(true);
            Toast.makeText(this, failureMessage, Toast.LENGTH_LONG).show();
        }
    }

    private void confirmDelete(DataSnapshot room) {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + field(room, "number") + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        room.getRef().removeValue().addOnFailureListener(this, error ->
                                Toast.makeText(this, "Could not delete classroom.", Toast.LENGTH_SHORT).show()))
                .show();
    }

    private void configureScreen() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        View root = findViewById(R.id.classroomsRoot);
        boolean lightTheme = SmartRoomApplication.isLightTheme(this);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(lightTheme);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(lightTheme);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
        Toolbar toolbar = findViewById(R.id.classroomsToolbar);
        toolbar.setNavigationOnClickListener(view -> finish());
    }
}
