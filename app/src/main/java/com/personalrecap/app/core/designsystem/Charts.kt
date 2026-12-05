package com.personalrecap.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personalrecap.app.R
import kotlin.math.pow

/**
 * Lightweight Canvas bar chart. A null value means "no data" and is drawn as a thin dashed
 * marker; a real zero is drawn as a tiny bar. Tap a bar to read its value.
 */
@Composable
fun BarChart(
    values: List<Long?>,
    labels: List<String>,
    formatValue: (Long) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    labelStride: Int = 1,
) {
    var selected by remember(values) { mutableStateOf<Int?>(null) }
    val bar = MaterialTheme.colorScheme.primary
    val highlight = MaterialTheme.colorScheme.tertiary
    val unknown = MaterialTheme.colorScheme.outline
    val max = remember(values) { (values.filterNotNull().maxOrNull() ?: 0L).coerceAtLeast(1L) }
    val unavailable = stringResource(R.string.unavailable)
    val hint = stringResource(R.string.chart_tap_hint)

    Column(modifier) {
        val sel = selected
        Text(
            text = if (sel != null && sel in values.indices) "${labels.getOrElse(sel) { "" }}: ${values[sel]?.let(formatValue) ?: unavailable}" else hint,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Canvas(
            Modifier.fillMaxWidth().height(height).pointerInput(values) {
                detectTapGestures { o ->
                    val n = values.size
                    if (n > 0) {
                        val i = (o.x / (size.width / n)).toInt().coerceIn(0, n - 1)
                        selected = if (selected == i) null else i
                    }
                }
            }
        ) {
            val n = values.size
            if (n == 0) return@Canvas
            val slot = size.width / n
            val barW = slot * 0.62f
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - barW) / 2
                if (v == null) {
                    drawRect(unknown.copy(alpha = 0.45f), Offset(x, size.height - 3f), Size(barW, 3f))
                } else {
                    val h = maxOf(v.toFloat() / max * size.height, if (v > 0) 5f else 2f)
                    drawRoundRect(
                        color = if (i == selected) highlight else bar,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 3),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (i % labelStride == 0) {
                        Text(
                            l,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(unbounded = true),
                        )
                    }
                }
            }
        }
    }
}

/** 7 (weekday) x 24 (hour) heatmap; every cell is tappable. */
@Composable
fun HeatmapGrid(
    matrix: List<List<Long>>,
    rowLabels: List<String>,
    selected: Pair<Int, Int>?,
    onSelect: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val max = remember(matrix) { (matrix.maxOfOrNull { r -> r.maxOrNull() ?: 0L } ?: 0L).coerceAtLeast(1L) }
    val hot = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val ring = MaterialTheme.colorScheme.onSurface
    val cellH = 26.dp
    val gap = 2.dp
    val labelW = 36.dp
    val rows = rowLabels.size

    Column(modifier) {
        Row {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                rowLabels.forEach {
                    Box(Modifier.height(cellH).width(labelW), contentAlignment = Alignment.CenterStart) {
                        Text(it, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
            Canvas(
                Modifier.weight(1f).height(cellH * rows + gap * (rows - 1)).pointerInput(matrix) {
                    detectTapGestures { o ->
                        val col = (o.x / (size.width / 24f)).toInt().coerceIn(0, 23)
                        val row = (o.y / (cellH.toPx() + gap.toPx())).toInt().coerceIn(0, rows - 1)
                        onSelect(row, col)
                    }
                }
            ) {
                val g = gap.toPx()
                val ch = cellH.toPx()
                val cw = (size.width - g * 23) / 24f
                val corner = CornerRadius(4.dp.toPx())
                for (r in 0 until rows) for (c in 0 until 24) {
                    val v = matrix[r][c]
                    val color = if (v <= 0L) empty.copy(alpha = 0.5f)
                    else hot.copy(alpha = (0.15f + 0.85f * (v.toFloat() / max).pow(0.6f)).coerceIn(0f, 1f))
                    val topLeft = Offset(c * (cw + g), r * (ch + g))
                    drawRoundRect(color, topLeft, Size(cw, ch), corner)
                    if (selected?.first == r && selected.second == c) {
                        drawRoundRect(ring, topLeft, Size(cw, ch), corner, style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding0(labelW), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "06", "12", "18", "24").forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

private fun Modifier.padding0(start: Dp): Modifier = this.then(Modifier.padding(start = start))

@Composable
fun ShareBar(label: String, value: String, fraction: Float, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.labelLarge)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}
