package com.nuvio.app.features.updater

import com.nuvio.app.core.build.AppVersionConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class UpdatePreferences(versionName: String = AppVersionConfig.VERSION_NAME) {
    // Dark Mobil tek kanaldan yayınlanır; "kararlı" seçimi güncellemeleri gizlemesin
    private val _channel = MutableStateFlow(UpdateChannel.BETA)
    val channel = _channel.asStateFlow()

    fun setChannel(channel: UpdateChannel) {
        if (_channel.value == channel) return
        AppUpdaterPlatform.setUpdateChannel(channel.storedValue)
        AppUpdaterPlatform.setIgnoredTag(null)
        _channel.value = channel
    }

    companion object {
        val shared by lazy { UpdatePreferences() }
    }
}
