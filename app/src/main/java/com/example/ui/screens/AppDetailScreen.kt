package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AmpStories
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UsageStatsAnalyzer
import com.example.model.AppBehaviorMode
import com.example.model.AppUsageSummary
import com.example.model.DateRangePreset
import com.example.model.DateRangeSelection
import com.example.model.DayDate
import com.example.model.UsageChartBar
import com.example.model.YAxisScale
import com.example.ui.PulseUiState
import com.example.ui.PulseViewModel
import com.example.ui.components.AppIconBadge
import com.example.ui.components.CustomDateRangeSheet
import com.example.ui.components.DateRangeDropdown
import com.example.ui.components.DateStepNavigator
import com.example.ui.components.SelectedBarReadoutPill
import com.example.ui.components.UsagePillBarChartWithYAxis
import com.example.ui.components.accentColorFor
import com.example.ui.components.bentoShadow
import com.example.ui.components.chartSwipeDateNavigator
import com.example.ui.components.pastelColorFor
import com.example.ui.components.pastelMeshBackground
import com.example.ui.theme.PulseMonoStyle

@Composable
fun AppDetailScreen(
    packageName: String,
    uiState: PulseUiState,
    appCharts: Map<String, Pair<YAxisScale, List<UsageChartBar>>>,
    selectedRange: DateRangeSelection,
    onEnsureAppChart: (String) -> Unit,
    onSelectPreset: (DateRangePreset) -> Unit,
    onShiftDate: (Int) -> Unit,
    onSelectCustomRange: (DayDate, DayDate) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToInsights: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCalendarSheet by remember { mutableStateOf(false) }

    val readyState = uiState as? PulseUiState.Ready
    val appSummary = readyState?.snapshot?.apps?.firstOrNull { it.packageName == packageName }
    val resolvedChart = readyState?.let {
        appCharts[PulseViewModel.appChartKey(it.transitionKey, packageName)]
    }

    LaunchedEffect(packageName, readyState?.transitionKey, resolvedChart == null) {
        if (readyState != null && resolvedChart == null) {
            onEnsureAppChart(packageName)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.bentoShadow(shape = CircleShape, elevation = 8.dp)
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("back_to_overview_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back_to_overview),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (appSummary != null) {
                        AppIconBadge(
                            appIcon = appSummary.appIcon,
                            appName = appSummary.appName,
                            categoryLabel = appSummary.categoryLabel,
                            tone = appSummary.pastelTone,
                            size = 40.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appSummary.appName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${appSummary.categoryLabel} • ${appSummary.sharePercent}% share",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = UsageStatsAnalyzer.formatPackageFallback(packageName),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                DateRangeDropdown(
                    selectedRange = selectedRange,
                    onSelectPreset = onSelectPreset,
                    onOpenCustomCalendar = { showCalendarSheet = true }
                )
            }

            if (readyState == null || appSummary == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (readyState != null) {
                            DateStepNavigator(
                                dateLabel = readyState.snapshot.prominentDateLabel,
                                canStepForward = readyState.snapshot.canStepForward,
                                onStepBackward = { onShiftDate(-1) },
                                onStepForward = { onShiftDate(1) },
                                onOpenCalendar = { showCalendarSheet = true }
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .bentoShadow(elevation = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No usage in this range",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Try selecting a wider date window above to view activity for this app.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                AppDetailBody(
                    readyState = readyState,
                    app = appSummary,
                    resolvedChart = resolvedChart,
                    onShiftDate = onShiftDate,
                    onOpenCustomCalendar = { showCalendarSheet = true },
                    onNavigateToInsights = onNavigateToInsights
                )
            }
        }
    }

    if (showCalendarSheet) {
        val today = remember { DayDate.today() }
        val (initStart, initEnd) = when (selectedRange) {
            is DateRangeSelection.Custom -> selectedRange.startDate to selectedRange.endDate
            is DateRangeSelection.Preset -> {
                val days = UsageStatsAnalyzer.resolveDateRange(selectedRange, today)
                days.first() to days.last()
            }
        }
        CustomDateRangeSheet(
            initialStart = initStart,
            initialEnd = initEnd,
            onDismiss = { showCalendarSheet = false },
            onApply = { start, end ->
                showCalendarSheet = false
                onSelectCustomRange(start, end)
            }
        )
    }
}

@Composable
private fun AppDetailBody(
    readyState: PulseUiState.Ready,
    app: AppUsageSummary,
    resolvedChart: Pair<YAxisScale, List<UsageChartBar>>?,
    onShiftDate: (Int) -> Unit,
    onOpenCustomCalendar: () -> Unit,
    onNavigateToInsights: () -> Unit
) {
    val snapshot = readyState.snapshot

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "detail_date_nav") {
            DateStepNavigator(
                dateLabel = snapshot.prominentDateLabel,
                canStepForward = snapshot.canStepForward,
                onStepBackward = { onShiftDate(-1) },
                onStepForward = { onShiftDate(1) },
                onOpenCalendar = onOpenCustomCalendar
            )
        }

        // Animated Hero App Usage Pastel Card with Y-axis & Swipe Gestures
        item(key = "app_hero_card") {
            AnimatedContent(
                targetState = Triple(readyState, app, resolvedChart),
                contentKey = { "${it.first.transitionKey}_${it.second.packageName}" },
                transitionSpec = {
                    val dir = targetState.first.transitionDirection
                    when {
                        dir < 0 -> (slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(180)))
                        dir > 0 -> (slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(180)))
                        else -> (slideInVertically(tween(260)) { it / 8 } + fadeIn(tween(240))) togetherWith
                            (slideOutVertically(tween(180)) { -it / 10 } + fadeOut(tween(160)))
                    }
                },
                label = "appHeroTransition"
            ) { (animatedReady, animatedApp, animatedChart) ->
                AppHeroChartCard(
                    app = animatedApp,
                    chartScale = animatedChart?.first ?: animatedApp.yAxisScale,
                    chartBars = animatedChart?.second ?: animatedApp.chartBars,
                    canStepForward = animatedReady.snapshot.canStepForward,
                    onShiftDate = onShiftDate
                )
            }
        }

        // Pastel Bento Grid for Specific In-App Usage (Screen signal vs By length)
        item(key = "app_behavior_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "How you use ${app.appName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val isScreenSignal = app.behaviorSourceLabel == stringResource(R.string.source_screen_signal)
                    Surface(
                        shape = CircleShape,
                        color = if (isScreenSignal) {
                            pastelColorFor(app.pastelTone)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.testTag("behavior_source_badge")
                    ) {
                        Text(
                            text = app.behaviorSourceLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isScreenSignal) {
                                accentColorFor(app.pastelTone)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                val modes = app.behaviorModes
                if (modes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        modes.chunked(2).forEach { rowModes ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowModes.forEach { mode ->
                                    BehaviorModeBentoCard(
                                        mode = mode,
                                        icon = iconForModeTitle(mode.title),
                                        showSourceTag = modes.any { it.sourceLabel != app.behaviorSourceLabel },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                                if (rowModes.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Behavioral Callout Card
        item(key = "habit_callout") {
            val calloutShape = RoundedCornerShape(26.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bentoShadow(shape = calloutShape, elevation = 10.dp)
                    .clip(calloutShape)
                    .clickable(onClick = onNavigateToInsights)
                    .testTag("app_habit_callout"),
                shape = calloutShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.habit_pattern),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.full_insights),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = app.habitInsight,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun AppHeroChartCard(
    app: AppUsageSummary,
    chartScale: YAxisScale?,
    chartBars: List<UsageChartBar>,
    canStepForward: Boolean,
    onShiftDate: (Int) -> Unit
) {
    var selectedBarId by remember(chartBars) {
        val peak = chartBars.maxByOrNull { it.durationMs } ?: chartBars.lastOrNull()
        mutableStateOf(peak?.id)
    }
    LaunchedEffect(chartBars) {
        val peak = chartBars.maxByOrNull { it.durationMs } ?: chartBars.lastOrNull()
        selectedBarId = peak?.id
    }
    val activeBar = chartBars.firstOrNull { it.id == selectedBarId } ?: chartBars.lastOrNull()

    val heroShape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .chartSwipeDateNavigator(
                canStepForward = canStepForward,
                onShiftDate = onShiftDate
            )
            .bentoShadow(shape = heroShape, elevation = 12.dp)
            .pastelMeshBackground(
                baseColor = pastelColorFor(app.pastelTone),
                accentGlow = accentColorFor(app.pastelTone),
                shape = heroShape
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Total ${app.appName} Time",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = UsageStatsAnalyzer.formatDurationCompact(app.totalDurationMs),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = app.pickupsPerDay,
                    style = PulseMonoStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Avg ${UsageStatsAnalyzer.formatDurationCompact(app.avgSessionDurationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${app.sessionCount} ${if (app.sessionCount == 1) "session" else "sessions"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SelectedBarReadoutPill(
                        bar = activeBar,
                        accentColor = accentColorFor(app.pastelTone)
                    )
                }

                if (chartScale != null && chartBars.isNotEmpty()) {
                    UsagePillBarChartWithYAxis(
                        yAxisScale = chartScale,
                        bars = chartBars,
                        selectedBarId = selectedBarId,
                        onSelectBar = { selectedBarId = it.id },
                        chartPlotHeight = 114.dp
                    )
                } else {
                    Spacer(modifier = Modifier.fillMaxWidth().height(134.dp))
                }
            }
        }
    }
}

private fun iconForModeTitle(title: String): androidx.compose.ui.graphics.vector.ImageVector {
    val lower = title.lowercase()
    return when {
        lower.contains("reel") -> Icons.Filled.Movie
        lower.contains("short") || lower.contains("quick") -> Icons.Filled.Bolt
        lower.contains("stor") || lower.contains("status") -> Icons.Filled.AmpStories
        lower.contains("direct") || lower.contains("message") -> Icons.AutoMirrored.Filled.Send
        lower.contains("chat") -> Icons.Filled.Forum
        lower.contains("inbox") -> Icons.Filled.MarkChatUnread
        lower.contains("voice") || lower.contains("call") -> Icons.Filled.Call
        lower.contains("long-form") -> Icons.Filled.SmartDisplay
        lower.contains("long") -> Icons.Filled.HourglassTop
        lower.contains("medium") -> Icons.Filled.Timer
        lower.contains("feed") -> Icons.Filled.Subscriptions
        lower.contains("explore") -> Icons.Filled.Explore
        lower.contains("night") -> Icons.Filled.Bedtime
        else -> Icons.Filled.Timer
    }
}

@Composable
private fun BehaviorModeBentoCard(
    mode: AppBehaviorMode,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    showSourceTag: Boolean,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(26.dp)
    val accent = accentColorFor(mode.tone)
    val bg = pastelColorFor(mode.tone)

    Column(
        modifier = modifier
            .bentoShadow(shape = cardShape, elevation = 10.dp)
            .clip(cardShape)
            .background(bg)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = "${mode.percentage}%",
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }

        Column(
            modifier = Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = mode.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = UsageStatsAnalyzer.formatDurationCompact(mode.durationMs),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showSourceTag) {
                Text(
                    text = mode.sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
