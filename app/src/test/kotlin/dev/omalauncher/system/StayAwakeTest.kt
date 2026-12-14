package dev.omalauncher.system

import dev.omalauncher.widgets.lang.Compiler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StayAwakeTest {
    @Test
    fun releasesLocksOnlyWhenUnpluggedAndBelowCutoff() {
        assertTrue(StayAwake.shouldReleaseForLowBattery(15, charging = false))
        assertTrue(StayAwake.shouldReleaseForLowBattery(5, charging = false))
        assertFalse(StayAwake.shouldReleaseForLowBattery(16, charging = false))
        assertFalse(StayAwake.shouldReleaseForLowBattery(10, charging = true))
        assertFalse(StayAwake.shouldReleaseForLowBattery(0, charging = false))
    }

    @Test
    fun bundledStayAwakeWidgetCompilesWithoutWarnings() {
        val src = File("src/main/assets/widgets/36-awake.owl").readText()
        val compiled = Compiler.compile(src)
        assertEquals(emptyList<String>(), compiled.warnings)
        assertEquals(3 to 2, compiled.size)
    }
}
