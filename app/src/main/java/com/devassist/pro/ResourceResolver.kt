package com.devassist.pro

import android.content.Context
import android.content.res.Resources
import org.xmlpull.v1.XmlPullParser

/** Hedef uygulamanın layout XML'indeki tek bir öğe. */
class LayoutEl(
    val layout: String,
    val tag: String,
    val idName: String?,
    val attrs: LinkedHashMap<String, String>,
    val parent: Int
) {
    val kids = ArrayList<Int>()
    val shortTag: String get() = tag.substringAfterLast('.')
}

private class PkgIndex(val pkg: String, val res: Resources) {
    /** ekrandaki metin -> string kaynak adları */
    val strings = HashMap<String, ArrayList<String>>()
    val els = ArrayList<LayoutEl>()
    val byId = HashMap<String, ArrayList<Int>>()

    /** "string/anahtar" -> o anahtarı kullanan layout öğeleri */
    val byRef = HashMap<String, ArrayList<Int>>()
    var layouts = 0
    var truncated = false
}

/**
 * Hedef uygulamanın kaynaklarını (strings, layout XML) okuyup ekrandaki öğeyle eşleştirir.
 * Böylece ID'si olmayan öğeler için bile çeviri anahtarı, layout dosyası, ikon kaynağı,
 * margin/padding gibi bilgiler bulunabilir. Eşleşme sezgiseldir; kesin değildir.
 */
object ResourceResolver {
    private const val PKG_ID = 0x7f
    private const val BUDGET_MS = 9000L
    private val lock = Any()
    private var cached: PkgIndex? = null

    private val dimRe = Regex("^(-?\\d+)(\\.0)?(dip|dp)$")
    private val spRe = Regex("^(-?\\d+)(\\.0)?sp$")

    private fun keep(name: String): Boolean =
        name == "id" || name == "text" || name == "src" || name == "srcCompat" ||
            name == "contentDescription" || name == "hint" || name == "textSize" ||
            name == "textColor" || name == "background" || name == "tint" ||
            name == "style" || name == "scaleType" || name == "elevation" ||
            name == "alpha" || name == "minWidth" || name == "minHeight" ||
            name == "fontFamily" || name == "textStyle" || name == "backgroundTint" ||
            name.startsWith("layout_width") || name.startsWith("layout_height") ||
            name == "layout_weight" || name.startsWith("layout_margin") ||
            name.startsWith("padding") || name.startsWith("drawable")

    // ------------------------------------------------------------------ dizin

    private fun index(ctx: Context, pkg: String): PkgIndex? = synchronized(lock) {
        cached?.let { if (it.pkg == pkg) return it }
        val res = ctx.packageManager.getResourcesForApplication(pkg)
        val idx = PkgIndex(pkg, res)
        val start = System.nanoTime()
        fun timeUp() = (System.nanoTime() - start) / 1_000_000 > BUDGET_MS

        val stringType = findType(res, "string")
        if (stringType > 0) {
            entries(res, stringType) { id, name ->
                try {
                    val t = res.getString(id).trim()
                    if (t.isNotEmpty() && t.length <= 300) {
                        val l = idx.strings.getOrPut(t) { ArrayList() }
                        if (l.size < 6) l.add(name)
                    }
                } catch (_: Exception) {
                }
            }
        }
        val layoutType = findType(res, "layout")
        if (layoutType > 0) {
            entries(res, layoutType) { id, name ->
                if (idx.layouts >= 2500 || timeUp() || idx.els.size > 200_000) {
                    idx.truncated = true
                } else {
                    try {
                        parseLayout(idx, id, name)
                        idx.layouts++
                    } catch (_: Throwable) {
                    }
                }
            }
        }
        cached = idx
        idx
    }

    private fun findType(res: Resources, name: String): Int {
        for (t in 1..80) {
            for (e in 0..5) {
                try {
                    if (res.getResourceTypeName((PKG_ID shl 24) or (t shl 16) or e) == name) return t
                    break
                } catch (_: Resources.NotFoundException) {
                }
            }
        }
        return -1
    }

    private fun entries(res: Resources, type: Int, f: (Int, String) -> Unit) {
        var e = 0
        var misses = 0
        while (e < 65535 && misses < 40) {
            val id = (PKG_ID shl 24) or (type shl 16) or e
            try {
                val name = res.getResourceEntryName(id)
                misses = 0
                f(id, name)
            } catch (_: Resources.NotFoundException) {
                misses++
            }
            e++
        }
    }

    private fun parseLayout(idx: PkgIndex, id: Int, layoutName: String) {
        val p = idx.res.getLayout(id)
        try {
            val stack = ArrayList<Int>()
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    val attrs = LinkedHashMap<String, String>()
                    var idName: String? = null
                    for (i in 0 until p.attributeCount) {
                        val an = p.getAttributeName(i)
                        if (!keep(an)) continue
                        val v = value(idx.res, an, p.getAttributeValue(i)) ?: continue
                        if (an == "id") idName = v.substringAfter('/') else attrs[an] = v
                    }
                    val parent = if (stack.isEmpty()) -1 else stack[stack.size - 1]
                    val gi = idx.els.size
                    idx.els.add(LayoutEl(layoutName, p.name, idName, attrs, parent))
                    if (parent >= 0) idx.els[parent].kids.add(gi)
                    stack.add(gi)
                    idName?.let { idx.byId.getOrPut(it) { ArrayList() }.add(gi) }
                    for (k in listOf("text", "contentDescription", "hint")) {
                        val v = attrs[k]
                        if (v != null && v.startsWith("@string/")) {
                            idx.byRef.getOrPut(v.substring(1)) { ArrayList() }.add(gi)
                        }
                    }
                } else if (ev == XmlPullParser.END_TAG && stack.isNotEmpty()) {
                    stack.removeAt(stack.size - 1)
                }
                ev = p.next()
            }
        } finally {
            p.close()
        }
    }

    private fun value(res: Resources, attr: String, raw: String?): String? {
        if (raw == null) return null
        var v: String = raw
        if (v.length > 1 && (v[0] == '@' || v[0] == '?') && v.substring(1).all { it.isDigit() }) {
            val rid = v.substring(1).toLongOrNull()?.toInt()
            if (rid != null) {
                v = try {
                    "${v[0]}${res.getResourceTypeName(rid)}/${res.getResourceEntryName(rid)}"
                } catch (_: Exception) {
                    v
                }
            }
        }
        if (attr.startsWith("layout_width") || attr.startsWith("layout_height")) {
            if (v == "-1") v = "match_parent" else if (v == "-2") v = "wrap_content"
        }
        v = dimRe.replace(v, "$1dp")
        v = spRe.replace(v, "$1sp")
        return if (v.length > 80) v.take(80) + "…" else v
    }

    // ------------------------------------------------------------------ eşleştirme

    private fun childIndex(n: UiNode, all: List<UiNode>): Int =
        all.count { it.parent == n.parent && it.index < n.index }

    private fun classMatches(el: LayoutEl, n: UiNode): Boolean {
        val a = el.shortTag
        val b = n.shortClass
        if (a == "include" || a == "merge" || a == "fragment" || a == "ViewStub") return false
        return a == b || a.endsWith(b) || b.endsWith(a)
    }

    fun describe(ctx: Context, n: UiNode, all: List<UiNode>): String {
        val loaded: PkgIndex? = try {
            index(ctx, n.pkg)
        } catch (e: Throwable) {
            null
        }
        val idx = loaded ?: return "Bu uygulamanın kaynakları okunamadı."

        val sb = StringBuilder()
        sb.appendLine("— Kaynak eşleşmesi: ${n.pkg} —")

        fun keys(t: String?): List<String> = t?.trim()?.let { idx.strings[it] } ?: emptyList()
        if (!n.password) {
            val k = keys(n.text)
            if (k.isNotEmpty()) sb.appendLine("Metin anahtarı : " + k.joinToString { "string/$it" })
        }
        val kd = keys(n.desc)
        if (kd.isNotEmpty()) sb.appendLine("Açıklama anah. : " + kd.joinToString { "string/$it" })
        val kh = keys(n.hint)
        if (kh.isNotEmpty()) sb.appendLine("İpucu anahtarı : " + kh.joinToString { "string/$it" })

        val found = LinkedHashMap<Int, String>()

        // 1) ID ile
        n.shortId?.let { id ->
            idx.byId[id]?.forEach { found.putIfAbsent(it, "ID eşleşmesi (#$id)") }
        }

        // 2) metin / açıklama anahtarı ile
        if (found.isEmpty()) {
            for (k in kd + k0(n, idx) + kh) {
                idx.byRef["string/$k"]?.forEach { e ->
                    if (classMatches(idx.els[e], n)) found.putIfAbsent(e, "Metin anahtarı eşleşmesi (string/$k)")
                }
            }
        }

        // 3) üstteki ID'li öğeye göre konum tahmini
        if (found.isEmpty()) {
            val path = ArrayList<Int>()
            var cur: UiNode = n
            var anc: UiNode? = all.getOrNull(cur.parent)
            while (anc != null) {
                path.add(0, childIndex(cur, all))
                val aid = anc.shortId
                if (aid != null && idx.byId.containsKey(aid)) break
                cur = anc
                anc = all.getOrNull(cur.parent)
            }
            val aid = anc?.shortId
            if (anc != null && aid != null) {
                for (start in idx.byId[aid].orEmpty()) {
                    var e = start
                    var ok = true
                    for (ci in path) {
                        val next = idx.els[e].kids.getOrNull(ci)
                        if (next == null) {
                            ok = false
                            break
                        }
                        e = next
                    }
                    if (ok && classMatches(idx.els[e], n)) {
                        found.putIfAbsent(e, "Konum tahmini (üst: #$aid altında, ${path.size} seviye)")
                    }
                }
            }
        }

        if (found.isEmpty()) {
            sb.appendLine("Layout eşleşmesi bulunamadı.")
            sb.appendLine("Öğe kodla / Compose ile üretilmiş ya da layout dosyası okunamamış olabilir.")
        } else {
            found.entries.take(3).forEach { (e, why) -> sb.append(fmt(idx, e, why)) }
            if (found.size > 3) sb.appendLine("(+${found.size - 3} olası eşleşme daha)")
        }
        sb.appendLine()
        sb.appendLine(
            "İndeks: ${idx.strings.size} metin, ${idx.layouts} layout, ${idx.els.size} öğe" +
                if (idx.truncated) " (kısmi)" else ""
        )
        return sb.toString()
    }

    private fun k0(n: UiNode, idx: PkgIndex): List<String> =
        if (n.password) emptyList() else n.text?.trim()?.let { idx.strings[it] } ?: emptyList()

    private fun fmt(idx: PkgIndex, e: Int, why: String): String {
        val el = idx.els[e]
        val sb = StringBuilder()
        sb.appendLine("▸ $why")
        sb.appendLine("  layout/${el.layout}")
        sb.appendLine("  <${el.shortTag}>${el.idName?.let { " #$it" } ?: ""}")
        val par = idx.els.getOrNull(el.parent)
        if (par != null) sb.appendLine("  üst: <${par.shortTag}>${par.idName?.let { " #$it" } ?: ""}")
        val items = el.attrs.entries.map { (k, v) -> "${k.removePrefix("layout_")}=$v" }
        items.chunked(2).forEach { sb.appendLine("  " + it.joinToString(", ")) }
        return sb.toString()
    }
}
