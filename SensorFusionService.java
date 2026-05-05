package com.example.smartmotoristandcyclistsafetyapplication;

import android.app.Service;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.IBinder;

import androidx.annotation.Nullable;

public class SensorFusionService extends Service implements SensorEventListener {

    private SensorManager sensorManager;
    private Sensor accel, gyro;

    // latest sensor values
    private float ax, ay, az;
    private float gx, gy, gz;

    // gravity estimate for removing gravity
    private float gX = 0, gY = 0, gZ = 0;
    private static final float GRAV_ALPHA = 0.8f;

    // timing
    private long lastGyroTsNs = 0;

    // orientation estimate (very lightweight)
    private float pitch = 0f, roll = 0f;
    private static final float FUSION_ALPHA = 0.98f; // complementary filter weight

    // speed from GPS
    private volatile float speedMps = 0f;

    @Override
    public void onCreate() {
        super.onCreate();
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        gyro  = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);

        sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME);
        sensorManager.registerListener(this, gyro,  SensorManager.SENSOR_DELAY_GAME);

        // TODO: start location updates to fill speedMps
        // TODO: startForeground(notification)
    }

    @Override
    public void onDestroy() {
        sensorManager.unregisterListener(this);
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            ax = event.values[0];
            ay = event.values[1];
            az = event.values[2];

            // update gravity estimate (low-pass)
            gX = GRAV_ALPHA * gX + (1 - GRAV_ALPHA) * ax;
            gY = GRAV_ALPHA * gY + (1 - GRAV_ALPHA) * ay;
            gZ = GRAV_ALPHA * gZ + (1 - GRAV_ALPHA) * az;

            // accel-based roll/pitch (from gravity direction)
            float accelRoll  = (float) Math.atan2(ay, az);
            float accelPitch = (float) Math.atan2(-ax, Math.sqrt(ay*ay + az*az));

            // complementary fuse: (gyro updates happen in gyro handler, but we also fuse here)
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
                // integrate gyro into roll/pitch (approx)
                roll  += gx * dt;
                pitch += gy * dt;
            }
            lastGyroTsNs = event.timestamp;

            runDetection();
        }
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void runDetection() {
        // linear-ish acceleration (remove gravity estimate)
        float lax = ax - gX;
        float lay = ay - gY;
        float laz = az - gZ;
        float aMag = (float) Math.sqrt(lax*lax + lay*lay + laz*laz);

        // rotation magnitude
        float gMag = (float) Math.sqrt(gx*gx + gy*gy + gz*gz);

        // speed-aware thresholds (tune these)
        float speedKph = speedMps * 3.6f;

        float aThresh = accelThreshold(speedKph);
        float gThresh = gyroThreshold(speedKph);

        boolean impact = aMag > aThresh;
        boolean rotation = gMag > gThresh;
        boolean combo = (aMag > (aThresh * 0.75f)) && (gMag > (gThresh * 0.75f));

        if (impact || rotation || combo) {
            onHighRiskEvent(aMag, gMag, speedKph);
        }
    }

    private float accelThreshold(float speedKph) {
        // Base + speed factor. Start simple.
        // Typical “hard hit” spike might be 6–12 m/s^2 after gravity removal
        float base = 7.0f;
        float factor = Math.min(speedKph / 50f, 1.0f) * 3.0f; // up to +3
        return base + factor;
    }

    private float gyroThreshold(float speedKph) {
        // rad/s magnitude thresholds: falls/rapid rotation can spike
        float base = 3.5f;
        float factor = Math.min(speedKph / 50f, 1.0f) * 1.5f;
        return base + factor;
    }

    private long lastEventMs = 0;
    private void onHighRiskEvent(float aMag, float gMag, float speedKph) {
        long now = System.currentTimeMillis();
        if (now - lastEventMs < 1500) return; // cooldown to avoid spam
        lastEventMs = now;

        float riskScore = computeRiskScore(aMag, gMag, speedKph);

        // TODO:
        // 1) start a “Are you okay?” countdown notification/Activity
        // 2) log event to Room DB with current GPS lat/lon + riskScore
        // 3) vibrate / sound
    }

    private float computeRiskScore(float aMag, float gMag, float speedKph) {
        // Simple weighted model. Easy to explain in report.
        float s = Math.min(speedKph / 60f, 1f);
        float a = Math.min(aMag / 12f, 1f);
        float g = Math.min(gMag / 6f, 1f);
        return 0.45f*a + 0.35f*g + 0.20f*s; // 0..1
    }

    // Call this from location callback
    public void updateSpeed(float newSpeedMps) {
        this.speedMps = Math.max(newSpeedMps, 0f);
    }
}
