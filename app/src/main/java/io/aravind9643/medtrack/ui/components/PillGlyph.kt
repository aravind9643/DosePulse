package io.aravind9643.medtrack.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.feature.medicine.components.NONE
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val MedicationEntity.formOrDefault: MedicationForm
    get() = MedicationForm.entries.find { it.name == form } ?: MedicationForm.TABLET

/**
 * A picture of the medicine itself, lit from the top left. Tablets and capsules are drawn as
 * objects; the other forms sit on a disc of the same weight so a mixed list still reads as one set.
 */
@Composable
fun PillGlyph(form: MedicationForm, color: Color, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val shade = lerp(color, Color.Black, 0.28f)
    val lit = lerp(color, Color.White, 0.3f)
    val pale = lerp(color, Color.White, 0.86f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        when (form) {
            MedicationForm.CAPSULE -> Canvas(Modifier.fillMaxSize()) {
                val h = this.size.height * 0.48f
                val top = (this.size.height - h) / 2f
                val body = Size(this.size.width, h)
                val radius = CornerRadius(h / 2f)
                fun tube(light: Color, mid: Color, dark: Color) =
                    Brush.verticalGradient(0f to light, 0.45f to mid, 1f to dark, startY = top, endY = top + h)
                rotate(-45f) {
                    drawRoundRect(tube(Color.White, pale, lerp(color, Color.White, 0.6f)), Offset(0f, top), body, radius)
                    clipRect(right = center.x) { drawRoundRect(tube(lit, color, shade), Offset(0f, top), body, radius) }
                    drawRoundRect(
                        Color.White.copy(alpha = 0.55f),
                        Offset(h * 0.42f, top + h * 0.16f),
                        Size(body.width - h * 1.1f, h * 0.13f),
                        CornerRadius(h * 0.07f)
                    )
                }
            }

            MedicationForm.TABLET -> Canvas(Modifier.fillMaxSize()) {
                val r = this.size.minDimension * 0.46f
                drawCircle(shade, r, center + Offset(0f, r * 0.1f))
                drawCircle(Brush.radialGradient(listOf(lit, color), center - Offset(r * 0.4f, r * 0.5f), r * 1.5f), r)
                rotate(-45f) {
                    val half = Offset(r * 0.58f, 0f)
                    val lip = Offset(0f, r * 0.1f)
                    drawLine(lit, center - half + lip, center + half + lip, r * 0.13f, StrokeCap.Round)
                    drawLine(shade, center - half, center + half, r * 0.13f, StrokeCap.Round)
                }
            }

            else -> Box(
                Modifier.fillMaxSize().clip(CircleShape).background(Brush.linearGradient(listOf(lit, color, color))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(form.iconRes),
                    contentDescription = null,
                    tint = if (color.luminance() > 0.4f) Color(0xFF231B00) else Color.White,
                    modifier = Modifier.size(size * 0.62f)
                )
            }
        }
    }
}

/** A medicine on a tile tinted with its own colour. */
@Composable
fun PillTile(med: MedicationEntity, modifier: Modifier = Modifier, size: Dp = 52.dp) {
    Box(
        modifier
            .size(size)
            .background(pillTint(Color(med.colorArgb)), RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center
    ) { PillGlyph(med.formOrDefault, Color(med.colorArgb), Modifier.sharedPill(med.id), size = size * 0.62f) }
}

@Composable
fun pillTint(color: Color): Color = lerp(MaterialTheme.colorScheme.surfaceContainerLowest, color, 0.17f)

/**
 * One pocket of the blister pack. Press it and the dome gives, the pill pushes out through the
 * foil and a tick is drawn in its place. Pressing again puts the pill back.
 */
@Composable
fun BlisterCell(
    form: MedicationForm,
    color: Color,
    status: DoseStatus,
    label: String,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(0.45f, 900f), label = "press")
    val taken = status == DoseStatus.TAKEN
    // One linear timeline; each part of the movement takes its own slice of it.
    val pop by animateFloatAsState(
        if (taken) 1f else 0f,
        tween(if (taken) 620 else 340, easing = LinearEasing),
        label = "pop"
    )
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(size * 0.3f)
    val shine = if (scheme.surfaceContainerLowest.luminance() > 0.5f) 0.85f else 0.28f
    val foil = Brush.linearGradient(listOf(scheme.surfaceContainerHigh, scheme.surfaceContainerLow, scheme.surfaceContainerHighest))

    Box(
        modifier = modifier
            .size(size)
            .drawBehind { if (taken) drawFoilBurst(pop, scheme.primary, color) }
            .graphicsLayer {
                val recoil = sin(phase(pop, 0.2f, 0.75f) * PI.toFloat()) * 0.1f
                val s = 1f - press * 0.1f + if (taken) recoil else 0f
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(foil)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), shape)
            .toggleable(
                value = taken,
                interactionSource = interaction,
                indication = ripple(),
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = {
                    haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onToggle()
                }
            )
            .semantics {
                contentDescription = label
                stateDescription = when (status) {
                    DoseStatus.TAKEN -> "Taken"
                    DoseStatus.SKIPPED -> "Skipped"
                    DoseStatus.UPCOMING -> "Not taken"
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(size * 0.8f)
                .drawBehind {
                    drawCircle(scheme.outline.copy(alpha = 0.22f), center = center + Offset(0f, 1.5.dp.toPx()))
                    drawCircle(scheme.surfaceContainerLowest)
                },
            contentAlignment = Alignment.Center
        ) {
            if (status == DoseStatus.SKIPPED) {
                Box(Modifier.size(size * 0.28f, 3.dp).background(scheme.outline, CircleShape))
            } else {
                PillGlyph(
                    form,
                    color,
                    Modifier.graphicsLayer {
                        val out = phase(pop, 0f, 0.4f)
                        val s = 1f - press * 0.14f - out * 0.5f
                        scaleX = s
                        scaleY = s
                        rotationZ = out * 50f
                        translationY = out * out * size.toPx() * 0.5f
                        alpha = (if (enabled) 1f else 0.5f) * (1f - phase(pop, 0.2f, 0.4f))
                    },
                    size = size * 0.54f
                )
            }
            // Light on the plastic, in front of the pill; it goes flat as the dome is pressed.
            Canvas(Modifier.fillMaxSize()) {
                val inset = this.size.minDimension * 0.09f
                drawArc(
                    Color.White.copy(alpha = shine * (1f - press.coerceIn(0f, 1f)) * (1f - pop)),
                    startAngle = 195f,
                    sweepAngle = 62f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                    style = Stroke(this.size.minDimension * 0.055f, cap = StrokeCap.Round)
                )
            }
        }
        if (pop > 0f) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(scheme.primary, this.size.minDimension * 0.75f * Settle.transform(phase(pop, 0.12f, 0.55f)))
                drawTick(scheme.onPrimary, phase(pop, 0.28f, 0.8f), this.size.minDimension * 0.5f)
            }
        }
    }
}

/** A tick drawn the way a pen would, [progress] of the way along. */
fun DrawScope.drawTick(color: Color, progress: Float, extent: Float) {
    if (progress <= 0f) return
    val origin = center - Offset(extent / 2f, extent / 2f)
    val a = origin + Offset(extent * 0.16f, extent * 0.54f)
    val b = origin + Offset(extent * 0.40f, extent * 0.77f)
    val c = origin + Offset(extent * 0.86f, extent * 0.27f)
    val width = extent * 0.15f
    val first = phase(progress, 0f, 0.35f)
    val second = phase(progress, 0.35f, 1f)
    drawLine(color, a, a + (b - a) * first, width, StrokeCap.Round)
    if (second > 0f) drawLine(color, b, b + (c - b) * second, width, StrokeCap.Round)
}

private fun DrawScope.drawFoilBurst(t: Float, ring: Color, pill: Color) {
    val p = phase(t, 0.2f, 0.95f)
    if (p <= 0f || p >= 1f) return
    val eased = Settle.transform(p)
    val reach = size.minDimension * (0.45f + 0.42f * eased)
    repeat(10) { i ->
        val angle = (i / 10f) * 2f * PI.toFloat() + 0.3f
        val long = i % 2 == 0
        val direction = Offset(cos(angle), sin(angle))
        val tail = size.minDimension * (if (long) 0.11f else 0.06f) * (1f - p)
        drawLine(
            if (long) ring else pill,
            center + direction * reach,
            center + direction * (reach + tail),
            strokeWidth = size.minDimension * 0.06f * (1f - p * 0.6f),
            cap = StrokeCap.Round,
            alpha = 1f - phase(p, 0.6f, 1f)
        )
    }
}

enum class DayMark { NONE, UPCOMING, MISSED, PARTIAL, COMPLETE }

fun dayMark(taken: Int, total: Int, isFuture: Boolean, isToday: Boolean): DayMark = when {
    total == 0 -> DayMark.NONE
    taken >= total -> DayMark.COMPLETE
    isFuture -> DayMark.UPCOMING
    taken > 0 -> DayMark.PARTIAL
    isToday -> DayMark.UPCOMING
    else -> DayMark.MISSED
}

/** A day as one small pocket: solid when complete, half when partial, open when missed. */
@Composable
fun DayPip(
    mark: DayMark,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    open: Color = MaterialTheme.colorScheme.outline,
    quiet: Color = MaterialTheme.colorScheme.outlineVariant
) {
    Canvas(modifier.size(size)) {
        val stroke = (this.size.minDimension * 0.14f).coerceAtLeast(1.5.dp.toPx())
        val ring = Stroke(stroke)
        val r = (this.size.minDimension - stroke) / 2f
        when (mark) {
            DayMark.NONE -> drawCircle(quiet, stroke * 0.8f)
            DayMark.UPCOMING -> drawCircle(quiet, r, style = ring)
            DayMark.MISSED -> drawCircle(open, r, style = ring)
            DayMark.PARTIAL -> {
                drawCircle(color, r, style = ring)
                clipRect(top = center.y) { drawCircle(color, r) }
            }
            DayMark.COMPLETE -> drawCircle(color, r + stroke / 2f)
        }
    }
}
