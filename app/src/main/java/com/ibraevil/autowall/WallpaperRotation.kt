package com.ibraevil.autowall

import android.app.WallpaperManager
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

object WallpaperRotation {
    fun rotate(context: Context): Boolean {
        val prefs = context.getSharedPreferences("autowall", Context.MODE_PRIVATE)
        val tree = prefs.getString("tree_uri", null) ?: return false
        return try {
            val root = DocumentFile.fromTreeUri(context, Uri.parse(tree)) ?: return false
            val images = mutableListOf<DocumentFile>()
            collect(root, images)
            if (images.isEmpty()) return false
            val selected = chooseNext(context, images) ?: return false
            val manager = WallpaperManager.getInstance(context)
            val target = prefs.getString("target", "both")
            context.contentResolver.openInputStream(selected.uri)?.use { stream ->
                when (target) {
                    "home" -> manager.setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM)
                    "lock" -> manager.setStream(stream, null, true, WallpaperManager.FLAG_LOCK)
                    else -> manager.setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM)
                }
            } ?: return false
            if (target == "both") {
                context.contentResolver.openInputStream(selected.uri)?.use { stream ->
                    manager.setStream(stream, null, true, WallpaperManager.FLAG_LOCK)
                } ?: return false
            }
            prefs.edit().putString("current_uri", selected.uri.toString()).apply()
            true
        } catch (_: Exception) { false }
    }

    fun chooseNext(context: Context, images: List<DocumentFile>): DocumentFile? {
        if (images.isEmpty()) return null
        val prefs = context.getSharedPreferences("autowall", Context.MODE_PRIVATE)
        val current = prefs.getString("current_uri", null)
        val mode = prefs.getString("mode", "random") ?: "random"
        if (mode != "random") {
            val index = images.indexOfFirst { it.uri.toString() == current }
            return images[(index + 1).mod(images.size)]
        }
        val validUris = images.map { it.uri.toString() }.toSet()
        val played = (prefs.getStringSet("random_played", emptySet()) ?: emptySet())
            .filterTo(mutableSetOf()) { it in validUris }
        if (played.size >= images.size) played.clear()
        val pool = images.filterNot { it.uri.toString() in played }
        val selected = (pool.ifEmpty { images }).random()
        played.add(selected.uri.toString())
        prefs.edit().putStringSet("random_played", played).apply()
        return selected
    }

    private fun collect(folder: DocumentFile, output: MutableList<DocumentFile>) {
        folder.listFiles().forEach { file ->
            if (file.isDirectory) collect(file, output)
            else if (file.isFile && file.type?.startsWith("image/") == true) output.add(file)
        }
    }
}
