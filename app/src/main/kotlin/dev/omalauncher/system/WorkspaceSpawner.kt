package dev.omalauncher.system

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import androidx.core.content.edit
import dev.omalauncher.Runtime
import dev.omalauncher.linux.shellQuote
import dev.omalauncher.ui.ImmersiveMode
import dev.omalauncher.upgrade.writeAtomically
import dev.omalauncher.widgets.lang.Lst
import dev.omalauncher.widgets.lang.Num
import dev.omalauncher.widgets.lang.Obj
import dev.omalauncher.widgets.lang.Str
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
import java.io.File

class WorkspaceSpawner(
    private val context: Context,
    private val runtime: Runtime,
    private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var projectsCache: List<String> = listOf("~")

    var onNavigatePage: ((Int) -> Unit)? = null

    var lastProjectDir: String = prefs.getString(KEY_LAST_PROJECT, "~").orEmpty().ifBlank { "~" }
        private set

    private val updatesFlow = MutableStateFlow(buildValue())

    fun updates(): Flow<Value> = updatesFlow.asStateFlow()

    fun value(): Value = buildValue()

    fun refreshProjects() {
        scope.launch {
            val found = withContext(Dispatchers.IO) { discoverProjectDirs(runtime.proot.home) }
            if (found != projectsCache) {
                projectsCache = found
                publish()
            }
        }
    }

    fun publish() {
        updatesFlow.value = buildValue()
    }

    fun setLastProject(dir: String) {
        val clean = dir.trim().ifEmpty { "~" }
        if (clean == lastProjectDir) return
        lastProjectDir = clean
        prefs.edit { putString(KEY_LAST_PROJECT, clean) }
        publish()
    }

    fun control(
        action: String,
        arg1: String? = null,
        arg2: String? = null,
    ) {
        when (action) {
            "spawn" -> spawnWorkspacePage(arg1, arg2)
            "window" -> spawnWindow(arg1, arg2)
            "cycle" -> cycleWindows(null)
            "focus" -> arg1?.let(::focusWindow)
            "close" -> arg1?.let(::closeWorkspacePage)
            "project" -> arg1?.let(::setLastProject)
            "fullscreen" -> {
                ImmersiveMode.toggle(context)
                publish()
            }
            "refresh" -> refreshProjects()
        }
    }

    fun spawnWindow(
        agentBin: String?,
        projectDir: String? = null,
    ) {
        val dir = (projectDir ?: lastProjectDir).trim().ifEmpty { "~" }
        setLastProject(dir)
        val agent = agentBin?.takeIf { it.isNotBlank() && it != SHELL_TOKEN }?.let { bin -> runtime.agents.installed.firstOrNull { it.bin == bin } }
        val cmd = buildLaunchCommand(agent?.command, dir)
        val title = agent?.name ?: "Terminal"
        runtime.terminal(cmd, title, agent)
    }

    fun spawnWorkspacePage(
        agentBin: String?,
        projectDir: String? = null,
    ) {
        val dir = (projectDir ?: lastProjectDir).trim().ifEmpty { "~" }
        setLastProject(dir)
        val agent = agentBin?.takeIf { it.isNotBlank() && it != SHELL_TOKEN }?.let { bin -> runtime.agents.installed.firstOrNull { it.bin == bin } }
        val title = agent?.name ?: "bash"
        val cmd = buildLaunchCommand(agent?.command, dir)
        scope.launch {
            val created =
                withContext(Dispatchers.IO) {
                    val widgetsDir = runtime.widgets.dir
                    widgetsDir.mkdirs()
                    val index = nextWorkspaceNumber(widgetsDir)
                    val fileName = "80-ws-$index.owl"
                    val faceContent = generateWorkspaceFace(fileName, title, dir, cmd)
                    writeAtomically(File(widgetsDir, fileName), faceContent.toByteArray())
                    val layoutFile = File(context.filesDir, "home/layout.toml")
                    val targetPage = appendFaceToLayout(layoutFile, fileName)
                    fileName to targetPage
                }
            runtime.widgets.reloadNow()
            delay(250)
            created.second?.let { page -> onNavigatePage?.invoke(page) }
            publish()
        }
    }

    fun closeWorkspacePage(fileName: String) {
        if (!SPAWNED_FILE_RE.matches(fileName)) return
        scope.launch {
            withContext(Dispatchers.IO) {
                File(runtime.widgets.dir, fileName).delete()
                val layoutFile = File(context.filesDir, "home/layout.toml")
                removeFaceFromLayout(layoutFile, fileName)
            }
            runtime.widgets.reloadNow()
            onNavigatePage?.invoke(2)
            publish()
        }
    }

    fun cycleWindows(currentId: String?): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        val tasks =
            am.appTasks.mapNotNull { task ->
                val data = runCatching { task.taskInfo?.baseIntent?.data }.getOrNull() ?: return@mapNotNull null
                if (data.scheme == "omarchy" && (data.host == "terminal" || data.host == "window")) {
                    data.lastPathSegment.orEmpty() to task
                } else {
                    null
                }
            }
        if (tasks.isEmpty()) return false
        val currentIdx = currentId?.let { id -> tasks.indexOfFirst { it.first == id } } ?: -1
        val next =
            if (currentIdx >= 0) {
                if (tasks.size <= 1) return false
                tasks[(currentIdx + 1) % tasks.size].second
            } else {
                tasks.first().second
            }
        return runCatching {
            next.moveToFront()
            true
        }.getOrElse {
            Log.w(TAG, "moving task to front failed", it)
            false
        }
    }

    fun focusWindow(id: String): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        val match =
            am.appTasks.firstOrNull { task ->
                val data = runCatching { task.taskInfo?.baseIntent?.data }.getOrNull()
                data?.scheme == "omarchy" && data.lastPathSegment == id
            } ?: return false
        return runCatching {
            match.moveToFront()
            true
        }.getOrDefault(false)
    }

    private fun buildValue(): Value {
        val windows =
            runtime.terminalWindows.list.map { w ->
                Obj(
                    mapOf(
                        "id" to Str(w.id),
                        "name" to Str(w.name),
                        "agent" to Str(w.agent?.bin.orEmpty()),
                    ),
                )
            }
        return Obj(
            mapOf(
                "windows" to Lst(windows),
                "count" to Num(windows.size.toDouble()),
                "projects" to Lst(projectsCache.map(::Str)),
                "lastProject" to Str(lastProjectDir),
                "fullscreen" to bool(ImmersiveMode.enabled),
            ),
        )
    }

    companion object {
        private const val TAG = "workspaces"
        private const val PREFS_NAME = "workspace_spawner"
        private const val KEY_LAST_PROJECT = "last_project_dir"
        const val SHELL_TOKEN = "__shell__"
        private val SPAWNED_FILE_RE = Regex("""80-ws-\d+\.owl""")
        private val PROJECT_PARENTS = listOf("Work", "Projects", "src", "code", "repos")
        private val SKIP_HOME_DIRS = setOf("Downloads", "Desktop", "Music", "Pictures", "Videos", "Documents", "Public", "Templates")

        fun discoverProjectDirs(homeDir: File): List<String> {
            val out = LinkedHashSet<String>()
            out.add("~")
            if (!homeDir.isDirectory) return out.toList()
            for (parent in PROJECT_PARENTS) {
                val p = File(homeDir, parent)
                if (!p.isDirectory) continue
                out.add("~/$parent")
                p.listFiles()
                    .orEmpty()
                    .filter { it.isDirectory && !it.name.startsWith(".") }
                    .sortedBy { it.name.lowercase() }
                    .forEach { out.add("~/$parent/${it.name}") }
            }
            homeDir.listFiles()
                .orEmpty()
                .filter { it.isDirectory && !it.name.startsWith(".") && it.name !in SKIP_HOME_DIRS && it.name !in PROJECT_PARENTS }
                .sortedBy { it.name.lowercase() }
                .forEach { out.add("~/${it.name}") }
            return out.take(24)
        }

        fun buildLaunchCommand(
            agentCommand: String?,
            projectDir: String,
        ): String {
            val dirExpr =
                when {
                    projectDir.isBlank() || projectDir == "~" -> "\"\$HOME\""
                    projectDir.startsWith("~/") -> "\"\$HOME/${projectDir.removePrefix("~/").replace("\"", "\\\"")}\""
                    else -> shellQuote(projectDir)
                }
            val cdPrefix = "cd $dirExpr 2>/dev/null || cd \"\$HOME\""
            return if (agentCommand.isNullOrBlank()) "$cdPrefix; exec bash" else "$cdPrefix && $agentCommand; exec bash"
        }

        fun nextWorkspaceNumber(widgetsDir: File): Int {
            val used =
                widgetsDir.listFiles()
                    .orEmpty()
                    .mapNotNull { Regex("""80-ws-(\d+)\.owl""").matchEntire(it.name)?.groupValues?.get(1)?.toIntOrNull() }
                    .toSet()
            var n = 1
            while (n in used) n++
            return n
        }

        fun generateWorkspaceFace(
            fileName: String,
            title: String,
            projectDir: String,
            command: String,
        ): String {
            val safeTitle = title.replace("\"", "'")
            val safeDir = projectDir.replace("\"", "'")
            val safeCmd = command.replace("'", "'\\''")
            return """face "$safeTitle" {
  page: 4
  order: 1
  statusBar: false
  padding: 6
  meta { description: "Spawned coding agent workspace"; version: "1.0"; license: "MIT"; category: "dev"; owl: 32 }

  source sl = android.sleep
  source ws = android.workspaces
  source now = clock every 30s

  state fontSize = 12 persist

  Column {
    fill: true
    gap: 6

    Row {
      fill: width
      align: center
      gap: 6
      padding: [10, 4]
      background: alpha(background, 0.88)
      border: 1
      borderColor: border
      radius: 6 * corners

      Text { text: "1"; style: small; color: muted; padding: [4, 2]; onTap: launcher("page:1") }
      Text { text: "2 agents"; style: small; color: muted; padding: [4, 2]; onTap: launcher("page:2") }
      Text { text: "$safeTitle · $safeDir"; style: small; color: accent; bold: true; maxLines: 1; weight: 1 }

      Text { text: "A-"; style: small; color: muted; padding: [4, 2]; onTap: { haptic(); fontSize = max(8, fontSize - 1) } }
      Text { text: "${'$'}{fontSize}"; style: small; color: foreground; padding: [4, 2]; onTap: { haptic(); fontSize = 12 } }
      Text { text: "A+"; style: small; color: muted; padding: [4, 2]; onTap: { haptic(); fontSize = min(24, fontSize + 1) } }

      Text {
        text: ws.fullscreen ? "fs" : "bars"
        style: small
        color: ws.fullscreen ? green : muted
        padding: [5, 2]
        background: ws.fullscreen ? alpha(green, 0.16) : transparent
        radius: 4 * corners
        onTap: { haptic(); workspace("fullscreen") }
      }
      Text {
        text: sl.enabled ? "●" : "○"
        style: small
        color: sl.enabled ? green : muted
        padding: [4, 2]
        onTap: { haptic(); sleep("toggle") }
      }
      Text { text: fmtTime(now, "HH:mm"); style: small; color: accent; bold: true }
      Text { text: "×"; style: small; color: red; bold: true; padding: [6, 2]; onTap: { haptic(); workspace("close", "$fileName") } }
    }

    Column {
      fill: width
      weight: 1
      background: alpha(background, 0.94)
      border: 1
      borderColor: accent
      radius: 6 * corners
      clip: true

      Terminal {
        command: '$safeCmd'
        fontSize: fontSize
        weight: 1
        fill: width
      }
    }

    Spacer { height: screenInset }
  }
}
"""
        }

        internal fun appendFaceToLayout(
            layoutFile: File,
            fileName: String,
        ): Int? {
            if (!layoutFile.isFile) return null
            val raw = layoutFile.readText()
            if (raw.contains("\"$fileName\"")) return null
            val block = "\n[[page]]\nface = \"$fileName\"\n"
            val coverIdx = raw.indexOf("\n[cover]")
            val updated =
                if (coverIdx >= 0) {
                    val mainPart = raw.substring(0, coverIdx) + block
                    val coverPart = raw.substring(coverIdx) + "\n[[cover.page]]\nface = \"$fileName\"\n"
                    mainPart + coverPart
                } else {
                    raw + block
                }
            writeAtomically(layoutFile, updated.toByteArray())
            val pagesCount =
                if (coverIdx >= 0) {
                    Regex("""\[\[cover\.page]]""").findAll(updated).count()
                } else {
                    Regex("""\[\[page]]""").findAll(updated).count()
                }
            return pagesCount.takeIf { it > 0 }
        }

        internal fun removeFaceFromLayout(
            layoutFile: File,
            fileName: String,
        ) {
            if (!layoutFile.isFile) return
            val raw = layoutFile.readText()
            val cleaned =
                raw
                    .replace(Regex("""\n?\[\[(?:cover\.)?page]]\s*\nface\s*=\s*"${Regex.escape(fileName)}"\s*\n?"""), "\n")
                    .replace(Regex("""\n{3,}"""), "\n\n")
            if (cleaned != raw) writeAtomically(layoutFile, cleaned.toByteArray())
        }
    }
}
