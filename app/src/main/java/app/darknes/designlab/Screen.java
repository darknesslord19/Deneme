package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.function.IntConsumer;

/** A full-screen tool: header with title and Done, work area, controls below. */
final class Screen {
    final MainActivity a;
    final Dialog dialog;
    final FrameLayout work;
    final LinearLayout controls;
    Runnable done = () -> {};
    LinearLayout into;                 // where chips and sliders go

    Screen(MainActivity a, String icon, String title) {
        this.a = a;
        dialog = new Dialog(a, android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout root = column();
        root.setBackgroundColor(MainActivity.BG);
        LinearLayout head = row();
        head.setBackground(round(MainActivity.BAR, 28));
        head.setPadding(dp(14), dp(10), dp(14), dp(10));
        ImageView back = a.icon("left");
        back.setPadding(dp(9), dp(9), dp(9), dp(9));
        back.setBackground(round(MainActivity.LIGHT, 24));
        back.setOnClickListener(v -> dialog.dismiss());
        head.addView(back, dp(40), dp(40));
        ImageView mark = a.icon(icon);
        head.addView(mark, dp(34), dp(34));
        ((LinearLayout.LayoutParams) mark.getLayoutParams()).leftMargin = dp(10);
        TextView t = text("  " + title, 20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(button("Done", true, () -> { done.run(); dialog.dismiss(); }));
        root.addView(head);
        work = new FrameLayout(a);
        root.addView(work, new LinearLayout.LayoutParams(-1, 0, 1));
        ScrollView sv = new ScrollView(a);
        controls = column();
        controls.setPadding(dp(16), dp(10), dp(16), dp(14));
        into = controls;
        sv.addView(controls);
        sv.setBackgroundColor(MainActivity.BAR);
        root.addView(sv, -1, dp(250));
        dialog.setContentView(root);
    }

    void show() {
        dialog.show();
        dialog.getWindow().setStatusBarColor(MainActivity.BAR);
        dialog.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    }

    int dp(int v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }
    LinearLayout column() { LinearLayout v = new LinearLayout(a); v.setOrientation(LinearLayout.VERTICAL); return v; }
    LinearLayout row() { LinearLayout v = new LinearLayout(a); v.setGravity(Gravity.CENTER_VERTICAL); return v; }

    TextView text(String s, int size) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(MainActivity.INK);
        return t;
    }

    GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    TextView button(String s, boolean on, Runnable action) {
        TextView t = text(s, 14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable g = round(on ? MainActivity.GREEN : MainActivity.BG, 24);
        if (!on) g.setStroke(dp(1), 0xFFC3C9BC);
        t.setBackground(g);
        if (on) t.setTextColor(Color.WHITE);
        t.setOnClickListener(v -> action.run());
        return t;
    }

    /** A scrolling row of choices. */
    void chips(String[] names, IntConsumer pick) {
        HorizontalScrollView h = new HorizontalScrollView(a);
        h.setHorizontalScrollBarEnabled(false);
        LinearLayout r = row();
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(0, dp(4), dp(8), dp(4));
            r.addView(button(names[i], false, () -> pick.accept(k)), lp);
        }
        h.addView(r);
        into.addView(h);
    }

    void slider(String label, int min, int max, int value, IntConsumer set) {
        TextView t = text(label + "  " + value, 13);
        into.addView(t);
        SeekBar s = new SeekBar(a);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(value);
        s.setProgressTintList(android.content.res.ColorStateList.valueOf(MainActivity.GREEN));
        s.setThumbTintList(android.content.res.ColorStateList.valueOf(MainActivity.GREEN));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int p, boolean user) {
                t.setText(label + "  " + p);
                if (user) set.accept(p);
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        into.addView(s, -1, dp(36));
    }
}
