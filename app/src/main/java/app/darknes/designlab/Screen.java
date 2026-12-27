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
    private LinearLayout head;
    private View bottom;

    /** The calmer layout: a two-line title with undo and redo, a larger canvas and the given sheet below. */
    void studio(String title, String subtitle, Runnable undo, Runnable redo, View sheet, int height) {
        LinearLayout root = (LinearLayout) work.getParent();
        root.setBackgroundColor(TextUi.GROUND);
        head.removeAllViews();
        head.setBackground(null);
        head.setPadding(dp(12), dp(8), dp(12), dp(8));
        head.addView(square("left", dialog::dismiss), dp(44), dp(44));
        LinearLayout names = column();
        TextView t = text(title, 15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine();
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        names.addView(t);
        TextView under = text(subtitle, 12);
        under.setTextColor(TextUi.GREY);
        names.addView(under);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
        np.leftMargin = dp(10);
        head.addView(names, np);
        for (int i = 0; i < 2; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(44), dp(44));
            p.rightMargin = dp(8);
            head.addView(square(i == 0 ? "undo" : "redo", i == 0 ? undo : redo), p);
        }
        TextView ok = button("Uygula", true, () -> { done.run(); dialog.dismiss(); });
        ok.setBackground(round(TextUi.DEEP, 14));
        head.addView(ok, -2, dp(44));
        work.setBackground(round(TextUi.PAPER, 22));
        ((LinearLayout.LayoutParams) work.getLayoutParams()).setMargins(dp(12), 0, dp(12), dp(10));
        root.removeView(bottom);
        root.addView(sheet, -1, dp(height));
        bottom = sheet;
    }

    private ImageView square(String icon, Runnable action) {
        ImageView i = a.icon(icon);
        i.setColorFilter(TextUi.INK);
        i.setPadding(dp(11), dp(11), dp(11), dp(11));
        i.setBackground(round(TextUi.PAPER, 14));
        i.setOnClickListener(v -> action.run());
        return i;
    }

    /** The Done button, for pages that name it themselves. */
    TextView doneButton() { return (TextView) head.getChildAt(head.getChildCount() - 1); }

    /** The whole page is the work area, without controls below. */
    void fullList() {
        bottom.setVisibility(View.GONE);
        work.setBackground(null);
        ((LinearLayout.LayoutParams) work.getLayoutParams()).setMargins(0, 0, 0, 0);
    }

    /** For pages that bring their own action buttons. */
    void noDone() { head.getChildAt(head.getChildCount() - 1).setVisibility(View.GONE); }

    /** A round button next to Done. */
    void headButton(String icon, Runnable action) {
        View b = Ui.round(a, icon, 36, Ui.CHIP, v -> action.run());
        head.addView(b, head.getChildCount() - 1);
        ((LinearLayout.LayoutParams) b.getLayoutParams()).rightMargin = dp(6);
    }

    Screen(MainActivity a, String icon, String title) {
        this.a = a;
        dialog = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = column();
        root.setBackgroundColor(MainActivity.BG);
        LinearLayout head = row();
        head.setBackground(Ui.sheet(a, true));
        head.setPadding(dp(14), dp(10), dp(14), dp(10));
        ImageView back = a.icon("left");
        back.setPadding(dp(9), dp(9), dp(9), dp(9));
        back.setBackground(round(MainActivity.LIGHT, 24));
        back.setOnClickListener(v -> dialog.dismiss());
        head.addView(back, dp(40), dp(40));
        ImageView mark = a.icon(icon);
        head.addView(mark, dp(34), dp(34));
        ((LinearLayout.LayoutParams) mark.getLayoutParams()).leftMargin = dp(10);
        TextView t = text("  " + T.t(title), 17);
        t.setSingleLine();
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        this.head = head;
        head.addView(button("Done", true, () -> { done.run(); dialog.dismiss(); }));
        root.addView(head);
        work = new FrameLayout(a);
        work.setBackground(round(Ui.CARD, 28));
        work.setClipToOutline(true);
        LinearLayout.LayoutParams area = new LinearLayout.LayoutParams(-1, 0, 1);
        area.setMargins(dp(12), dp(14), dp(12), dp(14));
        root.addView(work, area);
        ScrollView sv = new ScrollView(a);
        controls = column();
        controls.setPadding(dp(16), dp(10), dp(16), dp(14));
        into = controls;
        sv.addView(controls);
        sv.setBackgroundColor(MainActivity.BAR);
        root.addView(sv, -1, dp(250));
        bottom = sv;
        dialog.setContentView(root);
        Press.watch(dialog.getWindow());
    }

    void show() {
        Press.show(dialog);
        dialog.getWindow().setStatusBarColor(MainActivity.BAR);
        dialog.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    }

    int dp(int v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }
    LinearLayout column() { LinearLayout v = new LinearLayout(a); v.setOrientation(LinearLayout.VERTICAL); return v; }
    LinearLayout row() { LinearLayout v = new LinearLayout(a); v.setGravity(Gravity.CENTER_VERTICAL); v.setBaselineAligned(false); return v; }

    TextView text(String s, int size) {
        TextView t = new TextView(a);
        t.setText(T.t(s));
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
        if (!on) g.setStroke(dp(1), Theme.tint(0xFFC3C9BC));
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
        into.addView(Ui.slider(a, label, min, max, value, set));
    }
}
