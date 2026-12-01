package com.darkness.sahtekonum;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Gorunen alandaki trafik lambalari ve sabit hiz kameralari (OpenStreetMap).
 * Tum alanlara ana is parcaciginda erisilir; yalnizca ag istegi arka planda calisir.
 */
final class RoadLayer {
    private static final int LIGHT_ZOOM = 14, CAMERA_ZOOM = 12;
    private static final long RETRY_MS = 30000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Consumer<String> script, message;
    private boolean lights, cameras, scheduled, loading, announce, closed;
    private double south, west, north, east;
    private int zoom;
    private double[] covered; // yuklenmis kutu: guney, bati, kuzey, dogu
    private boolean coveredLights, coveredCameras;
    private long blockedUntil;
    private int generation;

    RoadLayer(Consumer<String> script, Consumer<String> message) {
        this.script = script;
        this.message = message;
    }

    /** byUser: kullanici az once degistirdiyse sonuc bildirilir. */
    void setEnabled(boolean showLights, boolean showCameras, boolean byUser) {
        lights = showLights;
        cameras = showCameras;
        generation++;
        covered = null;
        blockedUntil = 0;
        announce = byUser && (lights || cameras);
        script.accept("setRoadItems([])");
        if (announce && zoom < (cameras ? CAMERA_ZOOM : LIGHT_ZOOM)) {
            message.accept("İşaretleri görmek için haritayı yakınlaştırın");
        }
        schedule(100);
    }

    void onView(double s, double w, double n, double e, int z) {
        south = s;
        west = w;
        north = n;
        east = e;
        zoom = z;
        schedule(1200);
    }

    void close() {
        closed = true;
        handler.removeCallbacksAndMessages(null);
    }

    // Surekli kaydirmada (takip modu) zamanlayici sifirlanmaz; yoksa hic yuklenmez
    private void schedule(long delay) {
        if (scheduled || closed) return;
        scheduled = true;
        handler.postDelayed(() -> {
            scheduled = false;
            load();
        }, delay);
    }

    private void load() {
        boolean wantLights = lights && zoom >= LIGHT_ZOOM;
        boolean wantCameras = cameras && zoom >= CAMERA_ZOOM;
        if (closed || loading || (!wantLights && !wantCameras)) return;
        if (System.currentTimeMillis() < blockedUntil) return;
        if (covered != null && south >= covered[0] && west >= covered[1] && north <= covered[2]
                && east <= covered[3] && coveredLights == wantLights && coveredCameras == wantCameras) {
            return;
        }
        double padLat = (north - south) * 0.5, padLng = (east - west) * 0.5;
        double[] box = {Math.max(-90, south - padLat), Math.max(-180, west - padLng),
                Math.min(90, north + padLat), Math.min(180, east + padLng)};
        String area = String.format(Locale.US, "(%.5f,%.5f,%.5f,%.5f)", box[0], box[1], box[2], box[3]);
        StringBuilder q = new StringBuilder("[out:json][timeout:25];");
        if (wantCameras) {
            q.append("relation[\"type\"=\"enforcement\"][\"enforcement\"=\"maxspeed\"]").append(area)
                    .append("->.r;");
        }
        q.append('(');
        if (wantLights) q.append("node[\"highway\"=\"traffic_signals\"]").append(area).append(';');
        if (wantCameras) {
            q.append("node[\"highway\"=\"speed_camera\"]").append(area).append(';');
            q.append("node(r.r:\"device\");");
        }
        q.append(");out body 1500;");

        loading = true;
        int requested = generation;
        String query = q.toString();
        new Thread(() -> {
            JSONArray items = new JSONArray();
            int[] count = new int[2];
            String failure = null;
            try {
                JSONArray elements = Places.overpass(query, 30000).getJSONArray("elements");
                for (int i = 0; i < elements.length(); i++) {
                    JSONObject e = elements.getJSONObject(i);
                    if (!e.has("lat")) continue;
                    JSONObject tags = e.optJSONObject("tags");
                    boolean light = tags != null && "traffic_signals".equals(tags.optString("highway"));
                    String limit = tags == null ? "" : tags.optString("maxspeed");
                    count[light ? 0 : 1]++;
                    items.put(new JSONArray().put(e.getDouble("lat")).put(e.getDouble("lon"))
                            .put(light ? 0 : 1)
                            .put(light ? "" : limit.isEmpty() ? "Hız kamerası" : "Hız kamerası • sınır " + limit));
                }
            } catch (IOException | JSONException ex) {
                failure = String.valueOf(ex.getMessage());
            }
            String error = failure;
            handler.post(() -> {
                loading = false;
                if (closed) return;
                if (requested != generation) {
                    schedule(100);
                    return;
                }
                if (error != null) {
                    blockedUntil = System.currentTimeMillis() + RETRY_MS;
                    message.accept("Yol işaretleri alınamadı. Biraz sonra haritayı kaydırın.");
                    return;
                }
                covered = box;
                coveredLights = wantLights;
                coveredCameras = wantCameras;
                script.accept("setRoadItems(" + items + ")");
                if (announce) {
                    announce = false;
                    String text = "";
                    if (wantLights) text += count[0] + " trafik lambası  ";
                    if (wantCameras) text += count[1] + " hız kamerası";
                    message.accept("Bu çevrede kayıtlı: " + text.trim());
                }
                schedule(1200); // yukleme sirasinda harita kaydiysa
            });
        }).start();
    }
}
