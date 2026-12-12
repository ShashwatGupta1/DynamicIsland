package com.shashwat.island.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.shashwat.island.overlay.IslandController
import com.shashwat.island.overlay.IslandService

/**
 * Deliberately minimal: canRetrieveWindowContent=false, so it cannot read what is on screen.
 * It is used to (a) keep the island process alive and restart the overlay if the system killed
 * it, and (b) collapse the expanded pill when the user switches to another app.
 */
class IslandAccessibilityService : AccessibilityService() {
    private var lastPkg: String? = null

    override fun onServiceConnected() {
        if (!IslandService.running) runCatching { IslandService.start(this) }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = e.packageName?.toString()
            if (pkg != null && pkg != lastPkg && pkg != packageName && pkg != "com.android.systemui") {
                lastPkg = pkg
                IslandController.setExpanded(false)
            }
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean = super.onUnbind(intent)
}
