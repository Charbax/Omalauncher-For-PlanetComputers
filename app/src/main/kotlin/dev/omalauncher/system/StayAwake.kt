package dev.omalauncher.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import dev.omalauncher.R
import dev.omalauncher.ScreenAgent
import dev.omalauncher.widgets.lang.Obj
import dev.omalauncher.widgets.lang.Str
import dev.omalauncher.widgets.lang.Value
import dev.omalauncher.widgets.lang.bool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StayAwake(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val canWakeLock = context.declares(Manifest.permission.WAKE_LOCK)

    var enabled by mutableStateOf(prefs.getBoolean(KEY_ENABLED, false))
        private set

    var backgroundHold by mutableStateOf(false)
        private set

    var blackout by mutableStateOf(false)
        private set

    var toastText by mutableStateOf<String?>(null)
        private set

    var toastKind by mutableStateOf(ToastKind.Neutral)
        private set

    var toastSeq by mutableLongStateOf(0L)
        private set

    val keepScreenOn: Boolean
        get() = enabled || blackout

    val holdingLocks: Boolean
        get() = enabled || backgroundHold || blackout

    private var cpuLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var guardJob: Job? = null
    private var toastJob: Job? = null

    private val lockFlow = MutableStateFlow(false)
    val wakeLockActive: StateFlow<Boolean> = lockFlow.asStateFlow()

    private val updatesFlow = MutableStateFlow(buildValue())

    init {
        if (enabled) syncLocks()
    }

    fun updates(): Flow<Value> = updatesFlow.asStateFlow()

    fun value(): Value = buildValue()

    fun toggle() {
        if (enabled) {
            setDefault()
        } else {
            setStayAwake()
        }
    }

    fun setStayAwake() {
        blackout = false
        backgroundHold = false
        enabled = true
        prefs.edit { putBoolean(KEY_ENABLED, true) }
        syncLocks()
        showToast(context.getString(R.string.awake_toast_on), ToastKind.Awake)
        publish()
    }

    fun setDefault() {
        blackout = false
        backgroundHold = false
        enabled = false
        prefs.edit { putBoolean(KEY_ENABLED, false) }
        syncLocks()
        showToast(context.getString(R.string.awake_toast_default), ToastKind.Neutral)
        publish()
    }

    fun displayOff() {
        if (blackout) {
            wakeFromBlackout()
            return
        }
        backgroundHold = true
        syncLocks()
        if (ScreenAgent.on && ScreenAgent.lock()) {
            showToast(context.getString(R.string.awake_toast_display_off), ToastKind.DisplayOff)
            publish()
            return
        }
        blackout = true
        showToast(context.getString(R.string.awake_toast_blackout), ToastKind.DisplayOff)
        publish()
    }

    fun toggleBlackout() {
        if (blackout) {
            wakeFromBlackout()
        } else {
            backgroundHold = true
            blackout = true
            syncLocks()
            showToast(context.getString(R.string.awake_toast_blackout), ToastKind.DisplayOff)
            publish()
        }
    }

    fun wakeFromBlackout(): Boolean {
        if (!blackout) return false
        blackout = false
        if (!enabled) {
            backgroundHold = false
            syncLocks()
        }
        showToast(
            if (enabled) context.getString(R.string.awake_toast_on) else context.getString(R.string.awake_toast_woke),
            if (enabled) ToastKind.Awake else ToastKind.Neutral,
        )
        publish()
        return true
    }

    fun onLauncherVisible() {
        if (!enabled && backgroundHold && !blackout) {
            backgroundHold = false
            syncLocks()
        }
        publish()
    }

    fun openBatterySettings() {
        val intent =
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openScreenLockSettings() {
        runCatching { context.startActivity(ScreenAgent.settings()) }
    }

    fun control(action: String) {
        when (action) {
            "toggle" -> toggle()
            "on" -> setStayAwake()
            "off", "default" -> setDefault()
            "screen_off" -> displayOff()
            "blackout" -> toggleBlackout()
            "battery" -> openBatterySettings()
            "lock_setup" -> openScreenLockSettings()
        }
    }

    fun isBatteryUnrestricted(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
    }

    fun publish() {
        updatesFlow.value = buildValue()
    }

    private fun showToast(
        message: String,
        kind: ToastKind,
    ) {
        toastText = message
        toastKind = kind
        toastSeq++
        toastJob?.cancel()
        toastJob =
            scope.launch {
                delay(TOAST_DURATION_MS)
                toastText = null
            }
    }

    private fun syncLocks() {
        if (holdingLocks && canWakeLock) {
            acquireLocks()
            startGuard()
        } else {
            stopGuard()
            releaseLocks()
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireLocks() {
        if (!canWakeLock) return
        runCatching {
            val pm = context.getSystemService(PowerManager::class.java)
            if (pm != null) {
                val lock =
                    cpuLock ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, CPU_LOCK_TAG).apply {
                        setReferenceCounted(false)
                        cpuLock = this
                    }
                lock.acquire(LOCK_RENEW_WINDOW_MS)
            }
        }.onFailure { Log.w(TAG, "acquiring CPU wake lock failed", it) }

        runCatching {
            val wm = context.applicationContext.getSystemService(WifiManager::class.java)
            if (wm != null) {
                val lock =
                    wifiLock ?: run {
                        @Suppress("DEPRECATION")
                        val mode =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                            } else {
                                WifiManager.WIFI_MODE_FULL_HIGH_PERF
                            }
                        wm.createWifiLock(mode, WIFI_LOCK_TAG).apply {
                            setReferenceCounted(false)
                            wifiLock = this
                        }
                    }
                if (!lock.isHeld) lock.acquire()
            }
        }.onFailure { Log.w(TAG, "acquiring Wi-Fi lock failed", it) }

        lockFlow.value = cpuLock?.isHeld == true
    }

    private fun releaseLocks() {
        runCatching { if (cpuLock?.isHeld == true) cpuLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        lockFlow.value = false
    }

    private fun startGuard() {
        if (guardJob != null) return
        guardJob =
            scope.launch {
                while (isActive && holdingLocks) {
                    delay(GUARD_INTERVAL_MS)
                    if (!holdingLocks) break
                    if (shouldReleaseForLowBattery(batteryPercent(), isCharging())) {
                        enabled = false
                        backgroundHold = false
                        blackout = false
                        prefs.edit { putBoolean(KEY_ENABLED, false) }
                        releaseLocks()
                        showToast(context.getString(R.string.awake_toast_low_battery), ToastKind.Neutral)
                        publish()
                        break
                    }
                    acquireLocks()
                }
                guardJob = null
            }
    }

    private fun stopGuard() {
        guardJob?.cancel()
        guardJob = null
    }

    private fun batteryPercent(): Int {
        val intent = runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull() ?: return 100
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) (level * 100) / scale else 100
    }

    private fun isCharging(): Boolean {
        val intent = runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull() ?: return false
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun buildValue(): Value {
        val mode =
            when {
                blackout -> "blackout"
                backgroundHold && !enabled -> "display_off"
                enabled -> "awake"
                else -> "default"
            }
        return Obj(
            mapOf(
                "enabled" to bool(enabled),
                "mode" to Str(mode),
                "blackout" to bool(blackout),
                "wakeLock" to bool(lockFlow.value),
                "lidSafe" to bool(canWakeLock && isBatteryUnrestricted()),
                "screenLock" to bool(ScreenAgent.on),
                "batteryUnrestricted" to bool(isBatteryUnrestricted()),
            ),
        )
    }

    enum class ToastKind { Awake, DisplayOff, Neutral }

    companion object {
        private const val TAG = "stay-awake"
        private const val PREFS_NAME = "stay_awake"
        private const val KEY_ENABLED = "enabled"
        private const val CPU_LOCK_TAG = "omalauncher:agents"
        private const val WIFI_LOCK_TAG = "omalauncher:agents-wifi"
        private const val TOAST_DURATION_MS = 2_600L
        private const val LOCK_RENEW_WINDOW_MS = 4 * 60 * 60_000L
        private const val GUARD_INTERVAL_MS = 15 * 60_000L
        const val LOW_BATTERY_CUTOFF = 15

        fun shouldReleaseForLowBattery(
            percent: Int,
            charging: Boolean,
        ): Boolean = !charging && percent in 1..LOW_BATTERY_CUTOFF
    }
}
