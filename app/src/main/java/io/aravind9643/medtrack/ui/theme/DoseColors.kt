package io.aravind9643.medtrack.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.aravind9643.core.ui.theme.Accent
import io.aravind9643.core.ui.theme.CoreTheme
import io.aravind9643.core.ui.theme.LocalDarkTheme
import io.aravind9643.core.ui.theme.ThemeSettings
import io.aravind9643.core.ui.theme.colorSchemeFrom

/**
 * Colours Material has no role for. [due] and [panel] are the two states of the day: something to
 * take, and nothing to take right now. Both come from the shared scheme, so they follow the accent.
 */
@Immutable
data class DoseColors(val due: Color, val onDue: Color, val panel: Color, val onPanel: Color)

internal fun doseColors(scheme: ColorScheme, dark: Boolean) = DoseColors(
    due = scheme.tertiaryContainer,
    onDue = scheme.onTertiaryContainer,
    // A pale panel would glare at night, so dark themes use the deep tone.
    panel = if (dark) scheme.primaryContainer else scheme.primary,
    onPanel = if (dark) scheme.onPrimaryContainer else scheme.onPrimary
)

val LocalDoseColors = staticCompositionLocalOf { doseColors(colorSchemeFrom(Accent.BLUE.seed, dark = false), dark = false) }

/** The shared look, plus MedTrack's dose colours taken from it. */
@Composable
fun MedTrackTheme(settings: ThemeSettings = ThemeSettings(), content: @Composable () -> Unit) {
    CoreTheme(settings) {
        CompositionLocalProvider(LocalDoseColors provides doseColors(MaterialTheme.colorScheme, LocalDarkTheme.current), content = content)
    }
}
