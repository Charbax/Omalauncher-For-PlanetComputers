package dev.omalauncher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundSleeperTest {
    @Test
    fun protectsCoreSystemAndActiveImes() {
        val imes = setOf("com.dreamhoundstudios.keyboard")
        assertTrue(BackgroundSleeper.isProtectedPackage("dev.omalauncher", "dev.omalauncher", imes))
        assertTrue(BackgroundSleeper.isProtectedPackage("com.dreamhoundstudios.keyboard", "dev.omalauncher", imes))
        assertTrue(BackgroundSleeper.isProtectedPackage("com.gemini.keyboard", "dev.omalauncher", imes))
        assertTrue(BackgroundSleeper.isProtectedPackage("com.android.systemui", "dev.omalauncher", imes))
        assertTrue(BackgroundSleeper.isProtectedPackage("com.android.settings", "dev.omalauncher", imes))
        assertTrue(BackgroundSleeper.isProtectedPackage("com.mediatek.ims", "dev.omalauncher", imes))
        assertTrue(BackgroundSleeper.isProtectedPackage("com.google.android.gms", "dev.omalauncher", imes))
        assertFalse(BackgroundSleeper.isProtectedPackage("com.twitter.android", "dev.omalauncher", imes))
        assertFalse(BackgroundSleeper.isProtectedPackage("com.whatsapp", "dev.omalauncher", imes))
        assertFalse(BackgroundSleeper.isProtectedPackage("com.google.android.youtube", "dev.omalauncher", imes))
    }

    @Test
    fun filtersOutProtectedAndExcludedPackages() {
        val candidates =
            setOf(
                "dev.omalauncher",
                "com.android.systemui",
                "com.gemini.keyboard",
                "com.whatsapp",
                "com.twitter.android",
                "com.google.android.youtube",
            )
        val targets =
            BackgroundSleeper.filterTargetPackages(
                candidates = candidates,
                ownPackage = "dev.omalauncher",
                activeImePackages = emptySet(),
                excludedPackages = setOf("com.whatsapp"),
            )
        assertEquals(setOf("com.twitter.android", "com.google.android.youtube"), targets)
    }

    @Test
    fun autoRunRespectsTogglesAndCooldown() {
        assertTrue(BackgroundSleeper.shouldAutoRun(enabled = true, autoRunOnLaunch = true, lastAttemptAt = 0L, nowMs = 1_000L))
        assertFalse(BackgroundSleeper.shouldAutoRun(enabled = false, autoRunOnLaunch = true, lastAttemptAt = 0L, nowMs = 1_000L))
        assertFalse(BackgroundSleeper.shouldAutoRun(enabled = true, autoRunOnLaunch = false, lastAttemptAt = 0L, nowMs = 1_000L))
        assertFalse(
            BackgroundSleeper.shouldAutoRun(
                enabled = true,
                autoRunOnLaunch = true,
                lastAttemptAt = 10_000L,
                nowMs = 10_000L + BackgroundSleeper.AUTO_COOLDOWN_MS - 1L,
            ),
        )
        assertTrue(
            BackgroundSleeper.shouldAutoRun(
                enabled = true,
                autoRunOnLaunch = true,
                lastAttemptAt = 10_000L,
                nowMs = 10_000L + BackgroundSleeper.AUTO_COOLDOWN_MS,
            ),
        )
    }
}
