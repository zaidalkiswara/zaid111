package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.HeaderGreeting
import com.example.data.PulseGreetingProvider
import com.example.model.BarTone
import com.example.model.DateRangePreset
import com.example.model.DateRangeSelection
import com.example.model.DayDate
import com.example.model.PastelTone
import com.example.model.UsageChartBar
import com.example.model.YAxisScale
import com.example.ui.theme.BentoShadowColor
import com.example.ui.theme.LocalPulseColors
import com.example.ui.theme.PulseMonoSmallStyle
import com.example.ui.theme.PulseMonoStyle
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

fun Modifier.bentoShadow(
    shape: Shape = RoundedCornerShape(26.dp),
    elevation: Dp = 10.dp
): Modifier = this.shadow(
    elevation = elevation,
    shape = shape,
    clip = false,
    ambientColor = BentoShadowColor.copy(alpha = 0.08f),
    spotColor = BentoShadowColor.copy(alpha = 0.08f)
)

@Composable
fun Modifier.pastelMeshBackground(
    baseColor: Color,
    accentGlow: Color,
    shape: Shape = RoundedCornerShape(26.dp),
    isDark: Boolean = LocalPulseColors.current.isDark
): Modifier {
    val endColor = remember(baseColor, accentGlow, isDark) {
        lerp(baseColor, accentGlow, if (isDark) 0.30f else 0.24f)
    }
    val glowAlpha = if (isDark) 0.46f else 0.38f
    val secondarySheenAlpha = if (isDark) 0.14f else 0.34f
    val secondarySheenColor = if (isDark) accentGlow else Color.White

    val meshModifier = this
        .clip(shape)
        .drawWithCache {
            val linearMesh = Brush.linearGradient(
                colors = listOf(baseColor, endColor),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
            val topRightCenter = Offset(size.width * 0.88f, size.height * 0.12f)
            val topRightRadius = size.maxDimension * 0.72f
            val glowBrush = Brush.radialGradient(
                colors = listOf(accentGlow.copy(alpha = glowAlpha), Color.Transparent),
                center = topRightCenter,
                radius = topRightRadius
            )
            val bottomLeftCenter = Offset(size.width * 0.14f, size.height * 0.88f)
            val bottomLeftRadius = size.maxDimension * 0.56f
            val sheenBrush = Brush.radialGradient(
                colors = listOf(secondarySheenColor.copy(alpha = secondarySheenAlpha), Color.Transparent),
                center = bottomLeftCenter,
                radius = bottomLeftRadius
            )
            onDrawBehind {
                drawRect(brush = linearMesh)
                drawCircle(
                    brush = glowBrush,
                    radius = topRightRadius,
                    center = topRightCenter
                )
                drawCircle(
                    brush = sheenBrush,
                    radius = bottomLeftRadius,
                    center = bottomLeftCenter
                )
            }
        }
    return if (isDark) {
        meshModifier.border(
            width = 1.dp,
            color = accentGlow.copy(alpha = 0.34f),
            shape = shape
        )
    } else {
        meshModifier
    }
}

@Composable
fun pastelColorFor(tone: PastelTone): Color {
    val pulseColors = LocalPulseColors.current
    return when (tone) {
        PastelTone.LAVENDER -> pulseColors.lavenderTint
        PastelTone.PEACH -> pulseColors.peachTint
        PastelTone.MINT -> pulseColors.mintTint
        PastelTone.BUTTER -> pulseColors.butterTint
        PastelTone.SKY -> pulseColors.skyTint
    }
}

@Composable
fun accentColorFor(tone: PastelTone): Color {
    val pulseColors = LocalPulseColors.current
    return when (tone) {
        PastelTone.LAVENDER -> MaterialTheme.colorScheme.primary
        PastelTone.PEACH -> MaterialTheme.colorScheme.secondary
        PastelTone.MINT -> MaterialTheme.colorScheme.tertiary
        PastelTone.BUTTER -> pulseColors.amber
        PastelTone.SKY -> pulseColors.cyan
    }
}

@Composable
fun barColorFor(tone: BarTone): Color {
    return when (tone) {
        BarTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
        BarTone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer
        BarTone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer
    }
}

@Composable
fun PulseEmblem(modifier: Modifier = Modifier) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val coralColor = MaterialTheme.colorScheme.secondaryContainer
    Surface(
        modifier = modifier
            .size(40.dp)
            .bentoShadow(shape = CircleShape, elevation = 8.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(20.dp)) {
                val radius = size.minDimension / 2f - 1.5.dp.toPx()
                drawCircle(
                    color = primaryColor,
                    radius = radius,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.dp.toPx(), 3.dp.toPx()),
                            0f
                        )
                    )
                )
                drawCircle(
                    color = coralColor,
                    radius = 4.dp.toPx()
                )
            }
        }
    }
}

@Composable
fun rememberPulseGreeting(): HeaderGreeting {
    val context = LocalContext.current
    var clockTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            clockTick++
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                clockTick++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    return remember(clockTick) {
        PulseGreetingProvider.currentGreeting()
    }
}

@Composable
fun PulseTopHeader(
    trailingContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    greeting: HeaderGreeting = rememberPulseGreeting()
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PulseEmblem()
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = greeting.greeting,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("header_greeting_title")
                )
                Text(
                    text = greeting.checkInSentence,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("header_checkin_sentence")
                )
            }
        }
        trailingContent()
    }
}

@Composable
fun Modifier.chartSwipeDateNavigator(
    canStepForward: Boolean,
    onShiftDate: (Int) -> Unit
): Modifier {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val thresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
    val maxVisualShiftPx = remember(density) { with(density) { 56.dp.toPx() } }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedOffsetPx by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chartSwipeOffset"
    )
    val latestCanStepForward by rememberUpdatedState(canStepForward)
    val latestOnShiftDate by rememberUpdatedState(onShiftDate)

    return this
        .graphicsLayer {
            val resistance = if (!latestCanStepForward && animatedOffsetPx < 0f) 0.10f else 0.22f
            translationX = (animatedOffsetPx * resistance).coerceIn(-maxVisualShiftPx, maxVisualShiftPx)
        }
        .pointerInput(thresholdPx) {
            detectHorizontalDragGestures(
                onDragStart = {
                    dragOffsetPx = 0f
                },
                onDragCancel = {
                    dragOffsetPx = 0f
                },
                onDragEnd = {
                    val totalDrag = dragOffsetPx
                    if (totalDrag > thresholdPx) {
                        // Swiping right moves the timeline left to the previous period
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnShiftDate(-1)
                    } else if (totalDrag < -thresholdPx && latestCanStepForward) {
                        // Swiping left moves the timeline right to the next period
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnShiftDate(1)
                    }
                    dragOffsetPx = 0f
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    dragOffsetPx += dragAmount
                }
            )
        }
}

@Composable
fun DateRangeDropdown(
    selectedRange: DateRangeSelection,
    onSelectPreset: (DateRangePreset) -> Unit,
    onOpenCustomCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .bentoShadow(shape = CircleShape, elevation = 8.dp)
                .testTag("date_range_dropdown")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = selectedRange.preset.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Select date range",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(18.dp)
        ) {
            val presets = listOf(
                DateRangePreset.ONE_DAY,
                DateRangePreset.TWO_DAYS,
                DateRangePreset.THREE_DAYS,
                DateRangePreset.FIVE_DAYS,
                DateRangePreset.ONE_WEEK
            )
            presets.forEach { preset ->
                val isSelected = selectedRange.preset == preset
                DropdownMenuItem(
                    text = {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelectPreset(preset)
                    },
                    modifier = Modifier.testTag("range_option_${preset.name.lowercase()}")
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Custom date range...",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selectedRange.preset == DateRangePreset.CUSTOM) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onOpenCustomCalendar()
                },
                modifier = Modifier.testTag("range_option_custom")
            )
        }
    }
}

@Composable
fun DateStepNavigator(
    dateLabel: String,
    canStepForward: Boolean,
    onStepBackward: () -> Unit,
    onStepForward: () -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.bentoShadow(shape = CircleShape, elevation = 6.dp)
        ) {
            IconButton(
                onClick = onStepBackward,
                modifier = Modifier.testTag("date_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous period",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            onClick = onOpenCalendar,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .minimumInteractiveComponentSize()
                .bentoShadow(shape = CircleShape, elevation = 6.dp)
                .testTag("date_navigator_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = if (canStepForward) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            modifier = Modifier.bentoShadow(
                shape = CircleShape,
                elevation = if (canStepForward) 6.dp else 0.dp
            )
        ) {
            IconButton(
                onClick = onStepForward,
                enabled = canStepForward,
                modifier = Modifier.testTag("date_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next period",
                    tint = if (canStepForward) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            }
        }
    }
}

@Composable
fun SelectedBarReadoutPill(
    bar: UsageChartBar?,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    if (bar == null) return
    Surface(
        shape = CircleShape,
        color = accentColor.copy(alpha = 0.12f),
        modifier = modifier.testTag("selected_bar_readout")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = bar.rangeTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = com.example.data.UsageStatsAnalyzer.formatDurationCompact(bar.durationMs),
                style = PulseMonoStyle,
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun UsagePillBarChartWithYAxis(
    yAxisScale: YAxisScale,
    bars: List<UsageChartBar>,
    selectedBarId: String?,
    onSelectBar: (UsageChartBar) -> Unit,
    modifier: Modifier = Modifier,
    chartPlotHeight: Dp = 132.dp
) {
    if (bars.isEmpty()) return
    val isHourlyDotMatrix = bars.size > 10
    val labelRowHeight = 20.dp
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        // Fixed Y-Axis Labels
        Column(
            modifier = Modifier
                .width(34.dp)
                .height(chartPlotHeight)
                .padding(end = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            yAxisScale.ticks.forEach { tick ->
                Text(
                    text = tick.label,
                    style = PulseMonoSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        // Chart Area: Horizontal Gridlines + Dot Matrix (1D) or Segmented Pill Bars (2D+)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(chartPlotHeight + labelRowHeight)
        ) {
            // Subtle horizontal guide lines spanning the plot height
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartPlotHeight)
            ) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                yAxisScale.ticks.forEachIndexed { idx, tick ->
                    val y = size.height * (1f - tick.fractionFromBottom)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (idx == yAxisScale.ticks.lastIndex) null else dashEffect
                    )
                }
            }

            if (isHourlyDotMatrix) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartPlotHeight),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        bars.forEach { bar ->
                            HourlyDotColumn(
                                bar = bar,
                                isSelected = selectedBarId == bar.id,
                                plotHeight = chartPlotHeight,
                                onClick = { onSelectBar(bar) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }

                    // Non-clipping proportional X-axis labels for 24h dot view
                    HourlyDotAxisLabels(
                        bars = bars,
                        selectedBarId = selectedBarId,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(labelRowHeight)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom
                ) {
                    bars.forEach { bar ->
                        SingleSegmentedBarColumn(
                            bar = bar,
                            isSelected = selectedBarId == bar.id,
                            plotHeight = chartPlotHeight,
                            labelRowHeight = labelRowHeight,
                            onClick = { onSelectBar(bar) },
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 52.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyDotColumn(
    bar: UsageChartBar,
    isSelected: Boolean,
    plotHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseDotColor = barColorFor(bar.tone)
    val animatedFraction by animateFloatAsState(
        targetValue = bar.heightFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dotFraction"
    )
    val colBg by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = tween(150),
        label = "dotColBg"
    )

    BoxWithConstraints(
        modifier = modifier
            .testTag("chart_bar_${bar.id}")
            .clip(RoundedCornerShape(8.dp))
            .background(colBg)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        val maxBarPx = with(LocalDensity.current) { plotHeight.toPx() }
        val targetHeightDp = with(LocalDensity.current) { (maxBarPx * animatedFraction).toDp() }
        if (bar.durationMs > 0L) {
            val dotSize = 6.dp
            val dotGap = 3.dp
            val step = dotSize + dotGap
            val fitDots = ((targetHeightDp + dotGap) / step).toInt().coerceIn(1, 13)
            Column(
                verticalArrangement = Arrangement.spacedBy(dotGap, Alignment.Bottom),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                repeat(fitDots) {
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else baseDotColor
                            )
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        }
                    )
            )
        }
    }
}

@Composable
private fun HourlyDotAxisLabels(
    bars: List<UsageChartBar>,
    selectedBarId: String?,
    modifier: Modifier = Modifier
) {
    val labeledBars = remember(bars) {
        bars.mapIndexedNotNull { idx, bar -> if (bar.showXAxisLabel) idx to bar else null }
    }
    Layout(
        modifier = modifier,
        content = {
            labeledBars.forEach { (_, bar) ->
                Text(
                    text = bar.label,
                    style = PulseMonoSmallStyle,
                    color = if (selectedBarId == bar.id) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1
                )
            }
        }
    ) { measurables, constraints ->
        val totalWidth = constraints.maxWidth
        val totalHeight = constraints.maxHeight
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        layout(totalWidth, totalHeight) {
            val count = bars.size.coerceAtLeast(1)
            placeables.forEachIndexed { idx, placeable ->
                val colIndex = labeledBars[idx].first
                val centerX = ((colIndex + 0.5f) / count.toFloat()) * totalWidth
                val x = (centerX - placeable.width / 2f)
                    .roundToInt()
                    .coerceIn(0, (totalWidth - placeable.width).coerceAtLeast(0))
                val y = (totalHeight - placeable.height).coerceAtLeast(0)
                placeable.placeRelative(x, y)
            }
        }
    }
}

@Composable
private fun SingleSegmentedBarColumn(
    bar: UsageChartBar,
    isSelected: Boolean,
    plotHeight: Dp,
    labelRowHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor = barColorFor(bar.tone)
    val animatedFraction by animateFloatAsState(
        targetValue = bar.heightFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "barFraction"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .testTag("chart_bar_${bar.id}")
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(plotHeight),
            contentAlignment = Alignment.BottomCenter
        ) {
            val maxBarPx = with(LocalDensity.current) { maxHeight.toPx() }
            val targetHeightDp = with(LocalDensity.current) { (maxBarPx * animatedFraction).toDp() }
            if (bar.durationMs > 0L) {
                val pillStep = 10.dp // 7.dp pill + 3.dp gap
                val fitCount = ((targetHeightDp + 3.dp) / pillStep).toInt().coerceIn(1, 13)
                Column(
                    modifier = Modifier
                        .widthIn(max = 24.dp)
                        .fillMaxWidth()
                        .height(targetHeightDp.coerceAtLeast(7.dp)),
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Bottom),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    repeat(fitCount) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        pillColor
                                    }
                                )
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }

        Box(
            modifier = Modifier.height(labelRowHeight),
            contentAlignment = Alignment.BottomCenter
        ) {
            Text(
                text = bar.label,
                style = PulseMonoSmallStyle,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
fun AppIconBadge(
    appIcon: ImageBitmap?,
    appName: String,
    categoryLabel: String,
    tone: PastelTone,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val bgColor = pastelColorFor(tone)
    val fgColor = accentColorFor(tone)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        if (appIcon != null) {
            Image(
                bitmap = appIcon,
                contentDescription = appName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size * 0.72f)
                    .clip(CircleShape)
            )
        } else {
            val fallbackIcon = when (categoryLabel.lowercase()) {
                "messaging" -> Icons.Filled.ChatBubbleOutline
                "video" -> Icons.Filled.PlayCircleOutline
                else -> Icons.Filled.Public
            }
            Icon(
                imageVector = fallbackIcon,
                contentDescription = appName,
                tint = fgColor,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
fun UsagePermissionCard(
    onGrantClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseColors = LocalPulseColors.current
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bentoShadow(shape = shape, elevation = 12.dp)
            .pastelMeshBackground(
                baseColor = pulseColors.lavenderTint,
                accentGlow = MaterialTheme.colorScheme.primaryContainer,
                shape = shape
            )
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .size(48.dp)
                .bentoShadow(shape = CircleShape, elevation = 6.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.LockOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.grant_usage_access_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.grant_usage_access_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "How to enable",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "1. Tap Grant Usage Access below\n2. Select Pulse from the app list\n3. Turn on Permit usage access and return",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onGrantClick,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("grant_usage_access_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.grant_usage_access_cta),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onRefreshClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("refresh_permission_button"),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.refresh_usage_data),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangeSheet(
    initialStart: DayDate,
    initialEnd: DayDate,
    onDismiss: () -> Unit,
    onApply: (DayDate, DayDate) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { DayDate.today() }
    var visibleMonthYear by remember { mutableStateOf(DayDate(initialEnd.year, initialEnd.month, 1)) }
    var startDate by remember { mutableStateOf(initialStart) }
    var endDate by remember { mutableStateOf(initialEnd) }
    val pulseColors = LocalPulseColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.custom_date_range),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${startDate.shortMonthDay()} – ${endDate.shortMonthDay()} • Tap start & end day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close_calendar),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        val prevMonth = if (visibleMonthYear.month == 1) {
                            DayDate(visibleMonthYear.year - 1, 12, 1)
                        } else {
                            DayDate(visibleMonthYear.year, visibleMonthYear.month - 1, 1)
                        }
                        visibleMonthYear = prevMonth
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Previous month"
                    )
                }
                Text(
                    text = visibleMonthYear.monthYearLabel(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = {
                        val nextMonth = if (visibleMonthYear.month == 12) {
                            DayDate(visibleMonthYear.year + 1, 1, 1)
                        } else {
                            DayDate(visibleMonthYear.year, visibleMonthYear.month + 1, 1)
                        }
                        visibleMonthYear = nextMonth
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Next month"
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val daysInMonth = visibleMonthYear.daysInMonth()
            val leadingOffset = visibleMonthYear.firstDayOfWeekOffset()
            val totalCells = leadingOffset + daysInMonth
            val rows = (totalCells + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNum = cellIndex - leadingOffset + 1
                            if (dayNum in 1..daysInMonth) {
                                val cellDate = DayDate(visibleMonthYear.year, visibleMonthYear.month, dayNum)
                                val isFuture = cellDate > today
                                val isEdge = cellDate == startDate || cellDate == endDate
                                val inRange = cellDate >= startDate && cellDate <= endDate

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .aspectRatio(1f)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isEdge -> MaterialTheme.colorScheme.primary
                                                inRange -> pulseColors.lavenderTint
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable(enabled = !isFuture) {
                                            if (cellDate < startDate || startDate != endDate) {
                                                startDate = cellDate
                                                endDate = cellDate
                                            } else {
                                                endDate = cellDate
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = PulseMonoStyle,
                                        color = when {
                                            isFuture -> MaterialTheme.colorScheme.outlineVariant
                                            isEdge -> MaterialTheme.colorScheme.onPrimary
                                            inRange -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = CircleShape
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Button(
                    onClick = { onApply(startDate, endDate) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("apply_custom_range_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.apply_range),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

enum class PulseTab {
    OVERVIEW,
    INSIGHTS,
    SETTINGS
}

@Composable
fun PulseBottomNavBar(
    activeTab: PulseTab,
    pagerProgress: Float,
    onSelectTab: (PulseTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseColors = LocalPulseColors.current
    val density = LocalDensity.current
    val tabCount = 3
    val clampedProgress = pagerProgress.coerceIn(0f, (tabCount - 1).toFloat())
    val navGap = 8.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .bentoShadow(shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), elevation = 14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.97f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val totalGapPx = with(density) { (navGap * (tabCount - 1)).toPx() }
            val slotWidthPx = ((constraints.maxWidth.toFloat() - totalGapPx) / tabCount).coerceAtLeast(1f)
            val stepPx = slotWidthPx + with(density) { navGap.toPx() }
            val slotWidthDp = with(density) { slotWidthPx.toDp() }
            val pillOffsetPx = (clampedProgress * stepPx).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(x = pillOffsetPx, y = 0) }
                    .width(slotWidthDp)
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(pulseColors.lavenderTint)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(navGap)
            ) {
                NavTabItem(
                    label = stringResource(R.string.nav_overview),
                    focusFraction = (1f - abs(clampedProgress - 0f)).coerceIn(0f, 1f),
                    activeIcon = Icons.Filled.BarChart,
                    inactiveIcon = Icons.Outlined.BarChart,
                    activeTint = MaterialTheme.colorScheme.primary,
                    testTag = "nav_overview_tab",
                    onClick = { onSelectTab(PulseTab.OVERVIEW) },
                    modifier = Modifier.weight(1f)
                )
                NavTabItem(
                    label = stringResource(R.string.nav_insights),
                    focusFraction = (1f - abs(clampedProgress - 1f)).coerceIn(0f, 1f),
                    activeIcon = Icons.Filled.AutoAwesome,
                    inactiveIcon = Icons.Outlined.AutoAwesome,
                    activeTint = MaterialTheme.colorScheme.primary,
                    testTag = "nav_insights_tab",
                    onClick = { onSelectTab(PulseTab.INSIGHTS) },
                    modifier = Modifier.weight(1f)
                )
                NavTabItem(
                    label = stringResource(R.string.nav_settings),
                    focusFraction = (1f - abs(clampedProgress - 2f)).coerceIn(0f, 1f),
                    activeIcon = Icons.Filled.Settings,
                    inactiveIcon = Icons.Outlined.Settings,
                    activeTint = MaterialTheme.colorScheme.primary,
                    testTag = "nav_settings_tab",
                    onClick = { onSelectTab(PulseTab.SETTINGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    focusFraction: Float,
    activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    inactiveIcon: androidx.compose.ui.graphics.vector.ImageVector,
    activeTint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = lerp(
        MaterialTheme.colorScheme.onSurfaceVariant,
        activeTint,
        focusFraction
    )
    val useActiveIcon = focusFraction >= 0.5f

    Column(
        modifier = modifier
            .height(52.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (useActiveIcon) activeIcon else inactiveIcon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1
        )
    }
}
