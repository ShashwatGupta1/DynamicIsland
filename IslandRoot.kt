package com.shashwat.island.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shashwat.island.core.IslandBus
import com.shashwat.island.data.IslandSettings
import com.shashwat.island.data.SettingsRepo
import com.shashwat.island.overlay.IslandController
import kotlin.math.abs

/** Root composable hosted in the overlay window. */
@Composable
fun IslandRoot() {
    val ctx = LocalContext.current
    val settings by SettingsRepo.flow(ctx).collectAsState(initial = IslandSettings())
    val items by IslandBus.activities.collectAsState()
    val expanded by IslandController.expanded.collectAsState()
    val selected by IslandController.selected.collectAsState()
    IslandPill(settings, items.getOrNull(selected.coerceIn(0, (items.size - 1).coerceAtLeast(0))), items.size, expanded,
        onToggle = { IslandController.toggle() },
        onSwipe = { dir ->
            if (items.isNotEmpty()) IslandController.select((selected + dir).mod(items.size))
        },
        onLongPress = { items.getOrNull(selected)?.let { openSource(ctx, it) } },
        interactive = true)
    // Collapse automatically when nothing is left to show.
    LaunchedEffect(items.isEmpty()) { if (items.isEmpty()) IslandController.setExpanded(false) }
}

/**
 * The pill itself. Also used by the settings preview (interactive = false, fixed [expanded]).
 * Idle state (no activity) is a tiny pill so the island never gets in the way.
 */
@Composable
fun IslandPill(
    s: IslandSettings,
    activity: com.shashwat.island.core.IslandActivity?,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit = {},
    onSwipe: (Int) -> Unit = {},
    onLongPress: () -> Unit = {},
    interactive: Boolean = true
) {
    val idle = activity == null
    val tw = when { idle -> 0 ; expanded -> s.expandedW ; else -> s.compactW }
    val th = when { idle -> 0 ; expanded -> s.expandedH ; else -> s.compactH }
    val w by animateDpAsState(tw.dp, morphSpec(s), label = "w")
    val h by animateDpAsState(th.dp, morphSpec(s), label = "h")
    val radius by animateDpAsState(if (expanded) (s.cornerRadius + 4).dp else (s.cornerRadius.coerceAtMost(s.compactH / 2 + 6)).dp, morphSpec(s), label = "r")
    val glow by animateFloatAsState(if (s.glowOn && activity != null) 1f else 0f, label = "glow")
    val bg = Color(s.bgColor).copy(alpha = if (s.glass) (s.bgAlpha * 0.78f) else s.bgAlpha)
    val accent = Color(s.accent); val accent2 = Color(s.accent2)
    val onSwipeNow by rememberUpdatedState(onSwipe)
    val onToggleNow by rememberUpdatedState(onToggle)
    val onLongNow by rememberUpdatedState(onLongPress)

    Box(Modifier.fillMaxSize().padding(top = 0.dp), contentAlignment = Alignment.TopCenter) {
        if (w.value > 1f && h.value > 1f) {
            val shape = RoundedCornerShape(radius)
            var m = Modifier.size(w, h)
                .shadow(if (s.glowOn) (10 * glow).dp else 0.dp, shape, ambientColor = accent, spotColor = accent2)
                .clip(shape)
                .background(bg)
            if (s.glass) m = m.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent)))
            if (s.borderOn) m = m.border(1.dp, Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), accent2.copy(alpha = 0.25f))), shape)
            if (interactive) m = m
                .pointerInput(Unit) { detectTapGestures(onTap = { onToggleNow() }, onLongPress = { onLongNow() }) }
                .pointerInput(Unit) {
                    var dx = 0f; var dy = 0f
                    detectDragGestures(
                        onDragStart = { dx = 0f; dy = 0f },
                        onDrag = { _, d -> dx += d.x; dy += d.y },
                        onDragEnd = {
                            when {
                                abs(dx) > abs(dy) && abs(dx) > 40f -> onSwipeNow(if (dx < 0) 1 else -1)
                                dy < -40f -> IslandController.setExpanded(false)
                                dy > 40f -> IslandController.setExpanded(true)
                            }
                        }
                    )
                }
            Box(m) {
                if (activity != null) {
                    AnimatedContent(
                        targetState = activity.key to expanded,
                        transitionSpec = { fadeIn(androidx.compose.animation.core.tween(220)) togetherWith fadeOut(androidx.compose.animation.core.tween(120)) },
                        label = "content"
                    ) { (_, exp) ->
                        if (exp) ExpandedContent(activity, s, count) else CompactContent(activity, s, count)
                    }
                }
            }
        }
    }
}

internal fun openSource(ctx: Context, a: com.shashwat.island.core.IslandActivity) {
    val pkg = a.extra["pkg"] ?: return
    ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
        it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(it)
    }
}
