package com.example.smartroomv2;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class SettingsActivity extends AppCompatActivity {
    private static final int[] NIGHT_MODES = {
        AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
        AppCompatDelegate.MODE_NIGHT_NO,
        AppCompatDelegate.MODE_NIGHT_YES
    };
    private static final Executor PHOTO_WORKER = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> choosePhoto = registerForActivityResult(
            new ActivityResultContracts.GetContent(), this::savePhoto);

    private FirebaseUser user;
    private EditText username;
    private TextView feedback;
    private TextView initials;
    private ImageView photo;
    private View photoButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            openSignIn();
            return;
        }
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_settings);
        View root = findViewById(R.id.settingsRoot);
        boolean lightTheme = SmartRoomApplication.isLightTheme(this);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(lightTheme);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(lightTheme);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets safe = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
        ((Toolbar) findViewById(R.id.settingsToolbar)).setNavigationOnClickListener(view -> finish());

        username = findViewById(R.id.settingsUsername);
        username.setText(user.getDisplayName());
        ((TextView) findViewById(R.id.settingsEmail)).setText(
                getString(R.string.settings_email_format, user.getEmail() == null ? "—" : user.getEmail()));
        feedback = findViewById(R.id.settingsProfileFeedback);
        initials = findViewById(R.id.settingsInitials);
        photo = findViewById(R.id.settingsPhoto);
        photoButton = findViewById(R.id.settingsChangePhoto);
        refreshPhoto();

        photoButton.setOnClickListener(view -> choosePhoto.launch("image/*"));
        findViewById(R.id.settingsSaveUsername).setOnClickListener(this::saveUsername);
        findViewById(R.id.settingsPrivacy).setOnClickListener(view ->
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.settings_privacy)
                        .setMessage(R.string.settings_privacy_missing)
                        .setPositiveButton(android.R.string.ok, null)
                        .show());

        String[] themeOptions = getResources().getStringArray(R.array.settings_theme_options);
        int choice = selectedTheme();
        TextView theme = findViewById(R.id.settingsTheme);
        theme.setText(getString(R.string.settings_theme_format, themeOptions[choice]));
        theme.setOnClickListener(view -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_dark_mode)
                .setSingleChoiceItems(themeOptions, selectedTheme(), (dialog, index) -> {
                    dialog.dismiss();
                    SmartRoomApplication.setNightMode(this, NIGHT_MODES[index]);
                    theme.setText(getString(R.string.settings_theme_format, themeOptions[index]));
                })
                .setNegativeButton(android.R.string.cancel, null).show());
        findViewById(R.id.settingsLanguage).setOnClickListener(view ->
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.settings_language)
                        .setSingleChoiceItems(new String[]{getString(R.string.settings_english)}, 0,
                                (dialog, index) -> {
                                    dialog.dismiss();
                                    AppCompatDelegate.setApplicationLocales(
                                            LocaleListCompat.forLanguageTags("en"));
                                })
                        .setNegativeButton(android.R.string.cancel, null).show());

        findViewById(R.id.manageClassrooms).setOnClickListener(view ->
                startActivity(new Intent(this, ClassroomsActivity.class)
                        .putExtra(ClassroomsActivity.EXTRA_MANAGE, true)));
        findViewById(R.id.accountLogout).setOnClickListener(view -> {
            FirebaseAuth.getInstance().signOut();
            openSignIn();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (user == null) return;
        View manage = findViewById(R.id.manageClassrooms);
        TextView role = findViewById(R.id.settingsRole);
        manage.setVisibility(View.GONE);
        role.setText(R.string.settings_role_loading);
        user.getIdToken(true).addOnCompleteListener(this, task -> {
            if (!isCurrentUser()) return;
            if (!task.isSuccessful()) {
                role.setText(R.string.settings_role_unavailable);
                return;
            }
            Map<String, Object> claims = task.getResult().getClaims();
            role.setText(getString(R.string.settings_role_format, AccountPanel.roleLabel(claims)));
            manage.setVisibility(AccountPanel.canManage(claims) ? View.VISIBLE : View.GONE);
        });
    }

    private int selectedTheme() {
        int mode = SmartRoomApplication.savedNightMode(this);
        for (int index = 0; index < NIGHT_MODES.length; index++) {
            if (NIGHT_MODES[index] == mode) return index;
        }
        return 0;
    }

    private void saveUsername(View button) {
        if (!isCurrentUser()) return;
        String name = username.getText().toString().trim();
        if (name.isEmpty()) {
            username.setError(getString(R.string.settings_username_required));
            return;
        }
        button.setEnabled(false);
        user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(name).build())
                .addOnCompleteListener(task -> {
                    if (!isCurrentUser()) return;
                    button.setEnabled(true);
                    if (task.isSuccessful()) {
                        refreshPhoto();
                        showFeedback(R.string.settings_username_saved, false);
                    } else {
                        showFeedback(R.string.settings_username_error, true);
                    }
                });
    }

    private void refreshPhoto() {
        initials.setText(AccountPanel.initials(user.getDisplayName(), user.getEmail()));
        ProfilePhoto.show(user.getUid(), photo, initials);
    }

    private void savePhoto(Uri source) {
        if (source == null || !isCurrentUser()) return;
        photoButton.setEnabled(false);
        Context context = getApplicationContext();
        String uid = user.getUid();
        PHOTO_WORKER.execute(() -> {
            boolean saved;
            try {
                ProfilePhoto.save(context, uid, source);
                saved = true;
            } catch (IOException | RuntimeException error) {
                saved = false;
            }
            boolean success = saved;
            runOnUiThread(() -> {
                if (!isCurrentUser()) return;
                photoButton.setEnabled(true);
                if (success) refreshPhoto();
                showFeedback(success ? R.string.settings_photo_saved : R.string.settings_photo_error, !success);
            });
        });
    }

    private void showFeedback(int message, boolean error) {
        feedback.setText(message);
        feedback.setTextColor(getColor(error ? R.color.home_error : R.color.home_primary));
        feedback.setVisibility(View.VISIBLE);
    }

    private boolean isCurrentUser() {
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        return !isFinishing() && !isDestroyed() && user != null && current != null
                && user.getUid().equals(current.getUid());
    }

    private void openSignIn() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
