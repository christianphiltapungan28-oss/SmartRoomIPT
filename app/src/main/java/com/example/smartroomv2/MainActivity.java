package com.example.smartroomv2;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.method.PasswordTransformationMethod;
import android.text.style.ClickableSpan;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        EditText email = findViewById(R.id.emailInput);
        EditText password = findViewById(R.id.passwordInput);
        TextView signInError = findViewById(R.id.signInErrorMessage);
        View registerButton = findViewById(R.id.goToRegisterButton);
        wirePasswordToggle(password, findViewById(R.id.togglePasswordVisibility));
        registerButton.setOnClickListener(view ->
                startActivity(new Intent(this, RegisterActivity.class)));

        TextWatcher clearErrorWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                if (signInError.getVisibility() == View.VISIBLE) {
                    signInError.setVisibility(View.GONE);
                    registerButton.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void afterTextChanged(Editable text) {
            }
        };
        email.addTextChangedListener(clearErrorWatcher);
        password.addTextChangedListener(clearErrorWatcher);

        findViewById(R.id.signInButton).setOnClickListener(button -> {
            String address = email.getText().toString().trim();
            String secret = password.getText().toString();
            if (address.isEmpty()) {
                email.setError(getString(R.string.sign_in_email_required));
                return;
            }
            if (secret.isEmpty()) {
                password.setError(getString(R.string.sign_in_password_required));
                return;
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
                email.setError(getString(R.string.sign_in_invalid_email));
                return;
            }

            button.setEnabled(false);
            FirebaseAuth.getInstance().signInWithEmailAndPassword(address, secret)
                    .addOnCompleteListener(this, task -> {
                        button.setEnabled(true);
                        if (task.isSuccessful()) {
                            startActivity(new Intent(this, HomeActivity.class));
                            finish();
                        } else {
                            Exception exception = task.getException();
                            if (exception instanceof FirebaseAuthInvalidCredentialsException
                                    || exception instanceof FirebaseAuthInvalidUserException) {
                                showCredentialError(signInError, registerButton);
                            } else if (exception instanceof FirebaseNetworkException) {
                                showSignInError(signInError, registerButton,
                                        getString(R.string.sign_in_network_error));
                            } else {
                                showSignInError(signInError, registerButton,
                                        getString(R.string.sign_in_generic_error));
                            }
                        }
                    });
        });
    }

    private void showCredentialError(TextView errorView, View registerButton) {
        String message = getString(R.string.sign_in_invalid_credentials);
        String linkText = getString(R.string.sign_in_create_account_link);
        int linkStart = message.lastIndexOf(linkText);
        SpannableString styledMessage = new SpannableString(message);
        if (linkStart >= 0) {
            styledMessage.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    registerButton.performClick();
                }

                @Override
                public void updateDrawState(TextPaint textPaint) {
                    textPaint.setColor(getColor(R.color.home_primary));
                    textPaint.setUnderlineText(true);
                }
            }, linkStart, linkStart + linkText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        errorView.setText(styledMessage);
        errorView.setMovementMethod(LinkMovementMethod.getInstance());
        errorView.setVisibility(View.VISIBLE);
        registerButton.setVisibility(View.GONE);
    }

    private void showSignInError(TextView errorView, View registerButton, String message) {
        errorView.setText(message);
        errorView.setMovementMethod(null);
        errorView.setVisibility(View.VISIBLE);
        registerButton.setVisibility(View.VISIBLE);
    }

    static void wirePasswordToggle(EditText password, TextView toggle) {
        toggle.setOnClickListener(view -> {
            boolean hidden = password.getTransformationMethod() instanceof PasswordTransformationMethod;
            password.setTransformationMethod(hidden ? null : PasswordTransformationMethod.getInstance());
            password.setSelection(password.length());
            toggle.setText(hidden ? "Hide" : "Show");
        });
    }
}
