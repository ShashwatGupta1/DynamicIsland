package com.shashwat.island.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.island.core.IslandActivity
import com.shashwat.island.data.IslandSettings
import com.shashwat.island.services.IslandActions
import com.shashwat.island.services.SystemState

/**
 * Tiles show real state read from the system (SystemState). Tapping a tile either performs the
 * action Android still allows apps to perform (flashlight, volume, brightness) or opens the
 * matching system panel/settings page. Nothing is faked.
 */
@Composable
fun ControlCenter(a: IslandActivity, s: IslandSettings) {
    val ctx = LocalContext.current
    val st by SystemState.state.collectAsState()
    val accent = Color(s.accent)
    Text(a.title, color = Color.White, fontSize = (s.textSize + 1).sp, fontWeight = FontWeight.SemiBold)
    if (a.subtitle.isNotEmpty()) Text(a.subtitle, color = Color(0xFFB0B3B8), fontSize = s.textSize.sp)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tile("Wi-Fi", Icons.Rounded.Wifi, st.wifi, accent) { IslandActions.openPanel(ctx, "wifi") }
        Tile("Bluetooth", Icons.Rounded.Bluetooth, st.bluetooth, accent) { IslandActions.openPanel(ctx, "bluetooth") }
        Tile("Mobile", Icons.Rounded.SignalCellularAlt, st.mobile, accent) { IslandActions.openPanel(ctx, "mobile") }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tile("Hotspot", Icons.Rounded.WifiTethering, st.hotspot, accent) { IslandActions.openPanel(ctx, "hotspot") }
        Tile("Torch", Icons.Rounded.FlashlightOn, st.torch, accent) { IslandActions.toggleFlashlight(ctx) }
        Tile("Airplane", Icons.Rounded.AirplanemodeActive, st.airplane, accent) { IslandActions.openPanel(ctx, "airplane") }
        Tile("Saver", Icons.Rounded.BatteryStd, st.batterySaver, accent) { IslandActions.openPanel(ctx, "battery_saver") }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Tile(label: String, icon: ImageVector, on: Boolean?, accent: Color, onClick: () -> Unit) {
    val active = on == true
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
            .background(if (active) accent.copy(alpha = 0.9f) else Color(0x22FFFFFF))
            .clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (active) Color.White else Color(0xFFB0B3B8), modifier = Modifier.size(20.dp))
        Text(label, color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
        // null = Android doesn't let apps read this state; show a neutral hint rather than a guess
        if (on == null) Text("open", color = Color(0xFF9AA0A6), fontSize = 8.sp)
    }
}
