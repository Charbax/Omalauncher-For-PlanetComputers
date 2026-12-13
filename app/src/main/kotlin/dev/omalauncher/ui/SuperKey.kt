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

    fun isKeyboardShortcut(event: KeyEvent): Boolean = isKeyboardShortcut(event.keyCode, event.metaState)
}
