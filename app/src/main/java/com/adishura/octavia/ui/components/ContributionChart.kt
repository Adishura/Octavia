package com.adishura.octavia.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.ContributionCalendar
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val CELL = 12.dp
private val GAP = 3.dp
private val LABEL_W = 26.dp
private val MONTH_H = 16.dp

/** Animation length. Android's "Remove animations" setting makes it instant automatically. */
private const val DURATION_MS = 1200

/** Share of the timeline over which cells start; each cell then takes the rest to pop in. */
private const val SPREAD = 0.75f

@Composable
fun ContributionCard(state: Load<ContributionCalendar>) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    // 1 = fully drawn. Starts drawn: the animation plays only when the user taps.
    val progress = remember { Animatable(1f) }

    val replay: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch { scroll.animateScrollTo(scroll.maxValue) }
        scope.launch {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
        }
    }

    val done = state as? Load.Done
    val cardModifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp)) {
            when (state) {
                Load.Loading -> Box(Modifier.fillMaxWidth().height(140.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                is Load.Failed -> Text(
                    "Contribution chart unavailable: ${state.message}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                is Load.Done -> {
                    val shown = (state.value.total * easeOutCubic(progress.value)).toInt()
                    Text(
                        "${"%,d".format(Locale.US, shown)} contributions in the last year",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.size(12.dp))
                    ContributionGrid(state.value, scroll, progress.value)
                    Spacer(Modifier.size(10.dp))
                    Legend()
                }
            }
        }
    }

    if (done != null) {
        ElevatedCard(
            onClick = replay,
            modifier = cardModifier.semantics { onClick(label = "Replay contribution animation") { replay(); true } },
        ) { content() }
    } else {
        ElevatedCard(cardModifier) { content() }
    }
}

/** Colour steps built from the theme's primary colour, so the chart follows dynamic colour. */
@Composable
private fun levels(): List<Color> {
    val c = MaterialTheme.colorScheme
    return listOf(
        c.surfaceVariant,
        c.primary.copy(alpha = 0.30f),
        c.primary.copy(alpha = 0.55f),
        c.primary.copy(alpha = 0.80f),
        c.primary,
    )
}

private fun level(count: Int, max: Int): Int = when {
    count <= 0 || max <= 0 -> 0
    count >= max * 0.75 -> 4
    count >= max * 0.5 -> 3
    count >= max * 0.25 -> 2
    else -> 1
}

private fun easeOutCubic(t: Float): Float {
    val u = 1f - t.coerceIn(0f, 1f)
    return 1f - u * u * u
}

/** Overshoots slightly past 1 before settling: the "pop". */
private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val u = t.coerceIn(0f, 1f) - 1f
    return 1f + c3 * u * u * u + c1 * u * u
}

@Composable
private fun ContributionGrid(cal: ContributionCalendar, scroll: ScrollState, progress: Float) {
    val colors = levels()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val max = remember(cal) { cal.weeks.flatten().maxOfOrNull { it.count } ?: 0 }
    val totalCells = remember(cal) { (cal.weeks.size * 7).coerceAtLeast(1) }
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }

    Row {
        // Day labels stay fixed while the grid scrolls.
        Canvas(Modifier.width(LABEL_W).height(MONTH_H + (CELL + GAP) * 7)) {
            val step = (CELL + GAP).toPx()
            listOf(1 to "Mon", 3 to "Wed", 5 to "Fri").forEach { (row, label) ->
                drawText(measurer, label, Offset(0f, MONTH_H.toPx() + row * step - 1.dp.toPx()), labelStyle)
            }
        }
        Box(Modifier.horizontalScroll(scroll)) {
            Canvas(Modifier.width((CELL + GAP) * cal.weeks.size).height(MONTH_H + (CELL + GAP) * 7)) {
                val step = (CELL + GAP).toPx()
                val cell = CELL.toPx()
                val radius = CornerRadius(3.dp.toPx())
                val top = MONTH_H.toPx()
                val lastIndex = cal.weeks.lastIndex * 7 + (cal.weeks.lastOrNull()?.lastOrNull()?.weekday ?: 6)
                var lastMonth = -1
                cal.weeks.forEachIndexed { x, week ->
                    val first = week.firstOrNull() ?: return@forEachIndexed
                    val date = runCatching { LocalDate.parse(first.date) }.getOrNull()
                    if (date != null && date.monthValue != lastMonth) {
                        // Skip a label that would be cut off at either end.
                        if ((lastMonth != -1 || date.dayOfMonth <= 7) && x < cal.weeks.size - 2) {
                            val name = date.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                            drawText(measurer, name, Offset(x * step, 0f), labelStyle)
                        }
                        lastMonth = date.monthValue
                    }
                    week.forEach { day ->
                        val origin = Offset(x * step, top + day.weekday * step)
                        val lvl = level(day.count, max)
                        // Today is rank 0; the sweep runs back into the past.
                        val rank = lastIndex - (x * 7 + day.weekday)
                        val start = rank.toFloat() / totalCells * SPREAD
                        val local = ((progress - start) / (1f - SPREAD)).coerceIn(0f, 1f)
                        // Empty square sits underneath until the coloured one has fully landed.
                        if (lvl == 0 || local < 1f) drawRoundRect(colors[0], origin, Size(cell, cell), radius)
                        if (lvl == 0 || local <= 0f) return@forEach
                        val s = easeOutBack(local).coerceAtLeast(0f)
                        val sz = cell * s
                        val inset = (cell - sz) / 2f
                        drawRoundRect(
                            color = colors[lvl],
                            topLeft = Offset(origin.x + inset, origin.y + inset),
                            size = Size(sz, sz),
                            cornerRadius = CornerRadius(radius.x * s.coerceAtMost(1f)),
                            alpha = local.coerceAtMost(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend() {
    val colors = levels()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Tap to replay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            colors.forEach {
                Canvas(Modifier.size(CELL).padding(1.dp)) {
                    drawRoundRect(it, cornerRadius = CornerRadius(3.dp.toPx()))
                }
            }
            Spacer(Modifier.width(6.dp))
            Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
