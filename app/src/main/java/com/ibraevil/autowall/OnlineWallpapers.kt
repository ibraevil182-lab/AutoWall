package com.ibraevil.autowall

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder

private data class RemoteWallpaper(val title: String, val thumbnail: String, val original: String)

@Composable
fun OnlineWallpapersScreen(english: Boolean, onFavorite: (String) -> Unit, onApply: (String) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("dark wallpaper") }
    var results by remember { mutableStateOf<List<RemoteWallpaper>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun search(term: String) {
        loading = true
        error = null
        try {
            results = withContext(Dispatchers.IO) { searchCommons(term) }
            if (results.isEmpty()) error = if (english) "No images found. Try another search." else "مفيش صور للبحث ده، جرّب كلمة تانية"
        } catch (_: Exception) {
            error = if (english) "Could not load images. Check your internet connection." else "تعذر تحميل الصور، راجع اتصال الإنترنت"
        } finally { loading = false }
    }
    LaunchedEffect(Unit) { search("wallpaper") }

    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (english) "Online Wallpapers" else "خلفيات أونلاين", style = MaterialTheme.typography.headlineSmall)
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val url = "https://www.pinterest.com/search/pins/?q=" + Uri.encode(query.ifBlank { "wallpaper" })
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }, modifier = Modifier.weight(1f)) { Text("Pinterest · " + if (english) "Main source" else "المصدر الأساسي") }
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.pexels.com/search/" + Uri.encode(query.ifBlank { "wallpaper" }) + "/")))
                    }) { Text(if (english) "Pexels" else "مصدر آخر") }
                }
                OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(if (english) "Search wallpapers" else "ابحث عن خلفيات") },
                    trailingIcon = { IconButton(onClick = { scope.launch { search(query) } }) { Icon(Icons.Default.Search, null) } })
                Text(if (english) "Pinterest opens its official results. Downloadable previews below come from Wikimedia Commons." else "Pinterest بيفتح نتائجه الرسمية. الصور القابلة للتحميل هنا من Wikimedia Commons.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(results, key = { it.original }) { item ->
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column {
                        AsyncImage(model = item.thumbnail, contentDescription = item.title, modifier = Modifier.fillMaxWidth().height(190.dp).clickable { onApply(item.original) })
                        Text(item.title, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), maxLines = 2, style = MaterialTheme.typography.labelSmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onFavorite(item.original) }) { Icon(Icons.Default.FavoriteBorder, null) }
                            IconButton(onClick = { downloadWallpaper(context, item) }) { Icon(Icons.Default.Download, null) }
                        }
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

private suspend fun searchCommons(term: String): List<RemoteWallpaper> {
    val encoded = URLEncoder.encode(term.ifBlank { "wallpaper" }, "UTF-8")
    val endpoint = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=filetype%3Abitmap%20" + encoded + "&gsrnamespace=6&gsrlimit=30&prop=imageinfo&iiprop=url&iiurlwidth=480&format=json"
    val connection = URL(endpoint).openConnection()
    connection.setRequestProperty("User-Agent", "EvilBackgrounds/3.2 (Android wallpaper app)")
    connection.connectTimeout = 12000
    connection.readTimeout = 15000
    val json = connection.getInputStream().bufferedReader().use { it.readText() }
    val pages = JSONObject(json).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
    val output = mutableListOf<RemoteWallpaper>()
    val keys = pages.keys()
    while (keys.hasNext()) {
        val page = pages.optJSONObject(keys.next()) ?: continue
        val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
        val original = info.optString("url")
        val thumb = info.optString("thumburl", original)
        if (original.startsWith("https://") && thumb.startsWith("https://")) output.add(RemoteWallpaper(page.optString("title"), thumb, original))
    }
    return output
}

private fun downloadWallpaper(context: Context, item: RemoteWallpaper) {
    try {
        val request = DownloadManager.Request(Uri.parse(item.original))
            .setTitle(item.title.removePrefix("File:"))
            .setDescription("Evil Backgrounds")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_PICTURES, "EvilBackgrounds/" + item.title.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_"))
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
    } catch (_: Exception) { }
}
