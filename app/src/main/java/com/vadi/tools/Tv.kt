package com.vadi.tools

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dadb.AdbStream
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.*
import okio.*
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

data class App(val pkg: String, val name: String, val bytes: Long)
data class Entry(val name: String, val dir: Boolean)
data class Proc(val pkg: String, val name: String, val mb: Int)
data class Meta(val label: String, val icon: ImageBitmap?)
data class Stats(val ram: Int, val ramFree: Long, val disk: Int, val diskFree: Long, val cpu: Int?, val down: Long, val up: Long)

fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"

fun prettyName(pkg: String) = pkg.split('.')
    .filterNot { it in setOf("com", "org", "net", "android", "tv", "app", "google") }
    .lastOrNull()?.replaceFirstChar { it.uppercase() } ?: pkg

class Tv private constructor(private var adb: Dadb, private val keys: AdbKeyPair, val host: String) {
    var model = host
    var version = ""
    /** Real names and icons, filled in by [describe]. */
    val meta = mutableStateMapOf<String, Meta>()
    private var helper = ""
    private var mouse: AdbStream? = null
    private var mouseError: String? = null

    fun name(pkg: String) = meta[pkg]?.label ?: prettyName(pkg)

    fun describe(pkgs: List<String>) {
        val missing = pkgs.filter { it !in meta }
        if (missing.isEmpty()) return
        val remote = "/data/local/tmp/vadi-helper.apk"
        val local = File(helper)
        if (read("stat -c %s $remote 2>/dev/null") != local.length().toString()) adb.push(local, remote, 420)
        missing.chunked(20).forEach { part ->
            read("CLASSPATH=$remote app_process /system/bin com.vadi.tools.Helper " + part.joinToString(" ") { q(it) })
                .lines().forEach { line ->
                    val f = line.split('\t')
                    if (f.size == 3) {
                        val png = runCatching { Base64.decode(f[2], Base64.DEFAULT) }.getOrNull()
                        meta[f[0]] = Meta(f[1], png?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() })
                    }
                }
        }
    }

    /** A virtual USB mouse, so the TV shows a real pointer. */
    fun mouse(buttons: Int, dx: Int, dy: Int, wheel: Int = 0) {
        fun send(stream: AdbStream, json: String) { stream.sink.writeUtf8(json + "\n"); stream.sink.flush() }
        mouseError?.let { throw IOException(it) }
        val register = """{"id":1,"command":"register","name":"Vadi Mouse","vid":6353,"pid":4660,"bus":"usb","descriptor":[5,1,9,2,161,1,9,1,161,0,5,9,25,1,41,3,21,0,37,1,149,3,117,1,129,2,149,1,117,5,129,3,5,1,9,48,9,49,9,56,21,129,37,127,117,8,149,3,129,6,192,192]}"""
        val stream = mouse ?: adb.open("shell:hid -").also {
            send(it, register)
            Thread.sleep(1000)
            // hid fails silently, so ask the TV whether the pointer device really exists.
            if ("Vadi Mouse" !in read("dumpsys input")) {
                runCatching { it.close() }
                val why = read("echo ${q(register)} | hid - 2>&1; ls -l /dev/uhid 2>&1; id -Gn")
                mouseError = "TV sanal fareyi açmadı: ${why.take(300)}"
                throw IOException(mouseError)
            }
            mouse = it
        }
        fun c(v: Int) = v.coerceIn(-127, 127)
        try {
            send(stream, """{"id":1,"command":"report","report":[$buttons,${c(dx)},${c(dy)},${c(wheel)}]}""")
        } catch (e: IOException) {
            mouse = null
            throw e
        }
    }

    /** Megabytes of cache on the TV, or null if it does not say. */
    fun cacheMb(): Long? = Regex("App Cache Size: (\\d+)").find(read("dumpsys diskstats"))
        ?.groupValues?.get(1)?.toLongOrNull()?.div(1_048_576)

    fun sh(cmd: String): String = try {
        adb.shell(cmd).allOutput.trim()
    } catch (e: IOException) {
        // The link dropped: open a fresh one so the next command works. Not re-sent here,
        // because a key press or an install must not run twice.
        reconnect()
        throw e
    }

    private fun reconnect() {
        mouse = null
        runCatching { adb.close() }
        adb = Dadb.create(host, 5555, keys)
    }

    /** For commands that only read, so they are safe to send again. */
    private fun read(cmd: String): String = try { sh(cmd) } catch (e: IOException) { sh(cmd) }
    fun key(code: Int) { sh("input keyevent $code") }
    fun close() = adb.close()

    fun apps(filter: String): List<App> {
        val flag = when (filter) { "Sistem" -> "-s"; "Dondurulan" -> "-d"; else -> "-3" }
        val pkgs = read("pm list packages -f $flag").lines().filter { it.startsWith("package:") }.map {
            val v = it.removePrefix("package:")
            v.substringAfterLast('=') to v.substringBeforeLast('=')
        }
        if (pkgs.isEmpty()) return emptyList()
        // Old adbd (Android 9 and earlier) drops the link on a command over about 4 KB.
        val sizes = pkgs.chunked(15).flatMap { part ->
            read("stat -c '%s %n' " + part.joinToString(" ") { q(it.second) } + " 2>/dev/null").lines()
        }.associate { it.substringAfter(' ') to (it.substringBefore(' ').toLongOrNull() ?: 0L) }
        return pkgs.map { App(it.first, prettyName(it.first), sizes[it.second] ?: 0L) }
            .sortedByDescending { it.bytes }
    }

    fun stats(): Stats {
        val mem = sh("cat /proc/meminfo").lines().associate {
            it.substringBefore(':') to (it.filter(Char::isDigit).toLongOrNull() ?: 0L)
        }
        val total = mem["MemTotal"] ?: 1L
        val free = mem["MemAvailable"] ?: 0L
        val df = sh("df -k /data | tail -1").split(Regex("\\s+"))
        val size = df.getOrNull(1)?.toLongOrNull() ?: 1L
        val avail = df.getOrNull(3)?.toLongOrNull() ?: 0L
        fun cpu() = sh("head -1 /proc/stat").split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        // received and sent bytes of the real network interfaces
        fun net() = sh("cat /proc/net/dev").lines().map { it.trim() }
            .filter { it.startsWith("wlan") || it.startsWith("eth") }
            .map { it.substringAfter(':').trim().split(Regex("\\s+")) }
            .fold(0L to 0L) { acc, f -> (acc.first + f[0].toLong()) to (acc.second + f[8].toLong()) }
        val n1 = net(); val a = cpu(); Thread.sleep(1000); val b = cpu(); val n2 = net()
        val all = b.sum() - a.sum()
        val load = if (all > 0 && a.size > 4) (100 - 100 * (b[3] + b[4] - a[3] - a[4]) / all).toInt() else null
        return Stats((100 - 100 * free / total).toInt(), free / 1024, (100 - 100 * avail / size).toInt(), avail / 1024, load,
            (n2.first - n1.first) / 1024, (n2.second - n1.second) / 1024)
    }

    fun running(): List<Proc> {
        val known = sh("pm list packages").lines().map { it.removePrefix("package:") }.toSet()
        val hidden = Regex("^(android|system)$|systemui|\\.gms|gsf|launcher|inputmethod|bluetooth|providers|com\\.android\\.(phone|se|nfc)")
        return sh("ps -A -o RSS,NAME").lines().mapNotNull {
            val p = it.trim().split(Regex("\\s+"))
            val kb = p.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val name = p.getOrNull(1) ?: return@mapNotNull null
            if (name in known && !hidden.containsMatchIn(name)) Proc(name, prettyName(name), kb / 1024) else null
        }.sortedByDescending { it.mb }.take(4)
    }

    /** Returns megabytes freed. */
    fun clearCache(): Long {
        val before = stats().diskFree
        sh("pm trim-caches 999G")
        return (stats().diskFree - before).coerceAtLeast(0)
    }

    fun files(path: String): List<Entry> = read("ls -1Ap ${q(path)}").lines().filter { it.isNotBlank() }
        .map { Entry(it.removeSuffix("/"), it.endsWith("/")) }
        .sortedWith(compareBy<Entry> { !it.dir }.thenBy { it.name.lowercase() })

    fun push(file: File, remote: String, progress: (Int) -> Unit) {
        val total = file.length().coerceAtLeast(1)
        val counting = object : ForwardingSource(file.source()) {
            var sent = 0L
            override fun read(sink: Buffer, byteCount: Long): Long {
                val n = super.read(sink, byteCount)
                if (n > 0) { sent += n; progress((100 * sent / total).toInt()) }
                return n
            }
        }
        counting.use { adb.push(it, remote, 420, System.currentTimeMillis()) }
    }

    /** Returns null on success, otherwise a message for the user. */
    fun install(apk: File, progress: (Int) -> Unit): String? {
        val remote = "/data/local/tmp/vadi.apk"
        push(apk, remote, progress)
        progress(100)
        val out = sh("pm install -r $remote")
        sh("rm $remote")
        return when {
            "Success" in out -> null
            "NO_MATCHING_ABIS" in out -> "Bu APK, TV'nin işlemcisine uygun değil. Başka sürümünü indir (çoğu kutu için armeabi-v7a)."
            else -> "Yüklenemedi: $out"
        }
    }

    /** Runtime permissions of an app and whether each one is granted. */
    fun permissions(pkg: String): List<Pair<String, Boolean>> =
        Regex("(android\\.permission\\.\\w+): granted=(true|false)").findAll(sh("dumpsys package ${q(pkg)}"))
            .map { it.groupValues[1] to (it.groupValues[2] == "true") }
            .toMap().toList().sortedBy { it.first }

    /** Copies a capture to the phone, refusing the empty file some TVs produce. */
    private fun fetch(remote: String, dst: File, log: String) {
        val size = sh("stat -c %s $remote 2>/dev/null").toLongOrNull() ?: 0L
        if (size > 0) adb.pull(dst, remote)
        sh("rm -f $remote")
        if (size == 0L) throw IOException("TV boş görüntü verdi. TV ana menüdeyken tekrar dene. ${log.take(150)}")
    }

    fun record(dst: File, seconds: Int) {
        val log = sh("screenrecord --time-limit $seconds /data/local/tmp/vadi.mp4 2>&1")
        fetch("/data/local/tmp/vadi.mp4", dst, log)
    }

    fun screenshot(dst: File) {
        val log = sh("screencap -p /data/local/tmp/vadi.png 2>&1")
        fetch("/data/local/tmp/vadi.png", dst, log)
    }

    companion object {
        fun connect(ctx: Context, host: String): Tv {
            val priv = File(ctx.filesDir, "adbkey")
            val pub = File(ctx.filesDir, "adbkey.pub")
            if (!priv.exists()) AdbKeyPair.generate(priv, pub)
            val keys = AdbKeyPair.read(priv, pub)
            val tv = Tv(Dadb.create(host, 5555, keys), keys, host)
            tv.model = tv.sh("getprop ro.product.model").ifBlank { host }
            tv.version = tv.sh("getprop ro.build.version.release")
            tv.helper = ctx.applicationInfo.sourceDir
            ctx.getSharedPreferences("tvs", 0).edit().putString(host, tv.model).apply()
            return tv
        }

        suspend fun scan(): List<String> = coroutineScope {
            val ip = NetworkInterface.getNetworkInterfaces().asSequence()
                .filter { it.name.startsWith("wlan") || it.name.startsWith("eth") }
                .flatMap { it.inetAddresses.asSequence() }
                .mapNotNull { it.hostAddress }
                .firstOrNull { it.count { c -> c == '.' } == 3 } ?: return@coroutineScope emptyList<String>()
            val base = ip.substringBeforeLast('.')
            (1..254).map { n ->
                async(Dispatchers.IO) {
                    val host = "$base.$n"
                    runCatching { Socket().use { it.connect(InetSocketAddress(host, 5555), 600) }; host }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }
    }
}
