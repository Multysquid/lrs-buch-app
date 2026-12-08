package de.lrs.buchapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.max

data class ChartPoint(val label: String, val value: Float, val detail: String)

/**
 * Einfaches Liniendiagramm (eine Reihe). Antippen wählt den nächsten Punkt aus und
 * zeigt dessen Wert über dem Diagramm an.
 */
@Composable
fun LineChart(points: List<ChartPoint>, emptyText: String, modifier: Modifier = Modifier) {
    ChartFrame(points, emptyText, modifier) { selected, onSelect ->
        val line = MaterialTheme.colorScheme.primary
        val grid = MaterialTheme.colorScheme.outlineVariant
        val surface = MaterialTheme.colorScheme.surface
        Canvas(
            Modifier.fillMaxWidth().height(180.dp).pointerInput(points) {
                detectTapGestures { pos ->
                    if (points.isEmpty()) return@detectTapGestures
                    val step = if (points.size > 1) size.width / (points.size - 1f) else 0f
                    val i = if (step == 0f) 0 else ((pos.x / step) + 0.5f).toInt().coerceIn(0, points.lastIndex)
                    onSelect(i)
                }
            },
        ) {
            val maxV = max(points.maxOf { it.value }, 1f) * 1.15f
            val top = 8.dp.toPx()
            val h = size.height - top
            fun x(i: Int) = if (points.size == 1) size.width / 2 else i * size.width / (points.size - 1)
            fun y(v: Float) = top + h - (v / maxV) * h
            // dezente Hilfslinien
            for (k in 0..3) {
                val gy = top + h * k / 3f
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
            }
            if (points.size > 1) {
                val path = Path().apply {
                    moveTo(x(0), y(points[0].value))
                    for (i in 1..points.lastIndex) lineTo(x(i), y(points[i].value))
                }
                drawPath(path, line, style = Stroke(width = 2.dp.toPx()))
            }
            points.forEachIndexed { i, p ->
                val r = if (i == selected) 6.dp.toPx() else 4.dp.toPx()
                drawCircle(surface, r + 2.dp.toPx(), Offset(x(i), y(p.value)))
                drawCircle(line, r, Offset(x(i), y(p.value)))
            }
            selected?.let { drawLine(grid, Offset(x(it), top), Offset(x(it), size.height), strokeWidth = 2f) }
        }
    }
}

/** Säulendiagramm mit optionaler Ziellinie. */
@Composable
fun BarChart(points: List<ChartPoint>, goal: Float?, emptyText: String, modifier: Modifier = Modifier) {
    ChartFrame(points, emptyText, modifier) { selected, onSelect ->
        val bar = MaterialTheme.colorScheme.primary
        val barSelected = MaterialTheme.colorScheme.tertiary
        val grid = MaterialTheme.colorScheme.outline
        Canvas(
            Modifier.fillMaxWidth().height(180.dp).pointerInput(points) {
                detectTapGestures { pos ->
                    val slot = size.width / points.size.toFloat()
                    onSelect((pos.x / slot).toInt().coerceIn(0, points.lastIndex))
                }
            },
        ) {
            val maxV = max(max(points.maxOf { it.value }, goal ?: 0f), 1f) * 1.1f
            val slot = size.width / points.size
            val gap = 2.dp.toPx()
            val barW = (slot * 0.7f).coerceAtLeast(2f)
            points.forEachIndexed { i, p ->
                if (p.value <= 0f) return@forEachIndexed
                val bh = p.value / maxV * size.height
                val left = i * slot + (slot - barW) / 2 + gap / 2
                drawRoundRect(
                    color = if (i == selected) barSelected else bar,
                    topLeft = Offset(left, size.height - bh),
                    size = Size(barW - gap, bh),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
            goal?.let {
                val gy = size.height - it / maxV * size.height
                drawLine(
                    grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                )
            }
        }
    }
}

@Composable
private fun ChartFrame(
    points: List<ChartPoint>,
    emptyText: String,
    modifier: Modifier,
    chart: @Composable (selected: Int?, onSelect: (Int) -> Unit) -> Unit,
) {
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    Column(modifier) {
        if (points.isEmpty() || points.all { it.value == 0f }) {
            Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        val shown = selected?.let { points.getOrNull(it) } ?: points.last()
        Text(
            if (selected == null) "Zuletzt: ${shown.detail}" else shown.detail,
            style = MaterialTheme.typography.labelLarge,
        )
        chart(selected) { i -> selected = if (selected == i) null else i }
        Text(
            "${points.first().label} – ${points.last().label} · zum Ansehen auf einen Punkt tippen",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

