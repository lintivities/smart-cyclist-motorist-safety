package com.example.smartmotoristandcyclistsafetyapplication;

/**
 * Ride data model — stored in Firebase under rides/{rideId}
 *
 * Includes full date, start/end GPS coordinates, speed, distance, duration, bumps.
 */
public class Ride {

    public String rideId;

    /** Full date + time: "23 Apr 2024, 08:30" */
    public String date;

    /** Distance covered in kilometres */
    public float distanceKm;

    /** Average speed in km/h */
    public float avgSpeedKmh;

    /** Total ride duration in milliseconds */
    public long rideDuration;

    /** Number of road bumps detected */
    public int bumpCount;

    /** GPS coordinates where the ride started */
    public double startLat;
    public double startLon;

    /** GPS coordinates where the ride ended */
    public double endLat;
    public double endLon;

    // Required empty constructor for Firebase deserialization
    public Ride() {}

    public Ride(String rideId, String date, float distanceKm, float avgSpeedKmh,
                long rideDuration, int bumpCount,
                double startLat, double startLon,
                double endLat, double endLon) {
        this.rideId       = rideId;
        this.date         = date;
        this.distanceKm   = distanceKm;
        this.avgSpeedKmh  = avgSpeedKmh;
        this.rideDuration = rideDuration;
        this.bumpCount    = bumpCount;
        this.startLat     = startLat;
        this.startLon     = startLon;
        this.endLat       = endLat;
        this.endLon       = endLon;
    }

    /** Returns duration formatted as HH:MM:SS */
    public String getFormattedDuration() {
        long totalSeconds = rideDuration / 1000;
        long hours   = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
    }

    /** Returns a short duration string like "34 min" or "1 hr 12 min" */
    public String getShortDuration() {
        long totalMinutes = rideDuration / 60000;
        if (totalMinutes < 60) return totalMinutes + " min";
        long h = totalMinutes / 60;
        long m = totalMinutes % 60;
        return h + " hr " + (m > 0 ? m + " min" : "");
    }
}
