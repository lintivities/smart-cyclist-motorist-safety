package com.example.smartmotoristandcyclistsafetyapplication;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;

public class CrashDetectionService extends Service implements SensorEventListener {

    private static final String TAG = "CrashDetSvc";


    public static final String ACTION_CRASH_DETECTED = "com.example.smartmotoristandcyclistsafetyapplication.CRASH_DETECTED";
    public static final String ACTION_SCORE_UPDATED  = "com.example.smartmotoristandcyclistsafetyapplication.SCORE_UPDATED";
    public static final String EXTRA_PEAK_G   = "peak_g";
    public static final String EXTRA_REASON   = "reason";
    public static final String EXTRA_SCORE    = "score";
    public static final String EXTRA_BAND     = "band";
    public static final String EXTRA_ADVICE   = "advice";


    private static final String CHANNEL_ID  = "crash_detection_channel";
    private static final int    NOTIF_ID    = 9001;


    private SensorManager sensorManager;
    private CrashDetectionEngine crashEngine;
    private RoadSafetyScorer safetyScorer;
    private AccidentHotspotManager hotspotManager;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Service created");

        sensorManager   = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        hotspotManager  = new AccidentHotspotManager();

        crashEngine = new CrashDetectionEngine((peakG, reason) -> {
            Log.w(TAG, "Crash confirmed! peakG=" + peakG + " reason=" + reason);

            // Save to Firebase
            Location loc = RideTrackingService.lastKnownLocation;
            if (loc != null) {
                hotspotManager.saveHotspot(loc.getLatitude(), loc.getLongitude(), peakG, reason);
            }

            // Broadcast to UI
            Intent intent = new Intent(ACTION_CRASH_DETECTED);
            intent.putExtra(EXTRA_PEAK_G, peakG);
            intent.putExtra(EXTRA_REASON, reason);
            sendBroadcast(intent);
            // After sendBroadcast(intent); add this:
            EmergencyContactsManager.listenContacts("demoUser", contacts -> {
                ArrayList<String> phones = new ArrayList<>();
                ArrayList<String> emails = new ArrayList<>();
                for (Contact c : contacts) {
                    if (c.getPhone() != null && !c.getPhone().isEmpty()) phones.add(c.getPhone());
                    if (c.getEmail() != null && !c.getEmail().isEmpty()) emails.add(c.getEmail());
                }

                Intent countdownIntent = new Intent(CrashDetectionService.this, EmergencyCountdownFragment.class);
                countdownIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                countdownIntent.putStringArrayListExtra("contacts", phones);
                countdownIntent.putStringArrayListExtra("emails", emails);
                startActivity(countdownIntent);
            });


            showCrashNotification(peakG, reason);
        });

        safetyScorer = new RoadSafetyScorer((score, band, advice) -> {
            Intent intent = new Intent(ACTION_SCORE_UPDATED);
            intent.putExtra(EXTRA_SCORE, score);
            intent.putExtra(EXTRA_BAND, band);
            intent.putExtra(EXTRA_ADVICE, advice);
            sendBroadcast(intent);
        });

        registerSensors();
        startForeground(NOTIF_ID, buildForegroundNotification());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        sensorManager.unregisterListener(this);
        Log.d(TAG, "Service destroyed");
        super.onDestroy();
    }

    // ── SensorEventListener ───────────────────────────────────────────────────

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            float ax = event.values[0];
            float ay = event.values[1];
            float az = event.values[2];

            crashEngine.onAccelerometer(ax, ay, az, event.timestamp);

            float resultant = (float) Math.sqrt(ax * ax + ay * ay + az * az);
            safetyScorer.onAccelerometerEvent(resultant);

            // Forward current GPS location to scorer if available
            Location loc = RideTrackingService.lastKnownLocation;
            if (loc != null) safetyScorer.onLocationUpdate(loc);

        } else if (event.sensor.getType() == Sensor.TYPE_GYROSCOPE) {
            crashEngine.onGyroscope(event.values[0], event.values[1], event.values[2], event.timestamp);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void registerSensors() {
        Sensor accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        Sensor gyro  = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);

        if (accel != null) {
            sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME);
        } else {
            Log.e(TAG, "No accelerometer found on device");
        }

        if (gyro != null) {
            sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME);
        } else {
            Log.w(TAG, "No gyroscope found — tumble detection disabled");
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Crash Detection",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Monitoring for road incidents");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private Notification buildForegroundNotification() {
        createNotificationChannel();

        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent,
                PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Safety Monitor Active")
                .setContentText("Crash detection is running")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    private void showCrashNotification(float peakG, String reason) {
        createNotificationChannel();

        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel urgentChannel = new NotificationChannel(
                    "crash_alert_channel",
                    "Crash Alert",
                    NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(urgentChannel);
        }

        Notification n = new NotificationCompat.Builder(this, "crash_alert_channel")
                .setContentTitle("CRASH DETECTED")
                .setContentText(String.format("Impact: %.1fG – %s", peakG, reason))
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build();

        nm.notify(9002, n);
    }
}
