package com.devassist.pro

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.net.TrafficStats
import android.view.WindowManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Sistem durumu + seçili uygulamanın ağ trafiği. */
class PerfMonitor(private val ctx: Context) {
    private var lastPkg = ""
    private var lastRx = 0L
    private var lastTx = 0L
    private var lastT = 0L

    private fun mb(b: Long) = b / 1048576
    private fun gb(b: Long) = String.format(Locale.US, "%.1f", b / 1073741824.0)
    private fun kb(b: Long) = String.format(Locale.US, "%.1f", b / 1024.0)

    fun text(pkg: String): String {
        val sb = StringBuilder()

        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        sb.appendLine("RAM       : ${mb(mi.totalMem - mi.availMem)} / ${mb(mi.totalMem)} MB (boş ${mb(mi.availMem)} MB)")
        if (mi.lowMemory) sb.appendLine("⚠ Sistem düşük bellek durumunda")

        val st = StatFs(Environment.getDataDirectory().path)
        sb.appendLine("Depolama  : ${gb(st.availableBytes)} GB boş / ${gb(st.totalBytes)} GB")

        val bi = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (bi != null) {
            val lvl = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val temp = bi.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
            val status = bi.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            sb.appendLine(
                "Pil       : %${if (scale > 0) lvl * 100 / scale else lvl}  ${fmt(temp)}°C" +
                    if (charging) "  (şarjda)" else ""
            )
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            val names = arrayOf(
                "yok", "hafif", "orta", "ciddi", "kritik", "acil", "kapanma"
            )
            val t = pm.currentThermalStatus
            sb.appendLine("Isı durumu: ${names.getOrElse(t) { t.toString() }}")
        }

        val dm = ctx.resources.displayMetrics
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        val hz = wm.defaultDisplay.refreshRate
        sb.appendLine(
            "Ekran     : ${dm.widthPixels}×${dm.heightPixels}px, ${dm.densityDpi}dpi " +
                "(×${fmt(dm.density)}), ${fmt(hz)}Hz"
        )
        sb.appendLine(
            "Ekran(dp) : ${fmt(dm.widthPixels / dm.density)}×${fmt(dm.heightPixels / dm.density)}dp"
        )
        sb.appendLine()

        if (pkg.isNotEmpty()) {
            sb.appendLine("— Ağ: $pkg —")
            try {
                val uid = ctx.packageManager.getApplicationInfo(pkg, 0).uid
                val rx = TrafficStats.getUidRxBytes(uid)
                val tx = TrafficStats.getUidTxBytes(uid)
                if (rx < 0 || tx < 0) {
                    sb.appendLine("Bu cihaz uygulama başına trafik sayacını desteklemiyor.")
                } else {
                    val now = SystemClock.elapsedRealtime()
                    sb.appendLine("Toplam ↓ ${mb(rx)} MB   ↑ ${mb(tx)} MB")
                    if (pkg == lastPkg && lastT > 0 && now > lastT) {
                        val dt = (now - lastT).toDouble()
                        val rxs = ((rx - lastRx) * 1000 / dt).toLong()
                        val txs = ((tx - lastTx) * 1000 / dt).toLong()
                        sb.appendLine("Anlık   ↓ ${kb(rxs)} KB/s   ↑ ${kb(txs)} KB/s")
                    }
                    lastPkg = pkg; lastRx = rx; lastTx = tx; lastT = now
                }
            } catch (e: Exception) {
                sb.appendLine("Okunamadı: ${e.javaClass.simpleName}")
            }
        }
        sb.appendLine()
        sb.appendLine("Not: Uygulama başına FPS/CPU ölçümü Android'de yalnızca")
        sb.appendLine("adb/shell yetkisiyle mümkündür; bu panel sistem geneli verir.")
        return sb.toString()
    }
}

/** logcat okuyucu. Tüm loglar için bir kez: adb shell pm grant com.devassist.pro android.permission.READ_LOGS */
class LogcatReader {
    private val lines = ArrayDeque<String>()
    private var proc: Process? = null
    private var thread: Thread? = null

    /** V, D, I, W, E sırasıyla en düşük gösterilecek seviye. */
    var minLevel = 'V'

    @Synchronized
    fun start() {
        if (thread?.isAlive == true) return
        thread = Thread {
            try {
                val p = Runtime.getRuntime().exec(arrayOf("logcat", "-v", "threadtime", "-T", "150"))
                proc = p
                p.inputStream.bufferedReader().useLines { seq ->
                    for (l in seq) {
                        synchronized(lines) {
                            lines.addLast(l)
                            while (lines.size > 1500) lines.removeFirst()
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    @Synchronized
    fun stop() {
        proc?.destroy()
        proc = null
        thread = null
    }

    fun cycleLevel(): Char {
        minLevel = when (minLevel) {
            'V' -> 'I'
            'I' -> 'W'
            'W' -> 'E'
            else -> 'V'
        }
        return minLevel
    }

    fun text(): String {
        val order = "VDIWEF"
        val min = order.indexOf(minLevel)
        val sb = StringBuilder()
        var count = 0
        val snapshot = synchronized(lines) { ArrayList(lines) }
        if (snapshot.isEmpty()) {
            return "Henüz log yok.\n\nTüm sistem logları için bilgisayardan bir kez şunu çalıştırın:\n" +
                "adb shell pm grant com.devassist.pro android.permission.READ_LOGS\n" +
                "(ardından erişilebilirlik servisini kapatıp açın)"
        }
        for (l in snapshot.takeLast(400)) {
            val parts = l.trim().split(Regex("\\s+"), 6)
            val lv = parts.getOrNull(4)?.firstOrNull() ?: 'V'
            if (order.indexOf(lv) >= min) {
                sb.appendLine(l)
                count++
            }
        }
        return "[seviye ≥ $minLevel, $count satır]\n$sb"
    }
}

object AppInfo {
    fun describe(ctx: Context, pkg: String, cls: String): String {
        val sb = StringBuilder()
        sb.appendLine("Paket   : $pkg")
        sb.appendLine("Activity: ${cls.ifEmpty { "-" }}")
        try {
            val pm = ctx.packageManager
            val pi = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            val ai = pi.applicationInfo ?: return sb.toString()
            val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
            val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            sb.appendLine("Ad      : ${pm.getApplicationLabel(ai)}")
            sb.appendLine("Sürüm   : ${pi.versionName ?: "-"}  (kod $code)")
            sb.appendLine("Target  : API ${ai.targetSdkVersion}   Min: API ${ai.minSdkVersion}")
            sb.appendLine("UID     : ${ai.uid}")
            sb.appendLine("Debug   : ${if (ai.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) "evet" else "hayır"}")
            sb.appendLine("Sistem  : ${if (ai.flags and ApplicationInfo.FLAG_SYSTEM != 0) "evet" else "hayır"}")
            sb.appendLine("Kurulum : ${df.format(Date(pi.firstInstallTime))}")
            sb.appendLine("Güncelleme: ${df.format(Date(pi.lastUpdateTime))}")
            sb.appendLine("İzin sayısı: ${pi.requestedPermissions?.size ?: 0}")
            sb.appendLine("APK     : ${ai.sourceDir}")
        } catch (e: Exception) {
            sb.appendLine("(Paket bilgisi okunamadı)")
        }
        return sb.toString()
    }

    fun device(): String =
        "Cihaz   : ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n"
}
