package com.anmedia.player.network

import android.content.Context
import android.net.ConnectivityManager
import com.anmedia.player.data.repository.PlayerStateRepository
import com.anmedia.player.domain.model.DataSaverMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Process-wide data-saver setting (same singleton-controller pattern as ThemeController).
 * [isActive] is read when a YouTube stream is resolved, so the choice applies to the next
 * track that starts, without restarting playback of the current one.
 */
object DataSaver {

    private val _mode = MutableStateFlow(DataSaverMode.AUTO)
    val mode: StateFlow<DataSaverMode> = _mode

    private var appContext: Context? = null
    private var repository: PlayerStateRepository? = null
    private var scope: CoroutineScope? = null
    private var initialized = false

    /** Called after the user changes the mode (not on network changes). */
    var onModeChanged: (() -> Unit)? = null

    fun init(context: Context, repository: PlayerStateRepository, scope: CoroutineScope) {
        if (initialized) return
        initialized = true
        appContext = context.applicationContext
        this.repository = repository
        this.scope = scope
        scope.launch { repository.observeDataSaverMode().collect { _mode.value = it } }
    }

    fun setMode(mode: DataSaverMode) {
        if (_mode.value == mode) return
        _mode.value = mode
        onModeChanged?.invoke()
        scope?.launch { repository?.saveDataSaverMode(mode) }
    }

    /** True when streams should be fetched at reduced quality right now. */
    fun isActive(): Boolean = when (_mode.value) {
        DataSaverMode.ALWAYS -> true
        DataSaverMode.OFF -> false
        // Android reports mobile data, hotspots and Wi-Fi networks the user marked as
        // "metered" as metered; regular Wi-Fi is not.
        DataSaverMode.AUTO -> isOnMeteredNetwork()
    }

    private fun isOnMeteredNetwork(): Boolean {
        val cm = appContext?.getSystemService(ConnectivityManager::class.java) ?: return false
        return runCatching { cm.isActiveNetworkMetered }.getOrDefault(false)
    }
}
