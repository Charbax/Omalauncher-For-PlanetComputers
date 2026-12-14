package dev.omalauncher.ui

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperKeyTest {
    private val leftCtrl = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
    private val rightCtrl = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_RIGHT_ON
    private val meta = KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON

    @Test
    fun leftCtrlSwitchesWorkspacesOnHomeAndInTerminal() {
        assertTrue(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_1, leftCtrl, terminalActive = false))
        assertTrue(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_3, leftCtrl, terminalActive = true))
        assertTrue(SuperKey.isWindowWorkspaceShortcut(KeyEvent.KEYCODE_2, leftCtrl))
        assertFalse(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_1, rightCtrl, terminalActive = false))
    }

    @Test
    fun leftCtrlShortcutsDoNotStealTerminalControlLetters() {
        assertTrue(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_D, leftCtrl, terminalActive = false))
        assertTrue(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_T, leftCtrl, terminalActive = false))
        assertTrue(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_A, leftCtrl, terminalActive = false))
        assertFalse(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_D, leftCtrl, terminalActive = true))
        assertFalse(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_T, leftCtrl, terminalActive = true))
        assertFalse(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_A, leftCtrl, terminalActive = true))
        assertFalse(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_C, leftCtrl, terminalActive = false))
        assertFalse(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_C, leftCtrl, terminalActive = true))
    }

    @Test
    fun windowBackAndCloseShortcutsPreserveCtrlW() {
        assertTrue(SuperKey.isWindowBackShortcut(KeyEvent.KEYCODE_ESCAPE, leftCtrl))
        assertTrue(SuperKey.isWindowBackShortcut(KeyEvent.KEYCODE_ESCAPE, meta))
        assertFalse(SuperKey.isWindowCloseShortcut(KeyEvent.KEYCODE_W, leftCtrl))
        assertTrue(SuperKey.isWindowCloseShortcut(KeyEvent.KEYCODE_W, leftCtrl or KeyEvent.META_SHIFT_ON))
        assertTrue(SuperKey.isWindowCloseShortcut(KeyEvent.KEYCODE_W, meta))
        assertTrue(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_F, leftCtrl, terminalActive = false))
        assertFalse(SuperKey.isHomeShortcut(KeyEvent.KEYCODE_F, leftCtrl, terminalActive = true))
        assertFalse(SuperKey.isWindowFullScreenShortcut(KeyEvent.KEYCODE_F, leftCtrl))
        assertTrue(SuperKey.isWindowFullScreenShortcut(KeyEvent.KEYCODE_F, leftCtrl or KeyEvent.META_SHIFT_ON))
        assertTrue(SuperKey.isWindowFullScreenShortcut(KeyEvent.KEYCODE_F, meta))
        assertTrue(SuperKey.isWindowCycleShortcut(KeyEvent.KEYCODE_TAB, leftCtrl))
        assertTrue(SuperKey.isWindowCycleShortcut(KeyEvent.KEYCODE_TAB, meta))
        assertTrue(SuperKey.isZoomInShortcut(KeyEvent.KEYCODE_EQUALS, leftCtrl))
        assertTrue(SuperKey.isZoomOutShortcut(KeyEvent.KEYCODE_MINUS, leftCtrl))
        assertTrue(SuperKey.isZoomResetShortcut(KeyEvent.KEYCODE_0, leftCtrl))
        assertEquals('G', SuperKey.customShortcutLetter(KeyEvent.KEYCODE_G, leftCtrl or KeyEvent.META_SHIFT_ON))
        assertNull(SuperKey.customShortcutLetter(KeyEvent.KEYCODE_F, leftCtrl or KeyEvent.META_SHIFT_ON))
        assertNull(SuperKey.customShortcutLetter(KeyEvent.KEYCODE_W, leftCtrl or KeyEvent.META_SHIFT_ON))
        assertNull(SuperKey.customShortcutLetter(KeyEvent.KEYCODE_G, leftCtrl))
    }

    @Test
    fun fnAndCtrlAltShortcutsControlStayAwakeAndDisplayOff() {
        val fn = KeyEvent.META_FUNCTION_ON
        val ctrlAlt = leftCtrl or KeyEvent.META_ALT_ON
        assertTrue(SuperKey.isStayAwakeShortcut(KeyEvent.KEYCODE_Z, fn))
        assertTrue(SuperKey.isStayAwakeShortcut(KeyEvent.KEYCODE_Z, ctrlAlt))
        assertFalse(SuperKey.isStayAwakeShortcut(KeyEvent.KEYCODE_Z, leftCtrl))
        assertTrue(SuperKey.isDisplayOffShortcut(KeyEvent.KEYCODE_X, fn))
        assertTrue(SuperKey.isDisplayOffShortcut(KeyEvent.KEYCODE_X, ctrlAlt))
        assertFalse(SuperKey.isDisplayOffShortcut(KeyEvent.KEYCODE_X, leftCtrl))
        assertTrue(SuperKey.isModifierOnlyKey(KeyEvent.KEYCODE_FUNCTION))
        assertFalse(SuperKey.isModifierOnlyKey(KeyEvent.KEYCODE_Z))
    }
}
