package com.shashwat.island.services

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.shashwat.island.core.EventKind
import com.shashwat.island.core.IslandActivity
import com.shashwat.island.core.IslandBus
import com.shashwat.island.core.Priority
import com.shashwat.island.data.IslandSettings
import com.shashwat.island.data.SettingsRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

object NotificationHub {
    @Volatile var listener: IslandNotificationListener? = null

    private fun find(key: String): StatusBarNotification? =
        runCatching { listener?.activeNotifications?.firstOrNull { it.key == key } }.getOrNull()

    private fun replyAction(sbn: StatusBarNotification?): Notification.Action? =
        sbn?.notification?.actions?.firstOrNull { a -> a.remoteInputs?.any { it.allowFreeFormInput } == true }

    fun canReply(key: String) = replyAction(find(key)) != null

    fun dismiss(key: String, activityKey: String) {
        if (key.isNotEmpty()) runCatching { listener?.cancelNotification(key) }
        IslandBus.remove(activityKey)
    }

    fun open(ctx: Context, key: String, pkg: String?) {
        val pi = find(key)?.notification?.contentIntent
        if (pi != null) runCatching { pi.send() }
        else pkg?.let { p -> ctx.packageManager.getLaunchIntentForPackage(p)?.let { IslandActions.launch(ctx, it) } }
        com.shashwat.island.overlay.IslandController.setExpanded(false)
    }

    fun reply(ctx: Context, key: String, text: String) {
        val action = replyAction(find(key)) ?: return
        val ri = action.remoteInputs.first { it.allowFreeFormInput }
        val fill = Intent()
        val b = android.os.Bundle().apply { putCharSequence(ri.resultKey, text) }
        RemoteInput.addResultsToIntent(arrayOf(ri), fill, b)
        runCatching { action.actionIntent.send(ctx, 0, fill) }
    }
}

class IslandNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile private var settings = IslandSettings()

    override fun onCreate() {
        super.onCreate()
        scope.launch { SettingsRepo.flow(this@IslandNotificationListener).collect { settings = it } }
    }

    override fun onListenerConnected() {
        NotificationHub.listener = this
        MediaHub.start(this, ComponentName(this, IslandNotificationListener::class.java))
        runCatching { activeNotifications.forEach { handle(it, initial = true) } }
    }

    override fun onListenerDisconnected() {
        NotificationHub.listener = null
        MediaHub.stop()
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn, initial = false)

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val n = sbn.notification
        when {
            n.category == Notification.CATEGORY_CALL -> {
                IslandBus.remove("call")
                IslandBus.post(IslandActivity("call_end", EventKind.CALL, "Call ended", "", ttlMs = 2200, on = false))
            }
            isScreenRecord(n) -> {
                IslandBus.remove("screenrec")
                IslandBus.post(IslandActivity("screenrec_end", EventKind.SCREEN_RECORD, "Recording stopped", "", ttlMs = 2200, on = false))
            }
            else -> {
                IslandBus.remove("prog_${sbn.key}")
                refreshPackage(sbn.packageName)
            }
        }
    }

    private fun refreshPackage(pkg: String) {
        val remaining = runCatching { activeNotifications.filter { it.packageName == pkg && !isSummary(it) } }.getOrDefault(emptyList())
        if (remaining.isEmpty()) IslandBus.remove("notif_$pkg")
    }

    private fun isSummary(s: StatusBarNotification) = s.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

    private fun isScreenRecord(n: Notification): Boolean {
        val t = (n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "").lowercase()
        return t.contains("screen record") || t.contains("recording screen") || t.contains("screen is being recorded")
    }

    private fun handle(sbn: StatusBarNotification, initial: Boolean) {
        val pkg = sbn.packageName
        if (pkg == packageName || isSummary(sbn)) return
        val n = sbn.notification
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()

        // media notifications are handled by MediaHub
        if (n.category == Notification.CATEGORY_TRANSPORT || ex.containsKey(Notification.EXTRA_MEDIA_SESSION)) return

        // Calls
        if (n.category == Notification.CATEGORY_CALL) {
            val ongoing = ex.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) || sbn.isOngoing && n.fullScreenIntent == null
            IslandBus.post(IslandActivity("call", EventKind.CALL, title.ifBlank { "Call" }, if (ongoing) "Ongoing call" else "Incoming call",
                priority = Priority.URGENT, persistent = true, on = true, icon = largeIcon(n), extra = mapOf("pkg" to pkg)))
            return
        }
        // Screen recording / screenshot (best effort: depends on the system's notification wording)
        if (isScreenRecord(n)) {
            IslandBus.post(IslandActivity("screenrec", EventKind.SCREEN_RECORD, "Recording", "Screen recording", persistent = true, priority = Priority.HIGH, on = true))
            return
        }
        if (!initial && (pkg == "com.android.systemui" || pkg.startsWith("com.motorola")) && (title + text).lowercase().contains("screenshot")) {
            IslandBus.post(IslandActivity("screenshot", EventKind.SCREENSHOT, "Screenshot captured", "", ttlMs = 2200, priority = Priority.HIGH))
            return
        }

        // Determinate progress: downloads and installs
        val max = ex.getInt(Notification.EXTRA_PROGRESS_MAX)
        val prog = ex.getInt(Notification.EXTRA_PROGRESS)
        val indeterminate = ex.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)
        if (max > 0 && !indeterminate && prog < max) {
            val install = pkg.contains("packageinstaller") || pkg == "com.android.vending"
            IslandBus.post(IslandActivity("prog_${sbn.key}", if (install) EventKind.INSTALL else EventKind.DOWNLOAD,
                title.ifBlank { appLabel(pkg) }, "${prog * 100 / max}%", progress = prog.toFloat() / max,
                persistent = true, on = true, icon = appIcon(pkg), extra = mapOf("pkg" to pkg)))
            return
        } else if (max > 0 && prog >= max && !initial) {
            IslandBus.remove("prog_${sbn.key}")
            IslandBus.post(IslandActivity("progdone_${sbn.key}", EventKind.DOWNLOAD, "Done", title, progress = 1f, ttlMs = 2200, icon = appIcon(pkg)))
            return
        }

        // Skip foreground-service "app is running" and silent notifications
        if (sbn.notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return
        val s = settings
        if (pkg in s.blockedPackages) return
        if (initial) return     // do not replay old notifications at startup

        // Delivery / ride tracking from real notification text
        if (DeliveryParser.isDeliveryApp(pkg)) {
            val stage = DeliveryParser.stage(title, text)
            IslandBus.post(IslandActivity("deliv_$pkg", EventKind.DELIVERY, "${DeliveryParser.APPS[pkg]}${if (title.isNotBlank()) " · $title" else ""}", text,
                priority = Priority.HIGH, persistent = stage != 7, ttlMs = 12000, on = true, icon = appIcon(pkg),
                extra = buildMap { put("pkg", pkg); put("sbnKey", sbn.key); stage?.let { put("stage", it.toString()) } }))
            return
        }

        // Universal notification card
        val preview = when {
            !s.showNotifPreview -> ""
            s.hideSensitive -> "New notification"
            else -> text
        }
        val count = runCatching { activeNotifications.count { it.packageName == pkg && !isSummary(it) } }.getOrDefault(1)
        val important = n.category == Notification.CATEGORY_MESSAGE || n.category == Notification.CATEGORY_EMAIL || n.category == Notification.CATEGORY_CALL
        IslandBus.post(IslandActivity("notif_$pkg", EventKind.NOTIFICATION, if (s.hideSensitive) appLabel(pkg) else title.ifBlank { appLabel(pkg) }, preview,
            priority = if (important) Priority.HIGH else Priority.NORMAL, ttlMs = 5000,
            icon = if (s.hideSensitive) appIcon(pkg) else (largeIcon(n) ?: appIcon(pkg)),
            extra = mapOf("pkg" to pkg, "app" to appLabel(pkg), "sbnKey" to sbn.key, "count" to count.toString())))
    }

    private fun appLabel(pkg: String) = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun appIcon(pkg: String): Bitmap? = runCatching { toBitmap(packageManager.getApplicationIcon(pkg)) }.getOrNull()

    private fun largeIcon(n: Notification): Bitmap? = runCatching {
        n.getLargeIcon()?.loadDrawable(this)?.let { toBitmap(it) }
    }.getOrNull()

    private fun toBitmap(d: Drawable): Bitmap {
        if (d is BitmapDrawable && d.bitmap != null) return d.bitmap
        val w = d.intrinsicWidth.coerceAtLeast(1).coerceAtMost(128)
        val h = d.intrinsicHeight.coerceAtLeast(1).coerceAtMost(128)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); d.setBounds(0, 0, w, h); d.draw(c)
        return b
    }
}
