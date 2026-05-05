package com.example.smartmotoristandcyclistsafetyapplication;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ActiveRideFragment extends Fragment implements SensorEventListener {

    private static final String DB_URL        = "https://smart-motorist-cyclist-safety-default-rtdb.asia-southeast1.firebasedatabase.app/";
    private static final float  BUMP_THRESHOLD = 15f;
    private static final SimpleDateFormat DATE_FORMAT =
            new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US);

    // ── Views ──────────────────────────────────────────────────────────────────
    private TextView tvLocation, tvSpeed, tvDistance, tvTime, tvBattery, tvBumps;
    private Button   btnViewMap, btnEndRide;
    private RecyclerView rvRideHistory;

    // ── Location ───────────────────────────────────────────────────────────────
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback            locationCallback;
    private Location lastLocation;
    private Location startLocation;
    private float totalDistance = 0f;
    private float currentSpeed  = 0f;

    // ── Sensors ────────────────────────────────────────────────────────────────
    private SensorManager sensorManager;
    private Sensor        accelerometer, gyroscope;
    private float         lastAccelMagnitude = 0f;
    private int           bumpCount          = 0;

    // ── Ride timing ───────────────────────────────────────────────────────────
    private long rideStartTime = 0L;

    // ── Firebase + list ───────────────────────────────────────────────────────
    private DatabaseReference ridesRef;
    private ValueEventListener ridesListener;      // keep reference to detach later
    private final List<Ride> rideList    = new ArrayList<>();
    private final List<Ride> offlineQueue = new ArrayList<>();
    private RideAdapter rideAdapter;

    // ─────────────────────────────────────────────────────────────────────────
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_active_ride, container, false);

        tvLocation = view.findViewById(R.id.tv_location);
        tvSpeed    = view.findViewById(R.id.tv_speed);
        tvDistance = view.findViewById(R.id.tv_distance);
        tvTime     = view.findViewById(R.id.tv_time);
        tvBattery  = view.findViewById(R.id.tv_battery);
        tvBumps    = view.findViewById(R.id.tv_bumps);
        btnViewMap = view.findViewById(R.id.btn_view_map);
        btnEndRide = view.findViewById(R.id.btn_end_ride);

        rvRideHistory = view.findViewById(R.id.rv_monthly_rides);
        rideAdapter   = new RideAdapter(rideList);
        rvRideHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        rvRideHistory.setAdapter(rideAdapter);

        rideAdapter.setOnRideClickListener(ride -> {
            RideDetailFragment detail = RideDetailFragment.newInstance(ride);
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, detail)
                    .addToBackStack(null)
                    .commit();
        });

        sensorManager = (SensorManager) requireActivity().getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        gyroscope     = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        ridesRef      = FirebaseDatabase.getInstance(DB_URL).getReference("rides");
        rideStartTime = SystemClock.elapsedRealtime();

        btnViewMap.setOnClickListener(v ->
                requireActivity().getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragment_container, new EmergencyMapFragment())
                        .addToBackStack(null)
                        .commit());

        btnEndRide.setOnClickListener(v -> endRide());

        requestLocationUpdates();
        updateBatteryLevel();
        loadRides();   // ← real-time listener, shows seed data immediately

        Intent serviceIntent = new Intent(getContext(), RideTrackingService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            requireContext().startForegroundService(serviceIntent);
        } else {
            requireContext().startService(serviceIntent);
        }

        return view;
    }

    // ── Load rides from Firebase (real-time, shows every entry including seed data) ──

    private void loadRides() {
        ridesListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                rideList.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Ride ride = child.getValue(Ride.class);
                    if (ride != null) rideList.add(ride);
                }
                // Most recent first
                Collections.sort(rideList, (a, b) -> {
                    String da = (a.date != null) ? a.date : "";
                    String db = (b.date != null) ? b.date : "";
                    return db.compareTo(da);
                });
                rideAdapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // This fires when Firebase rules block the read — show clear message
                Toast.makeText(getContext(),
                        "Could not load rides: " + error.getMessage()
                                + "\nCheck Firebase rules for 'rides' path.",
                        Toast.LENGTH_LONG).show();
            }
        };

        ridesRef.addValueEventListener(ridesListener);
    }

    // ── Location ──────────────────────────────────────────────────────────────

    private void requestLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(requireActivity(),
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
            return;
        }

        LocationRequest request = LocationRequest.create();
        request.setInterval(2000);
        request.setFastestInterval(1000);
        request.setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY);

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult result) {
                Location location = result.getLastLocation();
                if (location != null) updateRideStats(location);
            }
        };

        fusedLocationClient.requestLocationUpdates(request, locationCallback, null);
    }

    private void updateRideStats(Location location) {
        if (startLocation == null) startLocation = location;

        currentSpeed = location.getSpeed();
        if (lastLocation != null) totalDistance += lastLocation.distanceTo(location);
        lastLocation = location;

        tvDistance.setText(String.format(Locale.US, "%.2f km", totalDistance / 1000f));
        tvSpeed.setText(String.format(Locale.US, "%.1f km/h", currentSpeed * 3.6f));

        long elapsedMs = SystemClock.elapsedRealtime() - rideStartTime;
        tvTime.setText(String.format(Locale.US, "%02d:%02d:%02d",
                elapsedMs / 3600000,
                (elapsedMs % 3600000) / 60000,
                (elapsedMs % 60000) / 1000));

        tvBumps.setText(bumpCount + " bumps");
        tvLocation.setText(String.format(Locale.US, "Lat: %.5f, Lon: %.5f",
                location.getLatitude(), location.getLongitude()));
    }

    private void resetRideStats() {
        totalDistance = 0f;
        currentSpeed  = 0f;
        lastLocation  = null;
        startLocation = null;
        rideStartTime = SystemClock.elapsedRealtime();
        bumpCount     = 0;
        tvDistance.setText("0.00 km");
        tvSpeed.setText("0.0 km/h");
        tvTime.setText("00:00:00");
        tvBumps.setText("0 bumps");
    }

    // ── End Ride ──────────────────────────────────────────────────────────────

    private void endRide() {
        long  rideDuration = SystemClock.elapsedRealtime() - rideStartTime;
        float distanceKm   = totalDistance / 1000f;
        float avgSpeedKmh  = (rideDuration > 0 && distanceKm > 0)
                ? (float) (distanceKm / (rideDuration / 3600000.0))
                : 0f;

        String rideId = ridesRef.push().getKey();

        Ride completedRide = new Ride(
                rideId,
                DATE_FORMAT.format(new Date()),
                distanceKm,
                avgSpeedKmh,
                rideDuration,
                bumpCount,
                startLocation != null ? startLocation.getLatitude()  : 0,
                startLocation != null ? startLocation.getLongitude() : 0,
                lastLocation  != null ? lastLocation.getLatitude()   : 0,
                lastLocation  != null ? lastLocation.getLongitude()  : 0
        );

        saveRide(completedRide);
        resetRideStats();

        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }

        RideDetailFragment detail = RideDetailFragment.newInstance(completedRide);
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, detail)
                .addToBackStack(null)
                .commit();
    }

    // ── Firebase save ─────────────────────────────────────────────────────────

    private void saveRide(Ride ride) {
        ridesRef.child(ride.rideId).setValue(ride)
                .addOnSuccessListener(v -> syncOfflineRides())
                .addOnFailureListener(e -> {
                    offlineQueue.add(ride);
                    Toast.makeText(getContext(),
                            "Saved offline — will sync when connected", Toast.LENGTH_SHORT).show();
                });
    }

    private void syncOfflineRides() {
        for (Ride r : new ArrayList<>(offlineQueue)) {
            ridesRef.child(r.rideId).setValue(r)
                    .addOnSuccessListener(v -> offlineQueue.remove(r));
        }
    }

    private void updateBatteryLevel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            android.os.BatteryManager bm = (android.os.BatteryManager)
                    requireContext().getSystemService(Context.BATTERY_SERVICE);
            int level = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (tvBattery != null) tvBattery.setText("Battery: " + level + "%");
        }
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public void onResume() {
        super.onResume();
        if (sensorManager != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL);
            sensorManager.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (sensorManager != null) sensorManager.unregisterListener(this);
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Detach the Firebase listener when the fragment is gone — prevents memory leaks
        if (ridesRef != null && ridesListener != null) {
            ridesRef.removeEventListener(ridesListener);
        }
    }

    // ── Sensors ───────────────────────────────────────────────────────────────

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            float x = event.values[0], y = event.values[1], z = event.values[2];
            float magnitude = (float) Math.sqrt(x * x + y * y + z * z);
            if (Math.abs(magnitude - lastAccelMagnitude) > BUMP_THRESHOLD) {
                bumpCount++;
                if (tvBumps != null) tvBumps.setText("Bumps: " + bumpCount);
            }
            lastAccelMagnitude = magnitude;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
