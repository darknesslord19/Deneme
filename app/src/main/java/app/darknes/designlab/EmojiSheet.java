package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.*;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.ArrayList;
import java.util.function.Consumer;

/** "Emoji": every group under its own heading in one scrolling sheet; a tap adds it as a layer. */
final class EmojiSheet {
    private static final String[][] GROUPS = {
        {"Suratlar", "😀", "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😙 🥲 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👻 👽 👾 🤖 😺 😸 😹 😻 😼 😽 🙀 😿 😾 🙈 🙉 🙊"},
        {"Kalpler", "❤️", "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ♥️ 💌 💋 💯 💢 💥 💫 💦 💨 🕳️ 💬 💭 💤"},
        {"İnsanlar", "👤", "👋 🤚 🖐️ ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 🖕 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍️ 💅 🤳 💪 🦵 🦶 👂 👃 🧠 🦷 👀 👁️ 👅 👄 👶 🧒 👦 👧 🧑 👱 👨 🧔 👩 🧓 👴 👵 🙍 🙎 🙅 🙆 💁 🙋 🙇 🤦 🤷 👮 🕵️ 💂 👷 🤴 👸 👳 🧕 🤵 👰 🤰 👼 🎅 🤶 🦸 🦹 🧙 🧚 🧛 🧜 🧝 🧞 🧟 💆 💇 🚶 🏃 💃 🕺 👯 🧘 👫 👪"},
        {"Doğa", "☀️", "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🕷️ 🐢 🐍 🦎 🐙 🦑 🦐 🦀 🐡 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐅 🐆 🦓 🐘 🐪 🦒 🐄 🐎 🐑 🐐 🦌 🐕 🐈 🕊️ 🐇 🐿️ 🌵 🎄 🌲 🌳 🌴 🌱 🌿 ☘️ 🍀 🍃 🍂 🍁 🍄 🌾 💐 🌷 🌹 🥀 🌺 🌸 🌼 🌻 🌞 🌝 🌚 🌙 ⭐ 🌟 ✨ ⚡ ☄️ 🔥 🌪️ 🌈 ☀️ ⛅ ☁️ 🌧️ ⛈️ ❄️ ☃️ ⛄ 💧 🌊"},
        {"Yiyecek", "🍔", "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥬 🥒 🌶️ 🌽 🥕 🧄 🧅 🥔 🍠 🥐 🥯 🍞 🥖 🥨 🧀 🥚 🍳 🧈 🥞 🧇 🥓 🥩 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🥙 🧆 🌮 🌯 🥗 🥘 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍙 🍚 🍘 🍥 🥮 🍢 🍡 🍧 🍨 🍦 🥧 🧁 🍰 🎂 🍮 🍭 🍬 🍫 🍿 🍩 🍪 🥛 ☕ 🍵 🧃 🥤 🧋 🍺 🍷 🥂 🍹 🧉 🍾 🧊"},
        {"Etkinlikler", "🎮", "⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🥏 🎱 🏓 🏸 🏒 🏑 🏏 🥅 ⛳ 🏹 🎣 🥊 🥋 🎽 🛹 ⛸️ 🎿 🛷 🏆 🥇 🥈 🥉 🏅 🎖️ 🎫 🎟️ 🎪 🎭 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🎻 🎲 ♟️ 🎯 🎳 🎮 🎰 🧩 🎉 🎊 🎈 🎁 🎀 🎆 🎇 🧨"},
        {"Seyahat", "🌍", "🚗 🚕 🚙 🚌 🏎️ 🚓 🚑 🚒 🚐 🛻 🚚 🚜 🛵 🏍️ 🚲 🛴 🚨 🚔 🚍 🚘 🚖 🚡 🚠 🚃 🚋 🚝 🚄 🚅 🚂 🚆 🚇 ✈️ 🛫 🛬 🛩️ 💺 🛰️ 🚀 🛸 🚁 ⛵ 🚤 🛥️ 🛳️ 🚢 ⚓ ⛽ 🚧 🚦 🗺️ 🗿 🗽 🗼 🏰 🏯 🏟️ 🎡 🎢 🎠 ⛲ 🏖️ 🏝️ 🏜️ 🌋 ⛰️ 🏔️ 🏕️ 🏠 🏡 🏢 🏥 🏦 🏨 🏫 🕌 ⛪ 🕋 🌁 🌃 🌄 🌅 🌆 🌇 🌉"},
        {"Nesneler", "💡", "⌚ 📱 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💽 💾 💿 📷 📸 📹 🎥 📞 ☎️ 📺 📻 🎙️ ⏰ ⌛ ⏳ 🔋 🔌 💡 🔦 🕯️ 💸 💵 💰 💳 💎 ⚖️ 🔧 🔨 🛠️ ⛏️ 🔩 ⚙️ 🧲 💣 🔪 🛡️ 🔮 📿 🧿 💊 💉 🧬 🔬 🔭 🌡️ 🧹 🧺 🧻 🚽 🛁 🧼 🔑 🗝️ 🚪 🛋️ 🛏️ 🧸 🖼️ 🛍️ 🛒 ✉️ 📩 📦 📜 📄 📊 📈 📉 📅 📌 📍 📎 ✂️ 📝 ✏️ 🖊️ 🖌️ 🖍️ 📚 📖 🔖 🔍 🔒 🔓"},
        {"Semboller", "🏷️", "✅ ❌ ❎ ➕ ➖ ➗ ✖️ ❓ ❗ ‼️ ⁉️ ⚠️ 🚫 ⛔ 📵 🔞 ♻️ 🔱 🔰 ⭕ ✔️ ☑️ 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🟤 🔺 🔻 🔸 🔹 🔶 🔷 ▪️ ▫️ ⬛ ⬜ ▶️ ⏸️ ⏹️ ⏺️ ⏭️ ⏮️ 🔀 🔁 🔂 ➡️ ⬅️ ⬆️ ⬇️ ↗️ ↘️ ↙️ ↖️ ↔️ ↕️ 🔄 ♈ ♉ ♊ ♋ ♌ ♍ ♎ ♏ ♐ ♑ ♒ ♓ ☪️ ✝️ ☮️ ☯️ 🆕 🆓 🆗 🆒 🔝 🏁 🚩 🎌 🏴 🏳️ 🇹🇷 🇦🇿"}};

    /** One group drawn on a single view: eight to a row. */
    private static View grid(MainActivity a, String[] items, int cell, Consumer<String> pick) {
        return new View(a) {
            private float downX, downY;
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override protected void onMeasure(int w, int h) {
                setMeasuredDimension(cell * 8, cell * ((items.length + 7) / 8));
            }

            @Override protected void onDraw(Canvas c) {
                p.setTextSize(cell * .62f);
                p.setTextAlign(Paint.Align.CENTER);
                p.setColor(Color.BLACK);
                Rect seen = new Rect();
                c.getClipBounds(seen);
                for (int i = 0; i < items.length; i++) {
                    float y = (i / 8) * cell;
                    if (y + cell < seen.top || y > seen.bottom) continue;
                    c.drawText(items[i], (i % 8 + .5f) * cell, y + cell * .72f, p);
                }
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
                else if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.hypot(e.getX() - downX, e.getY() - downY) < cell / 2f) {
                    int i = (int) (e.getY() / cell) * 8 + (int) (e.getX() / cell);
                    if (i >= 0 && i < items.length) pick.accept(items[i]);
                }
                return true;
            }
        };
    }

    static void show(MainActivity a, Consumer<String> pick) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout v = Ui.column(a);
        v.setBackground(Ui.sheet(a, false));
        v.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 8));
        View handle = new View(a);
        handle.setBackground(Ui.round(a, Theme.tint(0xFF44483F), 3));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dp(a, 34), Ui.dp(a, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = Ui.dp(a, 14);
        v.addView(handle, hp);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.round(a, "smile", 42, Ui.LIGHT, x -> {}));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, 0, 0);
        words.addView(Ui.text(a, "Emoji", 20));
        words.addView(Ui.text(a, "Katman olarak eklemek için birine dokunun", 12));
        head.addView(words);
        v.addView(head);
        v.addView(Dress.rule(a, 0));
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = Ui.row(a);
        hs.addView(tabs);
        LinearLayout list = Ui.column(a);
        ScrollView sv = new ScrollView(a);
        sv.addView(list);
        int cell = (a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 24)) / 8;
        ArrayList<View> heads = new ArrayList<>();
        TextView[] chips = new TextView[GROUPS.length];
        for (int i = 0; i < GROUPS.length; i++) {
            final int k = i;
            TextView title = Ui.text(a, GROUPS[i][0], 14);
            title.setTextColor(Ui.GREEN);
            title.setPadding(Ui.dp(a, 4), Ui.dp(a, 10), 0, Ui.dp(a, 4));
            list.addView(title);
            heads.add(title);
            list.addView(grid(a, GROUPS[i][2].split(" "), cell, e -> { d.dismiss(); pick.accept(e); }));
            chips[i] = Ui.text(a, GROUPS[i][1], 18);
            chips[i].setGravity(Gravity.CENTER);
            chips[i].setBackground(Ui.round(a, i == 0 ? Ui.LIGHT : Ui.CHIP, 22));
            chips[i].setOnClickListener(x -> sv.smoothScrollTo(0, heads.get(k).getTop()));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40));
            p.setMargins(0, Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 4));
            tabs.addView(chips[i], p);
        }
        sv.setOnScrollChangeListener((view, x, y, ox, oy) -> {
            int now = 0;
            for (int i = 0; i < heads.size(); i++) if (heads.get(i).getTop() <= y + cell) now = i;
            for (int i = 0; i < chips.length; i++) chips[i].setBackground(Ui.round(a, i == now ? Ui.LIGHT : Ui.CHIP, 22));
        });
        v.addView(hs);
        v.addView(sv, -1, (int) (a.getResources().getDisplayMetrics().heightPixels * .45f));
        d.setContentView(v);
        Press.watch(d.getWindow());
        Press.show(d);
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
    }
}
