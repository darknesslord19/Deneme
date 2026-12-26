package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.*;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;

/** Choose a paper size, turn it, then open it as a design or as a written document. */
final class PaperScreen {
    private static final int[] DPI = {72, 150, 300}, MARGIN = {0, 5, 10, 20};
    private final MainActivity a;
    private final Dialog dialog;
    private final View preview;
    private final TextView meta;
    private final LinearLayout chips, grid, custom;
    private final EditText cw, ch;
    private int group, pick = 4, lying, dpi = 2, margin = 2;

    static void open(MainActivity a) { new PaperScreen(a); }

    private PaperScreen(MainActivity a) {
        this.a = a;
        dialog = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(Ui.BG);
        root.addView(header(a, "Kağıt seç", dialog::dismiss));
        LinearLayout in = Ui.column(a);
        in.setPadding(dp(14), dp(8), dp(14), dp(28));
        preview = new View(a) {
            @Override protected void onDraw(Canvas c) { sketch(c, this); }
        };
        preview.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        in.addView(preview, -1, dp(190));
        meta = Ui.text(a, "", 13);
        meta.setGravity(Gravity.CENTER);
        meta.setPadding(0, 0, 0, dp(10));
        in.addView(meta);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        chips = Ui.row(a);
        hs.addView(chips);
        in.addView(hs);
        grid = Ui.column(a);
        grid.setPadding(0, dp(10), 0, 0);
        in.addView(grid);
        custom = Ui.row(a);
        cw = field("200");
        ch = field("200");
        custom.addView(Ui.text(a, "mm", 12));
        custom.addView(cw, new LinearLayout.LayoutParams(0, -2, 1));
        custom.addView(Ui.text(a, "×", 16));
        custom.addView(ch, new LinearLayout.LayoutParams(0, -2, 1));
        in.addView(custom);
        choice(in, "Yön", new String[]{"▯ Dikey", "▭ Yatay"}, lying, i -> lying = i);
        choice(in, "Çözünürlük", new String[]{"72 DPI", "150 DPI", "300 DPI"}, dpi, i -> dpi = i);
        choice(in, "Kenar boşluğu", new String[]{"Yok", "5 mm", "10 mm", "20 mm"}, margin, i -> margin = i);
        LinearLayout go = Ui.row(a);
        go.setPadding(0, dp(18), 0, 0);
        go.addView(big("Tasarım tuvali aç", Ui.GREEN, Color.WHITE, this::canvas), new LinearLayout.LayoutParams(0, dp(52), 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), 1);
        p.leftMargin = dp(8);
        go.addView(big("Yazı belgesi aç", Ui.LIGHT, Ui.INK, this::document), p);
        in.addView(go);
        ScrollView sv = new ScrollView(a);
        sv.addView(in);
        root.addView(sv, -1, -1);
        dialog.setContentView(root);
        Window w = dialog.getWindow();
        w.setStatusBarColor(Ui.BAR);
        w.setNavigationBarColor(Ui.BAR);
        w.getDecorView().setSystemUiVisibility(Theme.night ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        fill();
        Press.show(dialog);
    }

    static LinearLayout header(MainActivity a, String title, Runnable back) {
        LinearLayout head = Ui.row(a);
        head.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 14));
        head.setBackground(Ui.sheet(a, true));
        TextView b = Ui.text(a, "←", 20);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.round(a, Ui.LIGHT, 10));
        b.setOnClickListener(v -> back.run());
        head.addView(b, Ui.dp(a, 36), Ui.dp(a, 34));
        TextView t = Ui.text(a, title, 21);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Ui.GREEN);
        t.setPadding(Ui.dp(a, 16), 0, 0, 0);
        head.addView(t);
        return head;
    }

    private int dp(float v) { return Ui.dp(a, v); }

    private EditText field(String s) {
        EditText f = new EditText(a);
        f.setInputType(InputType.TYPE_CLASS_NUMBER);
        f.setText(s);
        f.setTextColor(Ui.INK);
        f.setGravity(Gravity.CENTER);
        f.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            public void onTextChanged(CharSequence s, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { if (preview != null && meta != null) update(); }
        });
        return f;
    }

    private TextView big(String s, int back, int ink, Runnable run) {
        TextView t = Ui.text(a, s, 14);
        t.setTextColor(ink);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(a, back, 26));
        t.setOnClickListener(v -> run.run());
        return t;
    }

    private void choice(LinearLayout in, String title, String[] names, int now, java.util.function.IntConsumer set) {
        TextView t = Ui.text(a, title, 12);
        t.setPadding(dp(4), dp(12), 0, dp(5));
        in.addView(t);
        LinearLayout r = Ui.row(a);
        r.setBackground(Ui.border(a, 0, 26));
        r.setPadding(dp(3), dp(3), dp(3), dp(3));
        TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            int k = i;
            all[i] = Ui.text(a, names[i], 12);
            all[i].setGravity(Gravity.CENTER);
            if (i == now) all[i].setBackground(Ui.round(a, Ui.LIGHT, 22));
            all[i].setOnClickListener(v -> {
                for (TextView one : all) { one.setBackground(null); one.setForeground(null); }
                v.setBackground(Ui.round(a, Ui.LIGHT, 22));
                set.accept(k);
                update();
            });
            r.addView(all[i], new LinearLayout.LayoutParams(0, dp(36), 1));
        }
        in.addView(r);
    }

    private void fill() {
        chips.removeAllViews();
        for (int i = 0; i < Paper.GROUPS.length; i++) {
            int k = i;
            TextView t = Ui.text(a, Paper.GROUPS[i], 13);
            t.setPadding(dp(14), dp(8), dp(14), dp(8));
            t.setBackground(i == group ? Ui.round(a, Ui.GREEN, 18) : Ui.border(a, 0, 18));
            if (i == group) t.setTextColor(Color.WHITE);
            t.setOnClickListener(v -> { group = k; pick = 0; fill(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = dp(6);
            chips.addView(t, p);
        }
        grid.removeAllViews();
        String[] list = Paper.ALL[group];
        LinearLayout row = null;
        for (int i = 0; i < list.length; i++) {
            int k = i;
            if (i % 3 == 0) {
                row = Ui.row(a);
                grid.addView(row);
            }
            String[] one = list[i].split(":");
            TextView t = Ui.text(a, T.t(one[0]) + "\n" + one[1] + "×" + one[2], 12);
            t.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable g = Ui.round(a, i == pick ? Ui.LIGHT : Ui.CARD, 16);
            if (i == pick) g.setStroke(dp(2), Ui.GREEN);
            t.setBackground(g);
            t.setOnClickListener(v -> { pick = k; fill(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(58), 1);
            p.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(t, p);
        }
        if (row != null) for (int i = list.length % 3; i > 0 && i < 3; i++) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1) {{ setMargins(dp(4), 0, dp(4), 0); }});
        custom.setVisibility(list.length == 0 ? View.VISIBLE : View.GONE);
        update();
    }

    private String title() { return Paper.ALL[group].length == 0 ? T.t("Özel") : T.t(Paper.ALL[group][pick].split(":")[0]); }

    private static int number(EditText f) {
        try {
            return Math.max(10, Math.min(3000, Integer.parseInt(f.getText().toString().trim())));
        } catch (RuntimeException e) {
            return 200;
        }
    }

    /** Width and height in millimetres, turned as chosen. */
    private int[] mm() {
        int w, h;
        if (Paper.ALL[group].length == 0) {
            w = number(cw);
            h = number(ch);
        } else {
            String[] one = Paper.ALL[group][pick].split(":");
            w = Integer.parseInt(one[1]);
            h = Integer.parseInt(one[2]);
        }
        int small = Math.min(w, h), large = Math.max(w, h);
        return lying == 0 ? new int[]{small, large} : new int[]{large, small};
    }

    /** Canvas pixels; the longest side is held to what a phone can carry. */
    private int[] pixels() {
        int[] s = mm();
        float w = s[0] / 25.4f * DPI[dpi], h = s[1] / 25.4f * DPI[dpi];
        float k = Math.min(1, 4096 / Math.max(w, h));
        return new int[]{Math.max(64, Math.round(w * k)), Math.max(64, Math.round(h * k)), Math.round(DPI[dpi] * k), k < 1 ? 1 : 0};
    }

    private void update() {
        int[] s = mm(), px = pixels();
        meta.setText(title() + "\n" + s[0] + " × " + s[1] + " mm · " + px[0] + " × " + px[1] + " px"
                + (px[3] == 1 ? "\n" + (T.english ? "Large paper: lowered to " + px[2] + " DPI" : "Büyük kâğıt: " + px[2] + " DPI'a indirildi") : ""));
        preview.invalidate();
    }

    private void sketch(Canvas c, View v) {
        int[] s = mm();
        float k = Math.min(v.getWidth() * .8f / s[0], v.getHeight() * .9f / s[1]);
        float w = s[0] * k, h = s[1] * k, x = (v.getWidth() - w) / 2, y = (v.getHeight() - h) / 2;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setShadowLayer(dp(8), 0, dp(3), 0x40000000);
        c.drawRect(x, y, x + w, y + h, p);
        float m = MARGIN[margin] * k;
        if (m <= 0 || m * 2 >= Math.min(w, h)) return;
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setColor(0xFF9AA59A);
        line.setStrokeWidth(dp(1));
        line.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(3)}, 0));
        c.drawRect(x + m, y + m, x + w - m, y + h - m, line);
    }

    private void canvas() {
        int[] s = mm(), px = pixels();
        Page page = new Page();
        page.w = px[0];
        page.h = px[1];
        page.name = title() + " · " + s[0] + "×" + s[1] + " mm";
        dialog.dismiss();
        a.addPage(page);
        if (MARGIN[margin] > 0) a.showMargins(Math.round(MARGIN[margin] * px[0] / (float) s[0]));
    }

    private void document() {
        int[] s = mm();
        dialog.dismiss();
        DocScreen.open(a, title(), Math.round(Print.mm(s[0])), Math.round(Print.mm(s[1])), MARGIN[margin]);
    }
}
