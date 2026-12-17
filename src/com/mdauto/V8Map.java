package com.mdauto;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Map location picker built on osmdroid 6.1.18 (Apache-2.0, OpenStreetMap
 * tiles; see NOTICE). Original MDAuto code.
 *
 * Launch with extras (all optional):
 *   "lat", "lon"   initial centre / pre-selected point (double)
 *   "zoom"         initial zoom (double, default 15)
 *   "radius_m"     geofence radius to draw around the point (double)
 * Result intent extras: "lat", "lon" (double), "radius_m" (double).
 * Needs INTERNET (already declared) for tiles; the osmdroid res overlay
 * in libs/res-overlay/osmdroid must be merged by the integrator, and this
 * activity declared in the manifest (see V8-LIBRARIES-NOTES.md).
 */
public class V8Map extends Activity implements MapEventsReceiver {
    private MapView map;
    private Marker marker;
    private Polygon circle;
    private TextView readout;
    private GeoPoint picked;
    private double radiusM;

    /** Must run before any MapView is created (tile cache + user agent;
     *  OSM tile policy requires an identifying user agent). */
    public static void initOsmdroid(Context ctx) {
        SharedPreferences prefs =
                PreferenceManager.getDefaultSharedPreferences(ctx);
        Configuration.getInstance().load(ctx, prefs);
        Configuration.getInstance().setUserAgentValue(
                ctx.getPackageName() + "/8.0 (MDAuto automation)");
    }

    /** A configured MapView for embedding (geofence preview etc.). */
    public static MapView makeMapView(Context ctx, double lat, double lon,
                                      double zoom) {
        initOsmdroid(ctx);
        MapView mv = new MapView(ctx);
        mv.setTileSource(TileSourceFactory.MAPNIK);
        mv.setMultiTouchControls(true);
        mv.getController().setZoom(zoom > 0 ? zoom : 15.0);
        mv.getController().setCenter(new GeoPoint(lat, lon));
        return mv;
    }

    /** Draw a geofence circle; returns the overlay so callers can remove
     *  or restyle it. */
    public static Polygon addGeofenceCircle(MapView mv, double lat,
                                            double lon, double radiusM) {
        Polygon p = new Polygon(mv);
        p.setPoints(Polygon.pointsAsCircle(new GeoPoint(lat, lon), radiusM));
        p.getFillPaint().setColor(Color.argb(48, 33, 150, 243));
        p.getOutlinePaint().setColor(Color.rgb(33, 150, 243));
        p.getOutlinePaint().setStrokeWidth(3f);
        mv.getOverlays().add(p);
        mv.invalidate();
        return p;
    }

    /** Draw a track/route polyline from parallel lat/lon arrays. */
    public static Polyline addTrack(MapView mv, double[] lats, double[] lons) {
        List<GeoPoint> pts = new ArrayList<>();
        int n = Math.min(lats.length, lons.length);
        for (int i = 0; i < n; i++) pts.add(new GeoPoint(lats[i], lons[i]));
        Polyline line = new Polyline(mv);
        line.setPoints(pts);
        line.getOutlinePaint().setColor(Color.rgb(244, 67, 54));
        line.getOutlinePaint().setStrokeWidth(5f);
        mv.getOverlays().add(line);
        mv.invalidate();
        return line;
    }

    /** Great-circle distance in metres (osmdroid GeoPoint). */
    public static double distanceM(double lat1, double lon1,
                                   double lat2, double lon2) {
        return new GeoPoint(lat1, lon1)
                .distanceToAsDouble(new GeoPoint(lat2, lon2));
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        initOsmdroid(this);
        Intent in = getIntent();
        double lat = in.getDoubleExtra("lat", 35.6892);   // Tehran default
        double lon = in.getDoubleExtra("lon", 51.3890);
        double zoom = in.getDoubleExtra("zoom", 15.0);
        radiusM = in.getDoubleExtra("radius_m", 0);

        FrameLayout root = new FrameLayout(this);
        map = makeMapView(this, lat, lon, zoom);
        root.addView(map, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        MyLocationNewOverlay myLoc = new MyLocationNewOverlay(
                new GpsMyLocationProvider(this), map);
        myLoc.enableMyLocation();
        map.getOverlays().add(myLoc);
        map.getOverlays().add(new MapEventsOverlay(this));

        picked = new GeoPoint(lat, lon);
        marker = new Marker(map);
        marker.setPosition(picked);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle("Picked location");
        map.getOverlays().add(marker);
        redrawCircle();

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.argb(220, 255, 255, 255));
        readout = new TextView(this);
        readout.setPadding(Ui.dp(this, 12), Ui.dp(this, 8),
                Ui.dp(this, 8), Ui.dp(this, 8));
        updateReadout();
        Button myBtn = Ui.fixButton(new Button(this));
        myBtn.setText("My location");
        myBtn.setOnClickListener(v -> centreOnMyLocation());
        Button okBtn = Ui.fixButton(new Button(this));
        okBtn.setText("Use this point");
        okBtn.setOnClickListener(v -> finishWithResult());
        bar.addView(readout, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(myBtn, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(okBtn, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.gravity = Gravity.BOTTOM;
        root.addView(bar, barLp);
        setContentView(root);
    }

    private void redrawCircle() {
        if (circle != null) map.getOverlays().remove(circle);
        if (radiusM > 0 && picked != null)
            circle = addGeofenceCircle(map, picked.getLatitude(),
                    picked.getLongitude(), radiusM);
    }

    private void updateReadout() {
        if (readout != null && picked != null)
            readout.setText(String.format(Locale.US, "%.6f, %.6f%s",
                    picked.getLatitude(), picked.getLongitude(),
                    radiusM > 0 ? String.format(Locale.US,
                            "  r=%.0f m", radiusM) : ""));
    }

    private void centreOnMyLocation() {
        try {
            LocationManager lm = (LocationManager)
                    getSystemService(LOCATION_SERVICE);
            Location best = null;
            for (String provider : new String[]{
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER}) {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null
                        || l.getTime() > best.getTime())) best = l;
            }
            if (best != null) {
                picked = new GeoPoint(best.getLatitude(),
                        best.getLongitude());
                marker.setPosition(picked);
                map.getController().animateTo(picked);
                redrawCircle();
                updateReadout();
                map.invalidate();
            }
        } catch (SecurityException ignored) {
            // Location permission not granted; picker still works by tap.
        }
    }

    private void finishWithResult() {
        Intent out = new Intent();
        out.putExtra("lat", picked.getLatitude());
        out.putExtra("lon", picked.getLongitude());
        out.putExtra("radius_m", radiusM);
        setResult(RESULT_OK, out);
        finish();
    }

    @Override public boolean singleTapConfirmedHelper(GeoPoint p) {
        picked = p;
        marker.setPosition(p);
        redrawCircle();
        updateReadout();
        map.invalidate();
        return true;
    }

    @Override public boolean longPressHelper(GeoPoint p) {
        return singleTapConfirmedHelper(p);
    }

    @Override protected void onResume() {
        super.onResume();
        if (map != null) map.onResume();
    }

    @Override protected void onPause() {
        super.onPause();
        if (map != null) map.onPause();
    }
}
