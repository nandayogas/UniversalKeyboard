package id.universal.keyboard.core

import android.view.KeyEvent

/**
 * Pure shortcut planning: given active modifiers + a key, decide the action.
 * The IME service executes the plan against InputConnection. Not every app
 * supports every shortcut; execution reports honest success/failure.
 */
sealed interface ShortcutPlan {
    data class ContextMenu(val actionId: Int, val name: String) : ShortcutPlan
    data class KeyEventPlan(val keyCode: Int, val metaState: Int) : ShortcutPlan
    data class WordNav(val forward: Boolean, val select: Boolean) : ShortcutPlan
    data class LineNav(val toStart: Boolean, val select: Boolean, val document: Boolean) : ShortcutPlan
    data object None : ShortcutPlan
}

object ShortcutEngine {
    fun metaState(ctrl: Boolean, alt: Boolean, shift: Boolean): Int {
        var meta = 0
        if (ctrl) meta = meta or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        if (alt) meta = meta or KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        if (shift) meta = meta or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        return meta
    }

    fun planForLetter(letter: Char, ctrl: Boolean, alt: Boolean, shift: Boolean): ShortcutPlan {
        if (ctrl && !alt) {
            return when (letter.uppercaseChar()) {
                'A' -> ShortcutPlan.ContextMenu(android.R.id.selectAll, "Pilih semua")
                'C' -> ShortcutPlan.ContextMenu(android.R.id.copy, "Salin")
                'V' -> ShortcutPlan.ContextMenu(android.R.id.paste, "Tempel")
                'X' -> ShortcutPlan.ContextMenu(android.R.id.cut, "Potong")
                'Z' -> ShortcutPlan.KeyEventPlan(KeyEvent.KEYCODE_Z, metaState(true, false, shift))
                'Y' -> ShortcutPlan.KeyEventPlan(KeyEvent.KEYCODE_Y, metaState(true, false, false))
                'S' -> ShortcutPlan.KeyEventPlan(KeyEvent.KEYCODE_S, metaState(true, false, false))
                'F' -> ShortcutPlan.KeyEventPlan(KeyEvent.KEYCODE_F, metaState(true, false, false))
                else -> ShortcutPlan.KeyEventPlan(
                    KeyEvent.KEYCODE_A + (letter.uppercaseChar() - 'A'),
                    metaState(true, false, shift),
                )
            }
        }
        if (alt) {
            val code = if (letter.isLetter()) KeyEvent.KEYCODE_A + (letter.uppercaseChar() - 'A')
            else return ShortcutPlan.None
            return ShortcutPlan.KeyEventPlan(code, metaState(false, true, shift))
        }
        return ShortcutPlan.None
    }

    fun planForSpecial(key: SpecialKey, ctrl: Boolean, alt: Boolean, shift: Boolean): ShortcutPlan {
        return when (key) {
            SpecialKey.ARROW_LEFT, SpecialKey.ARROW_RIGHT -> {
                val forward = key == SpecialKey.ARROW_RIGHT
                if (ctrl) ShortcutPlan.WordNav(forward, shift)
                else ShortcutPlan.KeyEventPlan(
                    if (forward) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT,
                    metaState(false, alt, shift),
                )
            }
            SpecialKey.HOME -> ShortcutPlan.LineNav(toStart = true, select = shift, document = ctrl)
            SpecialKey.END -> ShortcutPlan.LineNav(toStart = false, select = shift, document = ctrl)
            else -> ShortcutPlan.KeyEventPlan(keyCodeFor(key), metaState(ctrl, alt, shift))
        }
    }

    fun keyCodeFor(key: SpecialKey): Int = when (key) {
        SpecialKey.ESC -> KeyEvent.KEYCODE_ESCAPE
        SpecialKey.TAB -> KeyEvent.KEYCODE_TAB
        SpecialKey.BACKSPACE -> KeyEvent.KEYCODE_DEL
        SpecialKey.DELETE -> KeyEvent.KEYCODE_FORWARD_DEL
        SpecialKey.INSERT -> KeyEvent.KEYCODE_INSERT
        SpecialKey.HOME -> KeyEvent.KEYCODE_MOVE_HOME
        SpecialKey.END -> KeyEvent.KEYCODE_MOVE_END
        SpecialKey.PAGE_UP -> KeyEvent.KEYCODE_PAGE_UP
        SpecialKey.PAGE_DOWN -> KeyEvent.KEYCODE_PAGE_DOWN
        SpecialKey.ENTER -> KeyEvent.KEYCODE_ENTER
        SpecialKey.SPACE -> KeyEvent.KEYCODE_SPACE
        SpecialKey.ARROW_UP -> KeyEvent.KEYCODE_DPAD_UP
        SpecialKey.ARROW_DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
        SpecialKey.ARROW_LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
        SpecialKey.ARROW_RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
        SpecialKey.F1 -> KeyEvent.KEYCODE_F1
        SpecialKey.F2 -> KeyEvent.KEYCODE_F2
        SpecialKey.F3 -> KeyEvent.KEYCODE_F3
        SpecialKey.F4 -> KeyEvent.KEYCODE_F4
        SpecialKey.F5 -> KeyEvent.KEYCODE_F5
        SpecialKey.F6 -> KeyEvent.KEYCODE_F6
        SpecialKey.F7 -> KeyEvent.KEYCODE_F7
        SpecialKey.F8 -> KeyEvent.KEYCODE_F8
        SpecialKey.F9 -> KeyEvent.KEYCODE_F9
        SpecialKey.F10 -> KeyEvent.KEYCODE_F10
        SpecialKey.F11 -> KeyEvent.KEYCODE_F11
        SpecialKey.F12 -> KeyEvent.KEYCODE_F12
    }

    /** Word boundary offsets relative to cursor, for Ctrl+Arrow fallback. */
    fun wordJumpOffset(textBefore: String, textAfter: String, forward: Boolean): Int {
        return if (forward) {
            var i = 0
            while (i < textAfter.length && textAfter[i].isWhitespace()) i++
            while (i < textAfter.length && !textAfter[i].isWhitespace()) i++
            i
        } else {
            var i = textBefore.length
            while (i > 0 && textBefore[i - 1].isWhitespace()) i--
            while (i > 0 && !textBefore[i - 1].isWhitespace()) i--
            i - textBefore.length
        }
    }
}
