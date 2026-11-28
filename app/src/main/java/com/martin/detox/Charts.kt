package com.martin.detox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Vertical bars scaled to the largest value, with the given labels under the first, middle and last bar. */
@Composable
fun BarChart(values: List<Float>, brush: Brush, labels: Triple<String, String, String>, modifier: Modifier = Modifier, highlightLast: Boolean = false) {
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1f
            val slot = size.width / values.size
            val w = (slot * 0.68f).coerceAtLeast(2f)
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - w) / 2
                drawRoundRect(Color.White.copy(alpha = 0.05f), Offset(x, 0f), Size(w, size.height), CornerRadius(w / 2))
                if (v > 0) {
                    val h = (v / max * size.height).coerceAtLeast(w)
                    val b = if (highlightLast && i == values.lastIndex) Brush.verticalGradient(listOf(Good, Good)) else brush
                    drawRoundRect(b, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(labels.first, color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(labels.second, color = Muted, style = MaterialTheme.typography.labelSmall)
            Text(labels.third, color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
    }
}

/** Ring that fills clockwise from the top. */
@Composable
fun Ring(progress: Float, brush: Brush, modifier: Modifier, stroke: Float = 14f) {
    Canvas(modifier) {
        val px = stroke.dp.toPx()
        val inset = px / 2
        val arcSize = Size(size.width - px, size.height - px)
        drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, Offset(inset, inset), arcSize, style = androidx.compose.ui.graphics.drawscope.Stroke(px))
        drawArc(brush, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(px, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}
