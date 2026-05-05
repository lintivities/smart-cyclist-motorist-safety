package com.example.smartmotoristandcyclistsafetyapplication;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import android.widget.ImageButton;

import java.util.ArrayList;

public class EmergencyCountdownFragment extends Fragment {

    private static final String TAG = "EmergCountdownFrag";

    private TextView tvCountdownTimer, tvAccidentInfo;
    private Button btnImOkay;

    private static final long COUNTDOWN_TIME_MS = 10000;
    private CountDownTimer countDownTimer;
    private boolean emergencyCancelled = false;

    private static final String USER_ID = "demoUser";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_emergency_countdown, container, false);

        tvCountdownTimer = view.findViewById(R.id.tv_countdown_timer);
        tvAccidentInfo = view.findViewById(R.id.tv_accident_info);
        btnImOkay = view.findViewById(R.id.btn_im_okay);

        startCountdown();

        btnImOkay.setOnClickListener(v -> {
            emergencyCancelled = true;
            if (countDownTimer != null) countDownTimer.cancel();
            Toast.makeText(getContext(), "Emergency Cancelled", Toast.LENGTH_SHORT).show();
            if (getActivity() != null) getActivity().getSupportFragmentManager().popBackStack();
        });
        btnBack = view.findViewById(R.id.btn_back);

        btnBack.setOnClickListener(v -> {
            if (countDownTimer != null) countDownTimer.cancel();
            getParentFragmentManager().popBackStack();
        });
        return view;
    }

    private void startCountdown() {
        countDownTimer = new CountDownTimer(COUNTDOWN_TIME_MS, 1000) {
            public void onTick(long millisUntilFinished) {
                long secondsLeft = millisUntilFinished / 1000;
                tvCountdownTimer.setText(String.format("%02d", secondsLeft));
            }

            public void onFinish() {
                tvCountdownTimer.setText("00");

                if (!emergencyCancelled) {
                    Toast.makeText(getContext(), "Emergency triggered!", Toast.LENGTH_SHORT).show();
                    triggerEmergencyService();
                }
            }
        }.start();
    }
    private ImageButton btnBack;
    private void triggerEmergencyService() {
        if (getContext() == null) return;
        EmergencyContactsManager.getContactsOnce(USER_ID, contacts -> {
            if (contacts == null || contacts.isEmpty()) {
                Toast.makeText(getContext(), "No emergency contacts saved!", Toast.LENGTH_SHORT).show();
                return;
            }

            ArrayList<String> phones = new ArrayList<>();
            ArrayList<String> emails = new ArrayList<>();

            for (Contact c : contacts) {
                if (c.getPhone() != null && !c.getPhone().trim().isEmpty()) {
                    phones.add(c.getPhone().trim());
                }
                if (c.getEmail() != null && !c.getEmail().trim().isEmpty()) {
                    emails.add(c.getEmail().trim());
                }
            }

            Log.d(TAG, "Triggering emergency: " + phones.size() + " phones, " + emails.size() + " emails");

            Intent serviceIntent = new Intent(requireContext(), EmergencyService.class);
            serviceIntent.putStringArrayListExtra("contacts", phones);
            serviceIntent.putStringArrayListExtra("emails", emails);

            androidx.core.content.ContextCompat.startForegroundService(requireContext(), serviceIntent);
        });
    }

    @Override
    public void onDestroyView() {
        if (countDownTimer != null) countDownTimer.cancel();
        super.onDestroyView();
    }
}
