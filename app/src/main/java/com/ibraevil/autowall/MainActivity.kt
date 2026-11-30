package com.ibraevil.autowall

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.work.*
import coil.compose.AsyncImage
import java.util.concurrent.TimeUnit

private enum class WalloraTab(val title: String) {
    HOME("الرئيسية"), GALLERY("المعرض"), SCHEDULE("الجدولة"), SETTINGS("الإعدادات")
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("autowall", MODE_PRIVATE) }
    private var folderName by mutableStateOf("لم يتم اختيار مجلد")
    private var images by mutableStateOf<List<DocumentFile>>(emptyList())
    private var status by mutableStateOf("التغيير التلقائي متوقف")
    private var currentUri by mutableStateOf<String?>(null)

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("tree_uri", uri.toString()).apply()
                loadFolder()
            } catch (_: Exception) { status = "تعذر الوصول إلى المجلد" }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentUri = prefs.getString("current_uri", null)
        loadFolder()
        setContent {
            var tab by remember { mutableStateOf(WalloraTab.HOME) }
            var darkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", true)) }
            var intervalText by remember { mutableStateOf(prefs.getInt("interval_minutes", 30).toString()) }
            var mode by remember { mutableStateOf(prefs.getString("mode", "random") ?: "random") }
            var target by remember { mutableStateOf(prefs.getString("target", "both") ?: "both") }
            var autoEnabled by remember { mutableStateOf(prefs.getBoolean("auto_enabled", false)) }

            MaterialTheme(colorScheme = if (darkMode) darkColorScheme(
                primary = Color(0xFF8ED8E8), secondary = Color(0xFFB6C9D0),
                background = Color(0xFF0D151B), surface = Color(0xFF17232B)
            ) else lightColorScheme(primary = Color(0xFF176B7A), secondary = Color(0xFF547984))) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(title = {
                            Column {
                                Text("EVIL BACKGROUNDS", style = MaterialTheme.typography.titleLarge)
                                Text("3D Wallpaper Gallery", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }, actions = {
                            Icon(Icons.Default.Wallpaper, contentDescription = null,
                                modifier = Modifier.padding(end = 18.dp), tint = MaterialTheme.colorScheme.primary)
                        })
                    },
                    bottomBar = {
                        NavigationBar {
                            WalloraTab.entries.forEach { item ->
                                NavigationBarItem(selected = tab == item, onClick = { tab = item },
                                    icon = {
                                        Icon(when (item) {
                                            WalloraTab.HOME -> Icons.Default.Home
                                            WalloraTab.GALLERY -> Icons.Default.PhotoLibrary
                                            WalloraTab.SCHEDULE -> Icons.Default.Schedule
                                            WalloraTab.SETTINGS -> Icons.Default.Settings
                                        }, contentDescription = item.title)
                                    }, label = { Text(item.title) })
                            }
                        }
                    }
                ) { padding ->
                    when (tab) {
                        WalloraTab.HOME -> HomeScreen(Modifier.padding(padding), currentUri, folderName, images.size,
                            autoEnabled, status, { folderPicker.launch(null) },
                            { changeWallpaper(images, 1, target) { currentUri = it } },
                            { changeWallpaper(images, -1, target) { currentUri = it } },
                            { changeWallpaper(images, 1, target) { currentUri = it } })
                        WalloraTab.GALLERY -> GalleryScreen(Modifier.padding(padding), folderName, images,
                            { folderPicker.launch(null) }) { file ->
                            try {
                                applyWallpaper(file, target)
                                currentUri = file.uri.toString()
                                prefs.edit().putString("current_uri", currentUri).apply()
                                status = "تم تطبيق الخلفية المختارة"
                                tab = WalloraTab.HOME
                            } catch (_: Exception) { status = "تعذر تطبيق الصورة" }
                        }
                        WalloraTab.SCHEDULE -> ScheduleScreen(Modifier.padding(padding), intervalText, { intervalText = it },
                            mode, { mode = it; prefs.edit().putString("mode", it).apply() },
                            target, { target = it; prefs.edit().putString("target", it).apply() },
                            autoEnabled, {
                                val minutes = intervalText.toIntOrNull()
                                if (images.isEmpty()) status = "اختار مجلد صور يحتوي على صور أولًا"
                                else if (minutes == null || minutes < 15) status = "أقل فاصل مدعوم حاليًا هو 15 دقيقة"
                                else {
                                    prefs.edit().putInt("interval_minutes", minutes).putBoolean("auto_enabled", true).apply()
                                    val request = PeriodicWorkRequestBuilder<WallpaperWorker>(minutes.toLong(), TimeUnit.MINUTES).build()
                                    WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                                        "autowall_rotation", ExistingPeriodicWorkPolicy.UPDATE, request)
                                    autoEnabled = true
                                    status = "تم تشغيل التغيير التلقائي"
                                }
                            }, {
                                WorkManager.getInstance(this).cancelUniqueWork("autowall_rotation")
                                prefs.edit().putBoolean("auto_enabled", false).apply()
                                autoEnabled = false
                                status = "تم إيقاف التغيير التلقائي"
                            }, status)
                        WalloraTab.SETTINGS -> SettingsScreen(Modifier.padding(padding), darkMode) {
                            darkMode = it
                            prefs.edit().putBoolean("dark_mode", it).apply()
                        }
                    }
                }
            }
        }
    }

    private fun loadFolder() {
        val saved = prefs.getString("tree_uri", null)
        if (saved == null) { folderName = "لم يتم اختيار مجلد"; images = emptyList(); return }
        try {
            val root = DocumentFile.fromTreeUri(this, Uri.parse(saved))
            folderName = root?.name ?: "المجلد المحدد"
            val found = mutableListOf<DocumentFile>()
            root?.let { collectImages(it, found) }
            images = found
        } catch (_: Exception) { folderName = "المجلد غير متاح"; images = emptyList() }
    }

    private fun collectImages(folder: DocumentFile, output: MutableList<DocumentFile>) {
        folder.listFiles().forEach { file ->
            if (file.isDirectory) collectImages(file, output)
            else if (file.isFile && file.type?.startsWith("image/") == true) output.add(file)
        }
    }

    private fun changeWallpaper(list: List<DocumentFile>, direction: Int, target: String, done: (String) -> Unit) {
        if (list.isEmpty()) { status = "لا توجد صور في المجلد"; return }
        val current = prefs.getString("current_uri", null)
        val index = list.indexOfFirst { it.uri.toString() == current }
        val next = if (index < 0) 0 else (index + direction + list.size) % list.size
        val file = list[next]
        try {
            applyWallpaper(file, target)
            done(file.uri.toString())
            prefs.edit().putString("current_uri", file.uri.toString()).apply()
            status = "تم تغيير الخلفية"
        } catch (_: Exception) { status = "تعذر تطبيق الصورة" }
    }

    private fun applyWallpaper(file: DocumentFile, target: String) {
        val manager = android.app.WallpaperManager.getInstance(this)
        contentResolver.openInputStream(file.uri)?.use { stream ->
            when (target) {
                "home" -> manager.setStream(stream, null, true, android.app.WallpaperManager.FLAG_SYSTEM)
                "lock" -> manager.setStream(stream, null, true, android.app.WallpaperManager.FLAG_LOCK)
                else -> {
                    manager.setStream(stream, null, true, android.app.WallpaperManager.FLAG_SYSTEM)
                    contentResolver.openInputStream(file.uri)?.use {
                        manager.setStream(it, null, true, android.app.WallpaperManager.FLAG_LOCK)
                    }
                }
            }
        } ?: throw IllegalStateException("Image unavailable")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    modifier: Modifier, currentUri: String?, folder: String, count: Int, enabled: Boolean, status: String,
    onPick: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onChangeNow: () -> Unit
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("خلفيتك الحالية", style = MaterialTheme.typography.headlineSmall)
        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column {
                if (currentUri != null) AsyncImage(model = Uri.parse(currentUri), contentDescription = "الخلفية الحالية",
                    modifier = Modifier.fillMaxWidth().height(260.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else Box(Modifier.fillMaxWidth().height(220.dp).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Wallpaper, null, modifier = Modifier.size(48.dp))
                        Text("معاينة الخلفية هتظهر هنا")
                    }
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (enabled) "التغيير التلقائي مفعّل" else "التغيير التلقائي متوقف")
                    AssistChip(onClick = {}, label = { Text(if (enabled) "يعمل" else "متوقف") },
                        leadingIcon = { Icon(Icons.Default.Autorenew, null) })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onPrevious, modifier = Modifier.weight(1f)) { Icon(Icons.Default.NavigateBefore, null); Text("السابقة") }
            Button(onClick = onChangeNow, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Refresh, null); Text("تغيير الآن") }
            OutlinedButton(onClick = onNext, modifier = Modifier.weight(1f)) { Icon(Icons.Default.NavigateNext, null); Text("التالية") }
        }
        Text("مجلد الصور", style = MaterialTheme.typography.titleLarge)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FolderOpen, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(folder, style = MaterialTheme.typography.titleMedium)
                    Text("$count صورة متاحة", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onPick) { Text("اختيار") }
            }
        }
        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun GalleryScreen(
    modifier: Modifier, folder: String, images: List<DocumentFile>, onPick: () -> Unit, onSelect: (DocumentFile) -> Unit
) {
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()) {
            Column {
                Text("معرض الصور", style = MaterialTheme.typography.headlineSmall)
                Text("$folder • " + images.size + " صورة", style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onPick) { Icon(Icons.Default.CreateNewFolder, null); Text("مجلد") }
        }
        Spacer(Modifier.height(12.dp))
        if (images.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(52.dp))
                Text("المعرض فارغ")
                Text("اختار مجلد الصور لعرض محتوياته")
                Button(onClick = onPick) { Text("اختيار مجلد") }
            }
        } else LazyVerticalGrid(modifier = Modifier.weight(1f), columns = GridCells.Fixed(2), contentPadding = PaddingValues(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(images, key = { it.uri.toString() }) { file ->
                Card(Modifier.fillMaxWidth().clickable { onSelect(file) }, shape = RoundedCornerShape(16.dp)) {
                    Column {
                        AsyncImage(model = file.uri, contentDescription = file.name,
                            modifier = Modifier.fillMaxWidth().height(160.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        Text(file.name ?: "صورة", modifier = Modifier.padding(10.dp), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleScreen(
    modifier: Modifier, interval: String, onInterval: (String) -> Unit, mode: String, onMode: (String) -> Unit,
    target: String, onTarget: (String) -> Unit, enabled: Boolean, onStart: () -> Unit, onStop: () -> Unit, status: String
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("جدولة الخلفيات", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الفاصل الزمني بالدقائق", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = interval, onValueChange = onInterval, modifier = Modifier.fillMaxWidth(),
                    label = { Text("عدد الدقائق (15 دقيقة كحد أدنى)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("15", "30", "45", "60").forEach { v ->
                        FilterChip(selected = interval == v, onClick = { onInterval(v) }, label = { Text("$v د") })
                    }
                }
                Text("قد يؤخر أندرويد التنفيذ حسب وضع البطارية والقيود الخلفية.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("طريقة اختيار الصور", style = MaterialTheme.typography.titleMedium)
                listOf("random" to "عشوائي", "ordered" to "بالترتيب").forEach { (v, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = mode == v, onClick = { onMode(v) }); Text(label)
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("تطبيق الخلفية على", style = MaterialTheme.typography.titleMedium)
                listOf("both" to "الشاشة الرئيسية والقفل", "home" to "الشاشة الرئيسية", "lock" to "شاشة القفل").forEach { (v, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = target == v, onClick = { onTarget(v) }); Text(label)
                    }
                }
            }
        }
        Button(onClick = if (enabled) onStop else onStart, modifier = Modifier.fillMaxWidth()) {
            Icon(if (enabled) Icons.Default.Pause else Icons.Default.PlayArrow, null)
            Text(if (enabled) "إيقاف الجدولة" else "تشغيل الجدولة")
        }
        Text(status, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SettingsScreen(modifier: Modifier, dark: Boolean, onTheme: (Boolean) -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("الإعدادات", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("المظهر", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DarkMode, null)
                    Spacer(Modifier.width(10.dp))
                    Text("الوضع الداكن", modifier = Modifier.weight(1f))
                    Switch(checked = dark, onCheckedChange = onTheme)
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("معلومات التطبيق", style = MaterialTheme.typography.titleMedium)
                Text("Evil Backgrounds")
                Text("إدارة وتغيير خلفيات هاتفك", style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TouchApp, null)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("التحكم بالضغط المزدوج")
                    Text("ميزة التحكم العامة تحتاج خدمة وصول أو فقاعة عائمة، ولم يتم تفعيلها في هذا الإصدار.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
