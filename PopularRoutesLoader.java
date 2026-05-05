package com.example.smartmotoristandcyclistsafetyapplication;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads the real GPS cycling routes extracted from your Strava dataset.
 *
 * Place popular_routes.json in:  app/src/main/assets/popular_routes.json
 *
 * Returns a list of routes, each route being a list of GeoPoints.
 * These are real routes from your area — they represent where people
 * actually ride/drive and can be shown as recommended safe paths.
 */
public class PopularRoutesLoader {

    private static final String TAG = "PopularRoutesLoader";

    public interface RoutesLoadedCallback {
        void onRoutesLoaded(List<List<GeoPoint>> routes);
    }

    /**
     * Load routes from assets/popular_routes.json on a background thread,
     * then call back on the main thread.
     */
    public static void loadAsync(Context context, RoutesLoadedCallback callback) {
        new Thread(() -> {
            List<List<GeoPoint>> result = loadSync(context);
            android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
            mainHandler.post(() -> callback.onRoutesLoaded(result));
        }).start();
    }

    private static List<List<GeoPoint>> loadSync(Context context) {
        List<List<GeoPoint>> routes = new ArrayList<>();
        try {
            InputStream is = context.getAssets().open("popular_routes.json");
            byte[] buffer = new byte[is.available()];
            is.read(buffer);
            is.close();

            String json = new String(buffer, StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(json);
            JSONArray routesArray = root.getJSONArray("routes");

            for (int i = 0; i < routesArray.length(); i++) {
                JSONArray pointsArray = routesArray.getJSONArray(i);
                List<GeoPoint> route = new ArrayList<>();

                for (int j = 0; j < pointsArray.length(); j++) {
                    JSONArray pt = pointsArray.getJSONArray(j);
                    double lat = pt.getDouble(0);
                    double lon = pt.getDouble(1);
                    route.add(new GeoPoint(lat, lon));
                }

                if (route.size() >= 2) routes.add(route);
            }

            Log.d(TAG, "Loaded " + routes.size() + " popular routes");
        } catch (Exception e) {
            Log.e(TAG, "Failed to load popular_routes.json: " + e.getMessage());
        }
        return routes;
    }
}

