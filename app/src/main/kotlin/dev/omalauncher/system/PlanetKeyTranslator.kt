package dev.omalauncher.system

import android.view.KeyEvent
import dev.omalauncher.wayland.Keys

class PlanetKeyTranslator {
    sealed interface Result {
        data object PassThrough : Result

        data object Consume : Result

        data object PassToAndroid : Result

        data class TypeText(
            val text: String,
            val ctrl: Boolean,
            val alt: Boolean,
            val meta: Boolean,
        ) : Result

        data class TapSpecial(
            val evdev: Int,
            val consumesShift: Boolean,
            val ctrl: Boolean,
            val alt: Boolean,
            val meta: Boolean,
        ) : Result

        data class RemapModified(
            val evdev: Int,
        ) : Result
    }

    private var fnHeld = false
    private var capsLockState = false
    private var pendingDead: Char? = null
    private val swallowedKeys = mutableSetOf<Int>()
    private val remappedKeys = mutableMapOf<Int, Int>()

    val isFnHeld: Boolean get() = fnHeld

    fun reset() {
        fnHeld = false
        pendingDead = null
        swallowedKeys.clear()
        remappedKeys.clear()
    }

    fun translate(
        keyCode: Int,
        scanCode: Int,
        action: Int,
        repeatCount: Int,
        metaState: Int,
        unicodeChar: Int,
        layout: PlanetKeyboardLayout?,
        appliesToPlanet: Boolean,
    ): Result {
        if (keyCode == KeyEvent.KEYCODE_FUNCTION || scanCode == Keys.KEY_FN) {
            when (action) {
                KeyEvent.ACTION_DOWN -> fnHeld = true
                KeyEvent.ACTION_UP -> fnHeld = false
            }
            return Result.Consume
        }

        if (action == KeyEvent.ACTION_UP) {
            if (swallowedKeys.remove(keyCode)) return Result.Consume
            val remapped = remappedKeys.remove(keyCode)
            if (remapped != null) return Result.RemapModified(remapped)
            return Result.PassThrough
        }

        if (action != KeyEvent.ACTION_DOWN) return Result.PassThrough

        val fn = ((metaState and KeyEvent.META_FUNCTION_ON) != 0) || fnHeld
        val shift = (metaState and KeyEvent.META_SHIFT_ON) != 0
        val ctrl = (metaState and KeyEvent.META_CTRL_ON) != 0
        val alt = (metaState and KeyEvent.META_ALT_ON) != 0
        val meta = (metaState and KeyEvent.META_META_ON) != 0
        val capsLock = ((metaState and KeyEvent.META_CAPS_LOCK_ON) != 0) || capsLockState

        if (!appliesToPlanet || layout == null) {
            if (fn && !ctrl && !alt && !meta && unicodeChar > 0 && !Character.isISOControl(unicodeChar)) {
                swallowedKeys += keyCode
                return Result.TypeText(String(Character.toChars(unicodeChar)), ctrl = false, alt = false, meta = false)
            }
            return Result.PassThrough
        }

        val evdev = Keys.evdevForKeyCode(keyCode) ?: scanCode.takeIf { it > 0 } ?: return Result.PassThrough
        if (evdev == Keys.KEY_CAPSLOCK) {
            swallowedKeys += keyCode
            if (repeatCount == 0) capsLockState = !capsLockState
            return Result.Consume
        }
        if (Keys.isModifier(evdev)) return Result.PassThrough

        if (!fn && (ctrl || alt || meta)) {
            pendingDead = null
            val baseLetter = layout.baseAsciiLetter(evdev)
            if (baseLetter != null) {
                val targetEvdev = Keys.evdevForAsciiLetter(baseLetter)
                if (targetEvdev != null && targetEvdev != evdev) {
                    remappedKeys[keyCode] = targetEvdev
                    return Result.RemapModified(targetEvdev)
                }
            }
            return Result.PassThrough
        }

        if (!fn && layout.dualScript != null && unicodeChar >= 0x0370 && !Character.isISOControl(unicodeChar)) {
            pendingDead = null
            swallowedKeys += keyCode
            return Result.TypeText(String(Character.toChars(unicodeChar)), ctrl = false, alt = false, meta = false)
        }

        val resolved = layout.resolve(evdev, shift = shift, fn = fn, capsLock = capsLock) ?: return Result.PassThrough
        return when (resolved) {
            is KeyAction.System -> if (fn) Result.PassToAndroid else Result.PassThrough
            KeyAction.None -> Result.PassThrough
            is KeyAction.Dead -> {
                swallowedKeys += keyCode
                val previous = pendingDead
                if (previous != null) {
                    pendingDead = null
                    Result.TypeText(PlanetKeyboards.combineDead(previous, resolved.mark), ctrl = false, alt = false, meta = false)
                } else {
                    pendingDead = resolved.mark
                    Result.Consume
                }
            }
            is KeyAction.Special -> {
                if (resolved.evdev == Keys.KEY_CAPSLOCK) {
                    swallowedKeys += keyCode
                    if (repeatCount == 0) capsLockState = !capsLockState
                    Result.Consume
                } else if (!fn && !shift && resolved.evdev == evdev) {
                    Result.PassThrough
                } else {
                    swallowedKeys += keyCode
                    Result.TapSpecial(resolved.evdev, resolved.consumesShift, ctrl, alt, meta)
                }
            }
            is KeyAction.Text -> {
                swallowedKeys += keyCode
                val dead = pendingDead
                if (dead != null && !ctrl && !alt && !meta && resolved.text.length == 1) {
                    pendingDead = null
                    Result.TypeText(PlanetKeyboards.combineDead(dead, resolved.text[0]), ctrl = false, alt = false, meta = false)
                } else {
                    if (dead != null) pendingDead = null
                    Result.TypeText(resolved.text, ctrl, alt, meta)
                }
            }
        }
    }
}
