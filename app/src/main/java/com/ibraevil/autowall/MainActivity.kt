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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import android.graphics.drawable.Drawable
import android.app.WallpaperManager
import android.content.Context
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.work.*
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

private enum class WalloraTab(val title: String) {
    HOME("الرئيسية"), GALLERY("المعرض"), FAVORITES("المفضلة"), SCHEDULE("الجدولة"), SETTINGS("الإعدادات");
    fun label(english: Boolean) = tr(title, english)
}

private val englishText = mapOf(
    "الرئيسية" to "Home",
    "المعرض" to "Gallery",
    "الجدولة" to "Schedule",
    "الإعدادات" to "Settings",
    "لم يتم اختيار مجلد" to "No folder selected",
    "التغيير التلقائي متوقف" to "Automatic rotation is off",
    "تم تحميل مجلد الصور" to "Image folder loaded",
    "تعذر الوصول إلى المجلد" to "Cannot access folder",
    "تم تطبيق الخلفية المختارة" to "Selected wallpaper applied",
    "تعذر تطبيق الصورة" to "Could not apply image",
    "اسمح بجدولة المنبهات الدقيقة ثم اضغط تشغيل مرة أخرى" to "Allow exact alarms, then tap Start again",
    "المجلد المحدد" to "Selected folder",
    "المجلد غير متاح" to "Folder unavailable",
    "لا توجد صور في المجلد" to "No images in folder",
    "تم تغيير الخلفية" to "Wallpaper changed",
    "خلفيتك الحالية" to "Current wallpaper",
    "معاينة الخلفية هتظهر هنا" to "Wallpaper preview appears here",
    "اضغط مرتين: يسار السابقة • يمين التالية • المنتصف عشوائي" to "Double tap: left = previous • right = next • center = random",
    "التغيير التلقائي مفعّل" to "Automatic rotation enabled",
    "الجدولة تعمل في الخلفية" to "Rotation is running in the background",
    "تحكم في توقيت التغيير من الجدولة" to "Set rotation timing in Schedule",
    "السابقة" to "Previous",
    "عشوائي" to "Random",
    "التالية" to "Next",
    "مجلد الصور" to "Image folder",
    "اختيار" to "Choose",
    "معرض الصور" to "Photo gallery",
    "مجلد" to "Folder",
    "صورة" to "Image",
    "المعرض فارغ" to "Gallery is empty",
    "اختار مجلد الصور لعرض محتوياته" to "Choose an image folder to view its contents",
    "اختيار مجلد" to "Choose folder",
    "جدولة الخلفيات" to "Wallpaper schedule",
    "الفاصل الزمني" to "Interval",
    "المدة بالدقائق" to "Interval in minutes",
    "من دقيقة واحدة إلى 7 أيام. الفواصل القصيرة تحتاج إذن المنبه الدقيق." to "From 1 minute to 7 days. Short intervals require exact-alarm permission.",
    "طريقة اختيار الصور" to "Image selection",
    "بالترتيب" to "In order",
    "تطبيق الخلفية على" to "Apply wallpaper to",
    "الرئيسية وشاشة القفل" to "Home and lock screen",
    "الرئيسية فقط" to "Home screen only",
    "القفل فقط" to "Lock screen only",
    "إيقاف الجدولة" to "Stop schedule",
    "تشغيل الجدولة" to "Start schedule",
    "ملاحظة: أندرويد قد يؤخر التنفيذ في وضع توفير البطارية، حتى مع المنبه الدقيق." to "Note: Android may delay rotation during battery saver, even with exact alarms.",
    "المظهر" to "Appearance",
    "الوضع الداكن البنفسجي" to "Pure black dark mode",
    "الوضع الداكن الأسود" to "Pure black dark mode",
    "داخل معاينة الصورة في التطبيق" to "Inside the in-app image preview",
    "يسار المعاينة: السابقة • يمين المعاينة: التالية • المنتصف: عشوائي" to "Preview left: previous • right: next • center: random",
    "الإصدار 3.0 • إدارة وتغيير خلفيات هاتفك" to "Version 3.0 • Manage and rotate your wallpapers",
    "تم إيقاف التغيير التلقائي" to "Automatic rotation stopped",
    "اكتب فاصلًا من دقيقة إلى 7 أيام" to "Enter an interval from 1 minute to 7 days",
    "اختار مجلد صور يحتوي على صور أولًا" to "Choose a folder containing images first",
    "فعّل الخدمة من إعدادات أندرويد، ثم استخدم زر إمكانية الوصول لتغيير الخلفية من أي تطبيق." to "Enable the service in Android Settings, then use the system accessibility button to change wallpaper from any app.",
    "اللغة" to "Language",
    "العربية" to "Arabic",
    "الإنجليزية" to "English"
)
private fun tr(value: String, english: Boolean): String {
    if (!english) return value
    val interval = Regex("^تم تشغيل التغيير كل ([0-9]+) دقيقة( باستخدام المنبه الدقيق)?$").matchEntire(value)
    if (interval != null) {
        val minutes = interval.groupValues[1]
        return if (interval.groupValues[2].isNotEmpty()) "Rotation started every $minutes minutes using exact alarms"
            else "Rotation started every $minutes minutes"
    }
    return englishText[value] ?: value
}


private val EvilPurple = Color(0xFFE6E6E6)
private val EvilViolet = Color(0xFF9A9A9A)
private val EvilDark = Color.Black

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("autowall", MODE_PRIVATE) }
    private var folderName by mutableStateOf("لم يتم اختيار مجلد")
    private var images by mutableStateOf<List<DocumentFile>>(emptyList())
    private var status by mutableStateOf("التغيير التلقائي متوقف")
    private var currentUri by mutableStateOf<String?>(null)
    private var actualWallpaper by mutableStateOf<Drawable?>(null)
    @Volatile private var folderLoadToken = 0
    private val favorites = mutableStateListOf<String>()
    private fun refreshCurrentWallpaper() { actualWallpaper = try { WallpaperManager.getInstance(this).drawable } catch (_: Exception) { null } }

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
        favorites.addAll((prefs.getStringSet("favorites", emptySet()) ?: emptySet()).filterNot { it.startsWith("https://") })
        refreshCurrentWallpaper()
        loadFolder()
        setContent {
            var tab by remember { mutableStateOf(WalloraTab.HOME) }
            var darkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", true)) }
            var english by remember { mutableStateOf(prefs.getBoolean("english", true)) }
            var intervalText by remember { mutableStateOf(prefs.getInt("interval_minutes", 30).toString()) }
            var mode by remember { mutableStateOf(prefs.getString("mode", "random") ?: "random") }
            var target by remember { mutableStateOf(prefs.getString("target", "both") ?: "both") }
            var autoEnabled by remember { mutableStateOf(prefs.getBoolean("auto_enabled", false)) }
            var showSplash by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { delay(1250); showSplash = false }

            val colors = if (darkMode) darkColorScheme(
                primary = Color(0xFFEAEAEA), onPrimary = Color.Black, secondary = Color(0xFFBDBDBD),
                background = Color.Black, surface = Color(0xFF101010),
                surfaceVariant = Color(0xFF1B1B1B), onSurface = Color(0xFFF5F5F5),
                onBackground = Color(0xFFF5F5F5), onSurfaceVariant = Color(0xFFB8B8B8), outline = Color(0xFF444444)
            ) else lightColorScheme(
                primary = Color(0xFF222222), secondary = Color(0xFF555555),
                background = Color(0xFFF5F5F5), surface = Color.White,
                surfaceVariant = Color(0xFFE8E8E8), onSurface = Color(0xFF151515)
            )

            MaterialTheme(colorScheme = colors) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            TopAppBar(
                                title = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Image(painter = painterResource(id = com.ibraevil.autowall.R.drawable.evil_icon_3d),
                                        contentDescription = "EVIL logo", modifier = Modifier.size(42.dp), contentScale = ContentScale.Fit)
                                    Column {
                                        Text("EVIL BACKGROUNDS", style = MaterialTheme.typography.titleMedium)
                                        Text("YOUR WALLPAPER WORLD", style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                } },
                                actions = { Row(verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = { english = !english; prefs.edit().putBoolean("english", english).apply() }) { Text(if (english) "عربي" else "EN") }; Icon(Icons.Default.AutoAwesome, null, tint = EvilPurple, modifier = Modifier.size(20.dp).padding(end = 4.dp)) } },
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
                                            WalloraTab.FAVORITES -> Icons.Default.Favorite
                                            WalloraTab.SCHEDULE -> Icons.Default.Schedule
                                            WalloraTab.SETTINGS -> Icons.Default.Tune
                                        }, item.label(english), modifier = Modifier.size(20.dp)) }, label = { Text(item.label(english)) })
                                }
                            }
                        }
                    ) { padding ->
                        AnimatedContent(
                            targetState = tab,
                            modifier = Modifier.padding(padding).fillMaxSize(),
                            transitionSpec = {
                                (fadeIn(tween(220)) + scaleIn(initialScale = .985f, animationSpec = tween(220)) +
                                androidx.compose.animation.slideInHorizontally(
                                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                                ) { it / 18 })
                                .togetherWith(
                                    fadeOut(tween(150)) + androidx.compose.animation.slideOutHorizontally(
                                        animationSpec = tween(150)
                                    ) { -it / 24 }
                                )
                            },
                            label = "page-transition"
                        ) { page ->
                            when (page) {
                                WalloraTab.HOME -> HomeScreen(
                                    actualWallpaper, folderName, images.size, autoEnabled, status, english, target,
                                    { target = it; prefs.edit().putString("target", it).apply() },
                                    images.take(4), currentUri,
                                    { folderPicker.launch(null) },
                                    { changeWallpaper(images, 1, target) { currentUri = it } },
                                    { changeWallpaper(images, -1, target) { currentUri = it } },
                                    { changeRandom(images, target) },
                                    { tab = WalloraTab.GALLERY },
                                    { tab = WalloraTab.SCHEDULE }
                                )
                                WalloraTab.GALLERY -> GalleryScreen(folderName, images, english, favorites.toSet(), { uri -> toggleFavorite(uri) }, { folderPicker.launch(null) }) { file ->
                                    try {
                                        applyWallpaper(file, target)
                                        currentUri = file.uri.toString()
                                        refreshCurrentWallpaper()
                                        prefs.edit().putString("current_uri", currentUri).apply()
                                        status = "تم تطبيق الخلفية المختارة"
                                        tab = WalloraTab.HOME
                                    } catch (_: Exception) { status = "تعذر تطبيق الصورة" }
                                }
                                WalloraTab.FAVORITES -> FavoritesScreen(favorites.filterNot { it.startsWith("https://") }, english, { toggleFavorite(it) }, { uri -> applyFavorite(uri, target) { currentUri = uri; prefs.edit().putString("current_uri", uri).apply(); refreshCurrentWallpaper(); tab = WalloraTab.HOME } })
                                WalloraTab.SCHEDULE -> ScheduleScreen(
                                    intervalText, { intervalText = it }, mode,
                                    { mode = it; prefs.edit().putString("mode", it).apply() },
                                    target, { target = it; prefs.edit().putString("target", it).apply() },
                                    autoEnabled, status, english,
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
                                    english,
                                    { english = it; prefs.edit().putBoolean("english", it).apply() }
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
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black, Color(0xFF101010), Color.Black))),
                            contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.scale(animatedScale)) {
                                Image(
                                    painter = painterResource(id = com.ibraevil.autowall.R.drawable.evil_icon_3d),
                                    contentDescription = "Evil Backgrounds 3D logo",
                                    modifier = Modifier.size(210.dp),
                                    contentScale = ContentScale.Fit
                                )
                                Text(tr("YOUR WALLPAPER WORLD", english), color = Color(0xFFBDBDBD), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() { super.onResume(); refreshCurrentWallpaper() }

    private fun toggleFavorite(uri: String) { if (favorites.contains(uri)) favorites.remove(uri) else favorites.add(uri); prefs.edit().putStringSet("favorites", favorites.toSet()).apply() }
    private fun applyFavorite(uri: String, target: String, done: () -> Unit) {
        try {
            val manager = WallpaperManager.getInstance(this)
            val flags = when (target) {
                "lock" -> WallpaperManager.FLAG_LOCK
                "home" -> WallpaperManager.FLAG_SYSTEM
                else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }
            contentResolver.openInputStream(Uri.parse(uri))?.use { manager.setStream(it, null, true, flags) }
                ?: throw IllegalStateException("Image unavailable")
            done()
        } catch (_: Exception) { status = "تعذر تطبيق الصورة" }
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
        if (saved == null) {
            folderName = "لم يتم اختيار مجلد"
            images = emptyList()
            return
        }
        val requestToken = ++folderLoadToken
        Thread {
            try {
                val root = DocumentFile.fromTreeUri(this, Uri.parse(saved))
                val loadedName = root?.name ?: "المجلد المحدد"
                val found = mutableListOf<DocumentFile>()
                root?.let { collectImages(it, found) }
                runOnUiThread {
                    if (requestToken == folderLoadToken) {
                        folderName = loadedName
                        images = found
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (requestToken == folderLoadToken) {
                        folderName = "المجلد غير متاح"
                        images = emptyList()
                    }
                }
            }
        }.start()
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
        val selected = WallpaperRotation.chooseNext(this, list) ?: return
        applyAndSave(selected, target) { currentUri = it }
    }

    private fun applyAndSave(file: DocumentFile, target: String, done: (String) -> Unit) {
        try {
            applyWallpaper(file, target)
            done(file.uri.toString())
            refreshCurrentWallpaper()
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
    actualWallpaper: Drawable?, folder: String, count: Int, enabled: Boolean, status: String,
    english: Boolean, target: String, onTarget: (String) -> Unit, previewImages: List<DocumentFile>,
    previewUri: String?, onPick: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onRandom: () -> Unit,
    onGallery: () -> Unit, onSchedule: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (english) "Your visual space" else "مساحتك البصرية", style = MaterialTheme.typography.headlineSmall)
                Text(if (english) "Manage your screen in style" else "تحكم في شكل شاشتك", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(50), color = Color(0xFF202A31)) {
                Text("EVIL", Modifier.padding(horizontal = 14.dp, vertical = 7.dp), color = Color(0xFFB9D7E8), style = MaterialTheme.typography.labelLarge)
            }
        }
        Card(shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF101316)),
            border = BorderStroke(1.dp, Color(0xFF52616B).copy(alpha = .55f))) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(if (english) "LIVE PREVIEW" else "معاينة مباشرة", style = MaterialTheme.typography.labelLarge, color = Color(0xFFB9D7E8))
                    Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF9DB7C7))
                }
                Box(Modifier.fillMaxWidth().height(310.dp).background(Color(0xFF080A0C), RoundedCornerShape(20.dp))) {
                    if (previewUri != null || actualWallpaper != null) {
                        AnimatedContent(
                            targetState = previewUri,
                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                            label = "live-wallpaper-preview"
                        ) { selectedUri ->
                            AsyncImage(
                                model = selectedUri ?: actualWallpaper,
                                contentDescription = "Current wallpaper preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    } else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Wallpaper, null, modifier = Modifier.size(48.dp), tint = Color(0xFF9DB7C7))
                        Text(if (english) "Your current wallpaper appears here" else "الخلفية الحالية هتظهر هنا", color = Color.White)
                    }
                    Surface(Modifier.align(Alignment.BottomStart).padding(12.dp), color = Color(0xCC080A0C), shape = RoundedCornerShape(12.dp)) {
                        Text(if (english) "CURRENT WALLPAPER" else "الخلفية الحالية", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(selected = target == "both", onClick = { onTarget("both") }, label = { Text(if (english) "Both" else "الاتنين") }, modifier = Modifier.weight(.75f))
                    FilterChip(selected = target == "home", onClick = { onTarget("home") }, label = { Text(if (english) "Home" else "الرئيسية") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = target == "lock", onClick = { onTarget("lock") }, label = { Text(if (english) "Lock" else "القفل") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onPrevious, modifier = Modifier.weight(1f)) { Icon(Icons.Default.NavigateBefore, null); Text(if (english) "Previous" else "السابق") }
                    Button(onClick = onRandom, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Shuffle, null); Text(if (english) "Random" else "عشوائي") }
                    OutlinedButton(onClick = onNext, modifier = Modifier.weight(1f)) { Icon(Icons.Default.NavigateNext, null); Text(if (english) "Next" else "التالي") }
                }
            }
        }
        Card(Modifier.fillMaxWidth().clickable { onSchedule() }, shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(15.dp), color = Color(0xFF202A31)) {
                    Icon(Icons.Default.Autorenew, null, modifier = Modifier.padding(12.dp).size(25.dp), tint = Color(0xFFB9D7E8))
                }
                Column(Modifier.weight(1f)) {
                    Text(if (english) "AUTOMATIC CHANGE" else "التغيير التلقائي", style = MaterialTheme.typography.titleSmall)
                    Text(if (enabled) (if (english) "Running in background" else "يعمل في الخلفية") else (if (english) "Tap to configure rotation" else "اضغط لضبط مواعيد التغيير"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(count.toString(), style = MaterialTheme.typography.headlineSmall, color = Color(0xFFB9D7E8))
                    Text(if (english) "PHOTOS" else "صورة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (english) "MY WALLPAPERS" else "خلفياتي", style = MaterialTheme.typography.titleLarge)
                Text(folder, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            TextButton(onClick = onGallery) { Text(if (english) "SEE ALL" else "عرض الكل") }
        }
        if (previewImages.isEmpty()) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .3f))) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.FolderOpen, null, tint = Color(0xFF9DB7C7), modifier = Modifier.size(34.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (english) "Your gallery is waiting" else "معرضك مستني صورك")
                        Text(if (english) "Choose a folder to show your wallpapers here." else "اختار مجلد الصور عشان تظهر خلفياتك هنا.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = onPick) { Text(if (english) "Choose" else "اختيار") }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                previewImages.forEach { file ->
                    Card(Modifier.weight(1f).height(142.dp).clickable { onGallery() }, shape = RoundedCornerShape(16.dp)) {
                        AsyncImage(model = file.uri, contentDescription = file.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun GalleryScreen(folder: String, images: List<DocumentFile>, english: Boolean, favorites: Set<String>, onFavorite: (String) -> Unit, onPick: () -> Unit, onSelect: (DocumentFile) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column { Text(tr("معرض الصور", english), style = MaterialTheme.typography.headlineSmall); Text(if (english) "$folder • ${images.size} images" else "$folder • ${images.size} صورة", style = MaterialTheme.typography.bodySmall) }
            Button(onClick = onPick) { Icon(Icons.Default.CreateNewFolder, null, modifier = Modifier.size(18.dp)); Text(tr("مجلد", english)) }
        }
        Spacer(Modifier.height(12.dp))
        if (images.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(42.dp), tint = EvilPurple)
                Text(tr("المعرض فارغ", english)); Text(tr("اختار مجلد الصور لعرض محتوياته", english))
                Button(onClick = onPick) { Text(tr("اختيار مجلد", english)) }
            }
        } else LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(images, key = { it.uri.toString() }) { file ->
                Card(Modifier.fillMaxWidth().clickable { onSelect(file) }, shape = RoundedCornerShape(18.dp)) {
                    Column { Box { AsyncImage(file.uri, file.name, Modifier.fillMaxWidth().height(160.dp), contentScale = ContentScale.Crop); IconButton(onClick = { onFavorite(file.uri.toString()) }, modifier = Modifier.align(Alignment.TopEnd)) { Icon(if (favorites.contains(file.uri.toString())) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = Color.Red) } }
                        Text(file.name ?: "Image", Modifier.padding(10.dp), maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun FavoritesScreen(
    favorites: List<String>,
    english: Boolean,
    onRemove: (String) -> Unit,
    onApply: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Text(if (english) "Favorites" else "المفضلة", style = MaterialTheme.typography.headlineSmall)
        if (favorites.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (english) "Your saved wallpapers will appear here" else "الخلفيات اللي تحفظها هتظهر هنا")
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(favorites, key = { it }) { uri ->
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column {
                            AsyncImage(
                                model = uri,
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth().height(190.dp).clickable { onApply(uri) },
                                contentScale = ContentScale.Crop
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                IconButton(onClick = { onApply(uri) }) { Icon(Icons.Default.Wallpaper, null) }
                                IconButton(onClick = { onRemove(uri) }) { Icon(Icons.Default.FavoriteBorder, null) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleScreen(
    interval: String, onInterval: (String) -> Unit, mode: String, onMode: (String) -> Unit,
    target: String, onTarget: (String) -> Unit, enabled: Boolean, status: String, english: Boolean,
    onStart: () -> Unit, onStop: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(tr("جدولة الخلفيات", english), style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("الفاصل الزمني", english), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(interval, onInterval, Modifier.fillMaxWidth(), label = { Text(tr("المدة بالدقائق", english)) },
                    supportingText = { Text(tr("من دقيقة واحدة إلى 7 أيام. الفواصل القصيرة تحتاج إذن المنبه الدقيق.", english)) })
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("1", "2", "5", "10", "15", "30", "60").forEach { v ->
                        FilterChip(selected = interval == v, onClick = { onInterval(v) }, label = { Text(if (english) "$v min" else "$v د") })
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text(tr("طريقة اختيار الصور", english), style = MaterialTheme.typography.titleMedium)
                listOf("random" to if (english) "Random" else "عشوائي", "ordered" to if (english) "In order" else "بالترتيب").forEach { (v, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(mode == v, { onMode(v) }); Text(label) }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text(tr("تطبيق الخلفية على", english), style = MaterialTheme.typography.titleMedium)
                listOf("both" to if (english) "Home and lock screen" else "الرئيسية وشاشة القفل",
                    "home" to if (english) "Home screen only" else "الرئيسية فقط",
                    "lock" to if (english) "Lock screen only" else "القفل فقط").forEach { (v, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(target == v, { onTarget(v) }); Text(label) }
                }
            }
        }
        Button(onClick = if (enabled) onStop else onStart, modifier = Modifier.fillMaxWidth()) {
            Icon(if (enabled) Icons.Default.Pause else Icons.Default.PlayArrow, null)
            Spacer(Modifier.width(8.dp)); Text(if (enabled) tr("إيقاف الجدولة", english) else tr("تشغيل الجدولة", english))
        }
        Text(tr(status, english), color = MaterialTheme.colorScheme.primary)
        Text(tr("ملاحظة: أندرويد قد يؤخر التنفيذ في وضع توفير البطارية، حتى مع المنبه الدقيق.", english), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsScreen(
    dark: Boolean,
    onTheme: (Boolean) -> Unit,
    english: Boolean,
    onLanguage: (Boolean) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (english) "Settings" else "الإعدادات", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text(if (english) "Appearance" else "المظهر", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DarkMode, null, tint = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(10.dp))
                    Text(if (english) "Dark theme" else "الوضع الداكن", Modifier.weight(1f))
                    Switch(dark, onTheme)
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (english) "Language" else "اللغة", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !english, onClick = { onLanguage(false) }, label = { Text("العربية") })
                    FilterChip(selected = english, onClick = { onLanguage(true) }, label = { Text("English") })
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Evil Backgrounds", style = MaterialTheme.typography.titleMedium)
                Text(if (english) "Version 3.4 · Your wallpaper collection" else "الإصدار 3.4 · مكتبة خلفياتك",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
