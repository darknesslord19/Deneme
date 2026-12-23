package com.vadi.tools

import android.content.Context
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
data class Stats(val ram: Int, val ramFree: Long, val disk: Int, val diskFree: Long, val cpu: Int?, val down: Long, val up: Long)

fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"

fun prettyName(pkg: String) = pkg.split('.')
    .filterNot { it in setOf("com", "org", "net", "android", "tv", "app", "google") }
    .lastOrNull()?.replaceFirstChar { it.uppercase() } ?: pkg

class Tv private constructor(private var adb: Dadb, private val keys: AdbKeyPair, val host: String) {
    var model = host
    var version = ""

    fun sh(cmd: String): String = try {
        adb.shell(cmd).allOutput.trim()
    } catch (e: IOException) {
        // The link dropped: open a fresh one so the next command works. Not re-sent here,
        // because a key press or an install must not run twice.
        reconnect()
        throw e
    }

    private fun reconnect() {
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
        val user = sh("pm list packages").lines().map { it.removePrefix("package:") }.toSet()
        return sh("ps -A -o RSS,NAME").lines().mapNotNull {
            val p = it.trim().split(Regex("\\s+"))
            val kb = p.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val name = p.getOrNull(1) ?: return@mapNotNull null
            if (name in user && name != "android") Proc(name, prettyName(name), kb / 1024) else null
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

    fun record(dst: File, seconds: Int) {
        sh("screenrecord --time-limit $seconds /data/local/tmp/vadi.mp4")
        adb.pull(dst, "/data/local/tmp/vadi.mp4")
        sh("rm /data/local/tmp/vadi.mp4")
    }

    fun screenshot(dst: File) {
        sh("screencap -p /data/local/tmp/vadi.png")
        adb.pull(dst, "/data/local/tmp/vadi.png")
        sh("rm /data/local/tmp/vadi.png")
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
