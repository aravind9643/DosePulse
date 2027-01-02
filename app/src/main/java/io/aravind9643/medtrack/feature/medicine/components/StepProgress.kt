@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.aravind9643.medtrack.feature.medicine.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.aravind9643.medtrack.feature.medicine.EditorStep
import io.aravind9643.medtrack.ui.components.Settle

/** One bar per step; the current one fills as you arrive. */
@Composable
internal fun StepProgress(step: EditorStep) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val track = MaterialTheme.colorScheme.surfaceContainerHighest
        val done = MaterialTheme.colorScheme.primary
        EditorStep.entries.forEach { s ->
            val fill by animateFloatAsState(if (s <= step) 1f else 0f, tween(450, easing = Settle), label = "progress")
            Canvas(Modifier.weight(1f).height(6.dp)) {
                val round = CornerRadius(size.height / 2f)
                drawRoundRect(track, cornerRadius = round)
                if (fill > 0f) drawRoundRect(done, size = Size(size.width * fill, size.height), cornerRadius = round)
            }
        }
    }
}
