package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources

/**
 * Host side of CloudStream's Android plugin base class. The library ships [BasePlugin] only;
 * extensions loaded from .cs3 files resolve this class from the app.
 */
abstract class Plugin : BasePlugin() {
    @Throws(Throwable::class)
    open fun load(context: Context) {
        load()
    }

    var resources: Resources? = null

    /** Opens the extension's own settings, for example its account login. */
    var openSettings: ((context: Context) -> Unit)? = null
}
