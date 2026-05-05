package com.example.smartmotoristandcyclistsafetyapplication;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;

import java.util.ArrayList;
import java.util.List;

public class RideTrackingService extends Service implements SensorEventListener {
    // ===== SHARED STATE (USED BY FRAGMENTS) =====
    public static List<Location> routePoints = new ArrayList<>();
    public static Location lastKnownLocation;

    // ===== LOCATION =====
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    // ===== SENSORS =====
    private SensorManager sensorManager;
    private Sensor accelerometer, gyroscope;

    private float ax, ay, az;
    private float gx, gy, gz;

    // gravity estimate for removing gravity
    private float gX = 0, gY = 0, gZ = 0;
    private static final float GRAV_ALPHA = 0.8f;

    // timing
    private long lastGyroTsNs = 0;

    // orientation estimate (optional but good for report)
    private float roll = 0f, pitch = 0f;
    private static final float FUSION_ALPHA = 0.98f;

    // crash detection cooldown
    private long lastEventMs = 0;

    // expose latest risk score for UI
    public static volatile float lastRiskScore = 0f;

    // ===== NOTIFICATION =====
    public static final String CHANNEL_ID = "ride_tracking_channel";
    private static final int NOTIF_ID = 1;

    @Override
    public void onCreate() {
        super.onCreate();

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        createNotificationChannel();

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Ride Tracker Active")
                .setContentText("Tracking your ride in the background")
                .setSmallIcon(R.drawable.ic_directions_motorcycle)
                .setOngoing(true)
                .build();

        startForeground(NOTIF_ID, notification);

        startLocationUpdates();

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);

        if (accelerometer != null) sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        if (gyroscope != null) sensorManager.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_GAME);
    }

    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        LocationRequest request = LocationRequest.create();
        request.setInterval(2000);          // every 2 seconds
        request.setFastestInterval(1000);   // fastest 1 second
        request.setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY);

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (result == null) return;

                Location loc = result.getLastLocation();
                if (loc != null) {
                    lastKnownLocation = loc;   // 🔥 THIS FIXES YOUR MAP
                    routePoints.add(loc);      // route drawing
                }
            }
        };

        fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                null
        );
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Ride Tracking",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Tracks your ride in the background");

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            ax = event.values[0];
            ay = event.values[1];
            az = event.values[2];

            // low-pass gravity estimate
            gX = GRAV_ALPHA * gX + (1 - GRAV_ALPHA) * ax;
            gY = GRAV_ALPHA * gY + (1 - GRAV_ALPHA) * ay;
            gZ = GRAV_ALPHA * gZ + (1 - GRAV_ALPHA) * az;

            // accel-based pitch/roll from gravity direction
            float accelRoll  = (float) Math.atan2(ay, az);
            float accelPitch = (float) Math.atan2(-ax, Math.sqrt(ay*ay + az*az));

            roll  = FUSION_ALPHA * roll  + (1 - FUSION_ALPHA) * accelRoll;
            pitch = FUSION_ALPHA * pitch + (1 - FUSION_ALPHA) * accelPitch;

            runDetection();
        }

        if (event.sensor.getType() == Sensor.TYPE_GYROSCOPE) {
            gx = event.values[0];
            gy = event.values[1];
            gz = event.values[2];

            if (lastGyroTsNs != 0) {
                float dt = (event.timestamp - lastGyroTsNs) / 1_000_000_000f;
                roll  += gx * dt;
                pitch += gy * dt;
            }
            lastGyroTsNs = event.timestamp;

            runDetection();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void runDetection() {
        if (lastKnownLocation == null) return;

        float speedMps = lastKnownLocation.hasSpeed() ? lastKnownLocation.getSpeed() : 0f;
        float speedKph = speedMps * 3.6f;

        // linear-ish acceleration magnitude (gravity removed)
        float lax = ax - gX;
        float lay = ay - gY;
        float laz = az - gZ;
        float aMag = (float) Math.sqrt(lax*lax + lay*lay + laz*laz);

        // gyro magnitude
        float gMag = (float) Math.sqrt(gx*gx + gy*gy + gz*gz);

        float aThresh = accelThreshold(speedKph);
        float gThresh = gyroThreshold(speedKph);

        boolean impact = aMag > aThresh;
        boolean rotation = gMag > gThresh;
        boolean combo = (aMag > (aThresh * 0.75f)) && (gMag > (gThresh * 0.75f));

        if (impact || rotation || combo) {
            long now = System.currentTimeMillis();
            if (now - lastEventMs < 1500) return; // cooldown
            lastEventMs = now;

            lastRiskScore = computeRiskScore(aMag, gMag, speedKph);

            // Prototype action: show notification + log location
            triggerCrashNotification(lastRiskScore, speedKph);
            // Optional: launch your countdown screen
            // launchCountdownUI();
        }
    }

    private float accelThreshold(float speedKph) {
        // speed-aware: higher speed = slightly stricter
        float base = 7.0f; // m/s^2 (after removing gravity)
        float factor = Math.min(speedKph / 50f, 1.0f) * 3.0f;
        return base + factor;
    }

    private float gyroThreshold(float speedKph) {
        float base = 3.5f; // rad/s
        float factor = Math.min(speedKph / 50f, 1.0f) * 1.5f;
        return base + factor;
    }

    private float computeRiskScore(float aMag, float gMag, float speedKph) {
        float s = Math.min(speedKph / 60f, 1f);
        float a = Math.min(aMag / 12f, 1f);
        float g = Math.min(gMag / 6f, 1f);
        return 0.45f*a + 0.35f*g + 0.20f*s; // 0..1
    }
    @Override
    public void onDestroy() {
        super.onDestroy();

        if (locationCallback != null && fusedLocationClient != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        if (sensorManager != null) sensorManager.unregisterListener(this);
    }
    private void triggerCrashNotification(float riskScore, float speedKph) {
        String text = "Possible crash detected • Risk " + (int)(riskScore*100) + "% • " + Math.round(speedKph) + " km/h";

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Accident Alert")
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_directions_motorcycle)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build();

        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(99, notification);
    }
    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null; // not a bound service
    }




}