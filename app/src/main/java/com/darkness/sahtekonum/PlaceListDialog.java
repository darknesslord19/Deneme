package com.darkness.sahtekonum;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Uzun yer listeleri icin filtrelenebilir alt pencere. */
final class PlaceListDialog {
    static void show(Activity a, String title, int icon, List<Places.Place> all, Consumer<Places.Place> chosen,
                     Consumer<List<Places.Place>> showAll) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = Ui.shape(a, Ui.SURFACE, 0);
        float r = Ui.dp(a, 24);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        box.setBackground(bg);
        box.setPadding(Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12), 0);

        TextView head = Ui.text(a, title, 18, Ui.TEXT, true);
        head.setPadding(Ui.dp(a, 8), 0, Ui.dp(a, 8), Ui.dp(a, 4));
        box.addView(head);
        TextView count = Ui.text(a, "", 12, Ui.MUTED, false);
        count.setPadding(Ui.dp(a, 8), 0, 0, Ui.dp(a, 10));
        box.addView(count);

        EditText filter = new EditText(a);
        filter.setHint("Listede ara");
        filter.setSingleLine(true);
        filter.setTextSize(15);
        filter.setTextColor(Ui.TEXT);
        filter.setHintTextColor(Ui.MUTED);
        filter.setBackground(Ui.shape(a, Ui.CARD, 14));
        filter.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        box.addView(filter);

        List<Places.Place> shown = new ArrayList<>(all);
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup parent) {
                LinearLayout row = (LinearLayout) old;
                if (row == null) {
                    row = new LinearLayout(a);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(Ui.dp(a, 10), Ui.dp(a, 11), Ui.dp(a, 10), Ui.dp(a, 11));
                    ImageView image = Ui.icon(a, icon, Ui.ACCENT);
                    row.addView(image, new LinearLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22)));
                    LinearLayout texts = new LinearLayout(a);
                    texts.setOrientation(LinearLayout.VERTICAL);
                    texts.setPadding(Ui.dp(a, 14), 0, 0, 0);
                    TextView name = Ui.text(a, "", 15, Ui.TEXT, true);
                    TextView info = Ui.text(a, "", 12, Ui.MUTED, false);
                    info.setSingleLine(true);
                    info.setEllipsize(TextUtils.TruncateAt.END);
                    texts.addView(name);
                    texts.addView(info);
                    row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
                    row.setTag(new TextView[]{name, info});
                }
                TextView[] views = (TextView[]) row.getTag();
                views[0].setText(shown.get(i).name);
                views[1].setText(shown.get(i).info);
                return row;
            }
        };
        TextView onMap = Ui.text(a, "Listedekileri haritada göster", 14, Ui.ON_ACCENT, true);
        onMap.setGravity(Gravity.CENTER);
        onMap.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 12));
        onMap.setBackground(Ui.ripple(a, Ui.ACCENT, 14));
        onMap.setOnClickListener(v -> {
            if (shown.isEmpty()) return;
            d.dismiss();
            showAll.accept(new ArrayList<>(shown));
        });
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
        mp.topMargin = Ui.dp(a, 8);
        mp.bottomMargin = Ui.dp(a, 4);
        box.addView(onMap, mp);

        ListView list = new ListView(a);
        list.setAdapter(adapter);
        list.setDivider(new ColorDrawable(0xFF252E3A));
        list.setDividerHeight(1);
        list.setOnItemClickListener((parent, view, i, id) -> {
            d.dismiss();
            chosen.accept(shown.get(i));
        });
        box.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        count.setText(all.size() + " sonuç");

        filter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int c, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int c) { }
            @Override public void afterTextChanged(Editable e) {
                String q = fold(e.toString());
                shown.clear();
                for (Places.Place p : all) if (fold(p.name).contains(q)) shown.add(p);
                count.setText(shown.size() + " sonuç");
                adapter.notifyDataSetChanged();
            }
        });

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    (int) (a.getResources().getDisplayMetrics().heightPixels * 0.82f));
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        d.show();
    }

    /** "Sisli" yazinca "Şişli" de bulunsun. */
    private static String fold(String s) {
        return s.toLowerCase(new Locale("tr", "TR")).replace('ı', 'i').replace('ş', 's').replace('ç', 'c')
                .replace('ğ', 'g').replace('ü', 'u').replace('ö', 'o').replace('â', 'a').replace('î', 'i');
    }
}
