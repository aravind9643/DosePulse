@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.aravind9643.medtrack.feature.medicine.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.ui.components.PillGlyph
import io.aravind9643.medtrack.ui.components.pillTint

/** The medicine as it will look everywhere else, changing as you describe it. */
@Composable
internal fun PillPreview(form: MedicationForm, color: Color, name: String, strength: String, unit: String) {
    val shade by animateColorAsState(color, tween(400), label = "pill colour")
    Row(
        Modifier
            .fillMaxWidth()
            .background(pillTint(shade), MaterialTheme.shapes.extraLarge)
            .padding(20.dp)
            .clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        AnimatedContent(
            targetState = form,
            transitionSpec = {
                (scaleIn(spring(0.5f, 380f), 0.3f) + fadeIn(tween(120))).togetherWith(scaleOut(tween(160), 0.3f) + fadeOut(tween(120)))
            },
            label = "form"
        ) { PillGlyph(it, shade, size = 76.dp) }
        Column(Modifier.weight(1f)) {
            Text(name.ifBlank { "Your medicine" }, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                if (strength.isBlank()) form.label else "$strength $unit".trim(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
