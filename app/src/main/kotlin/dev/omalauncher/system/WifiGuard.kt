package dev.omalauncher.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.SupplicantState
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class PinnedWifi(
    val ssid: String,
    val bssid: String,
    val networkId: Int,
)

data class NearbyWifi(
    val ssid: String,
    val best24Bssid: String?,
    val best24FreqMhz: Int,
    val best24Rssi: Int,
    val has5Ghz: Boolean,
    val isOpen: Boolean,
    val pinned: PinnedWifi?,
    val ownedBySystemSettings: Boolean,
)

data class WifiConnectionStatus(
    val wifiEnabled: Boolean = false,
    val connected: Boolean = false,
    val ssid: String? = null,
    val bssid: String? = null,
    val freqMhz: Int = 0,
    val rssi: Int = 0,
    val supplicantState: String = "",
)

sealed class PinResult {
    data class Pinned(
        val entry: PinnedWifi,
    ) : PinResult()

    data class NeedsForgetInSettings(
        val ssid: String,
    ) : PinResult()

    data class Failed(
        val reason: String,
    ) : PinResult()
}

class WifiGuard(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var monitorJob: Job? = null
    private var lastAttemptAt = 0L
    private var lastRadioResetAt = 0L
    private var consecutiveFailures = 0

    val supported: Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            context.declares(Manifest.permission.CHANGE_WIFI_STATE) &&
            context.declares(Manifest.permission.ACCESS_WIFI_STATE)

    var enabled by mutableStateOf(prefs.getBoolean(KEY_ENABLED, supported))
        private set

    var recoveryCount by mutableIntStateOf(prefs.getInt(KEY_RECOVERY_COUNT, 0))
        private set

    var radioResetCount by mutableIntStateOf(prefs.getInt(KEY_RADIO_RESET_COUNT, 0))
        private set

    var lastRecoveryAt by mutableLongStateOf(prefs.getLong(KEY_LAST_RECOVERY, 0L))
        private set

    var pinned by mutableStateOf(loadPinned())
        private set

    var status by mutableStateOf(WifiConnectionStatus())
        private set

    var nearby by mutableStateOf<List<NearbyWifi>>(emptyList())
        private set

    var hasLocationPermission by mutableStateOf(checkLocationPermission())
        private set

    var busy by mutableStateOf(false)
        private set

    var lastNotice by mutableStateOf<String?>(null)
        private set

    var needsForgetSsid by mutableStateOf<String?>(null)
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
                    checkAndRecover(manual = false)
                    delay(CHECK_INTERVAL_MS)
                }
            }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
    }

    fun clearNotice() {
        lastNotice = null
        needsForgetSsid = null
    }

    fun refreshNow(triggerScan: Boolean = false) {
        if (!supported) return
        scope.launch {
            busy = true
            try {
                refreshInternal(triggerScan)
            } finally {
                busy = false
            }
        }
    }

    fun recoverNow(forceRadioReset: Boolean = false) {
        if (!supported || busy) return
        scope.launch {
            busy = true
            try {
                if (forceRadioReset) {
                    val ok = cycleWifiRadio()
                    lastNotice = if (ok) "Wi-Fi radio reset & reconnecting on 2.4 GHz" else "Wi-Fi radio reset failed"
                } else {
                    val ok = checkAndRecover(manual = true)
                    if (!ok && lastNotice == null) {
                        lastNotice = "Wi-Fi already connected on 2.4 GHz or no saved 2.4 GHz AP visible"
                    }
                }
                refreshInternal(triggerScan = false)
            } finally {
                busy = false
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun pin24Ghz(
        ssid: String,
        password: String,
        bssid: String,
        isOpen: Boolean,
    ) {
        if (!supported || busy) return
        scope.launch {
            busy = true
            needsForgetSsid = null
            try {
                val result =
                    withContext(Dispatchers.IO) {
                        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
                            ?: return@withContext PinResult.Failed("Wi-Fi service unavailable")
                        if (!wm.isWifiEnabled) {
                            return@withContext PinResult.Failed("Turn Wi-Fi on first")
                        }
                        val cleanSsid = stripSsidQuotes(ssid)
                        val existingPinned = pinned.firstOrNull { it.ssid == cleanSsid }
                        if (existingPinned != null) {
                            runCatching { wm.removeNetwork(existingPinned.networkId) }
                        }

                        val cfg =
                            WifiConfiguration().apply {
                                SSID = "\"$cleanSsid\""
                                BSSID = bssid
                                if (isOpen || password.isEmpty()) {
                                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                                } else {
                                    preSharedKey = "\"$password\""
                                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
                                }
                            }
                        val netId = wm.addNetwork(cfg)
                        if (netId < 0) {
                            val saved = runCatching { wm.configuredNetworks.orEmpty() }.getOrDefault(emptyList())
                            val systemOwned = saved.any { stripSsidQuotes(it.SSID) == cleanSsid }
                            if (systemOwned) {
                                return@withContext PinResult.NeedsForgetInSettings(cleanSsid)
                            }
                            return@withContext PinResult.Failed("Android rejected saving $cleanSsid (check password length: 8+ chars for WPA2)")
                        }
                        wm.disconnect()
                        wm.enableNetwork(netId, true)
                        wm.reconnect()
                        PinResult.Pinned(PinnedWifi(ssid = cleanSsid, bssid = bssid, networkId = netId))
                    }
                when (result) {
                    is PinResult.Pinned -> {
                        val updated = pinned.filterNot { it.ssid == result.entry.ssid } + result.entry
                        savePinned(updated)
                        needsForgetSsid = null
                        lastNotice = "Locked ${result.entry.ssid} to 2.4 GHz (${result.entry.bssid})"
                    }
                    is PinResult.NeedsForgetInSettings -> {
                        needsForgetSsid = result.ssid
                        lastNotice = "Forget \"${result.ssid}\" once in Android Wi-Fi Settings, then tap Lock 2.4 GHz again"
                    }
                    is PinResult.Failed -> {
                        lastNotice = result.reason
                    }
                }
                delay(1500)
                refreshInternal(triggerScan = false)
            } finally {
                busy = false
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun unpin(ssid: String) {
        if (!supported || busy) return
        scope.launch {
            busy = true
            try {
                val entry = pinned.firstOrNull { it.ssid == ssid }
                if (entry != null) {
                    withContext(Dispatchers.IO) {
                        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
                        runCatching { wm?.removeNetwork(entry.networkId) }
                    }
                    savePinned(pinned.filterNot { it.ssid == ssid })
                    lastNotice = "Removed 2.4 GHz lock for $ssid"
                }
                refreshInternal(triggerScan = false)
            } finally {
                busy = false
            }
        }
    }

    fun checkLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private suspend fun refreshInternal(triggerScan: Boolean) {
        val locGranted = checkLocationPermission()
        hasLocationPermission = locGranted
        val snapshot =
            withContext(Dispatchers.IO) {
                val wm = context.applicationContext.getSystemService(WifiManager::class.java)
                    ?: return@withContext WifiConnectionStatus() to emptyList<NearbyWifi>()
                if (triggerScan && wm.isWifiEnabled) {
                    runCatching { wm.startScan() }
                    delay(1200)
                }
                val info = runCatching { wm.connectionInfo }.getOrNull()
                val conn =
                    WifiConnectionStatus(
                        wifiEnabled = wm.isWifiEnabled,
                        connected = info?.supplicantState == SupplicantState.COMPLETED && (info.networkId != -1),
                        ssid = info?.ssid?.let(::stripSsidQuotes)?.takeIf { it.isNotEmpty() && it != "<unknown ssid>" },
                        bssid = info?.bssid?.takeIf { it.isNotEmpty() && it != "02:00:00:00:00:00" },
                        freqMhz = info?.frequency ?: 0,
                        rssi = info?.rssi ?: 0,
                        supplicantState = info?.supplicantState?.name.orEmpty(),
                    )
                val scans = if (locGranted) runCatching { wm.scanResults.orEmpty() }.getOrDefault(emptyList()) else emptyList()
                val saved = if (locGranted) runCatching { wm.configuredNetworks.orEmpty() }.getOrDefault(emptyList()) else emptyList()
                val pinnedBySsid = pinned.associateBy { it.ssid }
                val pinnedIds = pinned.map { it.networkId }.toSet()
                val savedSsidsOwnedByOthers =
                    saved.filter { it.networkId !in pinnedIds }
                        .map { stripSsidQuotes(it.SSID) }
                        .filter { it.isNotEmpty() }
                        .toSet()
                val list =
                    summarizeNearby(
                        scans =
                            scans.map {
                                ScanEntry(
                                    ssid = stripSsidQuotes(it.SSID),
                                    bssid = it.BSSID.orEmpty(),
                                    freqMhz = it.frequency,
                                    rssi = it.level,
                                    capabilities = it.capabilities.orEmpty(),
                                )
                            },
                        pinnedBySsid = pinnedBySsid,
                        savedByOthers = savedSsidsOwnedByOthers,
                    )
                conn to list
            }
        status = snapshot.first
        nearby = snapshot.second
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private suspend fun checkAndRecover(manual: Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (!manual && now - lastAttemptAt < RETRY_BACKOFF_MS) return false
        val locGranted = checkLocationPermission()
        hasLocationPermission = locGranted
        val action =
            withContext(Dispatchers.IO) {
                runCatching {
                    val wm = context.applicationContext.getSystemService(WifiManager::class.java) ?: return@runCatching RecoveryOutcome.Noop
                    if (!wm.isWifiEnabled) return@runCatching RecoveryOutcome.Noop
                    val info = wm.connectionInfo
                    val state = info?.supplicantState
                    val connected = state == SupplicantState.COMPLETED && info.networkId != -1
                    val currentSsid = info?.ssid?.let(::stripSsidQuotes)
                    val currentFreq = info?.frequency ?: 0
                    val scans =
                        if (locGranted) {
                            runCatching { wm.scanResults.orEmpty() }.getOrDefault(emptyList()).map {
                                ScanEntry(
                                    ssid = stripSsidQuotes(it.SSID),
                                    bssid = it.BSSID.orEmpty(),
                                    freqMhz = it.frequency,
                                    rssi = it.level,
                                    capabilities = it.capabilities.orEmpty(),
                                )
                            }
                        } else {
                            emptyList()
                        }

                    if (connected) {
                        val pin = currentSsid?.let { s -> pinned.firstOrNull { it.ssid == s } }
                        if (pin != null && is5Ghz(currentFreq)) {
                            val best24 = best24Ghz(scans, pin.ssid)
                            val targetPin = maybeUpdatePinnedBssid(wm, pin, best24?.bssid)
                            wm.disconnect()
                            wm.enableNetwork(targetPin.networkId, true)
                            wm.reconnect()
                            return@runCatching RecoveryOutcome.Steered24(targetPin)
                        }
                        consecutiveFailures = 0
                        return@runCatching RecoveryOutcome.Noop
                    }

                    if (!manual && state in ACTIVE_HANDSHAKE_STATES) {
                        return@runCatching RecoveryOutcome.Noop
                    }

                    val visiblePinned =
                        pinned.mapNotNull { pin ->
                            val ap = best24Ghz(scans, pin.ssid)
                            if (ap != null) pin to ap else null
                        }.maxByOrNull { it.second.rssi }

                    if (visiblePinned != null) {
                        consecutiveFailures++
                        if (shouldCycleRadio(consecutiveFailures, now, lastRadioResetAt)) {
                            return@runCatching RecoveryOutcome.NeedsRadioReset(visiblePinned.first)
                        }
                        val updatedPin = maybeUpdatePinnedBssid(wm, visiblePinned.first, visiblePinned.second.bssid)
                        wm.enableNetwork(updatedPin.networkId, true)
                        wm.reconnect()
                        return@runCatching RecoveryOutcome.ReconnectedPinned(updatedPin)
                    }

                    val pinnedToTry = pinned.firstOrNull()
                    if (pinnedToTry != null) {
                        consecutiveFailures++
                        if (shouldCycleRadio(consecutiveFailures, now, lastRadioResetAt)) {
                            return@runCatching RecoveryOutcome.NeedsRadioReset(pinnedToTry)
                        }
                        wm.enableNetwork(pinnedToTry.networkId, true)
                        wm.reconnect()
                        return@runCatching RecoveryOutcome.ReconnectedPinned(pinnedToTry)
                    }

                    val saved = if (locGranted) runCatching { wm.configuredNetworks.orEmpty() }.getOrDefault(emptyList()) else emptyList()
                    if (saved.isEmpty()) return@runCatching RecoveryOutcome.Noop
                    consecutiveFailures++
                    if (shouldCycleRadio(consecutiveFailures, now, lastRadioResetAt)) {
                        return@runCatching RecoveryOutcome.NeedsRadioReset(null)
                    }
                    for (cfg in saved) {
                        wm.enableNetwork(cfg.networkId, false)
                    }
                    if (wm.reconnect()) RecoveryOutcome.ReconnectedFallback else RecoveryOutcome.Noop
                }.getOrElse {
                    Log.w(TAG, "wifi guard check failed", it)
                    RecoveryOutcome.Noop
                }
            }

        return when (action) {
            RecoveryOutcome.Noop -> false
            is RecoveryOutcome.Steered24 -> {
                recordRecovery(now)
                lastNotice = "Steered ${action.pin.ssid} off 5 GHz → 2.4 GHz (${action.pin.bssid})"
                true
            }
            is RecoveryOutcome.ReconnectedPinned -> {
                recordRecovery(now)
                lastNotice = "Reconnecting ${action.pin.ssid} on 2.4 GHz (${action.pin.bssid})"
                true
            }
            RecoveryOutcome.ReconnectedFallback -> {
                recordRecovery(now)
                lastNotice = "Triggered Wi-Fi reconnect"
                true
            }
            is RecoveryOutcome.NeedsRadioReset -> {
                val ok = cycleWifiRadio(action.pin)
                if (ok) {
                    recordRecovery(now)
                    lastNotice = "Reset wedged Wi-Fi radio & reconnecting"
                }
                ok
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun maybeUpdatePinnedBssid(
        wm: WifiManager,
        pin: PinnedWifi,
        newBssid: String?,
    ): PinnedWifi {
        if (newBssid.isNullOrBlank() || newBssid.equals(pin.bssid, ignoreCase = true)) return pin
        val cfg =
            WifiConfiguration().apply {
                networkId = pin.networkId
                SSID = "\"${pin.ssid}\""
                BSSID = newBssid
            }
        val updatedId = runCatching { wm.updateNetwork(cfg) }.getOrDefault(-1)
        if (updatedId < 0) return pin
        val updated = pin.copy(bssid = newBssid, networkId = updatedId)
        scope.launch {
            savePinned(pinned.filterNot { it.ssid == updated.ssid } + updated)
        }
        return updated
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private suspend fun cycleWifiRadio(preferred: PinnedWifi? = pinned.firstOrNull()): Boolean {
        val now = System.currentTimeMillis()
        lastRadioResetAt = now
        consecutiveFailures = 0
        val ok =
            withContext(Dispatchers.IO) {
                runCatching {
                    val wm = context.applicationContext.getSystemService(WifiManager::class.java) ?: return@runCatching false
                    wm.setWifiEnabled(false)
                    delay(RADIO_OFF_WAIT_MS)
                    val enabledOk = wm.setWifiEnabled(true)
                    delay(RADIO_ON_WAIT_MS)
                    if (preferred != null) {
                        wm.enableNetwork(preferred.networkId, true)
                    } else if (checkLocationPermission()) {
                        for (cfg in runCatching { wm.configuredNetworks.orEmpty() }.getOrDefault(emptyList())) {
                            wm.enableNetwork(cfg.networkId, false)
                        }
                    }
                    wm.reconnect()
                    enabledOk
                }.getOrElse {
                    Log.w(TAG, "wifi radio cycle failed", it)
                    false
                }
            }
        if (ok) {
            radioResetCount++
            prefs.edit { putInt(KEY_RADIO_RESET_COUNT, radioResetCount) }
        }
        return ok
    }

    private fun recordRecovery(now: Long) {
        lastAttemptAt = now
        recoveryCount++
        lastRecoveryAt = now
        prefs.edit {
            putInt(KEY_RECOVERY_COUNT, recoveryCount)
            putLong(KEY_LAST_RECOVERY, lastRecoveryAt)
        }
    }

    private fun loadPinned(): List<PinnedWifi> {
        val raw = prefs.getString(KEY_PINNED, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val ssid = o.optString("ssid").trim()
                    val bssid = o.optString("bssid").trim()
                    val netId = o.optInt("networkId", -1)
                    if (ssid.isNotEmpty() && bssid.isNotEmpty() && netId >= 0) {
                        add(PinnedWifi(ssid, bssid, netId))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun savePinned(list: List<PinnedWifi>) {
        pinned = list
        val arr = JSONArray()
        for (p in list) {
            arr.put(
                JSONObject()
                    .put("ssid", p.ssid)
                    .put("bssid", p.bssid)
                    .put("networkId", p.networkId),
            )
        }
        prefs.edit { putString(KEY_PINNED, arr.toString()) }
    }

    private sealed interface RecoveryOutcome {
        data object Noop : RecoveryOutcome

        data class Steered24(
            val pin: PinnedWifi,
        ) : RecoveryOutcome

        data class ReconnectedPinned(
            val pin: PinnedWifi,
        ) : RecoveryOutcome

        data object ReconnectedFallback : RecoveryOutcome

        data class NeedsRadioReset(
            val pin: PinnedWifi?,
        ) : RecoveryOutcome
    }

    data class ScanEntry(
        val ssid: String,
        val bssid: String,
        val freqMhz: Int,
        val rssi: Int,
        val capabilities: String = "",
    )

    companion object {
        private const val TAG = "wifi-guard"
        private const val PREFS_NAME = "wifi_guard"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_RECOVERY_COUNT = "recovery_count"
        private const val KEY_RADIO_RESET_COUNT = "radio_reset_count"
        private const val KEY_LAST_RECOVERY = "last_recovery_at"
        private const val KEY_PINNED = "pinned_24ghz"
        private const val CHECK_INTERVAL_MS = 15_000L
        private const val RETRY_BACKOFF_MS = 15_000L
        private const val RADIO_OFF_WAIT_MS = 2_500L
        private const val RADIO_ON_WAIT_MS = 3_500L
        const val RADIO_RESET_FAIL_THRESHOLD = 2
        const val RADIO_RESET_COOLDOWN_MS = 120_000L

        private val ACTIVE_HANDSHAKE_STATES =
            setOf(
                SupplicantState.ASSOCIATING,
                SupplicantState.ASSOCIATED,
                SupplicantState.FOUR_WAY_HANDSHAKE,
                SupplicantState.GROUP_HANDSHAKE,
            )

        fun is24Ghz(freqMhz: Int): Boolean = freqMhz in 2400..2500

        fun is5Ghz(freqMhz: Int): Boolean = freqMhz >= 4900

        fun stripSsidQuotes(raw: String?): String {
            val s = raw?.trim().orEmpty()
            return if (s.length >= 2 && s.startsWith('"') && s.endsWith('"')) s.substring(1, s.length - 1) else s
        }

        fun best24Ghz(
            scans: List<ScanEntry>,
            ssid: String,
        ): ScanEntry? =
            scans.filter { it.ssid == ssid && is24Ghz(it.freqMhz) && it.bssid.isNotEmpty() }
                .maxByOrNull { it.rssi }

        fun shouldCycleRadio(
            consecutiveFailures: Int,
            nowMs: Long,
            lastRadioResetAtMs: Long,
        ): Boolean =
            consecutiveFailures >= RADIO_RESET_FAIL_THRESHOLD &&
                (lastRadioResetAtMs == 0L || nowMs - lastRadioResetAtMs >= RADIO_RESET_COOLDOWN_MS)

        fun summarizeNearby(
            scans: List<ScanEntry>,
            pinnedBySsid: Map<String, PinnedWifi>,
            savedByOthers: Set<String>,
        ): List<NearbyWifi> =
            scans.filter { it.ssid.isNotEmpty() }
                .groupBy { it.ssid }
                .map { (ssid, entries) ->
                    val best24 = entries.filter { is24Ghz(it.freqMhz) && it.bssid.isNotEmpty() }.maxByOrNull { it.rssi }
                    val has5 = entries.any { is5Ghz(it.freqMhz) }
                    val isOpen = entries.none { cap -> cap.capabilities.contains("WPA") || cap.capabilities.contains("WEP") || cap.capabilities.contains("SAE") }
                    NearbyWifi(
                        ssid = ssid,
                        best24Bssid = best24?.bssid,
                        best24FreqMhz = best24?.freqMhz ?: 0,
                        best24Rssi = best24?.rssi ?: -100,
                        has5Ghz = has5,
                        isOpen = isOpen,
                        pinned = pinnedBySsid[ssid],
                        ownedBySystemSettings = ssid in savedByOthers,
                    )
                }
                .sortedWith(
                    compareByDescending<NearbyWifi> { it.pinned != null }
                        .thenByDescending { it.ownedBySystemSettings }
                        .thenByDescending { it.best24Bssid != null }
                        .thenByDescending { it.best24Rssi },
                )
    }
}
