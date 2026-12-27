package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.graphics.PixelFormat;
import android.graphics.Paint;
import android.graphics.ColorFilter;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.AbsListView;
import android.widget.CheckedTextView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Puts alerts and menus in the colours of the chosen theme. */
final class Dress {
    static int ground() { return Theme.night ? Ui.CARD : Ui.BAR; }

    private static ColorStateList one(int c) { return ColorStateList.valueOf(c); }

    private static ColorStateList marks() {
        return new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Ui.GREEN, Ui.EDGE});
    }

    /** The icon and name over an alert. */
    static View header(Context c, String title) {
        LinearLayout h = Ui.column(c);
        h.setGravity(Gravity.CENTER_HORIZONTAL);
        h.setPadding(Ui.dp(c, 22), Ui.dp(c, 20), Ui.dp(c, 22), Ui.dp(c, 10));
        h.addView(Icons.view(c, icon(title), Ui.GREEN), Ui.dp(c, 28), Ui.dp(c, 28));
        TextView t = Ui.text(c, T.t(title), 20);
        t.setTextColor(Ui.INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(c, 10), 0, 0);
        h.addView(t, -1, -2);
        h.addView(rule(c, 0));
        return h;
    }

    /** The thin line under a heading, in the theme's colour. */
    static View rule(Context c, int inset) {
        View line = new View(c);
        line.setBackgroundColor(Ui.GREEN & 0x00FFFFFF | 0xC0000000);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(2, Ui.dp(c, 1.5f)));
        p.setMargins(Ui.dp(c, inset), Ui.dp(c, 12), Ui.dp(c, inset), Ui.dp(c, 6));
        line.setLayoutParams(p);
        return line;
    }

    /** The icon for a row or menu entry; the first word that matches wins. */
    private static final String[][] ROWS = {{"Yeni belge", "file-plus-outline"}, {"Belge", "file-document-outline"},
            {"Geçmiş", "history"}, {"Marka", "briefcase-outline"}, {"çok boyut", "resize"}, {"toplu", "format-list-bulleted"},
            {"Düğün", "ring"}, {"Nişan", "heart-outline"}, {"Doğum", "cake-variant"}, {"Sünnet", "party-popper"}, {"Açılış", "store-outline"}, {"Mezuniyet", "school-outline"},
            {"Theme colour", "palette-outline"}, {"Colour", "palette-swatch-outline"}, {"Photo from", "image-outline"}, {"Transparent", "checkerboard"},
            {"Duplicate", "content-copy"}, {"Move up", "arrow-up"}, {"Move down", "arrow-down"}, {"Unlock", "lock-open-variant-outline"}, {"Lock", "lock-outline"}, {"Delete", "trash-can-outline"},
            {"proje olarak", "content-save-outline"}, {"Yeni boş", "plus-box-outline"}, {"sırala", "sort"}, {"yedekle", "cloud-upload-outline"}, {"geri yükle", "backup-restore"},
            {"Yeni tuvalde", "plus-box-outline"}, {"üzerine", "layers-outline"}, {"kapat", "close-circle-outline"},
            {"Galeri", "image-outline"}, {"Klasör", "folder-outline"}, {"Dosya", "folder-outline"}, {"Diğer uygulama", "apps"},
            {"Yazıcı", "printer"}, {"PDF", "file-pdf-box"}, {"SVG", "svg"}, {"PNG", "image-outline"},
            {"büyüt", "arrow-expand-all"}, {"Yüz", "account-outline"}, {"Çizik", "bandage"}, {"Renklendir", "palette-outline"},
            {"Karikatür", "emoticon-outline"}, {"Mürekkep", "pen"}, {"Karakalem", "pencil-outline"},
            {"Kağıt", "file-outline"}, {"Yön", "screen-rotation"}, {"Zemin", "grid"}, {"Kenar", "border-outside"},
            {"Ekran", "cellphone"}, {"ekranına", "cellphone"}, {"çerçeve", "crop-square"}, {"Şekil", "shape-outline"}};

    private static String iconFor(String name, String fallback) {
        for (String[] k : ROWS) if (name.contains(k[0])) return k[1];
        return fallback;
    }

    private static Drawable glyph(Context c, String name, int color, int dp) {
        String data = Icons.get(c, name);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        int size = Ui.dp(c, dp);
        Drawable d = new Drawable() {
            @Override public void draw(Canvas canvas) {
                if (data != null) Icons.draw(canvas, data, getBounds().left, getBounds().top, getBounds().width(), p);
            }
            @Override public void setAlpha(int a) { p.setAlpha(a); }
            @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
        d.setBounds(0, 0, size, size);
        return d;
    }

    private static String byTitle(String title) {
        if (title.contains("Sözler")) return "format-quote-close";
        if (title.contains("Karışım")) return "layers-outline";
        if (title.contains("hareket")) return "motion-play-outline";
        if (title.contains("boyut") || title.contains("Sosyal")) return "aspect-ratio";
        return icon(title);
    }

    private static String icon(String title) {
        String[][] known = {{"Palet", "palette-outline"}, {"Kartvizit", "card-account-details-outline"}, {"Davetiye", "email-outline"},
                {"boyut", "resize"}, {"Resim", "image-outline"}, {"Fotoğraf", "image-outline"}, {"Yaz", "format-text"}, {"Sosyal", "share-variant-outline"},
                {"AI", "creation"}, {"Belge", "file-document-outline"}, {"Sayfa", "file-document-outline"}, {"aktar", "export-variant"},
                {"Görünüm", "palette-outline"}, {"Araç", "tools"}, {"Proje", "folder-outline"}};
        for (String[] k : known) if (title.contains(k[0])) return k[1];
        return "tune-variant";
    }

    /** Called right after an alert is shown. */
    static void on(AlertDialog d, String title) {
        if (d.getWindow() == null) return;
        Context c = d.getContext();
        GradientDrawable bg = Ui.round(c, ground(), 28);
        int m = Ui.dp(c, 16);
        d.getWindow().setBackgroundDrawable(new InsetDrawable(bg, m, m, m, m));
        TypedArray a = c.obtainStyledAttributes(new int[]{android.R.attr.textColorPrimary, android.R.attr.textColorSecondary});
        int first = a.getColor(0, 0), second = a.getColor(1, 0);
        a.recycle();
        walk(d.getWindow().getDecorView(), first, second);
        for (int which = -3; which <= -1; which++) {
            Button b = d.getButton(which);
            if (b == null) continue;
            b.setTextColor(Ui.GREEN);
            b.setAllCaps(false);
            b.setTypeface(Typeface.DEFAULT_BOLD);
        }
        ListView list = d.getListView();
        if (list == null) return;
        list.setDivider(null);
        list.setClipToPadding(false);
        list.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 12), Ui.dp(c, 10));
        GradientDrawable mask = Ui.round(c, 0xFFFFFFFF, 18);
        list.setSelector(new RippleDrawable(one(Ui.GREEN & 0x00FFFFFF | 0x33000000), null, mask));
        String fallback = byTitle(title);
        // rows are reused while a long list scrolls, so what is on screen is dressed after every change
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView v, int state) { }
            @Override public void onScroll(AbsListView v, int first, int visible, int total) {
                for (int i = 0; i < v.getChildCount(); i++) row(v.getChildAt(i), fallback);
            }
        });
    }

    private static void row(View v, String fallback) {
        if (!(v instanceof TextView)) return;
        TextView t = (TextView) v;
        String text = t.getText().toString();
        if (text.equals(t.getTag())) return;
        Context c = t.getContext();
        t.setTextColor(Ui.INK);
        t.setTextSize(16);
        if (v instanceof CheckedTextView) {
            String said = T.t(text);
            t.setTag(said);
            if (!said.equals(text)) t.setText(said);
            t.setCompoundDrawableTintList(marks());
            ((CheckedTextView) v).setCheckMarkTintList(marks());
            StateListDrawable s = new StateListDrawable();
            s.addState(new int[]{android.R.attr.state_checked}, Ui.round(c, Ui.LIGHT, 18));
            s.addState(new int[]{}, new ColorDrawable(0));
            v.setBackground(s);
            return;
        }
        String icon = iconFor(text, fallback);
        String said = T.t(text.replace("＋", "").trim());
        t.setTag(said);
        t.setText(said);
        t.setCompoundDrawablePadding(Ui.dp(c, 16));
        t.setCompoundDrawablesRelative(glyph(c, icon, Ui.GREEN, 22), null, glyph(c, "chevron-right", Ui.INK & 0x00FFFFFF | 0x70000000, 18), null);
    }

    private static void walk(View v, int first, int second) {
        Context c = v.getContext();
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            e.setTextColor(Ui.INK);
            e.setHintTextColor(Ui.EDGE);
            e.setBackground(Ui.border(c, Ui.BG, 16));
            e.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 10));
        } else if (v instanceof Switch) {
            ((Switch) v).setTextColor(Ui.INK);
            ((Switch) v).setThumbTintList(marks());
            ((Switch) v).setTrackTintList(marks());
        } else if (v instanceof CompoundButton) {
            ((CompoundButton) v).setTextColor(Ui.INK);
            ((CompoundButton) v).setButtonTintList(marks());
        } else if (v instanceof SeekBar) {
            ((SeekBar) v).setThumbTintList(one(Ui.GREEN));
            ((SeekBar) v).setProgressTintList(one(Ui.GREEN));
            ((SeekBar) v).setProgressBackgroundTintList(one(Ui.LINE));
        } else if (v instanceof ProgressBar) {
            ((ProgressBar) v).setIndeterminateTintList(one(Ui.GREEN));
        } else if (v instanceof TextView && !(v instanceof Button)) {
            TextView t = (TextView) v;
            int now = t.getCurrentTextColor();
            if (now == first || now == second) t.setTextColor(Ui.INK);
        }
        if (v instanceof ViewGroup && !(v instanceof ListView)) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), first, second);
        }
    }

    /** A short menu at a button: above it when there is no room below (or always, when asked), as wide as its words. */
    static final class Menu {
        private final Context c;
        private final LinearLayout list;
        private final PopupWindow window;
        private boolean upward;

        Menu(Context context) {
            c = context;
            list = Ui.column(c);
            list.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
            ScrollView scroll = new ScrollView(c);
            scroll.addView(list);
            window = new PopupWindow(scroll, -2, -2, true);
            window.setBackgroundDrawable(Ui.border(c, ground(), 22));
            window.setElevation(Ui.dp(c, 8));
        }

        Menu add(String name, Runnable action) {
            TextView t = Ui.text(c, T.t(name), 15);
            t.setTextColor(Ui.INK);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setMinHeight(Ui.dp(c, 44));
            t.setSingleLine();
            t.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
            t.setCompoundDrawablePadding(Ui.dp(c, 14));
            String mark = name.equals("Görseller") ? "image-multiple-outline" : name.equals("Kamera") ? "camera-outline" : iconFor(name, "circle-small");
            t.setCompoundDrawablesRelative(glyph(c, mark, Ui.GREEN, 20), null, null, null);
            t.setOnClickListener(v -> { window.dismiss(); action.run(); });
            Press.press(t, 16);
            list.addView(t, -1, -2);
            return this;
        }

        Menu upward() { upward = true; return this; }

        void show(View anchor) {
            int any = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            list.measure(any, any);
            int wide = Math.max(Ui.dp(c, 160), Math.min(Ui.dp(c, 250), list.getMeasuredWidth())), tall = list.getMeasuredHeight();
            android.graphics.Rect screen = new android.graphics.Rect();
            anchor.getWindowVisibleDisplayFrame(screen);
            int[] at = new int[2];
            anchor.getLocationOnScreen(at);
            int above = at[1] - screen.top - Ui.dp(c, 8), below = screen.bottom - at[1] - anchor.getHeight() - Ui.dp(c, 8);
            boolean up = upward || tall > below && above > below;
            int high = Math.min(tall, up ? above : below);
            window.setWidth(wide);
            window.setHeight(high);
            int left = Math.max(screen.left + Ui.dp(c, 8), Math.min(at[0] + anchor.getWidth() - wide, screen.right - wide - Ui.dp(c, 8)));
            window.showAtLocation(anchor, Gravity.NO_GRAVITY, left, up ? at[1] - high - Ui.dp(c, 4) : at[1] + anchor.getHeight() + Ui.dp(c, 4));
        }
    }
}
