package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Grid collage: drag and pinch each picture inside its cell, tap two to swap them. */
final class CollageScreen {
    private static final float[][] RATIOS = {{1, 1}, {4, 5}, {9, 16}, {16, 9}, {3, 2}, {2, 3}};
    private static final String[] RATIO_NAMES = {"1:1", "4:5", "9:16", "16:9", "3:2", "2:3"};

    static final class Item {
        Bitmap b;
        float zoom = 1, x = 0, y = 0;       // offset as a share of the cell
        Item(Bitmap b) { this.b = b; }
    }

    static void open(MainActivity a) { a.pickPictures(true, pictures -> new CollageScreen(a, pictures)); }

    private final MainActivity a;
    private final Screen s;
    private final ArrayList<Item> items = new ArrayList<>();
    private final ArrayList<float[][]> layouts = new ArrayList<>();
    private final View view;
    private int layout = 0, ratio = 0, gap = 18, round = 24, paper = Color.WHITE;
    private int held = -1, first = -1;
    private float lx, ly, span, travelled;
    private final RectF board = new RectF();
    private LinearLayout strip;

    private CollageScreen(MainActivity a, List<Bitmap> pictures) {
        this.a = a;
        for (Bitmap b : pictures) items.add(new Item(Fx.fitInside(b, 1400)));
        s = new Screen(a, "canvases", "Kolaj");
        view = new View(a) {
            @Override protected void onDraw(Canvas c) {
                float rw = RATIOS[ratio][0], rh = RATIOS[ratio][1];
                float k = Math.min(getWidth() * .94f / rw, getHeight() * .94f / rh);
                board.set((getWidth() - rw * k) / 2, (getHeight() - rh * k) / 2, (getWidth() + rw * k) / 2, (getHeight() + rh * k) / 2);
                c.save();
                c.translate(board.left, board.top);
                paint(c, board.width(), board.height(), true);
                c.restore();
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                getParent().requestDisallowInterceptTouchEvent(true);
                touch(e);
                invalidate();
                return true;
            }
        };
        s.work.addView(view);
        s.controls.addView(s.text("Resmi sürükle, iki parmakla büyüt. Yer değiştirmek için iki resme sırayla dokun.", 11));
        HorizontalScrollView hs = new HorizontalScrollView(a);
        strip = s.row();
        hs.addView(strip);
        s.controls.addView(hs);
        s.chips(RATIO_NAMES, i -> { ratio = i; view.invalidate(); });
        s.chips(new String[]{"+ Resim", "Sonuncuyu çıkar", "Zemin rengi"}, i -> {
            if (i == 0) a.pickPictures(true, more -> {
                for (Bitmap b : more) items.add(new Item(Fx.fitInside(b, 1400)));
                rebuild();
            });
            else if (i == 1 && items.size() > 1) { items.remove(items.size() - 1); rebuild(); }
            else if (i == 2) Ui.picker(a, paper, c -> { paper = c; view.invalidate(); });
        });
        s.slider("Boşluk", 0, 60, gap, v -> { gap = v; view.invalidate(); });
        s.slider("Köşe yuvarlaklığı", 0, 90, round, v -> { round = v; view.invalidate(); });
        s.headButton("layers", () -> { asLayers(); s.dialog.dismiss(); });
        s.done = () -> {
            float rw = RATIOS[ratio][0], rh = RATIOS[ratio][1], k = 2000 / Math.max(rw, rh);
            Bitmap out = Bitmap.createBitmap((int) (rw * k), (int) (rh * k), Bitmap.Config.ARGB_8888);
            paint(new Canvas(out), out.getWidth(), out.getHeight(), false);
            a.addImage(out, Page.SIZE);
        };
        rebuild();
        s.show();
    }

    /** Layouts for the current number of pictures, as cells in 0..1 units. */
    private void rebuild() {
        int n = items.size();
        layouts.clear();
        int cols = (int) Math.ceil(Math.sqrt(n));
        layouts.add(grid(n, cols));
        layouts.add(grid(n, 1));
        layouts.add(grid(n, n));
        if (n > 2) {
            layouts.add(grid(n, 2));
            layouts.add(feature(n, true));
            layouts.add(feature(n, false));
        }
        if (n > 4) layouts.add(grid(n, 3));
        layout = Math.min(layout, layouts.size() - 1);
        first = -1;
        strip.removeAllViews();
        for (int i = 0; i < layouts.size(); i++) {
            final int k = i;
            View tile = new View(a) {
                @Override protected void onDraw(Canvas c) {
                    Paint p = new Paint();
                    p.setColor(layout == k ? Ui.GREEN : Theme.tint(0xFF40473B));
                    for (float[] r : layouts.get(k))
                        c.drawRect(r[0] * getWidth() + 2, r[1] * getHeight() + 2, r[2] * getWidth() - 2, r[3] * getHeight() - 2, p);
                }
            };
            tile.setOnClickListener(v -> {
                layout = k;
                for (int j = 0; j < strip.getChildCount(); j++) strip.getChildAt(j).invalidate();
                view.invalidate();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s.dp(46), s.dp(46));
            p.setMargins(0, s.dp(6), s.dp(10), s.dp(6));
            strip.addView(tile, p);
        }
        view.invalidate();
    }

    private static float[][] grid(int n, int cols) {
        int rows = (n + cols - 1) / cols;
        float[][] out = new float[n][];
        for (int i = 0; i < n; i++) {
            int row = i / cols, inRow = row == rows - 1 ? n - row * cols : cols, col = i % cols;
            out[i] = new float[]{col / (float) inRow, row / (float) rows, (col + 1) / (float) inRow, (row + 1) / (float) rows};
        }
        return out;
    }

    /** One large cell, the others stacked beside or under it. */
    private static float[][] feature(int n, boolean side) {
        float[][] out = new float[n][];
        out[0] = side ? new float[]{0, 0, .62f, 1} : new float[]{0, 0, 1, .62f};
        for (int i = 1; i < n; i++) {
            float from = (i - 1) / (float) (n - 1), to = i / (float) (n - 1);
            out[i] = side ? new float[]{.62f, from, 1, to} : new float[]{from, .62f, to, 1};
        }
        return out;
    }

    private RectF cell(int i, float w, float h) {
        float[] r = layouts.get(layout)[i];
        float g = gap * w / 1000f;
        return new RectF(r[0] * w + (r[0] == 0 ? g : g / 2), r[1] * h + (r[1] == 0 ? g : g / 2),
                r[2] * w - (r[2] == 1 ? g : g / 2), r[3] * h - (r[3] == 1 ? g : g / 2));
    }

    private RectF placed(Item it, RectF r) {
        float k = Math.max(r.width() / it.b.getWidth(), r.height() / it.b.getHeight()) * it.zoom;
        float w = it.b.getWidth() * k, h = it.b.getHeight() * k;
        float mx = (w - r.width()) / 2 / r.width(), my = (h - r.height()) / 2 / r.height();
        it.x = Math.max(-mx, Math.min(mx, it.x));
        it.y = Math.max(-my, Math.min(my, it.y));
        float cx = r.centerX() + it.x * r.width(), cy = r.centerY() + it.y * r.height();
        return new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
    }

    private void paint(Canvas c, float w, float h, boolean marks) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(paper);
        c.drawRect(0, 0, w, h, p);
        for (int i = 0; i < items.size(); i++) {
            RectF r = cell(i, w, h);
            float radius = round * w / 1000f;
            Path clip = new Path();
            clip.addRoundRect(r, radius, radius, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            c.drawBitmap(items.get(i).b, null, placed(items.get(i), r), p);
            c.restore();
            if (marks && i == first) {
                Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
                line.setStyle(Paint.Style.STROKE);
                line.setStrokeWidth(s.dp(3));
                line.setColor(Ui.GREEN);
                c.drawRoundRect(r, radius, radius, line);
            }
        }
    }

    private void touch(MotionEvent e) {
        int action = e.getActionMasked();
        float x = e.getX() - board.left, y = e.getY() - board.top;
        if (action == MotionEvent.ACTION_DOWN) {
            held = -1;
            for (int i = 0; i < items.size(); i++) if (cell(i, board.width(), board.height()).contains(x, y)) held = i;
            lx = x;
            ly = y;
            travelled = 0;
            span = 0;
        } else if (held >= 0 && e.getPointerCount() >= 2) {
            float d = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
            if (span > 0) items.get(held).zoom = Math.max(1, Math.min(6, items.get(held).zoom * d / span));
            span = action == MotionEvent.ACTION_POINTER_UP ? 0 : d;
            travelled = 1e6f;
        } else if (held >= 0 && action == MotionEvent.ACTION_MOVE) {
            if (span > 0) { span = 0; lx = x; ly = y; }
            RectF r = cell(held, board.width(), board.height());
            items.get(held).x += (x - lx) / r.width();
            items.get(held).y += (y - ly) / r.height();
            travelled += Math.abs(x - lx) + Math.abs(y - ly);
            lx = x;
            ly = y;
        } else if (action == MotionEvent.ACTION_UP && held >= 0 && travelled < s.dp(10)) {
            if (first < 0) first = held;
            else {
                Collections.swap(items, first, held);
                first = -1;
            }
        }
    }

    /** Every picture becomes its own layer, cut to what its cell shows. */
    private void asLayers() {
        float rw = RATIOS[ratio][0], rh = RATIOS[ratio][1], k = Page.SIZE / Math.max(rw, rh);
        float w = rw * k, h = rh * k;
        ArrayList<Layer> made = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            RectF r = cell(i, w, h);
            Bitmap out = Bitmap.createBitmap(Math.max(1, (int) r.width()), Math.max(1, (int) r.height()), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            RectF in = placed(items.get(i), r);
            in.offset(-r.left, -r.top);
            Path clip = new Path();
            clip.addRoundRect(0, 0, out.getWidth(), out.getHeight(), round * w / 1000f, round * w / 1000f, Path.Direction.CW);
            c.clipPath(clip);
            c.drawBitmap(items.get(i).b, null, in, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
            Layer l = new Layer();
            l.image = out;
            l.w = out.getWidth();
            l.h = out.getHeight();
            l.cx = (Page.SIZE - w) / 2 + r.centerX();
            l.cy = (Page.SIZE - h) / 2 + r.centerY();
            made.add(l);
        }
        a.addLayers(made);
    }
}
