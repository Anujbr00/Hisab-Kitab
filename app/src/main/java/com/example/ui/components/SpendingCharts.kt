package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExpenseCategory
import com.example.data.formatCompactInr
import com.example.ui.theme.HisabTheme

@Composable
fun WeeklyTrendChart(
    weeklyTotals: List<Double>,
    animationKey: Any? = weeklyTotals,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val labels = listOf("W1", "W2", "W3", "W4")
    val maxVal = (weeklyTotals.maxOrNull() ?: 0.0).coerceAtLeast(100.0)
    val lineColor = colors.text
    val gridColor = colors.border
    val drawProgress = rememberDrawProgress(triggerKey = animationKey, durationMs = 760, delayMs = 80L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(46.dp)
                    .height(120.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatCompactInr(maxVal),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    fontSize = 10.sp
                )
                Text(
                    text = formatCompactInr(maxVal / 2.0),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    fontSize = 10.sp
                )
                Text(
                    text = "₹0",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    fontSize = 10.sp
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(120.dp)
                    .padding(horizontal = 4.dp)
            ) {
                val w = size.width
                val h = size.height
                val topPad = 8f
                val botPad = 6f
                val usableH = h - topPad - botPad

                for (i in 0..2) {
                    val y = topPad + (usableH / 2f) * i
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f
                    )
                }

                if (weeklyTotals.size < 2) return@Canvas
                val stepX = w / (weeklyTotals.size - 1)
                val points = weeklyTotals.mapIndexed { idx, value ->
                    val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                    Offset(idx * stepX, topPad + usableH * (1f - ratio))
                }

                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(points.last().x, h)
                    lineTo(points.first().x, h)
                    close()
                }

                // Sweep reveal from left to right
                clipRect(right = w * drawProgress) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.16f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                }

                // Pop dots in smoothly as sweep reaches each X coordinate
                points.forEach { pt ->
                    val threshold = if (w > 0f) pt.x / w else 0f
                    val dotScale = ((drawProgress - threshold + 0.12f) / 0.18f).coerceIn(0f, 1f)
                    if (dotScale > 0f) {
                        drawCircle(color = lineColor, radius = 6.5f * dotScale, center = pt)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 46.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEach { lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
fun CategoryDonutChart(
    items: List<Pair<ExpenseCategory, Double>>,
    total: Double,
    animationKey: Any? = items,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    if (items.isEmpty() || total <= 0.0) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No spending recorded this month",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
        }
        return
    }

    val drawProgress = rememberDrawProgress(triggerKey = animationKey, durationMs = 820, delayMs = 100L)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(175.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier
                .size(152.dp)
                .graphicsLayer {
                    val s = 0.88f + drawProgress * 0.12f
                    scaleX = s
                    scaleY = s
                    alpha = (drawProgress * 1.4f).coerceIn(0f, 1f)
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val strokeWidth = 26.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                var startAngle = -90f
                val maxSweepTotal = 360f * drawProgress
                var swept = 0f

                items.forEach { (cat, amt) ->
                    val rawSweep = ((amt / total) * 360.0).toFloat()
                    val allowedSweep = (maxSweepTotal - swept).coerceIn(0f, rawSweep)
                    if (allowedSweep > 0.5f) {
                        drawArc(
                            color = cat.color,
                            startAngle = startAngle,
                            sweepAngle = (allowedSweep - 1.5f).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += rawSweep
                    swept += rawSweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${items.size}",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text
                )
                Text(
                    text = if (items.size == 1) "cat" else "cats",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.take(6).forEachIndexed { idx, (cat, amt) ->
                val pct = ((amt / total) * 100.0).toInt()
                val rowAlpha = ((drawProgress - idx * 0.08f) / 0.35f).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.graphicsLayer {
                        alpha = rowAlpha
                        translationX = (1f - rowAlpha) * 18.dp.toPx()
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(cat.color)
                    )
                    Text(
                        text = cat.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text
                    )
                }
            }
        }
    }
}
