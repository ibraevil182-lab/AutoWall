package com.ibraevil.autowall

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private enum class WallpaperSource { OPENVERSE, COMMONS }

private data class RemoteWallpaper(
    val title: String,
    val thumbnail: String,
    val original: String,
    val creator: String = "",
    val license: String = "",
    val pageUrl: String = ""
)

@Composable
fun OnlineWallpapersScreen(english: Boolean, onFavorite: (String) -> Unit, onApply: (String) -> Unit, onSave: (String, String) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("dark aesthetic wallpaper") }
    var results by remember { mutableStateOf<List<RemoteWallpaper>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf(WallpaperSource.OPENVERSE) }
    var favorites by remember { mutableStateOf(emptySet<String>()) }
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<RemoteWallpaper?>(null) }
    var previewLoading by remember { mutableStateOf(false) }

    suspend fun search(term: String, selected: WallpaperSource = source) {
        loading = true
        error = null
        try {
            val found = withContext(Dispatchers.IO) {
                when (selected) {
                    WallpaperSource.OPENVERSE -> try { searchOpenverse(term) } catch (_: Exception) { searchCommons(term) }
                    WallpaperSource.COMMONS -> searchCommons(term)
                }
            }
            results = found
            if (found.isEmpty()) error = if (english) "No wallpapers found. Try another search." else "ملقيناش صور للكلمة دي. جرّب بحث تاني."
        } catch (_: Exception) {
            results = emptyList()
            error = if (english) "Images could not be loaded. Check your connection and retry." else "تعذر تحميل الصور. راجع الإنترنت وحاول تاني."
        } finally { loading = false }
    }

    LaunchedEffect(Unit) { search("wallpaper", WallpaperSource.OPENVERSE) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (english) "Discover wallpapers" else "اكتشف خلفيات", style = MaterialTheme.typography.headlineSmall)
                Text(if (english) "Real images from open photo libraries" else "صور حقيقية من مكتبات صور مفتوحة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { scope.launch { search(query) } }, enabled = !loading) { Icon(Icons.Default.Refresh, contentDescription = if (english) "Refresh" else "تحديث") }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(15.dp), label = { Text(if (english) "Search wallpapers" else "ابحث عن خلفيات") },
                    trailingIcon = { IconButton(onClick = { scope.launch { search(query) } }, enabled = !loading) { Icon(Icons.Default.Search, contentDescription = if (english) "Search" else "بحث") } }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = source == WallpaperSource.OPENVERSE, onClick = { source = WallpaperSource.OPENVERSE; scope.launch { search(query, WallpaperSource.OPENVERSE) } }, label = { Text("Openverse") })
                    FilterChip(selected = source == WallpaperSource.COMMONS, onClick = { source = WallpaperSource.COMMONS; scope.launch { search(query, WallpaperSource.COMMONS) } }, label = { Text("Wikimedia") })
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        val url = "https://www.pinterest.com/search/pins/?q=" + Uri.encode(query.ifBlank { "wallpaper" })
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }) { Text("Pinterest"); Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(15.dp)) }
                }
                Text(if (english) "Choose a picture to apply it. Downloads are saved to Pictures/EvilBackgrounds." else "اختار صورة لتطبيقها. التنزيلات بتتحفظ في Pictures/EvilBackgrounds.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { message ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { scope.launch { search(query) } }) { Text(if (english) "Retry" else "إعادة") }
                }
            }
        }
        LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(results, key = { it.original }) { item ->
                Card(shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .22f)), modifier = Modifier.fillMaxWidth()) {
                    Column {
                        AsyncImage(model = item.thumbnail, contentDescription = item.title, modifier = Modifier.fillMaxWidth().height(220.dp).clickable { preview = item })
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.title.ifBlank { if (english) "Wallpaper" else "خلفية" }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                            if (item.creator.isNotBlank()) Text(item.creator, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (item.license.isNotBlank()) Text(item.license.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (favorites.contains(item.original)) favorites = favorites - item.original else { favorites = favorites + item.original; onFavorite(item.original) } }) {
                                Icon(if (favorites.contains(item.original)) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = if (english) "Favorite" else "مفضلة")
                            }
                            IconButton(onClick = { preview = item }) { Icon(Icons.Default.OpenInNew, contentDescription = if (english) "Preview wallpaper" else "معاينة الصورة") }
                            IconButton(onClick = { onSave(item.original, item.title) }) { Icon(Icons.Default.Download, contentDescription = if (english) "Add to My Wallpapers" else "إضافة إلى خلفياتي") }
                            IconButton(onClick = { downloadWallpaper(context, item) }) { Icon(Icons.Default.Download, contentDescription = if (english) "Download" else "تنزيل") }
                        }
                    }
                }
            }
        }
    }

    preview?.let { item ->
        Dialog(onDismissRequest = { if (!previewLoading) preview = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.title.ifBlank { if (english) "Wallpaper preview" else "معاينة الخلفية" }, Modifier.weight(1f), maxLines = 2)
                        IconButton(onClick = { preview = null }, enabled = !previewLoading) { Icon(Icons.Default.Close, contentDescription = if (english) "Close" else "إغلاق") }
                    }
                    AsyncImage(
                        model = item.original,
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 280.dp, max = 560.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit
                    )
                    Text(if (item.creator.isNotBlank()) item.creator else item.license, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onSave(item.original, item.title) }, modifier = Modifier.weight(1f), enabled = !previewLoading) {
                            Icon(Icons.Default.Download, null); Text(if (english) "My Wallpapers" else "حفظ")
                        }
                        Button(onClick = { onApply(item.original); preview = null }, modifier = Modifier.weight(1f), enabled = !previewLoading) {
                            Text(if (english) "Apply" else "تطبيق")
                        }
                    }
                    TextButton(onClick = { downloadWallpaper(context, item); preview = null }, modifier = Modifier.align(Alignment.CenterHorizontally), enabled = !previewLoading) {
                        Text(if (english) "Download to phone" else "تنزيل إلى الهاتف")
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(favorites: List<String>, english: Boolean, onRemove: (String) -> Unit, onApply: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Text(if (english) "Favorites" else "المفضلة", style = MaterialTheme.typography.headlineSmall)
        if (favorites.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(if (english) "Your saved wallpapers will appear here" else "الخلفيات اللي تحفظها هتظهر هنا")
        } else LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(favorites, key = { it }) { uri ->
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column {
                        AsyncImage(model = uri, contentDescription = null, modifier = Modifier.fillMaxWidth().height(190.dp).clickable { onApply(uri) })
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            IconButton(onClick = { onApply(uri) }) { Icon(Icons.Default.Favorite, null) }
                            IconButton(onClick = { onRemove(uri) }) { Icon(Icons.Default.FavoriteBorder, null) }
                        }
                    }
                }
            }
        }
    }
}

private suspend fun searchOpenverse(term: String): List<RemoteWallpaper> {
    val encoded = URLEncoder.encode(term.ifBlank { "wallpaper" }, "UTF-8")
    val endpoint = "https://api.openverse.org/v1/images/?q=" + encoded + "&page_size=30&aspect_ratio=tall"
    val json = requestJson(endpoint)
    val array = json.optJSONArray("results") ?: return emptyList()
    val output = mutableListOf<RemoteWallpaper>()
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val original = item.optString("url")
        val thumbnail = item.optString("thumbnail").ifBlank { original }
        if (original.startsWith("https://") && thumbnail.startsWith("https://")) {
            output.add(RemoteWallpaper(
                title = item.optString("title").replace(Regex("<[^>]*>"), "").ifBlank { "Wallpaper" },
                thumbnail = thumbnail, original = original, creator = item.optString("creator"),
                license = item.optString("license"), pageUrl = item.optString("foreign_landing_url")
            ))
        }
    }
    return output
}

private suspend fun searchCommons(term: String): List<RemoteWallpaper> {
    val encoded = URLEncoder.encode(term.ifBlank { "wallpaper" }, "UTF-8")
    val endpoint = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=filetype%3Abitmap%20" + encoded + "&gsrnamespace=6&gsrlimit=30&prop=imageinfo&iiprop=url&iiurlwidth=640&format=json"
    val json = requestJson(endpoint)
    val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
    val output = mutableListOf<RemoteWallpaper>()
    val keys = pages.keys()
    while (keys.hasNext()) {
        val page = pages.optJSONObject(keys.next()) ?: continue
        val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
        val original = info.optString("url")
        val thumb = info.optString("thumburl", original)
        if (original.startsWith("https://") && thumb.startsWith("https://")) output.add(RemoteWallpaper(page.optString("title").removePrefix("File:"), thumb, original, pageUrl = original))
    }
    return output
}

private fun requestJson(endpoint: String): JSONObject {
    val connection = URL(endpoint).openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.setRequestProperty("User-Agent", "EVILBackgrounds/3.3 (Android wallpaper search)")
    connection.setRequestProperty("Accept", "application/json")
    connection.connectTimeout = 10000
    connection.readTimeout = 15000
    return try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw IllegalStateException("Image provider returned HTTP " + code)
        JSONObject(body)
    } finally { connection.disconnect() }
}

private fun downloadWallpaper(context: Context, item: RemoteWallpaper) {
    try {
        val fileName = item.title.ifBlank { "wallpaper" }.replace(Regex("[^A-Za-z0-9._-]"), "_").take(70) + ".jpg"
        val request = DownloadManager.Request(Uri.parse(item.original))
            .setTitle(item.title.ifBlank { "Evil Backgrounds wallpaper" })
            .setDescription("Evil Backgrounds - " + item.license)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_PICTURES, "EvilBackgrounds/" + fileName)
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
    } catch (_: Exception) { }
}
