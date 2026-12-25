package app.darknes.designlab;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;

/** Template manager: device frames, favourites and ready compositions. */
final class TemplateScreen {
    private static final String[] TABS = {"Tümü", "Favoriler", "Hazır tasarımlar"};
    private static final String[] KINDS = {"Tümü", "Telefon", "Tablet", "Bilgisayar", "Pencere", "Diğer"};

    private final MainActivity a;
    private final Screen s;
    private final LinearLayout list, chips;
    private final SharedPreferences prefs;
    private int tab = 0, category = 0;
    private String query = "";

    static void open(MainActivity a) { new TemplateScreen(a); }

    private TemplateScreen(MainActivity a) {
        this.a = a;
        prefs = a.getSharedPreferences("templates", Context.MODE_PRIVATE);
        s = new Screen(a, "canvases", "Şablon Yöneticisi");
        s.fullList();
        LinearLayout top = s.column();
        top.setPadding(s.dp(14), s.dp(8), s.dp(14), 0);
        EditText search = new EditText(a);
        search.setHint("Şablon ara");
        search.setSingleLine();
        search.setTextSize(14);
        search.setBackground(Ui.border(a, Ui.BG, 8));
        search.setPadding(s.dp(14), s.dp(10), s.dp(14), s.dp(10));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int x, int y, int z) {}
            public void onTextChanged(CharSequence c, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { query = e.toString().trim().toLowerCase(new Locale("tr")); fill(); }
        });
        top.addView(search);
        top.addView(Ui.segmented(a, TABS, null, 0, i -> { tab = i; category = 0; fill(); }));
        chips = s.row();
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(chips);
        top.addView(hs);
        LinearLayout page = s.column();
        page.addView(top);
        ScrollView sv = new ScrollView(a);
        list = s.column();
        list.setPadding(s.dp(10), s.dp(6), s.dp(10), s.dp(20));
        sv.addView(list);
        page.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        s.work.addView(page);
        fill();
        s.show();
    }

    private Set<String> favourites() { return new HashSet<>(prefs.getStringSet("fav", new HashSet<>())); }

    private void fill() {
        chips.removeAllViews();
        String[] names = tab == 2 ? Presets.CATEGORIES : KINDS;
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = s.button(names[i], false, () -> { category = k; fill(); });
            t.setTextSize(12);
            if (category == i) t.setBackground(Ui.round(a, Ui.LIGHT, 18));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(0, 0, s.dp(6), s.dp(8));
            chips.addView(t, p);
        }
        list.removeAllViews();
        ArrayList<View> cards = new ArrayList<>();
        if (tab == 2) {
            list.addView(s.button("+  Şu anki görünümü hazır tasarım olarak kaydet", false, () -> {
                a.saveLook();
                fill();
            }));
            for (Presets.Preset p : Presets.all()) {
                if (category > 0 && !p.category.equals(names[category])) continue;
                if (!p.name.toLowerCase(new Locale("tr")).contains(query)) continue;
                cards.add(card(Render.bitmap(a.build(p, 0), 360), p.name, p.place.length + " × " + p.device, null, () -> {
                    a.applyPreset(p);
                    s.dialog.dismiss();
                }));
            }
            if (category == 0)
                for (String name : a.savedLooks()) {
                    if (!name.toLowerCase(new Locale("tr")).contains(query)) continue;
                    Page look = a.loadLook(name);
                    if (look == null) continue;
                    cards.add(card(Render.bitmap(look, 360), name, "Kendi tasarımın", null, () -> {
                        a.applyLook(look);
                        s.dialog.dismiss();
                    }));
                }
        } else {
            Set<String> fav = favourites();
            for (Object[] d : Mockup.DEVICES) {
                String name = (String) d[0];
                if (tab == 1 && !fav.contains(name)) continue;
                if (category > 0 && !d[1].equals(KINDS[category])) continue;
                if (!name.toLowerCase(new Locale("tr")).contains(query)) continue;
                cards.add(card(Mockup.render(d, null, 260), name, (String) d[1], fav.contains(name), () -> choose(d)));
            }
        }
        int columns = tab == 2 ? 2 : 3;
        LinearLayout row = null;
        for (int i = 0; i < cards.size(); i++) {
            if (i % columns == 0) {
                row = s.row();
                row.setGravity(Gravity.TOP);
                list.addView(row);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(s.dp(4), s.dp(4), s.dp(4), s.dp(4));
            row.addView(cards.get(i), p);
        }
        if (row != null)
            for (int i = cards.size(); i % columns != 0; i++) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        if (cards.isEmpty()) list.addView(s.text("Burada henüz bir şey yok. Favori için karttaki yıldıza dokun.", 13));
    }

    private View card(Bitmap preview, String name, String sub, Boolean favourite, Runnable pick) {
        LinearLayout c = s.column();
        c.setBackground(Ui.round(a, Ui.CHIP, 18));
        c.setPadding(s.dp(6), s.dp(6), s.dp(6), s.dp(8));
        FrameLayout f = new FrameLayout(a);
        ImageView i = new ImageView(a);
        i.setImageBitmap(preview);
        i.setBackground(Ui.round(a, Color.WHITE, 12));
        i.setPadding(s.dp(6), s.dp(6), s.dp(6), s.dp(6));
        f.addView(i, -1, s.dp(tab == 2 ? 160 : 120));
        if (favourite != null) {
            TextView star = s.text(favourite ? "★" : "☆", 20);
            star.setTextColor(favourite ? 0xFFE0A100 : Ui.GREEN);
            star.setGravity(Gravity.CENTER);
            star.setOnClickListener(v -> {
                Set<String> fav = favourites();
                if (!fav.remove(name)) fav.add(name);
                prefs.edit().putStringSet("fav", fav).apply();
                fill();
            });
            f.addView(star, new FrameLayout.LayoutParams(s.dp(36), s.dp(36), Gravity.TOP | Gravity.END));
        }
        c.addView(f);
        TextView t = s.text(name, 12);
        t.setSingleLine();
        c.addView(t);
        TextView u = s.text(sub, 10);
        u.setSingleLine();
        c.addView(u);
        c.setOnClickListener(v -> pick.run());
        return c;
    }

    private void choose(Object[] device) {
        String[] how = {"Ekran görüntüsü seç", "Boş çerçeve ekle"};
        new android.app.AlertDialog.Builder(a).setTitle((String) device[0]).setItems(how, (d, i) -> {
            if (i == 1) {
                a.addImage(Mockup.render(device, null, 1400), 820);
                s.dialog.dismiss();
            } else a.pickPictures(false, shots -> {
                a.addImage(Mockup.render(device, shots.get(0), 1400), 820);
                s.dialog.dismiss();
            });
        }).show();
    }
}
