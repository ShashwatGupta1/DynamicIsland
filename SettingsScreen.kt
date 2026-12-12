package com.shashwat.island.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.island.core.EventKind
import com.shashwat.island.core.IslandActivity
import com.shashwat.island.core.IslandBus
import com.shashwat.island.core.Priority
import com.shashwat.island.data.BUILT_IN_PRESETS
import com.shashwat.island.data.IslandSettings
import com.shashwat.island.data.PresetDb
import com.shashwat.island.data.SettingsRepo
import com.shashwat.island.data.toPreset
import com.shashwat.island.data.withPreset
import com.shashwat.island.overlay.IslandService
import com.shashwat.island.services.TimerEngine
import com.shashwat.island.ui.IslandPill
import kotlinx.coroutines.launch

private val SWATCHES = listOf(0xFF3D7BFF, 0xFF8A5CFF, 0xFF00B4FF, 0xFF3DDC84, 0xFFFF5C8A, 0xFFFFC83D, 0xFFFFFFFF).map { it.toInt() }

/** Categories the user can switch off. Stored as EventKind names in DataStore. */
private val CATEGORIES = listOf(
    "Volume & brightness" to listOf(EventKind.VOLUME, EventKind.BRIGHTNESS),
    "Ringer modes" to listOf(EventKind.RINGER),
    "Connectivity" to listOf(EventKind.WIFI, EventKind.BLUETOOTH, EventKind.MOBILE_DATA, EventKind.HOTSPOT, EventKind.AIRPLANE, EventKind.NFC, EventKind.VPN, EventKind.INTERNET),
    "Battery & charging" to listOf(EventKind.BATTERY_SAVER, EventKind.CHARGING, EventKind.BATTERY_LEVEL, EventKind.BATTERY_FULL, EventKind.BATTERY_LOW, EventKind.USB),
    "Privacy indicators" to listOf(EventKind.CAMERA, EventKind.MICROPHONE, EventKind.LOCATION),
    "Audio devices" to listOf(EventKind.HEADPHONES),
    "Screen events" to listOf(EventKind.SCREENSHOT, EventKind.SCREEN_RECORD, EventKind.CLIPBOARD, EventKind.FINGERPRINT, EventKind.FACE_UNLOCK),
    "Downloads & installs" to listOf(EventKind.DOWNLOAD, EventKind.INSTALL),
    "Calls" to listOf(EventKind.CALL),
    "Music" to listOf(EventKind.MEDIA),
    "Timers" to listOf(EventKind.TIMER, EventKind.STOPWATCH),
    "Delivery tracking" to listOf(EventKind.DELIVERY),
    "Notifications" to listOf(EventKind.NOTIFICATION),
    "Flashlight" to listOf(EventKind.FLASHLIGHT)
)

@Composable
fun SettingsScreen(tick: Int, onPermissions: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by SettingsRepo.flow(c).collectAsState(initial = IslandSettings())
    val presets by PresetDb.get(c).dao().all().collectAsState(initial = emptyList())
    var preview by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var local by remember { mutableStateOf<IslandSettings?>(null) }
    val s = local ?: saved

    fun edit(f: (IslandSettings) -> IslandSettings) {
        val n = f(s); local = n
        scope.launch { SettingsRepo.save(c, n) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Dynamic Island", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)

        // ---- live preview ----
        Box(Modifier.fillMaxWidth().height((s.expandedH + 40).dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF0A0A0F)), contentAlignment = Alignment.TopCenter) {
            val demo = IslandActivity("preview", EventKind.VOLUME, "Volume", level = 0.6f, on = true, persistent = true)
            Box(Modifier.padding(top = 8.dp)) { IslandPill(s, demo, 1, preview, onToggle = { preview = !preview }, interactive = false) }
            Text(if (preview) "Tap Expand/Collapse below" else "", color = Color.Gray, fontSize = 10.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { preview = !preview }) { Text(if (preview) "Collapse preview" else "Expand preview") }
            Button(onClick = { testAnimation(c) }) { Text("Test on real island") }
        }

        Card("General") {
            Toggle("Enable Dynamic Island", s.enabled) { v ->
                edit { it.copy(enabled = v) }
                if (v) IslandService.start(c) else IslandService.stop(c)
            }
            OutlinedButton(onClick = onPermissions) { Text("Permissions") }
        }

        Card("Size & position") {
            Slide("Compact width", s.compactW.toFloat(), 80f, 260f) { v -> edit { it.copy(compactW = v.toInt()) } }
            Slide("Compact height", s.compactH.toFloat(), 24f, 60f) { v -> edit { it.copy(compactH = v.toInt()) } }
            Slide("Expanded width", s.expandedW.toFloat(), 240f, 380f) { v -> edit { it.copy(expandedW = v.toInt()) } }
            Slide("Expanded height", s.expandedH.toFloat(), 110f, 260f) { v -> edit { it.copy(expandedH = v.toInt()) } }
            Slide("Position X", s.xOffset.toFloat(), -150f, 150f) { v -> edit { it.copy(xOffset = v.toInt()) } }
            Slide("Position Y (portrait)", s.yOffset.toFloat(), 0f, 80f) { v -> edit { it.copy(yOffset = v.toInt()) } }
            Slide("Position Y (landscape)", s.landscapeYOffset.toFloat(), 0f, 80f) { v -> edit { it.copy(landscapeYOffset = v.toInt()) } }
            Slide("Top margin", s.topMargin.toFloat(), 0f, 60f) { v -> edit { it.copy(topMargin = v.toInt()) } }
            Slide("Corner radius", s.cornerRadius.toFloat(), 8f, 40f) { v -> edit { it.copy(cornerRadius = v.toInt()) } }
        }

        Card("Animation") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("spring", "smooth", "snappy").forEach { st ->
                    if (s.animStyle == st) Button(onClick = {}) { Text(st) } else OutlinedButton(onClick = { edit { it.copy(animStyle = st) } }) { Text(st) }
                }
            }
            Slide("Speed ×", s.animSpeed, 0.5f, 2.5f) { v -> edit { it.copy(animSpeed = v) } }
        }

        Card("Look") {
            Slide("Background opacity", s.bgAlpha, 0.3f, 1f) { v -> edit { it.copy(bgAlpha = v) } }
            Toggle("Glass effect", s.glass) { v -> edit { it.copy(glass = v) } }
            Toggle("Border", s.borderOn) { v -> edit { it.copy(borderOn = v) } }
            Toggle("Glow", s.glowOn) { v -> edit { it.copy(glowOn = v) } }
            Slide("Icon size", s.iconSize.toFloat(), 12f, 28f) { v -> edit { it.copy(iconSize = v.toInt()) } }
            Slide("Text size", s.textSize.toFloat(), 10f, 20f) { v -> edit { it.copy(textSize = v.toInt()) } }
            Text("Accent", color = Color(0xFFB0B3B8), fontSize = 12.sp)
            Swatches(s.accent) { col -> edit { it.copy(accent = col) } }
            Text("Secondary accent", color = Color(0xFFB0B3B8), fontSize = 12.sp)
            Swatches(s.accent2) { col -> edit { it.copy(accent2 = col) } }
        }

        Card("Presets") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BUILT_IN_PRESETS.forEach { (n, f) -> OutlinedButton(onClick = { edit { f(it) } }) { Text(n) } }
            }
            presets.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, color = Color.White, modifier = Modifier.weight(1f).clickable { edit { it.withPreset(p) } })
                    Text("Delete", color = Color(0xFFFF5252), fontSize = 12.sp, modifier = Modifier.clickable { scope.launch { PresetDb.get(c).dao().delete(p.name) } })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.text.BasicTextField(
                    presetName, { presetName = it }, singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Color(0x22FFFFFF)).padding(10.dp)
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    if (presetName.isNotBlank()) scope.launch { PresetDb.get(c).dao().put(s.toPreset(presetName.trim())); presetName = "" }
                }) { Text("Save theme") }
            }
        }

        Card("Event categories") {
            CATEGORIES.forEach { (label, kinds) ->
                val on = kinds.none { it.name in s.disabledKinds }
                Toggle(label, on) { v ->
                    edit { cur ->
                        val names = kinds.map { it.name }.toSet()
                        cur.copy(disabledKinds = if (v) cur.disabledKinds - names else cur.disabledKinds + names)
                    }
                }
            }
        }

        Card("Notifications & privacy") {
            Toggle("Show message previews", s.showNotifPreview) { v -> edit { it.copy(showNotifPreview = v) } }
            Toggle("Hide sensitive content (show app name only)", s.hideSensitive) { v -> edit { it.copy(hideSensitive = v) } }
        }

        Card("Battery") {
            Text("The island is event-driven: no polling, animations only run while something is shown. Allow battery optimisation exemption in Permissions so Android doesn't stop it.", color = Color(0xFF9AA0A6), fontSize = 12.sp)
        }

        OutlinedButton(onClick = { scope.launch { SettingsRepo.reset(c); local = IslandSettings() } }, modifier = Modifier.fillMaxWidth()) { Text("Reset to defaults") }
        Spacer(Modifier.height(30.dp))
    }
}

/** Fires a real sequence on the live island so each animation can be eyeballed. */
private fun testAnimation(c: android.content.Context) {
    IslandBus.post(IslandActivity("t1", EventKind.VOLUME, "Volume up", level = 0.6f, ttlMs = 2500))
    IslandBus.post(IslandActivity("t2", EventKind.CHARGING, "Charging", "80%", level = 0.8f, on = true, priority = Priority.HIGH, ttlMs = 3000))
    IslandBus.post(IslandActivity("t3", EventKind.NOTIFICATION, "Test", "This is a test notification", ttlMs = 4000))
    if (TimerEngine.timers.value.isEmpty()) TimerEngine.addTimer(30_000, "Test timer")
}

@Composable private fun Card(title: String, body: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF111116)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        body()
    }
}

@Composable private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f), fontSize = 14.sp)
        Switch(on, onChange)
    }
}

@Composable private fun Slide(label: String, v: Float, min: Float, max: Float, onChange: (Float) -> Unit) {
    Column {
        Text("$label: ${if (max <= 3f) "%.2f".format(v) else v.toInt().toString()}", color = Color(0xFFB0B3B8), fontSize = 12.sp)
        Slider(v, onChange, valueRange = min..max)
    }
}

@Composable private fun Swatches(selected: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SWATCHES.forEach { col ->
            Box(Modifier.size(28.dp).clip(CircleShape).background(Color(col))
                .then(if (col == selected) Modifier.background(Color.White.copy(alpha = 0.0f)) else Modifier)
                .clickable { onPick(col) }) {
                if (col == selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Color.Black).align(Alignment.Center))
            }
        }
    }
}

