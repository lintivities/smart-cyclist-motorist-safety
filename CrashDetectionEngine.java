package com.example.smartmotoristandcyclistsafetyapplication;

import android.util.Log;

import java.util.ArrayDeque;
import java.util.Deque;


public class CrashDetectionEngine {

    private static final String TAG = "CrashDetectionEngine";


    private static final float IMPACT_THRESHOLD = 24.5f;

    /** After impact, if resultant drops below this it looks like a stop. ~0.3 g */
    private static final float STILLNESS_THRESHOLD = 3.0f;

    /** Angular velocity (rad/s) that suggests a tumble / roll-over. */
    private static final float TUMBLE_THRESHOLD = 3.5f;

    /** How long (ms) we watch after a spike to confirm the event. */
    private static final long POST_IMPACT_WINDOW_MS = 2500;

    /** Sliding window for storing recent resultant values (50 Hz × 2 s = 100). */
    private static final int WINDOW_SIZE = 100;

    /** Votes needed out of last 5 spike-frames to enter stage-2. */
    private static final int VOTES_NEEDED = 3;

    // ── Complementary filter weight for gyroscope integration ───────────────
    private static final float ALPHA = 0.98f;

    // ── Internal state ───────────────────────────────────────────────────────
    private final Deque<Float> accelWindow = new ArrayDeque<>(WINDOW_SIZE);
    private final boolean[] voteRing = new boolean[5];
    private int voteIndex = 0;
    private int voteCount = 0;

    private boolean inPostImpactWindow = false;
    private long postImpactStartMs = 0;

    // Smoothed values from complementary filter
    private float smoothedX = 0, smoothedY = 0, smoothedZ = 9.81f;
    private long lastTimestampNs = 0;


    public interface CrashListener {
        void onCrashDetected(float peakG, String reason);
    }

    private final CrashListener listener;

    public CrashDetectionEngine(CrashListener listener) {
        this.listener = listener;
    }



    /**
     * Feed a new accelerometer reading.
     *
     * @param ax        m/s² – X axis
     * @param ay        m/s² – Y axis
     * @param az        m/s² – Z axis
     * @param timestampNs sensor event timestamp in nanoseconds
     */
    public void onAccelerometer(float ax, float ay, float az, long timestampNs) {
        // Exponential moving average to remove high-frequency vibration noise
        float alpha = 0.25f;
        smoothedX = alpha * ax + (1 - alpha) * smoothedX;
        smoothedY = alpha * ay + (1 - alpha) * smoothedY;
        smoothedZ = alpha * az + (1 - alpha) * smoothedZ;

        float resultant = (float) Math.sqrt(
                smoothedX * smoothedX + smoothedY * smoothedY + smoothedZ * smoothedZ);

        // Maintain sliding window
        if (accelWindow.size() >= WINDOW_SIZE) accelWindow.pollFirst();
        accelWindow.addLast(resultant);

        lastTimestampNs = timestampNs;

        boolean spikeDetected = resultant > IMPACT_THRESHOLD;

        // Update vote ring
        boolean evicted = voteRing[voteIndex];
        voteRing[voteIndex] = spikeDetected;
        voteIndex = (voteIndex + 1) % voteRing.length;

        if (evicted) voteCount--;
        if (spikeDetected) voteCount++;

        Log.v(TAG, String.format("resultant=%.2f spike=%b votes=%d", resultant, spikeDetected, voteCount));

        if (!inPostImpactWindow && voteCount >= VOTES_NEEDED) {
            // Enter post-impact verification window
            inPostImpactWindow = true;
            postImpactStartMs = System.currentTimeMillis();
            Log.d(TAG, "Stage 1 passed – entering post-impact window");
        }

        if (inPostImpactWindow) {
            long elapsed = System.currentTimeMillis() - postImpactStartMs;

            if (resultant < STILLNESS_THRESHOLD) {
                // Device went still – sudden stop pattern → crash confirmed
                float peakG = peakResultant() / 9.81f;
                Log.w(TAG, "CRASH CONFIRMED (sudden stop) – peakG=" + peakG);
                listener.onCrashDetected(peakG, "Sudden stop after impact");
                reset();
            } else if (elapsed > POST_IMPACT_WINDOW_MS) {
                // Window expired without confirmation – likely a road bump
                Log.d(TAG, "Post-impact window expired – false positive avoided");
                reset();
            }
        }
    }

    /**
     * Feed a new gyroscope reading. Used for tumble/roll-over detection.
     *
     * @param wx  rad/s – X axis
     * @param wy  rad/s – Y axis
     * @param wz  rad/s – Z axis
     */
    public void onGyroscope(float wx, float wy, float wz, long timestampNs) {
        if (!inPostImpactWindow) return;

        float angularMag = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);

        if (angularMag > TUMBLE_THRESHOLD) {
            float peakG = peakResultant() / 9.81f;
            Log.w(TAG, "CRASH CONFIRMED (tumble/roll) – peakG=" + peakG + " angMag=" + angularMag);
            listener.onCrashDetected(peakG, "Roll-over / tumble detected");
            reset();
        }
    }



    private float peakResultant() {
        float max = 0;
        for (float v : accelWindow) if (v > max) max = v;
        return max;
    }

    private void reset() {
        inPostImpactWindow = false;
        postImpactStartMs = 0;
        voteCount = 0;
        voteIndex = 0;
        for (int i = 0; i < voteRing.length; i++) voteRing[i] = false;
        accelWindow.clear();
        smoothedX = 0;
        smoothedY = 0;
        smoothedZ = 9.81f;
    }
}
