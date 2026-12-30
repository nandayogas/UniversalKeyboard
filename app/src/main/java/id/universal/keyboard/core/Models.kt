package id.universal.keyboard.core

enum class KeyboardMode(val label: String) {
    STANDARD("Standar"), PC("PC"), PROGRAMMING("Kode"), PRODUCTIVITY("Produktif")
}

enum class Modifier { CTRL, ALT, SHIFT, FN, CAPS }

enum class ModifierState { OFF, ONE_SHOT, LOCKED }

/**
 * Modifier state machine: tap = one-shot, double-tap / tap while one-shot = locked,
 * tap while locked = off. One-shot modifiers clear after the next key action.
 * CAPS behaves as a lock toggle.
 */
class ModifierEngine {
    private val states = mutableMapOf<Modifier, ModifierState>()
    private val lastTapMs = mutableMapOf<Modifier, Long>()

    fun state(m: Modifier): ModifierState = states[m] ?: ModifierState.OFF
    fun isActive(m: Modifier): Boolean = state(m) != ModifierState.OFF

    fun tap(m: Modifier, nowMs: Long = System.currentTimeMillis()): ModifierState {
        val prev = state(m)
        val last = lastTapMs[m] ?: 0L
        lastTapMs[m] = nowMs
        val next = when {
            m == Modifier.CAPS -> if (prev == ModifierState.OFF) ModifierState.LOCKED else ModifierState.OFF
            prev == ModifierState.OFF -> ModifierState.ONE_SHOT
            prev == ModifierState.ONE_SHOT && nowMs - last <= DOUBLE_TAP_MS -> ModifierState.LOCKED
            prev == ModifierState.ONE_SHOT -> ModifierState.OFF
            else -> ModifierState.OFF
        }
        states[m] = next
        return next
    }

    /** Force a modifier on as one-shot (used by on-screen shortcut buttons). */
    fun arm(m: Modifier) { if (state(m) == ModifierState.OFF) states[m] = ModifierState.ONE_SHOT }

    fun consumeOneShots() {
        for (m in Modifier.entries) {
            if (states[m] == ModifierState.ONE_SHOT) states[m] = ModifierState.OFF
        }
    }

    fun reset() { states.clear(); lastTapMs.clear() }

    fun snapshot(): Map<Modifier, ModifierState> = Modifier.entries.associateWith { state(it) }

    companion object { const val DOUBLE_TAP_MS = 350L }
}

sealed interface KeyAction {
    data class Text(val value: String) : KeyAction
    data class Special(val key: SpecialKey) : KeyAction
    data class ModifierKey(val modifier: Modifier) : KeyAction
    data class Shortcut(val combo: String) : KeyAction
    data object SwitchMode : KeyAction
    data object OpenClipboard : KeyAction
    data object OpenMacros : KeyAction
    data object HideKeyboard : KeyAction
}

enum class SpecialKey {
    ESC, TAB, BACKSPACE, DELETE, INSERT, HOME, END, PAGE_UP, PAGE_DOWN,
    ENTER, SPACE, ARROW_UP, ARROW_DOWN, ARROW_LEFT, ARROW_RIGHT,
    F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12
}

data class KeyDef(
    val label: String,
    val action: KeyAction,
    val weight: Float = 1f,
    val subLabel: String? = null,
)

object Layouts {
    private fun t(s: String, w: Float = 1f) = KeyDef(s, KeyAction.Text(s), w)
    private fun sp(label: String, key: SpecialKey, w: Float = 1f) = KeyDef(label, KeyAction.Special(key), w)
    private fun mod(label: String, m: Modifier, w: Float = 1.4f) = KeyDef(label, KeyAction.ModifierKey(m), w)

    val numberRow = "1234567890".map { t(it.toString()) }
    private val qwertyRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        .map { row -> row.map { t(it.toString()) } }

    fun standard(shift: Boolean, caps: Boolean): List<List<KeyDef>> {
        val upper = shift xor caps
        fun row(s: String) = s.map { t(if (upper) it.uppercase() else it.toString()) }
        return listOf(
            numberRow,
            row("qwertyuiop"),
            row("asdfghjkl"),
            listOf(mod("⇧", Modifier.SHIFT, 1.5f)) + row("zxcvbnm") +
                listOf(sp("⌫", SpecialKey.BACKSPACE, 1.5f)),
            listOf(
                KeyDef("PC", KeyAction.SwitchMode, 1.2f),
                t(",", 0.8f),
                sp("␣", SpecialKey.SPACE, 4.5f),
                t(".", 0.8f),
                sp("↵", SpecialKey.ENTER, 1.5f),
            ),
        )
    }

    fun pc(shift: Boolean, caps: Boolean, fn: Boolean): List<List<KeyDef>> {
        if (fn) {
            return listOf(
                (1..12).map { sp("F$it", SpecialKey.valueOf("F$it"), 0.9f) },
                listOf(
                    sp("Esc", SpecialKey.ESC), sp("Ins", SpecialKey.INSERT),
                    sp("Home", SpecialKey.HOME), sp("PgUp", SpecialKey.PAGE_UP),
                    sp("Del", SpecialKey.DELETE), sp("End", SpecialKey.END),
                    sp("PgDn", SpecialKey.PAGE_DOWN),
                ),
                bottomPcRow(),
            )
        }
        val upper = shift xor caps
        fun row(s: String) = s.map { t(if (upper) it.uppercase() else it.toString()) }
        return listOf(
            listOf(sp("Esc", SpecialKey.ESC, 1.1f)) + numberRow +
                listOf(t("-", 0.8f), t("=", 0.8f), sp("⌫", SpecialKey.BACKSPACE, 1.4f)),
            listOf(sp("Tab", SpecialKey.TAB, 1.4f)) + row("qwertyuiop") +
                listOf(t("[", 0.8f), t("]", 0.8f), t("\\", 0.9f)),
            listOf(mod("Caps", Modifier.CAPS, 1.6f)) + row("asdfghjkl") +
                listOf(t(";", 0.8f), t("'", 0.8f), sp("↵", SpecialKey.ENTER, 1.7f)),
            listOf(mod("⇧ Shift", Modifier.SHIFT, 2f)) + row("zxcvbnm") +
                listOf(t(",", 0.8f), t(".", 0.8f), t("/", 0.8f), sp("↑", SpecialKey.ARROW_UP, 0.9f)),
            bottomPcRow(),
        )
    }

    private fun bottomPcRow() = listOf(
        mod("Ctrl", Modifier.CTRL, 1.4f),
        mod("Alt", Modifier.ALT, 1.2f),
        mod("Fn", Modifier.FN, 1f),
        sp("␣", SpecialKey.SPACE, 3.6f),
        sp("←", SpecialKey.ARROW_LEFT, 0.9f),
        sp("↓", SpecialKey.ARROW_DOWN, 0.9f),
        sp("→", SpecialKey.ARROW_RIGHT, 0.9f),
        KeyDef("ABC", KeyAction.SwitchMode, 1.2f),
    )

    fun programming(shift: Boolean, caps: Boolean): List<List<KeyDef>> {
        val upper = shift xor caps
        fun row(s: String) = s.map { t(if (upper) it.uppercase() else it.toString()) }
        val symbols1 = listOf("{", "}", "[", "]", "(", ")", "<", ">", ";", ":")
        val symbols2 = listOf("\"", "'", "/", "\\", "|", "&", "%", "$", "#", "@")
        val symbols3 = listOf("~", "`", "^", "*", "-", "+", "=", "_", "!", "?")
        return listOf(
            symbols1.map { t(it) },
            symbols2.map { t(it) },
            symbols3.map { t(it) },
            row("qwertyuiop"),
            listOf(mod("⇧", Modifier.SHIFT, 1.5f)) + row("asdfghjkl") +
                listOf(sp("⌫", SpecialKey.BACKSPACE, 1.5f)),
            listOf(
                mod("Ctrl", Modifier.CTRL, 1.3f),
                sp("Tab", SpecialKey.TAB, 1.2f),
                sp("␣", SpecialKey.SPACE, 3.8f),
                sp("←", SpecialKey.ARROW_LEFT, 0.9f),
                sp("→", SpecialKey.ARROW_RIGHT, 0.9f),
                sp("↵", SpecialKey.ENTER, 1.4f),
            ),
        )
    }

    fun productivity(): List<List<KeyDef>> = listOf(
        listOf(
            KeyDef("Clipboard", KeyAction.OpenClipboard, 2f),
            KeyDef("Macro", KeyAction.OpenMacros, 2f),
            KeyDef("Pilih Semua", KeyAction.Shortcut("CTRL+A"), 2f),
        ),
        listOf(
            KeyDef("Salin", KeyAction.Shortcut("CTRL+C"), 1.5f),
            KeyDef("Tempel", KeyAction.Shortcut("CTRL+V"), 1.5f),
            KeyDef("Potong", KeyAction.Shortcut("CTRL+X"), 1.5f),
            KeyDef("Urungkan", KeyAction.Shortcut("CTRL+Z"), 1.5f),
        ),
        listOf(
            KeyDef("Ulangi", KeyAction.Shortcut("CTRL+Y"), 1.5f),
            KeyDef("Simpan", KeyAction.Shortcut("CTRL+S"), 1.5f),
            KeyDef("Cari", KeyAction.Shortcut("CTRL+F"), 1.5f),
            KeyDef("ABC", KeyAction.SwitchMode, 1.5f),
        ),
    )
}
