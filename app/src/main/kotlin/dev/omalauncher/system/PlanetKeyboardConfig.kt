package dev.omalauncher.system

import android.content.Context
import android.os.Build
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import java.util.Locale

enum class DetectionSource {
    HARDWARE_BUILD,
    INPUT_DEVICE,
    KEY_CHARACTER_MAP,
    SYSTEM_LOCALE,
    DEFAULT_FALLBACK,
    NOT_DETECTED,
}

data class DetectedModel(
    val model: PlanetModel,
    val source: DetectionSource,
    val inputDeviceName: String?,
)

data class DetectedLayout(
    val layoutId: String,
    val source: DetectionSource,
)

data class DetectionResult(
    val model: DetectedModel,
    val layout: DetectedLayout,
    val deviceLabel: String,
)

data class KcmProbeKey(
    val evdev: Int,
    val keyCode: Int,
    val shift: Boolean,
    val fn: Boolean,
)

object PlanetKeyboardDetector {
    val PROBE_KEYS: List<KcmProbeKey> =
        listOf(
            KcmProbeKey(16, KeyEvent.KEYCODE_Q, shift = false, fn = false),
            KcmProbeKey(17, KeyEvent.KEYCODE_W, shift = false, fn = false),
            KcmProbeKey(18, KeyEvent.KEYCODE_E, shift = false, fn = false),
            KcmProbeKey(21, KeyEvent.KEYCODE_Y, shift = false, fn = false),
            KcmProbeKey(44, KeyEvent.KEYCODE_Z, shift = false, fn = false),
            KcmProbeKey(40, KeyEvent.KEYCODE_APOSTROPHE, shift = false, fn = false),
            KcmProbeKey(51, KeyEvent.KEYCODE_COMMA, shift = false, fn = false),
            KcmProbeKey(52, KeyEvent.KEYCODE_PERIOD, shift = false, fn = false),
            KcmProbeKey(2, KeyEvent.KEYCODE_1, shift = false, fn = false),
            KcmProbeKey(3, KeyEvent.KEYCODE_2, shift = false, fn = false),
            KcmProbeKey(11, KeyEvent.KEYCODE_0, shift = false, fn = false),
            KcmProbeKey(2, KeyEvent.KEYCODE_1, shift = true, fn = false),
            KcmProbeKey(3, KeyEvent.KEYCODE_2, shift = true, fn = false),
            KcmProbeKey(4, KeyEvent.KEYCODE_3, shift = true, fn = false),
            KcmProbeKey(5, KeyEvent.KEYCODE_4, shift = true, fn = false),
            KcmProbeKey(7, KeyEvent.KEYCODE_6, shift = true, fn = false),
            KcmProbeKey(8, KeyEvent.KEYCODE_7, shift = true, fn = false),
            KcmProbeKey(11, KeyEvent.KEYCODE_0, shift = true, fn = false),
            KcmProbeKey(51, KeyEvent.KEYCODE_COMMA, shift = true, fn = false),
            KcmProbeKey(52, KeyEvent.KEYCODE_PERIOD, shift = true, fn = false),
            KcmProbeKey(40, KeyEvent.KEYCODE_APOSTROPHE, shift = true, fn = false),
            KcmProbeKey(2, KeyEvent.KEYCODE_1, shift = false, fn = true),
            KcmProbeKey(3, KeyEvent.KEYCODE_2, shift = false, fn = true),
            KcmProbeKey(4, KeyEvent.KEYCODE_3, shift = false, fn = true),
            KcmProbeKey(23, KeyEvent.KEYCODE_I, shift = false, fn = true),
            KcmProbeKey(24, KeyEvent.KEYCODE_O, shift = false, fn = true),
            KcmProbeKey(25, KeyEvent.KEYCODE_P, shift = false, fn = true),
            KcmProbeKey(30, KeyEvent.KEYCODE_A, shift = false, fn = true),
            KcmProbeKey(37, KeyEvent.KEYCODE_K, shift = false, fn = true),
            KcmProbeKey(38, KeyEvent.KEYCODE_L, shift = false, fn = true),
            KcmProbeKey(50, KeyEvent.KEYCODE_M, shift = false, fn = true),
        )

    private val genericUsBase: Map<Int, Int> =
        mapOf(
            16 to 'q'.code,
            17 to 'w'.code,
            18 to 'e'.code,
            21 to 'y'.code,
            44 to 'z'.code,
            40 to '\''.code,
            51 to ','.code,
            52 to '.'.code,
            2 to '1'.code,
            3 to '2'.code,
            11 to '0'.code,
            23 to 'i'.code,
            24 to 'o'.code,
            25 to 'p'.code,
            30 to 'a'.code,
            37 to 'k'.code,
            38 to 'l'.code,
            50 to 'm'.code,
        )

    private val genericUsShift: Map<Int, Int> =
        mapOf(
            2 to '!'.code,
            3 to '@'.code,
            4 to '#'.code,
            5 to '$'.code,
            7 to '^'.code,
            8 to '&'.code,
            11 to ')'.code,
            51 to '<'.code,
            52 to '>'.code,
            40 to '"'.code,
        )

    fun isPlanetInputDeviceName(name: String?): Boolean {
        val lower = name?.trim()?.lowercase(Locale.ROOT) ?: return false
        return lower == "integrated keyboard" ||
            lower.contains("aw9523") ||
            lower.contains("planet") ||
            lower.contains("cosmo") ||
            lower.contains("astro") ||
            lower.contains("gemini")
    }

    fun detectModel(
        model: String,
        device: String,
        product: String,
        manufacturer: String,
        brand: String,
        hardware: String,
        sdkInt: Int,
        inputDeviceNames: List<String>,
    ): DetectedModel {
        val m = model.lowercase(Locale.ROOT)
        val d = device.lowercase(Locale.ROOT)
        val p = product.lowercase(Locale.ROOT)
        val mfg = manufacturer.lowercase(Locale.ROOT)
        val b = brand.lowercase(Locale.ROOT)
        val hw = hardware.lowercase(Locale.ROOT)
        val internalName = inputDeviceNames.firstOrNull { isPlanetInputDeviceName(it) }

        if (m.contains("cosmo") || d.contains("cosmo") || p.contains("cosmo")) {
            return DetectedModel(PlanetModel.COSMO, DetectionSource.HARDWARE_BUILD, internalName)
        }
        if (m.contains("astro") || d.contains("astro") || p.contains("astro")) {
            return DetectedModel(PlanetModel.ASTRO, DetectionSource.HARDWARE_BUILD, internalName)
        }
        val isPlanetBrand = mfg.contains("planet") || b.contains("planet")
        if (isPlanetBrand) {
            val guessed = if (hw.contains("mt6873") || sdkInt >= 30) PlanetModel.ASTRO else PlanetModel.COSMO
            return DetectedModel(guessed, DetectionSource.HARDWARE_BUILD, internalName)
        }
        if (internalName != null) {
            val guessed = if (hw.contains("mt6873") || sdkInt >= 30) PlanetModel.ASTRO else PlanetModel.COSMO
            return DetectedModel(guessed, DetectionSource.INPUT_DEVICE, internalName)
        }
        return DetectedModel(PlanetModel.STANDARD, DetectionSource.NOT_DETECTED, null)
    }

    fun localeToLayoutId(localeTag: String?): String? {
        val raw = localeTag?.trim()?.replace('_', '-')?.lowercase(Locale.ROOT).orEmpty()
        if (raw.isEmpty()) return null
        val parts = raw.split('-')
        val lang = parts.getOrNull(0).orEmpty()
        val region = parts.getOrNull(1).orEmpty()
        return when (lang) {
            "en" ->
                when (region) {
                    "us", "ca" -> "us"
                    "ie" -> "ie"
                    "gb", "uk", "au", "nz" -> "gb"
                    else -> null
                }
            "de" ->
                when (region) {
                    "ch" -> "ch-de"
                    "at" -> "at"
                    else -> "de"
                }
            "fr" ->
                when (region) {
                    "be" -> "be"
                    "ch" -> "ch-de"
                    else -> "fr"
                }
            "nl" -> if (region == "be") "be" else null
            "it" -> "it"
            "ca" -> "cat"
            "es" -> "es"
            "pt" -> "pt"
            "sv" -> "se"
            "fi" -> "fi"
            "nb", "nn", "no" -> "no"
            "da" -> "dk"
            "ja" -> "jp"
            "ru" -> "ru"
            "ar" -> "ara"
            "cs" -> "cz"
            "sk" -> "sk"
            "hr" -> "hr"
            "el" -> "gr"
            "hu" -> "hu"
            "pl" -> "pl"
            else -> null
        }
    }

    fun detectLayout(
        kcmProbes: Map<KcmProbeKey, Int>,
        localeTag: String?,
        model: PlanetModel = PlanetModel.COSMO,
    ): DetectedLayout {
        val localePreferred = localeToLayoutId(localeTag)
        if (hasRegionalOrFnKcmSignal(kcmProbes)) {
            val layouts = PlanetKeyboards.layoutsFor(model)
            var bestId: String? = null
            var bestScore = -1
            for (layout in layouts) {
                var score = 0
                for ((probe, actualCp) in kcmProbes) {
                    if (actualCp <= 0) continue
                    val expected =
                        when (val act = layout.resolve(probe.evdev, probe.shift, probe.fn, capsLock = false)) {
                            is KeyAction.Text -> if (act.text.length == 1) act.text[0].code else -1
                            else -> -1
                        }
                    if (expected == actualCp) {
                        score +=
                            when {
                                probe.fn -> 4
                                actualCp > 0x7f -> 3
                                probe.evdev in setOf(16, 21, 40, 44, 3, 4) -> 2
                                else -> 1
                            }
                    } else if (probe.fn && expected > 0 && actualCp != genericUsBase[probe.evdev]) {
                        score -= 2
                    } else if (!probe.fn && expected > 0) {
                        score -= 1
                    }
                }
                if (layout.id == localePreferred) score += 1
                if (score > bestScore) {
                    bestScore = score
                    bestId = layout.id
                }
            }
            if (bestId != null && bestScore >= 6) {
                return DetectedLayout(bestId, DetectionSource.KEY_CHARACTER_MAP)
            }
        }
        if (localePreferred != null) {
            return DetectedLayout(localePreferred, DetectionSource.SYSTEM_LOCALE)
        }
        return DetectedLayout(PlanetKeyboards.DEFAULT_LAYOUT_ID, DetectionSource.DEFAULT_FALLBACK)
    }

    private fun hasRegionalOrFnKcmSignal(probes: Map<KcmProbeKey, Int>): Boolean {
        if (probes.isEmpty()) return false
        var fnDistinct = 0
        var baseShiftDistinct = 0
        for ((probe, cp) in probes) {
            if (cp <= 0) continue
            if (probe.fn) {
                val base = genericUsBase[probe.evdev]
                if (base != null && cp != base) fnDistinct++
            } else if (probe.shift) {
                val expected = genericUsShift[probe.evdev]
                if (expected != null && cp != expected) baseShiftDistinct++
            } else {
                val expected = genericUsBase[probe.evdev]
                if (expected != null && cp != expected) baseShiftDistinct++
            }
        }
        return fnDistinct >= 2 || baseShiftDistinct >= 1
    }

    fun detect(context: Context): DetectionResult {
        val hardwareDevices: List<InputDevice> =
            runCatching {
                InputDevice.getDeviceIds().toList().mapNotNull { id ->
                    InputDevice.getDevice(id)?.takeIf {
                        !it.isVirtual && it.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
                    }
                }
            }.getOrDefault(emptyList())

        val names = hardwareDevices.mapNotNull { it.name }
        val detectedModel =
            detectModel(
                model = Build.MODEL.orEmpty(),
                device = Build.DEVICE.orEmpty(),
                product = Build.PRODUCT.orEmpty(),
                manufacturer = Build.MANUFACTURER.orEmpty(),
                brand = Build.BRAND.orEmpty(),
                hardware = Build.HARDWARE.orEmpty(),
                sdkInt = Build.VERSION.SDK_INT,
                inputDeviceNames = names,
            )

        val preferredDevice =
            hardwareDevices.firstOrNull { isPlanetInputDeviceName(it.name) }
                ?: hardwareDevices.firstOrNull()

        val probes =
            preferredDevice?.keyCharacterMap?.let { kcm ->
                buildMap {
                    for (probe in PROBE_KEYS) {
                        val meta =
                            (if (probe.shift) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0) or
                                (if (probe.fn) KeyEvent.META_FUNCTION_ON else 0)
                        val ch = runCatching { kcm.get(probe.keyCode, meta) }.getOrDefault(0)
                        val masked = ch and KeyCharacterMap.COMBINING_ACCENT_MASK
                        if (masked > 0) put(probe, masked)
                    }
                }
            }.orEmpty()

        val localeTag = currentLocaleTag(context)
        val detectedLayout = detectLayout(probes, localeTag, detectedModel.model)
        val deviceLabel = listOf(Build.MANUFACTURER, Build.MODEL).filter { !it.isNullOrBlank() }.joinToString(" ").ifBlank { Build.DEVICE.orEmpty() }
        return DetectionResult(detectedModel, detectedLayout, deviceLabel)
    }

    private fun currentLocaleTag(context: Context): String {
        val imeTag =
            runCatching {
                val imm = context.getSystemService(InputMethodManager::class.java)
                val subtype = imm?.currentInputMethodSubtype
                @Suppress("DEPRECATION")
                subtype?.languageTag?.ifEmpty { subtype.locale }.orEmpty()
            }.getOrDefault("")
        if (imeTag.isNotBlank() && localeToLayoutId(imeTag) != null) return imeTag
        return Locale.getDefault().toLanguageTag()
    }
}

class PlanetKeyboardConfig(
    private val context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var detected by mutableStateOf(PlanetKeyboardDetector.detect(context))
        private set

    var selectedModel by mutableStateOf(PlanetModel.fromId(prefs.getString(KEY_MODEL, null)))
        private set

    var selectedLayoutId by mutableStateOf(prefs.getString(KEY_LAYOUT, null)?.takeIf { id -> PlanetKeyboards.allLayouts.any { it.id == id } })
        private set

    val effectiveModel: PlanetModel
        get() = selectedModel ?: detected.model.model

    val effectiveLayoutId: String
        get() = selectedLayoutId ?: detected.layout.layoutId

    val effectiveLayout: PlanetKeyboardLayout
        get() = PlanetKeyboards.layout(effectiveLayoutId, effectiveModel)

    val isPlanetActive: Boolean
        get() = effectiveModel == PlanetModel.COSMO || effectiveModel == PlanetModel.ASTRO

    fun refreshDetection() {
        detected = PlanetKeyboardDetector.detect(context)
    }

    fun selectModel(model: PlanetModel?) {
        selectedModel = model
        prefs.edit {
            if (model == null) remove(KEY_MODEL) else putString(KEY_MODEL, model.id)
        }
    }

    fun selectLayout(layoutId: String?) {
        val clean = layoutId?.takeIf { id -> PlanetKeyboards.allLayouts.any { it.id == id } }
        selectedLayoutId = clean
        prefs.edit {
            if (clean == null) remove(KEY_LAYOUT) else putString(KEY_LAYOUT, clean)
        }
    }

    fun appliesToDevice(
        deviceName: String?,
        isVirtual: Boolean,
    ): Boolean {
        if (isVirtual) return false
        val manual = selectedModel
        if (manual == PlanetModel.STANDARD) return false
        if (manual == PlanetModel.COSMO || manual == PlanetModel.ASTRO) return true
        if (!isPlanetActive) return false
        if (deviceName.isNullOrBlank()) return true
        return PlanetKeyboardDetector.isPlanetInputDeviceName(deviceName)
    }

    companion object {
        private const val PREFS_NAME = "planet_keyboard"
        private const val KEY_MODEL = "model"
        private const val KEY_LAYOUT = "layout"
    }
}
