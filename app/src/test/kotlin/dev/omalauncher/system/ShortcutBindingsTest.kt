package dev.omalauncher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutBindingsTest {
    @Test
    fun roundTripsSerializedBindings() {
        val original =
            mapOf(
                'G' to "agent:agy",
                'X' to "agent:codex",
                'B' to "android:com.android.chrome",
                'N' to ShortcutBindings.TARGET_TERMINAL,
            )
        val encoded = ShortcutBindings.serialize(original)
        val decoded = ShortcutBindings.parseSerialized(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun skipsReservedAndMalformedEntries() {
        val parsed = ShortcutBindings.parseSerialized("F=agent:agy\nW=agent:codex\nG=agent:agy\nbadline\n1=foo\n")
        assertEquals(mapOf('G' to "agent:agy"), parsed)
        assertFalse('F' in ShortcutBindings.ALLOWED_KEYS)
        assertFalse('W' in ShortcutBindings.ALLOWED_KEYS)
        assertTrue('G' in ShortcutBindings.ALLOWED_KEYS)
    }
}
