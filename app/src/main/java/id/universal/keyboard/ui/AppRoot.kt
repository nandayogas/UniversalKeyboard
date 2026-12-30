package id.universal.keyboard.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shortcut
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.universal.keyboard.core.KeyboardMode
import id.universal.keyboard.core.MacroEngine
import id.universal.keyboard.core.TextIntegrity
import id.universal.keyboard.data.AppDatabase
import id.universal.keyboard.data.ClipboardEntity
import id.universal.keyboard.data.ClipboardRepository
import id.universal.keyboard.data.KeyboardSettings
import id.universal.keyboard.data.KeyboardTheme
import id.universal.keyboard.data.MacroEntity
import id.universal.keyboard.data.SaveResult
import id.universal.keyboard.data.SettingsStore
import id.universal.keyboard.data.ShortcutEntity
import id.universal.keyboard.data.ToolbarPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Page(val label: String, val icon: ImageVector) {
    HOME("Beranda", Icons.Filled.Home),
    CLIPBOARD("Clipboard", Icons.Filled.ContentPaste),
    MACROS("Macro", Icons.Filled.Bolt),
    SHORTCUTS("Shortcut", Icons.Filled.Shortcut),
    THEME("Tema & Layout", Icons.Filled.Palette),
    SETTINGS("Pengaturan", Icons.Filled.Settings),
    ABOUT("Tentang", Icons.Filled.Info),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val context = LocalContext.current
    val db = remember { AppDatabase.get(context) }
    val settingsStore = remember { SettingsStore(context) }
    val settings by settingsStore.settings.collectAsState(initial = KeyboardSettings())
    var page by remember { mutableStateOf(Page.HOME) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun update(transform: (KeyboardSettings) -> KeyboardSettings) {
        scope.launch { settingsStore.update(transform, settings) }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.padding(20.dp)) {
                    Text("Universal Keyboard", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("Keyboard PC + clipboard besar, 100% lokal",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 12.sp)
                }
                HorizontalDivider()
                Page.entries.forEach { p ->
                    NavigationDrawerItem(
                        label = { Text(p.label) },
                        icon = { Icon(p.icon, contentDescription = null) },
                        selected = page == p,
                        onClick = { page = p; scope.launch { drawer.close() } },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text("v0.1.0 • tanpa internet • tanpa root",
                    modifier = Modifier.padding(horizontal = 20.dp),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(page.label, fontWeight = FontWeight.Bold)
                            Text("Universal Keyboard", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawer.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Menu")
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    listOf(Page.HOME, Page.CLIPBOARD, Page.MACROS, Page.SETTINGS).forEach { p ->
                        NavigationBarItem(
                            selected = page == p,
                            onClick = { page = p },
                            icon = { Icon(p.icon, contentDescription = p.label) },
                            label = { Text(p.label, fontSize = 10.sp) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (page) {
                    Page.HOME -> HomePage(context, db)
                    Page.CLIPBOARD -> ClipboardPage(db)
                    Page.MACROS -> MacroPage(db)
                    Page.SHORTCUTS -> ShortcutPage(db)
                    Page.THEME -> ThemePage(settings, ::update)
                    Page.SETTINGS -> SettingsPage(settings, ::update)
                    Page.ABOUT -> AboutPage()
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
private fun HomePage(context: Context, db: AppDatabase) {
    val count by db.clipboard().count().collectAsState(initial = 0)
    val bytes by db.clipboard().totalBytes().collectAsState(initial = 0L)
    val macros by db.macros().all().collectAsState(initial = emptyList())
    val enabled = remember {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.enabledInputMethodList.any { it.packageName == context.packageName }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
        SectionCard("Build software. From your Android.", "Keyboard produktivitas dengan tombol PC, shortcut, macro, dan clipboard teks besar.") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatChip("$count", "clipboard")
                StatChip(TextIntegrity.humanSize(bytes.toInt().coerceAtLeast(0)), "tersimpan")
                StatChip("${macros.size}", "macro")
            }
        }
        SectionCard("Aktifkan keyboard", if (enabled) "Universal Keyboard sudah aktif di sistem." else "Dua langkah, sekali saja.") {
            Button(
                onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Keyboard, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("1. Aktifkan Universal Keyboard")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.showInputMethodPicker()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("2. Pilih sebagai keyboard utama") }
        }
        SectionCard("Cara pakai cepat") {
            listOf(
                "Mode PC: Ctrl, Alt, Fn, F1–F12, Home/End/PgUp/PgDn, panah.",
                "Ketuk modifier sekali = aktif satu tombol. Ketuk dua kali = terkunci.",
                "Ctrl+C / Ctrl+V / Ctrl+A bekerja lewat InputConnection; aplikasi yang tidak mendukung akan dilaporkan jujur di keyboard.",
                "Salin teks besar apa pun — otomatis masuk riwayat clipboard lokal, sampai 5 MB per item.",
                "Kolom password: riwayat clipboard otomatis nonaktif.",
            ).forEach { line ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(line, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun StatChip(value: String, label: String) {
    Column(
        Modifier.background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    }
}

@Composable
private fun ClipboardPage(db: AppDatabase) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ClipboardRepository(db.clipboard()) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ClipboardEntity?>(null) }
    var viewing by remember { mutableStateOf<ClipboardEntity?>(null) }
    val items by db.clipboard().recent(300).collectAsState(initial = emptyList())
    val categories by db.clipboard().categories().collectAsState(initial = emptyList())
    val filtered = items.filter {
        (query.isBlank() || it.title.contains(query, true) || it.body.contains(query, true)) &&
            (category.isBlank() || it.category == category)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            runCatching {
                val json = repo.exportJson(db.clipboard().allForExport(), db.macros().allForExport())
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }.onSuccess { withContext(Dispatchers.Main) { status = "Backup diekspor ✓" } }
                .onFailure { withContext(Dispatchers.Main) { status = "Ekspor gagal: ${it.message}" } }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                    ?: error("File kosong")
                repo.importJson(json, db.macros())
            }.onSuccess { (c, m, s) ->
                withContext(Dispatchers.Main) { status = "Impor: $c clipboard, $m macro, $s dilewati" }
            }.onFailure { withContext(Dispatchers.Main) { status = "Impor gagal: ${it.message}" } }
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Cari clipboard…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(selected = category.isBlank(), onClick = { category = "" }, label = { Text("Semua") })
            categories.take(4).forEach { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { exportLauncher.launch("universal-keyboard-backup.json") }) {
                Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp)); Text("Ekspor")
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp)); Text("Impor")
            }
            OutlinedButton(onClick = {
                scope.launch(Dispatchers.IO) { db.clipboard().clearUnpinned() }
                status = "Riwayat tidak disematkan dihapus"
            }) { Text("Bersihkan") }
        }
        status?.let {
            Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        if (filtered.isEmpty()) {
            Text("Belum ada clipboard. Salin teks besar dari aplikasi mana pun.",
                modifier = Modifier.padding(20.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(filtered, key = { it.id }) { item ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                        .clickable { viewing = item },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.pinned) Icon(Icons.Filled.PushPin, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            if (item.favorite) Icon(Icons.Filled.Star, contentDescription = null,
                                tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
                            Text(item.title, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        }
                        Text(TextIntegrity.preview(item.body, 200), fontSize = 12.sp, maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        Text(
                            "${item.charCount} karakter • ${item.wordCount} kata • ${TextIntegrity.humanSize(item.byteSize)} • ${item.category}",
                            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        )
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("UK", item.body))
                                status = "Disalin ✓"
                            }) { Icon(Icons.Filled.ContentCopy, contentDescription = "Salin") }
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) {
                                    db.clipboard().update(item.copy(pinned = !item.pinned,
                                        updatedAt = System.currentTimeMillis()))
                                }
                            }) { Icon(Icons.Filled.PushPin, contentDescription = "Sematkan") }
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) {
                                    db.clipboard().update(item.copy(favorite = !item.favorite,
                                        updatedAt = System.currentTimeMillis()))
                                }
                            }) { Icon(Icons.Filled.Star, contentDescription = "Favorit") }
                            IconButton(onClick = { editing = item }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) { db.clipboard().delete(item.id) }
                            }) { Icon(Icons.Filled.Delete, contentDescription = "Hapus") }
                        }
                    }
                }
            }
        }
    }

    viewing?.let { item ->
        AlertDialog(
            onDismissRequest = { viewing = null },
            title = { Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(Modifier.height(360.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        "SHA-256: ${item.sha256.take(16)}… • utuh: " +
                            if (TextIntegrity.verify(item.body, item.sha256)) "ya ✓" else "TIDAK",
                        fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(item.body, fontSize = 13.sp)
                }
            },
            confirmButton = { TextButton(onClick = { viewing = null }) { Text("Tutup") } },
        )
    }
    editing?.let { item ->
        var title by remember(item.id) { mutableStateOf(item.title) }
        var body by remember(item.id) { mutableStateOf(item.body) }
        var cat by remember(item.id) { mutableStateOf(item.category) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit clipboard") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(title, { title = it }, label = { Text("Judul") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(cat, { cat = it }, label = { Text("Kategori") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(body, { body = it }, label = { Text("Isi") },
                        modifier = Modifier.height(180.dp))
                    Text("${TextIntegrity.charCount(body)} karakter • ${TextIntegrity.wordCount(body)} kata",
                        fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        db.clipboard().update(
                            ClipboardEntity.fromText(body, title, cat).copy(
                                id = item.id, pinned = item.pinned, favorite = item.favorite,
                                createdAt = item.createdAt, updatedAt = System.currentTimeMillis(),
                            )
                        )
                    }
                    editing = null
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun MacroPage(db: AppDatabase) {
    val scope = rememberCoroutineScope()
    val macros by db.macros().all().collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<MacroEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        SectionCard("Macro", "Template teks, prompt AI, kode — sekali ketuk dari keyboard. Placeholder: {{date}} {{time}} {{clipboard}}") {
            Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Buat macro baru")
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(macros, key = { it.id }) { macro ->
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(macro.name, fontWeight = FontWeight.SemiBold)
                        Text(TextIntegrity.preview(macro.body, 160), fontSize = 12.sp, maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { editing = macro }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) { db.macros().delete(macro.id) }
                            }) { Icon(Icons.Filled.Delete, contentDescription = "Hapus") }
                        }
                    }
                }
            }
        }
    }
    if (creating || editing != null) {
        val initial = editing
        var name by remember(initial?.id, creating) { mutableStateOf(initial?.name ?: "") }
        var body by remember(initial?.id, creating) { mutableStateOf(initial?.body ?: "") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { creating = false; editing = null },
            title = { Text(if (initial == null) "Macro baru" else "Edit macro") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, label = { Text("Nama") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(body, { body = it }, label = { Text("Isi macro") },
                        modifier = Modifier.height(160.dp))
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val err = MacroEngine.validate(name, body)
                    if (err != null) { error = err; return@TextButton }
                    scope.launch(Dispatchers.IO) {
                        if (initial == null) db.macros().insert(MacroEntity(name = name, body = body))
                        else db.macros().update(initial.copy(name = name, body = body,
                            updatedAt = System.currentTimeMillis()))
                    }
                    creating = false; editing = null
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { creating = false; editing = null }) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun ShortcutPage(db: AppDatabase) {
    val scope = rememberCoroutineScope()
    val shortcuts by db.shortcuts().all().collectAsState(initial = emptyList())
    var trigger by remember { mutableStateOf("") }
    var expansion by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        SectionCard("Shortcut bawaan") {
            listOf(
                "Ctrl+A" to "Pilih semua", "Ctrl+C" to "Salin", "Ctrl+V" to "Tempel",
                "Ctrl+X" to "Potong", "Ctrl+Z" to "Urungkan (jika didukung aplikasi)",
                "Ctrl+Y" to "Ulangi", "Ctrl+S" to "Simpan", "Ctrl+F" to "Cari",
                "Shift+Panah" to "Seleksi teks", "Ctrl+Panah" to "Navigasi per kata",
                "Home / End" to "Awal / akhir baris",
                "Ctrl+Home / Ctrl+End" to "Awal / akhir dokumen",
            ).forEach { (combo, desc) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(combo, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                        fontSize = 13.sp, modifier = Modifier.width(150.dp))
                    Text(desc, fontSize = 13.sp)
                }
            }
        }
        SectionCard("Shortcut teks sendiri", "Simpan singkatan dan teks panjangnya untuk referensi cepat.") {
            OutlinedTextField(trigger, { trigger = it }, label = { Text("Singkatan, mis. ;email") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(expansion, { expansion = it }, label = { Text("Teks lengkap") },
                modifier = Modifier.fillMaxWidth().height(100.dp))
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (trigger.isNotBlank() && expansion.isNotEmpty()) {
                        scope.launch(Dispatchers.IO) {
                            db.shortcuts().insert(ShortcutEntity(trigger = trigger, expansion = expansion))
                        }
                        trigger = ""; expansion = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Tambah shortcut") }
        }
        shortcuts.forEach { s ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.trigger, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        Text(TextIntegrity.preview(s.expansion, 120), fontSize = 12.sp, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        scope.launch(Dispatchers.IO) { db.shortcuts().delete(s.id) }
                    }) { Icon(Icons.Filled.Delete, contentDescription = "Hapus") }
                }
            }
        }
    }
}

@Composable
private fun ThemePage(settings: KeyboardSettings, update: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        SectionCard("Tema keyboard") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyboardTheme.entries.forEach { t ->
                    FilterChip(
                        selected = settings.theme == t,
                        onClick = { update { it.copy(theme = t) } },
                        label = { Text(t.label) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Warna aksen", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0xFF38BDF8, 0xFF818CF8, 0xFF34D399, 0xFFF472B6, 0xFFFBBF24, 0xFFF87171)
                    .forEach { argb ->
                        Box(
                            Modifier.size(38.dp)
                                .background(Color(argb), RoundedCornerShape(12.dp))
                                .clickable { update { it.copy(accentArgb = argb) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (settings.accentArgb == argb) {
                                Icon(Icons.Filled.Check, contentDescription = "Dipilih", tint = Color.White)
                            }
                        }
                    }
            }
        }
        SectionCard("Ukuran & layout") {
            Text("Mode awal", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KeyboardMode.entries.forEach { m ->
                    FilterChip(
                        selected = settings.mode == m,
                        onClick = { update { it.copy(mode = m) } },
                        label = { Text(m.label) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SliderRow("Tinggi tombol", settings.keyHeightDp, 40f, 72f, "dp") {
                update { s -> s.copy(keyHeightDp = it) }
            }
            SliderRow("Jarak tombol", settings.keySpacingDp, 1f, 10f, "dp") {
                update { s -> s.copy(keySpacingDp = it) }
            }
            SliderRow("Skala keyboard", settings.keyboardScale, 0.8f, 1.25f, "x") {
                update { s -> s.copy(keyboardScale = it) }
            }
            Spacer(Modifier.height(6.dp))
            Text("Posisi toolbar", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolbarPosition.entries.forEach { p ->
                    FilterChip(
                        selected = settings.toolbar == p,
                        onClick = { update { it.copy(toolbar = p) } },
                        label = { Text(p.label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, min: Float, max: Float, unit: String,
                      onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, modifier = Modifier.width(120.dp))
        Slider(value = value, onValueChange = onChange, valueRange = min..max,
            modifier = Modifier.weight(1f))
        Text("%.1f%s".format(value, unit), fontSize = 12.sp, modifier = Modifier.width(52.dp))
    }
}

@Composable
private fun SettingsPage(settings: KeyboardSettings, update: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        SectionCard("Umpan balik") {
            SwitchRow("Getar saat mengetik", settings.haptic) { v -> update { it.copy(haptic = v) } }
            SwitchRow("Suara tombol", settings.sound) { v -> update { it.copy(sound = v) } }
        }
        SectionCard("Clipboard", "Semua data clipboard hanya tersimpan lokal di perangkat ini.") {
            SwitchRow("Aktifkan riwayat clipboard", settings.clipboardEnabled) { v ->
                update { it.copy(clipboardEnabled = v) }
            }
            SwitchRow("Simpan otomatis saat menyalin", settings.clipboardAutoSave) { v ->
                update { it.copy(clipboardAutoSave = v) }
            }
        }
        SectionCard("Mode melayang", "Keyboard bisa digeser dengan pegangan di toolbar.") {
            SwitchRow("Keyboard melayang", settings.floating) { v -> update { it.copy(floating = v) } }
        }
        SectionCard("Privasi") {
            Text(
                "Universal Keyboard tidak punya izin internet. Ketikan tidak dikirim ke server, " +
                    "password tidak dikumpulkan, dan riwayat clipboard mati otomatis di kolom password.",
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun AboutPage() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        SectionCard("Universal Keyboard", "Versi 0.1.0 • Android 10+ • tanpa root") {
            Text(
                "Keyboard produktivitas yang menggabungkan keyboard smartphone dan PC: " +
                    "Ctrl/Alt/Fn/F1–F12, shortcut engine, macro, mode programming, dan " +
                    "clipboard teks besar sampai 5 MB dengan verifikasi checksum SHA-256.",
                fontSize = 13.sp,
            )
        }
        SectionCard("Keterbatasan jujur") {
            listOf(
                "Tidak semua aplikasi mendukung semua shortcut; hasil dilaporkan apa adanya di keyboard.",
                "Paste teks sangat besar bisa dibatasi aplikasi tujuan; proses chunked menampilkan progres dan kegagalan.",
                "Mode melayang digeser dalam area keyboard; Android tidak mengizinkan IME bebas melayang di atas semua aplikasi tanpa izin khusus.",
            ).forEach { Text("• $it", fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp)) }
        }
    }
}
