package id.universal.keyboard

import id.universal.keyboard.core.KeyboardMode
import id.universal.keyboard.core.Layouts
import id.universal.keyboard.core.MacroEngine
import id.universal.keyboard.core.Modifier
import id.universal.keyboard.core.ModifierEngine
import id.universal.keyboard.core.ModifierState
import id.universal.keyboard.core.ShortcutEngine
import id.universal.keyboard.core.ShortcutPlan
import id.universal.keyboard.core.SpecialKey
import id.universal.keyboard.core.TextIntegrity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModifierEngineTest {
    @Test fun tapIsOneShotThenConsumed() {
        val e = ModifierEngine()
        assertEquals(ModifierState.ONE_SHOT, e.tap(Modifier.CTRL, 1_000))
        assertTrue(e.isActive(Modifier.CTRL))
        e.consumeOneShots()
        assertEquals(ModifierState.OFF, e.state(Modifier.CTRL))
    }

    @Test fun doubleTapLocksAndSurvivesConsume() {
        val e = ModifierEngine()
        e.tap(Modifier.SHIFT, 1_000)
        assertEquals(ModifierState.LOCKED, e.tap(Modifier.SHIFT, 1_200))
        e.consumeOneShots()
        assertTrue(e.isActive(Modifier.SHIFT))
        assertEquals(ModifierState.OFF, e.tap(Modifier.SHIFT, 2_000))
    }

    @Test fun slowSecondTapTurnsOff() {
        val e = ModifierEngine()
        e.tap(Modifier.ALT, 1_000)
        assertEquals(ModifierState.OFF, e.tap(Modifier.ALT, 2_000))
    }

    @Test fun capsTogglesLock() {
        val e = ModifierEngine()
        assertEquals(ModifierState.LOCKED, e.tap(Modifier.CAPS, 0))
        e.consumeOneShots()
        assertTrue(e.isActive(Modifier.CAPS))
        assertEquals(ModifierState.OFF, e.tap(Modifier.CAPS, 100))
    }
}

class ShortcutEngineTest {
    @Test fun ctrlLettersMapToContextMenu() {
        assertTrue(ShortcutEngine.planForLetter('A', true, false, false) is ShortcutPlan.ContextMenu)
        assertTrue(ShortcutEngine.planForLetter('c', true, false, false) is ShortcutPlan.ContextMenu)
        assertTrue(ShortcutEngine.planForLetter('V', true, false, false) is ShortcutPlan.ContextMenu)
        assertTrue(ShortcutEngine.planForLetter('X', true, false, false) is ShortcutPlan.ContextMenu)
    }

    @Test fun ctrlZYSFAreKeyEventsWithCtrlMeta() {
        for (letter in listOf('Z', 'Y', 'S', 'F')) {
            val plan = ShortcutEngine.planForLetter(letter, true, false, false)
            assertTrue(plan is ShortcutPlan.KeyEventPlan)
            assertTrue(((plan as ShortcutPlan.KeyEventPlan).metaState and android.view.KeyEvent.META_CTRL_ON) != 0)
        }
    }

    @Test fun plainLetterIsNoShortcut() {
        assertEquals(ShortcutPlan.None, ShortcutEngine.planForLetter('a', false, false, false))
    }

    @Test fun ctrlArrowIsWordNavShiftSelects() {
        val plan = ShortcutEngine.planForSpecial(SpecialKey.ARROW_RIGHT, true, false, true)
        assertEquals(ShortcutPlan.WordNav(forward = true, select = true), plan)
    }

    @Test fun homeEndLineAndDocument() {
        assertEquals(
            ShortcutPlan.LineNav(toStart = true, select = false, document = false),
            ShortcutEngine.planForSpecial(SpecialKey.HOME, false, false, false),
        )
        assertEquals(
            ShortcutPlan.LineNav(toStart = false, select = true, document = true),
            ShortcutEngine.planForSpecial(SpecialKey.END, true, false, true),
        )
    }

    @Test fun wordJumpOffsets() {
        assertEquals(5, ShortcutEngine.wordJumpOffset("hello ", "world again", forward = true))
        assertEquals(-5, ShortcutEngine.wordJumpOffset("hello world", "", forward = false))
        assertEquals(0, ShortcutEngine.wordJumpOffset("", "", forward = true))
    }

    @Test fun allSpecialKeysHaveKeyCodes() {
        SpecialKey.entries.forEach { assertTrue(ShortcutEngine.keyCodeFor(it) != 0) }
    }
}

class TextIntegrityTest {
    private fun bigText(targetBytes: Int): String {
        val unit = "Baris kode dengan emoji 🚀 dan unicode éèê — 0123456789\n"
        val repeats = targetBytes / TextIntegrity.byteSize(unit) + 1
        return unit.repeat(repeats)
    }

    @Test fun checksumRoundTrip100Kb500Kb1Mb() {
        for (size in listOf(100 * 1024, 500 * 1024, 1024 * 1024)) {
            val text = bigText(size)
            val sha = TextIntegrity.sha256(text)
            assertTrue("size $size", TextIntegrity.verify(text, sha))
            assertFalse(TextIntegrity.verify(text + "x", sha))
            // chunked paste reassembles byte-identical
            val rejoined = TextIntegrity.chunks(text).joinToString("")
            assertEquals(text, rejoined)
            assertEquals(sha, TextIntegrity.sha256(rejoined))
        }
    }

    @Test fun chunksNeverSplitSurrogatePairs() {
        val text = "🚀".repeat(5_000)
        val chunks = TextIntegrity.chunks(text, 999)
        assertEquals(text, chunks.joinToString(""))
        chunks.forEach { chunk ->
            assertFalse(Character.isHighSurrogate(chunk.last()))
        }
    }

    @Test fun counters() {
        assertEquals(3, TextIntegrity.wordCount("satu dua  tiga"))
        assertEquals(0, TextIntegrity.wordCount("   "))
        assertEquals(3, TextIntegrity.lineCount("a\nb\nc"))
        assertEquals(5, TextIntegrity.charCount("a🚀bcd"))
    }

    @Test fun tooLargeDetection() {
        assertFalse(TextIntegrity.isTooLarge("kecil"))
        assertTrue(TextIntegrity.isTooLarge("x".repeat(TextIntegrity.MAX_CLIPBOARD_BYTES + 1)))
    }

    @Test fun duplicateDetectionByHash() {
        val a = "teks yang sama persis 🚀"
        assertEquals(TextIntegrity.sha256(a), TextIntegrity.sha256(a))
        assertTrue(TextIntegrity.sha256(a) != TextIntegrity.sha256("$a "))
    }
}

class MacroAndLayoutTest {
    @Test fun macroExpansion() {
        val out = MacroEngine.expand("Halo {{clipboard}} {{date}}", clipboard = "dunia", nowMs = 0)
        assertTrue(out.startsWith("Halo dunia 1970-01-01"))
    }

    @Test fun macroValidation() {
        assertNotNull(MacroEngine.validate("", "isi"))
        assertNotNull(MacroEngine.validate("nama", ""))
        assertEquals(null, MacroEngine.validate("nama", "isi"))
    }

    @Test fun layoutsContainRequiredPcKeys() {
        val labels = Layouts.pc(shift = false, caps = false, fn = false)
            .flatten().map { it.label }
        for (required in listOf("Esc", "Tab", "Caps", "Ctrl", "Alt", "Fn")) {
            assertTrue(required, required in labels)
        }
        val fnLabels = Layouts.pc(shift = false, caps = false, fn = true)
            .flatten().map { it.label }
        for (f in 1..12) assertTrue("F$f", "F$f" in fnLabels)
        for (required in listOf("Ins", "Home", "PgUp", "Del", "End", "PgDn")) {
            assertTrue(required, required in fnLabels)
        }
    }

    @Test fun programmingLayoutHasSymbols() {
        val labels = Layouts.programming(false, false).flatten().map { it.label }
        for (s in listOf("{", "}", "[", "]", "(", ")", "<", ">", ";", ":", "\"", "'", "/", "\\", "|", "&", "%", "$", "#", "@", "~")) {
            assertTrue(s, s in labels)
        }
    }

    @Test fun modesExist() {
        assertEquals(4, KeyboardMode.entries.size)
    }
}
