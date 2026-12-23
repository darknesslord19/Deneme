package com.vadi.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.system.exitProcess

/**
 * Runs ON THE TV through app_process (this APK is pushed there), because adb alone
 * cannot tell an app's display name or icon. Prints "package \t label \t base64 png".
 */
object Helper {
    @JvmStatic
    fun main(args: Array<String>) {
        @Suppress("DEPRECATION") Looper.prepareMainLooper()
        val thread = Class.forName("android.app.ActivityThread")
        val instance = thread.getMethod("systemMain").invoke(null)
        val pm = (thread.getMethod("getSystemContext").invoke(instance) as Context).packageManager
        for (pkg in args) runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            val label = info.loadLabel(pm).toString().replace('\t', ' ').replace('\n', ' ')
            val icon = runCatching {
                val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                info.loadIcon(pm).apply { setBounds(0, 0, 96, 96) }.draw(Canvas(bitmap))
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }.getOrDefault("")
            println("$pkg\t$label\t$icon")
        }
        exitProcess(0)
    }
}
