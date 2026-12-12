package com.shashwat.island.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.island.core.IslandActivity
import com.shashwat.island.data.IslandSettings
import com.shashwat.island.services.NotificationHub

val DELIVERY_STAGES = listOf(
    "Order placed", "Preparing", "Packed", "Rider assigned",
    "Picked up", "Out for delivery", "Arriving soon", "Delivered"
)

/**
 * Shows only the stage the real notification reported. Stages we never saw are drawn as plain
 * dots; progress is never extrapolated. [IslandActivity.extra]["stage"] is the 0-based index.
 */
@Composable
fun DeliveryExpanded(a: IslandActivity, s: IslandSettings) {
    val accent = Color(s.accent); val accent2 = Color(s.accent2)
    val stage = a.extra["stage"]?.toIntOrNull()
    val target = if (stage == null) 0f else stage / (DELIVERY_STAGES.size - 1f)
    val p by animateFloatAsState(target, tween(900), label = "vehicle")
    val bob = infinitePulse(500, 0f, 1f)
    Text(a.title, color = Color.White, fontSize = (s.textSize + 2).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(a.subtitle, color = Color(0xFFB0B3B8), fontSize = s.textSize.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(10.dp))
    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
        val pad = 14.dp.toPx(); val y = size.height * 0.72f; val w = size.width - 2 * pad
        drawLine(Color(0x33FFFFFF), Offset(pad, y), Offset(pad + w, y), 3.dp.toPx(), StrokeCap.Round)
        if (stage != null) drawLine(accent, Offset(pad, y), Offset(pad + w * p, y), 3.dp.toPx(), StrokeCap.Round)
        for (i in DELIVERY_STAGES.indices) {
            val x = pad + w * i / (DELIVERY_STAGES.size - 1)
            val reached = stage != null && i <= stage
            drawCircle(if (reached) accent2 else Color(0x55FFFFFF), if (i == stage) 5.dp.toPx() else 3.dp.toPx(), Offset(x, y))
        }
        if (stage != null) {
            // little scooter: body, two wheels, rider box; bobs while moving
            val cx = pad + w * p; val by = y - 9.dp.toPx() - bob * 1.5.dp.toPx()
            drawRoundRect(accent, Offset(cx - 9.dp.toPx(), by - 6.dp.toPx()), androidx.compose.ui.geometry.Size(14.dp.toPx(), 8.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            drawRoundRect(accent2, Offset(cx - 13.dp.toPx(), by - 10.dp.toPx()), androidx.compose.ui.geometry.Size(8.dp.toPx(), 6.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            drawCircle(Color.White, 3.dp.toPx(), Offset(cx - 8.dp.toPx(), by + 4.dp.toPx()), style = Stroke(1.5.dp.toPx()))
            drawCircle(Color.White, 3.dp.toPx(), Offset(cx + 4.dp.toPx(), by + 4.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        }
    }
    Text(
        if (stage != null) DELIVERY_STAGES[stage] else "Waiting for a status notification",
        color = if (stage != null) accent else Color(0xFF9AA0A6), fontSize = s.textSize.sp, fontWeight = FontWeight.Medium
    )
}

@Composable
fun NotificationExpanded(a: IslandActivity, s: IslandSettings) {
    val key = a.extra["sbnKey"] ?: ""
    val canReply = NotificationHub.canReply(key)
    var replying by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val accent = Color(s.accent)
    androidx.compose.runtime.LaunchedEffect(replying) { com.shashwat.island.overlay.IslandController.setNeedsInput(replying) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { com.shashwat.island.overlay.IslandController.setNeedsInput(false) } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        a.icon?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.size(34.dp).clip(CircleShape)) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(a.title, color = Color.White, fontSize = (s.textSize + 1).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.extra["app"] ?: "", color = Color(0xFF9AA0A6), fontSize = 10.sp, maxLines = 1)
        }
        Chip(Icons.Rounded.Close, Color(0xFFFF5252)) { NotificationHub.dismiss(key, a.key) }
    }
    Text(a.subtitle, color = Color(0xFFE3E3E3), fontSize = s.textSize.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        val ctx = LocalContext.current
        Text("Open", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { NotificationHub.open(ctx, key, a.extra["pkg"]) })
        if (canReply) {
            Spacer(Modifier.width(16.dp))
            if (!replying) Text("Reply", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { replying = true })
            else {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0x22FFFFFF)).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    BasicTextField(text, { text = it }, textStyle = TextStyle(color = Color.White, fontSize = 13.sp), cursorBrush = SolidColor(accent), singleLine = true)
                }
                Chip(Icons.Rounded.Send, accent) { if (text.isNotBlank()) { NotificationHub.reply(ctx, key, text); text = ""; replying = false } }
            }
        }
    }
}

@Composable
fun CallExpanded(a: IslandActivity, s: IslandSettings) {
    val green = Color(0xFF3DDC84)
    Row(verticalAlignment = Alignment.CenterVertically) {
        RingPulse(green, 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a.title, color = Color.White, fontSize = (s.textSize + 3).sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(a.subtitle, color = Color(0xFFB0B3B8), fontSize = s.textSize.sp)
        }
    }
    Text("Answer or end the call from the phone dialer notification.", color = Color(0xFF9AA0A6), fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
}
