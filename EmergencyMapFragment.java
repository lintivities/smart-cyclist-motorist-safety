package com.example.smartmotoristandcyclistsafetyapplication;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

public class EmergencyMapFragment extends Fragment {

    private static final int LOCATION_REQ = 101;

    private MapView map;
    private Marker currentLocationMarker;
    private Marker startLocationMarker;
    private Polyline routePolyline;

    private ImageButton btnBack, btnCountdown, btnContacts, btnAddContact;
    private TextView tvSpeedValue, tvSpeedUnit;

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;

    private final List<GeoPoint> liveRoutePoints = new ArrayList<>();
    private boolean firstLocationCaptured = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Context ctx = requireContext();
        Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue(ctx.getPackageName());
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_map, container, false);

        map = view.findViewById(R.id.mapView);
        tvSpeedValue = view.findViewById(R.id.tvSpeedValue);
        tvSpeedUnit = view.findViewById(R.id.tvSpeedUnit);

        btnBack = view.findViewById(R.id.btn_back);
        btnCountdown = view.findViewById(R.id.btn_emergency_countdown);
        btnContacts = view.findViewById(R.id.btn_emergency_contacts);
        btnAddContact = view.findViewById(R.id.btn_add_contact);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        setupMap();
        setupButtons();
        setupLocationCallback();
        checkLocationPermissionAndStart();

        return view;
    }

    private void setupMap() {
        if (map == null) return;

        map.setTileSource(TileSourceFactory.MAPNIK);
        map.setMultiTouchControls(true);

        IMapController controller = map.getController();
        controller.setZoom(18.0);
        controller.setCenter(new GeoPoint(-1.2921, 36.8219));
    }

    private void setupButtons() {
        btnBack.setOnClickListener(v -> handleBackNavigation());

        btnCountdown.setOnClickListener(v -> {
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, new EmergencyCountdownFragment())
                    .addToBackStack(null)
                    .commit();
        });

        btnContacts.setOnClickListener(v -> {
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, new EmergencyContactsFragment())
                    .addToBackStack(null)
                    .commit();
        });

        btnAddContact.setOnClickListener(v -> {
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, new EmergencyContactsFragment())
                    .addToBackStack(null)
                    .commit();
        });
    }

    private void handleBackNavigation() {
        if (!isAdded()) return;

        stopLocationUpdates();

        if (getParentFragmentManager().getBackStackEntryCount() > 0) {
            getParentFragmentManager().popBackStack();
        } else {
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, new ActiveRideFragment())
                    .commit();
        }
    }

    private void setupLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                Location location = locationResult.getLastLocation();
                if (location != null) {
                    updateMapWithLocation(location);
                }
            }
        };
    }

    private void checkLocationPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_REQ
            );
        } else {
            startLocationUpdates();
        }
    }

    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        LocationRequest request = LocationRequest.create();
        request.setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY);
        request.setInterval(2000);
        request.setFastestInterval(1000);

        fusedLocationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper());

        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                updateMapWithLocation(location);
            }
        });
    }

    private void stopLocationUpdates() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    private void updateMapWithLocation(Location loc) {
        if (map == null) return;

        GeoPoint point = new GeoPoint(loc.getLatitude(), loc.getLongitude());

        if (!firstLocationCaptured) {
            firstLocationCaptured = true;

            startLocationMarker = new Marker(map);
            startLocationMarker.setPosition(point);
            startLocationMarker.setTitle("Start Point");
            startLocationMarker.setAlpha(1.0f);
            startLocationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            startLocationMarker.setIcon(
                    ContextCompat.getDrawable(requireContext(), R.drawable.ic_start_marker)
            );
            map.getOverlays().add(startLocationMarker);
        }

        if (currentLocationMarker == null) {
            currentLocationMarker = new Marker(map);
            currentLocationMarker.setTitle("You are here");
            currentLocationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            currentLocationMarker.setFlat(true);
            currentLocationMarker.setAlpha(1.0f);
            currentLocationMarker.setIcon(
                    ContextCompat.getDrawable(requireContext(), R.drawable.ic_big_red_marker)
            );
            map.getOverlays().add(currentLocationMarker);
        }

        currentLocationMarker.setPosition(point);
        currentLocationMarker.setRotation(loc.getBearing());

        if (liveRoutePoints.isEmpty() || distanceBetween(liveRoutePoints.get(liveRoutePoints.size() - 1), point) > 3) {
            liveRoutePoints.add(point);
            drawLiveRoute();
        }

        map.getController().animateTo(point);

        if (loc.hasSpeed()) {
            float speedKmh = loc.getSpeed() * 3.6f;
            tvSpeedValue.setText(String.valueOf(Math.round(speedKmh)));
        } else {
            tvSpeedValue.setText("0");
        }

        map.invalidate();
    }

    private void drawLiveRoute() {
        if (map == null || liveRoutePoints.isEmpty()) return;

        if (routePolyline != null) {
            map.getOverlays().remove(routePolyline);
        }

        routePolyline = new Polyline();
        routePolyline.setPoints(new ArrayList<>(liveRoutePoints));
        routePolyline.setWidth(8f);
        routePolyline.setColor(0xFF2196F3);

        map.getOverlays().add(routePolyline);
        map.invalidate();
    }

    private double distanceBetween(GeoPoint p1, GeoPoint p2) {
        float[] results = new float[1];
        Location.distanceBetween(
                p1.getLatitude(), p1.getLongitude(),
                p2.getLatitude(), p2.getLongitude(),
                results
        );
        return results[0];
    }

    @Override
    public void onResume() {
        super.onResume();
        if (map != null) map.onResume();

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();
        }
    }

    @Override
    public void onPause() {
        stopLocationUpdates();
        if (map != null) map.onPause();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        stopLocationUpdates();
        if (map != null) {
            map.onDetach();
            map = null;
        }
        super.onDestroyView();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_REQ && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();
        } else {
            Toast.makeText(requireContext(), "Location permission denied", Toast.LENGTH_SHORT).show();
        }
    }
}
