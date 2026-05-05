package com.example.smartmotoristandcyclistsafetyapplication;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.Locale;

public class RideDetailFragment extends Fragment {

    private static final String DB_URL = "https://smart-motorist-cyclist-safety-default-rtdb.asia-southeast1.firebasedatabase.app/";

    public static RideDetailFragment newInstance(Ride ride) {
        RideDetailFragment f = new RideDetailFragment();
        Bundle args = new Bundle();
        args.putString("ride_id",   ride.rideId);
        args.putString("date",      ride.date);
        args.putFloat("distance",   ride.distanceKm);
        args.putFloat("avg_speed",  ride.avgSpeedKmh);
        args.putLong("duration",    ride.rideDuration);
        args.putInt("bumps",        ride.bumpCount);
        args.putDouble("start_lat", ride.startLat);
        args.putDouble("start_lon", ride.startLon);
        args.putDouble("end_lat",   ride.endLat);
        args.putDouble("end_lon",   ride.endLon);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_ride_detail, container, false);

        Bundle args = getArguments();
        if (args == null) return view;

        String rideId   = args.getString("ride_id", "");
        String date     = args.getString("date", "Unknown");
        float distance  = args.getFloat("distance", 0f);
        float avgSpeed  = args.getFloat("avg_speed", 0f);
        long duration   = args.getLong("duration", 0L);
        int bumps       = args.getInt("bumps", 0);
        double startLat = args.getDouble("start_lat", 0);
        double startLon = args.getDouble("start_lon", 0);
        double endLat   = args.getDouble("end_lat", 0);
        double endLon   = args.getDouble("end_lon", 0);

        // Format duration as HH:MM:SS
        long totalSec = duration / 1000;
        String formattedTime = String.format(Locale.US, "%02d:%02d:%02d",
                totalSec / 3600, (totalSec % 3600) / 60, totalSec % 60);

        // Bind all detail views
        bindText(view, R.id.tv_detail_date,     date);
        bindText(view, R.id.tv_detail_distance, String.format(Locale.US, "%.2f km", distance));
        bindText(view, R.id.tv_detail_speed,    String.format(Locale.US, "%.1f km/h", avgSpeed));
        bindText(view, R.id.tv_detail_time,     formattedTime);
        bindText(view, R.id.tv_detail_bumps,    bumps + " bumps detected");
        bindText(view, R.id.tv_detail_start,
                startLat != 0 ? String.format(Locale.US, "%.5f, %.5f", startLat, startLon) : "Not recorded");
        bindText(view, R.id.tv_detail_end,
                endLat != 0 ? String.format(Locale.US, "%.5f, %.5f", endLat, endLon) : "Not recorded");


        // ── Back button: simple TextView, navigates back to ride dashboard ──
        ImageButton btnBack = view.findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v ->
                    requireActivity().getSupportFragmentManager()
                            .beginTransaction()
                            .replace(R.id.fragment_container, new ActiveRideFragment())
                            .commit()
            );
        }

        return view;
    }

    /** Saves the ride to Firebase rides/{rideId} so it shows in history on next load */
    private void saveToFirebase(Ride ride) {
        DatabaseReference ref = FirebaseDatabase.getInstance(DB_URL)
                .getReference("rides")
                .child(ride.rideId);

        ref.setValue(ride)
                .addOnSuccessListener(v -> android.util.Log.d("RideDetail", "Ride synced to Firebase"))
                .addOnFailureListener(e -> android.util.Log.e("RideDetail", "Firebase sync failed: " + e.getMessage()));
    }

    private void bindText(View root, int id, String text) {
        TextView tv = root.findViewById(id);
        if (tv != null) tv.setText(text);
    }
}
