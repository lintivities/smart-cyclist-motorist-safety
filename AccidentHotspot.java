package com.example.smartmotoristandcyclistsafetyapplication;


public class AccidentHotspot {

    private String id;
    private double latitude;
    private double longitude;
    private long timestamp;
    private float peakG;
    private String reason;
    private int severity;
    public AccidentHotspot() {}

    public AccidentHotspot(String id, double latitude, double longitude,
                           long timestamp, float peakG, String reason) {
        this.id = id;
        this.latitude = latitude;
        this.longitude = longitude;
        this.timestamp = timestamp;
        this.peakG = peakG;
        this.reason = reason;
        this.severity = peakG >= 4f ? 3 : (peakG >= 2.5f ? 2 : 1);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public float getPeakG() { return peakG; }
    public void setPeakG(float peakG) { this.peakG = peakG; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public int getSeverity() { return severity; }
    public void setSeverity(int severity) { this.severity = severity; }
}
