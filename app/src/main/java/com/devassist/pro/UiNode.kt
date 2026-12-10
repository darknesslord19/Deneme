package com.devassist.pro

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

/** Ekrandaki tek bir arayüz öğesinin anlık görüntüsü. */
class UiNode(
    val index: Int,
    val parent: Int,
    val depth: Int,
    val cls: String,
    val id: String?,
    val text: String?,
    val desc: String?,
    val hint: String?,
    val pkg: String,
    val bounds: Rect,
    val clickable: Boolean,
    val longClickable: Boolean,
    val scrollable: Boolean,
    val enabled: Boolean,
    val focusable: Boolean,
    val checkable: Boolean,
    val checked: Boolean,
    val editable: Boolean,
    val selected: Boolean,
    val visible: Boolean,
    val password: Boolean,
    val childCount: Int,
    val extra: String?,
    val node: AccessibilityNodeInfo
) {
    var textSizePx: Float = 0f

    val shortClass: String get() = cls.substringAfterLast('.')
    val shortId: String? get() = id?.substringAfter(":id/")

    /** Android 13+ : metin boyutunu sistemden iste. */
    fun loadTextSize() {
        if (Build.VERSION.SDK_INT >= 33 && !text.isNullOrEmpty()) {
            try {
                if (node.refreshWithExtraData(
                        AccessibilityNodeInfo.EXTRA_DATA_RENDERING_INFO_KEY, Bundle()
                    )
                ) {
                    node.extraRenderingInfo?.let { textSizePx = it.textSizeInPx }
                }
            } catch (_: Throwable) {
            }
        }
    }
}

object TreeReader {
    private fun extraOf(n: AccessibilityNodeInfo): String? {
        val parts = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 28) {
            n.paneTitle?.let { if (it.isNotEmpty()) parts.add("paneTitle=$it") }
            n.tooltipText?.let { if (it.isNotEmpty()) parts.add("tooltip=$it") }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            n.stateDescription?.let { if (it.isNotEmpty()) parts.add("durum=$it") }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            n.uniqueId?.let { if (it.isNotEmpty()) parts.add("uniqueId=$it") }
        }
        return if (parts.isEmpty()) null else parts.joinToString("; ")
    }

    fun read(root: AccessibilityNodeInfo, limit: Int = 4000): List<UiNode> {
        val out = ArrayList<UiNode>()
        fun walk(n: AccessibilityNodeInfo, parent: Int, depth: Int) {
            if (out.size >= limit) return
            val r = Rect()
            n.getBoundsInScreen(r)
            val idx = out.size
            out.add(
                UiNode(
                    index = idx,
                    parent = parent,
                    depth = depth,
                    cls = n.className?.toString() ?: "?",
                    id = n.viewIdResourceName,
                    text = n.text?.toString(),
                    desc = n.contentDescription?.toString(),
                    hint = if (Build.VERSION.SDK_INT >= 26) n.hintText?.toString() else null,
                    pkg = n.packageName?.toString() ?: "",
                    bounds = r,
                    clickable = n.isClickable,
                    longClickable = n.isLongClickable,
                    scrollable = n.isScrollable,
                    enabled = n.isEnabled,
                    focusable = n.isFocusable,
                    checkable = n.isCheckable,
                    checked = n.isChecked,
                    editable = n.isEditable,
                    selected = n.isSelected,
                    visible = n.isVisibleToUser,
                    password = n.isPassword,
                    childCount = n.childCount,
                    extra = extraOf(n),
                    node = n
                )
            )
            for (i in 0 until n.childCount) {
                val c = n.getChild(i) ?: continue
                walk(c, idx, depth + 1)
            }
        }
        walk(root, -1, 0)
        return out
    }

    /** Verilen noktadaki en küçük (en derin) görünür öğe. */
    fun hit(nodes: List<UiNode>, x: Int, y: Int): UiNode? =
        nodes.filter {
            it.visible && it.bounds.width() > 0 && it.bounds.height() > 0 && it.bounds.contains(x, y)
        }.minWithOrNull(
            compareBy<UiNode>(
                { it.bounds.width().toLong() * it.bounds.height() },
                { if (it.id != null) 0 else 1 },
                { -it.depth }
            )
        )
}

object NodeFormat {
    private fun d(ctx: Context) = ctx.resources.displayMetrics.density

    fun sizeDp(ctx: Context, n: UiNode): String {
        val dd = d(ctx)
        return "${fmt(n.bounds.width() / dd)}×${fmt(n.bounds.height() / dd)}dp"
    }

    /** Hiyerarşi listesindeki tek satır. */
    fun line(ctx: Context, n: UiNode): String {
        val sb = StringBuilder(n.shortClass)
        n.shortId?.let { sb.append("  #").append(it) }
        sb.append("\n").append(sizeDp(ctx, n))
        if (!n.text.isNullOrEmpty() && !n.password) sb.append("  \"").append(n.text.take(40)).append("\"")
        else if (!n.desc.isNullOrEmpty()) sb.append("  [").append(n.desc.take(40)).append("]")
        return sb.toString()
    }

    fun flags(n: UiNode): String {
        val f = ArrayList<String>()
        if (n.clickable) f.add("tıklanır")
        if (n.longClickable) f.add("uzun-tık")
        if (n.scrollable) f.add("kaydırılır")
        if (n.focusable) f.add("odaklanır")
        if (n.checkable) f.add(if (n.checked) "işaretli" else "işaretlenebilir")
        if (n.editable) f.add("düzenlenebilir")
        if (n.selected) f.add("seçili")
        if (n.password) f.add("şifre alanı")
        if (!n.enabled) f.add("devre dışı")
        if (!n.visible) f.add("görünmez")
        return if (f.isEmpty()) "-" else f.joinToString(", ")
    }

    fun info(ctx: Context, n: UiNode, all: List<UiNode>): String {
        val dd = d(ctx)
        val sb = StringBuilder()
        sb.appendLine("Sınıf   : ${n.cls}")
        sb.appendLine("ID      : ${n.id ?: "-"}")
        if (!n.password) {
            sb.appendLine("Metin   : ${n.text ?: "-"}")
        }
        sb.appendLine("Açıklama: ${n.desc ?: "-"}")
        if (!n.hint.isNullOrEmpty()) sb.appendLine("İpucu   : ${n.hint}")
        sb.appendLine("Paket   : ${n.pkg}")
        if (n.id == null) {
            var cur = all.getOrNull(n.parent)
            var up = 1
            while (cur != null && cur.id == null) {
                cur = all.getOrNull(cur.parent)
                up++
            }
            sb.appendLine("⚠ Bu öğenin ID'si yok (uygulama tanımlamamış).")
            if (cur != null) sb.appendLine("  En yakın üst ID: ${cur.id}  ($up seviye yukarı)")
            var c2: UiNode? = n
            var g = 0
            while (c2 != null && g++ < 60 && !c2.clickable) c2 = all.getOrNull(c2.parent)
            if (c2 != null && c2 !== n) {
                sb.appendLine("  Tıklanabilir üst: ${c2.shortClass} ${c2.id ?: "(ID yok)"}")
            }
        }
        n.extra?.let { sb.appendLine("Ek bilgi: $it") }
        sb.appendLine()
        sb.appendLine("Boyut   : ${sizeDp(ctx, n)}  (${n.bounds.width()}×${n.bounds.height()}px)")
        sb.appendLine(
            "Konum   : x=${fmt(n.bounds.left / dd)}dp, y=${fmt(n.bounds.top / dd)}dp"
        )
        sb.appendLine(
            "Sınırlar: [${n.bounds.left},${n.bounds.top}][${n.bounds.right},${n.bounds.bottom}]px"
        )
        val p = all.getOrNull(n.parent)
        if (p != null) {
            sb.appendLine(
                "Üste göre boşluk (dp): sol ${fmt((n.bounds.left - p.bounds.left) / dd)}, " +
                    "üst ${fmt((n.bounds.top - p.bounds.top) / dd)}, " +
                    "sağ ${fmt((p.bounds.right - n.bounds.right) / dd)}, " +
                    "alt ${fmt((p.bounds.bottom - n.bounds.bottom) / dd)}"
            )
        }
        if (n.textSizePx > 0f) {
            val sp = n.textSizePx / (dd * ctx.resources.configuration.fontScale)
            sb.appendLine("Yazı    : ${fmt(sp)}sp  (${fmt(n.textSizePx)}px)")
        }
        sb.appendLine("Özellik : ${flags(n)}")
        sb.appendLine("Derinlik: ${n.depth}   Çocuk: ${n.childCount}")
        sb.appendLine()
        sb.append("Yol     : ").appendLine(path(n, all))
        return sb.toString()
    }

    fun path(n: UiNode, all: List<UiNode>): String {
        val parts = ArrayList<String>()
        var cur: UiNode? = n
        var guard = 0
        while (cur != null && guard++ < 60) {
            parts.add(cur.shortClass + (cur.shortId?.let { "#$it" } ?: ""))
            cur = all.getOrNull(cur.parent)
        }
        return parts.reversed().joinToString(" > ")
    }

    fun dump(ctx: Context, nodes: List<UiNode>, max: Int = 4000): String {
        val sb = StringBuilder()
        for (n in nodes.take(max)) {
            sb.append("  ".repeat(minOf(n.depth, 30)))
            sb.append(n.shortClass)
            n.shortId?.let { sb.append(" #").append(it) }
            sb.append(" ").append(sizeDp(ctx, n))
            if (!n.text.isNullOrEmpty() && !n.password) sb.append(" \"").append(n.text.take(60)).append("\"")
            if (n.clickable) sb.append(" [tıklanır]")
            sb.append('\n')
        }
        return sb.toString()
    }
}
