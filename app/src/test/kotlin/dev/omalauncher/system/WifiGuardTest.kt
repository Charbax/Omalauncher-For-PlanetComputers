package dev.omalauncher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiGuardTest {
    @Test fun bandHelpersClassify24And5Ghz() {
        assertTrue(WifiGuard.is24Ghz(2412))
        assertTrue(WifiGuard.is24Ghz(2462))
        assertFalse(WifiGuard.is24Ghz(5180))
        assertTrue(WifiGuard.is5Ghz(5180))
        assertTrue(WifiGuard.is5Ghz(5300))
        assertFalse(WifiGuard.is5Ghz(2437))
    }

    @Test fun stripSsidQuotesHandlesQuotedAndPlain() {
        assertEquals("Sunrise_0058817", WifiGuard.stripSsidQuotes("\"Sunrise_0058817\""))
        assertEquals("Arzier", WifiGuard.stripSsidQuotes("Arzier"))
        assertEquals("", WifiGuard.stripSsidQuotes(null))
    }

    @Test fun best24GhzPicksStrongest24GhzAndIgnores5Ghz() {
        val scans =
            listOf(
                WifiGuard.ScanEntry("Sunrise_0058817", "c4:eb:43:b5:e6:13", 5300, -40, "[WPA2-PSK-CCMP][ESS]"),
                WifiGuard.ScanEntry("Sunrise_0058817", "c4:eb:43:b5:e6:12", 2462, -50, "[WPA2-PSK-CCMP][ESS]"),
                WifiGuard.ScanEntry("Arzier", "70:3a:cb:8c:e9:69", 2437, -46, "[WPA2-PSK-CCMP][ESS]"),
                WifiGuard.ScanEntry("Arzier", "b0:e4:d5:8b:c0:55", 2462, -70, "[WPA2-PSK-CCMP][ESS]"),
            )
        assertEquals("c4:eb:43:b5:e6:12", WifiGuard.best24Ghz(scans, "Sunrise_0058817")?.bssid)
        assertEquals("70:3a:cb:8c:e9:69", WifiGuard.best24Ghz(scans, "Arzier")?.bssid)
        assertNull(WifiGuard.best24Ghz(scans, "Missing"))
    }

    @Test fun summarizeNearbyFlagsDualBandPinnedAndSystemOwned() {
        val scans =
            listOf(
                WifiGuard.ScanEntry("Sunrise_0058817", "c4:eb:43:b5:e6:13", 5300, -59, "[WPA2-PSK-CCMP][ESS]"),
                WifiGuard.ScanEntry("Sunrise_0058817", "c4:eb:43:b5:e6:12", 2462, -44, "[WPA2-PSK-CCMP][ESS]"),
                WifiGuard.ScanEntry("Arzier", "70:3a:cb:8c:e9:65", 5180, -55, "[WPA2-PSK-CCMP][ESS]"),
                WifiGuard.ScanEntry("Arzier", "70:3a:cb:8c:e9:69", 2437, -46, "[WPA2-PSK-CCMP][ESS]"),
                WifiGuard.ScanEntry("CafeOpen", "11:22:33:44:55:66", 2412, -60, "[ESS]"),
            )
        val pinned = mapOf("Sunrise_0058817" to PinnedWifi("Sunrise_0058817", "c4:eb:43:b5:e6:12", 2))
        val summary = WifiGuard.summarizeNearby(scans, pinned, savedByOthers = setOf("Arzier"))

        assertEquals(listOf("Sunrise_0058817", "Arzier", "CafeOpen"), summary.map { it.ssid })
        val sunrise = summary[0]
        assertTrue(sunrise.has5Ghz)
        assertEquals("c4:eb:43:b5:e6:12", sunrise.best24Bssid)
        assertEquals(2462, sunrise.best24FreqMhz)
        assertFalse(sunrise.isOpen)
        assertFalse(sunrise.ownedBySystemSettings)

        val arzier = summary[1]
        assertTrue(arzier.has5Ghz)
        assertTrue(arzier.ownedBySystemSettings)

        assertTrue(summary[2].isOpen)
    }

    @Test fun radioCycleRespectsThresholdAndCooldown() {
        assertFalse(WifiGuard.shouldCycleRadio(1, nowMs = 10_000L, lastRadioResetAtMs = 0L))
        assertTrue(WifiGuard.shouldCycleRadio(2, nowMs = 10_000L, lastRadioResetAtMs = 0L))
        assertFalse(WifiGuard.shouldCycleRadio(3, nowMs = 10_000L + WifiGuard.RADIO_RESET_COOLDOWN_MS - 1L, lastRadioResetAtMs = 10_000L))
        assertTrue(WifiGuard.shouldCycleRadio(3, nowMs = 10_000L + WifiGuard.RADIO_RESET_COOLDOWN_MS, lastRadioResetAtMs = 10_000L))
    }
}
