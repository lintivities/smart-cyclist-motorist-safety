package com.example.smartmotoristandcyclistsafetyapplication;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class DashboardFragment extends Fragment {

    private Button btnStartRide, btnEmergencyTest;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_dashboard, container, false);

        btnStartRide = view.findViewById(R.id.btnStartRide);
        btnEmergencyTest = view.findViewById(R.id.btnEmergencyTest);

        btnStartRide.setOnClickListener(v -> {
            Toast.makeText(getContext(), "Start Ride clicked", Toast.LENGTH_SHORT).show();

            if (getActivity() != null) {
                getActivity().getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragment_container, new ActiveRideFragment())
                        .addToBackStack(null)
                        .commit();
            }
        });

        btnEmergencyTest.setOnClickListener(v -> {
            Toast.makeText(getContext(), "Emergency Test clicked", Toast.LENGTH_SHORT).show();

            if (getActivity() != null) {
                getActivity().getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragment_container, new EmergencyCountdownFragment())
                        .addToBackStack(null)
                        .commit();
            }
        });

        return view;
    }
}