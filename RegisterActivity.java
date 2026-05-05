package com.example.smartmotoristandcyclistsafetyapplication;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.Calendar;

public class RegisterActivity extends AppCompatActivity {

    private EditText edFirstName, edLastName, edEmail, edPassword;
    private TextView tvDob;
    private Button btnSignup;

    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;

    private String selectedDob = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();

        // IMPORTANT: Must use the same URL as ProfileFragment to ensure they hit the same DB
        mDatabase = FirebaseDatabase.getInstance("https://smart-motorist-cyclist-safety-default-rtdb.asia-southeast1.firebasedatabase.app/").getReference("users");

        edFirstName = findViewById(R.id.edFirstName);
        edLastName = findViewById(R.id.edLastName);
        edEmail = findViewById(R.id.edEmail);
        edPassword = findViewById(R.id.edPassword);
        tvDob = findViewById(R.id.tvDob); // Changed to TextView for calendar picker
        btnSignup = findViewById(R.id.btnSignup);

        // Setup Date Picker for DOB
        tvDob.setOnClickListener(v -> showDatePicker());

        btnSignup.setOnClickListener(v -> registerUser());
    }

    private void showDatePicker() {
        final Calendar calendar = Calendar.getInstance();

        int year = calendar.get(Calendar.YEAR) - 18;
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, selectedYear, selectedMonth, selectedDay) -> {
                    String formattedDay = String.format(java.util.Locale.getDefault(), "%02d", selectedDay);
                    String formattedMonth = String.format(java.util.Locale.getDefault(), "%02d", selectedMonth + 1);

                    selectedDob = formattedDay + "/" + formattedMonth + "/" + selectedYear;

                    tvDob.setText(selectedDob);
                    tvDob.setTextColor(getResources().getColor(android.R.color.black));
                },
                year, month, day
        );

        Calendar maxDate = Calendar.getInstance();
        datePickerDialog.getDatePicker().setMaxDate(maxDate.getTimeInMillis());

        Calendar minDate = Calendar.getInstance();
        minDate.set(1950, Calendar.JANUARY, 1);
        datePickerDialog.getDatePicker().setMinDate(minDate.getTimeInMillis());

        datePickerDialog.show();
    }

    private void registerUser() {
        String firstName = edFirstName.getText().toString().trim();
        String lastName = edLastName.getText().toString().trim();
        String email = edEmail.getText().toString().trim();
        String password = edPassword.getText().toString().trim();

        if (firstName.isEmpty()) { edFirstName.setError("First name required"); return; }
        if (lastName.isEmpty()) { edLastName.setError("Last name required"); return; }
        if (selectedDob.isEmpty()) {
            Toast.makeText(this, "Please select Date of Birth", Toast.LENGTH_SHORT).show();
            return;
        }
        if (email.isEmpty()) { edEmail.setError("Email required"); return; }
        if (password.isEmpty() || password.length() < 6) { edPassword.setError("Password must be at least 6 chars"); return; }

        btnSignup.setEnabled(false);
        btnSignup.setText("Creating Account...");

        // Register in Firebase Auth
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser firebaseUser = mAuth.getCurrentUser();
                        if (firebaseUser != null) {
                            String userId = firebaseUser.getUid();

                            // Save to Firebase Realtime Database
                            String fullName = firstName + " " + lastName;
                            UserProfile userProfile = new UserProfile(fullName, email, ""); // Empty image URI initially

                            mDatabase.child(userId).setValue(userProfile)
                                    .addOnCompleteListener(dbTask -> {
                                        if (dbTask.isSuccessful()) {
                                            Toast.makeText(this, "Registration successful!", Toast.LENGTH_SHORT).show();
                                            // Optional: Go directly to Main/Profile instead of Login
                                            // startActivity(new Intent(RegisterActivity.this, MainActivity.class));
                                            startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
                                            finish();
                                        } else {
                                            Toast.makeText(this, "Failed to save user data: " + dbTask.getException().getMessage(), Toast.LENGTH_LONG).show();
                                            btnSignup.setEnabled(true);
                                            btnSignup.setText("Create Account");
                                        }
                                    });
                        }
                    } else {
                        Toast.makeText(this, "Registration failed: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                        btnSignup.setEnabled(true);
                        btnSignup.setText("Create Account");
                    }
                });
    }
}