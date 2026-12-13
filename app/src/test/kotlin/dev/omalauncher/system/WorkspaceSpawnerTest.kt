package dev.omalauncher.system

import dev.omalauncher.widgets.lang.Compiler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
            )
        val compiled = Compiler.compile(src)
        assertEquals(emptyList<String>(), compiled.warnings)
    }

    @Test
    fun appendsAndRemovesFaceFromLayout() {
        val layout = tmp.newFile("layout.toml")
        layout.writeText(
            """
            version = 1
            columns = 6

            [[page]]
            tiles = [{ widget = "10-today.owl" }]

            [cover]
            columns = 6

            [[cover.page]]
            tiles = [{ widget = "10-today.owl", x = 0, y = 0, w = 3, h = 1 }]
            """.trimIndent() + "\n",
        )
        val page = WorkspaceSpawner.appendFaceToLayout(layout, "80-ws-1.owl")
        assertEquals(2, page)
        val afterAdd = layout.readText()
        assertTrue(afterAdd.contains("[[page]]\nface = \"80-ws-1.owl\""))
        assertTrue(afterAdd.contains("[[cover.page]]\nface = \"80-ws-1.owl\""))

        WorkspaceSpawner.removeFaceFromLayout(layout, "80-ws-1.owl")
        val afterRemove = layout.readText()
        assertFalse(afterRemove.contains("80-ws-1.owl"))
    }
}
