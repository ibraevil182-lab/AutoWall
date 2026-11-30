package com.ibraevil.autowall

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class WallpaperAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            serviceInfo = serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_ACCESSIBILITY_BUTTON
            }
            val controller = accessibilityButtonController
            if (controller.isAccessibilityButtonAvailable) {
                controller.registerAccessibilityButtonCallback(
                    object : AccessibilityButtonController.AccessibilityButtonCallback() {
                        override fun onClicked(controller: AccessibilityButtonController) {
                            changeWallpaper()
                        }
                    }
                )
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // This service does not inspect screen content.
    }

    override fun onInterrupt() = Unit

    private fun changeWallpaper() {
        val changed = WallpaperRotation.rotate(this)
        val english = getSharedPreferences("autowall", MODE_PRIVATE).getBoolean("english", false)
        Toast.makeText(
            this,
            if (changed) {
                if (english) "Wallpaper changed" else "تم تغيير الخلفية"
            } else {
                if (english) "Choose a folder with images first" else "اختار مجلد صور يحتوي على صور أولًا"
            },
            Toast.LENGTH_SHORT
        ).show()
    }
}
