package com.ibraevil.autowall

import android.app.WallpaperManager
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Worker
import androidx.work.WorkerParameters

class WallpaperWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("autowall", Context.MODE_PRIVATE)
        val tree = prefs.getString("tree_uri", null) ?: return Result.failure()
        val root = DocumentFile.fromTreeUri(applicationContext, Uri.parse(tree)) ?: return Result.failure()
        val images = mutableListOf<DocumentFile>()
        collectImages(root, images)
        if (images.isEmpty()) return Result.failure()

        val mode = prefs.getString("mode", "random") ?: "random"
        val current = prefs.getString("current_uri", null)
        val chosen = if (mode == "random") {
            (images.filterNot { it.uri.toString() == current }.ifEmpty { images }).random()
        } else {
            val currentIndex = images.indexOfFirst { it.uri.toString() == current }
            images[(currentIndex + 1).mod(images.size)]
        }

        return try {
            val manager = WallpaperManager.getInstance(applicationContext)
            val target = prefs.getString("target", "both")
            applicationContext.contentResolver.openInputStream(chosen.uri)?.use { stream ->
                when (target) {
                    "home" -> manager.setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM)
                    "lock" -> manager.setStream(stream, null, true, WallpaperManager.FLAG_LOCK)
                    else -> manager.setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM)
                }
            } ?: return Result.retry()
            if (target == "both") {
                applicationContext.contentResolver.openInputStream(chosen.uri)?.use { lockStream ->
                    manager.setStream(lockStream, null, true, WallpaperManager.FLAG_LOCK)
                }
            }
            prefs.edit().putString("current_uri", chosen.uri.toString()).apply()
            Result.success()
        } catch (_: Exception) { Result.retry() }
    }

    private fun collectImages(folder: DocumentFile, output: MutableList<DocumentFile>) {
        folder.listFiles().forEach { file ->
            if (file.isDirectory) collectImages(file, output)
            else if (file.isFile && file.type?.startsWith("image/") == true) output.add(file)
        }
    }
}
