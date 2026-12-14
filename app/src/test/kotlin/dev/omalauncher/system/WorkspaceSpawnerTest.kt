package dev.omalauncher.system

import dev.omalauncher.widgets.lang.Compiler
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkspaceSpawnerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun discoversProjectDirsUnderWorkAndHome() {
        val home = tmp.newFolder("home")
        File(home, "Work/omalauncher").mkdirs()
        File(home, "Work/alpha").mkdirs()
        File(home, "Downloads").mkdirs()
        File(home, ".hidden").mkdirs()
        File(home, "notes").mkdirs()
        val found = WorkspaceSpawner.discoverProjectDirs(home)
        assertEquals(listOf("~", "~/Work", "~/Work/alpha", "~/Work/omalauncher", "~/notes"), found)
    }

    @Test
    fun buildsLaunchCommandForHomeAndSubdir() {
        assertEquals(
            "cd \"\$HOME\" 2>/dev/null || cd \"\$HOME\" && agy; exec bash",
            WorkspaceSpawner.buildLaunchCommand("agy", "~"),
        )
        assertEquals(
            "cd \"\$HOME/Work/omalauncher\" 2>/dev/null || cd \"\$HOME\" && codex; exec bash",
            WorkspaceSpawner.buildLaunchCommand("codex", "~/Work/omalauncher"),
        )
        assertEquals(
            "cd \"\$HOME/Work\" 2>/dev/null || cd \"\$HOME\"; exec bash",
            WorkspaceSpawner.buildLaunchCommand(null, "~/Work"),
        )
    }

    @Test
    fun generatedWorkspaceFaceCompilesWithoutWarnings() {
        val src =
            WorkspaceSpawner.generateWorkspaceFace(
                fileName = "80-ws-1.owl",
                title = "Antigravity",
                projectDir = "~/Work/omalauncher",
                command = "cd \"\$HOME/Work/omalauncher\" && agy; exec bash",
                page = 5,
            )
        val compiled = Compiler.compile(src)
        assertEquals(emptyList<String>(), compiled.warnings)
        assertEquals(5, compiled.page)
    }

    @Test
    fun generatedWorkspaceFaceEscapesSingleQuotesInCommand() {
        val src =
            WorkspaceSpawner.generateWorkspaceFace(
                fileName = "80-ws-2.owl",
                title = "Claude Code",
                projectDir = "~/Work/my'app",
                command = "cd '/tmp/my'\\''app' && claude; exec bash",
                page = 4,
            )
        val compiled = Compiler.compile(src)
        assertEquals(emptyList<String>(), compiled.warnings)
    }

    @Test
    fun picksNextFreeWorkspaceNumber() {
        val dir = tmp.newFolder("widgets")
        File(dir, "80-ws-1.owl").writeText("")
        File(dir, "80-ws-3.owl").writeText("")
        assertEquals(2, WorkspaceSpawner.nextWorkspaceNumber(dir))
    }
}
