package com.example.smartroomv2;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.Map;

final class AccountPanel {
    private final HomeActivity activity;
    private final TextView role;
    private int roleRequest;

    AccountPanel(HomeActivity activity) {
        this.activity = activity;
        role = activity.findViewById(R.id.accountRole);
    }

    void refreshProfile(FirebaseUser user) {
        String email = user.getEmail() == null ? "" : user.getEmail();
        String name = user.getDisplayName() == null ? "" : user.getDisplayName().trim();
        String label = name.isEmpty() ? email : name;
        ((TextView) activity.findViewById(R.id.accountName)).setText(label.isEmpty() ? "SmartRoom user" : label);
        TextView emailView = activity.findViewById(R.id.accountEmail);
        emailView.setText(email);
        emailView.setVisibility(email.isEmpty() || email.equals(label) ? View.GONE : View.VISIBLE);
        TextView avatar = activity.findViewById(R.id.accountAvatar);
        ImageView photo = activity.findViewById(R.id.accountPhoto);
        avatar.setText(initials(name, email));
        ProfilePhoto.show(user.getUid(), photo, avatar);
    }

    void refreshRole() {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();
        role.setText(R.string.settings_role_loading);
        if (user == null) return;

        int request = ++roleRequest;
        user.getIdToken(true).addOnCompleteListener(activity, task -> {
            FirebaseUser current = auth.getCurrentUser();
            if (request != roleRequest || activity.isFinishing()
                    || current == null || !user.getUid().equals(current.getUid())) return;
            if (!task.isSuccessful()) {
                role.setText(R.string.settings_role_unavailable);
                return;
            }
            Map<String, Object> claims = task.getResult().getClaims();
            role.setText(roleLabel(claims));
        });
    }

    static boolean canManage(Map<String, Object> claims) {
        Object role = claims.get("role");
        return Boolean.TRUE.equals(claims.get("approved"))
                && ("staff".equals(role) || "professor".equals(role));
    }

    static String roleLabel(Map<String, Object> claims) {
        Object assigned = claims.get("role");
        return "staff".equals(assigned) ? "Staff"
                : "professor".equals(assigned) ? "Professor" : "Student";
    }

    static String initials(String name, String email) {
        name = name == null ? "" : name.trim();
        if (name.isEmpty()) return email == null || email.isEmpty() ? "?" : initial(email);
        String[] words = name.split("\\s+");
        return initial(words[0]) + (words.length > 1 ? initial(words[words.length - 1]) : "");
    }

    private static String initial(String word) {
        return new String(Character.toChars(Character.toUpperCase(word.codePointAt(0))));
    }
}
