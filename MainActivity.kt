package com.shashwat.island

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.shashwat.island.overlay.IslandService
import com.shashwat.island.services.IslandAccessibilityService
import com.shashwat.island.services.IslandNotificationListener
import com.shashwat.island.ui.settings.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF3D7BFF), background = Color.Black, surface = Color(0xFF0B0B0F))) {
                Box(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) { Root() }
            }
        }
    }
}

enum class Perm(val title: String, val why: String, val required: Boolean) {
    OVERLAY("Display over other apps", "Draws the island on top of every app", true),
    NOTIFICATION_ACCESS("Notification access", "Reads notifications and media sessions for the island", true),
    ACCESSIBILITY("Accessibility service", "Keeps the island alive and collapses it when you switch apps. It cannot read your screen", false),
    POST_NOTIFICATIONS("Post notifications", "Shows the small 'island is running' notification Android requires", true),
    BATTERY("Ignore battery optimisation", "Stops the system from killing the island in the background", false),
    WRITE_SETTINGS("Modify system settings", "Lets the brightness slider change brightness", false),
    BLUETOOTH("Nearby devices (Bluetooth)", "Detects Bluetooth headphones and Bluetooth on/off", false),
    MICROPHONE("Microphone", "Optional. Not used yet; reserved for a real audio-reactive visualizer", false)
}

fun isGranted(c: Context, p: Perm): Boolean = when (p) {
    Perm.OVERLAY -> Settings.canDrawOverlays(c)
    Perm.NOTIFICATION_ACCESS -> NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)
    Perm.ACCESSIBILITY -> {
        val me = ComponentName(c, IslandAccessibilityService::class.java).flattenToString()
        Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.split(':')?.any { it.equals(me, true) } == true
    }
    Perm.POST_NOTIFICATIONS -> ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == 0
    Perm.BATTERY -> c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
    Perm.WRITE_SETTINGS -> Settings.System.canWrite(c)
    Perm.BLUETOOTH -> ContextCompat.checkSelfPermission(c, Manifest.permission.BLUETOOTH_CONNECT) == 0
    Perm.MICROPHONE -> ContextCompat.checkSelfPermission(c, Manifest.permission.RECORD_AUDIO) == 0
}

@Composable
fun Root() {
    val c = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val requiredDone = tick >= 0 && Perm.entries.filter { it.required }.all { isGranted(c, it) }
    var skipped by remember { mutableStateOf(false) }
    var showPerms by remember { mutableStateOf(false) }
    if (showPerms || (!requiredDone && !skipped)) Onboarding(tick) { skipped = true; showPerms = false }
    else SettingsScreen(tick, onPermissions = { showPerms = true })
    // Start the overlay as soon as it can run.
    androidx.compose.runtime.LaunchedEffect(tick) {
        if (Settings.canDrawOverlays(c) && !IslandService.running) runCatching { IslandService.start(c) }
    }
}

@Composable
fun Onboarding(tick: Int, onContinue: () -> Unit) {
    val c = LocalContext.current
    val askRuntime = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Dynamic Island", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Grant these so everything works. Tap a row to open its screen, then come back.", color = Color(0xFFB0B3B8), modifier = Modifier.padding(vertical = 8.dp))
        Perm.entries.forEach { p ->
            val ok = tick >= 0 && isGranted(c, p)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF111116)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.title + if (p.required) "" else "  (optional)", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(p.why, color = Color(0xFF9AA0A6), fontSize = 12.sp)
                }
                if (ok) Text("✓ On", color = Color(0xFF3DDC84), fontWeight = FontWeight.Bold)
                else Button(onClick = { grant(c, p) { askRuntime.launch(it) } }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3D7BFF))) { Text("Allow") }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("Continue to settings") }
        Text("Some Android versions grey out Accessibility and Notification access for sideloaded apps. If so: App info ▸ ⋮ ▸ Allow restricted settings, then try again.",
            color = Color(0xFF9AA0A6), fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

fun grant(c: Context, p: Perm, runtime: (String) -> Unit) {
    val pkg = Uri.parse("package:${c.packageName}")
    fun go(i: Intent) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); runCatching { c.startActivity(i) } }
    when (p) {
        Perm.OVERLAY -> go(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg))
        Perm.NOTIFICATION_ACCESS -> go(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        Perm.ACCESSIBILITY -> go(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        Perm.POST_NOTIFICATIONS -> runtime(Manifest.permission.POST_NOTIFICATIONS)
        Perm.BATTERY -> go(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
        Perm.WRITE_SETTINGS -> go(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkg))
        Perm.BLUETOOTH -> runtime(Manifest.permission.BLUETOOTH_CONNECT)
        Perm.MICROPHONE -> runtime(Manifest.permission.RECORD_AUDIO)
    }
}
