package id.universal.keyboard.ime

import android.media.AudioManager
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.universal.keyboard.core.KeyAction
import id.universal.keyboard.core.KeyDef
import id.universal.keyboard.core.KeyboardMode
import id.universal.keyboard.core.Layouts
import id.universal.keyboard.core.Modifier as KbModifier
import id.universal.keyboard.core.ModifierState
import id.universal.keyboard.core.SpecialKey
import id.universal.keyboard.core.TextIntegrity
import id.universal.keyboard.data.KeyboardTheme
import id.universal.keyboard.data.ToolbarPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class Palette(
    val bg: Color, val key: Color, val keySpecial: Color, val text: Color,
    val muted: Color, val accent: Color,
)

@Composable
fun KeyboardScreen(service: UniversalImeService) {
    val settings by service.settingsState.collectAsState()
    val mode = service.modeState.value
    val panel = service.panelState.value
    val status = service.statusState.value
    val progress by service.pasteProgress.collectAsState()
    val modVersion = service.modifierVersion.value

    val palette = remember(settings.theme, settings.accentArgb) {
      val accent = Color(settings.accentArgb)
      when (settings.theme) {
        KeyboardTheme.DARK -> Palette(Color(0xFF0B0F17), Color(0xFF1E293B), Color(0xFF111827), Color(0xFFF1F5F9), Color(0xFF94A3B8), accent)
        KeyboardTheme.LIGHT -> Palette(Color(0xFFF1F5F9), Color.White, Color(0xFFE2E8F0), Color(0xFF0F172A), Color(0xFF64748B), accent)
        KeyboardTheme.TRANSPARENT -> Palette(Color(0xCC0B0F17), Color(0xAA1E293B), Color(0x99111827), Color(0xFFF1F5F9), Color(0xFFCBD5E1), accent)
      }
    }

    MaterialTheme(colorScheme = if (settings.theme == KeyboardTheme.LIGHT) lightColorScheme() else darkColorScheme()) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(palette.bg)
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            val floatModifier = if (settings.floating) {
                Modifier.offset {
                    IntOffset(
                        settings.floatingOffsetX.roundToInt().coerceIn(-120, 120),
                        settings.floatingOffsetY.roundToInt().coerceIn(-160, 0),
                    )
                }
            } else Modifier

            Column(floatModifier.fillMaxWidth()) {
                if (settings.toolbar == ToolbarPosition.TOP) {
                    Toolbar(service, palette, mode, settings)
                }
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress ?: 0f },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                        color = palette.accent,
                    )
                }
                if (status != null) {
                    Text(
                        status, color = palette.muted, fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    LaunchedEffect(status) {
                        kotlinx.coroutines.delay(2600)
                        if (service.statusState.value == status) service.statusState.value = null
                    }
                }
                when (panel) {
                    UniversalImeService.Panel.CLIPBOARD -> ClipboardPanel(service, palette)
                    UniversalImeService.Panel.MACROS -> MacroPanel(service, palette)
                    UniversalImeService.Panel.NONE -> {
                        val shift = service.modifiers.isActive(KbModifier.SHIFT)
                        val caps = service.modifiers.isActive(KbModifier.CAPS)
                        val fn = service.modifiers.isActive(KbModifier.FN)
                        val rows = remember(mode, shift, caps, fn, modVersion) {
                            when (mode) {
                                KeyboardMode.STANDARD -> Layouts.standard(shift, caps)
                                KeyboardMode.PC -> Layouts.pc(shift, caps, fn)
                                KeyboardMode.PROGRAMMING -> Layouts.programming(shift, caps)
                                KeyboardMode.PRODUCTIVITY -> Layouts.productivity()
                            }
                        }
                        rows.forEach { row ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(settings.keySpacingDp.dp),
                            ) {
                                row.forEach { key ->
                                    KeyButton(key, service, palette, settings, modVersion, Modifier.weight(key.weight))
                                }
                            }
                            Spacer(Modifier.height(settings.keySpacingDp.dp))
                        }
                    }
                }
                if (settings.toolbar == ToolbarPosition.BOTTOM) {
                    Toolbar(service, palette, mode, settings)
                }
            }
        }
    }
}

@Composable
private fun Toolbar(
    service: UniversalImeService,
    palette: Palette,
    mode: KeyboardMode,
    settings: id.universal.keyboard.data.KeyboardSettings,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (settings.floating) {
            Icon(
                Icons.Filled.DragHandle, contentDescription = "Geser keyboard",
                tint = palette.muted,
                modifier = Modifier.size(22.dp).pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        service.updateSettings {
                            it.copy(
                                floatingOffsetX = (it.floatingOffsetX + drag.x).coerceIn(-120f, 120f),
                                floatingOffsetY = (it.floatingOffsetY + drag.y).coerceIn(-160f, 0f),
                            )
                        }
                    }
                },
            )
        }
        KeyboardMode.entries.forEach { m ->
            val active = m == mode
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) palette.accent else Color.Transparent)
                    .clickable { service.setMode(m) }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
            ) {
                Text(
                    m.label, fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) Color.White else palette.muted,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        ToolbarIcon(Icons.Filled.ContentPaste, "Clipboard", palette) {
            service.onKey(KeyAction.OpenClipboard)
        }
        ToolbarIcon(Icons.Filled.Bolt, "Macro", palette) {
            service.onKey(KeyAction.OpenMacros)
        }
        ToolbarIcon(Icons.Filled.Keyboard, "Ganti keyboard", palette) { service.switchKeyboard() }
        ToolbarIcon(Icons.Filled.KeyboardHide, "Sembunyikan", palette) {
            service.onKey(KeyAction.HideKeyboard)
        }
    }
}

@Composable
private fun ToolbarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    palette: Palette,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = desc, tint = palette.muted, modifier = Modifier.size(19.dp)) }
}

@Composable
private fun KeyButton(
    key: KeyDef,
    service: UniversalImeService,
    palette: Palette,
    settings: id.universal.keyboard.data.KeyboardSettings,
    @Suppress("UNUSED_PARAMETER") modVersion: Int,
    modifier: Modifier,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val audio = remember(context) {
        context.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager
    }
    val repeatable = (key.action as? KeyAction.Special)?.key in setOf(
        SpecialKey.BACKSPACE, SpecialKey.DELETE, SpecialKey.SPACE,
        SpecialKey.ARROW_LEFT, SpecialKey.ARROW_RIGHT,
        SpecialKey.ARROW_UP, SpecialKey.ARROW_DOWN,
    )
    val scope = rememberCoroutineScope()
    val modState = (key.action as? KeyAction.ModifierKey)?.let { service.modifiers.state(it.modifier) }
    val isSpecial = key.action !is KeyAction.Text
    val bg = when (modState) {
        ModifierState.LOCKED -> palette.accent
        ModifierState.ONE_SHOT -> palette.accent.copy(alpha = 0.55f)
        else -> if (isSpecial) palette.keySpecial else palette.key
    }
    Box(
        modifier
            .height((settings.keyHeightDp * settings.keyboardScale).dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .pointerInput(key.action, settings.haptic, settings.sound) {
                detectTapGestures(onPress = {
                    // Fire on press-down, not release: no ripple, no click delay.
                    if (settings.haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (settings.sound) audio?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.4f)
                    service.onKey(key.action)
                    if (repeatable) {
                        val job = scope.launch {
                            delay(400)
                            while (true) {
                                service.onKey(key.action)
                                delay(50)
                            }
                        }
                        try { tryAwaitRelease() } finally { job.cancel() }
                    } else {
                        tryAwaitRelease()
                    }
                })
            }
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                key.label,
                color = if (modState == ModifierState.LOCKED) Color.White else palette.text,
                fontSize = when {
                    key.label.length > 7 -> 11.sp
                    key.label.length > 3 -> 13.sp
                    else -> 16.sp
                },
                fontWeight = if (isSpecial) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (modState == ModifierState.LOCKED) {
                Text("terkunci", color = Color.White.copy(alpha = 0.85f), fontSize = 8.sp)
            }
        }
    }
}

@Composable
private fun ClipboardPanel(service: UniversalImeService, palette: Palette) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    val items by service.database().clipboard().recent(80).collectAsState(initial = emptyList())
    val filtered = remember(items, query) {
        if (query.isBlank()) items else items.filter {
            it.title.contains(query, true) || it.body.contains(query, true)
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Cari clipboard…", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier.weight(1f).padding(4.dp),
            )
            ToolbarIcon(Icons.Filled.Close, "Tutup", palette) {
                service.panelState.value = UniversalImeService.Panel.NONE
            }
        }
        if (filtered.isEmpty()) {
            Text(
                "Belum ada riwayat clipboard. Salin teks apa pun, otomatis tersimpan di sini.",
                color = palette.muted, fontSize = 13.sp,
                modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(filtered, key = { it.id }) { item ->
                Row(
                    Modifier.fillMaxWidth().clickable { service.pasteLargeText(item.body) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.pinned) {
                                Icon(Icons.Filled.PushPin, contentDescription = "Disematkan",
                                    tint = palette.accent, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(item.title, color = palette.text, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                        Text(TextIntegrity.preview(item.body, 140), color = palette.muted,
                            fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${item.charCount} karakter • ${item.wordCount} kata • ${TextIntegrity.humanSize(item.byteSize)} • ${item.category}",
                            color = palette.muted, fontSize = 10.sp,
                        )
                    }
                    ToolbarIcon(Icons.Filled.ContentCopy, "Salin", palette) {
                        service.copyToSystemClipboard(item.body)
                    }
                    ToolbarIcon(Icons.Filled.PushPin, "Sematkan", palette) {
                        scope.launch(Dispatchers.IO) {
                            service.database().clipboard().update(
                                item.copy(pinned = !item.pinned, updatedAt = System.currentTimeMillis())
                            )
                        }
                    }
                    ToolbarIcon(Icons.AutoMirrored.Filled.Backspace, "Hapus", palette) {
                        scope.launch(Dispatchers.IO) { service.database().clipboard().delete(item.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MacroPanel(service: UniversalImeService, palette: Palette) {
    val macros by service.database().macros().all().collectAsState(initial = emptyList())
    Column(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text("Macro", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            ToolbarIcon(Icons.Filled.Close, "Tutup", palette) {
                service.panelState.value = UniversalImeService.Panel.NONE
            }
        }
        if (macros.isEmpty()) {
            Text(
                "Belum ada macro. Buat di aplikasi Universal Keyboard → Macro.",
                color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(macros, key = { it.id }) { macro ->
                Column(
                    Modifier.fillMaxWidth().clickable { service.insertMacro(macro.body) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(macro.name, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(TextIntegrity.preview(macro.body, 120), color = palette.muted,
                        fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
