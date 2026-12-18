package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UsageStatsAnalyzer
import com.example.model.ActionableNudgeItem
import com.example.model.BehavioralInsightsSummary
import com.example.model.DateRangePreset
import com.example.model.DateRangeSelection
import com.example.model.DayDate
import com.example.model.HabitLoopItem
import com.example.model.SpotlightComparisonItem
import com.example.model.UsageChartBar
import com.example.ui.PulseUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.CustomDateRangeSheet
import com.example.ui.components.DateRangeDropdown
import com.example.ui.components.DateStepNavigator
import com.example.ui.components.PulseTopHeader
import com.example.ui.components.SelectedBarReadoutPill
import com.example.ui.components.UsagePermissionCard
import com.example.ui.components.UsagePillBarChartWithYAxis
import com.example.ui.components.accentColorFor
import com.example.ui.components.bentoShadow
import com.example.ui.components.pastelColorFor
import com.example.ui.components.pastelMeshBackground
import com.example.ui.theme.LocalPulseColors
import com.example.ui.theme.PulseMonoStyle

@Composable
fun BehavioralInsightsScreen(
    uiState: PulseUiState,
    selectedRange: DateRangeSelection,
    onSelectPreset: (DateRangePreset) -> Unit,
    onShiftDate: (Int) -> Unit,
    onSelectCustomRange: (DayDate, DayDate) -> Unit,
    onGrantUsageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateToAppDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseColors = LocalPulseColors.current
    val readyState = uiState as? PulseUiState.Ready
    val insights = readyState?.snapshot?.insights
    var showCalendarSheet by remember { mutableStateOf(false) }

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
            PulseTopHeader(
                trailingContent = {
                    DateRangeDropdown(
                        selectedRange = selectedRange,
                        onSelectPreset = onSelectPreset,
                        onOpenCustomCalendar = { showCalendarSheet = true }
                    )
                }
            )

            when (uiState) {
                is PulseUiState.PermissionRequired, is PulseUiState.Error -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        item {
                            UsagePermissionCard(
                                onGrantClick = onGrantUsageAccess,
                                onRefreshClick = onRefresh
                            )
                        }
                    }
                }

                is PulseUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is PulseUiState.Ready -> {
                    InsightsReadyBody(
                        readyState = uiState,
                        onShiftDate = onShiftDate,
                        onOpenCustomCalendar = { showCalendarSheet = true },
                        onNavigateToAppDetail = onNavigateToAppDetail
                    )
                }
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
private fun InsightsReadyBody(
    readyState: PulseUiState.Ready,
    onShiftDate: (Int) -> Unit,
    onOpenCustomCalendar: () -> Unit,
    onNavigateToAppDetail: (String) -> Unit
) {
    val snapshot = readyState.snapshot
    val insights = snapshot.insights
    val pulseColors = LocalPulseColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "insights_date_nav") {
            DateStepNavigator(
                dateLabel = snapshot.prominentDateLabel,
                canStepForward = snapshot.canStepForward,
                onStepBackward = { onShiftDate(-1) },
                onStepForward = { onShiftDate(1) },
                onOpenCalendar = onOpenCustomCalendar
            )
        }

        // SECTION 1: Habit Diagnosis Hero Card
        item(key = "habit_diagnosis") {
            AnimatedContent(
                targetState = readyState,
                contentKey = { it.transitionKey },
                transitionSpec = {
                    (slideInVertically(tween(240)) { it / 10 } + fadeIn(tween(220))) togetherWith
                        (slideOutVertically(tween(180)) { -it / 10 } + fadeOut(tween(160)))
                },
                label = "insightsHeroTransition"
            ) { state ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HabitDiagnosisHeroCard(insights = state.snapshot.insights)
                    LongestBreakCard(insights = state.snapshot.insights)
                }
            }
        }

        // SECTION 2: Actionable Experiments / What to Change
        item(key = "actionable_nudges") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "What to adjust",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Top suggestions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    insights.nudges.forEach { nudge ->
                        ActionableNudgeCard(nudge = nudge)
                    }
                }
            }
        }

        // SECTION 3: Peak Hours (Time-of-day blocks with Y-Axis)
        item(key = "time_windows_chart") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Peak hours",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = pulseColors.peachTint
                    ) {
                        Text(
                            text = insights.peakWindowLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                TimeWindowsChartCard(insights = insights)
            }
        }

        // SECTION 4: Key Apps Breakdown
        if (insights.spotlightComparisons.isNotEmpty()) {
            item(key = "spotlight_habits") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Instagram, WhatsApp & YouTube",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val cardShape = RoundedCornerShape(26.dp)
                    Surface(
                        shape = cardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bentoShadow(shape = cardShape, elevation = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            insights.spotlightComparisons.forEach { item ->
                                SpotlightComparisonRow(
                                    item = item,
                                    onClick = { onNavigateToAppDetail(item.packageName) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // SECTION 5: App Switches
        item(key = "habit_loops") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "App switches",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val cardShape = RoundedCornerShape(26.dp)
                Surface(
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bentoShadow(shape = cardShape, elevation = 10.dp)
                ) {
                    if (insights.habitLoops.isEmpty()) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(pulseColors.mintTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Repeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "No rapid switches yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Switches under 90s appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            insights.habitLoops.forEach { loop ->
                                HabitLoopRow(loop = loop)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitDiagnosisHeroCard(insights: BehavioralInsightsSummary) {
    val pulseColors = LocalPulseColors.current
    val heroShape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bentoShadow(shape = heroShape, elevation = 12.dp)
            .pastelMeshBackground(
                baseColor = pulseColors.lavenderTint,
                accentGlow = MaterialTheme.colorScheme.primaryContainer,
                shape = heroShape
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.bentoShadow(shape = CircleShape, elevation = 6.dp)
            ) {
                Text(
                    text = "HABIT SUMMARY",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                    .size(36.dp)
                    .bentoShadow(shape = CircleShape, elevation = 6.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = insights.headline,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = insights.summaryBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = insights.quickGlanceValue,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = insights.quickGlanceLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = insights.deepFocusValue,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = insights.deepFocusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LongestBreakCard(insights: BehavioralInsightsSummary) {
    val pulseColors = LocalPulseColors.current
    val cardShape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bentoShadow(shape = cardShape, elevation = 10.dp)
            .pastelMeshBackground(
                baseColor = pulseColors.mintTint,
                accentGlow = MaterialTheme.colorScheme.tertiaryContainer,
                shape = cardShape
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.longest_break),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (insights.longestBreakDayLabel.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Text(
                            text = insights.longestBreakDayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                    .size(32.dp)
                    .bentoShadow(shape = CircleShape, elevation = 4.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        val summaryText = if (insights.longestBreakDayLabel.isNotEmpty()) {
            "${insights.longestBreakValue} • ${insights.longestBreakWindowLabel}"
        } else {
            insights.longestBreakWindowLabel
        }
        Text(
            text = summaryText,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TimeWindowsChartCard(insights: BehavioralInsightsSummary) {
    val windowBars = remember(insights.timeWindows) {
        insights.timeWindows.map { w ->
            UsageChartBar(
                id = w.label,
                label = w.label,
                showXAxisLabel = true,
                rangeTitle = "${w.label} • ${w.sublabel}",
                durationMs = w.durationMs,
                heightFraction = w.heightFraction,
                pillCount = w.pillCount,
                tone = w.tone
            )
        }
    }
    var selectedBarId by remember(windowBars) {
        val peak = windowBars.maxByOrNull { it.durationMs } ?: windowBars.firstOrNull()
        mutableStateOf(peak?.id)
    }
    LaunchedEffect(windowBars) {
        val peak = windowBars.maxByOrNull { it.durationMs } ?: windowBars.firstOrNull()
        selectedBarId = peak?.id
    }
    val activeBar = windowBars.firstOrNull { it.id == selectedBarId } ?: windowBars.firstOrNull()
    val activeWindow = insights.timeWindows.firstOrNull { it.label == activeBar?.id }

    val cardShape = RoundedCornerShape(26.dp)
    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .bentoShadow(shape = cardShape, elevation = 10.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = insights.peakWindowDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                        SelectedBarReadoutPill(bar = activeBar)
                        if (activeWindow != null && activeWindow.durationMs > 0L) {
                            Text(
                                text = activeWindow.topAppName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    UsagePillBarChartWithYAxis(
                        yAxisScale = insights.windowYAxisScale,
                        bars = windowBars,
                        selectedBarId = selectedBarId,
                        onSelectBar = { selectedBarId = it.id },
                        chartPlotHeight = 108.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionableNudgeCard(nudge: ActionableNudgeItem) {
    val cardShape = RoundedCornerShape(24.dp)
    val bg = pastelColorFor(nudge.tone)
    val accent = accentColorFor(nudge.tone)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bentoShadow(shape = cardShape, elevation = 8.dp)
            .clip(cardShape)
            .background(bg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lightbulb,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = nudge.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Text(
                    text = nudge.impactBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Text(
            text = nudge.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SpotlightComparisonRow(
    item: SpotlightComparisonItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppIconBadge(
            appIcon = item.appIcon,
            appName = item.appName,
            categoryLabel = item.appName,
            tone = item.tone,
            size = 38.dp
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = UsageStatsAnalyzer.formatDurationCompact(item.totalDurationMs),
                    style = PulseMonoStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = item.summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = "Open ${item.appName} details",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun HabitLoopRow(loop: HabitLoopItem) {
    val bgTint = pastelColorFor(loop.tone)
    val accent = accentColorFor(loop.tone)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(bgTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Repeat,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${loop.fromApp} → ${loop.toApp}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = loop.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.size(8.dp))
        Surface(
            shape = CircleShape,
            color = bgTint
        ) {
            Text(
                text = loop.countPerDayLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
