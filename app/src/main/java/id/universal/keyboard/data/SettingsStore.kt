package id.universal.keyboard.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.universal.keyboard.core.KeyboardMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "keyboard_settings")

enum class KeyboardTheme(val label: String) { DARK("Gelap"), LIGHT("Terang"), TRANSPARENT("Transparan") }
enum class ToolbarPosition(val label: String) { TOP("Atas"), BOTTOM("Bawah"), HIDDEN("Sembunyi") }

data class KeyboardSettings(
    val mode: KeyboardMode = KeyboardMode.STANDARD,
    val theme: KeyboardTheme = KeyboardTheme.DARK,
    val accentArgb: Long = 0xFF38BDF8,
    val keyHeightDp: Float = 52f,
    val keySpacingDp: Float = 4f,
    val keyboardScale: Float = 1f,
    val haptic: Boolean = true,
    val sound: Boolean = false,
    val toolbar: ToolbarPosition = ToolbarPosition.TOP,
    val clipboardAutoSave: Boolean = true,
    val clipboardEnabled: Boolean = true,
    val floating: Boolean = false,
    val floatingOffsetX: Float = 0f,
    val floatingOffsetY: Float = 0f,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val mode = stringPreferencesKey("mode")
        val theme = stringPreferencesKey("theme")
        val accent = stringPreferencesKey("accent")
        val keyHeight = floatPreferencesKey("key_height")
        val keySpacing = floatPreferencesKey("key_spacing")
        val scale = floatPreferencesKey("scale")
        val haptic = booleanPreferencesKey("haptic")
        val sound = booleanPreferencesKey("sound")
        val toolbar = stringPreferencesKey("toolbar")
        val autoSave = booleanPreferencesKey("clip_auto_save")
        val clipEnabled = booleanPreferencesKey("clip_enabled")
        val floating = booleanPreferencesKey("floating")
        val floatX = floatPreferencesKey("float_x")
        val floatY = floatPreferencesKey("float_y")
    }

    val settings: Flow<KeyboardSettings> = context.dataStore.data.map { p ->
        KeyboardSettings(
            mode = runCatching { KeyboardMode.valueOf(p[Keys.mode] ?: "") }.getOrDefault(KeyboardMode.STANDARD),
            theme = runCatching { KeyboardTheme.valueOf(p[Keys.theme] ?: "") }.getOrDefault(KeyboardTheme.DARK),
            accentArgb = p[Keys.accent]?.toLongOrNull() ?: 0xFF38BDF8,
            keyHeightDp = (p[Keys.keyHeight] ?: 52f).coerceIn(40f, 72f),
            keySpacingDp = (p[Keys.keySpacing] ?: 4f).coerceIn(1f, 10f),
            keyboardScale = (p[Keys.scale] ?: 1f).coerceIn(0.8f, 1.25f),
            haptic = p[Keys.haptic] ?: true,
            sound = p[Keys.sound] ?: false,
            toolbar = runCatching { ToolbarPosition.valueOf(p[Keys.toolbar] ?: "") }.getOrDefault(ToolbarPosition.TOP),
            clipboardAutoSave = p[Keys.autoSave] ?: true,
            clipboardEnabled = p[Keys.clipEnabled] ?: true,
            floating = p[Keys.floating] ?: false,
            floatingOffsetX = p[Keys.floatX] ?: 0f,
            floatingOffsetY = p[Keys.floatY] ?: 0f,
        )
    }

    suspend fun update(transform: (KeyboardSettings) -> KeyboardSettings, current: KeyboardSettings) {
        val s = transform(current)
        context.dataStore.edit { p ->
            p[Keys.mode] = s.mode.name
            p[Keys.theme] = s.theme.name
            p[Keys.accent] = s.accentArgb.toString()
            p[Keys.keyHeight] = s.keyHeightDp
            p[Keys.keySpacing] = s.keySpacingDp
            p[Keys.scale] = s.keyboardScale
            p[Keys.haptic] = s.haptic
            p[Keys.sound] = s.sound
            p[Keys.toolbar] = s.toolbar.name
            p[Keys.autoSave] = s.clipboardAutoSave
            p[Keys.clipEnabled] = s.clipboardEnabled
            p[Keys.floating] = s.floating
            p[Keys.floatX] = s.floatingOffsetX
            p[Keys.floatY] = s.floatingOffsetY
        }
    }
}
