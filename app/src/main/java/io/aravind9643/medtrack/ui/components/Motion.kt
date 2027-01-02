package io.aravind9643.medtrack.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/*
 * Every delay here is part of an animation spec rather than a coroutine delay, so Android's
 * "Remove animations" setting turns all of it off at once.
 */

/** Leaves fast and settles softly. */
val Settle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** The part of a 0..1 timeline between [from] and [to], itself as 0..1. */
fun phase(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** Rises into place once, in [order], the first time it is shown. Scrolling back doesn't replay it. */
fun Modifier.arrive(order: Int): Modifier = composed {
    if (LocalReduceMotion.current) return@composed Modifier
    val progress = rememberGrowth(1f, delayMillis = 35 * order.coerceAtMost(8), durationMillis = 420)
    graphicsLayer {
        alpha = phase(progress.value, 0f, 0.7f)
        translationY = (1f - progress.value) * 28.dp.toPx()
    }
}

/** Grows from zero the first time, then follows [target]. */
@Composable
fun rememberGrowth(target: Float, delayMillis: Int = 0, durationMillis: Int = 750): State<Float> {
    var seen by rememberSaveable { mutableStateOf(false) }
    val value = remember { Animatable(if (seen) target else 0f) }
    LaunchedEffect(target) {
        val first = !seen
        seen = true
        value.animateTo(target, tween(durationMillis, if (first) delayMillis else 0, Settle))
    }
    return value.asState()
}

/** A panel that floods with its new colour from the bottom edge, like something poured in. */
@Composable
fun FloodPanel(
    color: Color,
    contentColor: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    var settled by remember { mutableStateOf(color) }
    val flood = remember(color) { Animatable(if (color == settled) 1f else 0f) }
    LaunchedEffect(color) {
        flood.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        settled = color
    }
    val ink by animateColorAsState(contentColor, tween(350, 120), label = "ink")
    Box(
        modifier.clip(shape).drawBehind {
            drawRect(settled)
            if (color != settled) {
                drawCircle(color, hypot(size.width, size.height) * flood.value, Offset(size.width * 0.82f, size.height))
            }
        }
    ) { CompositionLocalProvider(LocalContentColor provides ink) { content() } }
}

/** Progress of a one-off celebration: runs each time [done] turns true, never for a day that was already complete. */
@Composable
fun rememberCelebration(done: Boolean): State<Float> {
    var before by remember { mutableStateOf(done) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(done) {
        val finished = done && !before
        before = done
        if (finished) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1700, easing = LinearEasing))
        } else if (!done) {
            progress.snapTo(1f)
        }
    }
    return progress.asState()
}

private class Scrap(val angle: Float, val speed: Float, val spin: Float, val color: Int, val long: Boolean)

private val Scraps = Random(7).let { random ->
    List(34) {
        Scrap(
            angle = (-PI * (0.15 + 0.7 * random.nextFloat())).toFloat(),
            speed = 0.55f + random.nextFloat() * 0.75f,
            spin = (random.nextFloat() - 0.5f) * 900f,
            color = it,
            long = it % 2 == 0
        )
    }
}

/** Little tablets and capsules thrown up from the bottom of the panel. */
fun DrawScope.drawPillBurst(t: Float, colors: List<Color>) {
    if (t <= 0f || t >= 1f) return
    val reach = hypot(size.width, size.height)
    val origin = Offset(size.width * 0.5f, size.height * 1.02f)
    val unit = 9.dp.toPx()
    Scraps.forEach { scrap ->
        val at = origin + Offset(
            cos(scrap.angle) * scrap.speed * reach * t,
            sin(scrap.angle) * scrap.speed * reach * t * 1.5f + reach * 1.35f * t * t
        )
        val body = Size(if (scrap.long) unit * 1.9f else unit, unit)
        rotate(scrap.spin * t, at) {
            drawRoundRect(
                colors[scrap.color % colors.size],
                Offset(at.x - body.width / 2f, at.y - body.height / 2f),
                body,
                CornerRadius(unit / 2f),
                alpha = 1f - phase(t, 0.75f, 1f)
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalScreenScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** The same medicine on two screens: its pill travels between them instead of cutting. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPill(medicationId: Long): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val screen = LocalScreenScope.current ?: return this
    return with(shared) { this@sharedPill.sharedElement(rememberSharedContentState("pill_$medicationId"), screen) }
}
