package dev.omalauncher.system

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import dev.omalauncher.Runtime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ShortcutTarget(
    val id: String,
    val label: String,
    val subtitle: String,
)

class ShortcutBindings(
    private val context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var bindings by mutableStateOf(load())
        private set

    fun bind(
        letter: Char,
        targetId: String,
    ) {
        val key = letter.uppercaseChar()
        if (key !in ALLOWED_KEYS) return
        val next = bindings.toMutableMap().apply { put(key, targetId) }.toSortedMap()
        save(next)
    }

    fun remove(letter: Char) {
        val key = letter.uppercaseChar()
        if (key !in bindings) return
        val next = bindings.toMutableMap().apply { remove(key) }.toSortedMap()
        save(next)
    }

    fun resetDefaults() {
        save(DEFAULT_BINDINGS.toSortedMap())
    }

    fun launch(
        letter: Char,
        runtime: Runtime,
    ): Boolean {
        val target = bindings[letter.uppercaseChar()] ?: return false
        return when {
            target == TARGET_TERMINAL -> {
                runtime.workspaces.spawnWindow(null)
                true
            }
            target.startsWith(PREFIX_AGENT) -> {
                val bin = target.removePrefix(PREFIX_AGENT)
                val installed = runtime.agents.installed.firstOrNull { it.bin == bin } ?: return false
                runtime.workspaces.spawnWindow(installed.bin)
                true
            }
            target.startsWith(PREFIX_ANDROID) -> {
                val pkg = target.removePrefix(PREFIX_ANDROID)
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return false
                runCatching { context.startActivity(launch) }.isSuccess
            }
            else -> false
        }
    }

    suspend fun loadTargets(runtime: Runtime): List<ShortcutTarget> =
        withContext(Dispatchers.IO) {
            val out = ArrayList<ShortcutTarget>()
            out.add(ShortcutTarget(TARGET_TERMINAL, "New Terminal", "Arch Linux shell"))
            for (agent in runtime.agents.installed) {
                out.add(ShortcutTarget("$PREFIX_AGENT${agent.bin}", agent.name, agent.bin))
            }
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val seen = HashSet<String>()
            val apps =
                pm.queryIntentActivities(intent, 0).mapNotNull { info ->
                    val appInfo = info.activityInfo?.applicationInfo ?: return@mapNotNull null
                    val pkg = appInfo.packageName
                    if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
                    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg).ifBlank { pkg }
                    ShortcutTarget("$PREFIX_ANDROID$pkg", label, pkg)
                }.sortedBy { it.label.lowercase() }
            out.addAll(apps)
            out
        }

    fun describe(
        targetId: String,
        runtime: Runtime,
    ): String =
        when {
            targetId == TARGET_TERMINAL -> "New Terminal"
            targetId.startsWith(PREFIX_AGENT) -> {
                val bin = targetId.removePrefix(PREFIX_AGENT)
                runtime.agents.installed.firstOrNull { it.bin == bin }?.name ?: bin
            }
            targetId.startsWith(PREFIX_ANDROID) -> {
                val pkg = targetId.removePrefix(PREFIX_ANDROID)
                runCatching {
                    val pm = context.packageManager
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
            }
            else -> targetId
        }

    private fun load(): Map<Char, String> {
        if (!prefs.contains(KEY_SEEDED)) {
            val defaults = DEFAULT_BINDINGS.toSortedMap()
            persist(defaults)
            return defaults
        }
        return parseSerialized(prefs.getString(KEY_MAP, "").orEmpty())
    }

    private fun save(next: Map<Char, String>) {
        bindings = next
        persist(next)
    }

    private fun persist(next: Map<Char, String>) {
        prefs.edit {
            putBoolean(KEY_SEEDED, true)
            putString(KEY_MAP, serialize(next))
        }
    }

    companion object {
        private const val PREFS_NAME = "shortcut_bindings"
        private const val KEY_SEEDED = "seeded"
        private const val KEY_MAP = "bindings"
        const val TARGET_TERMINAL = "builtin:terminal"
        const val PREFIX_AGENT = "agent:"
        const val PREFIX_ANDROID = "android:"

        val ALLOWED_KEYS: List<Char> = ('A'..'Z').filter { it != 'F' && it != 'W' }

        val DEFAULT_BINDINGS: Map<Char, String> =
            linkedMapOf(
                'C' to "${PREFIX_AGENT}claude",
                'G' to "${PREFIX_AGENT}agy",
                'N' to TARGET_TERMINAL,
                'X' to "${PREFIX_AGENT}codex",
            )

        fun serialize(map: Map<Char, String>): String =
            map.entries
                .sortedBy { it.key }
                .joinToString("\n") { "${it.key}=${it.value}" }

        fun parseSerialized(raw: String): Map<Char, String> {
            val out = sortedMapOf<Char, String>()
            for (line in raw.lineSequence()) {
                val sep = line.indexOf('=')
                if (sep != 1) continue
                val key = line[0].uppercaseChar()
                val value = line.substring(2).trim()
                if (key in ALLOWED_KEYS && value.isNotEmpty()) out[key] = value
            }
            return out
        }
    }
}
