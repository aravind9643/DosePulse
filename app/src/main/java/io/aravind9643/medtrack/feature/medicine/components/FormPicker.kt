@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.aravind9643.medtrack.feature.medicine.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.ui.components.PillGlyph

@Composable
internal fun FormPicker(selected: MedicationForm, color: Color, onSelect: (MedicationForm) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        maxItemsInEachRow = 4,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MedicationForm.entries.forEach { form ->
            val isSelected = form == selected
            val lift by animateFloatAsState(if (isSelected) 1.14f else 1f, spring(0.45f, 500f), label = "form")
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(scheme.surfaceContainerLowest)
                    .border(2.dp, if (isSelected) scheme.primary else Color.Transparent, MaterialTheme.shapes.medium)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(form) }
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillGlyph(form, if (isSelected) color else scheme.outline, Modifier.graphicsLayer { scaleX = lift; scaleY = lift }, size = 32.dp)
                Text(form.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        // Keeps the last row's cells the same width as the others.
        Box(Modifier.weight(1f))
    }
}
