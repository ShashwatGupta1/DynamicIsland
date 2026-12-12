package com.shashwat.island.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.island.data.IslandSettings
import com.shashwat.island.services.MediaHub
import com.shashwat.island.services.TimerEngine
import kotlinx.coroutines.delay

fun fmtTime(ms: Long, centis: Boolean = false): String {
    val t = ms.coerceAtLeast(0)
    val m = t / 60000; val sec = (t / 1000) % 60; val h = m / 60
    val base = if (h > 0) "%d:%02d:%02d".format(h, m % 60, sec) else "%02d:%02d".format(m, sec)
    return if (centis) base + ".%02d".format((t % 1000) / 10) else base
}

@Composable
fun MediaExpanded(s: IslandSettings) {
    val info by MediaHub.info.collectAsState()
    val i = info ?: return
    val accent = Color(s.accent); val accent2 = Color(s.accent2)
    val pos by produceState(i.positionMs, i) {
        value = i.positionMs
        while (i.playing) { delay(500); value = MediaHub.currentPosition() }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C1E))) {
            i.art?.let { Image(it.asImageBitmap(), null, Modifier.size(64.dp), contentScale = ContentScale.Crop) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(i.title, color = Color.White, fontSize = (s.textSize + 2).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(i.artist, color = Color(0xFFB0B3B8), fontSize = s.textSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Visualizer(accent, i.playing, bars = 4, modifier = Modifier.size(24.dp, 20.dp))
    }
    Spacer(Modifier.height(6.dp))
    Waveform(accent2, i.playing, Modifier.fillMaxWidth().height(22.dp))
    val frac = if (i.durationMs > 0) (pos.toFloat() / i.durationMs).coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0x33FFFFFF))) {
        Box(Modifier.fillMaxWidth(rememberSmooth(frac)).height(4.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(accent, accent2))))
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(fmtTime(pos), color = Color(0xFF9AA0A6), fontSize = 10.sp)
        Text(if (i.durationMs > 0) fmtTime(i.durationMs) else "", color = Color(0xFF9AA0A6), fontSize = 10.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(30.dp).clickable { MediaHub.previous() })
        Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White).clickable { MediaHub.playPause() }, contentAlignment = Alignment.Center) {
            Icon(if (i.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(28.dp))
        }
        Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(30.dp).clickable { MediaHub.next() })
    }
}

@Composable
fun TimerExpanded(s: IslandSettings) {
    val list by TimerEngine.timers.collectAsState()
    val accent = Color(s.accent)
    val now by produceState(System.currentTimeMillis()) { while (true) { value = android.os.SystemClock.elapsedRealtime(); delay(100) } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        list.take(3).forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(TimerEngine.display(t, now), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(if (t.isStopwatch) "Stopwatch" + if (t.laps.isNotEmpty()) " · Lap ${t.laps.size}: ${fmtTime(t.laps.last(), true)}" else "" else t.label,
                        color = Color(0xFF9AA0A6), fontSize = 11.sp, maxLines = 1)
                }
                Chip(if (t.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, accent) { TimerEngine.toggle(t.id) }
                if (t.isStopwatch && t.running) Chip(Icons.Rounded.Flag, accent) { TimerEngine.lap(t.id) }
                Chip(Icons.Rounded.Replay, Color(0xFF8E8E93)) { TimerEngine.reset(t.id) }
                Chip(Icons.Rounded.Close, Color(0xFFFF5252)) { TimerEngine.remove(t.id) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("+ 1 min", color = accent, fontSize = 12.sp, modifier = Modifier.clickable { TimerEngine.addTimer(60_000, "Timer") })
            Text("+ 5 min", color = accent, fontSize = 12.sp, modifier = Modifier.clickable { TimerEngine.addTimer(300_000, "Timer") })
            Text("+ Stopwatch", color = accent, fontSize = 12.sp, modifier = Modifier.clickable { TimerEngine.addStopwatch() })
        }
    }
}

@Composable
fun Chip(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    Box(Modifier.padding(start = 6.dp).size(30.dp).clip(CircleShape).background(Color(0x22FFFFFF)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
    }
}
