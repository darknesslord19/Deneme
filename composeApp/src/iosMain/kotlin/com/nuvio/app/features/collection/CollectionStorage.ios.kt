package com.nuvio.app.features.collection

import com.nuvio.app.core.storage.ProfileScopedKey
import platform.Foundation.NSUserDefaults

actual object CollectionStorage {
    private const val payloadKey = "collections_payload"

    actual fun loadPayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(ProfileScopedKey.of(payloadKey))

    actual fun savePayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = ProfileScopedKey.of(payloadKey))
    }

    actual fun loadPanel(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey("darktv_panel")

    actual fun savePanel(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = "darktv_panel")
    }

    actual fun loadDrama(): String? = NSUserDefaults.standardUserDefaults.stringForKey("darktv_drama")

    actual fun saveDrama(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = "darktv_drama")
    }

    actual fun loadDarkTv(key: String): String? = NSUserDefaults.standardUserDefaults.stringForKey(key)

    actual fun saveDarkTv(key: String, payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = key)
    }
}
