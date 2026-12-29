package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ExpenseCategory
import com.example.data.formatCompactInr
import com.example.data.formatInr
import com.example.ui.theme.HisabTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun CategoryIconBadge(
    category: ExpenseCategory,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bgAlpha = if (highlighted) 0.28f else 0.16f
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(category.color.copy(alpha = bgAlpha)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = category.icon,
            contentDescription = null,
            tint = category.color,
            modifier = Modifier.size(iconSize)
        )
    }
}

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
                    .width(34.dp)
                    .height(120.dp)
                    .padding(end = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = formatCompactInr(maxVal),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Text(
                    text = formatCompactInr(maxVal / 2.0),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Text(
                    text = "${com.example.ui.theme.LocalAppCurrency.current.symbol}0",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(120.dp)
                    .padding(end = 2.dp)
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
                .padding(start = 34.dp, end = 2.dp),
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
    hideAmounts: Boolean = false,
    selectedCategoryId: String? = null,
    onSelectCategory: ((String?) -> Unit)? = null,
    maxLegendItems: Int = 5,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val chartCd = stringResource(R.string.cd_expense_breakdown_chart)

    if (items.isEmpty() || total <= 0.0) {
        val ringColor = colors.borderStrong
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(86.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    drawArc(
                        color = ringColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(
                            width = 8.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f)
                        )
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.PieChartOutline,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.chart_empty_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.chart_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }
        return
    }

    // Support both controlled and self-managed slice selection
    var internalSelectedId by remember(animationKey) { mutableStateOf<String?>(null) }
    val activeId = if (onSelectCategory != null) selectedCategoryId else internalSelectedId
    val selectHandler: (String?) -> Unit = { id ->
        val next = if (id == activeId) null else id
        if (onSelectCategory != null) onSelectCategory(next) else internalSelectedId = next
    }

    val selectedEntry = items.firstOrNull { it.first.id == activeId }
    val drawProgress = rememberDrawProgress(triggerKey = animationKey, durationMs = 780, delayMs = 80L)

    // Precompute arc angles for hit testing and drawing
    val sliceBounds = remember(items, total) {
        var cursor = 0f
        items.map { (cat, amt) ->
            val sweep = ((amt / total) * 360.0).toFloat()
            val start = cursor
            cursor += sweep
            Triple(cat, start, sweep)
        }
    }

    val donutContent: @Composable (Dp) -> Unit = { chartSize ->
        Box(
            modifier = Modifier
                .size(chartSize)
                .semantics { contentDescription = chartCd }
                .graphicsLayer {
                    val s = 0.90f + drawProgress * 0.10f
                    scaleX = s
                    scaleY = s
                    alpha = (drawProgress * 1.4f).coerceIn(0f, 1f)
                }
                .pointerInput(sliceBounds) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        val outerR = (minOf(size.width, size.height) / 2f)
                        val innerR = outerR * 0.40f
                        if (dist in innerR..outerR) {
                            // Convert tap vector to degrees clockwise from 12 o'clock (-90°)
                            var angle = (atan2(dy, dx) * 180.0 / PI).toFloat() + 90f
                            if (angle < 0f) angle += 360f
                            val hit = sliceBounds.firstOrNull { (_, start, sweep) ->
                                angle >= start && angle < start + sweep
                            }?.first?.id
                            selectHandler(hit)
                        } else if (dist < innerR && activeId != null) {
                            selectHandler(null)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Animate emphasis thickness for each slice smoothly
            val baseStroke = 22.dp
            val selectedExtraStroke = 6.dp
            val sliceThicknesses = items.map { (cat, _) ->
                val isSelected = activeId == cat.id
                val anim by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = if (reducedMotion) tween(0) else spring(
                        dampingRatio = 0.72f,
                        stiffness = 460f
                    ),
                    label = "slice_pop_${cat.id}"
                )
                anim
            }

            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val maxStrokePx = (baseStroke + selectedExtraStroke).toPx()
                val baseStrokePx = baseStroke.toPx()
                val baseDiameter = size.minDimension - maxStrokePx
                var startAngle = -90f
                val maxSweepTotal = 360f * drawProgress
                var swept = 0f

                items.forEachIndexed { idx, (cat, amt) ->
                    val rawSweep = ((amt / total) * 360.0).toFloat()
                    val allowedSweep = (maxSweepTotal - swept).coerceIn(0f, rawSweep)
                    val pop = sliceThicknesses[idx]
                    val strokePx = baseStrokePx + selectedExtraStroke.toPx() * pop
                    val radiusInset = (size.minDimension - baseDiameter) / 2f
                    val arcSize = Size(baseDiameter, baseDiameter)
                    val topLeft = Offset(radiusInset, radiusInset)

                    val dimmed = activeId != null && activeId != cat.id
                    val sliceColor = if (dimmed) cat.color.copy(alpha = 0.30f) else cat.color

                    if (allowedSweep > 0.5f) {
                        val gap = if (items.size > 1) 2.2f else 0f
                        drawArc(
                            color = sliceColor,
                            startAngle = startAngle,
                            sweepAngle = (allowedSweep - gap).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += rawSweep
                    swept += rawSweep
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 26.dp)
            ) {
                if (selectedEntry != null) {
                    val (cat, amt) = selectedEntry
                    val pct = if (total > 0.0) kotlin.math.round((amt / total) * 100.0).toInt() else 0
                    Icon(
                        imageVector = cat.icon,
                        contentDescription = null,
                        tint = cat.color,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (hideAmounts) "${com.example.ui.theme.LocalAppCurrency.current.symbol}••••" else formatCompactInr(amt),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.text,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${cat.name} · $pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = stringResource(R.string.chart_total_spent),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1
                    )
                    Text(
                        text = if (hideAmounts) "${com.example.ui.theme.LocalAppCurrency.current.symbol}••••" else formatCompactInr(total),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.text,
                        maxLines = 1
                    )
                    Text(
                        text = "${items.size} ${if (items.size == 1) "category" else "categories"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }

    val legendContent: @Composable (Modifier) -> Unit = { legendMod ->
        Column(
            modifier = legendMod,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items.take(maxLegendItems).forEachIndexed { idx, (cat, amt) ->
                val pct = if (total > 0.0) kotlin.math.round((amt / total) * 100.0).toInt() else 0
                val isSelected = activeId == cat.id
                val rowBg by animateColorAsState(
                    targetValue = if (isSelected) colors.card2 else Color.Transparent,
                    animationSpec = tween(if (reducedMotion) 0 else 160),
                    label = "legend_bg_${cat.id}"
                )
                val rowAlpha = ((drawProgress - idx * 0.08f) / 0.35f).coerceIn(0f, 1f)
                val contentAlpha = if (activeId != null && !isSelected) 0.50f else 1f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 36.dp)
                        .graphicsLayer {
                            alpha = rowAlpha * contentAlpha
                            translationX = (1f - rowAlpha) * 14.dp.toPx()
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .clickable { selectHandler(cat.id) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconBadge(
                        category = cat,
                        size = 24.dp,
                        iconSize = 14.dp,
                        highlighted = isSelected
                    )
                    Text(
                        text = cat.name,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) colors.text else colors.textMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.text
                    )
                }
            }
            if (items.size > maxLegendItems) {
                Text(
                    text = "+${items.size - maxLegendItems} more",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth < 300.dp) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                donutContent(156.dp)
                legendContent(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                donutContent(156.dp)
                legendContent(Modifier.weight(1f))
            }
        }
    }
}
