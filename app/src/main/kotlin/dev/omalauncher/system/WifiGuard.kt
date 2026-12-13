package dev.omalauncher.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.SupplicantState
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WifiGuard(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var monitorJob: Job? = null
    private var lastAttemptAt = 0L

    val supported: Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            context.declares(Manifest.permission.CHANGE_WIFI_STATE) &&
            context.declares(Manifest.permission.ACCESS_WIFI_STATE)

    var enabled by mutableStateOf(prefs.getBoolean(KEY_ENABLED, supported))
        private set

    var recoveryCount by mutableIntStateOf(prefs.getInt(KEY_RECOVERY_COUNT, 0))
        private set

    var lastRecoveryAt by mutableLongStateOf(prefs.getLong(KEY_LAST_RECOVERY, 0L))
        private set

    fun updateEnabled(on: Boolean) {
        if (enabled == on) return
        enabled = on
        prefs.edit { putBoolean(KEY_ENABLED, on) }
        if (on) start() else stop()
    }

    fun start() {
        if (!supported || !enabled || monitorJob != null) return
        monitorJob =
            scope.launch {
                while (isActive && enabled) {
                    checkAndRecover()
                    delay(CHECK_INTERVAL_MS)
                }
            }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private suspend fun checkAndRecover() {
        val now = System.currentTimeMillis()
        if (now - lastAttemptAt < RETRY_BACKOFF_MS) return
        val recovered =
            withContext(Dispatchers.IO) {
                runCatching {
                    val wm = context.applicationContext.getSystemService(WifiManager::class.java) ?: return@runCatching false
                    if (!wm.isWifiEnabled) return@runCatching false
                    val info = wm.connectionInfo
                    val state = info?.supplicantState
                    if (state == SupplicantState.COMPLETED && info.networkId != -1) return@runCatching false
                    if (state == SupplicantState.ASSOCIATING || state == SupplicantState.ASSOCIATED || state == SupplicantState.FOUR_WAY_HANDSHAKE || state == SupplicantState.GROUP_HANDSHAKE) {
                        return@runCatching false
                    }
                    val saved = wm.configuredNetworks.orEmpty()
                    if (saved.isEmpty()) return@runCatching false
                    for (cfg in saved) {
                        wm.enableNetwork(cfg.networkId, false)
                    }
                    wm.reconnect()
                }.getOrElse {
                    Log.w(TAG, "wifi reconnect check failed", it)
                    false
                }
            }
        if (recovered) {
            lastAttemptAt = now
            recoveryCount++
            lastRecoveryAt = now
            prefs.edit {
                putInt(KEY_RECOVERY_COUNT, recoveryCount)
                putLong(KEY_LAST_RECOVERY, lastRecoveryAt)
            }
        }
    }

    companion object {
        private const val TAG = "wifi-guard"
        private const val PREFS_NAME = "wifi_guard"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_RECOVERY_COUNT = "recovery_count"
        private const val KEY_LAST_RECOVERY = "last_recovery_at"
        private const val CHECK_INTERVAL_MS = 30_000L
        private const val RETRY_BACKOFF_MS = 25_000L
    }
}
