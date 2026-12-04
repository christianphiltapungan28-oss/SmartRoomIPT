package com.example.smartroomv2;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.FirebaseNetworkException;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;

public class PrivacyPolicyActivity extends AppCompatActivity {
    private FirebaseUser user;
    private View root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            openSignIn();
            return;
        }

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_privacy_policy);
        root = findViewById(R.id.privacyPolicyRoot);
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

        ((Toolbar) findViewById(R.id.privacyPolicyToolbar))
                .setNavigationOnClickListener(view -> finish());
        findViewById(R.id.privacySetPasswordAction).setOnClickListener(view -> showSetPasswordDialog());
        findViewById(R.id.privacyDeleteAction).setOnClickListener(view -> confirmAccountDeletion());
    }

    private void showSetPasswordDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_set_password, null);
        TextInputLayout currentLayout = content.findViewById(R.id.privacyCurrentPasswordLayout);
        TextInputLayout newLayout = content.findViewById(R.id.privacyNewPasswordLayout);
        TextInputLayout confirmLayout = content.findViewById(R.id.privacyConfirmPasswordLayout);
        TextInputEditText currentInput = content.findViewById(R.id.privacyCurrentPasswordInput);
        TextInputEditText newInput = content.findViewById(R.id.privacyNewPasswordInput);
        TextInputEditText confirmInput = content.findViewById(R.id.privacyConfirmPasswordInput);
        TextView error = content.findViewById(R.id.privacyPasswordDialogError);
        boolean needsCurrentPassword = hasEmailPasswordProvider();
        currentLayout.setVisibility(needsCurrentPassword ? View.VISIBLE : View.GONE);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.privacy_set_password_title)
                .setView(content)
                .setNegativeButton(R.string.privacy_cancel, null)
                .setPositiveButton(R.string.privacy_set_password_action, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(view -> {
                currentLayout.setError(null);
                newLayout.setError(null);
                confirmLayout.setError(null);
                error.setVisibility(View.GONE);

                String currentPassword = textOf(currentInput);
                String newPassword = textOf(newInput);
                String confirmPassword = textOf(confirmInput);
                if (needsCurrentPassword && currentPassword.isEmpty()) {
                    currentLayout.setError(getString(R.string.privacy_current_password_required));
                    return;
                }
                if (newPassword.isEmpty()) {
                    newLayout.setError(getString(R.string.privacy_password_required));
                    return;
                }
                if (newPassword.length() < 6) {
                    newLayout.setError(getString(R.string.privacy_password_minimum));
                    return;
                }
                if (confirmPassword.isEmpty() || !newPassword.equals(confirmPassword)) {
                    confirmLayout.setError(getString(confirmPassword.isEmpty()
                            ? R.string.privacy_confirm_password_required
                            : R.string.privacy_password_mismatch));
                    return;
                }

                setDialogBusy(dialog, true);
                Runnable updatePassword = () -> user.updatePassword(newPassword)
                        .addOnCompleteListener(this, task -> {
                            if (!isCurrentUser()) return;
                            if (task.isSuccessful()) {
                                dialog.dismiss();
                                showMessage(R.string.privacy_password_saved, false);
                            } else {
                                setDialogBusy(dialog, false);
                                Exception exception = task.getException();
                                if (exception instanceof FirebaseAuthWeakPasswordException) {
                                    newLayout.setError(getString(R.string.privacy_password_minimum));
                                } else {
                                    showDialogError(error, passwordUpdateError(exception));
                                }
                            }
                        });

                if (!needsCurrentPassword) {
                    updatePassword.run();
                    return;
                }
                AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPassword);
                user.reauthenticate(credential).addOnCompleteListener(this, task -> {
                    if (!isCurrentUser()) return;
                    if (task.isSuccessful()) {
                        updatePassword.run();
                    } else {
                        setDialogBusy(dialog, false);
                        Exception exception = task.getException();
                        showDialogError(error, exception instanceof FirebaseNetworkException
                                ? R.string.privacy_network_error
                                : R.string.privacy_password_reauth_error);
                    }
                });
            });
        });
        dialog.show();
    }

    private void confirmAccountDeletion() {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.privacy_delete_title)
                .setMessage(R.string.privacy_delete_message)
                .setNegativeButton(R.string.privacy_cancel, null)
                .setPositiveButton(R.string.privacy_delete_confirm, (ignored, which) -> {
                    if (hasEmailPasswordProvider()) showDeletePasswordDialog();
                    else deleteAccount();
                })
                .create();
        dialog.setOnShowListener(ignored ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(getColor(R.color.home_error)));
        dialog.show();
    }

    private void showDeletePasswordDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_current_password, null);
        TextInputLayout passwordLayout = content.findViewById(R.id.privacyVerifyPasswordLayout);
        TextInputEditText passwordInput = content.findViewById(R.id.privacyVerifyPasswordInput);
        TextView error = content.findViewById(R.id.privacyVerifyDialogError);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.privacy_reauthenticate_title)
                .setMessage(R.string.privacy_reauthenticate_message)
                .setView(content)
                .setNegativeButton(R.string.privacy_cancel, null)
                .setPositiveButton(R.string.privacy_delete_confirm, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setTextColor(getColor(R.color.home_error));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                passwordLayout.setError(null);
                error.setVisibility(View.GONE);
                String password = textOf(passwordInput);
                if (password.isEmpty()) {
                    passwordLayout.setError(getString(R.string.privacy_current_password_required));
                    return;
                }
                setDialogBusy(dialog, true);
                AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), password);
                user.reauthenticate(credential).addOnCompleteListener(this, task -> {
                    if (!isCurrentUser()) return;
                    if (task.isSuccessful()) {
                        dialog.dismiss();
                        deleteAccount();
                    } else {
                        setDialogBusy(dialog, false);
                        Exception exception = task.getException();
                        showDialogError(error, exception instanceof FirebaseNetworkException
                                ? R.string.privacy_network_error
                                : R.string.privacy_delete_reauth_error);
                    }
                });
            });
        });
        dialog.show();
    }

    private void deleteAccount() {
        if (!isCurrentUser()) {
            openSignIn();
            return;
        }
        View deleteAction = findViewById(R.id.privacyDeleteAction);
        deleteAction.setEnabled(false);
        user.delete().addOnCompleteListener(this, task -> {
            if (task.isSuccessful()) {
                String uid = user.getUid();
                getSharedPreferences(HomeActivity.NOTIFICATION_PREFS_PREFIX + uid, MODE_PRIVATE)
                        .edit().clear().apply();
                ProfilePhoto.delete(this, uid);
                FirebaseAuth.getInstance().signOut();
                openSignIn();
                return;
            }
            if (!isCurrentUser()) return;
            deleteAction.setEnabled(true);
            Exception exception = task.getException();
            int message = exception instanceof FirebaseNetworkException
                    ? R.string.privacy_network_error
                    : exception instanceof FirebaseAuthRecentLoginRequiredException
                    ? R.string.privacy_recent_login_error : R.string.privacy_delete_error;
            showMessage(message, true);
        });
    }

    private int passwordUpdateError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) return R.string.privacy_network_error;
        if (exception instanceof FirebaseAuthRecentLoginRequiredException) {
            return R.string.privacy_recent_login_error;
        }
        if (exception instanceof FirebaseAuthInvalidCredentialsException
                || exception instanceof FirebaseAuthUserCollisionException) {
            return R.string.privacy_password_update_error;
        }
        return R.string.privacy_password_update_error;
    }

    private boolean hasEmailPasswordProvider() {
        for (com.google.firebase.auth.UserInfo profile : user.getProviderData()) {
            if (EmailAuthProvider.PROVIDER_ID.equals(profile.getProviderId())) return true;
        }
        return false;
    }

    private void setDialogBusy(AlertDialog dialog, boolean busy) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!busy);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(!busy);
    }

    private void showDialogError(TextView error, int message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    private void showMessage(int message, boolean error) {
        Snackbar snackbar = Snackbar.make(root, message, Snackbar.LENGTH_LONG);
        snackbar.setTextColor(getColor(error ? R.color.home_error : R.color.home_primary));
        snackbar.show();
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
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
