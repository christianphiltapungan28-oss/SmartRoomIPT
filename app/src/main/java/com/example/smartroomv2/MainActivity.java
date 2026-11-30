package com.example.smartroomv2;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.PasswordTransformationMethod;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        EditText email = findViewById(R.id.emailInput);
        EditText password = findViewById(R.id.passwordInput);
        wirePasswordToggle(password, findViewById(R.id.togglePasswordVisibility));
        findViewById(R.id.goToRegisterButton).setOnClickListener(view ->
                startActivity(new Intent(this, RegisterActivity.class)));

        findViewById(R.id.signInButton).setOnClickListener(button -> {
            String address = email.getText().toString().trim();
            String secret = password.getText().toString();
            if (!Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
                email.setError("Enter a valid email address");
                return;
            }
            if (secret.isEmpty()) {
                password.setError("Enter your password");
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
                            Toast.makeText(this, "Sign-in failed. Check your details and connection.",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        });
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
