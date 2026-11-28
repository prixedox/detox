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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.math.ln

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

/** One line on a [LineChart]; [fill] shades the area under it, [dots] draws points instead of a line. */
class Series(val points: List<Point>, val color: Color, val fill: Boolean = false, val dots: Boolean = false)

/**
 * Line chart over x in 0..[maxX], y in 0..[maxY]. [logX] stretches the early part, where most change happens.
 * [marker] draws a "you" line at that x; [baseline] a dashed reference line at that y.
 */
@Composable
fun LineChart(
    series: List<Series>,
    maxX: Double,
    maxY: Double,
    xTicks: List<Pair<Double, String>>,
    modifier: Modifier = Modifier,
    logX: Boolean = false,
    marker: Double? = null,
    markerLabel: String = "you",
    baseline: Double? = null,
    yTicks: List<Pair<Double, String>> = emptyList(),
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = Muted)
    Canvas(modifier.fillMaxWidth().height(170.dp)) {
        val bottom = size.height - 18.dp.toPx()
        val left = if (yTicks.isEmpty()) 0f else 34.dp.toPx()
        val w = size.width - left
        fun fx(x: Double): Float {
            val c = x.coerceIn(0.0, maxX)
            return left + w * (if (logX) (ln(1 + c) / ln(1 + maxX)) else c / maxX).toFloat()
        }
        fun fy(y: Double) = bottom - bottom * (y / maxY).coerceIn(0.0, 1.0).toFloat()

        yTicks.forEach { (y, label) ->
            drawLine(Color.White.copy(alpha = 0.06f), Offset(left, fy(y)), Offset(size.width, fy(y)))
            val t = measurer.measure(label, labelStyle)
            drawText(t, topLeft = Offset(0f, fy(y) - t.size.height / 2))
        }
        baseline?.let {
            drawLine(Color.White.copy(alpha = 0.35f), Offset(left, fy(it)), Offset(size.width, fy(it)), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
        series.forEach { s ->
            val pts = s.points.filter { it.day <= maxX }.map { Offset(fx(it.day), fy(it.value)) }
            if (pts.isEmpty()) return@forEach
            if (s.dots) {
                pts.forEach { drawCircle(s.color, 4.dp.toPx(), it) }
                return@forEach
            }
            val line = Path().apply { moveTo(pts.first().x, pts.first().y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
            if (s.fill) {
                val area = Path().apply { addPath(line); lineTo(pts.last().x, bottom); lineTo(pts.first().x, bottom); close() }
                drawPath(area, Brush.verticalGradient(listOf(s.color.copy(alpha = 0.35f), Color.Transparent), endY = bottom))
            }
            drawPath(line, s.color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        marker?.let { m ->
            val x = fx(m)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(x, 0f), Offset(x, bottom), 1.5.dp.toPx())
            val t = measurer.measure(markerLabel, labelStyle.copy(color = Color.White))
            drawText(t, topLeft = Offset((x + 4.dp.toPx()).coerceAtMost(size.width - t.size.width), 0f))
        }
        xTicks.forEach { (x, label) ->
            val t = measurer.measure(label, labelStyle)
            drawText(t, topLeft = Offset((fx(x) - t.size.width / 2).coerceIn(left, size.width - t.size.width), bottom + 4.dp.toPx()))
        }
    }
}

/** Samples [curve] densely up to [maxX] so it looks smooth, also on a log axis. */
fun sampled(curve: Curve, maxX: Double, logX: Boolean, n: Int = 80): List<Point> = List(n + 1) { i ->
    val f = i.toDouble() / n
    val x = if (logX) exp(f * ln(1 + maxX)) - 1 else f * maxX
    Point(x, curve.at(x))
}
