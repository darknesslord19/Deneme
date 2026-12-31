package com.nuvio.app.features.collection

internal expect object CollectionStorage {
    fun loadPayload(): String?
    fun savePayload(payload: String)
    fun loadPanel(): String?
    fun savePanel(payload: String)
    fun loadDrama(): String?
    fun saveDrama(payload: String)
    fun loadDarkTv(key: String): String?
    fun saveDarkTv(key: String, payload: String)
}
