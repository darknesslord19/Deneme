package app.darknes.designlab;

import android.graphics.*;
import java.util.ArrayList;

/** How layers move, and one moment of a moving page. t runs 0..1 over the whole clip. */
final class Anim {
    static final String[] NAMES = {"Yok", "Nabız", "Zıpla", "Dön", "Salla", "Süzül", "Titre", "Jöle", "Çevir", "Yanıp sön",
            "Belir", "Büyüyerek gel", "Soldan gel", "Sağdan gel", "Aşağıdan gel", "Yukarıdan gel", "Soldan açıl"};

    static boolean any(Page p) {
        for (Layer l : p.layers) if (l.visible && l.anim != 0) return true;
        return false;
    }

    /** A private copy, so that drawing on another thread is safe from edits. */
    static Page copy(Page p) {
        Page out = new Page();
        out.w = p.w;
        out.h = p.h;
        out.bg = p.bg == null ? null : p.bg.clone();
        for (Layer l : p.layers) out.layers.add(l.copy());
        return out;
    }

    static Bitmap frame(Page page, float t, float seconds, int w, int h, boolean clear) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (!clear) c.drawColor(Color.WHITE);
        float k = Math.min(w / (float) page.w, h / (float) page.h);
        c.translate((w - page.w * k) / 2, (h - page.h * k) / 2);
        c.scale(k, k);
        c.clipRect(0, 0, page.w, page.h);
        if (!clear) Render.background(c, page.bg, page.w, page.h);
        for (Layer l : page.layers) {
            if (!l.visible) continue;
            if (l.anim == 0) { Render.layer(c, l, k); continue; }
            draw(c, page, l, t, seconds, k);
        }
        return b;
    }

    private static void draw(Canvas c, Page page, Layer l, float t, float seconds, float k) {
        // whole cycles, so that a looping clip has no jump
        int cycles = Math.max(1, Math.round(seconds / 1.5f * l.animSpeed / 2f));
        float u = t * cycles % 1f, wave = (float) Math.sin(2 * Math.PI * u);
        float arrive = Math.min(1, t / Math.max(.15f, .6f / l.animSpeed));       // entrances happen once, then rest
        float e = 1 - (1 - arrive) * (1 - arrive) * (1 - arrive);
        float x = l.cx, y = l.cy;
        if (l.group > 0) {                        // grouped layers turn and grow around one middle
            float sx = 0, sy = 0;
            int n = 0;
            for (Layer o : page.layers) if (o.group == l.group) { sx += o.cx; sy += o.cy; n++; }
            x = sx / n;
            y = sy / n;
        }
        c.save();
        int alpha = 255;
        switch (l.anim) {
            case 1: { float s = 1 + .1f * wave; c.scale(s, s, x, y); break; }
            case 2: c.translate(0, -page.h * .08f * Math.abs((float) Math.sin(2 * Math.PI * u))); break;
            case 3: c.rotate(360 * u, x, y); break;
            case 4: c.rotate(12 * wave, x, y); break;
            case 5: c.translate(page.w * .015f * (float) Math.cos(2 * Math.PI * u), page.h * .025f * wave); break;
            case 6: c.translate(page.w * .008f * (float) Math.sin(2 * Math.PI * u * 7), page.h * .006f * (float) Math.sin(2 * Math.PI * u * 9)); break;
            case 7: { float s = .1f * (float) Math.sin(4 * Math.PI * u); c.scale(1 + s, 1 - s, x, y); break; }
            case 8: { float s = (float) Math.cos(2 * Math.PI * u); c.scale(Math.abs(s) < .04f ? .04f : s, 1, x, y); break; }
            case 9: alpha = (int) (255 * (.5f + .5f * (float) Math.cos(2 * Math.PI * u))); break;
            case 10: alpha = (int) (255 * e); break;
            case 11: { float s = .05f + .95f * e; c.scale(s, s, x, y); break; }
            case 12: c.translate(-(1 - e) * page.w, 0); break;
            case 13: c.translate((1 - e) * page.w, 0); break;
            case 14: c.translate(0, (1 - e) * page.h); break;
            case 15: c.translate(0, -(1 - e) * page.h); break;
            case 16: {
                float reach = (float) Math.hypot(l.w, l.h) / 2 + 60;
                c.clipRect(x - reach, y - reach, x - reach + 2 * reach * arrive, y + reach);
                break;
            }
        }
        if (alpha < 255) c.saveLayerAlpha(null, Math.max(0, alpha));
        Render.layer(c, l, k);
        if (alpha < 255) c.restore();
        c.restore();
    }

    /** Frames drawn only when asked for, so a long clip does not fill the memory. */
    static java.util.List<Bitmap> frames(Page page, int count, float seconds, int w, int h, boolean clear) {
        return new java.util.AbstractList<Bitmap>() {
            @Override public Bitmap get(int i) { return frame(page, i / (float) count, seconds, w, h, clear); }
            @Override public int size() { return count; }
        };
    }

    static ArrayList<Integer> times(int count, int fps) {
        ArrayList<Integer> out = new ArrayList<>();
        for (int i = 0; i < count; i++) out.add(Math.round((i + 1) * 1000f / fps) - Math.round(i * 1000f / fps));
        return out;
    }
}
