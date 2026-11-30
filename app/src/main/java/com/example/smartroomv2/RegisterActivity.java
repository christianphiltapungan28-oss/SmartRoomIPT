package com.example.smartroomv2;

import android.os.Bundle;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

public class RegisterActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        EditText name = findViewById(R.id.regNameInput);
        EditText email = findViewById(R.id.regEmailInput);
        EditText password = findViewById(R.id.regPasswordInput);
        MainActivity.wirePasswordToggle(password, findViewById(R.id.togglePasswordVisibility));
        findViewById(R.id.backToLoginButton).setOnClickListener(view -> finish());

        findViewById(R.id.registerButton).setOnClickListener(button -> {
            String fullName = name.getText().toString().trim();
            String address = email.getText().toString().trim();
            String secret = password.getText().toString();
            if (fullName.isEmpty()) {
                name.setError("Enter your full name");
                return;
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
                email.setError("Enter a valid email address");
                return;
            }
            if (secret.length() < 6) {
                password.setError("Use at least 6 characters");
                return;
            }

            button.setEnabled(false);
            FirebaseAuth auth = FirebaseAuth.getInstance();
            auth.createUserWithEmailAndPassword(address, secret)
                    .addOnCompleteListener(this, task -> {
                        if (!task.isSuccessful()) {
                            button.setEnabled(true);
                            Toast.makeText(this, "Account creation failed. Check your details and connection.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        FirebaseUser user = task.getResult().getUser();
                        if (user == null) {
                            returnToSignIn(auth, false);
                            return;
                        }

                        UserProfileChangeRequest profile = new UserProfileChangeRequest.Builder()
                                .setDisplayName(fullName)
                                .build();
                        user.updateProfile(profile).addOnCompleteListener(this, profileTask ->
                                returnToSignIn(auth, profileTask.isSuccessful()));
                    });
        });
    }

    private void returnToSignIn(FirebaseAuth auth, boolean profileSaved) {
        auth.signOut();
        String message = profileSaved ? "Account created. Please sign in."
                : "Account created. Your name could not be saved. Please sign in.";
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }
}
