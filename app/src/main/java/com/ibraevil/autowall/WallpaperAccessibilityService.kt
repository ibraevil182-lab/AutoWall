package com.ibraevil.autowall

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class WallpaperAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // This service does not inspect screen content.
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityButtonClicked(displayId: Int) {
        val changed = WallpaperRotation.rotate(this)
        Toast.makeText(
            this,
            if (changed) "Wallpaper changed" else "Choose a folder with images first",
            Toast.LENGTH_SHORT
        ).show()
    }
}
