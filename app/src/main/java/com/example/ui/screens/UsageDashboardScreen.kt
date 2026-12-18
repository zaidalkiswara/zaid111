package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.model.AppUsageSummary
import com.example.model.DateRangePreset
import com.example.model.DateRangeSelection
import com.example.model.DayDate
import com.example.model.PastelTone
import com.example.model.UsageDashboardSnapshot
import com.example.ui.PulseUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.CustomDateRangeSheet
import com.example.ui.components.DateRangeDropdown
import com.example.ui.components.DateStepNavigator
import com.example.ui.components.PulseTopHeader
import com.example.ui.components.SelectedBarReadoutPill
import com.example.ui.components.UsagePillBarChartWithYAxis
import com.example.ui.components.UsagePermissionCard
import com.example.ui.components.accentColorFor
import com.example.ui.components.bentoShadow
import com.example.ui.components.chartSwipeDateNavigator
import com.example.ui.components.pastelColorFor
import com.example.ui.components.pastelMeshBackground
import com.example.ui.theme.LocalPulseColors
import com.example.ui.theme.PulseMonoStyle

@Composable
fun UsageDashboardScreen(
    uiState: PulseUiState,
    selectedRange: DateRangeSelection,
    onSelectPreset: (DateRangePreset) -> Unit,
    onShiftDate: (Int) -> Unit,
    onSelectCustomRange: (DayDate, DayDate) -> Unit,
    onGrantUsageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateToInsights: () -> Unit,
    onNavigateToAppDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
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
                is PulseUiState.PermissionRequired -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Analyzing phone rhythm...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is PulseUiState.Error -> {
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

                is PulseUiState.Ready -> {
                    DashboardReadyContent(
                        readyState = uiState,
                        onShiftDate = onShiftDate,
                        onOpenCustomCalendar = { showCalendarSheet = true },
                        onNavigateToInsights = onNavigateToInsights,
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
private fun DashboardReadyContent(
    readyState: PulseUiState.Ready,
    onShiftDate: (Int) -> Unit,
    onOpenCustomCalendar: () -> Unit,
    onNavigateToInsights: () -> Unit,
    onNavigateToAppDetail: (String) -> Unit
) {
    val snapshot = readyState.snapshot
    val pulseColors = LocalPulseColors.current
    var showAllApps by rememberSaveable { mutableStateOf(false) }

    val appLookup = remember(snapshot.apps) {
        snapshot.apps.associateBy { it.packageName }
    }
    val mostTimeApp = snapshot.mostTimeAppPackage?.let { appLookup[it] }
    val mostOpenedApp = snapshot.mostOpenedAppPackage?.let { appLookup[it] }
    val longestApp = snapshot.longestSessionPackage?.let { appLookup[it] }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Visible Date Step Navigator (< | Current Date | >)
        item(key = "date_step_navigator") {
            DateStepNavigator(
                dateLabel = snapshot.prominentDateLabel,
                canStepForward = snapshot.canStepForward,
                onStepBackward = { onShiftDate(-1) },
                onStepForward = { onShiftDate(1) },
                onOpenCalendar = onOpenCustomCalendar
            )
        }

        // 2. Animated Hero Screen Time Card with Y-Axis, Swipe Date Gestures & Chart
        item(key = "hero_card") {
            AnimatedContent(
                targetState = readyState,
                contentKey = { it.transitionKey },
                transitionSpec = {
                    val dir = targetState.transitionDirection
                    when {
                        dir < 0 -> (slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(180)))
                        dir > 0 -> (slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(180)))
                        else -> (slideInVertically(tween(260)) { it / 8 } + fadeIn(tween(240))) togetherWith
                            (slideOutVertically(tween(180)) { -it / 10 } + fadeOut(tween(160)))
                    }
                },
                label = "heroRangeTransition"
            ) { animatedState ->
                HeroScreenTimeCard(
                    snapshot = animatedState.snapshot,
                    onShiftDate = onShiftDate
                )
            }
        }

        // 4. Compact 2x2 Daily Pulse Bento Grid + Slim Night Wind-Down Strip
        item(key = "daily_pulse_bento") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.daily_pulse),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onNavigateToInsights)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("full_insights_link"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.full_insights),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                val pulseCardShape = RoundedCornerShape(22.dp)

                // Row 1: Most time + Most opened
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DailyPulseBentoCard(
                        title = stringResource(R.string.most_time),
                        subjectName = snapshot.mostTimeAppName,
                        metricValue = UsageStatsAnalyzer.formatDurationCompact(snapshot.mostTimeDurationMs),
                        detailText = snapshot.mostTimeShareLabel,
                        baseColor = pulseColors.peachTint,
                        accentGlow = MaterialTheme.colorScheme.secondaryContainer,
                        shape = pulseCardShape,
                        onClick = if (snapshot.mostTimeAppPackage != null) {
                            { snapshot.mostTimeAppPackage.let(onNavigateToAppDetail) }
                        } else null,
                        iconContent = {
                            DailyPulseAppOrCategoryIcon(
                                app = mostTimeApp,
                                fallbackIcon = Icons.Filled.HourglassTop,
                                fallbackTint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("daily_pulse_most_time")
                    )

                    DailyPulseBentoCard(
                        title = stringResource(R.string.most_opened),
                        subjectName = snapshot.mostOpenedAppName,
                        metricValue = "${snapshot.mostOpenedCount} ${if (snapshot.mostOpenedCount == 1) "open" else "opens"}",
                        detailText = snapshot.mostOpenedAvgLabel,
                        baseColor = pulseColors.mintTint,
                        accentGlow = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = pulseCardShape,
                        onClick = if (snapshot.mostOpenedAppPackage != null) {
                            { snapshot.mostOpenedAppPackage.let(onNavigateToAppDetail) }
                        } else null,
                        iconContent = {
                            DailyPulseAppOrCategoryIcon(
                                app = mostOpenedApp,
                                fallbackIcon = Icons.Filled.TouchApp,
                                fallbackTint = MaterialTheme.colorScheme.tertiary
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("daily_pulse_most_opened")
                    )
                }

                // Row 2: Longest + Peak hour / Peak day
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DailyPulseBentoCard(
                        title = stringResource(R.string.longest),
                        subjectName = longestApp?.appName ?: "No sessions",
                        metricValue = UsageStatsAnalyzer.formatDurationCompact(snapshot.longestSessionMs),
                        detailText = snapshot.longestSessionDetail,
                        baseColor = pulseColors.butterTint,
                        accentGlow = pulseColors.amber,
                        shape = pulseCardShape,
                        onClick = if (snapshot.longestSessionPackage != null) {
                            { snapshot.longestSessionPackage.let(onNavigateToAppDetail) }
                        } else null,
                        iconContent = {
                            DailyPulseAppOrCategoryIcon(
                                app = longestApp,
                                fallbackIcon = Icons.Filled.Timer,
                                fallbackTint = pulseColors.amber
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("daily_pulse_longest")
                    )

                    DailyPulseBentoCard(
                        title = snapshot.peakSlotTitle,
                        subjectName = snapshot.peakSlotLabel,
                        metricValue = UsageStatsAnalyzer.formatDurationCompact(snapshot.peakSlotDurationMs),
                        detailText = if (snapshot.peakSlotTitle == "Peak hour") "Single hour" else "Single day",
                        baseColor = pulseColors.lavenderTint,
                        accentGlow = MaterialTheme.colorScheme.primaryContainer,
                        shape = pulseCardShape,
                        onClick = null,
                        iconContent = {
                            DailyPulseCategoryCircle(
                                icon = Icons.Filled.Schedule,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 42.dp
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("daily_pulse_peak_slot")
                    )
                }

                // Slim Night wind-down strip underneath
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bentoShadow(shape = pulseCardShape, elevation = 8.dp)
                        .pastelMeshBackground(
                            baseColor = pulseColors.skyTint,
                            accentGlow = pulseColors.cyan,
                            shape = pulseCardShape
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        DailyPulseCategoryCircle(
                            icon = Icons.Filled.Bedtime,
                            tint = pulseColors.cyan,
                            size = 40.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.night_wind_down),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.night_wind_down_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "${snapshot.nightWindDownPercent}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 5. Unified Apps Used List (Top 5 by default with smooth expand/collapse)
        item(key = "apps_used_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.apps_used),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val subtitleText = when {
                        readyState.isRefreshing -> "Updating..."
                        !showAllApps && snapshot.apps.size > 5 -> "Top 5 of ${snapshot.apps.size}"
                        else -> stringResource(R.string.tap_for_breakdown)
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val appsCardShape = RoundedCornerShape(26.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bentoShadow(shape = appsCardShape, elevation = 10.dp),
                    shape = appsCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    if (snapshot.apps.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HourglassEmpty,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.usage_empty_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.usage_empty_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val visibleApps = if (showAllApps || snapshot.apps.size <= 5) {
                            snapshot.apps
                        } else {
                            snapshot.apps.take(5)
                        }

                        Column(
                            modifier = Modifier
                                .padding(12.dp)
                                .animateContentSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visibleApps.forEach { app ->
                                key(app.packageName) {
                                    AppUsageRow(
                                        app = app,
                                        onClick = { onNavigateToAppDetail(app.packageName) }
                                    )
                                }
                            }

                            if (snapshot.apps.size > 5) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .clickable { showAllApps = !showAllApps }
                                        .testTag("toggle_all_apps_button")
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (showAllApps) {
                                            stringResource(R.string.show_less)
                                        } else {
                                            stringResource(R.string.show_all_apps, snapshot.apps.size)
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Icon(
                                        imageVector = if (showAllApps) {
                                            Icons.Filled.KeyboardArrowUp
                                        } else {
                                            Icons.Filled.KeyboardArrowDown
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyPulseBentoCard(
    title: String,
    subjectName: String,
    metricValue: String,
    detailText: String,
    baseColor: androidx.compose.ui.graphics.Color,
    accentGlow: androidx.compose.ui.graphics.Color,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: (() -> Unit)?,
    iconContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .bentoShadow(shape = shape, elevation = 8.dp)
            .pastelMeshBackground(
                baseColor = baseColor,
                accentGlow = accentGlow,
                shape = shape
            )
            .let { baseModifier ->
                if (onClick != null) {
                    baseModifier.clickable(onClick = onClick)
                } else {
                    baseModifier
                }
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subjectName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            iconContent()
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = metricValue,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyPulseAppOrCategoryIcon(
    app: AppUsageSummary?,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
    fallbackTint: androidx.compose.ui.graphics.Color,
    size: androidx.compose.ui.unit.Dp = 42.dp
) {
    if (app?.appIcon != null) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
            modifier = Modifier.size(size)
        ) {
            Box(contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(
                    bitmap = app.appIcon,
                    contentDescription = app.appName,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .size(size * 0.74f)
                        .clip(CircleShape)
                )
            }
        }
    } else {
        DailyPulseCategoryCircle(icon = fallbackIcon, tint = fallbackTint, size = size)
    }
}

@Composable
private fun DailyPulseCategoryCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    size: androidx.compose.ui.unit.Dp = 42.dp
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
private fun HeroScreenTimeCard(
    snapshot: UsageDashboardSnapshot,
    onShiftDate: (Int) -> Unit
) {
    val pulseColors = LocalPulseColors.current
    var showDeltaExplanation by remember(snapshot.deltaDetailExplanation) { mutableStateOf(false) }
    var selectedBarId by remember(snapshot.chartBars) {
        val peak = snapshot.chartBars.maxByOrNull { it.durationMs } ?: snapshot.chartBars.lastOrNull()
        mutableStateOf(peak?.id)
    }
    LaunchedEffect(snapshot.chartBars) {
        val peak = snapshot.chartBars.maxByOrNull { it.durationMs } ?: snapshot.chartBars.lastOrNull()
        selectedBarId = peak?.id
    }
    val activeBar = snapshot.chartBars.firstOrNull { it.id == selectedBarId } ?: snapshot.chartBars.lastOrNull()

    val heroShape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .chartSwipeDateNavigator(
                canStepForward = snapshot.canStepForward,
                onShiftDate = onShiftDate
            )
            .bentoShadow(shape = heroShape, elevation = 12.dp)
            .pastelMeshBackground(
                baseColor = pulseColors.lavenderTint,
                accentGlow = MaterialTheme.colorScheme.primaryContainer,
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
                    text = snapshot.eyebrow,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = UsageStatsAnalyzer.formatDurationCompact(snapshot.totalDurationMs),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = snapshot.secondarySummaryLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }

            Box(contentAlignment = Alignment.CenterEnd) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { showDeltaExplanation = true }
                        .testTag("delta_badge_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.bentoShadow(shape = CircleShape, elevation = 6.dp)
                    ) {
                        Text(
                            text = snapshot.deltaBadgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (snapshot.deltaIsPositiveImprovement) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showDeltaExplanation,
                    onDismissRequest = { showDeltaExplanation = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Comparison details",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = snapshot.deltaDetailExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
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
                        text = snapshot.chartModeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnimatedVisibility(
                        visible = activeBar != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        SelectedBarReadoutPill(bar = activeBar)
                    }
                }

                UsagePillBarChartWithYAxis(
                    yAxisScale = snapshot.yAxisScale,
                    bars = snapshot.chartBars,
                    selectedBarId = selectedBarId,
                    onSelectBar = { bar -> selectedBarId = bar.id }
                )
            }
        }
    }
}

@Composable
private fun AppUsageRow(
    app: AppUsageSummary,
    onClick: () -> Unit
) {
    val pulseColors = LocalPulseColors.current
    val accentColor = accentColorFor(app.pastelTone)
    val spotlightTint = pastelColorFor(app.pastelTone)
    val barFillColor = when (app.pastelTone) {
        PastelTone.MINT -> MaterialTheme.colorScheme.tertiaryContainer
        PastelTone.PEACH -> MaterialTheme.colorScheme.secondaryContainer
        PastelTone.BUTTER -> pulseColors.amber
        PastelTone.LAVENDER -> MaterialTheme.colorScheme.primaryContainer
        PastelTone.SKY -> pulseColors.cyan
    }

    val containerColor = if (app.isSpotlightApp) {
        spotlightTint.copy(alpha = if (pulseColors.isDark) 0.62f else 0.52f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val rowBorder = if (app.isSpotlightApp) {
        BorderStroke(1.dp, accentColor.copy(alpha = 0.28f))
    } else {
        null
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = rowBorder,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("app_row_${app.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconBadge(
                appIcon = app.appIcon,
                appName = app.appName,
                categoryLabel = app.categoryLabel,
                tone = app.pastelTone,
                size = 42.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.isSpotlightApp) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                    alpha = if (pulseColors.isDark) 0.85f else 0.92f
                                )
                            ) {
                                Text(
                                    text = "In-app",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = UsageStatsAnalyzer.formatDurationCompact(app.totalDurationMs),
                        style = PulseMonoStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (app.isSpotlightApp) {
                    Text(
                        text = app.spotlightSummaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (app.isSpotlightApp) {
                                MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        )
                ) {
                    if (app.relativeProgress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(app.relativeProgress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(barFillColor)
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "View ${app.appName} details",
                tint = if (app.isSpotlightApp) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
