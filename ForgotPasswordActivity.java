package com.example.smartmotoristandcyclistsafetyapplication;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class ForgotPasswordActivity extends AppCompatActivity {

    private EditText edResetEmail;
    private Button btnSendReset;
    private ProgressBar progressBar;
    private TextView tvBackToLogin;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        mAuth = FirebaseAuth.getInstance();

        edResetEmail  = findViewById(R.id.edResetEmail);
        btnSendReset  = findViewById(R.id.btnSendReset);
        progressBar   = findViewById(R.id.progressBar);
        tvBackToLogin = findViewById(R.id.tvBackToLogin);

        btnSendReset.setOnClickListener(v -> sendResetEmail());

        tvBackToLogin.setOnClickListener(v -> finish());
    }

    private void sendResetEmail() {
        String email = edResetEmail.getText().toString().trim();

        if (email.isEmpty()) {
            edResetEmail.setError("Please enter your email address");
            edResetEmail.requestFocus();
            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            edResetEmail.setError("Please enter a valid email address");
            edResetEmail.requestFocus();
            return;
        }

        // Show loading
        progressBar.setVisibility(View.VISIBLE);
        btnSendReset.setEnabled(false);

        mAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    progressBar.setVisibility(View.GONE);
                    btnSendReset.setEnabled(true);

                    if (task.isSuccessful()) {
                        // Email sent — Firebase handles the actual password change
                        Toast.makeText(this,
                                "Reset link sent to " + email + ". Check your inbox.",
                                Toast.LENGTH_LONG).show();

                        // Go back to login after a short delay
                        edResetEmail.postDelayed(this::finish, 2000);

                    } else {
                        String errorMsg = "Failed to send reset email";
                        if (task.getException() != null) {
                            String msg = task.getException().getMessage();
                            if (msg != null && msg.contains("no user record")) {
                                errorMsg = "No account found with that email address";
                            } else if (msg != null && msg.contains("badly formatted")) {
                                errorMsg = "Please enter a valid email address";
                            } else {
                                errorMsg = msg;
                            }
                        }
                        Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                    }
                });
    }
}

