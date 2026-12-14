package dev.omalauncher

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.net.toUri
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
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection

/** An install an F-Droid client made never asks GitHub: F-Droid ships each release some days later and updates it itself. */
class LauncherUpdates(
    private val context: Context,
) {
    data class ReleaseInfo(
        val version: String,
        val htmlUrl: String,
        val apkUrl: String?,
    )

    private val fromFdroid = installerOf(context) in FDROID_CLIENTS
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = MainScope()
    private var checkedAt = 0L

    private var page: String? = null
    private var apkUrl: String? = null
    private var upstreamPage: String? = null

    var available by mutableStateOf(false)
        private set

    var checking by mutableStateOf(false)
        private set

    var downloading by mutableStateOf(false)
        private set

    var downloadProgress by mutableStateOf<Int?>(null)
        private set

    var downloadError by mutableStateOf<String?>(null)
        private set

    val failed = false

    var version by mutableStateOf<String?>(null)
        private set

    val canOpenReleaseNotes get() = page != null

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
                        newerReleaseInfo(json, BuildConfig.VERSION_NAME)
                    }.getOrNull()
                page = forkResult?.htmlUrl
                apkUrl = forkResult?.apkUrl
                version = forkResult?.version
                available = forkResult != null

                val upstreamResult =
                    if (hasSyncToken) {
                        val baseline = forkResult?.version ?: BuildConfig.VERSION_NAME
                        runCatching {
                            val json = withContext(Dispatchers.IO) { String(httpGet(UPSTREAM_RELEASES)) }
                            newerRelease(json, baseline)
                        }.getOrNull()
                    } else {
                        null
                    }
                upstreamVersion = upstreamResult?.first
                upstreamPage = upstreamResult?.second

                forkResult?.version?.let { v -> notifyOnce(KEY_NOTIFIED_FORK, v, fork = true) }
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

    fun openReleaseNotes() {
        val target = page ?: return
        if (!context.openUrl(target)) Log.w(TAG, "no app opens $target")
    }

    @Suppress("UNUSED_PARAMETER")
    fun start(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        if (downloading) return
        val url = apkUrl
        val ver = version
        if (url == null || ver == null) {
            openReleaseNotes()
            return
        }
        downloadError = null
        if (!context.packageManager.canRequestPackageInstalls()) {
            downloadError = context.getString(R.string.settings_launcher_allow_install)
            val intent =
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return
        }
        downloading = true
        downloadProgress = 0
        scope.launch {
            try {
                val apkFile = withContext(Dispatchers.IO) { downloadApk(url, ver) { pct -> scope.launch { downloadProgress = pct } } }
                launchInstaller(apkFile)
            } catch (e: Exception) {
                Log.w(TAG, "downloading APK update failed", e)
                downloadError = e.message ?: context.getString(R.string.settings_launcher_update_failed)
            } finally {
                downloading = false
                downloadProgress = null
            }
        }
    }

    private fun downloadApk(
        url: String,
        targetVersion: String,
        onProgress: (Int) -> Unit,
    ): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val finalFile = File(dir, "Omalauncher-For-PlanetComputers-v$targetVersion.apk")
        val tmpFile = File(dir, "Omalauncher-For-PlanetComputers-v$targetVersion.apk.tmp")
        dir.listFiles().orEmpty().filter { it != finalFile && it != tmpFile }.forEach { runCatching { it.delete() } }

        var currentUrl = url
        var redirects = 0
        var conn: HttpURLConnection
        while (true) {
            conn = openHttp(currentUrl, connectTimeout = 15_000, readTimeout = 60_000)
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: throw IOException("Redirect without Location")
                conn.disconnect()
                if (++redirects > 6) throw IOException("Too many redirects")
                currentUrl = loc
                continue
            }
            if (code != 200) {
                conn.disconnect()
                throw IOException("HTTP $code downloading update")
            }
            break
        }
        try {
            val total = conn.contentLengthLong
            var readTotal = 0L
            var lastPct = -1
            conn.inputStream.use { input ->
                tmpFile.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        readTotal += n
                        if (total > 0) {
                            val pct = ((readTotal * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            throw e
        } finally {
            conn.disconnect()
        }
        if (finalFile.exists()) finalFile.delete()
        if (!tmpFile.renameTo(finalFile)) throw IOException("Could not save downloaded APK")
        return finalFile
    }

    private fun launchInstaller(apkFile: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", apkFile)
        val intent =
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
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
        private const val APK_MIME = "application/vnd.android.package-archive"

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
        ): Pair<String, String>? = newerReleaseInfo(json, current)?.let { it.version to it.htmlUrl }

        fun newerReleaseInfo(
            json: String,
            current: String,
        ): ReleaseInfo? {
            val releases = JSONArray(json)
            val versions =
                (0 until releases.length()).mapNotNull { i ->
                    val r = releases.getJSONObject(i)
                    if (r.optBoolean("draft") || r.optBoolean("prerelease")) return@mapNotNull null
                    val version = TAG_VERSION.matchEntire(r.optString("tag_name"))?.groupValues?.get(1) ?: return@mapNotNull null
                    val assets = r.optJSONArray("assets")
                    var apk: String? = null
                    if (assets != null) {
                        for (j in 0 until assets.length()) {
                            val asset = assets.optJSONObject(j) ?: continue
                            val name = asset.optString("name")
                            val dl = asset.optString("browser_download_url")
                            if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://")) {
                                apk = dl
                                break
                            }
                        }
                    }
                    ReleaseInfo(version, r.optString("html_url"), apk)
                }
            return versions
                .filter { compareVersions(it.version, current) > 0 }
                .maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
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
