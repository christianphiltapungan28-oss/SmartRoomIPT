package com.example.smartroomv2;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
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
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ClassroomsActivity extends AppCompatActivity {
    static final String EXTRA_MANAGE = "com.example.smartroomv2.classrooms.MANAGE";

    private final List<DataSnapshot> rooms = new ArrayList<>();
    private DatabaseReference directory;
    private ValueEventListener listener;
    private EditText search;
    private LinearLayout rows;
    private TextView status;
    private boolean manage;
    private boolean loaded;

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
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (loaded) render();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        if (!getIntent().getBooleanExtra(EXTRA_MANAGE, false)) {
            loadRooms();
            return;
        }

        ((Toolbar) findViewById(R.id.classroomsToolbar)).setTitle("Manage Classrooms");
        user.getIdToken(true).addOnCompleteListener(task -> {
            FirebaseUser current = auth.getCurrentUser();
            if (isFinishing() || isDestroyed() || current == null || !user.getUid().equals(current.getUid())) return;
            if (!task.isSuccessful() || !AccountPanel.canManage(task.getResult().getClaims())) {
                status.setText("Classroom management access unavailable.");
                return;
            }
            manage = true;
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
        directory.orderByChild("number").addValueEventListener(listener);
    }

    @Override
    protected void onDestroy() {
        if (listener != null) directory.orderByChild("number").removeEventListener(listener);
        super.onDestroy();
    }

    private void render() {
        rows.removeAllViews();
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        for (DataSnapshot room : rooms) {
            String number = field(room, "number");
            String building = field(room, "building");
            if (number.isEmpty() || !(number + " " + building).toLowerCase(Locale.ROOT).contains(query)) continue;
            View row = getLayoutInflater().inflate(R.layout.item_classroom, rows, false);
            ((TextView) row.findViewById(R.id.classroomNumber)).setText(number);
            TextView location = row.findViewById(R.id.classroomBuilding);
            location.setText(building.isEmpty() ? "Building unavailable" : building);
            if (manage) {
                row.setOnClickListener(view -> editRoom(room));
                row.setContentDescription("Edit classroom " + number + ", " + location.getText());
            }
            rows.addView(row);
        }
        boolean empty = rows.getChildCount() == 0;
        status.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) status.setText(query.isEmpty() ? "No classrooms yet." : "No matching classrooms.");
    }

    private static String field(DataSnapshot room, String key) {
        Object value = room == null ? null : room.child(key).getValue();
        return value instanceof String ? (String) value : "";
    }

    private void editRoom(DataSnapshot room) {
        View form = getLayoutInflater().inflate(R.layout.dialog_classroom, null);
        EditText number = form.findViewById(R.id.editClassroomNumber);
        EditText building = form.findViewById(R.id.editClassroomBuilding);
        number.setText(field(room, "number"));
        building.setText(field(room, "building"));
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
            save.setEnabled(false);
            if (room == null) {
                Map<String, String> values = new HashMap<>();
                values.put("number", roomNumber);
                values.put("building", roomBuilding);
                directory.push().setValue(values)
                        .addOnCompleteListener(this, task -> finishSave(dialog, save, task.isSuccessful()));
            } else {
                room.getRef().runTransaction(new Transaction.Handler() {
                    @NonNull @Override public Transaction.Result doTransaction(@NonNull MutableData data) {
                        if (data.getValue() == null) return Transaction.abort();
                        data.child("number").setValue(roomNumber);
                        data.child("building").setValue(roomBuilding);
                        return Transaction.success(data);
                    }

                    @Override public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                        finishSave(dialog, save, error == null && committed);
                    }
                }, false);
            }
        });
    }

    private void finishSave(AlertDialog dialog, Button save, boolean success) {
        if (isFinishing() || isDestroyed()) return;
        if (success) {
            dialog.dismiss();
        } else {
            save.setEnabled(true);
            Toast.makeText(this, "Could not save classroom.", Toast.LENGTH_SHORT).show();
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
