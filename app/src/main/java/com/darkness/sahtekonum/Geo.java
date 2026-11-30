package com.darkness.sahtekonum;

import android.location.Location;

final class Geo {
    static double distance(double[] a, double[] b) {
        float[] r = new float[2];
        Location.distanceBetween(a[0], a[1], b[0], b[1], r);
        return r[0];
    }

    static float bearing(double[] a, double[] b) {
        float[] r = new float[2];
        Location.distanceBetween(a[0], a[1], b[0], b[1], r);
        return (r[1] + 360f) % 360f;
    }

    /** Baslangic noktasindan verilen yon (derece) ve mesafede (metre) yeni nokta. */
    static double[] move(double[] p, double bearingDeg, double meters) {
        double d = meters / 6371000.0, br = Math.toRadians(bearingDeg);
        double lat = Math.toRadians(p[0]), lng = Math.toRadians(p[1]);
        double lat2 = Math.asin(Math.sin(lat) * Math.cos(d) + Math.cos(lat) * Math.sin(d) * Math.cos(br));
        double lng2 = lng + Math.atan2(Math.sin(br) * Math.sin(d) * Math.cos(lat),
                Math.cos(d) - Math.sin(lat) * Math.sin(lat2));
        double deg = (Math.toDegrees(lng2) + 540) % 360 - 180;
        return new double[]{Math.toDegrees(lat2), deg};
    }

    static boolean valid(double lat, double lng) {
        return lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180;
    }
}
