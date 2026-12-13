package dev.omalauncher.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import dev.omalauncher.widgets.lang.Num
import dev.omalauncher.widgets.lang.Obj
import dev.omalauncher.widgets.lang.Value
import dev.omalauncher.widgets.lang.bool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SleepableApp(
    val packageName: String,
    val label: String,
    val system: Boolean,
)

class BackgroundSleeper(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val activityManager = context.getSystemService(ActivityManager::class.java)

    var enabled by mutableStateOf(prefs.getBoolean(KEY_ENABLED, true))
        private set

    var autoRunOnLaunch by mutableStateOf(prefs.getBoolean(KEY_AUTO_RUN, true))
        private set

    var excludedPackages by mutableStateOf(prefs.getStringSet(KEY_EXCLUDED, emptySet()).orEmpty().toSet())
        private set

    var running by mutableStateOf(false)
        private set

    var lastRunAt by mutableLongStateOf(prefs.getLong(KEY_LAST_RUN_AT, 0L))
        private set

    var lastSleptCount by mutableIntStateOf(prefs.getInt(KEY_LAST_COUNT, 0))
        private set

    var lastFreedMb by mutableIntStateOf(prefs.getInt(KEY_LAST_FREED_MB, 0))
        private set

    private var lastAutoAttemptAt = 0L

    private val updatesFlow = MutableStateFlow(buildValue())

    fun updates(): Flow<Value> = updatesFlow.asStateFlow()

    fun value(): Value = buildValue()

    fun updateEnabled(on: Boolean) {
        if (enabled == on) return
        enabled = on
        prefs.edit { putBoolean(KEY_ENABLED, on) }
        publish()
        if (on) sleepNow()
    }

    fun updateAutoRunOnLaunch(on: Boolean) {
        if (autoRunOnLaunch == on) return
        autoRunOnLaunch = on
        prefs.edit { putBoolean(KEY_AUTO_RUN, on) }
        publish()
    }

    fun setExcluded(
        packageName: String,
        excluded: Boolean,
    ) {
        val next = if (excluded) excludedPackages + packageName else excludedPackages - packageName
        if (next == excludedPackages) return
        excludedPackages = next
        prefs.edit { putStringSet(KEY_EXCLUDED, next) }
        publish()
    }

    fun toggleExcluded(packageName: String) = setExcluded(packageName, packageName !in excludedPackages)

    fun control(action: String) {
        when (action) {
            "toggle" -> updateEnabled(!enabled)
            "on" -> updateEnabled(true)
            "off" -> updateEnabled(false)
            "run" -> sleepNow()
            "auto" -> updateAutoRunOnLaunch(!autoRunOnLaunch)
        }
    }

    fun onLauncherVisible() {
        val now = System.currentTimeMillis()
        if (!shouldAutoRun(enabled, autoRunOnLaunch, lastAutoAttemptAt, now)) return
        val initial = lastAutoAttemptAt == 0L
        lastAutoAttemptAt = now
        scope.launch {
            if (initial) delay(INITIAL_DELAY_MS)
            if (enabled && autoRunOnLaunch) runSleep()
        }
    }

    fun sleepNow() {
        scope.launch { runSleep() }
    }

    suspend fun loadApps(): List<SleepableApp> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val activeImes = enabledImePackages()
            val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(launchIntent, 0)
            val byPkg = LinkedHashMap<String, SleepableApp>()
            for (info in resolved) {
                val appInfo = info.activityInfo?.applicationInfo ?: continue
                val pkg = appInfo.packageName
                if (pkg in byPkg || isProtectedPackage(pkg, context.packageName, activeImes)) continue
                val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg).ifBlank { pkg }
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                byPkg[pkg] = SleepableApp(pkg, label, isSystem)
            }
            byPkg.values.sortedBy { it.label.lowercase() }
        }

    private suspend fun runSleep() {
        if (running) return
        running = true
        publish()
        try {
            val result =
                withContext(Dispatchers.IO) {
                    val targets = collectTargets()
                    val before = availableMemoryBytes()
                    for (pkg in targets) {
                        runCatching { activityManager.killBackgroundProcesses(pkg) }
                    }
                    if (targets.isNotEmpty()) delay(RECLAIM_SETTLE_MS)
                    val after = availableMemoryBytes()
                    val freedMb = ((after - before) / BYTES_PER_MB).coerceAtLeast(0L).toInt()
                    targets.size to freedMb
                }
            val now = System.currentTimeMillis()
            lastRunAt = now
            lastSleptCount = result.first
            lastFreedMb = result.second
            prefs.edit {
                putLong(KEY_LAST_RUN_AT, now)
                putInt(KEY_LAST_COUNT, result.first)
                putInt(KEY_LAST_FREED_MB, result.second)
            }
        } finally {
            running = false
            publish()
        }
    }

    private fun collectTargets(): Set<String> {
        val pm = context.packageManager
        val activeImes = enabledImePackages()
        val candidates = LinkedHashSet<String>()
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (info in pm.queryIntentActivities(launchIntent, 0)) {
            info.activityInfo?.packageName?.let(candidates::add)
        }
        val installed = runCatching { pm.getInstalledApplications(PackageManager.GET_META_DATA) }.getOrDefault(emptyList())
        for (app in installed) {
            if ((app.flags and ApplicationInfo.FLAG_SYSTEM) == 0) candidates.add(app.packageName)
        }
        return filterTargetPackages(candidates, context.packageName, activeImes, excludedPackages)
    }

    private fun enabledImePackages(): Set<String> =
        runCatching {
            val imm = context.getSystemService(InputMethodManager::class.java)
            imm?.enabledInputMethodList?.mapTo(HashSet()) { it.packageName }.orEmpty()
        }.getOrDefault(emptySet())

    private fun availableMemoryBytes(): Long {
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        return info.availMem
    }

    private fun publish() {
        updatesFlow.value = buildValue()
    }

    private fun buildValue(): Value =
        Obj(
            mapOf(
                "enabled" to bool(enabled),
                "auto" to bool(autoRunOnLaunch),
                "running" to bool(running),
                "excluded" to Num(excludedPackages.size.toDouble()),
                "lastCount" to Num(lastSleptCount.toDouble()),
                "lastFreedMb" to Num(lastFreedMb.toDouble()),
                "lastRunAt" to Num((lastRunAt / 1000L).toDouble()),
            ),
        )

    companion object {
        private const val PREFS_NAME = "background_sleeper"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_AUTO_RUN = "auto_run"
        private const val KEY_EXCLUDED = "excluded"
        private const val KEY_LAST_RUN_AT = "last_run_at"
        private const val KEY_LAST_COUNT = "last_count"
        private const val KEY_LAST_FREED_MB = "last_freed_mb"
        private const val INITIAL_DELAY_MS = 1500L
        private const val RECLAIM_SETTLE_MS = 150L
        private const val BYTES_PER_MB = 1024L * 1024L
        internal const val AUTO_COOLDOWN_MS = 60_000L

        private val PROTECTED_EXACT =
            setOf(
                "android",
                "com.android.systemui",
                "com.android.settings",
                "com.android.phone",
                "com.android.server.telecom",
                "com.android.dialer",
                "com.google.android.dialer",
                "com.android.contacts",
                "com.google.android.contacts",
                "com.android.deskclock",
                "com.google.android.deskclock",
                "com.android.bluetooth",
                "com.android.nfc",
                "com.android.se",
                "com.android.networkstack",
                "com.google.android.gms",
                "com.google.android.gsf",
                "com.gemini.keyboard",
            )

        private val PROTECTED_PREFIXES =
            listOf(
                "com.android.providers.",
                "com.android.inputmethod.",
                "com.mediatek.",
            )

        fun isProtectedPackage(
            packageName: String,
            ownPackage: String,
            activeImePackages: Set<String>,
        ): Boolean =
            packageName == ownPackage ||
                packageName in activeImePackages ||
                packageName in PROTECTED_EXACT ||
                PROTECTED_PREFIXES.any { packageName.startsWith(it) }

        fun filterTargetPackages(
            candidates: Set<String>,
            ownPackage: String,
            activeImePackages: Set<String>,
            excludedPackages: Set<String>,
        ): Set<String> =
            candidates.filterTo(LinkedHashSet()) { pkg ->
                pkg !in excludedPackages && !isProtectedPackage(pkg, ownPackage, activeImePackages)
            }

        fun shouldAutoRun(
            enabled: Boolean,
            autoRunOnLaunch: Boolean,
            lastAttemptAt: Long,
            nowMs: Long,
        ): Boolean = enabled && autoRunOnLaunch && (lastAttemptAt == 0L || nowMs - lastAttemptAt >= AUTO_COOLDOWN_MS)
    }
}
