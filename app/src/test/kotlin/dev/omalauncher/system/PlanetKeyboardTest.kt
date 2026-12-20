package dev.omalauncher.system

import android.view.KeyEvent
import dev.omalauncher.HostNative
import dev.omalauncher.terminal.TerminalKeyboard
import dev.omalauncher.terminal.Vt
import dev.omalauncher.ui.typingKeys
import dev.omalauncher.wayland.Keys
import dev.omalauncher.widgets.lang.KeyNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanetKeyboardTest {
    @Test
    fun all26OfficialLayoutsExistForCosmoAndAstro() {
        assertEquals(26, PlanetKeyboards.cosmoLayouts.size)
        assertEquals(26, PlanetKeyboards.astroLayouts.size)
        assertEquals(26, PlanetKeyboards.cosmoLayouts.map { it.id }.toSet().size)
        val required = listOf("gb", "us", "ie", "de", "ch-de", "at", "fr", "be", "it", "es", "cat", "pt", "se", "fi", "no", "dk", "jp", "ru", "ara", "cz", "sk", "hr", "gr", "hu", "pl", "dvorak-us")
        for (id in required) {
            val cosmo = PlanetKeyboards.layout(id, PlanetModel.COSMO)
            val astro = PlanetKeyboards.layout(id, PlanetModel.ASTRO)
            assertEquals(id, cosmo.id)
            assertEquals(id, astro.id)
            assertTrue("expected keys for $id", cosmo.orderedKeys.size >= 47)
            assertTrue("expected quick symbols for $id", cosmo.quickSymbols().isNotEmpty())
        }
    }

    @Test
    fun cosmoUkAndUsFnCombosMatchOfficialDocs() {
        val uk = PlanetKeyboards.layout("gb", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("-"), uk.resolve(24, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("="), uk.resolve(25, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("+"), uk.resolve(23, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("_"), uk.resolve(36, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("|"), uk.resolve(2, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("#"), uk.resolve(3, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("\\"), uk.resolve(4, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("€"), uk.resolve(5, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("<"), uk.resolve(6, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text(">"), uk.resolve(7, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("["), uk.resolve(8, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("]"), uk.resolve(9, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("{"), uk.resolve(10, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("}"), uk.resolve(11, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("@"), uk.resolve(37, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text(";"), uk.resolve(38, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text(":"), uk.resolve(40, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("`"), uk.resolve(50, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Special(59, "F1", true), uk.resolve(2, shift = true, fn = true, capsLock = false))
        assertEquals(KeyAction.Special(68, "F10", true), uk.resolve(11, shift = true, fn = true, capsLock = false))
        assertEquals(KeyAction.Special(104, "PgUp", false), uk.resolve(103, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Special(109, "PgDn", false), uk.resolve(108, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Special(102, "Home", false), uk.resolve(105, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Special(107, "End", false), uk.resolve(106, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Special(111, "Del", true), uk.resolve(14, shift = true, fn = false, capsLock = false))

        val us = PlanetKeyboards.layout("us", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("-"), us.resolve(24, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("="), us.resolve(25, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("~"), us.resolve(2, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("`"), us.resolve(3, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("£"), us.resolve(4, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text(";"), us.resolve(37, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("\""), us.resolve(38, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("\\"), us.resolve(40, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("|"), us.resolve(40, shift = true, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("'"), us.resolve(50, shift = false, fn = true, capsLock = false))
    }

    @Test
    fun regionalLayoutsAndCosmoVsAstroJapaneseDifferences() {
        val de = PlanetKeyboards.layout("de", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("z"), de.resolve(21, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("y"), de.resolve(44, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("ä"), de.resolve(30, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("ö"), de.resolve(24, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("Ö"), de.resolve(24, shift = true, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("ü"), de.resolve(22, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("ß"), de.resolve(31, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("-"), de.resolve(37, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("+"), de.resolve(38, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("="), de.resolve(25, shift = false, fn = true, capsLock = false))

        val ch = PlanetKeyboards.layout("ch-de", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("-"), ch.resolve(40, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("_"), ch.resolve(40, shift = true, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("{"), ch.resolve(9, shift = true, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("}"), ch.resolve(10, shift = true, fn = true, capsLock = false))

        val fr = PlanetKeyboards.layout("fr", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("a"), fr.resolve(16, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("q"), fr.resolve(30, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("-"), fr.resolve(7, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("6"), fr.resolve(7, shift = true, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("+"), fr.resolve(7, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("="), fr.resolve(11, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("{"), fr.resolve(22, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("}"), fr.resolve(23, shift = false, fn = true, capsLock = false))

        val es = PlanetKeyboards.layout("es", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("ñ"), es.resolve(40, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("-"), es.resolve(22, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("\\"), es.resolve(38, shift = false, fn = true, capsLock = false))

        val se = PlanetKeyboards.layout("se", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("-"), se.resolve(22, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("å"), se.resolve(25, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("ö"), se.resolve(40, shift = false, fn = false, capsLock = false))

        val no = PlanetKeyboards.layout("no", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("ø"), no.resolve(24, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("æ"), no.resolve(40, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("å"), no.resolve(25, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("-"), no.resolve(22, shift = false, fn = true, capsLock = false))

        val it = PlanetKeyboards.layout("it", PlanetModel.COSMO)
        assertEquals(KeyAction.Text("-"), it.resolve(52, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("]"), it.resolve(22, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.Text("è"), it.resolve(40, shift = false, fn = false, capsLock = false))
        assertEquals(KeyAction.Text("="), it.resolve(11, shift = true, fn = false, capsLock = false))

        val cosmoJp = PlanetKeyboards.layout("jp", PlanetModel.COSMO)
        val astroJp = PlanetKeyboards.layout("jp", PlanetModel.ASTRO)
        assertEquals(KeyAction.System("Latin"), cosmoJp.resolve(51, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.System("NextGrp"), astroJp.resolve(51, shift = false, fn = true, capsLock = false))
        assertEquals(KeyAction.System("PrevGrp"), astroJp.resolve(51, shift = true, fn = true, capsLock = false))
    }

    @Test
    fun deadKeyCompositionAndQueryMatchingWork() {
        assertEquals("à", PlanetKeyboards.combineDead('`', 'a'))
        assertEquals("é", PlanetKeyboards.combineDead('´', 'e'))
        assertEquals("ñ", PlanetKeyboards.combineDead('~', 'n'))
        assertEquals("`", PlanetKeyboards.combineDead('`', ' '))
        assertEquals("`x", PlanetKeyboards.combineDead('`', 'x'))

        val uk = PlanetKeyboards.layout("gb")
        assertEquals("Fn + O", uk.chordForText("-"))
        assertEquals("Fn + P", uk.chordForText("="))
        val minusEntries = uk.orderedKeys.filter { uk.matchesQuery(it, "minus") }
        assertTrue(minusEntries.any { it.evdev == 24 })
    }

    @Test
    fun detectorIdentifiesCosmoAstroAndStandardModels() {
        val cosmo =
            PlanetKeyboardDetector.detectModel(
                model = "Cosmo Communicator",
                device = "cosmocom",
                product = "cosmocom",
                manufacturer = "Planet Computers",
                brand = "planetcom",
                hardware = "mt6771",
                sdkInt = 28,
                inputDeviceNames = listOf("Integrated keyboard"),
            )
        assertEquals(PlanetModel.COSMO, cosmo.model)
        assertEquals(DetectionSource.HARDWARE_BUILD, cosmo.source)
        assertEquals("Integrated keyboard", cosmo.inputDeviceName)

        val astro =
            PlanetKeyboardDetector.detectModel(
                model = "Astro Slide 5G",
                device = "astro",
                product = "astro_slide",
                manufacturer = "Planet Computers",
                brand = "planetcom",
                hardware = "mt6873",
                sdkInt = 30,
                inputDeviceNames = listOf("Integrated keyboard"),
            )
        assertEquals(PlanetModel.ASTRO, astro.model)
        assertEquals(DetectionSource.HARDWARE_BUILD, astro.source)

        val gsiAstro =
            PlanetKeyboardDetector.detectModel(
                model = "AOSP on arm64",
                device = "generic_arm64",
                product = "gsi",
                manufacturer = "Android",
                brand = "Android",
                hardware = "mt6873",
                sdkInt = 31,
                inputDeviceNames = listOf("Integrated keyboard"),
            )
        assertEquals(PlanetModel.ASTRO, gsiAstro.model)
        assertEquals(DetectionSource.INPUT_DEVICE, gsiAstro.source)

        val pixel =
            PlanetKeyboardDetector.detectModel(
                model = "Pixel 9",
                device = "tokay",
                product = "tokay",
                manufacturer = "Google",
                brand = "google",
                hardware = "tokay",
                sdkInt = 35,
                inputDeviceNames = listOf("Keychron K2"),
            )
        assertEquals(PlanetModel.STANDARD, pixel.model)
        assertEquals(DetectionSource.NOT_DETECTED, pixel.source)
    }

    @Test
    fun detectorIdentifiesRegionalLayoutsFromKcmAndLocaleFallback() {
        fun probesFrom(layout: PlanetKeyboardLayout): Map<KcmProbeKey, Int> =
            buildMap {
                for (probe in PlanetKeyboardDetector.PROBE_KEYS) {
                    val act = layout.resolve(probe.evdev, probe.shift, probe.fn, capsLock = false)
                    if (act is KeyAction.Text && act.text.length == 1) {
                        put(probe, act.text[0].code)
                    }
                }
            }

        for (id in listOf("gb", "us", "de", "ch-de", "fr", "it", "es", "se", "no", "pt", "pl", "hu", "dvorak-us")) {
            val detected = PlanetKeyboardDetector.detectLayout(probesFrom(PlanetKeyboards.layout(id)), localeTag = "en-US")
            assertEquals("KCM detection for $id", id, detected.layoutId)
            assertEquals(DetectionSource.KEY_CHARACTER_MAP, detected.source)
        }

        val genericUsKcm =
            mapOf(
                KcmProbeKey(16, KeyEvent.KEYCODE_Q, false, false) to 'q'.code,
                KcmProbeKey(21, KeyEvent.KEYCODE_Y, false, false) to 'y'.code,
                KcmProbeKey(44, KeyEvent.KEYCODE_Z, false, false) to 'z'.code,
                KcmProbeKey(40, KeyEvent.KEYCODE_APOSTROPHE, false, false) to '\''.code,
                KcmProbeKey(3, KeyEvent.KEYCODE_2, true, false) to '@'.code,
                KcmProbeKey(4, KeyEvent.KEYCODE_3, true, false) to '#'.code,
                KcmProbeKey(24, KeyEvent.KEYCODE_O, false, true) to 'o'.code,
                KcmProbeKey(25, KeyEvent.KEYCODE_P, false, true) to 'p'.code,
            )
        val fromLocaleDe = PlanetKeyboardDetector.detectLayout(genericUsKcm, localeTag = "de-CH")
        assertEquals("ch-de", fromLocaleDe.layoutId)
        assertEquals(DetectionSource.SYSTEM_LOCALE, fromLocaleDe.source)

        val fromLocaleUs = PlanetKeyboardDetector.detectLayout(genericUsKcm, localeTag = "en-US")
        assertEquals("us", fromLocaleUs.layoutId)
        assertEquals(DetectionSource.SYSTEM_LOCALE, fromLocaleUs.source)

        val fallback = PlanetKeyboardDetector.detectLayout(emptyMap(), localeTag = "")
        assertEquals("gb", fallback.layoutId)
        assertEquals(DetectionSource.DEFAULT_FALLBACK, fallback.source)
    }

    @Test
    fun translatorHandlesFnCombosRepeatShiftFnAndCtrlAltPreservation() {
        val translator = PlanetKeyTranslator()
        val uk = PlanetKeyboards.layout("gb", PlanetModel.COSMO)

        assertEquals(
            PlanetKeyTranslator.Result.Consume,
            translator.translate(KeyEvent.KEYCODE_FUNCTION, Keys.KEY_FN, KeyEvent.ACTION_DOWN, 0, KeyEvent.META_FUNCTION_ON, 0, uk, true),
        )
        assertTrue(translator.isFnHeld)

        assertEquals(
            PlanetKeyTranslator.Result.TypeText("-", ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_O, 24, KeyEvent.ACTION_DOWN, 0, 0, 'o'.code, uk, true),
        )
        assertEquals(
            PlanetKeyTranslator.Result.TypeText("-", ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_O, 24, KeyEvent.ACTION_DOWN, 1, 0, 'o'.code, uk, true),
        )
        assertEquals(
            PlanetKeyTranslator.Result.Consume,
            translator.translate(KeyEvent.KEYCODE_FUNCTION, Keys.KEY_FN, KeyEvent.ACTION_UP, 0, 0, 0, uk, true),
        )
        assertFalse(translator.isFnHeld)
        assertEquals(
            PlanetKeyTranslator.Result.Consume,
            translator.translate(KeyEvent.KEYCODE_O, 24, KeyEvent.ACTION_UP, 0, 0, 0, uk, true),
        )

        assertEquals(
            PlanetKeyTranslator.Result.TypeText("=", ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_P, 25, KeyEvent.ACTION_DOWN, 0, KeyEvent.META_FUNCTION_ON, '='.code, uk, true),
        )
        assertEquals(
            PlanetKeyTranslator.Result.Consume,
            translator.translate(KeyEvent.KEYCODE_P, 25, KeyEvent.ACTION_UP, 0, 0, 0, uk, true),
        )

        val shiftFn = KeyEvent.META_SHIFT_ON or KeyEvent.META_FUNCTION_ON
        assertEquals(
            PlanetKeyTranslator.Result.TapSpecial(59, consumesShift = true, ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_1, 2, KeyEvent.ACTION_DOWN, 0, shiftFn, 0, uk, true),
        )
        translator.translate(KeyEvent.KEYCODE_1, 2, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)

        assertEquals(
            PlanetKeyTranslator.Result.TapSpecial(104, consumesShift = false, ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_DPAD_UP, 103, KeyEvent.ACTION_DOWN, 0, shiftFn, 0, uk, true),
        )
        translator.translate(KeyEvent.KEYCODE_DPAD_UP, 103, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)

        assertEquals(
            PlanetKeyTranslator.Result.TapSpecial(111, consumesShift = true, ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_DEL, 14, KeyEvent.ACTION_DOWN, 0, KeyEvent.META_SHIFT_ON, 0, uk, true),
        )
        translator.translate(KeyEvent.KEYCODE_DEL, 14, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)

        val ctrlMeta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        assertEquals(
            PlanetKeyTranslator.Result.PassThrough,
            translator.translate(KeyEvent.KEYCODE_C, 46, KeyEvent.ACTION_DOWN, 0, ctrlMeta, 0, uk, true),
        )
        assertEquals(
            PlanetKeyTranslator.Result.TypeText("[", ctrl = true, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_7, 8, KeyEvent.ACTION_DOWN, 0, ctrlMeta or KeyEvent.META_FUNCTION_ON, 0, uk, true),
        )
        translator.translate(KeyEvent.KEYCODE_7, 8, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)

        assertEquals(
            PlanetKeyTranslator.Result.PassToAndroid,
            translator.translate(KeyEvent.KEYCODE_C, 46, KeyEvent.ACTION_DOWN, 0, KeyEvent.META_FUNCTION_ON, 0, uk, true),
        )
    }

    @Test
    fun translatorHandlesQwertzAzertyCtrlAndCapsLockAndDualScript() {
        val translator = PlanetKeyTranslator()
        val de = PlanetKeyboards.layout("de", PlanetModel.COSMO)
        val ctrlMeta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        assertEquals(
            PlanetKeyTranslator.Result.RemapModified(44),
            translator.translate(KeyEvent.KEYCODE_Y, 21, KeyEvent.ACTION_DOWN, 0, ctrlMeta, 0, de, true),
        )
        assertEquals(
            PlanetKeyTranslator.Result.RemapModified(44),
            translator.translate(KeyEvent.KEYCODE_Y, 21, KeyEvent.ACTION_UP, 0, 0, 0, de, true),
        )

        val fr = PlanetKeyboards.layout("fr", PlanetModel.COSMO)
        assertEquals(
            PlanetKeyTranslator.Result.RemapModified(44),
            translator.translate(KeyEvent.KEYCODE_W, 17, KeyEvent.ACTION_DOWN, 0, ctrlMeta, 0, fr, true),
        )
        assertEquals(
            PlanetKeyTranslator.Result.RemapModified(44),
            translator.translate(KeyEvent.KEYCODE_W, 17, KeyEvent.ACTION_UP, 0, 0, 0, fr, true),
        )

        val uk = PlanetKeyboards.layout("gb", PlanetModel.COSMO)
        assertEquals(
            PlanetKeyTranslator.Result.Consume,
            translator.translate(KeyEvent.KEYCODE_TAB, 15, KeyEvent.ACTION_DOWN, 0, KeyEvent.META_FUNCTION_ON, 0, uk, true),
        )
        translator.translate(KeyEvent.KEYCODE_TAB, 15, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)
        assertEquals(
            PlanetKeyTranslator.Result.TypeText("A", ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_A, 30, KeyEvent.ACTION_DOWN, 0, 0, 'a'.code, uk, true),
        )
        translator.translate(KeyEvent.KEYCODE_A, 30, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)
        assertEquals(
            PlanetKeyTranslator.Result.TypeText("a", ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_A, 30, KeyEvent.ACTION_DOWN, 0, KeyEvent.META_SHIFT_ON, 'A'.code, uk, true),
        )
        translator.translate(KeyEvent.KEYCODE_A, 30, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)
        translator.translate(KeyEvent.KEYCODE_TAB, 15, KeyEvent.ACTION_DOWN, 0, KeyEvent.META_FUNCTION_ON, 0, uk, true)
        translator.translate(KeyEvent.KEYCODE_TAB, 15, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)

        val ru = PlanetKeyboards.layout("ru", PlanetModel.COSMO)
        assertEquals(
            PlanetKeyTranslator.Result.TypeText("ф", ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_A, 30, KeyEvent.ACTION_DOWN, 0, 0, 'ф'.code, ru, true),
        )
        translator.translate(KeyEvent.KEYCODE_A, 30, KeyEvent.ACTION_UP, 0, 0, 0, ru, true)

        assertEquals(
            PlanetKeyTranslator.Result.TypeText("-", ctrl = false, alt = false, meta = false),
            translator.translate(KeyEvent.KEYCODE_O, 24, KeyEvent.ACTION_DOWN, 0, KeyEvent.META_FUNCTION_ON, '-'.code, null, false),
        )
    }

    @Test
    fun planetTranslatedAsciiMapsToExactUsEvdevChords() {
        val translator = PlanetKeyTranslator()
        val uk = PlanetKeyboards.layout("gb", PlanetModel.COSMO)
        val cases =
            listOf(
                Triple(KeyEvent.KEYCODE_O, 24, KeyEvent.META_FUNCTION_ON) to (Keys.KEY_MINUS to false),
                Triple(KeyEvent.KEYCODE_P, 25, KeyEvent.META_FUNCTION_ON) to (Keys.KEY_EQUAL to false),
                Triple(KeyEvent.KEYCODE_I, 23, KeyEvent.META_FUNCTION_ON) to (Keys.KEY_EQUAL to true),
                Triple(KeyEvent.KEYCODE_J, 36, KeyEvent.META_FUNCTION_ON) to (Keys.KEY_MINUS to true),
                Triple(KeyEvent.KEYCODE_1, 2, KeyEvent.META_FUNCTION_ON) to (43 to true),
                Triple(KeyEvent.KEYCODE_3, 4, KeyEvent.META_FUNCTION_ON) to (43 to false),
                Triple(KeyEvent.KEYCODE_7, 8, KeyEvent.META_FUNCTION_ON) to (26 to false),
                Triple(KeyEvent.KEYCODE_8, 9, KeyEvent.META_FUNCTION_ON) to (27 to false),
                Triple(KeyEvent.KEYCODE_9, 10, KeyEvent.META_FUNCTION_ON) to (26 to true),
                Triple(KeyEvent.KEYCODE_0, 11, KeyEvent.META_FUNCTION_ON) to (27 to true),
            )
        for ((input, expected) in cases) {
            val (keyCode, scanCode, meta) = input
            val res = translator.translate(keyCode, scanCode, KeyEvent.ACTION_DOWN, 0, meta, 0, uk, true)
            translator.translate(keyCode, scanCode, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)
            assertTrue("expected TypeText for $input, got $res", res is PlanetKeyTranslator.Result.TypeText)
            val ch = (res as PlanetKeyTranslator.Result.TypeText).text.single()
            assertEquals("evdev pair for '$ch'", expected, KeyNames.forChar(ch))
        }
    }

    @Test
    fun endToEndPlanetFnKeysProduceExactTerminalEscapeSequences() {
        HostNative.load("vt.c", extra = HostNative.ghosttyVt())
        val vt = Vt(40, 8)
        val tk = TerminalKeyboard()
        val translator = PlanetKeyTranslator()
        val uk = PlanetKeyboards.layout("gb", PlanetModel.COSMO)
        try {
            fun sendTranslated(
                keyCode: Int,
                scanCode: Int,
                meta: Int,
            ): String {
                val res = translator.translate(keyCode, scanCode, KeyEvent.ACTION_DOWN, 0, meta, 0, uk, true)
                translator.translate(keyCode, scanCode, KeyEvent.ACTION_UP, 0, 0, 0, uk, true)
                return when (res) {
                    is PlanetKeyTranslator.Result.TypeText -> {
                        val out = StringBuilder()
                        if (res.ctrl) tk.key(vt, Keys.KEY_LEFTCTRL, true)
                        if (res.alt) tk.key(vt, Keys.KEY_LEFTALT, true)
                        for (c in res.text) {
                            val mapped = KeyNames.forChar(c)
                            assertNotNull("char $c", mapped)
                            val (code, shift) = mapped!!
                            for ((k, down) in typingKeys(code, shift, emptyList())) {
                                val a = tk.key(vt, k, down)
                                if (a is TerminalKeyboard.Action.Send) out.append(a.bytes.decodeToString())
                            }
                        }
                        if (res.alt) tk.key(vt, Keys.KEY_LEFTALT, false)
                        if (res.ctrl) tk.key(vt, Keys.KEY_LEFTCTRL, false)
                        out.toString()
                    }
                    is PlanetKeyTranslator.Result.TapSpecial -> {
                        val a = tk.key(vt, res.evdev, true)
                        tk.key(vt, res.evdev, false)
                        (a as? TerminalKeyboard.Action.Send)?.bytes?.decodeToString().orEmpty()
                    }
                    else -> ""
                }
            }

            assertEquals("-", sendTranslated(KeyEvent.KEYCODE_O, 24, KeyEvent.META_FUNCTION_ON))
            assertEquals("=", sendTranslated(KeyEvent.KEYCODE_P, 25, KeyEvent.META_FUNCTION_ON))
            assertEquals("+", sendTranslated(KeyEvent.KEYCODE_I, 23, KeyEvent.META_FUNCTION_ON))
            assertEquals("_", sendTranslated(KeyEvent.KEYCODE_J, 36, KeyEvent.META_FUNCTION_ON))
            assertEquals("|", sendTranslated(KeyEvent.KEYCODE_1, 2, KeyEvent.META_FUNCTION_ON))
            assertEquals("[", sendTranslated(KeyEvent.KEYCODE_7, 8, KeyEvent.META_FUNCTION_ON))
            assertEquals("}", sendTranslated(KeyEvent.KEYCODE_0, 11, KeyEvent.META_FUNCTION_ON))
            assertEquals("\u001bOP", sendTranslated(KeyEvent.KEYCODE_1, 2, KeyEvent.META_SHIFT_ON or KeyEvent.META_FUNCTION_ON))
            assertEquals("\u001b[5~", sendTranslated(KeyEvent.KEYCODE_DPAD_UP, 103, KeyEvent.META_FUNCTION_ON))
            assertEquals("\u001b[3~", sendTranslated(KeyEvent.KEYCODE_DEL, 14, KeyEvent.META_SHIFT_ON))
            assertEquals("\u001b[91;5u", sendTranslated(KeyEvent.KEYCODE_7, 8, KeyEvent.META_CTRL_ON or KeyEvent.META_FUNCTION_ON))
            assertEquals("\u001d", sendTranslated(KeyEvent.KEYCODE_8, 9, KeyEvent.META_CTRL_ON or KeyEvent.META_FUNCTION_ON))
            assertEquals("\u001c", sendTranslated(KeyEvent.KEYCODE_3, 4, KeyEvent.META_CTRL_ON or KeyEvent.META_FUNCTION_ON))
            assertEquals("\u001f", sendTranslated(KeyEvent.KEYCODE_J, 36, KeyEvent.META_CTRL_ON or KeyEvent.META_FUNCTION_ON))
        } finally {
            vt.close()
        }
    }
}
