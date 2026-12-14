package dev.omalauncher.system

import android.content.ContextWrapper
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutBindingsTest {
    @Test
    fun seedsDefaultsWithoutCrashingOnFirstLaunch() {
        val prefs = MemoryPrefs()
        val ctx =
            object : ContextWrapper(null) {
                override fun getSharedPreferences(
                    name: String?,
                    mode: Int,
                ): SharedPreferences = prefs
            }
        val store = ShortcutBindings(ctx)
        assertEquals(ShortcutBindings.DEFAULT_BINDINGS.toSortedMap(), store.bindings)
        assertTrue(prefs.contains("seeded"))
        store.bind('B', "android:com.android.chrome")
        assertEquals("android:com.android.chrome", store.bindings['B'])
        store.remove('B')
        assertFalse('B' in store.bindings)
    }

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

    private class MemoryPrefs : SharedPreferences {
        private val data = LinkedHashMap<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()

        override fun getString(
            key: String?,
            defValue: String?,
        ): String? = data[key] as? String ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(
            key: String?,
            defValues: MutableSet<String>?,
        ): MutableSet<String>? = data[key] as? MutableSet<String> ?: defValues

        override fun getInt(
            key: String?,
            defValue: Int,
        ): Int = data[key] as? Int ?: defValue

        override fun getLong(
            key: String?,
            defValue: Long,
        ): Long = data[key] as? Long ?: defValue

        override fun getFloat(
            key: String?,
            defValue: Float,
        ): Float = data[key] as? Float ?: defValue

        override fun getBoolean(
            key: String?,
            defValue: Boolean,
        ): Boolean = data[key] as? Boolean ?: defValue

        override fun contains(key: String?): Boolean = key in data

        override fun edit(): SharedPreferences.Editor =
            object : SharedPreferences.Editor {
                private val pending = LinkedHashMap<String, Any?>()
                private val removed = HashSet<String>()
                private var cleared = false

                override fun putString(
                    key: String?,
                    value: String?,
                ) = apply { if (key != null) pending[key] = value }

                override fun putStringSet(
                    key: String?,
                    values: MutableSet<String>?,
                ) = apply { if (key != null) pending[key] = values }

                override fun putInt(
                    key: String?,
                    value: Int,
                ) = apply { if (key != null) pending[key] = value }

                override fun putLong(
                    key: String?,
                    value: Long,
                ) = apply { if (key != null) pending[key] = value }

                override fun putFloat(
                    key: String?,
                    value: Float,
                ) = apply { if (key != null) pending[key] = value }

                override fun putBoolean(
                    key: String?,
                    value: Boolean,
                ) = apply { if (key != null) pending[key] = value }

                override fun remove(key: String?) = apply { if (key != null) removed.add(key) }

                override fun clear() = apply { cleared = true }

                override fun commit(): Boolean {
                    apply()
                    return true
                }

                override fun apply() {
                    if (cleared) data.clear()
                    removed.forEach { data.remove(it) }
                    data.putAll(pending)
                }
            }

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }
}
