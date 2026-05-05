package com.example.smartmotoristandcyclistsafetyapplication;

import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;


public class AccidentHotspotManager {

    private static final String TAG      = "HotspotManager";
    private static final String DB_URL   = "https://smart-motorist-cyclist-safety-default-rtdb.firebaseio.com/";
    private static final String DB_PATH  = "accident_hotspots";

    private final DatabaseReference dbRef;

    public interface HotspotsLoadedListener {
        void onHotspotsLoaded(List<AccidentHotspot> hotspots);
        void onError(String message);
    }

    public AccidentHotspotManager() {
        dbRef = FirebaseDatabase.getInstance(DB_URL).getReference(DB_PATH);
    }

    /**
     * Save a newly confirmed crash to Firebase so other users can see the hotspot.
     */
    public void saveHotspot(double latitude, double longitude, float peakG, String reason) {
        String key = dbRef.push().getKey();
        if (key == null) return;

        AccidentHotspot hotspot = new AccidentHotspot(
                key, latitude, longitude, System.currentTimeMillis(), peakG, reason);

        dbRef.child(key).setValue(hotspot)
                .addOnSuccessListener(v -> Log.d(TAG, "Hotspot saved: " + key))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to save hotspot: " + e.getMessage()));
    }


    public void loadHotspots(HotspotsLoadedListener listener) {
        dbRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<AccidentHotspot> list = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    AccidentHotspot h = child.getValue(AccidentHotspot.class);
                    if (h != null) list.add(h);
                }
                Log.d(TAG, "Loaded " + list.size() + " hotspots");
                listener.onHotspotsLoaded(list);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Load cancelled: " + error.getMessage());
                listener.onError(error.getMessage());
            }
        });
    }


    public ValueEventListener listenForHotspots(HotspotsLoadedListener listener) {
        ValueEventListener vel = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<AccidentHotspot> list = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    AccidentHotspot h = child.getValue(AccidentHotspot.class);
                    if (h != null) list.add(h);
                }
                listener.onHotspotsLoaded(list);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                listener.onError(error.getMessage());
            }
        };
        dbRef.addValueEventListener(vel);
        return vel;
    }

    public void removeListener(ValueEventListener listener) {
        dbRef.removeEventListener(listener);
    }
}
