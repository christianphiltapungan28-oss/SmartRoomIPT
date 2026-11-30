package com.example.smartroomv2;

import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.Map;

final class AccountPanel {
    private final HomeActivity activity;
    private final View manage;
    private final TextView role;
    private int roleRequest;

    AccountPanel(HomeActivity activity, FirebaseUser user, Runnable logout) {
        this.activity = activity;
        manage = activity.findViewById(R.id.manageClassrooms);
        role = activity.findViewById(R.id.accountRole);

        String email = user.getEmail() == null ? "" : user.getEmail();
        String name = user.getDisplayName() == null ? "" : user.getDisplayName().trim();
        String label = name.isEmpty() ? email : name;
        ((TextView) activity.findViewById(R.id.accountName)).setText(label.isEmpty() ? "SmartRoom user" : label);
        TextView emailView = activity.findViewById(R.id.accountEmail);
        emailView.setText(email);
        emailView.setVisibility(email.isEmpty() || email.equals(label) ? View.GONE : View.VISIBLE);
        ((TextView) activity.findViewById(R.id.accountAvatar)).setText(initials(name, email));

        activity.findViewById(R.id.accountLogout).setOnClickListener(view -> logout.run());
        manage.setOnClickListener(view ->
                activity.startActivity(new Intent(activity, ClassroomsActivity.class)
                        .putExtra(ClassroomsActivity.EXTRA_MANAGE, true)));
    }

    void refreshRole() {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();
        manage.setVisibility(View.GONE);
        role.setText("Checking role…");
        if (user == null) return;

        int request = ++roleRequest;
        user.getIdToken(true).addOnCompleteListener(activity, task -> {
            FirebaseUser current = auth.getCurrentUser();
            if (request != roleRequest || activity.isFinishing()
                    || current == null || !user.getUid().equals(current.getUid())) return;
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
}
