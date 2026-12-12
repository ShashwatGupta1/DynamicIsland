package com.shashwat.island.core

import android.graphics.Bitmap

/** Higher number = shown first when several activities compete for the pill. */
enum class Priority(val weight: Int) { LOW(0), NORMAL(1), HIGH(2), URGENT(3) }

enum class EventKind {
    VOLUME, BRIGHTNESS, RINGER, WIFI, BLUETOOTH, MOBILE_DATA, FLASHLIGHT, HOTSPOT, AIRPLANE,
    BATTERY_SAVER, CHARGING, BATTERY_LEVEL, BATTERY_FULL, BATTERY_LOW, CAMERA, MICROPHONE,
    LOCATION, VPN, NFC, HEADPHONES, USB, SCREENSHOT, SCREEN_RECORD, DOWNLOAD, INSTALL,
    CLIPBOARD, INTERNET, CALL, FINGERPRINT, FACE_UNLOCK, TIMER, STOPWATCH, MEDIA,
    DELIVERY, NOTIFICATION
}

/** One thing the island can show. [key] identifies it so updates replace instead of stacking. */
data class IslandActivity(
    val key: String,
    val kind: EventKind,
    val title: String,
    val subtitle: String = "",
    val progress: Float? = null,          // 0..1, null = none
    val level: Float? = null,             // slider value 0..1 for volume/brightness
    val on: Boolean? = null,              // on/off state for toggles
    val priority: Priority = Priority.NORMAL,
    val persistent: Boolean = false,      // stays until removed (media, timer, call, delivery)
    val ttlMs: Long = 2500,               // auto-dismiss for transient events
    val icon: Bitmap? = null,
    val extra: Map<String, String> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis()
)
