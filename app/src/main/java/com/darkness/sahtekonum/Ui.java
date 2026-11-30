package com.darkness.sahtekonum;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Ortak tasarim parcalari: renkler, butonlar ve alttan acilan menu. */
final class Ui {
    static final int BG = 0xFF0E1218, SURFACE = 0xFF161C24, CARD = 0xFF202833, ACCENT = 0xFF00D6A1,
            TEXT = 0xFFF2F5F8, MUTED = 0xFF8D99A8, DANGER = 0xFFFF5470, ON_ACCENT = 0xFF06231B;

    static final class Item {
        final int icon;
        final String title, subtitle;
        final boolean selected;
        final Runnable action;

        Item(int icon, String title, String subtitle, boolean selected, Runnable action) {
            this.icon = icon;
            this.title = title;
            this.subtitle = subtitle;
            this.selected = selected;
            this.action = action;
        }
    }

    static List<Item> items() { return new ArrayList<>(); }

    static int dp(View v, float n) { return Math.round(n * v.getResources().getDisplayMetrics().density); }

    static int dp(Activity a, float n) { return Math.round(n * a.getResources().getDisplayMetrics().density); }

    static GradientDrawable shape(Activity a, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(a, radius));
        return g;
    }

    static Drawable ripple(Activity a, int color, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), shape(a, color, radius),
                shape(a, Color.WHITE, radius));
    }

    static TextView text(Activity a, String s, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    static ImageView icon(Activity a, int res, int color) {
        ImageView i = new ImageView(a);
        i.setImageResource(res);
        i.setImageTintList(ColorStateList.valueOf(color));
        return i;
    }

    /** Yuvarlak, golgeli ikon butonu. */
    static ImageView fab(Activity a, int res, String description, View.OnClickListener l) {
        ImageView i = icon(a, res, TEXT);
        int pad = dp(a, 12);
        i.setPadding(pad, pad, pad, pad);
        i.setBackground(ripple(a, SURFACE, 24));
        i.setElevation(dp(a, 6));
        i.setContentDescription(description);
        i.setOnClickListener(l);
        return i;
    }

    /** Ustte ikon, altta yazi bulunan kutu buton. */
    static final class Tile extends LinearLayout {
        final ImageView image;
        final TextView label;
        private final Activity activity;

        Tile(Activity a, int res, String text, OnClickListener l) {
            super(a);
            activity = a;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            setPadding(Ui.dp(a, 2), Ui.dp(a, 9), Ui.dp(a, 2), Ui.dp(a, 8));
            image = icon(a, res, TEXT);
            addView(image, new LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22)));
            label = Ui.text(a, text, 11, MUTED, true);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setPadding(0, Ui.dp(a, 4), 0, 0);
            addView(label);
            setOnClickListener(l);
            setActive(false);
        }

        void setActive(boolean on) {
            setBackground(ripple(activity, on ? ACCENT : CARD, 16));
            image.setImageTintList(ColorStateList.valueOf(on ? ON_ACCENT : TEXT));
            label.setTextColor(on ? ON_ACCENT : MUTED);
        }
    }

    /** Alttan acilan, ikonlu secim menusu. */
    static void sheet(Activity a, String title, List<Item> items) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = shape(a, SURFACE, 0);
        float r = dp(a, 24);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        box.setBackground(bg);
        box.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 12));

        View handle = new View(a);
        handle.setBackground(shape(a, 0xFF3A4452, 3));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(handle, hp);

        TextView head = text(a, title, 18, TEXT, true);
        head.setPadding(dp(a, 8), dp(a, 14), dp(a, 8), dp(a, 10));
        box.addView(head);

        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        for (Item item : items) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(a, 12), dp(a, 11), dp(a, 12), dp(a, 11));
            row.setBackground(ripple(a, item.selected ? 0xFF12372F : CARD, 16));
            ImageView img = icon(a, item.icon, ACCENT);
            row.addView(img, new LinearLayout.LayoutParams(dp(a, 24), dp(a, 24)));
            LinearLayout texts = new LinearLayout(a);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(a, 14), 0, 0, 0);
            texts.addView(text(a, item.title, 15, TEXT, true));
            if (item.subtitle != null) texts.addView(text(a, item.subtitle, 12, MUTED, false));
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            if (item.selected) row.addView(text(a, "✓", 18, ACCENT, true));
            row.setOnClickListener(v -> { d.dismiss(); item.action.run(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(a, 7);
            list.addView(row, lp);
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(list);
        // Uzun listelerde ekranin %60'ini gecmesin
        int max = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.6f);
        int estimate = items.size() * dp(a, 68);
        box.addView(scroll, new LinearLayout.LayoutParams(-1, estimate > max ? max : -2));

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }
}
