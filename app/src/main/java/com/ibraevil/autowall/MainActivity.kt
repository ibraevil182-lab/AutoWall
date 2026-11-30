package com.ibraevil.autowall

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.work.*
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

private enum class WalloraTab(val title: String) {
    HOME("الرئيسية"), GALLERY("المعرض"), SCHEDULE("الجدولة"), SETTINGS("الإعدادات")
}

private val EvilPurple = Color(0xFFB34CFF)
private val EvilViolet = Color(0xFF762BDB)
private val EvilDark = Color(0xFF090611)

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("autowall", MODE_PRIVATE) }
    private var folderName by mutableStateOf("لم يتم اختيار مجلد")
    private var images by mutableStateOf<List<DocumentFile>>(emptyList())
    private var status by mutableStateOf("التغيير التلقائي متوقف")
    private var currentUri by mutableStateOf<String?>(null)

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            prefs.edit().putString("tree_uri", uri.toString()).apply()
            loadFolder()
            status = "تم تحميل مجلد الصور"
        } catch (_: Exception) { status = "تعذر الوصول إلى المجلد" }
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
            var doubleTap by remember { mutableStateOf(prefs.getBoolean("double_tap", true)) }
            var sensitivity by remember { mutableFloatStateOf(prefs.getFloat("gesture_zone", .30f)) }
            var showSplash by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { delay(1250); showSplash = false }

            val colors = if (darkMode) darkColorScheme(
                primary = EvilPurple, onPrimary = Color.White, secondary = Color(0xFFCB8BFF),
                background = Color(0xFF090611), surface = Color(0xFF151020),
                surfaceVariant = Color(0xFF241A35), onSurface = Color(0xFFF5EEFF),
                onBackground = Color(0xFFF5EEFF), onSurfaceVariant = Color(0xFFB9A9CC),
                outline = Color(0xFF55416C)
            ) else lightColorScheme(
                primary = Color(0xFF7024B8), secondary = Color(0xFF8C43C7),
                background = Color(0xFFF8F4FC), surface = Color.White,
                surfaceVariant = Color(0xFFEDE3F6), onSurface = Color(0xFF21152C)
            )

            MaterialTheme(colorScheme = colors) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            TopAppBar(
                                title = { Column {
                                    Text("EVIL BACKGROUNDS", style = MaterialTheme.typography.titleMedium)
                                    Text("YOUR WALLPAPER WORLD", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } },
                                actions = { Icon(Icons.Default.AutoAwesome, null, tint = EvilPurple, modifier = Modifier.padding(end = 18.dp)) },
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                            )
                        },
                        bottomBar = {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                WalloraTab.entries.forEach { item ->
                                    NavigationBarItem(selected = tab == item, onClick = { tab = item },
                                        icon = { Icon(when(item) {
                                            WalloraTab.HOME -> Icons.Default.Home
                                            WalloraTab.GALLERY -> Icons.Default.PhotoLibrary
                                            WalloraTab.SCHEDULE -> Icons.Default.Schedule
                                            WalloraTab.SETTINGS -> Icons.Default.Tune
                                        }, item.title) }, label = { Text(item.title) })
                                }
                            }
                        }
                    ) { padding ->
                        AnimatedContent(
                            targetState = tab,
                            modifier = Modifier.padding(padding).fillMaxSize(),
                            transitionSpec = {
                                (fadeIn(tween(190)) + scaleIn(initialScale = .985f, animationSpec = tween(190)))
                                    .togetherWith(fadeOut(tween(130)))
                            },
                            label = "page-transition"
                        ) { page ->
                            when (page) {
                                WalloraTab.HOME -> HomeScreen(
                                    currentUri, folderName, images.size, autoEnabled, status, doubleTap, sensitivity,
                                    { folderPicker.launch(null) },
                                    { changeWallpaper(images, 1, target) { currentUri = it } },
                                    { changeWallpaper(images, -1, target) { currentUri = it } },
                                    { changeRandom(images, target) }
                                )
                                WalloraTab.GALLERY -> GalleryScreen(folderName, images, { folderPicker.launch(null) }) { file ->
                                    try {
                                        applyWallpaper(file, target)
                                        currentUri = file.uri.toString()
                                        prefs.edit().putString("current_uri", currentUri).apply()
                                        status = "تم تطبيق الخلفية المختارة"
                                        tab = WalloraTab.HOME
                                    } catch (_: Exception) { status = "تعذر تطبيق الصورة" }
                                }
                                WalloraTab.SCHEDULE -> ScheduleScreen(
                                    intervalText, { intervalText = it }, mode,
                                    { mode = it; prefs.edit().putString("mode", it).apply() },
                                    target, { target = it; prefs.edit().putString("target", it).apply() },
                                    autoEnabled, status,
                                    {
                                        val minutes = intervalText.toIntOrNull()
                                        if (images.isEmpty()) status = "اختار مجلد صور يحتوي على صور أولًا"
                                        else if (minutes == null || minutes < 1 || minutes > 10080) status = "اكتب فاصلًا من دقيقة إلى 7 أيام"
                                        else startRotation(minutes) { message ->
                                            status = message
                                            autoEnabled = prefs.getBoolean("auto_enabled", false)
                                        }
                                    }, {
                                        stopRotation()
                                        autoEnabled = false
                                        status = "تم إيقاف التغيير التلقائي"
                                    }
                                )
                                WalloraTab.SETTINGS -> SettingsScreen(
                                    darkMode, { darkMode = it; prefs.edit().putBoolean("dark_mode", it).apply() },
                                    doubleTap, { doubleTap = it; prefs.edit().putBoolean("double_tap", it).apply() },
                                    sensitivity, { sensitivity = it; prefs.edit().putFloat("gesture_zone", it).apply() }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showSplash,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(420))
                    ) {
                        var logoScale by remember { mutableFloatStateOf(.82f) }
                        val animatedScale by animateFloatAsState(if (logoScale > .9f) 1f else .88f,
                            animationSpec = tween(650, easing = FastOutSlowInEasing), label = "splash-scale")
                        LaunchedEffect(Unit) { logoScale = 1f }
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF08040F), Color(0xFF1B0B2E), Color(0xFF08040F)))),
                            contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.scale(animatedScale)) {
                                Icon(Icons.Default.AutoAwesome, null, tint = EvilPurple, modifier = Modifier.size(62.dp))
                                Text("EVIL", color = Color.White, style = MaterialTheme.typography.displayMedium)
                                Text("BACKGROUNDS", color = Color(0xFFD9B4FF), style = MaterialTheme.typography.titleMedium)
                                Text("YOUR WALLPAPER WORLD", color = Color(0xFF9C7AB7), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startRotation(minutes: Int, result: (String) -> Unit) {
        prefs.edit().putInt("interval_minutes", minutes).putBoolean("auto_enabled", true).apply()
        if (minutes < 15) {
            val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                prefs.edit().putBoolean("auto_enabled", false).apply()
                try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) }
                catch (_: Exception) { }
                result("اسمح بجدولة المنبهات الدقيقة ثم اضغط تشغيل مرة أخرى")
                return
            }
            ExactWallpaperAlarm.schedule(this, minutes)
            result("تم تشغيل التغيير كل $minutes دقيقة باستخدام المنبه الدقيق")
        } else {
            ExactWallpaperAlarm.cancel(this)
            val request = PeriodicWorkRequestBuilder<WallpaperWorker>(minutes.toLong(), TimeUnit.MINUTES)
                .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES).build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "autowall_rotation", ExistingPeriodicWorkPolicy.UPDATE, request)
            result("تم تشغيل التغيير كل $minutes دقيقة")
        }
    }

    private fun stopRotation() {
        prefs.edit().putBoolean("auto_enabled", false).apply()
        ExactWallpaperAlarm.cancel(this)
        WorkManager.getInstance(this).cancelUniqueWork("autowall_rotation")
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
        applyAndSave(list[next], target, done)
    }

    private fun changeRandom(list: List<DocumentFile>, target: String) {
        if (list.isEmpty()) { status = "لا توجد صور في المجلد"; return }
        val current = prefs.getString("current_uri", null)
        val pool = list.filterNot { it.uri.toString() == current }.ifEmpty { list }
        applyAndSave(pool.random(), target) { currentUri = it }
    }

    private fun applyAndSave(file: DocumentFile, target: String, done: (String) -> Unit) {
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
                    contentResolver.openInputStream(file.uri)?.use { manager.setStream(it, null, true, android.app.WallpaperManager.FLAG_LOCK) }
                }
            }
        } ?: throw IllegalStateException("Image unavailable")
    }
}

@Composable
private fun HomeScreen(
    currentUri: String?, folder: String, count: Int, enabled: Boolean, status: String,
    doubleTap: Boolean, sensitivity: Float, onPick: () -> Unit, onNext: () -> Unit,
    onPrevious: () -> Unit, onRandom: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("خلفيتك الحالية", style = MaterialTheme.typography.headlineSmall)
        Card(shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
            Column {
                Box(Modifier.fillMaxWidth().height(330.dp).background(MaterialTheme.colorScheme.surfaceVariant)
                    .pointerInput(doubleTap, sensitivity, count) {
                        detectTapGestures(onDoubleTap = { point ->
                            if (doubleTap) {
                                val zone = size.width * sensitivity
                                when {
                                    point.x < zone -> onPrevious()
                                    point.x > size.width - zone -> onNext()
                                    else -> onRandom()
                                }
                            }
                        })
                    }) {
                    if (currentUri != null) AsyncImage(Uri.parse(currentUri), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Wallpaper, null, modifier = Modifier.size(54.dp), tint = EvilPurple)
                        Text("معاينة الخلفية هتظهر هنا")
                    }
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC08040F)))).padding(12.dp)) {
                        Text(if (doubleTap) "اضغط مرتين: يسار السابقة • يمين التالية • المنتصف عشوائي" else "التحكم بالضغط المزدوج متوقف",
                            color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text(if (enabled) "التغيير التلقائي مفعّل" else "التغيير التلقائي متوقف")
                        Text(if (enabled) "الجدولة تعمل في الخلفية" else "تحكم في توقيت التغيير من الجدولة",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(if (enabled) Icons.Default.CheckCircle else Icons.Default.PauseCircle, null,
                        tint = if (enabled) EvilPurple else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onPrevious, modifier = Modifier.weight(1f)) { Icon(Icons.Default.NavigateBefore, null); Text("السابقة") }
            Button(onClick = onRandom, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Shuffle, null); Text("عشوائي") }
            OutlinedButton(onClick = onNext, modifier = Modifier.weight(1f)) { Icon(Icons.Default.NavigateNext, null); Text("التالية") }
        }
        Text("مجلد الصور", style = MaterialTheme.typography.titleLarge)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FolderOpen, null, tint = EvilPurple, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text(folder, style = MaterialTheme.typography.titleMedium); Text("$count صورة متاحة", style = MaterialTheme.typography.bodySmall) }
                TextButton(onClick = onPick) { Text("اختيار") }
            }
        }
        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun GalleryScreen(folder: String, images: List<DocumentFile>, onPick: () -> Unit, onSelect: (DocumentFile) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column { Text("معرض الصور", style = MaterialTheme.typography.headlineSmall); Text("$folder • ${images.size} صورة", style = MaterialTheme.typography.bodySmall) }
            Button(onClick = onPick) { Icon(Icons.Default.CreateNewFolder, null); Text("مجلد") }
        }
        Spacer(Modifier.height(12.dp))
        if (images.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(52.dp), tint = EvilPurple)
                Text("المعرض فارغ"); Text("اختار مجلد الصور لعرض محتوياته")
                Button(onClick = onPick) { Text("اختيار مجلد") }
            }
        } else LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(images, key = { it.uri.toString() }) { file ->
                Card(Modifier.fillMaxWidth().clickable { onSelect(file) }, shape = RoundedCornerShape(18.dp)) {
                    Column { AsyncImage(file.uri, file.name, Modifier.fillMaxWidth().height(160.dp), contentScale = ContentScale.Crop)
                        Text(file.name ?: "صورة", Modifier.padding(10.dp), maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun ScheduleScreen(
    interval: String, onInterval: (String) -> Unit, mode: String, onMode: (String) -> Unit,
    target: String, onTarget: (String) -> Unit, enabled: Boolean, status: String,
    onStart: () -> Unit, onStop: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("جدولة الخلفيات", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("الفاصل الزمني", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(interval, onInterval, Modifier.fillMaxWidth(), label = { Text("المدة بالدقائق") },
                    supportingText = { Text("من دقيقة واحدة إلى 7 أيام. الفواصل القصيرة تحتاج إذن المنبه الدقيق.") })
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("1", "2", "5", "10", "15", "30", "60").forEach { v ->
                        FilterChip(selected = interval == v, onClick = { onInterval(v) }, label = { Text("$v د") })
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("طريقة اختيار الصور", style = MaterialTheme.typography.titleMedium)
                listOf("random" to "عشوائي", "ordered" to "بالترتيب").forEach { (v, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(mode == v, { onMode(v) }); Text(label) }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("تطبيق الخلفية على", style = MaterialTheme.typography.titleMedium)
                listOf("both" to "الرئيسية وشاشة القفل", "home" to "الرئيسية فقط", "lock" to "القفل فقط").forEach { (v, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(target == v, { onTarget(v) }); Text(label) }
                }
            }
        }
        Button(onClick = if (enabled) onStop else onStart, modifier = Modifier.fillMaxWidth()) {
            Icon(if (enabled) Icons.Default.Pause else Icons.Default.PlayArrow, null)
            Spacer(Modifier.width(8.dp)); Text(if (enabled) "إيقاف الجدولة" else "تشغيل الجدولة")
        }
        Text(status, color = MaterialTheme.colorScheme.primary)
        Text("ملاحظة: أندرويد قد يؤخر التنفيذ في وضع توفير البطارية، حتى مع المنبه الدقيق.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsScreen(
    dark: Boolean, onTheme: (Boolean) -> Unit, doubleTap: Boolean, onDoubleTap: (Boolean) -> Unit,
    sensitivity: Float, onSensitivity: (Float) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("الإعدادات", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("المظهر", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DarkMode, null, tint = EvilPurple); Spacer(Modifier.width(10.dp))
                    Text("الوضع الداكن البنفسجي", Modifier.weight(1f)); Switch(dark, onTheme)
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TouchApp, null, tint = EvilPurple); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) { Text("التحكم بالضغط المزدوج"); Text("داخل معاينة الصورة في التطبيق", style = MaterialTheme.typography.bodySmall) }
                    Switch(doubleTap, onDoubleTap)
                }
                Text("حجم منطقة اللمس الجانبية: ${(sensitivity * 100).toInt()}%")
                Slider(value = sensitivity, onValueChange = onSensitivity, valueRange = .20f.. .42f)
                Text("يسار المعاينة: السابقة • يمين المعاينة: التالية • المنتصف: عشوائي",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("التحكم فوق الشاشة الرئيسية أو التطبيقات الأخرى يحتاج خدمة وصول مستقلة وصلاحية يفعّلها المستخدم.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Evil Backgrounds", style = MaterialTheme.typography.titleMedium)
                Text("الإصدار 3.0 • إدارة وتغيير خلفيات هاتفك", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
