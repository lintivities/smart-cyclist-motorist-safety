package com.example.smartmotoristandcyclistsafetyapplication;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Locale;

public class RideAdapter extends RecyclerView.Adapter<RideAdapter.RideViewHolder> {

    public interface OnRideClickListener {
        void onRideClick(Ride ride);
    }

    private final List<Ride> rides;
    private OnRideClickListener clickListener;

    public RideAdapter(List<Ride> rides) {
        this.rides = rides;
    }

    public void setOnRideClickListener(OnRideClickListener listener) {
        this.clickListener = listener;
    }

    @NonNull
    @Override
    public RideViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_ride_history, parent, false);
        return new RideViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RideViewHolder holder, int position) {
        holder.bind(rides.get(position), clickListener);
    }

    @Override
    public int getItemCount() {
        return rides.size();
    }

    static class RideViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvDate;
        private final TextView tvDistance;

        RideViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDate     = itemView.findViewById(R.id.tv_ride_date);
            tvDistance = itemView.findViewById(R.id.tv_ride_distance);
        }

        void bind(Ride ride, OnRideClickListener listener) {
            // Show only date and distance in the monthly history list
            tvDate.setText(ride.date != null ? ride.date : "Unknown date");
            tvDistance.setText(String.format(Locale.US, "%.2f km", ride.distanceKm));

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onRideClick(ride);
            });
        }
    }
}
