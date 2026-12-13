package dev.omalauncher

import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import dev.omalauncher.net.httpGet
import dev.omalauncher.net.openHttp
import dev.omalauncher.system.installerOf
import dev.omalauncher.system.openUrl
import dev.omalauncher.system.postNotification
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException

/** An install an F-Droid client made never asks GitHub: F-Droid ships each release some days later and updates it itself. */
class LauncherUpdates(
    private val context: Context,
) {
    private val fromFdroid = installerOf(context) in FDROID_CLIENTS
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = MainScope()
    private var checkedAt = 0L

    private var page: String? = null
    private var upstreamPage: String? = null

    var available by mutableStateOf(false)
        private set

    var checking by mutableStateOf(false)
        private set

    val failed = false

    var version by mutableStateOf<String?>(null)
        private set

    var upstreamVersion by mutableStateOf<String?>(null)
        private set

    var merging by mutableStateOf(false)
        private set

    var mergeQueued by mutableStateOf(false)
        private set

    var mergeError by mutableStateOf<String?>(null)
        private set

    var hasSyncToken by mutableStateOf(!prefs.getString(KEY_SYNC_TOKEN, null).isNullOrBlank())
        private set

    fun saveSyncToken(token: String) {
        val clean = token.trim()
        prefs.edit {
            if (clean.isEmpty()) remove(KEY_SYNC_TOKEN) else putString(KEY_SYNC_TOKEN, clean)
        }
        hasSyncToken = clean.isNotEmpty()
        mergeError = null
    }

    fun check(force: Boolean = false) {
        if (fromFdroid || checking) return
        if (!force && System.currentTimeMillis() - checkedAt < CHECK_EVERY) return
        checking = true
        scope.launch {
            try {
                val forkResult =
                    runCatching {
                        val json = withContext(Dispatchers.IO) { String(httpGet(RELEASES)) }
                        newerRelease(json, BuildConfig.VERSION_NAME)
                    }.getOrNull()
                page = forkResult?.second
                version = forkResult?.first
                available = forkResult != null

                val upstreamResult =
                    if (hasSyncToken) {
                        val baseline = forkResult?.first ?: BuildConfig.VERSION_NAME
                        runCatching {
                            val json = withContext(Dispatchers.IO) { String(httpGet(UPSTREAM_RELEASES)) }
                            newerRelease(json, baseline)
                        }.getOrNull()
                    } else {
                        null
                    }
                upstreamVersion = upstreamResult?.first
                upstreamPage = upstreamResult?.second

                forkResult?.first?.let { v -> notifyOnce(KEY_NOTIFIED_FORK, v, fork = true) }
                if (hasSyncToken) upstreamResult?.first?.let { v -> notifyOnce(KEY_NOTIFIED_UPSTREAM, v, fork = false) }
                checkedAt = System.currentTimeMillis()
            } catch (e: Exception) {
                Log.w(TAG, "checking GitHub for a release failed", e)
            } finally {
                checking = false
            }
        }
    }

    private fun notifyOnce(
        prefKey: String,
        foundVersion: String,
        fork: Boolean,
    ) {
        if (prefs.getString(prefKey, null) == foundVersion) return
        val title =
            context.getString(
                if (fork) R.string.settings_launcher_notify_fork_title else R.string.settings_launcher_notify_upstream_title,
                foundVersion,
            )
        val body =
            context.getString(
                if (fork) R.string.settings_launcher_notify_fork_body else R.string.settings_launcher_notify_upstream_body,
            )
        if (context.postNotification(NOTIFY_CHANNEL, context.getString(R.string.settings_launcher_updates), title, body)) {
            prefs.edit { putString(prefKey, foundVersion) }
        }
    }

    fun triggerUpstreamMerge() {
        val token = prefs.getString(KEY_SYNC_TOKEN, null)?.trim().orEmpty()
        if (token.isEmpty() || merging) return
        merging = true
        mergeQueued = false
        mergeError = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { dispatchWorkflow(token) }
                mergeQueued = true
            } catch (e: Exception) {
                Log.w(TAG, "triggering GitHub Actions merge failed", e)
                mergeError = e.message ?: e.toString()
            } finally {
                merging = false
            }
        }
    }

    fun openWorkflows() {
        val url = upstreamPage?.takeIf { !mergeQueued && !hasSyncToken } ?: WORKFLOWS_URL
        if (!context.openUrl(url)) Log.w(TAG, "no app opens $url")
    }

    @Suppress("UNUSED_PARAMETER")
    fun start(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val target = page ?: return
        if (!context.openUrl(target)) Log.w(TAG, "no app opens $target")
    }

    @Suppress("UNUSED_PARAMETER")
    fun onResult(resultCode: Int) {}

    private fun dispatchWorkflow(token: String) {
        val conn = openHttp(DISPATCH_URL, connectTimeout = 10_000, readTimeout = 20_000)
        conn.requestMethod = "POST"
        conn.useCaches = false
        conn.doOutput = true
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        try {
            val payload = """{"ref":"$FORK_BRANCH"}""".toByteArray(Charsets.UTF_8)
            conn.outputStream.use { it.write(payload) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = runCatching { conn.errorStream?.bufferedReader()?.readText()?.take(200) }.getOrNull().orEmpty()
                throw IOException("GitHub API HTTP $code${if (err.isNotBlank()) ": $err" else ""}")
            }
        } finally {
            conn.disconnect()
        }
    }

    internal companion object {
        const val TAG = "LauncherUpdates"
        const val FORK_REPO = "Charbax/Omalauncher-For-PlanetComputers"
        const val FORK_BRANCH = "planet"
        const val RELEASES = "https://api.github.com/repos/$FORK_REPO/releases?per_page=20"
        const val UPSTREAM_RELEASES = "https://api.github.com/repos/SimonSchubert/omalauncher/releases?per_page=20"
        const val DISPATCH_URL = "https://api.github.com/repos/$FORK_REPO/actions/workflows/sync-upstream.yml/dispatches"
        const val WORKFLOWS_URL = "https://github.com/$FORK_REPO/actions/workflows/sync-upstream.yml"
        const val CHECK_EVERY = 60 * 60_000L

        private const val PREFS_NAME = "launcher_updates"
        private const val KEY_SYNC_TOKEN = "github_sync_token"
        private const val KEY_NOTIFIED_FORK = "notified_fork_version"
        private const val KEY_NOTIFIED_UPSTREAM = "notified_upstream_version"
        private const val NOTIFY_CHANNEL = "launcher_updates"

        val FDROID_CLIENTS = setOf("org.fdroid.fdroid", "org.fdroid.basic", "com.looker.droidify", "com.machiav3lli.fdroid")

        private val TAG_VERSION = Regex("""v(\d+(?:\.\d+)*)""")

        /** GitHub releases also hold drafts, pre-releases and tags that aren't the app's, like mesa-zink-…; the app's are like v1.5.0. */
        fun newerRelease(
            json: String,
            current: String,
        ): Pair<String, String>? {
            val releases = JSONArray(json)
            val versions =
                (0 until releases.length()).mapNotNull { i ->
                    val r = releases.getJSONObject(i)
                    if (r.optBoolean("draft") || r.optBoolean("prerelease")) return@mapNotNull null
                    val version = TAG_VERSION.matchEntire(r.optString("tag_name"))?.groupValues?.get(1) ?: return@mapNotNull null
                    version to r.optString("html_url")
                }
            return versions
                .filter { compareVersions(it.first, current) > 0 }
                .maxWithOrNull { a, b -> compareVersions(a.first, b.first) }
        }

        fun compareVersions(
            a: String,
            b: String,
        ): Int {
            val left = a.split('.').map { it.toIntOrNull() ?: 0 }
            val right = b.split('.').map { it.toIntOrNull() ?: 0 }
            val n = maxOf(left.size, right.size)
            for (i in 0 until n) {
                val d = (left.getOrNull(i) ?: 0) - (right.getOrNull(i) ?: 0)
                if (d != 0) return d
            }
            return 0
        }
    }
}
