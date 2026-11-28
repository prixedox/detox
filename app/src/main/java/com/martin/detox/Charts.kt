package com.martin.detox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/**
 * Touch handling shared by the charts: tap or drag sideways to pick an x position, tap the same spot again to clear.
 * Only horizontal drags are taken, so the page still scrolls vertically over a chart.
 */
private fun Modifier.scrub(selected: Float?, onSelect: (Float?) -> Unit) = this
    .pointerInput(selected) {
        detectTapGestures { p -> onSelect(if (selected != null && abs(p.x - selected) < 24.dp.toPx()) null else p.x) }
    }
    .pointerInput(Unit) {
        detectHorizontalDragGestures(onDragStart = { onSelect(it.x) }) { change, _ -> onSelect(change.position.x) }
    }

/** A rounded label box at the top of the chart beside [x], flipped left when it would run off the right edge. */
private fun DrawScope.tooltip(measurer: TextMeasurer, x: Float, lines: List<Pair<String, Color>>, style: TextStyle) {
    val texts = lines.map { (s, c) -> measurer.measure(s, style.copy(color = c)) }
    val pad = 8.dp.toPx()
    val gap = 10.dp.toPx()
    val w = texts.maxOf { it.size.width } + 2 * pad
    val h = texts.sumOf { it.size.height } + 2 * pad
    val left = if (x + gap + w <= size.width) x + gap else (x - gap - w).coerceAtLeast(0f)
    val r = CornerRadius(8.dp.toPx())
    drawRoundRect(Color(0xF0111827), Offset(left, 0f), Size(w, h), r)
    drawRoundRect(Color.White.copy(alpha = 0.15f), Offset(left, 0f), Size(w, h), r, style = Stroke(1.dp.toPx()))
    var y = pad
    texts.forEach { drawText(it, topLeft = Offset(left + pad, y)); y += it.size.height }
}

/**
 * Vertical bars scaled to the largest value, with the given labels under the first, middle and last bar.
 * Touching a bar highlights it and shows [describe] for its index.
 */
@Composable
fun BarChart(
    values: List<Float>,
    brush: Brush,
    labels: Triple<String, String, String>,
    describe: (Int) -> String,
    modifier: Modifier = Modifier,
    highlightLast: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    val haptics = LocalHapticFeedback.current
    var touchX by remember(values.size) { mutableStateOf<Float?>(null) }
    var width by remember { mutableFloatStateOf(1f) }
    val selected = touchX?.let { (it / width * values.size).toInt().coerceIn(0, values.lastIndex) }
    LaunchedEffect(selected) { if (selected != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(160.dp).scrub(touchX) { touchX = it }) {
            width = size.width
            // Room above the bars for the tooltip, so it never hides the touched bar.
            val top = 40.dp.toPx()
            val chartH = size.height - top
            val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1f
            val slot = size.width / values.size
            val w = (slot * 0.68f).coerceAtLeast(2f)
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - w) / 2
                drawRoundRect(Color.White.copy(alpha = if (i == selected) 0.15f else 0.05f), Offset(x, top), Size(w, chartH), CornerRadius(w / 2))
                if (v > 0) {
                    val h = (v / max * chartH).coerceAtLeast(w)
                    val b = when {
                        i == selected -> Brush.verticalGradient(listOf(Color.White, Color.White))
                        highlightLast && i == values.lastIndex -> Brush.verticalGradient(listOf(Good, Good))
                        else -> brush
                    }
                    drawRoundRect(b, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2))
                }
            }
            selected?.let { tooltip(measurer, it * slot + slot / 2, listOf(describe(it) to Color.White), style) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(labels.first, color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(labels.second, color = Muted, style = MaterialTheme.typography.labelSmall)
            Text(labels.third, color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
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
        drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(px))
        drawArc(brush, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(px, cap = StrokeCap.Round))
    }
}

/**
 * One line on a [LineChart]; [fill] shades the area under it, [dots] draws points instead of a line.
 * [describe] turns a y value into this series' tooltip line.
 */
class Series(
    val points: List<Point>,
    val color: Color,
    val describe: (Double) -> String,
    val fill: Boolean = false,
    val dots: Boolean = false,
)

/**
 * Line chart over x in 0..[maxX], y in 0..[maxY]. [logX] stretches the early part, where most change happens.
 * [marker] draws a "you" line at that x; [baseline] a dashed reference line at that y.
 * Touch or drag across it to read exact values; [xLabel] names the touched x in the tooltip.
 */
@Composable
fun LineChart(
    series: List<Series>,
    maxX: Double,
    maxY: Double,
    xTicks: List<Pair<Double, String>>,
    xLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    logX: Boolean = false,
    marker: Double? = null,
    markerLabel: String = "you",
    baseline: Double? = null,
    yTicks: List<Pair<Double, String>> = emptyList(),
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = Muted)
    val tipStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    var touchX by remember { mutableStateOf<Float?>(null) }
    Canvas(modifier.fillMaxWidth().height(190.dp).scrub(touchX) { touchX = it }) {
        val bottom = size.height - 18.dp.toPx()
        val left = if (yTicks.isEmpty()) 0f else 34.dp.toPx()
        val w = size.width - left
        fun fx(x: Double): Float {
            val c = x.coerceIn(0.0, maxX)
            return left + w * (if (logX) (ln(1 + c) / ln(1 + maxX)) else c / maxX).toFloat()
        }
        fun dataX(px: Float): Double {
            val f = ((px - left) / w).toDouble().coerceIn(0.0, 1.0)
            return if (logX) exp(f * ln(1 + maxX)) - 1 else f * maxX
        }
        fun fy(y: Double) = bottom - bottom * (y / maxY).coerceIn(0.0, 1.0).toFloat()

        yTicks.forEach { (y, label) ->
            drawLine(Color.White.copy(alpha = 0.06f), Offset(left, fy(y)), Offset(size.width, fy(y)))
            val t = measurer.measure(label, labelStyle)
            drawText(t, topLeft = Offset(0f, (fy(y) - t.size.height / 2).coerceAtLeast(0f)))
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
            drawLine(Color.White.copy(alpha = if (touchX == null) 0.8f else 0.3f), Offset(x, 0f), Offset(x, bottom), 1.5.dp.toPx())
            if (touchX == null) {
                val t = measurer.measure(markerLabel, labelStyle.copy(color = Color.White))
                drawText(t, topLeft = Offset((x + 4.dp.toPx()).coerceAtMost(size.width - t.size.width), 0f))
            }
        }
        xTicks.forEach { (x, label) ->
            val t = measurer.measure(label, labelStyle)
            drawText(t, topLeft = Offset((fx(x) - t.size.width / 2).coerceIn(left, size.width - t.size.width), bottom + 4.dp.toPx()))
        }
        touchX?.let { tx ->
            val px = tx.coerceIn(left, size.width)
            val x = dataX(px)
            drawLine(Color.White, Offset(px, 0f), Offset(px, bottom), 1.dp.toPx())
            val lines = mutableListOf(xLabel(x) to Color.White)
            series.forEach { s ->
                if (s.dots) {
                    // Dots are single events: show the nearest one, if it is close to the finger.
                    s.points.filter { it.day <= maxX }.minByOrNull { abs(fx(it.day) - px) }
                        ?.takeIf { abs(fx(it.day) - px) < 16.dp.toPx() }
                        ?.let { p ->
                            drawCircle(Color.White, 7.dp.toPx(), Offset(fx(p.day), fy(p.value)), style = Stroke(2.dp.toPx()))
                            lines += s.describe(p.value) to s.color
                        }
                } else if (s.points.isNotEmpty()) {
                    val y = s.points.valueAt(x)
                    drawCircle(Bg, 6.dp.toPx(), Offset(px, fy(y)))
                    drawCircle(s.color, 6.dp.toPx(), Offset(px, fy(y)), style = Stroke(2.5.dp.toPx()))
                    lines += s.describe(y) to s.color
                }
            }
            tooltip(measurer, px, lines, tipStyle)
        }
    }
}

/** Samples [curve] densely up to [maxX] so it looks smooth, also on a log axis. */
fun sampled(curve: Curve, maxX: Double, logX: Boolean, n: Int = 120): List<Point> = List(n + 1) { i ->
    val f = i.toDouble() / n
    val x = if (logX) exp(f * ln(1 + maxX)) - 1 else f * maxX
    Point(x, curve.at(x))
}
