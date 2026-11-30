package com.example.smartroomv2;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.Map;

public class AccountActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            openSignIn();
            return;
        }

        setContentView(R.layout.activity_account);
        configureScreen(this, R.id.accountRoot, R.id.accountToolbar);
        String email = user.getEmail() == null ? "" : user.getEmail();
        String name = user.getDisplayName() == null ? "" : user.getDisplayName().trim();
        String label = name.isEmpty() ? email : name;
        ((TextView) findViewById(R.id.accountName)).setText(label.isEmpty() ? "SmartRoom user" : label);
        TextView emailView = findViewById(R.id.accountEmail);
        emailView.setText(email);
        emailView.setVisibility(email.isEmpty() || email.equals(label) ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.accountAvatar)).setText(initials(name, email));

        findViewById(R.id.accountLogout).setOnClickListener(view -> {
            auth.signOut();
            openSignIn();
        });
        findViewById(R.id.manageClassrooms).setOnClickListener(view ->
                startActivity(new Intent(this, ClassroomsActivity.class)
                        .putExtra(ClassroomsActivity.EXTRA_MANAGE, true)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            if (!isFinishing()) openSignIn();
            return;
        }
        View manage = findViewById(R.id.manageClassrooms);
        TextView role = findViewById(R.id.accountRole);
        manage.setVisibility(View.GONE);
        role.setText("Checking role…");
        user.getIdToken(true).addOnCompleteListener(this, task -> {
            FirebaseUser current = auth.getCurrentUser();
            if (isFinishing() || current == null || !user.getUid().equals(current.getUid())) return;
            if (!task.isSuccessful()) {
                role.setText("Role unavailable");
                return;
            }
            Map<String, Object> claims = task.getResult().getClaims();
            Object assigned = claims.get("role");
            role.setText("staff".equals(assigned) ? "Staff"
                    : "professor".equals(assigned) ? "Professor" : "Student");
            manage.setVisibility(canManage(claims) ? View.VISIBLE : View.GONE);
        });
    }

    static boolean canManage(Map<String, Object> claims) {
        Object role = claims.get("role");
        return Boolean.TRUE.equals(claims.get("approved"))
                && ("staff".equals(role) || "professor".equals(role));
    }

    private static String initials(String name, String email) {
        if (name.isEmpty()) return email.isEmpty() ? "?" : initial(email);
        String[] words = name.split("\\s+");
        return initial(words[0]) + (words.length > 1 ? initial(words[words.length - 1]) : "");
    }

    private static String initial(String word) {
        return new String(Character.toChars(Character.toUpperCase(word.codePointAt(0))));
    }

    private void openSignIn() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    static void configureScreen(AppCompatActivity activity, int rootId, int toolbarId) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        View root = activity.findViewById(rootId);
        WindowCompat.getInsetsController(activity.getWindow(), root).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(activity.getWindow(), root).setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
        Toolbar toolbar = activity.findViewById(toolbarId);
        toolbar.setNavigationOnClickListener(view -> activity.finish());
    }
}
