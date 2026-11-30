package com.ibraevil.autowall

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.documentfile.provider.DocumentFile

object ExactWallpaperAlarm {
    private const val ACTION = "com.ibraevil.autowall.EXACT_ROTATE"
    private fun pending(context: Context): PendingIntent {
        val intent = Intent(context, WallpaperAlarmReceiver::class.java).setAction(ACTION)
        return PendingIntent.getBroadcast(context, 71, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun schedule(context: Context, minutes: Int) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val trigger = System.currentTimeMillis() + minutes * 60_000L
        if (Build.VERSION.SDK_INT >= 23) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending(context))
        else alarm.setExact(AlarmManager.RTC_WAKEUP, trigger, pending(context))
    }
    fun cancel(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(pending(context))
    }
}

class WallpaperAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("autowall", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("auto_enabled", false)) return
        val tree = prefs.getString("tree_uri", null) ?: return
        try {
            val root = DocumentFile.fromTreeUri(context, Uri.parse(tree)) ?: return
            val images = mutableListOf<DocumentFile>()
            collect(root, images)
            if (images.isEmpty()) return
            val current = prefs.getString("current_uri", null)
            val mode = prefs.getString("mode", "random")
            val selected = if (mode == "ordered") {
                val index = images.indexOfFirst { it.uri.toString() == current }
                images[(index + 1).mod(images.size)]
            } else images.filterNot { it.uri.toString() == current }.ifEmpty { images }.random()
            val manager = android.app.WallpaperManager.getInstance(context)
            val target = prefs.getString("target", "both")
            context.contentResolver.openInputStream(selected.uri)?.use { stream ->
                when (target) {
                    "home" -> manager.setStream(stream, null, true, android.app.WallpaperManager.FLAG_SYSTEM)
                    "lock" -> manager.setStream(stream, null, true, android.app.WallpaperManager.FLAG_LOCK)
                    else -> manager.setStream(stream, null, true, android.app.WallpaperManager.FLAG_SYSTEM)
                }
            }
            if (target == "both") context.contentResolver.openInputStream(selected.uri)?.use { stream ->
                manager.setStream(stream, null, true, android.app.WallpaperManager.FLAG_LOCK)
            }
            prefs.edit().putString("current_uri", selected.uri.toString()).apply()
        } catch (_: Exception) { }
        val minutes = prefs.getInt("interval_minutes", 1)
        if (minutes < 15 && prefs.getBoolean("auto_enabled", false)) {
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) ExactWallpaperAlarm.schedule(context, minutes)
        }
    }
    private fun collect(folder: DocumentFile, output: MutableList<DocumentFile>) {
        folder.listFiles().forEach { file ->
            if (file.isDirectory) collect(file, output)
            else if (file.isFile && file.type?.startsWith("image/") == true) output.add(file)
        }
    }
}
