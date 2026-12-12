package com.shashwat.island.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shashwat.island.data.IslandSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Pill morph spec chosen from user settings (style + speed). */
fun <T> morphSpec(s: IslandSettings): FiniteAnimationSpec<T> {
    val k = s.animSpeed.coerceIn(0.4f, 3f)
    return when (s.animStyle) {
        "smooth" -> tween((420 / k).toInt(), easing = FastOutSlowInEasing)
        "snappy" -> spring(dampingRatio = 0.9f, stiffness = 900f * k)
        else -> spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 380f * k)
    }
}

@Composable
fun infinitePhase(periodMs: Int): Float {
    val t = rememberInfiniteTransition(label = "phase")
    val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart), label = "p")
    return v
}

@Composable
fun infinitePulse(periodMs: Int, from: Float = 0.6f, to: Float = 1f): Float {
    val t = rememberInfiniteTransition(label = "pulse")
    val v by t.animateFloat(from, to, infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pl")
    return v
}

/** Equaliser bars. [active] false freezes them low. */
@Composable
fun Visualizer(color: Color, active: Boolean, bars: Int = 5, modifier: Modifier = Modifier.size(22.dp, 18.dp), seed: Float = 0f) {
    val phase = infinitePhase(900)
    Canvas(modifier) {
        val gap = size.width / (bars * 2f)
        val bw = gap
        for (i in 0 until bars) {
            val f = if (active) 0.25f + 0.75f * ((sin((phase * 2 * PI + i * 1.3 + seed).toDouble()) + 1) / 2).toFloat() else 0.15f
            val h = size.height * f
            drawRoundRect(
                color,
                topLeft = Offset(i * 2 * gap + gap / 2, (size.height - h) / 2),
                size = Size(bw, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(bw / 2)
            )
        }
    }
}

/** Smooth waveform line, used in expanded music view. */
@Composable
fun Waveform(color: Color, active: Boolean, modifier: Modifier) {
    val phase = infinitePhase(1600)
    Canvas(modifier) {
        val path = Path()
        val amp = if (active) size.height * 0.35f else size.height * 0.04f
        val mid = size.height / 2
        var x = 0f
        path.moveTo(0f, mid)
        while (x <= size.width) {
            val env = sin(PI * x / size.width).toFloat()
            val y = mid + amp * env * sin((x / size.width * 6 * PI + phase * 2 * PI)).toFloat() *
                (0.6f + 0.4f * cos((x / size.width * 2.3f * PI - phase * 2 * PI)).toFloat())
            path.lineTo(x, y)
            x += 3f
        }
        drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Expanding ring pulse, used for mic/camera/location/charging. */
@Composable
fun RingPulse(color: Color, size: Dp, rings: Int = 2) {
    val p = infinitePhase(1500)
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2
        for (i in 0 until rings) {
            val ph = (p + i.toFloat() / rings) % 1f
            drawCircle(color.copy(alpha = (1f - ph) * 0.8f), radius = r * (0.35f + 0.65f * ph), style = Stroke(2.dp.toPx()))
        }
        drawCircle(color, radius = r * 0.28f)
    }
}

/** Animates 0..1 towards [target] with the user's morph spec; handy for progress bars. */
@Composable
fun rememberSmooth(target: Float): Float {
    val a = remember { Animatable(target) }
    LaunchedEffect(target) { a.animateTo(target, tween(350, easing = FastOutSlowInEasing)) }
    return a.value
}
