package app.darknes.designlab;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Makes everything that can be tapped light up under the finger, in the chosen colour and its own shape. */
final class Press {
    static void watch(Window w) {
        View root = w.getDecorView();
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> walk(root));
    }

    static void show(android.app.Dialog d) {
        d.show();
        // alerts built with create() get the theme here; those from Ask.show() already have it
        if (d instanceof android.app.AlertDialog) Dress.on((android.app.AlertDialog) d, "");
        if (d.getWindow() != null) watch(d.getWindow());
    }

    /** In English, the words still written in Turkish are replaced as they appear. */
    private static void translate(View v) {
        if (!T.english || !(v instanceof TextView)) return;
        TextView t = (TextView) v;
        CharSequence hint = t.getHint();
        if (hint != null) {
            String h = T.t(hint.toString());
            if (!h.contentEquals(hint)) t.setHint(h);
        }
        if (v instanceof EditText) return;
        String now = t.getText().toString(), e = T.t(now);
        if (!e.equals(now)) t.setText(e);
    }

    private static void walk(View v) {
        translate(v);
        if (v.hasOnClickListeners() && v.getForeground() == null && plain(v)) {
            float radius = v.getBackground() == null ? Ui.dp(v.getContext(), 16) : radius(v.getBackground());
            float screen = v.getResources().getDisplayMetrics().heightPixels;
            if (v.getHeight() > 0 && v.getHeight() < screen * .3f) set(v, radius);       // not the canvas or big previews
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i));
        }
    }

    /** Only ordinary buttons; drawing surfaces, fields and switches answer in their own way. */
    private static boolean plain(View v) {
        if (v instanceof EditText || v instanceof CompoundButton) return false;
        Class<?> k = v.getClass();
        return k == View.class || k == ImageView.class || k == TextView.class || k == LinearLayout.class || k == FrameLayout.class;
    }

    private static float radius(Drawable d) {
        if (!(d instanceof GradientDrawable)) return 0;
        GradientDrawable g = (GradientDrawable) d;
        try {
            float[] each = g.getCornerRadii();
            if (each != null) return Math.max(Math.max(each[0], each[2]), Math.max(each[4], each[6]));
        } catch (RuntimeException same) {
            // all corners share one radius
        }
        return g.getCornerRadius();
    }

    static void press(View v, float dp) { set(v, Ui.dp(v.getContext(), dp)); }

    private static void set(View v, float px) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(px);
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(Ui.GREEN & 0x00FFFFFF | 0x3D000000), null, mask));
    }
}
