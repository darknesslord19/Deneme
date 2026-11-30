package com.darkness.sahtekonum;

import java.util.ArrayList;
import java.util.List;

/** Rota uzerinde her adimda verilen mesafe kadar ilerler. */
final class RouteWalker {
    static final int ONCE = 0, LOOP = 1, PINGPONG = 2;
    private final List<double[]> pts;
    private final int mode;
    private int next = 1, dir = 1;
    double[] pos;
    float bearing;
    boolean finished;
    /** Yol tarifiyle olusturulan rota: ilerleme kalan mesafe olarak gosterilir. */
    boolean navigation;

    RouteWalker(List<double[]> route, int mode) {
        this.pts = new ArrayList<>(route);
        this.mode = mode;
        this.pos = pts.get(0).clone();
    }

    void advance(double meters) {
        int guard = 0;
        while (meters > 0 && !finished && guard++ < 1000) {
            double[] target = pts.get(next);
            double d = Geo.distance(pos, target);
            if (d > 0.01) bearing = Geo.bearing(pos, target);
            if (d > meters) {
                pos = Geo.move(pos, bearing, meters);
                return;
            }
            pos = target.clone();
            meters -= d;
            pickNext();
        }
    }

    private void pickNext() {
        int n = next + dir;
        if (n >= 0 && n < pts.size()) { next = n; return; }
        if (mode == LOOP) next = 0;
        else if (mode == PINGPONG) { dir = -dir; next += dir; }
        else finished = true;
    }

    double remainingMeters() {
        if (finished) return 0;
        double m = Geo.distance(pos, pts.get(next));
        for (int i = next + 1; i < pts.size(); i++) m += Geo.distance(pts.get(i - 1), pts.get(i));
        return m;
    }

    String progress() {
        if (navigation) {
            double m = remainingMeters();
            return m < 1000 ? "kalan " + Math.round(m) + " m"
                    : "kalan " + (Math.round(m / 100) / 10.0) + " km";
        }
        return "hedef nokta " + (next + 1) + "/" + pts.size();
    }
}
