package dev.omalauncher.ui

import android.view.KeyEvent

internal object SuperKey {
    fun isLeftCtrl(metaState: Int): Boolean =
        (metaState and KeyEvent.META_CTRL_ON) != 0 && (metaState and KeyEvent.META_CTRL_RIGHT_ON) == 0

    fun isHomeShortcut(
        keyCode: Int,
        metaState: Int,
        terminalActive: Boolean,
    ): Boolean {
        if ((metaState and KeyEvent.META_META_ON) != 0) return true
        if (!isLeftCtrl(metaState)) return false
        return when (keyCode) {
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9,
            KeyEvent.KEYCODE_ESCAPE,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_ENTER,
            -> true
            KeyEvent.KEYCODE_D,
            KeyEvent.KEYCODE_T,
            KeyEvent.KEYCODE_A,
            KeyEvent.KEYCODE_F,
            -> !terminalActive
            else -> false
        }
    }

    fun isWindowBackShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean = keyCode == KeyEvent.KEYCODE_ESCAPE && ((metaState and KeyEvent.META_META_ON) != 0 || isLeftCtrl(metaState))

    fun isWindowCloseShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean =
        keyCode == KeyEvent.KEYCODE_W &&
            ((metaState and KeyEvent.META_META_ON) != 0 || (isLeftCtrl(metaState) && (metaState and KeyEvent.META_SHIFT_ON) != 0))

    fun isWindowWorkspaceShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean = keyCode in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 && ((metaState and KeyEvent.META_META_ON) != 0 || isLeftCtrl(metaState))

    fun isWindowFullScreenShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean =
        keyCode == KeyEvent.KEYCODE_F &&
            ((metaState and KeyEvent.META_META_ON) != 0 || (isLeftCtrl(metaState) && (metaState and KeyEvent.META_SHIFT_ON) != 0))

    fun isWindowCycleShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean = keyCode == KeyEvent.KEYCODE_TAB && ((metaState and KeyEvent.META_META_ON) != 0 || isLeftCtrl(metaState))

    fun isZoomInShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean =
        (keyCode == KeyEvent.KEYCODE_EQUALS || keyCode == KeyEvent.KEYCODE_PLUS || keyCode == KeyEvent.KEYCODE_NUMPAD_ADD) &&
            ((metaState and KeyEvent.META_META_ON) != 0 || isLeftCtrl(metaState))

    fun isZoomOutShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean =
        (keyCode == KeyEvent.KEYCODE_MINUS || keyCode == KeyEvent.KEYCODE_NUMPAD_SUBTRACT) &&
            ((metaState and KeyEvent.META_META_ON) != 0 || isLeftCtrl(metaState))

    fun isZoomResetShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean =
        (keyCode == KeyEvent.KEYCODE_0 || keyCode == KeyEvent.KEYCODE_NUMPAD_0) &&
            ((metaState and KeyEvent.META_META_ON) != 0 || isLeftCtrl(metaState))

    fun customShortcutLetter(
        keyCode: Int,
        metaState: Int,
    ): Char? {
        if (!isLeftCtrl(metaState) || (metaState and KeyEvent.META_SHIFT_ON) == 0) return null
        if (keyCode !in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z) return null
        val letter = ('A' + (keyCode - KeyEvent.KEYCODE_A))
        return if (letter == 'F' || letter == 'W') null else letter
    }

    fun isStayAwakeShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean =
        keyCode == KeyEvent.KEYCODE_Z &&
            ((metaState and KeyEvent.META_FUNCTION_ON) != 0 || (isLeftCtrl(metaState) && (metaState and KeyEvent.META_ALT_ON) != 0))

    fun isDisplayOffShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean =
        keyCode == KeyEvent.KEYCODE_X &&
            ((metaState and KeyEvent.META_FUNCTION_ON) != 0 || (isLeftCtrl(metaState) && (metaState and KeyEvent.META_ALT_ON) != 0))

    fun isModifierOnlyKey(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_FUNCTION ||
            keyCode == KeyEvent.KEYCODE_CTRL_LEFT ||
            keyCode == KeyEvent.KEYCODE_CTRL_RIGHT ||
            keyCode == KeyEvent.KEYCODE_ALT_LEFT ||
            keyCode == KeyEvent.KEYCODE_ALT_RIGHT ||
            keyCode == KeyEvent.KEYCODE_SHIFT_LEFT ||
            keyCode == KeyEvent.KEYCODE_SHIFT_RIGHT ||
            keyCode == KeyEvent.KEYCODE_META_LEFT ||
            keyCode == KeyEvent.KEYCODE_META_RIGHT

    fun isKeyboardShortcut(
        keyCode: Int,
        metaState: Int,
    ): Boolean {
        if ((metaState and KeyEvent.META_META_ON) != 0) return true
        if (!isLeftCtrl(metaState)) return false
        return keyCode == KeyEvent.KEYCODE_ENTER || (keyCode == KeyEvent.KEYCODE_W && (metaState and KeyEvent.META_SHIFT_ON) != 0)
    }

    fun isHomeShortcut(
        event: KeyEvent,
        terminalActive: Boolean,
    ): Boolean = isHomeShortcut(event.keyCode, event.metaState, terminalActive)

    fun isWindowBackShortcut(event: KeyEvent): Boolean = isWindowBackShortcut(event.keyCode, event.metaState)

    fun isWindowCloseShortcut(event: KeyEvent): Boolean = isWindowCloseShortcut(event.keyCode, event.metaState)

    fun isWindowWorkspaceShortcut(event: KeyEvent): Boolean = isWindowWorkspaceShortcut(event.keyCode, event.metaState)

    fun isWindowFullScreenShortcut(event: KeyEvent): Boolean = isWindowFullScreenShortcut(event.keyCode, event.metaState)

    fun isWindowCycleShortcut(event: KeyEvent): Boolean = isWindowCycleShortcut(event.keyCode, event.metaState)

    fun isZoomInShortcut(event: KeyEvent): Boolean = isZoomInShortcut(event.keyCode, event.metaState)

    fun isZoomOutShortcut(event: KeyEvent): Boolean = isZoomOutShortcut(event.keyCode, event.metaState)

    fun isZoomResetShortcut(event: KeyEvent): Boolean = isZoomResetShortcut(event.keyCode, event.metaState)

    fun customShortcutLetter(event: KeyEvent): Char? = customShortcutLetter(event.keyCode, event.metaState)

    fun isStayAwakeShortcut(event: KeyEvent): Boolean = isStayAwakeShortcut(event.keyCode, event.metaState)

    fun isDisplayOffShortcut(event: KeyEvent): Boolean = isDisplayOffShortcut(event.keyCode, event.metaState)

    fun isKeyboardShortcut(event: KeyEvent): Boolean = isKeyboardShortcut(event.keyCode, event.metaState)
}
