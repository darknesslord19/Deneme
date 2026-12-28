package app.darknes.designlab;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;

/** The icon studio: pick a symbol, a style and colours, set depth and position, and put it on the canvas. */
final class IconStudio {
    private static final int LIME = 0xFFBCC955;

    private static final class Style {
        final String name;
        final int bg, b, s, a, m, mode, depth, shadow, gloss, light;
        final boolean see;
        Style(String name, int bg, int b, int s, int a, int m, int mode, int depth, int shadow, int gloss, int light, boolean see) {
            this.name = name; this.bg = bg; this.b = b; this.s = s; this.a = a; this.m = m; this.mode = mode;
            this.depth = depth; this.shadow = shadow; this.gloss = gloss; this.light = light; this.see = see;
        }
        void apply(IconRender.State st) {
            st.bg = new int[]{bg}; st.b = new int[]{b}; st.s = new int[]{s}; st.a = new int[]{a}; st.m = new int[]{m};
            st.mode = mode; st.depth = depth; st.shadow = shadow; st.gloss = gloss; st.light = light; st.see = see;
        }
    }

    private static Style style(String n, int bg, int b, int s, int a, int m, int depth, int shadow, int gloss, int light) {
        return new Style(n, 0xFF000000 | bg, 0xFF000000 | b, 0xFF000000 | s, 0xFF000000 | a, 0xFF000000 | m, 1, depth, shadow, gloss, light, false);
    }

    private static final Style[] STYLES = {
            style("Orman", 0x47654A, 0x3F5D42, 0x62835F, 0xEEF6EC, 0x2C4530, 55, 65, 55, 0),
            new Style("Gece oyma", 0xFF343435, 0xFF1B1B1C, 0xFF202021, 0xFF29292B, 0xFF0E0E0F, -1, 55, 70, 65, 2, false),
            style("Gece kabartma", 0x343435, 0x1D1D1E, 0x242426, 0x2E2E31, 0x101011, 55, 70, 65, 2),
            new Style("Krem & siyah", 0xFFEBE5D9, 0xFF1F1F20, 0xFF232325, 0xFFDCCBAA, 0xFF0E0E0F, 1, 55, 55, 60, 2, true),
            style("Siyah & altın", 0xF7EEDA, 0x322F2D, 0xE3C592, 0xEED9AE, 0x6A4238, 45, 55, 40, 1),
            style("Buz beyazı", 0xE3E7EE, 0xF3F5F8, 0xDDE3ED, 0x6C8CFF, 0x9AA6BD, 55, 40, 90, 0),
            style("Gece mavisi", 0x1C2539, 0x212C47, 0x4D6DCA, 0xCFE0FF, 0x111A2E, 55, 70, 60, 0),
            style("Bordo", 0x4B2027, 0x56242C, 0xC99682, 0xF3DCCF, 0x2D1015, 55, 70, 50, 0),
            style("Mürdüm", 0x34233F, 0x3F2A4D, 0xB79AD0, 0xF1E6FA, 0x20132A, 55, 70, 55, 0),
            style("Zümrüt", 0x0F3D34, 0x12493E, 0x2FB38F, 0xDDF8EE, 0x08261F, 60, 70, 60, 0),
            style("Okyanus", 0x0E3A52, 0x124865, 0x55B7D9, 0xE2F6FF, 0x082536, 55, 65, 65, 0),
            style("Mercan", 0xF6D9CF, 0xE8735A, 0xFBE3D8, 0xFFF4EE, 0x8E3A2A, 50, 45, 70, 0),
            style("Lavanta", 0xE4DEF3, 0xB9A9E3, 0xF4F0FF, 0x5D48A0, 0x46357D, 55, 40, 80, 0),
            style("Kömür & amber", 0x1E1F22, 0x292A2E, 0xF0A52E, 0xFFE3B0, 0x131416, 55, 75, 55, 2),
            style("Adaçayı", 0xD6DECF, 0xA9BA9E, 0xEEF3E8, 0x4C6045, 0x55684D, 50, 40, 65, 0),
            style("Çikolata", 0xE9DACB, 0x4A2F22, 0xC79A74, 0xF4DFC8, 0x2A180F, 55, 55, 50, 1),
            style("Beyaz & siyah", 0x1C1C1E, 0xF1F1F2, 0x232326, 0x9C9CA2, 0x55555A, 55, 65, 85, 1),
            style("Neon gece", 0x0B0D12, 0x141821, 0x2FF2C8, 0xF2FFFB, 0x05070A, 65, 80, 60, 0),
            style("Gül kurusu", 0xEBD6D6, 0xC98E92, 0xF8E7E6, 0x7C3F48, 0x7C3F48, 50, 40, 70, 0),
            style("Hardal", 0x3A3420, 0xD6A723, 0xFFF0BE, 0x3A3420, 0x6B5210, 55, 65, 55, 0)};

    private static final Pattern BRANDS = Pattern.compile("(^|-)(adobe|amazon|android|angular|apple|aws|bitbucket|bitcoin|blackberry|blogger|bootstrap|"
            + "debian|deviantart|discord|dribbble|dropbox|drupal|ebay|ethereum|evernote|facebook|fedora|firebase|firefox|github|gitlab|gmail|google|"
            + "hulu|instagram|jira|jquery|kickstarter|linkedin|linux|mastodon|microsoft|mozilla|netflix|nintendo|npm|odnoklassniki|opera|patreon|"
            + "paypal|pinterest|plex|pokemon|quora|reddit|redhat|safari|salesforce|skype|slack|snapchat|sony|soundcloud|spotify|steam|teamviewer|"
            + "telegram|tumblr|twitch|twitter|uber|ubuntu|unity|unreal|vimeo|vk|whatsapp|wikipedia|windows|wordpress|xamarin|xbox|xing|yahoo|yelp|"
            + "youtube|zend|trello|messenger|icq|wechat|onedrive|onenote|outlook|powerpoint|excel|word|office|internet-explorer|edge|bing|cortana|"
            + "nvidia|disney|webpack|typescript|nodejs|svelte|kubernetes|blender|flickr|500px|hangouts|waze)(-|$)");

    private final MainActivity a;
    private final Screen s;
    private final IconRender.State st = new IconRender.State();
    private int ready = 0;                    // a ready icon, or -1 for the symbol below
    private IconRender.Draw symbol;
    private String name = IconRender.NAMES[0];
    private int tab = 0, source = 0, more = 60, role = 1;
    private String query = "";

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private IconRender renderer;
    private Bitmap shown;
    private boolean busy, stale;
    private final Stage stage;
    private final LinearLayout body;
    private final ScrollView scroll;
    private final TextView under;

    static void open(MainActivity a) { new IconStudio(a); }

    private IconStudio(MainActivity a) {
        this.a = a;
        s = new Screen(a, "shapes", "İkon stüdyosu");
        s.fullList();
        STYLES[0].apply(st);
        TextView go = s.doneButton();
        go.setText("Tuvale ekle");
        s.done = this::put;

        LinearLayout page = s.column();
        under = s.text("", 11);
        under.setGravity(Gravity.CENTER);
        under.setPadding(0, s.dp(4), 0, 0);
        page.addView(under, -1, -2);
        stage = new Stage();
        page.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout panel = s.column();
        panel.setPadding(s.dp(10), 0, s.dp(10), 0);
        panel.addView(Ui.segmented(a, new String[]{"İkon", "Stil", "Renk", "Derinlik", "Konum"}, null, 0, i -> {
            tab = i;
            fill();
            scrollTop();
        }));
        scroll = new ScrollView(a);
        body = s.column();
        body.setPadding(0, 0, 0, s.dp(12));
        scroll.addView(body);
        panel.addView(scroll, -1, s.dp(230));
        page.addView(panel);
        s.work.addView(page);
        s.dialog.setOnDismissListener(d -> worker.shutdown());
        fill();
        s.show();
        draw();
    }

    private void scrollTop() { scroll.scrollTo(0, 0); }

    // ---------- the picture ----------

    /** Draws on the worker thread; changes made meanwhile are drawn right after. */
    private void draw() {
        under.setText(name + " · " + (st.mode > 0 ? "kabartma" : "oyma"));
        if (busy) { stale = true; return; }
        if (worker.isShutdown()) return;
        busy = true;
        stale = false;
        IconRender.State now = st.copy();
        int which = ready;
        IconRender.Draw mine = symbol;
        worker.execute(() -> {
            Bitmap made = null;
            try {
                if (renderer == null) renderer = new IconRender(600);
                made = renderer.render(now, which, mine);
            } catch (OutOfMemoryError | RuntimeException e) {
                android.util.Log.e("DesignLab", "icon", e);
            }
            final Bitmap out = made;
            main.post(() -> {
                busy = false;
                if (out != null) shown = out;
                stage.invalidate();
                if (stale) draw();
            });
        });
    }

    private void put() {
        try {
            Bitmap b = new IconRender(1440).render(st.copy(), ready, symbol);
            a.addImage(b, 720);
        } catch (OutOfMemoryError e) {
            a.addImage(new IconRender(900).render(st.copy(), ready, symbol), 720);
        }
    }

    /** The preview: one finger moves the symbol, two resize and turn it. */
    private final class Stage extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF box = new RectF();
        private float fromX, fromY, fromD, fromR, startX, startY, startSize, startRot;
        private int fingers;

        Stage() { super(a); }

        @Override protected void onDraw(Canvas c) {
            float side = Math.min(getWidth(), getHeight()) - s.dp(16);
            box.set((getWidth() - side) / 2, (getHeight() - side) / 2, (getWidth() + side) / 2, (getHeight() + side) / 2);
            c.save();
            Path clip = new Path();
            clip.addRoundRect(box, s.dp(18), s.dp(18), Path.Direction.CW);
            c.clipPath(clip);
            if (!st.plate) {
                float q = s.dp(12);
                for (int y = 0; y * q < side; y++)
                    for (int x = 0; x * q < side; x++) {
                        paint.setColor((x + y) % 2 == 0 ? 0xFF777777 : 0xFF666666);
                        c.drawRect(box.left + x * q, box.top + y * q, box.left + x * q + q, box.top + y * q + q, paint);
                    }
            }
            paint.setColor(0xFF000000);
            if (shown != null) c.drawBitmap(shown, null, box, paint);
            if (fingers > 0) {
                paint.setColor(0xFFD9E38A);
                paint.setStrokeWidth(s.dp(1));
                if (st.x == 0) c.drawLine(box.centerX(), box.top + side * .12f, box.centerX(), box.bottom - side * .12f, paint);
                if (st.y == 0) c.drawLine(box.left + side * .12f, box.centerY(), box.right - side * .12f, box.centerY(), paint);
            }
            c.restore();
        }

        private void rebase(MotionEvent e, int skip) {
            float x = 0, y = 0;
            int count = 0;
            for (int i = 0; i < e.getPointerCount() && count < 2; i++) if (i != skip) { x += e.getX(i); y += e.getY(i); count++; }
            fingers = count;
            if (count == 0) return;
            fromX = x / count;
            fromY = y / count;
            if (count == 2) {
                int first = skip == 0 ? 1 : 0, second = first + 1 == skip ? first + 2 : first + 1;
                fromD = (float) Math.hypot(e.getX(second) - e.getX(first), e.getY(second) - e.getY(first));
                fromR = (float) Math.toDegrees(Math.atan2(e.getY(second) - e.getY(first), e.getX(second) - e.getX(first)));
            }
            startX = st.x;
            startY = st.y;
            startSize = st.size;
            startRot = st.rot;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_POINTER_DOWN:
                    rebase(e, -1);
                    break;
                case MotionEvent.ACTION_POINTER_UP:
                    rebase(e, e.getActionIndex());
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    fingers = 0;
                    if (tab == 4) fill();
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (fingers == 0 || box.width() <= 0) break;
                    float x = e.getX(0), y = e.getY(0);
                    if (fingers == 2 && e.getPointerCount() > 1) {
                        x = (x + e.getX(1)) / 2;
                        y = (y + e.getY(1)) / 2;
                        float far = (float) Math.hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0));
                        float turn = (float) Math.toDegrees(Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0)));
                        if (fromD > 0) st.size = Math.round(clamp(startSize * far / fromD, 30, 220));
                        float r = ((startRot + turn - fromR + 540) % 360) - 180;
                        st.rot = Math.abs(r) < 4 ? 0 : Math.round(r);
                    }
                    float unit = IconRender.N / box.width() / IconRender.U;
                    float nx = clamp(startX + (x - fromX) * unit, -40, 40), ny = clamp(startY + (y - fromY) * unit, -40, 40);
                    st.x = Math.abs(nx) < 1.5f ? 0 : Math.round(nx * 2) / 2f;
                    st.y = Math.abs(ny) < 1.5f ? 0 : Math.round(ny * 2) / 2f;
                    IconStudio.this.draw();
                    break;
            }
            invalidate();
            return true;
        }
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    // ---------- the panel ----------

    private void fill() {
        body.removeAllViews();
        if (tab == 0) icons();
        else if (tab == 1) styles();
        else if (tab == 2) colours();
        else if (tab == 3) depth();
        else position();
    }

    private TextView chip(LinearLayout row, String text, boolean on, Runnable tap, float weight) {
        TextView t = s.text(text, 12);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine();
        t.setPadding(s.dp(12), s.dp(9), s.dp(12), s.dp(9));
        t.setBackground(s.round(on ? LIME : Ui.CHIP, 14));
        if (on) t.setTextColor(0xFF23260F);
        t.setOnClickListener(v -> tap.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(weight > 0 ? 0 : -2, -2, weight);
        p.setMargins(0, s.dp(3), s.dp(6), s.dp(5));
        row.addView(t, p);
        return t;
    }

    /** Cells in rows of {@code columns}. */
    private void grid(LinearLayout into, List<View> cells, int columns) {
        LinearLayout row = null;
        for (int i = 0; i < cells.size(); i++) {
            if (i % columns == 0) {
                row = s.row();
                row.setGravity(Gravity.TOP);
                into.addView(row);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            row.addView(cells.get(i), p);
        }
        if (row != null)
            for (int i = cells.size(); i % columns != 0; i++) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
    }

    private LinearLayout cell(String label, ImageView picture, boolean on) {
        LinearLayout c = s.column();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        android.graphics.drawable.GradientDrawable back = s.round(Ui.CHIP, 14);
        if (on) back.setStroke(s.dp(2), LIME);
        c.setBackground(back);
        c.setPadding(s.dp(4), s.dp(6), s.dp(4), s.dp(5));
        c.addView(picture, s.dp(56), s.dp(56));
        TextView t = s.text(label, 10);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine();
        c.addView(t);
        return c;
    }

    private void thumb(ImageView into, IconRender.State look, int which, IconRender.Draw mine) {
        worker.execute(() -> {
            try {
                Bitmap b = new IconRender(168).render(look, which, mine);
                main.post(() -> into.setImageBitmap(b));
            } catch (OutOfMemoryError ignored) {}
        });
    }

    private void choose(String called, int which, IconRender.Draw mine) {
        name = called;
        ready = which;
        symbol = mine;
        st.x = st.y = st.rot = 0;
        st.size = 100;
        draw();
    }

    private void icons() {
        LinearLayout tabs = s.row();
        String[] from = {"Hazır", "Bizim ikonlar", "Kütüphane"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            chip(tabs, from[i], source == i, () -> {
                source = k;
                query = "";
                more = 60;
                fill();
                scrollTop();
            }, 1);
        }
        body.addView(tabs);
        if (source == 0) {
            IconRender.State look = new IconRender.State();
            STYLES[0].apply(look);
            ArrayList<View> cells = new ArrayList<>();
            for (int i = 0; i < IconRender.NAMES.length; i++) {
                final int k = i;
                ImageView picture = new ImageView(a);
                thumb(picture, look, i, null);
                LinearLayout c = cell(IconRender.NAMES[i], picture, ready == i);
                c.setOnClickListener(v -> {
                    choose(IconRender.NAMES[k], k, null);
                    fill();
                });
                cells.add(c);
            }
            ImageView plus = a.icon("plus");
            plus.setColorFilter(LIME);
            plus.setPadding(s.dp(12), s.dp(12), s.dp(12), s.dp(12));
            LinearLayout own = cell("Kendi ikonum", plus, false);
            own.setOnClickListener(v -> a.pickPictures(false, list -> {
                if (list.isEmpty()) return;
                Bitmap art = trim(list.get(0));
                choose("Kendi ikonum", -1, picture(art, 32f / Math.max(art.getWidth(), art.getHeight())));
                fill();
            }));
            cells.add(own);
            grid(body, cells, 4);
            return;
        }
        LinearLayout list = s.column();
        if (source == 2) {
            EditText search = new EditText(a);
            search.setHint("İkon ara (İngilizce: home, star, car)");
            search.setSingleLine();
            search.setTextSize(13);
            search.setTextColor(MainActivity.INK);
            search.setText(query);
            search.setBackground(Ui.border(a, Ui.BG, 10));
            search.setPadding(s.dp(12), s.dp(9), s.dp(12), s.dp(9));
            search.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence c, int x, int y, int z) {}
                public void onTextChanged(CharSequence c, int x, int y, int z) {}
                public void afterTextChanged(Editable e) {
                    query = e.toString().trim().toLowerCase(Locale.ROOT);
                    more = 60;
                    found(list);
                }
            });
            body.addView(search, -1, -2);
        }
        body.addView(list);
        found(list);
    }

    /** The icons of our own set or of the library, a page at a time. */
    private void found(LinearLayout list) {
        list.removeAllViews();
        ArrayList<String> names = new ArrayList<>();
        if (source == 1) {
            for (Field f : R.drawable.class.getFields()) if (f.getName().startsWith("ic_")) names.add(f.getName());
            Collections.sort(names);
        } else for (String n : Icons.all(a).keySet())
            if (n.contains(query) && !BRANDS.matcher(n).find()) names.add(n);
        ArrayList<View> cells = new ArrayList<>();
        for (int i = 0; i < Math.min(more, names.size()); i++) {
            String n = names.get(i);
            ImageView v = new ImageView(a);
            v.setPadding(s.dp(11), s.dp(11), s.dp(11), s.dp(11));
            String called = source == 1 ? n.substring(3) : n;
            v.setBackground(s.round(Ui.CHIP, 12));
            Bitmap art = source == 1 ? ours(n, 96) : library(n, 96);
            if (art == null) continue;
            v.setImageBitmap(art);
            v.setColorFilter(MainActivity.INK);
            v.setAdjustViewBounds(true);
            final boolean mine = source == 1;
            v.setOnClickListener(x -> {
                Bitmap big = mine ? ours(n, 512) : library(n, 512);
                if (big == null) return;
                // drawables keep a margin inside their box, like the library's 24 × 24 one
                choose(called, -1, picture(big, (mine ? 36f : 32f) / big.getWidth()));
            });
            cells.add(v);
        }
        grid(list, cells, 5);
        if (names.size() > more) {
            LinearLayout row = s.row();
            chip(row, "Daha fazla göster", false, () -> { more += 60; found(list); }, 1);
            list.addView(row);
        }
    }

    private static IconRender.Draw picture(Bitmap art, float scale) {
        Bitmap alpha = art.extractAlpha();
        return (c, p) -> {
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate(50 - alpha.getWidth() * scale / 2, 50 - alpha.getHeight() * scale / 2);
            c.drawBitmap(alpha, m, p);
        };
    }

    private Bitmap library(String n, int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        Icons.draw(new Canvas(b), Icons.get(a, n), 0, 0, px, p);
        return b;
    }

    /** One of the app's drawables as a silhouette; its white parts become holes. */
    private Bitmap ours(String resource, int px) {
        int id = a.getResources().getIdentifier(resource, "drawable", a.getPackageName());
        if (id == 0) return null;
        Drawable d = a.getDrawable(id).mutate();
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, px, px);
        d.draw(new Canvas(b));
        int[] all = new int[px * px];
        b.getPixels(all, 0, px, 0, 0, px, px);
        int left = 0;
        int[] cut = all.clone();
        for (int i = 0; i < cut.length; i++) {
            int c = cut[i];
            boolean light = Color.red(c) * .3f + Color.green(c) * .59f + Color.blue(c) * .11f > 215;
            if (light) cut[i] = 0;
            else if ((c >>> 24) > 20) left++;
        }
        b.setPixels(left > px * px / 100 ? cut : all, 0, px, 0, 0, px, px);
        return b;
    }

    /** Cuts away empty margins; a picture with no transparency loses its plain background. */
    private static Bitmap trim(Bitmap source) {
        float k = Math.min(1, 600f / Math.max(source.getWidth(), source.getHeight()));
        int w = Math.max(1, Math.round(source.getWidth() * k)), h = Math.max(1, Math.round(source.getHeight() * k));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawBitmap(source, null, new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        boolean clear = false;
        for (int c : px) if ((c >>> 24) < 250) { clear = true; break; }
        if (!clear) {
            int c0 = px[0];
            for (int i = 0; i < px.length; i++) {
                int c = px[i];
                int far = Math.abs(Color.red(c) - Color.red(c0)) + Math.abs(Color.green(c) - Color.green(c0)) + Math.abs(Color.blue(c) - Color.blue(c0));
                px[i] = (c & 0xFFFFFF) | Math.max(0, Math.min(255, (far - 30) * 6)) << 24;
            }
            b.setPixels(px, 0, w, 0, 0, w, h);
            b.getPixels(px, 0, w, 0, 0, w, h);
        }
        int l = w, t = h, r = -1, bottom = -1;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((px[y * w + x] >>> 24) > 20) {
                    l = Math.min(l, x);
                    r = Math.max(r, x);
                    t = Math.min(t, y);
                    bottom = Math.max(bottom, y);
                }
        return r < 0 ? b : Bitmap.createBitmap(b, l, t, r - l + 1, bottom - t + 1);
    }

    private boolean is(Style y) {
        return Arrays.equals(st.bg, new int[]{y.bg}) && Arrays.equals(st.b, new int[]{y.b}) && Arrays.equals(st.s, new int[]{y.s}) && st.mode == y.mode;
    }

    private void styles() {
        ArrayList<View> cells = new ArrayList<>();
        for (Style y : STYLES) {
            IconRender.State look = st.copy();
            y.apply(look);
            look.plate = true;
            ImageView picture = new ImageView(a);
            thumb(picture, look, ready, symbol);
            LinearLayout c = cell(y.name, picture, is(y));
            c.setOnClickListener(v -> {
                y.apply(st);
                int at = scroll.getScrollY();
                fill();
                scroll.post(() -> scroll.scrollTo(0, at));
                draw();
            });
            cells.add(c);
        }
        grid(body, cells, 4);
    }

    private void colours() {
        LinearLayout roles = s.row();
        String[] names = {"Zemin", "Gövde", "Sembol", "Vurgu"};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            chip(roles, names[i], role == i, () -> { role = k; fill(); }, 1);
        }
        body.addView(roles);
        final int k = role;
        int[] now = k == 0 ? st.bg : k == 1 ? st.b : k == 2 ? st.s : st.a;
        body.addView(Ui.colors(a, now.clone(), true, c -> {
            int[] v = c.clone();
            if (k == 0) st.bg = v;
            else if (k == 1) st.b = v;
            else if (k == 2) st.s = v;
            else st.a = v;
            draw();
        }));
        LinearLayout more = s.row();
        chip(more, "Tek renk yap", false, () -> {
            int c = st.b[0];
            st.b = new int[]{c};
            st.bg = new int[]{IconRender.tone(c, .06f, 1)};
            st.s = new int[]{IconRender.tone(c, .2f, 1)};
            st.a = new int[]{IconRender.tone(c, .75f, 1)};
            st.m = new int[]{IconRender.tone(c, -.35f, 1)};
            fill();
            draw();
        }, 1);
        chip(more, st.plate ? "Zemin açık" : "Zemin saydam", !st.plate, () -> {
            st.plate = !st.plate;
            fill();
            draw();
        }, 1);
        body.addView(more);
    }

    private void depth() {
        LinearLayout how = s.row();
        chip(how, "Kabartma", st.mode > 0, () -> { st.mode = 1; fill(); draw(); }, 1);
        chip(how, "Oyma", st.mode < 0, () -> { st.mode = -1; fill(); draw(); }, 1);
        body.addView(how);
        LinearLayout light = s.row();
        String[] from = {"Işık sol üst", "Üst", "Sağ üst"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            chip(light, from[i], st.light == i, () -> { st.light = k; fill(); draw(); }, 1);
        }
        body.addView(light);
        slider("Derinlik", 5, 100, st.depth, 55, "", v -> st.depth = v);
        slider("Gölge", 0, 100, st.shadow, 65, "", v -> st.shadow = v);
        slider("Kenar ışığı", 0, 100, st.gloss, 55, "", v -> st.gloss = v);
        slider("Köşe yuvarlaklığı", 0, 100, st.round, 54, "", v -> st.round = v);
    }

    private void position() {
        TextView tip = s.text("İkonu parmağınla sürükle, iki parmakla büyüt ve döndür", 11);
        tip.setGravity(Gravity.CENTER);
        body.addView(tip);
        slider("Boyut", 30, 220, st.size, 100, "%", v -> st.size = v);
        slider("Yatay", -40, 40, Math.round(st.x), 0, "", v -> st.x = v);
        slider("Dikey", -40, 40, Math.round(st.y), 0, "", v -> st.y = v);
        slider("Döndür", -180, 180, Math.round(st.rot), 0, "°", v -> st.rot = v);
        LinearLayout row = s.row();
        chip(row, "Ortala", false, () -> { st.x = st.y = 0; fill(); draw(); }, 1);
        chip(row, "Hepsini sıfırla", false, () -> { st.x = st.y = st.rot = 0; st.size = 100; fill(); draw(); }, 1);
        body.addView(row);
    }

    // ---------- the sliders ----------

    private void slider(String label, int min, int max, int value, int base, String unit, IntConsumer set) {
        LinearLayout card = s.column();
        card.setBackground(s.round(Ui.CHIP, 14));
        card.setPadding(s.dp(10), s.dp(8), s.dp(10), s.dp(6));
        LinearLayout head = s.row();
        head.addView(s.text(label, 12), new LinearLayout.LayoutParams(0, -2, 1));
        TextView chip = s.text("", 12);
        chip.setGravity(Gravity.CENTER);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setBackground(s.round(Ui.BG, 10));
        chip.setPadding(0, s.dp(3), 0, s.dp(3));
        head.addView(chip, s.dp(52), -2);
        card.addView(head);
        Track track = new Track(min, max, value);
        Runnable say = () -> chip.setText((min < 0 && track.value > 0 ? "+" : "") + track.value + unit);
        IntConsumer move = v -> {
            int n = Math.max(min, Math.min(max, v));
            if (n == track.value) return;
            track.value = n;
            track.invalidate();
            say.run();
            set.accept(n);
            draw();
        };
        track.moved = move;
        chip.setOnClickListener(v -> move.accept(base));
        LinearLayout line = s.row();
        for (int side = 0; side < 2; side++) {
            final int step = side == 0 ? -1 : 1;
            TextView b = s.text(side == 0 ? "−" : "+", 17);
            b.setGravity(Gravity.CENTER);
            b.setBackground(s.round(Ui.BG, 9));
            b.setOnClickListener(v -> move.accept(track.value + step));
            if (side == 1) line.addView(track, new LinearLayout.LayoutParams(0, s.dp(34), 1));
            line.addView(b, s.dp(30), s.dp(30));
        }
        card.addView(line);
        say.run();
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, s.dp(4), 0, s.dp(4));
        body.addView(card, p);
    }

    private final class Track extends View {
        final int min, max;
        int value;
        IntConsumer moved = v -> {};
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Track(int min, int max, int value) {
            super(a);
            this.min = min;
            this.max = max;
            this.value = value;
        }

        private float at(int v) { return s.dp(12) + (getWidth() - 2f * s.dp(12)) * (v - min) / (max - min); }

        @Override protected void onDraw(Canvas c) {
            float y = getHeight() / 2f, h = s.dp(2);
            p.setColor(Ui.BG);
            c.drawRoundRect(s.dp(12), y - h, getWidth() - s.dp(12), y + h, h, h, p);
            float from = at(min < 0 ? 0 : min), to = at(value);
            p.setColor(LIME);
            c.drawRoundRect(Math.min(from, to), y - h, Math.max(from, to), y + h, h, h, p);
            c.drawCircle(to, y, s.dp(10), p);
            p.setColor(0xFFEEF0E2);
            c.drawCircle(to, y, s.dp(5), p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (e.getActionMasked() != MotionEvent.ACTION_CANCEL && getWidth() > s.dp(24))
                moved.accept(min + Math.round((max - min) * clamp((e.getX() - s.dp(12)) / (getWidth() - 2f * s.dp(12)), 0, 1)));
            return true;
        }
    }
}
