package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Typeface;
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
        return h;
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
    static void on(AlertDialog d) {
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
        list.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override public void onChildViewAdded(View parent, View row) { row(row); }
            @Override public void onChildViewRemoved(View parent, View row) { }
        });
        for (int i = 0; i < list.getChildCount(); i++) row(list.getChildAt(i));
    }

    private static void row(View v) {
        if (!(v instanceof TextView)) return;
        TextView t = (TextView) v;
        Context c = t.getContext();
        t.setTextColor(Ui.INK);
        t.setTextSize(16);
        String said = T.t(t.getText().toString());
        if (!said.contentEquals(t.getText())) t.setText(said);
        t.setCompoundDrawableTintList(marks());
        if (v instanceof CheckedTextView) {
            ((CheckedTextView) v).setCheckMarkTintList(marks());
            StateListDrawable s = new StateListDrawable();
            s.addState(new int[]{android.R.attr.state_checked}, Ui.round(c, Ui.LIGHT, 18));
            s.addState(new int[]{}, new ColorDrawable(0));
            v.setBackground(s);
        }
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

    /** A short menu that drops from a button. */
    static final class Menu {
        private final Context c;
        private final LinearLayout list;
        private final PopupWindow window;

        Menu(Context context) {
            c = context;
            list = Ui.column(c);
            list.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
            ScrollView scroll = new ScrollView(c);
            scroll.addView(list);
            window = new PopupWindow(scroll, Ui.dp(c, 250), -2, true);
            window.setBackgroundDrawable(Ui.border(c, ground(), 22));
            window.setElevation(Ui.dp(c, 8));
        }

        Menu add(String name, Runnable action) {
            TextView t = Ui.text(c, T.t(name), 15);
            t.setTextColor(Ui.INK);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setMinHeight(Ui.dp(c, 46));
            t.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
            t.setOnClickListener(v -> { window.dismiss(); action.run(); });
            Press.press(t, 16);
            list.addView(t, -1, -2);
            return this;
        }

        void show(View anchor) { window.showAsDropDown(anchor); }
    }
}
