package com.nuvio.tv

import android.app.Activity
import android.app.Instrumentation
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.GridLayout
import android.widget.TextView
import java.util.concurrent.Executors

/** Telefonda TV arayüzünü kullanabilmek için ekranda küçük bir kumanda. TV'de görünmez. */
class TouchRemote(private val activity: Activity) {
    private val keys = Executors.newSingleThreadExecutor()
    private val instrumentation = Instrumentation()
    private var view: View? = null
    private var expanded = false

    private val enabled: Boolean
        get() {
            val pm = activity.packageManager
            val uiMode = activity.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
            return pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) &&
                !pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) &&
                uiMode.currentModeType != Configuration.UI_MODE_TYPE_TELEVISION
        }

    /** Pencereyi (yeniden) ekler; böylece açılan iletişim kutularının üstünde kalır. */
    fun show() {
        if (!enabled || activity.isFinishing || activity.isDestroyed) return
        hide()
        val panel = build()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.BOTTOM or Gravity.END
        params.x = dp(16)
        params.y = dp(16)
        activity.windowManager.addView(panel, params)
        view = panel
    }

    fun hide() {
        view?.let { activity.windowManager.removeViewImmediate(it) }
        view = null
    }

    private fun build(): View {
        val grid = GridLayout(activity).apply { columnCount = 3 }
        if (!expanded) {
            grid.addView(button("🎮") { toggle() })
            return grid
        }
        grid.addView(button("↩") { press(KeyEvent.KEYCODE_BACK) })
        grid.addView(button("▲") { press(KeyEvent.KEYCODE_DPAD_UP) })
        grid.addView(button("✕") { toggle() })
        grid.addView(button("◀") { press(KeyEvent.KEYCODE_DPAD_LEFT) })
        grid.addView(button("OK") { press(KeyEvent.KEYCODE_DPAD_CENTER) }.apply {
            setOnLongClickListener { longPress(KeyEvent.KEYCODE_DPAD_CENTER); true }
        })
        grid.addView(button("▶") { press(KeyEvent.KEYCODE_DPAD_RIGHT) })
        grid.addView(button("☰") { press(KeyEvent.KEYCODE_MENU) })
        grid.addView(button("▼") { press(KeyEvent.KEYCODE_DPAD_DOWN) })
        grid.addView(button("⏯") { press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) })
        return grid
    }

    private fun toggle() {
        expanded = !expanded
        show()
    }

    private fun button(label: String, onClick: () -> Unit) = TextView(activity).apply {
        text = label
        textSize = 18f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(120, 40, 40, 40))
            setStroke(dp(1), Color.argb(120, 255, 255, 255))
        }
        layoutParams = GridLayout.LayoutParams().apply {
            width = dp(52)
            height = dp(52)
            setMargins(dp(3), dp(3), dp(3), dp(3))
        }
        setOnClickListener { onClick() }
    }

    private fun press(code: Int) {
        keys.execute { runCatching { instrumentation.sendKeyDownUpSync(code) } }
    }

    private fun longPress(code: Int) {
        keys.execute {
            runCatching {
                val down = SystemClock.uptimeMillis()
                instrumentation.sendKeySync(KeyEvent(down, down, KeyEvent.ACTION_DOWN, code, 0))
                SystemClock.sleep(600)
                instrumentation.sendKeySync(
                    KeyEvent(down, SystemClock.uptimeMillis(), KeyEvent.ACTION_DOWN, code, 1, 0, -1, 0, KeyEvent.FLAG_LONG_PRESS)
                )
                instrumentation.sendKeySync(
                    KeyEvent(down, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0)
                )
            }
        }
    }

    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()
}
