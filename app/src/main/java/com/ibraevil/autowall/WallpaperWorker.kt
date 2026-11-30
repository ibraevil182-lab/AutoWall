package com.ibraevil.autowall

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class WallpaperWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("autowall", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("auto_enabled", false)) return Result.success()
        return if (WallpaperRotation.rotate(applicationContext)) Result.success() else Result.retry()
    }
}
