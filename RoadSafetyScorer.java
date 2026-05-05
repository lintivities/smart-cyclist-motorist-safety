package com.example.smartmotoristandcyclistsafetyapplication;

import android.location.Location;

/**
 * RoadSafetyScorer
 *
 * Computes a 0-100 road safety score in real time.
 * Score starts at 100 and is deducted for unsafe events.
 * Deductions decay over time so the score recovers during safe periods.
 *
 * Score bands:
 *   80-100  → SAFE    (green)
 *   60-79   → CAUTION (yellow)
 *   0-59    → DANGER  (red)
 */
public class RoadSafetyScorer {

    private static final String TAG = "RoadSafetyScorer";

    // ── Deduction constants ───────────────────────────────────────────────────
    private static final float HARSH_BRAKE_DEDUCTION    = 8f;
    private static final float SHARP_TURN_DEDUCTION     = 5f;
    private static final float NEAR_CRASH_DEDUCTION     = 20f;
    private static final float OVERSPEED_DEDUCTION      = 10f;

    /** Score recovers by this many points per second of safe driving */
    private static final float RECOVERY_RATE = 0.5f;

    /** Speed limit assumption (km/h) – can be made dynamic via map data later */
    private static final float DEFAULT_SPEED_LIMIT_KMH  = 80f;

    // ── State ─────────────────────────────────────────────────────────────────
    private float score = 100f;
    private long lastUpdateMs = System.currentTimeMillis();
    private float lastSpeedKmh = 0f;
    private float lastBearing = 0f;

    // ── Callback ──────────────────────────────────────────────────────────────
    public interface ScoreListener {
        void onScoreUpdated(int score, String band, String advice);
    }

    private final ScoreListener listener;

    public RoadSafetyScorer(ScoreListener listener) {
        this.listener = listener;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    public void onAccelerometerEvent(float resultantMs2) {
        // Harsh braking: large negative acceleration along travel axis
        // We approximate by checking if total G-force changed sharply
        if (resultantMs2 > 15f && resultantMs2 < 24.5f) {
            // Between 1.5g and 2.5g = harsh manoeuvre but not a crash
            applyDeduction(HARSH_BRAKE_DEDUCTION, "Harsh braking detected");
        }
    }

    public void onLocationUpdate(Location location) {
        applyRecovery();

        if (location.hasSpeed()) {
            float speedKmh = location.getSpeed() * 3.6f;

            // Overspeed
            if (speedKmh > DEFAULT_SPEED_LIMIT_KMH) {
                float excess = speedKmh - DEFAULT_SPEED_LIMIT_KMH;
                float deduction = Math.min(OVERSPEED_DEDUCTION, excess / 5f);
                applyDeduction(deduction, "Exceeding speed limit");
            }

            // Sharp turn detection via bearing change + speed
            float bearingDelta = Math.abs(location.getBearing() - lastBearing);
            if (bearingDelta > 180) bearingDelta = 360 - bearingDelta;
            if (bearingDelta > 45 && speedKmh > 30) {
                applyDeduction(SHARP_TURN_DEDUCTION, "Sharp turn at speed");
            }

            lastSpeedKmh = speedKmh;
            lastBearing = location.getBearing();
        }

        notifyListener();
    }

    public void onNearCrashEvent() {
        applyDeduction(NEAR_CRASH_DEDUCTION, "Near-crash event");
        notifyListener();
    }

    public int getScore() {
        return Math.round(score);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void applyDeduction(float amount, String reason) {
        score = Math.max(0, score - amount);
        notifyListener();
    }

    private void applyRecovery() {
        long now = System.currentTimeMillis();
        float secondsElapsed = (now - lastUpdateMs) / 1000f;
        score = Math.min(100, score + RECOVERY_RATE * secondsElapsed);
        lastUpdateMs = now;
    }

    private void notifyListener() {
        int rounded = getScore();
        String band;
        String advice;

        if (rounded >= 80) {
            band = "SAFE";
            advice = "Great driving! Keep maintaining safe distance and speed.";
        } else if (rounded >= 60) {
            band = "CAUTION";
            advice = "Slow down and avoid sharp manoeuvres.";
        } else {
            band = "DANGER";
            advice = "High risk detected. Pull over safely if possible.";
        }

        listener.onScoreUpdated(rounded, band, advice);
    }
}
