package com.shashwat.island.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.island.core.EventKind
import com.shashwat.island.core.IslandActivity
import com.shashwat.island.data.IslandSettings
import com.shashwat.island.services.IslandActions
import com.shashwat.island.services.MediaHub

fun iconFor(k: EventKind, on: Boolean?): ImageVector = when (k) {
    EventKind.VOLUME -> if (on == false) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp
    EventKind.BRIGHTNESS -> Icons.Rounded.WbSunny
    EventKind.RINGER -> Icons.Rounded.NotificationsActive
    EventKind.WIFI -> if (on == false) Icons.Rounded.WifiOff else Icons.Rounded.Wifi
    EventKind.BLUETOOTH -> if (on == false) Icons.Rounded.BluetoothDisabled else Icons.Rounded.Bluetooth
    EventKind.MOBILE_DATA -> Icons.Rounded.SignalCellularAlt
    EventKind.FLASHLIGHT -> if (on == false) Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn
    EventKind.HOTSPOT -> Icons.Rounded.WifiTethering
    EventKind.AIRPLANE -> Icons.Rounded.AirplanemodeActive
    EventKind.BATTERY_SAVER -> Icons.Rounded.BatteryStd
    EventKind.CHARGING -> Icons.Rounded.BatteryChargingFull
    EventKind.BATTERY_LEVEL -> Icons.Rounded.BatteryStd
    EventKind.BATTERY_FULL -> Icons.Rounded.BatteryFull
    EventKind.BATTERY_LOW -> Icons.Rounded.BatteryAlert
    EventKind.CAMERA -> Icons.Rounded.CameraAlt
    EventKind.MICROPHONE -> Icons.Rounded.Mic
    EventKind.LOCATION -> Icons.Rounded.LocationOn
    EventKind.VPN -> Icons.Rounded.VpnKey
    EventKind.NFC -> Icons.Rounded.Nfc
    EventKind.HEADPHONES -> Icons.Rounded.Headphones
    EventKind.USB -> Icons.Rounded.Usb
    EventKind.SCREENSHOT -> Icons.Rounded.Screenshot
    EventKind.SCREEN_RECORD -> Icons.Rounded.FiberManualRecord
    EventKind.DOWNLOAD -> Icons.Rounded.Download
    EventKind.INSTALL -> Icons.Rounded.InstallMobile
    EventKind.CLIPBOARD -> Icons.Rounded.ContentPaste
    EventKind.INTERNET -> if (on == false) Icons.Rounded.CloudOff else Icons.Rounded.Cloud
    EventKind.CALL -> Icons.Rounded.Call
    EventKind.FINGERPRINT -> Icons.Rounded.Fingerprint
    EventKind.FACE_UNLOCK -> Icons.Rounded.Face
    EventKind.TIMER, EventKind.STOPWATCH -> Icons.Rounded.Timer
    EventKind.MEDIA -> Icons.Rounded.MusicNote
    EventKind.DELIVERY -> Icons.Rounded.LocalShipping
    EventKind.NOTIFICATION -> Icons.Rounded.Notifications
}

@Composable
fun CompactContent(a: IslandActivity, s: IslandSettings, count: Int) {
    val accent = Color(s.accent); val accent2 = Color(s.accent2)
    val isz = s.iconSize.dp
    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        // leading: icon or artwork or app icon
        Leading(a, s, isz)
        Spacer(Modifier.weight(1f))
        // trailing: kind-specific mini animation
        when (a.kind) {
            EventKind.MEDIA -> Visualizer(accent, a.on == true)
            EventKind.MICROPHONE, EventKind.CAMERA, EventKind.LOCATION, EventKind.SCREEN_RECORD ->
                RingPulse(if (a.kind == EventKind.SCREEN_RECORD) Color(0xFFFF4D4D) else Color(0xFF3DDC84), isz)
            EventKind.TIMER, EventKind.STOPWATCH, EventKind.CALL ->
                Text(a.subtitle, color = Color.White, fontSize = s.textSize.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            EventKind.VOLUME, EventKind.BRIGHTNESS, EventKind.BATTERY_LEVEL, EventKind.BATTERY_LOW,
            EventKind.BATTERY_FULL, EventKind.CHARGING ->
                Text("${((a.level ?: a.progress ?: 0f) * 100).toInt()}%", color = Color.White, fontSize = s.textSize.sp, fontWeight = FontWeight.SemiBold)
            EventKind.DOWNLOAD, EventKind.INSTALL ->
                ProgressRing(a.progress ?: 0f, accent2, isz)
            EventKind.NOTIFICATION -> {
                val n = a.extra["count"]?.toIntOrNull() ?: 1
                if (n > 1) Text("$n", color = accent, fontSize = s.textSize.sp, fontWeight = FontWeight.Bold)
            }
            else -> if (a.on != null) Box(Modifier.size(8.dp).clip(CircleShape).background(if (a.on) accent else Color.Gray))
        }
    }
}

@Composable
private fun Leading(a: IslandActivity, s: IslandSettings, size: androidx.compose.ui.unit.Dp) {
    val accent = Color(s.accent)
    val bmp = a.icon
    if (bmp != null) {
        Image(bmp.asImageBitmap(), null, Modifier.size(size + 4.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
    } else {
        Icon(iconFor(a.kind, a.on), null, tint = tintFor(a, accent), modifier = Modifier.size(size))
    }
}

fun tintFor(a: IslandActivity, accent: Color): Color = when (a.kind) {
    EventKind.BATTERY_LOW -> Color(0xFFFF5252)
    EventKind.BATTERY_FULL, EventKind.CHARGING -> Color(0xFF3DDC84)
    EventKind.SCREEN_RECORD -> Color(0xFFFF4D4D)
    EventKind.WIFI, EventKind.BLUETOOTH, EventKind.FLASHLIGHT, EventKind.AIRPLANE, EventKind.HOTSPOT,
    EventKind.BATTERY_SAVER, EventKind.INTERNET -> if (a.on == false) Color(0xFF8E8E93) else accent
    else -> accent
}

@Composable
fun ProgressRing(p: Float, color: Color, size: androidx.compose.ui.unit.Dp) {
    val v = rememberSmooth(p)
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val st = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawArc(color.copy(alpha = 0.25f), 0f, 360f, false, style = st)
        drawArc(color, -90f, 360f * v, false, style = st)
    }
}

@Composable
fun ExpandedContent(a: IslandActivity, s: IslandSettings, count: Int) {
    val ctx = LocalContext.current
    val accent = Color(s.accent); val accent2 = Color(s.accent2)
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
        when (a.kind) {
            EventKind.VOLUME -> LevelControl(Icons.Rounded.VolumeUp, "Volume", IslandActions.volume(ctx), s) { IslandActions.setVolume(ctx, it) }
            EventKind.BRIGHTNESS -> BrightnessControl(s)
            EventKind.MEDIA -> MediaExpanded(s)
            EventKind.TIMER, EventKind.STOPWATCH -> TimerExpanded(s)
            EventKind.DELIVERY -> DeliveryExpanded(a, s)
            EventKind.NOTIFICATION -> NotificationExpanded(a, s)
            EventKind.CALL -> CallExpanded(a, s)
            else -> ControlCenter(a, s)
        }
    }
}

@Composable
fun LevelControl(icon: ImageVector, label: String, initial: Float, s: IslandSettings, onChange: (Float) -> Unit) {
    val accent = Color(s.accent)
    var v by remember { mutableFloatStateOf(initial) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = accent, modifier = Modifier.size((s.iconSize + 6).dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = Color.White, fontSize = (s.textSize + 2).sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text("${(v * 100).toInt()}%", color = Color.White, fontSize = (s.textSize + 2).sp)
    }
    Slider(
        value = v, onValueChange = { v = it; onChange(it) },
        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = Color(0x33FFFFFF))
    )
}

@Composable
fun BrightnessControl(s: IslandSettings) {
    val ctx = LocalContext.current
    val canWrite = IslandActions.canWriteSettings(ctx)
    val auto = IslandActions.autoBrightness(ctx)
    val phase = infinitePhase(6000)
    val bright = remember { IslandActions.brightness(ctx) }   // read once, not every frame
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Canvas(Modifier.size(34.dp)) {
            val c = center; val r = size.minDimension / 5
            drawCircle(Color(0xFFFFC83D), r)
            for (i in 0 until 8) {
                val ang = Math.toRadians((i * 45 + phase * 360).toDouble())
                val r1 = r * 1.5f; val r2 = r * (1.8f + 0.4f * bright)
                drawLine(Color(0xFFFFC83D), c + androidx.compose.ui.geometry.Offset((kotlin.math.cos(ang) * r1).toFloat(), (kotlin.math.sin(ang) * r1).toFloat()),
                    c + androidx.compose.ui.geometry.Offset((kotlin.math.cos(ang) * r2).toFloat(), (kotlin.math.sin(ang) * r2).toFloat()), 2.5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(if (auto) "Brightness · Auto" else "Brightness", color = Color.White, fontSize = (s.textSize + 2).sp, fontWeight = FontWeight.SemiBold)
    }
    if (canWrite) {
        LevelControl(Icons.Rounded.WbSunny, "", IslandActions.brightness(ctx), s) { IslandActions.setBrightness(ctx, it) }
    } else {
        Text("Allow \"Modify system settings\" to adjust brightness here", color = Color(0xFF9AA0A6), fontSize = s.textSize.sp,
            modifier = Modifier.clickable { IslandActions.openWriteSettings(ctx) }.padding(top = 8.dp))
    }
}
