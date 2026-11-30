package com.ibraevil.autowall

import android.app.WallpaperManager
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class WallpaperWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("autowall", Context.MODE_PRIVATE)
        val tree = prefs.getString("tree_uri", null) ?: return Result.failure()
        val root = DocumentFile.fromTreeUri(applicationContext, Uri.parse(tree)) ?: return Result.failure()
        val images = mutableListOf<DocumentFile>()
        collectImages(root, images)
        if (images.isEmpty()) return Result.failure()

        val mode = prefs.getString("mode", "random") ?: "random"
        val chosen = if (mode == "random") {
            images.random()
        } else {
            val index = prefs.getInt("next_index", 0).mod(images.size)
            prefs.edit().putInt("next_index", (index + 1) % images.size).apply()
            images[index]
        }

        return try {
            val manager = WallpaperManager.getInstance(applicationContext)
            applicationContext.contentResolver.openInputStream(chosen.uri)?.use { stream ->
                when (prefs.getString("target", "both")) {
                    "home" -> manager.setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM)
                    "lock" -> manager.setStream(stream, null, true, WallpaperManager.FLAG_LOCK)
                    else -> {
                        manager.setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM)
                        applicationContext.contentResolver.openInputStream(chosen.uri)?.use { lockStream ->
                            manager.setStream(lockStream, null, true, WallpaperManager.FLAG_LOCK)
                        }
                    }
                }
            } ?: return Result.retry()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun collectImages(folder: DocumentFile, output: MutableList<DocumentFile>) {
        folder.listFiles().forEach { file ->
            if (file.isDirectory) collectImages(file, output)
            else if (file.isFile && file.type?.startsWith("image/") == true) output.add(file)
        }
    }
}
