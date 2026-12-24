package com.upitracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upitracker.parser.Categorizer

data class CategoryStyle(val emoji: String, val color: Color)

object CategoryStyles {
    private val styles = mapOf(
        "Food & Dining" to CategoryStyle("🍔", Color(0xFFFF7043)),
        "Groceries" to CategoryStyle("🛒", Color(0xFF66BB6A)),
        "Transport" to CategoryStyle("🚗", Color(0xFF42A5F5)),
        "Shopping" to CategoryStyle("🛍️", Color(0xFFAB47BC)),
        "Bills & Recharge" to CategoryStyle("💡", Color(0xFFFFCA28)),
        "Entertainment" to CategoryStyle("🎬", Color(0xFFEC407A)),
        "Health" to CategoryStyle("💊", Color(0xFF26A69A)),
        "Rent" to CategoryStyle("🏠", Color(0xFF8D6E63)),
        "Education" to CategoryStyle("🎓", Color(0xFF5C6BC0)),
        "Transfers" to CategoryStyle("🔁", Color(0xFF78909C)),
        "Salary" to CategoryStyle("💼", Color(0xFF2E7D32)),
        "Refunds" to CategoryStyle("↩️", Color(0xFF29B6F6)),
        Categorizer.INCOME to CategoryStyle("💰", Color(0xFF43A047)),
        Categorizer.UNCATEGORIZED to CategoryStyle("❔", Color(0xFF9E9E9E)),
    )

    fun of(category: String): CategoryStyle = styles[category] ?: CategoryStyle("🏷️", Color(0xFF90A4AE))
}

/** Round coloured badge with the category's emoji. */
@Composable
fun CategoryAvatar(category: String, size: Dp = 40.dp) {
    val style = CategoryStyles.of(category)
    Box(
        Modifier.size(size).clip(CircleShape).background(style.color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(style.emoji, fontSize = (size.value * 0.48f).sp)
    }
}

/** Colour pairs for account cards, picked by account id so each account keeps its colour. */
private val cardGradients = listOf(
    Color(0xFF1B5E20) to Color(0xFF43A047),
    Color(0xFF0D47A1) to Color(0xFF42A5F5),
    Color(0xFF4A148C) to Color(0xFF8E24AA),
    Color(0xFFBF360C) to Color(0xFFFF7043),
    Color(0xFF004D40) to Color(0xFF26A69A),
    Color(0xFF263238) to Color(0xFF607D8B),
)

fun accountGradient(id: Long): Brush {
    val (a, b) = cardGradients[(id % cardGradients.size).toInt().let { if (it < 0) -it else it }]
    return Brush.linearGradient(listOf(a, b))
}

/** A bank-card style tile for one account. */
@Composable
fun AccountCard(
    name: String,
    subtitle: String?,
    balancePaise: Long,
    brush: Brush,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    Box(
        modifier.clip(RoundedCornerShape(20.dp)).background(brush).padding(16.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🏦", fontSize = 22.sp)
                Spacer(Modifier.width(8.dp))
                Text(
                    name,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (badge != null) {
                    Text(
                        badge,
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.25f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Column {
                Text(
                    Format.money(balancePaise),
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (subtitle != null) {
                    Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                }
            }
        }
    }
}

data class Slice(val label: String, val value: Long, val color: Color)

/** Donut chart with a centre label. */
@Composable
fun DonutChart(
    slices: List<Slice>,
    centerTop: String,
    centerBottom: String,
    modifier: Modifier = Modifier,
    thickness: Dp = 22.dp,
    animationKey: Any? = Unit,
) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1)
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val progress = rememberDrawIn(animationKey, durationMs = 900)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = thickness.toPx()
            val diameter = size.minDimension - stroke
            val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
            val arcSize = Size(diameter, diameter)
            drawArc(emptyColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (slices.isNotEmpty()) {
                // Slices sweep in clockwise, one after another, and the ring turns slightly as it fills.
                val budget = 360f * progress
                var start = -90f - 30f * (1f - progress)
                var used = 0f
                slices.forEach { slice ->
                    val sweep = 360f * slice.value / total
                    val visible = (budget - used).coerceIn(0f, sweep)
                    if (visible > 0f) {
                        drawArc(
                            slice.color, start, (visible - 1.5f).coerceAtLeast(0.5f), false, topLeft, arcSize,
                            style = Stroke(stroke),
                        )
                    }
                    start += sweep
                    used += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
            Text(centerBottom, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

data class BarGroup(val label: String, val income: Long, val spent: Long, val highlighted: Boolean)

/** Side-by-side in/out bars per month. */
@Composable
fun MonthBars(
    groups: List<BarGroup>,
    incomeColor: Color,
    spentColor: Color,
    modifier: Modifier = Modifier,
    animationKey: Any? = Unit,
) {
    val grow = rememberDrawIn(animationKey, durationMs = 700)
    val max = groups.maxOfOrNull { maxOf(it.income, it.spent) }?.coerceAtLeast(1) ?: 1
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
            groups.forEachIndexed { i, g ->
                Canvas(Modifier.width(28.dp).fillMaxHeight()) {
                    // Bars rise left to right, each a little after the previous one.
                    val local = ((grow * (groups.size + 2) - i) / 3f).coerceIn(0f, 1f)
                    val barW = size.width / 2 - 2.dp.toPx()
                    val hIn = size.height * g.income / max * local
                    val hOut = size.height * g.spent / max * local
                    val alpha = if (g.highlighted) 1f else 0.45f
                    drawRoundRect(
                        incomeColor.copy(alpha = alpha), Offset(0f, size.height - hIn), Size(barW, hIn),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                    drawRoundRect(
                        spentColor.copy(alpha = alpha), Offset(size.width - barW, size.height - hOut), Size(barW, hOut),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            groups.forEach { g ->
                Text(
                    g.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                    fontWeight = if (g.highlighted) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Thin coloured progress bar. */
@Composable
fun ColorBar(fraction: Float, color: Color, modifier: Modifier = Modifier, animationKey: Any? = Unit) {
    val grow = rememberDrawIn(animationKey, durationMs = 700, delayMs = 150)
    Box(modifier.height(8.dp).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.15f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f) * grow).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}

/** Small legend dot + label. */
@Composable
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/** Tile with an emoji, a label and a value: used for in/out stats. */
@Composable
fun StatTile(emoji: String, label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = 0.12f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, color = tint, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
