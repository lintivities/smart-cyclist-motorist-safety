package com.example.smartmotoristandcyclistsafetyapplication;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class DashboardActivity extends AppCompatActivity {

    Button btnStartRide, btnEmergencyTest;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.fragment_dashboard);

        Button btnStartRide = findViewById(R.id.btnStartRide);

        btnStartRide.setOnClickListener(v -> {
            Intent intent = new Intent(this, RideTrackingService.class);
            ContextCompat.startForegroundService(this, intent);

            Toast.makeText(this, "Ride started. Monitoring active.", Toast.LENGTH_SHORT).show();
        });
        btnEmergencyTest = findViewById(R.id.btnEmergencyTest);

        btnStartRide.setOnClickListener(v -> Toast.makeText(this, "Start Ride clicked", Toast.LENGTH_SHORT).show());
        btnEmergencyTest.setOnClickListener(v -> Toast.makeText(this, "Emergency Test clicked", Toast.LENGTH_SHORT).show());
    }
}