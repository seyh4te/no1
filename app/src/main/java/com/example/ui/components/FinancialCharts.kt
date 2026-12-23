package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CategorySlice
import com.example.domain.model.CurrencyCode
import com.example.domain.model.DailySpendPoint
import com.example.domain.model.MonthlyComparisonPoint
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun InteractiveDonutChart(
    slices: List<CategorySlice>,
    totalExpenseMinor: Long,
    currency: CurrencyCode,
    selectedCategoryId: Long?,
    onSelectCategory: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val trackColor = moneyColors.cardBorder.copy(alpha = 0.45f)

    var animateTrigger by remember(slices) { mutableStateOf(false) }
    LaunchedEffect(slices) { animateTrigger = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    val selectedSlice = remember(slices, selectedCategoryId) {
        slices.firstOrNull { it.categoryId == selectedCategoryId }
    }

    Box(
        modifier = modifier
            .size(224.dp)
            .testTag("interactive_donut_chart"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        if (slices.isEmpty()) return@detectTapGestures
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = offset.x - center.x
                        val dy = offset.y - center.y
                        val dist = hypot(dx, dy)
                        val outerR = min(size.width, size.height) / 2f
                        val innerR = outerR * 0.45f
                        if (dist in innerR..outerR) {
                            // Convert tap angle into 0..360 starting from -90 deg (12 o'clock)
                            var angleDeg = (atan2(dy, dx) * 180f / PI.toFloat()) + 90f
                            if (angleDeg < 0f) angleDeg += 360f
                            var acc = 0f
                            for (slice in slices) {
                                val sweep = (slice.percentage / 100f) * 360f
                                if (angleDeg in acc..(acc + sweep)) {
                                    onSelectCategory(slice.categoryId)
                                    break
                                }
                                acc += sweep
                            }
                        }
                    }
                }
        ) {
            val baseStroke = 26.dp.toPx()
            val selectedStroke = 32.dp.toPx()
            val inset = selectedStroke / 2f + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            if (slices.isEmpty()) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke)
                )
            } else {
                var startAngle = -90f
                val gap = if (slices.size > 1) 2.5f else 0f
                slices.forEach { slice ->
                    val rawSweep = (slice.percentage / 100f) * 360f * sweepProgress
                    val drawSweep = (rawSweep - gap).coerceAtLeast(1f)
                    val isSelected = slice.categoryId == selectedCategoryId
                    val strokeWidth = if (isSelected) selectedStroke else baseStroke
                    val sliceColor = CategoryIconMapper.adaptiveColor(slice.colorHex, moneyColors.isDark)
                    val alpha = if (selectedCategoryId == null || isSelected) 1f else 0.45f

                    drawArc(
                        color = sliceColor.copy(alpha = alpha),
                        startAngle = startAngle + gap / 2f,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += rawSweep
                }
            }
        }

        AnimatedContent(
            targetState = selectedSlice,
            transitionSpec = {
                (fadeIn(tween(200)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220))) togetherWith
                    fadeOut(tween(140))
            },
            label = "donut_center_label"
        ) { slice ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 36.dp)
            ) {
                if (slice != null) {
                    Text(
                        text = slice.categoryName,
                        style = MaterialTheme.typography.labelMedium,
                        color = CategoryIconMapper.adaptiveColor(slice.colorHex, moneyColors.isDark),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyUtils.formatMoney(slice.amountMinor, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", slice.percentage)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = moneyColors.textSecondary
                    )
                } else {
                    Text(
                        text = stringResource(R.string.home_total_expenses),
                        style = MaterialTheme.typography.labelMedium,
                        color = moneyColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyUtils.formatMoney(totalExpenseMinor, currency),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun IncomeVsExpenseBarChart(
    points: List<MonthlyComparisonPoint>,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val gridColor = moneyColors.cardBorder.copy(alpha = 0.6f)
    val incomeColor = moneyColors.income
    val expenseColor = moneyColors.expense

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = incomeColor, label = stringResource(R.string.label_income))
            ChartLegendDot(color = expenseColor, label = stringResource(R.string.label_expense))
        }
        Spacer(modifier = Modifier.height(12.dp))

        val maxValue = remember(points) {
            points.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) }?.coerceAtLeast(1L) ?: 1L
        }

        var barTrigger by remember(points) { mutableStateOf(false) }
        LaunchedEffect(points) { barTrigger = true }
        val barProgress by animateFloatAsState(
            targetValue = if (barTrigger) 1f else 0f,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            label = "income_expense_bar_growth"
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .testTag("income_expense_bar_chart")
        ) {
            val count = points.size.coerceAtLeast(1)
            val chartHeight = size.height - 8.dp.toPx()
            val slotWidth = size.width / count.toFloat()
            val barWidth = (slotWidth * 0.26f).coerceAtMost(18.dp.toPx())
            val barGap = 4.dp.toPx()

            // Horizontal baseline gridlines
            listOf(0f, 0.5f, 1f).forEach { ratio ->
                val y = chartHeight * (1f - ratio) + 4.dp.toPx()
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            points.forEachIndexed { index, pt ->
                val centerX = slotWidth * index + slotWidth / 2f
                val incomeH = (pt.incomeMinor.toFloat() / maxValue.toFloat()) * (chartHeight - 6.dp.toPx()) * barProgress
                val expenseH = (pt.expenseMinor.toFloat() / maxValue.toFloat()) * (chartHeight - 6.dp.toPx()) * barProgress

                val baseY = chartHeight + 4.dp.toPx()
                if (incomeH > 0f) {
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(centerX - barWidth - barGap / 2f, baseY - incomeH),
                        size = Size(barWidth, incomeH.coerceAtLeast(4.dp.toPx())),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
                if (expenseH > 0f) {
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(centerX + barGap / 2f, baseY - expenseH),
                        size = Size(barWidth, expenseH.coerceAtLeast(4.dp.toPx())),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = moneyColors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun DailySpendingTrendChart(
    points: List<DailySpendPoint>,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val lineColor = moneyColors.expense
    val gridColor = moneyColors.cardBorder.copy(alpha = 0.5f)
    val maxExpense = remember(points) {
        points.maxOfOrNull { it.expenseMinor }?.coerceAtLeast(1L) ?: 1L
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .testTag("spending_trend_chart")
        ) {
            if (points.size < 2) return@Canvas
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val usableH = size.height - padTop - padBottom
            val stepX = size.width / (points.size - 1).toFloat()

            listOf(0f, 0.5f, 1f).forEach { r ->
                val y = padTop + usableH * (1f - r)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val linePath = Path()
            val fillPath = Path()
            var peakOffset: Offset? = null
            var peakVal = -1L

            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val ratio = pt.expenseMinor.toFloat() / maxExpense.toFloat()
                val y = padTop + usableH * (1f - ratio)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, padTop + usableH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (pt.expenseMinor > peakVal && pt.expenseMinor > 0L) {
                    peakVal = pt.expenseMinor
                    peakOffset = Offset(x, y)
                }
            }
            fillPath.lineTo(size.width, padTop + usableH)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.30f),
                        lineColor.copy(alpha = 0.02f)
                    )
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
            peakOffset?.let { peak ->
                drawCircle(
                    color = lineColor,
                    radius = 5.dp.toPx(),
                    center = peak
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "1",
                style = MaterialTheme.typography.labelSmall,
                color = moneyColors.textSecondary
            )
            Text(
                text = "${(points.size / 2).coerceAtLeast(1)}",
                style = MaterialTheme.typography.labelSmall,
                color = moneyColors.textSecondary
            )
            Text(
                text = "${points.size}",
                style = MaterialTheme.typography.labelSmall,
                color = moneyColors.textSecondary
            )
        }
    }
}

@Composable
fun MonthlyExpenseTrendChart(
    points: List<MonthlyComparisonPoint>,
    currency: CurrencyCode,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = moneyColors.cardBorder.copy(alpha = 0.55f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    var selectedIndex by remember(points) {
        mutableStateOf(points.lastIndex.takeIf { it >= 0 })
    }
    val maxExpense = remember(points) {
        points.maxOfOrNull { it.expenseMinor }?.coerceAtLeast(1L) ?: 1L
    }
    val selectedPoint = remember(points, selectedIndex) {
        selectedIndex?.let { points.getOrNull(it) }
    }

    var trendTrigger by remember(points) { mutableStateOf(false) }
    LaunchedEffect(points) { trendTrigger = true }
    val trendProgress by animateFloatAsState(
        targetValue = if (trendTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "monthly_trend_reveal"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        if (selectedPoint != null) {
            AnimatedContent(
                targetState = selectedPoint,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "trend_selected_point"
            ) { pt ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = CurrencyUtils.formatMoney(pt.expenseMinor, currency),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = primaryColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val padH = 14.dp.toPx()
                        val usableW = (size.width - padH * 2).coerceAtLeast(1f)
                        val stepX = if (points.size > 1) usableW / (points.size - 1).toFloat() else 0f
                        var closest = 0
                        var bestDist = Float.MAX_VALUE
                        points.indices.forEach { idx ->
                            val x = if (points.size > 1) padH + idx * stepX else size.width / 2f
                            val d = kotlin.math.abs(offset.x - x)
                            if (d < bestDist) {
                                bestDist = d
                                closest = idx
                            }
                        }
                        selectedIndex = closest
                    }
                }
                .testTag("monthly_expense_trend_chart")
        ) {
            if (points.isEmpty()) return@Canvas
            val padH = 14.dp.toPx()
            val padTop = 12.dp.toPx()
            val padBottom = 12.dp.toPx()
            val usableW = (size.width - padH * 2).coerceAtLeast(1f)
            val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val stepX = if (points.size > 1) usableW / (points.size - 1).toFloat() else 0f

            listOf(0f, 0.5f, 1f).forEach { ratio ->
                val y = padTop + usableH * (1f - ratio)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val linePath = Path()
            val fillPath = Path()
            val nodePositions = mutableListOf<Offset>()

            points.forEachIndexed { idx, pt ->
                val x = if (points.size > 1) padH + idx * stepX else size.width / 2f
                val ratio = (pt.expenseMinor.toFloat() / maxExpense.toFloat()) * trendProgress
                val y = padTop + usableH * (1f - ratio)
                nodePositions.add(Offset(x, y))
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, padTop + usableH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            if (nodePositions.size > 1) {
                fillPath.lineTo(nodePositions.last().x, padTop + usableH)
                fillPath.close()
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.28f),
                            primaryColor.copy(alpha = 0.02f)
                        )
                    )
                )
                drawPath(
                    path = linePath,
                    color = primaryColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            nodePositions.forEachIndexed { idx, center ->
                val isSelected = idx == selectedIndex
                if (isSelected) {
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.22f),
                        radius = 10.dp.toPx(),
                        center = center
                    )
                }
                drawCircle(
                    color = surfaceColor,
                    radius = if (isSelected) 5.5.dp.toPx() else 4.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = primaryColor,
                    radius = if (isSelected) 4.dp.toPx() else 2.8.dp.toPx(),
                    center = center
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == selectedIndex
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else moneyColors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
