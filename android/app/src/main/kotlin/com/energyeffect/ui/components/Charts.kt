package com.energyeffect.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.energyeffect.shared.dto.CategoryMasteryDto
import com.energyeffect.shared.dto.ProgressDayDto
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Графики нарисованы на Canvas — без внешних библиотек. */

data class ChartPoint(val label: String, val value: Double)

@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    fillColor: Color = MaterialTheme.colorScheme.primaryContainer,
    valueFormatter: (Double) -> String = { it.toInt().toString() },
) {
    if (points.isEmpty()) {
        EmptyChart(modifier)
        return
    }

    val maxValue = points.maxOf { it.value }.coerceAtLeast(1.0)
    val minValue = points.minOf { it.value }
    val range = (maxValue - minValue).coerceAtLeast(1.0)

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(180.dp),
        ) {
            val leftPad = 8.dp.toPx()
            val bottomPad = 6.dp.toPx()
            val chartHeight = size.height - bottomPad
            val stepX = if (points.size > 1) (size.width - leftPad) / (points.size - 1) else 0f

            fun yOf(value: Double): Float =
                chartHeight - ((value - minValue) / range * chartHeight).toFloat()

            // Сетка: четыре горизонтальные линии.
            repeat(5) { i ->
                val y = chartHeight * i / 4f
                drawLine(
                    color = Color.Gray.copy(alpha = 0.18f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f,
                )
            }

            val path = Path()
            val fillPath = Path()
            points.forEachIndexed { index, point ->
                val x = leftPad + stepX * index
                val y = yOf(point.value)
                if (index == 0) {
                    path.moveTo(x, y)
                    fillPath.moveTo(x, chartHeight)
                    fillPath.lineTo(x, y)
                } else {
                    path.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(leftPad + stepX * (points.size - 1), chartHeight)
            fillPath.close()

            drawPath(fillPath, fillColor)
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )

            // Точки на графике.
            points.forEachIndexed { index, point ->
                val x = leftPad + stepX * index
                drawCircle(lineColor, radius = 4.dp.toPx(), center = Offset(x, yOf(point.value)))
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = points.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "макс. ${valueFormatter(maxValue)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = points.last().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun MasteryBars(
    mastery: List<CategoryMasteryDto>,
    modifier: Modifier = Modifier,
) {
    if (mastery.isEmpty()) {
        EmptyChart(modifier)
        return
    }

    val good = Color(0xFF2E9E6B)
    val middle = Color(0xFFD9A125)
    val weak = Color(0xFFC0392B)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        mastery.forEach { item ->
            val fraction = (item.masteryPct / 100.0).coerceIn(0.0, 1.0).toFloat()
            val color = when {
                item.masteryPct >= 70 -> good
                item.masteryPct >= 50 -> middle
                else -> weak
            }
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.categoryTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "${item.masteryPct.toInt()} %  ·  ${item.masteryGrade}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(color),
                    )
                }
            }
        }
    }
}

data class DonutSlice(val label: String, val value: Int, val color: Color)

@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
    centerLabel: String = "",
) {
    if (slices.isEmpty() || slices.sumOf { it.value } == 0) {
        EmptyChart(modifier)
        return
    }

    val total = slices.sumOf { it.value }.toFloat()

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(140.dp)) {
            var startAngle = -90f
            val stroke = 26.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)

            slices.forEach { slice ->
                val sweep = 360f * (slice.value / total)
                drawArc(
                    color = slice.color,
                    startAngle = startAngle,
                    sweepAngle = sweep - 1.5f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke),
                )
                startAngle += sweep
            }
        }

        Spacer(Modifier.width(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (centerLabel.isNotEmpty()) {
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            slices.forEach { slice ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(slice.color),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${slice.label} — ${slice.value}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyChart(modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(140.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Пока нет данных для графика",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

fun List<ProgressDayDto>.toChartPoints(value: (ProgressDayDto) -> Double): List<ChartPoint> = map { day ->
    // Дата приходит с сервера в формате yyyy-MM-dd — показываем «дд.ММ».
    val parts = day.day.take(10).split("-")
    val label = if (parts.size == 3) "${parts[2]}.${parts[1]}" else day.day
    ChartPoint(label = label, value = value(day))
}

fun energyClassColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

@Composable
fun StatTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    hint: String? = null,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

fun formatNumber(value: Double, decimals: Int = 0): String {
    // Локаль может печатать десятичную запятую; для разбивки разрядов
    // всегда берём точку и только потом меняем её на запятую. Иначе
    // «10,5» разбивалось на «1 0,5».
    val rounded = if (decimals == 0) value.toLong().toString()
    else String.format(Locale.US, "%.${decimals}f", value)
    val parts = rounded.split(".")
    val intPart = parts[0].reversed().chunked(3).joinToString(" ").reversed()
    return if (parts.size > 1) "$intPart,${parts[1]}" else intPart
}

fun clampProgress(value: Double): Float = min(1f, max(0f, value.toFloat()))
