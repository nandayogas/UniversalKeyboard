package id.universal.keyboard.ime

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import id.universal.keyboard.core.KeyAction
import id.universal.keyboard.core.KeyboardMode
import id.universal.keyboard.core.MacroEngine
import id.universal.keyboard.core.Modifier
import id.universal.keyboard.core.ModifierEngine
import id.universal.keyboard.core.ShortcutEngine
import id.universal.keyboard.core.ShortcutPlan
import id.universal.keyboard.core.SpecialKey
import id.universal.keyboard.core.TextIntegrity
import id.universal.keyboard.data.AppDatabase
import id.universal.keyboard.data.ClipboardRepository
import id.universal.keyboard.data.KeyboardSettings
import id.universal.keyboard.data.SaveResult
import id.universal.keyboard.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UniversalImeService : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var db: AppDatabase
    private lateinit var clipboardRepo: ClipboardRepository
    private lateinit var settingsStore: SettingsStore

    val modifiers = ModifierEngine()
    val settingsState = MutableStateFlow(KeyboardSettings())
    val modeState = mutableStateOf(KeyboardMode.STANDARD)
    val panelState = mutableStateOf(Panel.NONE)
    val statusState = mutableStateOf<String?>(null)
    val pasteProgress = MutableStateFlow<Float?>(null)
    val sensitiveField = mutableStateOf(false)
    /** Bumped only when modifier visual state changes, never per keystroke. */
    val modifierVersion = mutableStateOf(0)

    enum class Panel { NONE, CLIPBOARD, MACROS }

    private var pasteJob: Job? = null
    private var clipboardListener: ClipboardManager.OnPrimaryClipChangedListener? = null
    private var lastCapturedHash: String? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        db = AppDatabase.get(this)
        clipboardRepo = ClipboardRepository(db.clipboard())
        settingsStore = SettingsStore(this)
        scope.launch {
            settingsStore.settings.collect { s ->
                if (s == settingsState.value) return@collect
                settingsState.value = s
                if (panelState.value == Panel.NONE && modeState.value != s.mode) modeState.value = s.mode
            }
        }
        registerClipboardCapture()
    }

    override fun onDestroy() {
        clipboardListener?.let {
            (getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                ?.removePrimaryClipChangedListener(it)
        }
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        scope.cancel()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { KeyboardScreen(service = this@UniversalImeService) }
        }
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        return composeView
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        sensitiveField.value = isSensitive(info)
        panelState.value = Panel.NONE
        modifiers.reset(); modifierVersion.value++
        if (sensitiveField.value) {
            statusState.value = "Kolom sensitif: riwayat clipboard dinonaktifkan"
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        pasteJob?.cancel()
        pasteProgress.value = null
        super.onFinishInputView(finishingInput)
    }

    private fun isSensitive(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        val variation = type and InputType.TYPE_MASK_VARIATION
        val klass = type and InputType.TYPE_MASK_CLASS
        return klass == InputType.TYPE_CLASS_TEXT && variation in setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        ) || klass == InputType.TYPE_CLASS_NUMBER &&
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
    }

    private fun registerClipboardCapture() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            val s = settingsState.value
            if (!s.clipboardEnabled || !s.clipboardAutoSave || sensitiveField.value) return@OnPrimaryClipChangedListener
            val text = cm.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.coerceToText(this)?.toString() ?: return@OnPrimaryClipChangedListener
            if (text.isEmpty() || TextIntegrity.isTooLarge(text)) return@OnPrimaryClipChangedListener
            val hash = TextIntegrity.sha256(text)
            if (hash == lastCapturedHash) return@OnPrimaryClipChangedListener
            lastCapturedHash = hash
            scope.launch(Dispatchers.IO) { runCatching { clipboardRepo.save(text) } }
        }
        clipboardListener = listener
        cm.addPrimaryClipChangedListener(listener)
    }

    fun setMode(mode: KeyboardMode) {
        modeState.value = mode
        panelState.value = Panel.NONE
        scope.launch { settingsStore.update({ it.copy(mode = mode) }, settingsState.value) }
    }

    fun cycleMode() {
        val modes = KeyboardMode.entries
        setMode(modes[(modes.indexOf(modeState.value) + 1) % modes.size])
    }

    fun updateSettings(transform: (KeyboardSettings) -> KeyboardSettings) {
        scope.launch { settingsStore.update(transform, settingsState.value) }
    }

    fun onKey(action: KeyAction) {
        try {
            when (action) {
                is KeyAction.ModifierKey -> { modifiers.tap(action.modifier); modifierVersion.value++ }
                is KeyAction.Text -> handleText(action.value)
                is KeyAction.Special -> handleSpecial(action.key)
                is KeyAction.Shortcut -> handleShortcutCombo(action.combo)
                KeyAction.SwitchMode -> cycleMode()
                KeyAction.OpenClipboard -> {
                    if (sensitiveField.value) statusState.value = "Clipboard nonaktif di kolom sensitif"
                    else panelState.value = if (panelState.value == Panel.CLIPBOARD) Panel.NONE else Panel.CLIPBOARD
                }
                KeyAction.OpenMacros -> {
                    panelState.value = if (panelState.value == Panel.MACROS) Panel.NONE else Panel.MACROS
                }
                KeyAction.HideKeyboard -> requestHideSelf(0)
            }
        } catch (e: Exception) {
            statusState.value = "Gagal: ${e.message ?: "error tidak diketahui"}"
        }
    }

    private fun consumeOneShots() {
        val had = Modifier.entries.any {
            modifiers.state(it) == id.universal.keyboard.core.ModifierState.ONE_SHOT
        }
        modifiers.consumeOneShots()
        if (had) modifierVersion.value++
    }

    private fun ic(): InputConnection? = currentInputConnection

    private fun handleText(text: String) {
        val ctrl = modifiers.isActive(Modifier.CTRL)
        val alt = modifiers.isActive(Modifier.ALT)
        val shift = modifiers.isActive(Modifier.SHIFT) || modifiers.isActive(Modifier.CAPS)
        if ((ctrl || alt) && text.length == 1 && text[0].isLetter()) {
            executePlan(ShortcutEngine.planForLetter(text[0], ctrl, alt, shift))
            consumeOneShots()
            return
        }
        val out = if (shift && text.length == 1) text.uppercase() else text
        val ok = ic()?.commitText(out, 1) ?: false
        if (!ok) statusState.value = "Aplikasi menolak input"
        consumeOneShots()
    }

    private fun handleSpecial(key: SpecialKey) {
        val ctrl = modifiers.isActive(Modifier.CTRL)
        val alt = modifiers.isActive(Modifier.ALT)
        val shift = modifiers.isActive(Modifier.SHIFT)
        when (key) {
            SpecialKey.BACKSPACE -> {
                // deleteSurroundingText is the reliable soft-keyboard path;
                // KEYCODE_DEL events are ignored by many apps. It also
                // clears a selection. Ctrl+Backspace = delete word before.
                val conn = ic()
                val done = when {
                    conn == null -> false
                    ctrl -> deleteWordBefore(conn)
                    else -> conn.deleteSurroundingText(1, 0)
                }
                if (!done) sendKey(KeyEvent.KEYCODE_DEL, ShortcutEngine.metaState(ctrl, alt, shift))
            }
            SpecialKey.DELETE -> {
                val conn = ic()
                val done = conn?.deleteSurroundingText(0, 1) ?: false
                if (!done) sendKey(KeyEvent.KEYCODE_FORWARD_DEL, ShortcutEngine.metaState(ctrl, alt, shift))
            }
            SpecialKey.SPACE -> {
                if (ctrl || alt) sendKey(KeyEvent.KEYCODE_SPACE, ShortcutEngine.metaState(ctrl, alt, shift))
                else ic()?.commitText(" ", 1)
            }
            SpecialKey.ENTER -> {
                val info = currentInputEditorInfo
                val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
                if (!ctrl && actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic()?.performEditorAction(actionId)
                } else {
                    sendKey(KeyEvent.KEYCODE_ENTER, ShortcutEngine.metaState(ctrl, alt, shift))
                }
            }
            else -> executePlan(ShortcutEngine.planForSpecial(key, ctrl, alt, shift))
        }
        consumeOneShots()
    }

    private fun deleteWordBefore(conn: InputConnection): Boolean {
        val before = conn.getTextBeforeCursor(64, 0)?.toString() ?: return false
        if (before.isEmpty()) return false
        var i = before.length
        while (i > 0 && before[i - 1].isWhitespace()) i--
        while (i > 0 && !before[i - 1].isWhitespace()) i--
        val count = before.length - i
        return count > 0 && conn.deleteSurroundingText(count, 0)
    }

    private fun handleShortcutCombo(combo: String) {
        val parts = combo.uppercase().split("+").map { it.trim() }
        val ctrl = "CTRL" in parts; val alt = "ALT" in parts; val shift = "SHIFT" in parts
        val last = parts.lastOrNull() ?: return
        if (last.length == 1 && last[0].isLetter()) {
            executePlan(ShortcutEngine.planForLetter(last[0], ctrl, alt, shift))
        }
    }

    private fun executePlan(plan: ShortcutPlan) {
        when (plan) {
            is ShortcutPlan.ContextMenu -> {
                val ok = ic()?.performContextMenuAction(plan.actionId) ?: false
                statusState.value = if (ok) "${plan.name} ✓" else "${plan.name} tidak didukung aplikasi ini"
                if (plan.actionId == android.R.id.copy || plan.actionId == android.R.id.cut) {
                    captureSelectionToHistory()
                }
            }
            is ShortcutPlan.KeyEventPlan -> sendKey(plan.keyCode, plan.metaState)
            is ShortcutPlan.WordNav -> wordNav(plan.forward, plan.select)
            is ShortcutPlan.LineNav -> lineNav(plan.toStart, plan.select, plan.document)
            ShortcutPlan.None -> Unit
        }
    }

    private fun sendKey(keyCode: Int, meta: Int) {
        val conn = ic() ?: run { statusState.value = "Tidak ada kolom input aktif"; return }
        val now = System.currentTimeMillis()
        conn.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        conn.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    private fun extracted(): Pair<String, Int>? {
        val conn = ic() ?: return null
        val et = conn.getExtractedText(ExtractedTextRequest(), 0) ?: return null
        return (et.text?.toString() ?: "") to et.selectionStart
    }

    private fun wordNav(forward: Boolean, select: Boolean) {
        val (text, cursor) = extracted() ?: run {
            sendKey(
                if (forward) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT,
                ShortcutEngine.metaState(true, false, select),
            ); return
        }
        val before = text.substring(0, cursor.coerceIn(0, text.length))
        val after = text.substring(cursor.coerceIn(0, text.length))
        val offset = ShortcutEngine.wordJumpOffset(before, after, forward)
        val target = (cursor + offset).coerceIn(0, text.length)
        if (select) ic()?.setSelection(minOf(cursor, target), maxOf(cursor, target))
        else ic()?.setSelection(target, target)
    }

    private fun lineNav(toStart: Boolean, select: Boolean, document: Boolean) {
        val (text, cursor) = extracted() ?: run {
            sendKey(
                if (toStart) KeyEvent.KEYCODE_MOVE_HOME else KeyEvent.KEYCODE_MOVE_END,
                ShortcutEngine.metaState(document, false, select),
            ); return
        }
        val target = when {
            document && toStart -> 0
            document -> text.length
            toStart -> text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
            else -> text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        }
        if (select) ic()?.setSelection(minOf(cursor, target), maxOf(cursor, target))
        else ic()?.setSelection(target, target)
    }

    private fun captureSelectionToHistory() {
        if (sensitiveField.value || !settingsState.value.clipboardEnabled) return
        scope.launch {
            kotlinx.coroutines.delay(150)
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.coerceToText(this@UniversalImeService)?.toString()
            if (!text.isNullOrEmpty() && !TextIntegrity.isTooLarge(text)) {
                withContext(Dispatchers.IO) { runCatching { clipboardRepo.save(text) } }
            }
        }
    }

    /** Chunked async paste with progress; honest failure reporting. */
    fun pasteLargeText(text: String) {
        if (text.isEmpty()) { statusState.value = "Clipboard kosong"; return }
        pasteJob?.cancel()
        pasteJob = scope.launch {
            val chunks = TextIntegrity.chunks(text)
            pasteProgress.value = 0f
            var inserted = 0
            var failed = false
            for ((index, chunk) in chunks.withIndex()) {
                val ok = withContext(Dispatchers.Main) { ic()?.commitText(chunk, 1) ?: false }
                if (!ok) { failed = true; break }
                inserted += chunk.length
                pasteProgress.value = (index + 1).toFloat() / chunks.size
                if (chunks.size > 1) kotlinx.coroutines.delay(16)
            }
            pasteProgress.value = null
            statusState.value = if (failed) {
                "Tempel gagal di $inserted/${text.length} karakter — aplikasi menolak"
            } else {
                "Tempel selesai: ${TextIntegrity.charCount(text)} karakter ✓"
            }
            panelState.value = Panel.NONE
        }
    }

    fun insertMacro(body: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
        pasteLargeText(MacroEngine.expand(body, clip))
    }

    fun copyToSystemClipboard(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Universal Keyboard", text))
        statusState.value = "Disalin ke clipboard sistem ✓"
    }

    fun saveToHistory(text: String) {
        if (sensitiveField.value) { statusState.value = "Tidak disimpan: kolom sensitif"; return }
        scope.launch(Dispatchers.IO) {
            val result = runCatching { clipboardRepo.save(text) }.getOrNull()
            withContext(Dispatchers.Main) {
                statusState.value = when (result) {
                    is SaveResult.Saved -> "Tersimpan di riwayat ✓"
                    is SaveResult.Duplicate -> "Sudah ada di riwayat"
                    is SaveResult.Rejected -> result.reason
                    null -> "Gagal menyimpan"
                }
            }
        }
    }

    fun database(): AppDatabase = db
    fun repository(): ClipboardRepository = clipboardRepo

    fun switchKeyboard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) switchToNextInputMethod(false)
    }
}
