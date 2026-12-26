package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Search over every tool, with favourites and the last ones used. */
final class Finder {
    private Finder() {}

    private static SharedPreferences box(Context c) { return c.getSharedPreferences("finder", Context.MODE_PRIVATE); }

    private static List<String> list(Context c, String key) {
        String s = box(c).getString(key, "");
        return new ArrayList<>(s.isEmpty() ? new ArrayList<>() : Arrays.asList(s.split("\n")));
    }

    private static void put(Context c, String key, List<String> l) { box(c).edit().putString(key, String.join("\n", l)).apply(); }

    static void used(Context c, String label) {
        List<String> recent = list(c, "recent");
        recent.remove(label);
        recent.add(0, label);
        put(c, "recent", recent.subList(0, Math.min(8, recent.size())));
    }

    static boolean toggle(Context c, String label) {
        List<String> fav = list(c, "fav");
        boolean added = !fav.remove(label);
        if (added) fav.add(label);
        put(c, "fav", fav);
        return added;
    }

    static void open(MainActivity a, List<TextUi.Tool> found) {
        Map<String, TextUi.Tool> all = new LinkedHashMap<>();
        for (TextUi.Tool t : found)
            if (!t.label.endsWith("›") && !t.label.equals("Geri") && !all.containsKey(t.label)) all.put(t.label, t);
        LinearLayout root = Ui.column(a);
        root.setPadding(Ui.dp(a, 16), Ui.dp(a, 6), Ui.dp(a, 16), 0);
        EditText search = new EditText(a);
        search.setHint("Araç ara");
        search.setSingleLine();
        root.addView(search);
        TextView tip = Ui.text(a, "Favoriye eklemek için basılı tut", 11);
        root.addView(tip);
        LinearLayout in = Ui.column(a);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(in);
        root.addView(scroll, -1, Ui.dp(a, 360));
        AlertDialog dialog = new Ask(a).setTitle("Araç ara").setView(root).setNegativeButton("Kapat", null).create();
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            in.removeAllViews();
            String q = search.getText().toString().trim().toLowerCase(new Locale("tr"));
            List<String> fav = list(a, "fav");
            if (q.isEmpty()) {
                section(a, in, "★ Favoriler", fav, all, dialog, fill[0]);
                section(a, in, "Son kullanılanlar", list(a, "recent"), all, dialog, fill[0]);
                section(a, in, "Tüm araçlar", new ArrayList<>(all.keySet()), all, dialog, fill[0]);
            } else {
                List<String> hits = new ArrayList<>();
                for (String label : all.keySet())
                    if (label.toLowerCase(new Locale("tr")).contains(q) || T.t(label).toLowerCase(new Locale("tr")).contains(q)) hits.add(label);
                section(a, in, hits.isEmpty() ? "Sonuç yok" : "Sonuçlar", hits, all, dialog, fill[0]);
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            public void onTextChanged(CharSequence s, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { fill[0].run(); }
        });
        fill[0].run();
        Press.show(dialog);
    }

    private static void section(MainActivity a, LinearLayout in, String name, List<String> labels, Map<String, TextUi.Tool> all,
                                AlertDialog dialog, Runnable again) {
        List<TextUi.Tool> here = new ArrayList<>();
        for (String l : labels) if (all.containsKey(l)) here.add(all.get(l));
        if (here.isEmpty() && !name.equals("Sonuç yok")) return;
        TextView head = Ui.text(a, name, 13);
        head.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 4));
        head.setTextColor(Ui.GREEN);
        in.addView(head);
        boolean stars = list(a, "fav").size() > 0;
        List<String> fav = list(a, "fav");
        for (TextUi.Tool t : here) {
            LinearLayout r = Ui.row(a);
            r.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            ImageView i = a.icon(t.icon);
            r.addView(i, Ui.dp(a, 24), Ui.dp(a, 24));
            TextView label = Ui.text(a, t.label, 14);
            label.setPadding(Ui.dp(a, 14), 0, 0, 0);
            r.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            if (stars && fav.contains(t.label)) r.addView(Ui.text(a, "★", 14));
            r.setOnClickListener(v -> { dialog.dismiss(); used(a, t.label); t.run.run(); });
            r.setOnLongClickListener(v -> {
                a.toast(toggle(a, t.label) ? "Favorilere eklendi" : "Favorilerden çıkarıldı");
                again.run();
                return true;
            });
            in.addView(r, -1, -2);
        }
    }
}
