package com.example.smartmotoristandcyclistsafetyapplication;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polygon;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

/**
 * SafeRouteFragment
 *
 * Shows the OSMDroid map with:
 *  - Current position marker
 *  - Accident hotspot danger zones (red circles) pulled from Firebase
 *  - Live road safety score card
 *  - Crash alert dialog when CrashDetectionService fires
 *
 * Add to MainActivity navigation as: nav_safe_route → new SafeRouteFragment()
 */
public class SafeRouteFragment extends Fragment {

    private static final String TAG = "SafeRouteFragment";

    private MapView map;
    private TextView tvScore, tvBand, tvAdvice, tvCrashAlert;

    private AccidentHotspotManager hotspotManager;
    private List<AccidentHotspot> hotspots = new ArrayList<>();

    private BroadcastReceiver crashReceiver;
    private BroadcastReceiver scoreReceiver;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Context ctx = requireContext();
        Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue(ctx.getPackageName());
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_safe_route, container, false);

        map      = view.findViewById(R.id.safeRouteMap);
        tvScore  = view.findViewById(R.id.tvSafetyScore);
        tvBand   = view.findViewById(R.id.tvSafetyBand);
        tvAdvice = view.findViewById(R.id.tvSafetyAdvice);
        tvCrashAlert = view.findViewById(R.id.tvCrashAlert);

        setupMap();

        hotspotManager = new AccidentHotspotManager();
        loadHotspotsFromFirebase();

        startCrashDetectionService();
        registerReceivers();

        return view;
    }

    // ── Map setup ─────────────────────────────────────────────────────────────

    private void setupMap() {
        map.setTileSource(TileSourceFactory.MAPNIK);
        map.setMultiTouchControls(true);

        IMapController controller = map.getController();
        controller.setZoom(16.0);

        Location loc = RideTrackingService.lastKnownLocation;
        GeoPoint center = (loc != null)
                ? new GeoPoint(loc.getLatitude(), loc.getLongitude())
                : new GeoPoint(-1.2921, 36.8219); // Nairobi default

        controller.setCenter(center);
    }

    // ── Hotspot loading ───────────────────────────────────────────────────────

    private void loadHotspotsFromFirebase() {
        hotspotManager.loadHotspots(new AccidentHotspotManager.HotspotsLoadedListener() {
            @Override
            public void onHotspotsLoaded(List<AccidentHotspot> loaded) {
                hotspots = loaded;
                drawHotspots();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(requireContext(),
                        "Could not load safety data: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void drawHotspots() {
        if (map == null) return;

        for (AccidentHotspot h : hotspots) {
            GeoPoint point = new GeoPoint(h.getLatitude(), h.getLongitude());

            // Danger zone circle – radius and colour by severity
            Polygon circle = new Polygon();
            circle.setPoints(Polygon.pointsAsCircle(point, 80.0)); // radius in meters
            circle.getFillPaint().setColor(0x55FF0000);
            circle.getOutlinePaint().setColor(Color.RED);
            circle.getOutlinePaint().setStrokeWidth(2f);
            map.getOverlays().add(circle);

            double radius;
            int fill;
            int stroke;

            switch (h.getSeverity()) {
                case 3:
                    radius = 80.0;
                    fill = 0x55FF0000;
                    stroke = Color.RED;
                    break;
                case 2:
                    radius = 60.0;
                    fill = 0x55FF8C00;
                    stroke = Color.parseColor("#FF8C00");
                    break;
                default:
                    radius = 40.0;
                    fill = 0x55FFFF00;
                    stroke = Color.YELLOW;
                    break;
            }



            // Marker with info
            Marker marker = new Marker(map);
            marker.setPosition(point);
            marker.setTitle("Accident Hotspot");
            marker.setSnippet(String.format("Peak: %.1fG – %s", h.getPeakG(), h.getReason()));
            marker.setIcon(ContextCompat.getDrawable(requireContext(), android.R.drawable.ic_dialog_alert));
            map.getOverlays().add(marker);
        }

        // Draw the user's travelled route (green = safe segments)
        drawSafeRoute();

        map.invalidate();
    }

    private void drawSafeRoute() {
        if (RideTrackingService.routePoints == null || RideTrackingService.routePoints.isEmpty()) return;

        List<GeoPoint> points = new ArrayList<>();
        for (Location loc : RideTrackingService.routePoints) {
            points.add(new GeoPoint(loc.getLatitude(), loc.getLongitude()));
        }

        // Color each segment based on proximity to hotspots
        for (int i = 0; i < points.size() - 1; i++) {
            GeoPoint from = points.get(i);
            GeoPoint to   = points.get(i + 1);

            int color = segmentColor(from);

            Polyline segment = new Polyline();
            segment.addPoint(from);
            segment.addPoint(to);
            segment.setWidth(10f);
            segment.setColor(color);
            map.getOverlays().add(segment);
        }
    }

    /** Returns a colour for a route point based on how close it is to a hotspot. */
    private int segmentColor(GeoPoint point) {
        double minDistM = Double.MAX_VALUE;

        for (AccidentHotspot h : hotspots) {
            double dist = distanceMetres(point.getLatitude(), point.getLongitude(),
                    h.getLatitude(), h.getLongitude());
            if (dist < minDistM) minDistM = dist;
        }

        if (minDistM < 100) return 0xFFFF0000;       // Red – danger
        if (minDistM < 300) return 0xFFFF8C00;       // Orange – caution
        return 0xFF4CAF50;                            // Green – safe
    }

    /** Haversine distance in metres. */
    private double distanceMetres(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    // ── CrashDetectionService ────────────────────────────────────────────────

    private void startCrashDetectionService() {
        Intent serviceIntent = new Intent(requireContext(), CrashDetectionService.class);
        ContextCompat.startForegroundService(requireContext(), serviceIntent);
    }

    // ── Broadcast receivers ───────────────────────────────────────────────────

    private void registerReceivers() {
        // Crash detected
        crashReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                float peakG   = intent.getFloatExtra(CrashDetectionService.EXTRA_PEAK_G, 0f);
                String reason = intent.getStringExtra(CrashDetectionService.EXTRA_REASON);

                tvCrashAlert.setVisibility(View.VISIBLE);
                tvCrashAlert.setText(String.format("⚠ CRASH DETECTED\n%.1fG – %s", peakG, reason));

                // Reload hotspots to show the new one
                loadHotspotsFromFirebase();
            }
        };

        // Score updated
        scoreReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                int score    = intent.getIntExtra(CrashDetectionService.EXTRA_SCORE, 100);
                String band  = intent.getStringExtra(CrashDetectionService.EXTRA_BAND);
                String advice= intent.getStringExtra(CrashDetectionService.EXTRA_ADVICE);

                tvScore.setText(String.valueOf(score));
                tvBand.setText(band);
                tvAdvice.setText(advice);

                // Colour the score based on band
                int color;
                switch (band != null ? band : "") {
                    case "DANGER":  color = Color.RED;                        break;
                    case "CAUTION": color = Color.parseColor("#FF8C00");      break;
                    default:        color = Color.parseColor("#4CAF50");      break;
                }
                tvScore.setTextColor(color);
                tvBand.setTextColor(color);
            }
        };

        IntentFilter crashFilter = new IntentFilter(CrashDetectionService.ACTION_CRASH_DETECTED);
        IntentFilter scoreFilter = new IntentFilter(CrashDetectionService.ACTION_SCORE_UPDATED);

        requireContext().registerReceiver(crashReceiver, crashFilter, Context.RECEIVER_NOT_EXPORTED);
        requireContext().registerReceiver(scoreReceiver, scoreFilter, Context.RECEIVER_NOT_EXPORTED);
    }

    @Override
    public void onDestroyView() {
        if (crashReceiver != null) requireContext().unregisterReceiver(crashReceiver);
        if (scoreReceiver != null) requireContext().unregisterReceiver(scoreReceiver);
        super.onDestroyView();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (map != null) map.onResume();
    }

    @Override
    public void onPause() {
        if (map != null) map.onPause();
        super.onPause();
    }
}

