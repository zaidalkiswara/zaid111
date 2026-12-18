package com.example.data

import com.example.model.ActionableNudgeItem
import com.example.model.AppBehaviorMode
import com.example.model.AppUsageSummary
import com.example.model.BarTone
import com.example.model.BehavioralInsightsSummary
import com.example.model.DateRangePreset
import com.example.model.DateRangeSelection
import com.example.model.DayDate
import com.example.model.HabitLoopItem
import com.example.model.PastelTone
import com.example.model.SpotlightComparisonItem
import com.example.model.TimeWindowBreakdown
import com.example.model.UsageChartBar
import com.example.model.UsageDashboardSnapshot
import com.example.model.YAxisScale
import com.example.model.YAxisTick
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class RawUsageEvent(
    val packageName: String,
    val eventType: Int,
    val timestampMs: Long,
    val className: String? = null
)

data class AppMetadata(
    val packageName: String,
    val appName: String,
    val categoryLabel: String,
    val isIntentionalCategory: Boolean,
    val pastelTone: PastelTone
)

data class AppSession(
    val packageName: String,
    val startMs: Long,
    val endMs: Long,
    val openedAfterUnlock: Boolean,
    val activityClasses: Set<String> = emptySet()
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class ParsedUsagePeriod(
    val sessions: List<AppSession>,
    val pickupTimestampsMs: List<Long>
)

object UsageStatsAnalyzer {

    const val EVENT_ACTIVITY_RESUMED = 1
    const val EVENT_ACTIVITY_PAUSED = 2
    const val EVENT_SCREEN_INTERACTIVE = 15
    const val EVENT_SCREEN_NON_INTERACTIVE = 16
    const val EVENT_KEYGUARD_HIDDEN = 18
    const val EVENT_ACTIVITY_STOPPED = 23
    const val EVENT_DEVICE_SHUTDOWN = 26

    const val PKG_WHATSAPP = "com.whatsapp"
    const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val PKG_INSTAGRAM = "com.instagram.android"
    const val PKG_YOUTUBE = "com.google.android.youtube"

    val SPOTLIGHT_CORE_PACKAGES = listOf(PKG_WHATSAPP, PKG_INSTAGRAM, PKG_YOUTUBE)

    const val MIN_SESSION_MS = 1_500L
    private const val MAX_TAIL_SESSION_MS = 2 * 60 * 60 * 1_000L
    private const val QUICK_CHECK_THRESHOLD_MS = 45_000L
    private const val DEEP_SESSION_THRESHOLD_MS = 5 * 60 * 1_000L
    private const val POST_UNLOCK_WINDOW_MS = 20_000L
    private const val MIN_COMPARISON_BASE_MS = 15 * 60_000L

    fun isSpotlightPackage(packageName: String): Boolean =
        packageName == PKG_WHATSAPP ||
            packageName == PKG_WHATSAPP_BUSINESS ||
            packageName == PKG_INSTAGRAM ||
            packageName == PKG_YOUTUBE

    fun parseEvents(
        events: List<RawUsageEvent>,
        windowStartMs: Long,
        windowEndMs: Long,
        ignoredPackages: Set<String>
    ): ParsedUsagePeriod {
        val sorted = events.sortedBy { it.timestampMs }
        val sessions = mutableListOf<AppSession>()
        val pickups = mutableListOf<Long>()

        var activePkg: String? = null
        var activeStartMs = 0L
        var activeOpenedAfterUnlock = false
        val activeClasses = mutableSetOf<String>()
        var lastWakeMs = Long.MIN_VALUE / 2
        var lastPickupRecordedMs = Long.MIN_VALUE / 2

        fun closeActive(endTimestamp: Long) {
            val pkg = activePkg ?: return
            val clampedStart = max(activeStartMs, windowStartMs)
            val clampedEnd = min(endTimestamp, windowEndMs)
            if (clampedEnd > clampedStart && (clampedEnd - clampedStart) >= MIN_SESSION_MS) {
                sessions += AppSession(
                    packageName = pkg,
                    startMs = clampedStart,
                    endMs = clampedEnd,
                    openedAfterUnlock = activeOpenedAfterUnlock,
                    activityClasses = activeClasses.toSet()
                )
            }
            activePkg = null
            activeClasses.clear()
        }

        for (event in sorted) {
            val ts = event.timestampMs
            when (event.eventType) {
                EVENT_SCREEN_INTERACTIVE, EVENT_KEYGUARD_HIDDEN -> {
                    lastWakeMs = ts
                    if (ts in windowStartMs..windowEndMs && ts - lastPickupRecordedMs >= 3_000L) {
                        pickups += ts
                        lastPickupRecordedMs = ts
                    }
                }

                EVENT_SCREEN_NON_INTERACTIVE, EVENT_DEVICE_SHUTDOWN -> {
                    closeActive(ts)
                }

                EVENT_ACTIVITY_RESUMED -> {
                    if (event.packageName in ignoredPackages) {
                        closeActive(ts)
                        continue
                    }
                    if (activePkg != null && activePkg != event.packageName) {
                        closeActive(ts)
                    }
                    if (activePkg != event.packageName) {
                        activePkg = event.packageName
                        activeStartMs = ts
                        activeOpenedAfterUnlock = (ts - lastWakeMs) in 0L..POST_UNLOCK_WINDOW_MS
                        activeClasses.clear()
                    }
                    event.className?.takeIf { it.isNotBlank() }?.let { activeClasses += it }
                }

                EVENT_ACTIVITY_PAUSED, EVENT_ACTIVITY_STOPPED -> {
                    if (activePkg == event.packageName) {
                        closeActive(ts)
                    }
                }
            }
        }

        if (activePkg != null) {
            val cappedEnd = min(windowEndMs, activeStartMs + MAX_TAIL_SESSION_MS)
            closeActive(cappedEnd)
        }

        val finalPickups = if (pickups.isEmpty() && sessions.isNotEmpty()) {
            val inferred = mutableListOf<Long>()
            var lastSessionEnd = Long.MIN_VALUE / 2
            for (session in sessions) {
                if (session.startMs - lastSessionEnd >= 15_000L) {
                    inferred += session.startMs
                }
                lastSessionEnd = session.endMs
            }
            inferred
        } else {
            pickups
        }

        return ParsedUsagePeriod(
            sessions = sessions,
            pickupTimestampsMs = finalPickups
        )
    }

    fun resolveDateRange(selection: DateRangeSelection, today: DayDate = DayDate.today()): List<DayDate> {
        return when (selection) {
            is DateRangeSelection.Preset -> {
                val anchor = if (selection.anchorEndDate > today) today else selection.anchorEndDate
                val count = when (selection.preset) {
                    DateRangePreset.ONE_DAY -> 1
                    DateRangePreset.TWO_DAYS -> 2
                    DateRangePreset.THREE_DAYS -> 3
                    DateRangePreset.FIVE_DAYS -> 5
                    DateRangePreset.ONE_WEEK -> 7
                    DateRangePreset.CUSTOM -> 7
                }
                (count - 1 downTo 0).map { offset -> anchor.plusDays(-offset) }
            }

            is DateRangeSelection.Custom -> {
                val start = minOf(selection.startDate, selection.endDate)
                val end = maxOf(selection.startDate, selection.endDate)
                val result = mutableListOf<DayDate>()
                var cursor = start
                var guard = 0
                while (cursor <= end && guard < 31) {
                    result += cursor
                    cursor = cursor.plusDays(1)
                    guard++
                }
                if (result.isEmpty()) listOf(today) else result
            }
        }
    }

    fun computePreviousWindow(
        days: List<DayDate>,
        startMs: Long,
        endMs: Long
    ): Pair<Long, Long> {
        if (days.size == 1) {
            val selectedDay = days.first()
            val prevDay = selectedDay.plusDays(-1)
            val prevStartMs = prevDay.startOfDayMillis()
            val dayEndMs = selectedDay.endOfDayMillis()
            val prevEndMs = if (endMs < dayEndMs) {
                val elapsedInDayMs = (endMs - startMs).coerceAtLeast(0L)
                min(prevDay.endOfDayMillis(), prevStartMs + elapsedInDayMs)
            } else {
                prevDay.endOfDayMillis()
            }
            return prevStartMs to prevEndMs
        }
        val spanMs = (endMs - startMs).coerceAtLeast(3600_000L)
        return (startMs - spanMs) to startMs
    }

    fun computeYAxisScale(maxDurationMs: Long, isHourly: Boolean): YAxisScale {
        if (isHourly || maxDurationMs < 3600_000L) {
            val needMins = ceil((maxDurationMs * 1.08) / 60_000.0).toInt().coerceAtLeast(1)
            val topMins = when {
                needMins <= 15 -> 15
                needMins <= 30 -> 30
                needMins <= 45 -> 45
                else -> 60
            }
            val step = topMins / 3
            val ticks = listOf(3, 2, 1, 0).map { idx ->
                YAxisTick(
                    label = "${idx * step}m",
                    fractionFromBottom = idx / 3f
                )
            }
            return YAxisScale(topValueMs = topMins * 60_000L, ticks = ticks)
        }

        val needHours = ceil((maxDurationMs * 1.08) / 3600_000.0).toInt().coerceAtLeast(1)
        val topHours = when {
            needHours <= 3 -> 3
            needHours <= 6 -> 6
            needHours <= 9 -> 9
            needHours <= 12 -> 12
            needHours <= 15 -> 15
            needHours <= 18 -> 18
            else -> 24
        }
        val step = topHours / 3
        val ticks = listOf(3, 2, 1, 0).map { idx ->
            YAxisTick(
                label = "${idx * step}h",
                fractionFromBottom = idx / 3f
            )
        }
        return YAxisScale(topValueMs = topHours * 3600_000L, ticks = ticks)
    }

    fun buildDashboardSnapshot(
        selection: DateRangeSelection,
        days: List<DayDate>,
        currentPeriod: ParsedUsagePeriod,
        previousPeriod: ParsedUsagePeriod,
        metadataMap: Map<String, AppMetadata>,
        aggregateFallbackByPkg: Map<String, Long> = emptyMap(),
        today: DayDate = DayDate.today(),
        nowMs: Long = System.currentTimeMillis()
    ): UsageDashboardSnapshot {
        val sessions = reconcileWithAggregateFallback(currentPeriod.sessions, aggregateFallbackByPkg, days)
        val prevSessions = previousPeriod.sessions

        val totalMs = sessions.sumOf { it.durationMs }
        val prevTotalMs = prevSessions.sumOf { it.durationMs }
        val dayCount = days.size.coerceAtLeast(1)
        val isSingleDay = dayCount == 1
        val endDay = days.last()

        val eyebrow = when (selection.preset) {
            DateRangePreset.ONE_DAY -> if (endDay == today) "Today • 24h Breakdown" else "${endDay.dayOfWeekShort()} • 24h Breakdown"
            DateRangePreset.TWO_DAYS -> "2-Day Screen Time"
            DateRangePreset.THREE_DAYS -> "3-Day Screen Time"
            DateRangePreset.FIVE_DAYS -> "5-Day Screen Time"
            DateRangePreset.ONE_WEEK -> "Weekly Screen Time"
            DateRangePreset.CUSTOM -> "Custom (${dayCount} ${if (dayCount == 1) "Day" else "Days"})"
        }

        val headerRangeLabel = if (isSingleDay) {
            "${endDay.dayOfWeekShort()}, ${endDay.shortMonthDay()}"
        } else {
            "${days.first().shortMonthDay()} – ${endDay.shortMonthDay()}"
        }

        val prominentDateLabel = when {
            isSingleDay && endDay == today -> "Today • ${endDay.dayOfWeekShort()}, ${endDay.shortMonthDay()}"
            isSingleDay && endDay == today.plusDays(-1) -> "Yesterday • ${endDay.dayOfWeekShort()}, ${endDay.shortMonthDay()}"
            isSingleDay -> "${endDay.dayOfWeekShort()}, ${endDay.shortMonthDay()}"
            endDay == today -> "${days.first().shortMonthDay()} – Today"
            else -> "${days.first().shortMonthDay()} – ${endDay.shortMonthDay()}"
        }

        val secondarySummary = if (isSingleDay) {
            "${sessions.size} ${if (sessions.size == 1) "session" else "sessions"}"
        } else {
            "${formatDurationCompact(totalMs / dayCount)}/day"
        }

        val deltaResult = computeDeltaBadge(
            currentMs = totalMs,
            previousMs = prevTotalMs,
            preset = selection.preset,
            dayCount = dayCount,
            days = days,
            today = today,
            nowMs = nowMs
        )

        val (yAxisScale, chartBars) = buildChartWithYAxis(
            days = days,
            sessions = sessions,
            isSingleDay = isSingleDay,
            nowMs = nowMs
        )

        val totalPickups = currentPeriod.pickupTimestampsMs.size
        val pickupsPerDay = (totalPickups.toDouble() / dayCount).roundToInt()

        val cal = Calendar.getInstance()
        val nightMs = sessions.sumOf { overlapWithNightWindow(it.startMs, it.endMs, cal) }
        val nightPercent = if (totalMs > 0) ((nightMs * 100.0) / totalMs).roundToInt().coerceIn(0, 100) else 0

        val allApps = buildAppSummaries(
            sessions = sessions,
            days = days,
            totalScreenMs = totalMs,
            metadataMap = metadataMap,
            cal = cal
        )

        val mostTimeApp = allApps.firstOrNull { it.totalDurationMs > 0L }
        val mostTimeAppPackage = mostTimeApp?.packageName
        val mostTimeAppName = mostTimeApp?.appName ?: "No usage yet"
        val mostTimeDurationMs = mostTimeApp?.totalDurationMs ?: 0L
        val mostTimeShareLabel = if (mostTimeApp != null) {
            val scopeWord = if (isSingleDay && endDay == today) "today" else "total"
            "${mostTimeApp.sharePercent}% of $scopeWord"
        } else {
            "0% of total"
        }

        val mostOpenedApp = allApps
            .filter { it.sessionCount > 0 }
            .maxWithOrNull(compareBy<AppUsageSummary> { it.sessionCount }.thenBy { it.totalDurationMs })
        val mostOpenedAppPackage = mostOpenedApp?.packageName
        val mostOpenedAppName = mostOpenedApp?.appName ?: "No opens yet"
        val mostOpenedCount = mostOpenedApp?.sessionCount ?: 0
        val mostOpenedAvgLabel = if (mostOpenedApp != null) {
            "avg ${formatDurationCompact(mostOpenedApp.avgSessionDurationMs)} each"
        } else {
            "No sessions logged"
        }

        val longestSession = sessions.maxByOrNull { it.durationMs }
        val longestSessionPackage = longestSession?.packageName
        val longestSessionMs = longestSession?.durationMs ?: 0L
        val longestSessionDetail = if (longestSession != null) {
            val name = metadataMap[longestSession.packageName]?.appName
                ?: formatPackageFallback(longestSession.packageName)
            "$name • ${formatTimeOfDay(longestSession.startMs)}"
        } else {
            "No sessions yet"
        }

        val peakBar = chartBars.maxByOrNull { it.durationMs }?.takeIf { it.durationMs > 0L }
        val peakSlotTitle = if (isSingleDay) "Peak hour" else "Peak day"
        val peakSlotDurationMs = peakBar?.durationMs ?: 0L
        val peakSlotLabel = peakBar?.rangeTitle ?: "No activity"

        val longestBreak = computeDaytimeFocusStreak(sessions, days, nowMs)

        val insights = buildBehavioralInsights(
            days = days,
            headerRangeLabel = headerRangeLabel,
            sessions = sessions,
            pickupsPerDay = pickupsPerDay,
            longestBreak = longestBreak,
            today = today,
            metadataMap = metadataMap,
            allApps = allApps,
            nightPercent = nightPercent,
            nightMs = nightMs,
            cal = cal
        )

        return UsageDashboardSnapshot(
            eyebrow = eyebrow,
            headerRangeLabel = headerRangeLabel,
            prominentDateLabel = prominentDateLabel,
            canStepForward = selection.canStepForward(today),
            totalDurationMs = totalMs,
            secondarySummaryLabel = secondarySummary,
            deltaBadgeLabel = deltaResult.label,
            deltaIsPositiveImprovement = deltaResult.isPositiveImprovement,
            deltaDetailExplanation = deltaResult.detailExplanation,
            chartModeLabel = if (isSingleDay) "24h dots" else if (dayCount == 7) "Daily bars" else "${dayCount}-day bars",
            yAxisScale = yAxisScale,
            chartBars = chartBars,
            mostTimeAppPackage = mostTimeAppPackage,
            mostTimeAppName = mostTimeAppName,
            mostTimeDurationMs = mostTimeDurationMs,
            mostTimeShareLabel = mostTimeShareLabel,
            mostOpenedAppPackage = mostOpenedAppPackage,
            mostOpenedAppName = mostOpenedAppName,
            mostOpenedCount = mostOpenedCount,
            mostOpenedAvgLabel = mostOpenedAvgLabel,
            longestSessionPackage = longestSessionPackage,
            longestSessionMs = longestSessionMs,
            longestSessionDetail = longestSessionDetail,
            peakSlotTitle = peakSlotTitle,
            peakSlotLabel = peakSlotLabel,
            peakSlotDurationMs = peakSlotDurationMs,
            nightWindDownPercent = nightPercent,
            apps = allApps,
            insights = insights
        )
    }

    private fun reconcileWithAggregateFallback(
        eventSessions: List<AppSession>,
        aggregateFallbackByPkg: Map<String, Long>,
        days: List<DayDate>
    ): List<AppSession> {
        if (eventSessions.isNotEmpty() || aggregateFallbackByPkg.isEmpty()) return eventSessions
        val anchorDay = days.lastOrNull() ?: DayDate.today()
        val baseStart = anchorDay.startOfDayMillis() + 10 * 3600_000L
        return aggregateFallbackByPkg.entries
            .filter { it.value >= MIN_SESSION_MS }
            .sortedByDescending { it.value }
            .take(15)
            .mapIndexed { index, entry ->
                val start = baseStart + index * 30_000L
                AppSession(
                    packageName = entry.key,
                    startMs = start,
                    endMs = start + entry.value,
                    openedAfterUnlock = false
                )
            }
    }

    fun buildAppChart(
        packageName: String,
        days: List<DayDate>,
        currentPeriod: ParsedUsagePeriod,
        aggregateFallbackByPkg: Map<String, Long> = emptyMap(),
        nowMs: Long = System.currentTimeMillis()
    ): Pair<YAxisScale, List<UsageChartBar>> {
        val sessions = reconcileWithAggregateFallback(currentPeriod.sessions, aggregateFallbackByPkg, days)
            .filter { it.packageName == packageName }
        return buildChartWithYAxis(
            days = days,
            sessions = sessions,
            isSingleDay = days.size == 1,
            nowMs = nowMs
        )
    }

    private fun buildChartWithYAxis(
        days: List<DayDate>,
        sessions: List<AppSession>,
        isSingleDay: Boolean,
        nowMs: Long
    ): Pair<YAxisScale, List<UsageChartBar>> {
        if (isSingleDay) {
            val day = days.first()
            val dayStart = day.startOfDayMillis()
            val dayEndLimit = min(dayStart + 24 * 3600_000L, nowMs)
            val hourlyTotals = LongArray(24)
            if (dayEndLimit > dayStart) {
                for (session in sessions) {
                    val clampedStart = max(session.startMs, dayStart)
                    val clampedEnd = min(session.endMs, dayEndLimit)
                    if (clampedEnd <= clampedStart) continue
                    var hour = ((clampedStart - dayStart) / 3600_000L).toInt().coerceIn(0, 23)
                    var cursor = clampedStart
                    while (cursor < clampedEnd && hour < 24) {
                        val bucketEnd = min(dayStart + (hour + 1) * 3600_000L, clampedEnd)
                        if (bucketEnd > cursor) {
                            hourlyTotals[hour] += (bucketEnd - cursor)
                            cursor = bucketEnd
                        }
                        hour++
                    }
                }
            }
            val maxDur = hourlyTotals.maxOrNull() ?: 0L
            val scale = computeYAxisScale(maxDur, isHourly = true)
            val labeledHours = setOf(0, 4, 8, 12, 16, 20, 23)
            val bars = (0..23).map { hour ->
                val dur = hourlyTotals[hour]
                val fraction = (dur.toFloat() / scale.topValueMs.toFloat()).coerceIn(0f, 1f)
                val pills = if (dur <= 0L) 0 else (fraction * 10f).roundToInt().coerceIn(1, 10)
                val tone = when {
                    dur == maxDur && dur > 0L -> BarTone.SECONDARY
                    fraction < 0.38f && dur > 0L -> BarTone.TERTIARY
                    else -> BarTone.PRIMARY
                }
                UsageChartBar(
                    id = "hour_$hour",
                    label = formatHourShort(hour),
                    showXAxisLabel = hour in labeledHours,
                    rangeTitle = formatHourRange(hour),
                    durationMs = dur,
                    heightFraction = fraction,
                    pillCount = pills,
                    tone = tone
                )
            }
            return scale to bars
        }

        val displayDays = if (days.size > 7) days.takeLast(7) else days
        val durations = displayDays.map { day ->
            val dStart = day.startOfDayMillis()
            val dEnd = min(day.endOfDayMillis(), nowMs)
            if (dEnd <= dStart) 0L else sessions.sumOf { overlapMs(it.startMs, it.endMs, dStart, dEnd) }
        }
        val maxDur = durations.maxOrNull() ?: 0L
        val scale = computeYAxisScale(maxDur, isHourly = false)

        val bars = displayDays.mapIndexed { index, day ->
            val dur = durations[index]
            val fraction = (dur.toFloat() / scale.topValueMs.toFloat()).coerceIn(0f, 1f)
            val pills = if (dur <= 0L) 0 else (fraction * 10f).roundToInt().coerceIn(1, 10)
            val label = when {
                displayDays.size == 7 -> day.dayOfWeekShort()
                displayDays.size <= 3 -> "${day.dayOfWeekShort()} ${day.dayOfMonth}"
                else -> "D${day.dayOfMonth}"
            }
            val tone = when {
                dur == maxDur && dur > 0L -> BarTone.SECONDARY
                fraction < 0.45f && dur > 0L -> BarTone.TERTIARY
                else -> BarTone.PRIMARY
            }
            UsageChartBar(
                id = "day_${day.year}_${day.month}_${day.dayOfMonth}",
                label = label,
                showXAxisLabel = true,
                rangeTitle = "${day.dayOfWeekShort()}, ${day.shortMonthDay()}",
                durationMs = dur,
                heightFraction = fraction,
                pillCount = pills,
                tone = tone
            )
        }
        return scale to bars
    }

    data class LongestBreakWindow(
        val durationMs: Long = 0L,
        val day: DayDate? = null,
        val startMs: Long = 0L,
        val endMs: Long = 0L
    )

    internal fun computeDaytimeFocusStreak(
        sessions: List<AppSession>,
        days: List<DayDate>,
        nowMs: Long
    ): LongestBreakWindow {
        var best = LongestBreakWindow()
        for (day in days) {
            val dayStart = day.startOfDayMillis()
            val dayEnd = min(day.endOfDayMillis(), nowMs)
            if (dayEnd <= dayStart) continue

            val daySessions = sessions
                .filter { it.endMs > dayStart && it.startMs < dayEnd }
                .map { max(it.startMs, dayStart) to min(it.endMs, dayEnd) }
                .sortedBy { it.first }

            // Measure gaps ONLY after the first app session of each day so overnight sleep never counts.
            if (daySessions.isEmpty()) continue

            var cursor = daySessions.first().second
            for (i in 1 until daySessions.size) {
                val (sStart, sEnd) = daySessions[i]
                if (sStart > cursor) {
                    val gap = sStart - cursor
                    if (gap > best.durationMs) {
                        best = LongestBreakWindow(gap, day, cursor, sStart)
                    }
                }
                cursor = max(cursor, sEnd)
            }

            // Include trailing daytime break up to 10:00 PM (so evening sleep isn't counted).
            val tailLimit = min(dayStart + 22 * 3600_000L, dayEnd)
            if (tailLimit > cursor) {
                val tailGap = tailLimit - cursor
                if (tailGap > best.durationMs) {
                    best = LongestBreakWindow(tailGap, day, cursor, tailLimit)
                }
            }
        }
        return best
    }

    private fun buildAppSummaries(
        sessions: List<AppSession>,
        days: List<DayDate>,
        totalScreenMs: Long,
        metadataMap: Map<String, AppMetadata>,
        cal: Calendar = Calendar.getInstance()
    ): List<AppUsageSummary> {
        val grouped = sessions
            .groupBy { it.packageName }
            .filterValues { pkgSessions -> pkgSessions.sumOf { it.durationMs } > 0L }

        val dayCount = days.size.coerceAtLeast(1)
        val rawList = grouped.map { (pkg, pkgSessions) ->
            val meta = metadataMap[pkg]
            val appTotal = pkgSessions.sumOf { it.durationMs }
            val sessionCount = pkgSessions.size
            val avgSession = if (sessionCount > 0) appTotal / sessionCount else 0L
            val longest = pkgSessions.maxOfOrNull { it.durationMs } ?: 0L
            val lateNightMs = pkgSessions.sumOf { overlapWithNightWindow(it.startMs, it.endMs, cal) }
            val quickSessions = pkgSessions.filter { it.durationMs < QUICK_CHECK_THRESHOLD_MS }

            val (behaviorSourceLabel, modes) = buildAppBehaviorModes(pkg, pkgSessions, appTotal)
            val appName = meta?.appName ?: formatPackageFallback(pkg)
            val nonZeroModes = modes.filter { it.durationMs > 0L }
            val spotlightLine = when {
                appTotal <= 0L -> "0m"
                nonZeroModes.size >= 2 ->
                    "${shortModeTag(nonZeroModes[0].title)} ${nonZeroModes[0].percentage}% • ${shortModeTag(nonZeroModes[1].title)} ${nonZeroModes[1].percentage}%"
                nonZeroModes.size == 1 ->
                    "${shortModeTag(nonZeroModes[0].title)} ${nonZeroModes[0].percentage}% • $behaviorSourceLabel"
                else -> "$sessionCount opens"
            }

            val lateNightPct = if (appTotal > 0) ((lateNightMs * 100.0) / appTotal).roundToInt() else 0
            val quickOpenPct = if (sessionCount > 0) ((quickSessions.size * 100.0) / sessionCount).roundToInt() else 0
            val topMode = modes.maxByOrNull { it.durationMs }

            val insight = when {
                appTotal <= 0L -> "No $appName activity in this range."
                topMode != null && topMode.sourceLabel == SOURCE_SCREEN_SIGNAL && topMode.durationMs > 0L ->
                    "${topMode.title} leads at ${topMode.percentage}% (${formatDurationCompact(topMode.durationMs)})."
                quickOpenPct >= 55 && quickSessions.size >= 3 ->
                    "$quickOpenPct% of opens last under 45 seconds."
                lateNightPct >= 35 && lateNightMs >= 5 * 60_000L ->
                    "$lateNightPct% of usage happens after 10 PM."
                topMode != null && topMode.durationMs > 0L ->
                    "${topMode.title} (${topMode.subtitle}) accounts for ${topMode.percentage}% (${formatDurationCompact(topMode.durationMs)})."
                else ->
                    "$sessionCount opens • avg ${formatDurationCompact(avgSession)}."
            }

            val pickupsLabel = if (dayCount == 1) {
                "$sessionCount today"
            } else {
                "${if (sessionCount == 0) 0 else max(1, (sessionCount.toDouble() / dayCount).roundToInt())} / day"
            }

            Triple(appTotal, pkg, AppUsageSummary(
                packageName = pkg,
                appName = appName,
                categoryLabel = meta?.categoryLabel ?: "App",
                isSpotlightApp = isSpotlightPackage(pkg),
                totalDurationMs = appTotal,
                sharePercent = if (totalScreenMs > 0) ((appTotal * 100.0) / totalScreenMs).roundToInt().coerceIn(0, 100) else 0,
                relativeProgress = 0f,
                sessionCount = sessionCount,
                pickupsPerDay = pickupsLabel,
                avgSessionDurationMs = avgSession,
                longestSessionMs = longest,
                quickCheckCount = quickSessions.size,
                lateNightDurationMs = lateNightMs,
                pastelTone = meta?.pastelTone ?: deterministicTone(pkg),
                behaviorModes = modes,
                behaviorSourceLabel = behaviorSourceLabel,
                spotlightSummaryLine = spotlightLine,
                habitInsight = insight
            ))
        }.sortedWith(compareByDescending<Triple<Long, String, AppUsageSummary>> { it.first }.thenBy { it.third.appName })

        val topAppMs = rawList.firstOrNull()?.first?.coerceAtLeast(1L) ?: 1L
        return rawList.map { (appTotal, _, summary) ->
            summary.copy(
                relativeProgress = if (appTotal <= 0L) 0f else (appTotal.toFloat() / topAppMs.toFloat()).coerceIn(0.06f, 1f)
            )
        }
    }

    private const val SOURCE_SCREEN_SIGNAL = "Screen signal"
    private const val SOURCE_BY_LENGTH = "By length"
    private const val MEDIUM_SESSION_MAX_MS = 10 * 60_000L

    private fun shortModeTag(title: String): String = when {
        title.startsWith("Reels") -> "Reels"
        title.startsWith("Stories") -> "Stories"
        title.startsWith("Direct") -> "DMs"
        title.startsWith("Active") -> "Chats"
        title.startsWith("Viewing") -> "Status"
        title.startsWith("Voice") -> "Calls"
        title.startsWith("YouTube") -> "Shorts"
        title.startsWith("Quick") -> "Quick"
        title.startsWith("Medium") -> "Medium"
        title.startsWith("Long") -> "Long"
        else -> title
    }

    private fun buildAppBehaviorModes(
        packageName: String,
        sessions: List<AppSession>,
        appTotalMs: Long
    ): Pair<String, List<AppBehaviorMode>> {
        fun pct(ms: Long): Int = if (appTotalMs > 0L) ((ms * 100.0) / appTotalMs).roundToInt() else 0

        data class SignalBucket(
            val title: String,
            val tone: PastelTone,
            val noun: String,
            var durationMs: Long = 0L,
            var count: Int = 0
        )

        val signalBuckets = mutableMapOf<String, SignalBucket>()
        val unconfirmedSessions = mutableListOf<AppSession>()

        fun addSignal(key: String, title: String, tone: PastelTone, noun: String, durationMs: Long) {
            val bucket = signalBuckets.getOrPut(key) { SignalBucket(title, tone, noun) }
            bucket.durationMs += durationMs
            bucket.count++
        }

        for (s in sessions) {
            val classes = s.activityClasses.joinToString(" ").lowercase()
            when (packageName) {
                PKG_INSTAGRAM -> when {
                    classes.contains("clip") || classes.contains("reel") ->
                        addSignal("reels", "Reels & Short Video", PastelTone.PEACH, "scroll bursts", s.durationMs)
                    classes.contains("story") || classes.contains("stories") ->
                        addSignal("stories", "Stories & Updates", PastelTone.BUTTER, "story sessions", s.durationMs)
                    classes.contains("direct") || classes.contains("thread") || classes.contains("inbox") ->
                        addSignal("dms", "Direct Messages", PastelTone.LAVENDER, "chat sessions", s.durationMs)
                    else -> unconfirmedSessions += s
                }

                PKG_WHATSAPP, PKG_WHATSAPP_BUSINESS -> when {
                    classes.contains("voip") || classes.contains("call") ->
                        addSignal("calls", "Voice & Video", PastelTone.SKY, "call blocks", s.durationMs)
                    classes.contains("status") ->
                        addSignal("status", "Viewing Status", PastelTone.BUTTER, "status checks", s.durationMs)
                    classes.contains("conversation") || classes.contains("chat") ->
                        addSignal("chat", "Active Chatting", PastelTone.MINT, "messaging runs", s.durationMs)
                    else -> unconfirmedSessions += s
                }

                PKG_YOUTUBE -> when {
                    classes.contains("short") || classes.contains("reel") ->
                        addSignal("shorts", "YouTube Shorts", PastelTone.PEACH, "short-clip runs", s.durationMs)
                    else -> unconfirmedSessions += s
                }

                else -> unconfirmedSessions += s
            }
        }

        val confirmedModes = signalBuckets.values
            .filter { it.durationMs > 0L }
            .sortedByDescending { it.durationMs }
            .map { b ->
                AppBehaviorMode(
                    title = b.title,
                    subtitle = "${b.count} ${b.noun}",
                    durationMs = b.durationMs,
                    percentage = pct(b.durationMs),
                    tone = b.tone,
                    sourceLabel = SOURCE_SCREEN_SIGNAL
                )
            }

        val quickSessions = unconfirmedSessions.filter { it.durationMs < 60_000L }
        val mediumSessions = unconfirmedSessions.filter { it.durationMs in 60_000L..MEDIUM_SESSION_MAX_MS }
        val longSessions = unconfirmedSessions.filter { it.durationMs > MEDIUM_SESSION_MAX_MS }

        val quickMs = quickSessions.sumOf { it.durationMs }
        val mediumMs = mediumSessions.sumOf { it.durationMs }
        val longMs = longSessions.sumOf { it.durationMs }

        val lengthModes = listOf(
            AppBehaviorMode(
                title = "Quick checks",
                subtitle = "${quickSessions.size} opens < 1m",
                durationMs = quickMs,
                percentage = pct(quickMs),
                tone = PastelTone.PEACH,
                sourceLabel = SOURCE_BY_LENGTH
            ),
            AppBehaviorMode(
                title = "Medium",
                subtitle = "${mediumSessions.size} runs 1–10m",
                durationMs = mediumMs,
                percentage = pct(mediumMs),
                tone = PastelTone.BUTTER,
                sourceLabel = SOURCE_BY_LENGTH
            ),
            AppBehaviorMode(
                title = "Long",
                subtitle = "${longSessions.size} runs > 10m",
                durationMs = longMs,
                percentage = pct(longMs),
                tone = PastelTone.LAVENDER,
                sourceLabel = SOURCE_BY_LENGTH
            )
        )

        return when {
            confirmedModes.isEmpty() -> SOURCE_BY_LENGTH to lengthModes
            unconfirmedSessions.isEmpty() -> SOURCE_SCREEN_SIGNAL to confirmedModes
            else -> SOURCE_SCREEN_SIGNAL to (confirmedModes + lengthModes.filter { it.durationMs > 0L })
        }
    }

    private fun buildBehavioralInsights(
        days: List<DayDate>,
        headerRangeLabel: String,
        sessions: List<AppSession>,
        pickupsPerDay: Int,
        longestBreak: LongestBreakWindow,
        today: DayDate,
        metadataMap: Map<String, AppMetadata>,
        allApps: List<AppUsageSummary>,
        nightPercent: Int,
        nightMs: Long,
        cal: Calendar = Calendar.getInstance()
    ): BehavioralInsightsSummary {
        val totalMs = sessions.sumOf { it.durationMs }
        val dayCount = days.size.coerceAtLeast(1)

        val quickSessions = sessions.filter { it.durationMs < 60_000L }
        val quickCountPerDay = (quickSessions.size.toDouble() / dayCount).roundToInt()
        val quickTotalMs = quickSessions.sumOf { it.durationMs }

        val deepSessions = sessions.filter { it.durationMs >= DEEP_SESSION_THRESHOLD_MS }
        val deepTotalMs = deepSessions.sumOf { it.durationMs }
        val deepPercent = if (totalMs > 0) ((deepTotalMs * 100.0) / totalMs).roundToInt() else 0

        // Time-of-day 4 blocks with dominant app + Y-axis
        val blockSpecs = listOf(
            Triple("Morning", "6a–12p", 6 until 12),
            Triple("Afternoon", "12p–6p", 12 until 18),
            Triple("Evening", "6p–10p", 18 until 22),
            Triple("Night", "10p–6a", 22 until 30) // 22..23 & 0..5
        )
        val blockTotals = LongArray(4)
        val blockPerApp = Array(4) { mutableMapOf<String, Long>() }

        for (s in sessions) {
            distributeSessionIntoDayBlocks(s.startMs, s.endMs, s.packageName, blockTotals, blockPerApp, cal)
        }
        val maxBlockMs = blockTotals.maxOrNull() ?: 0L
        val windowScale = computeYAxisScale(maxBlockMs, isHourly = false)
        val peakBlockIdx = blockTotals.indices.maxByOrNull { blockTotals[it] } ?: 2

        val timeWindows = blockSpecs.mapIndexed { idx, (label, sublabel, _) ->
            val dur = blockTotals[idx]
            val fraction = (dur.toFloat() / windowScale.topValueMs.toFloat()).coerceIn(0f, 1f)
            val pills = if (dur <= 0L) 0 else (fraction * 9f).roundToInt().coerceIn(1, 9)
            val topPkg = blockPerApp[idx].maxByOrNull { it.value }?.key
            val topAppName = topPkg?.let { metadataMap[it]?.appName ?: formatPackageFallback(it) } ?: "None"
            val tone = when {
                idx == peakBlockIdx && dur > 0L -> BarTone.SECONDARY
                fraction >= 0.45f -> BarTone.PRIMARY
                else -> BarTone.TERTIARY
            }
            TimeWindowBreakdown(
                label = label,
                sublabel = sublabel,
                durationMs = dur,
                heightFraction = fraction,
                pillCount = pills,
                topAppName = topAppName,
                tone = tone
            )
        }

        val peakBlock = timeWindows[peakBlockIdx]
        val peakSharePct = if (totalMs > 0) ((peakBlock.durationMs * 100.0) / totalMs).roundToInt() else 0

        // App-to-app switching loops
        val habitLoops = computeTopHabitLoops(sessions, dayCount, metadataMap)

        // Spotlight comparison cards (WhatsApp, Instagram, YouTube)
        val spotlightComparisons = allApps.filter { it.isSpotlightApp }.map { app ->
            SpotlightComparisonItem(
                packageName = app.packageName,
                appName = app.appName,
                totalDurationMs = app.totalDurationMs,
                summaryText = app.spotlightSummaryLine,
                tone = app.pastelTone,
                appIcon = app.appIcon
            )
        }

        // Concise, high-signal Insights copywriting
        val topApp = allApps.firstOrNull { it.totalDurationMs > 0L }
        val (headline, summaryBody) = when {
            totalMs <= 0L -> "No activity yet" to "Use your phone to unlock habit trends."
            nightPercent >= 25 -> "Late-night scroll" to "$nightPercent% (${formatDurationCompact(nightMs)}) after 10 PM."
            quickCountPerDay >= 20 -> "Frequent checks" to "$quickCountPerDay short opens/day (${formatDurationCompact(quickTotalMs)})."
            topApp != null -> "${topApp.appName} leads" to "${topApp.sharePercent}% share • Peak in ${peakBlock.label.lowercase()}."
            else -> "Steady rhythm" to "Balanced sessions with low distraction."
        }

        val nudges = buildActionableNudges(
            allApps = allApps,
            quickCountPerDay = quickCountPerDay,
            pickupsPerDay = pickupsPerDay,
            nightMs = nightMs,
            nightPercent = nightPercent,
            habitLoops = habitLoops
        )

        val longestBreakValue = if (longestBreak.durationMs > 0L) {
            formatDurationCompact(longestBreak.durationMs)
        } else {
            "0m"
        }
        val longestBreakDayLabel = if (longestBreak.durationMs > 0L && longestBreak.day != null) {
            if (longestBreak.day == today) {
                "Today"
            } else {
                "${longestBreak.day.dayOfWeekShort()}, ${longestBreak.day.shortMonthDay()}"
            }
        } else {
            ""
        }
        val longestBreakWindowLabel = if (longestBreak.durationMs > 0L) {
            formatTimeRangeCompact(longestBreak.startMs, longestBreak.endMs)
        } else {
            "No break logged"
        }

        return BehavioralInsightsSummary(
            rangeTitle = "$dayCount ${if (dayCount == 1) "Day" else "Days"}",
            rangeBadge = headerRangeLabel,
            headline = headline,
            summaryBody = summaryBody,
            quickGlanceValue = "$quickCountPerDay/day",
            quickGlanceLabel = "<1m opens (${formatDurationCompact(quickTotalMs)})",
            deepFocusValue = "$deepPercent%",
            deepFocusLabel = "5m+ sessions",
            longestBreakValue = longestBreakValue,
            longestBreakDayLabel = longestBreakDayLabel,
            longestBreakWindowLabel = longestBreakWindowLabel,
            peakWindowLabel = if (peakBlock.durationMs > 0L) {
                "${peakBlock.label} • ${peakBlock.topAppName}"
            } else {
                "No peak"
            },
            peakWindowDescription = if (totalMs > 0L) {
                "${peakSharePct}% during ${peakBlock.sublabel}"
            } else {
                "No usage in this range"
            },
            windowYAxisScale = windowScale,
            timeWindows = timeWindows,
            habitLoops = habitLoops,
            spotlightComparisons = spotlightComparisons,
            nudges = nudges
        )
    }

    private fun distributeSessionIntoDayBlocks(
        startMs: Long,
        endMs: Long,
        packageName: String,
        blockTotals: LongArray,
        blockPerApp: Array<MutableMap<String, Long>>,
        cal: Calendar = Calendar.getInstance()
    ) {
        if (endMs <= startMs) return
        var cursor = startMs
        var guard = 0
        while (cursor < endMs && guard < 48) {
            cal.timeInMillis = cursor
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.HOUR_OF_DAY, 1)
            val sliceEnd = min(endMs, cal.timeInMillis)
            val dur = (sliceEnd - cursor).coerceAtLeast(0L)
            val blockIdx = when (hour) {
                in 6..11 -> 0
                in 12..17 -> 1
                in 18..21 -> 2
                else -> 3
            }
            blockTotals[blockIdx] += dur
            blockPerApp[blockIdx][packageName] = (blockPerApp[blockIdx][packageName] ?: 0L) + dur
            cursor = sliceEnd
            guard++
        }
    }

    private fun computeTopHabitLoops(
        sessions: List<AppSession>,
        dayCount: Int,
        metadataMap: Map<String, AppMetadata>
    ): List<HabitLoopItem> {
        if (sessions.size < 2) return emptyList()
        data class ChainStat(var count: Int = 0, var targetTimeMs: Long = 0L)
        val chains = mutableMapOf<Pair<String, String>, ChainStat>()

        for (i in 1 until sessions.size) {
            val prev = sessions[i - 1]
            val curr = sessions[i]
            val gap = curr.startMs - prev.endMs
            if (prev.packageName != curr.packageName && gap in 0L..90_000L) {
                val key = prev.packageName to curr.packageName
                val stat = chains.getOrPut(key) { ChainStat() }
                stat.count++
                stat.targetTimeMs += curr.durationMs
            }
        }

        val tones = listOf(PastelTone.PEACH, PastelTone.LAVENDER, PastelTone.BUTTER)
        return chains.entries
            .sortedByDescending { it.value.count }
            .take(3)
            .mapIndexed { index, (pair, stat) ->
                val fromName = metadataMap[pair.first]?.appName ?: formatPackageFallback(pair.first)
                val toName = metadataMap[pair.second]?.appName ?: formatPackageFallback(pair.second)
                val perDay = max(1, (stat.count.toDouble() / dayCount).roundToInt())
                HabitLoopItem(
                    fromApp = fromName,
                    toApp = toName,
                    countPerDayLabel = "${perDay}x/day",
                    summary = "${formatDurationCompact(stat.targetTimeMs)} in $toName",
                    tone = tones[index % tones.size]
                )
            }
    }

    private fun buildActionableNudges(
        allApps: List<AppUsageSummary>,
        quickCountPerDay: Int,
        pickupsPerDay: Int,
        nightMs: Long,
        nightPercent: Int,
        habitLoops: List<HabitLoopItem>
    ): List<ActionableNudgeItem> {
        val nudges = mutableListOf<ActionableNudgeItem>()

        if (nightMs >= 10 * 60_000L) {
            val savedMs = (nightMs * 0.4f).toLong()
            nudges += ActionableNudgeItem(
                title = "10:30 PM cutoff",
                description = "$nightPercent% of usage happens late at night.",
                impactBadge = "-${formatDurationCompact(savedMs)}",
                tone = PastelTone.SKY
            )
        }

        val instagram = allApps.firstOrNull { it.packageName == PKG_INSTAGRAM && it.totalDurationMs > 0L }
        if (instagram != null) {
            val confirmedReels = instagram.behaviorModes.firstOrNull {
                it.title.startsWith("Reels") && it.sourceLabel == SOURCE_SCREEN_SIGNAL && it.durationMs > 0L
            }
            if (confirmedReels != null) {
                nudges += ActionableNudgeItem(
                    title = "Cap Instagram Reels",
                    description = "Reels take ${confirmedReels.percentage}% of your Instagram time.",
                    impactBadge = formatDurationCompact(confirmedReels.durationMs),
                    tone = PastelTone.PEACH
                )
            } else if (instagram.totalDurationMs >= 15 * 60_000L) {
                nudges += ActionableNudgeItem(
                    title = "Set an Instagram timer",
                    description = "${instagram.sessionCount} opens averaging ${formatDurationCompact(instagram.avgSessionDurationMs)}.",
                    impactBadge = formatDurationCompact(instagram.totalDurationMs),
                    tone = PastelTone.PEACH
                )
            }
        }

        val whatsapp = allApps.firstOrNull {
            (it.packageName == PKG_WHATSAPP || it.packageName == PKG_WHATSAPP_BUSINESS) && it.totalDurationMs > 0L
        }
        if (whatsapp != null && whatsapp.quickCheckCount >= 3) {
            nudges += ActionableNudgeItem(
                title = "Batch WhatsApp replies",
                description = "${whatsapp.quickCheckCount} opens lasted under 45 seconds.",
                impactBadge = "${whatsapp.quickCheckCount} quick",
                tone = PastelTone.MINT
            )
        } else if (quickCountPerDay >= 10) {
            val cutPickups = (pickupsPerDay * 0.3f).roundToInt().coerceAtLeast(1)
            nudges += ActionableNudgeItem(
                title = "Group short checks",
                description = "$quickCountPerDay checks/day under 1 minute.",
                impactBadge = "-$cutPickups/day",
                tone = PastelTone.MINT
            )
        }

        val youtube = allApps.firstOrNull { it.packageName == PKG_YOUTUBE && it.totalDurationMs > 0L }
        if (youtube != null) {
            val confirmedShorts = youtube.behaviorModes.firstOrNull {
                it.title.startsWith("YouTube Shorts") && it.sourceLabel == SOURCE_SCREEN_SIGNAL && it.durationMs > 0L
            }
            if (confirmedShorts != null) {
                nudges += ActionableNudgeItem(
                    title = "Trim YouTube Shorts",
                    description = "Shorts make up ${confirmedShorts.percentage}% of YouTube.",
                    impactBadge = formatDurationCompact(confirmedShorts.durationMs),
                    tone = PastelTone.BUTTER
                )
            } else if (youtube.totalDurationMs >= 20 * 60_000L) {
                nudges += ActionableNudgeItem(
                    title = "Break up YouTube time",
                    description = "${youtube.sessionCount} sessions averaging ${formatDurationCompact(youtube.avgSessionDurationMs)}.",
                    impactBadge = formatDurationCompact(youtube.totalDurationMs),
                    tone = PastelTone.BUTTER
                )
            }
        }

        if (nudges.isEmpty()) {
            val topLoop = habitLoops.firstOrNull()
            if (topLoop != null) {
                nudges += ActionableNudgeItem(
                    title = "Pause after ${topLoop.fromApp}",
                    description = "You often jump straight to ${topLoop.toApp}.",
                    impactBadge = topLoop.countPerDayLabel,
                    tone = PastelTone.LAVENDER
                )
            } else {
                nudges += ActionableNudgeItem(
                    title = "Keep steady focus",
                    description = "Low distraction across your recent apps.",
                    impactBadge = "On track",
                    tone = PastelTone.MINT
                )
            }
        }

        return nudges.take(3)
    }

    private data class DeltaBadgeResult(
        val label: String,
        val isPositiveImprovement: Boolean,
        val detailExplanation: String
    )

    private fun computeDeltaBadge(
        currentMs: Long,
        previousMs: Long,
        preset: DateRangePreset,
        dayCount: Int,
        days: List<DayDate>,
        today: DayDate,
        nowMs: Long
    ): DeltaBadgeResult {
        val startDay = days.first()
        val endDay = days.last()
        val isTodayOneDay = preset == DateRangePreset.ONE_DAY && endDay == today
        val isPartialToday = isTodayOneDay && nowMs < endDay.endOfDayMillis()

        val currentRangeDesc = when {
            isPartialToday -> "Today (to ${formatTimeOfDay(nowMs)})"
            isTodayOneDay -> "Today"
            preset == DateRangePreset.ONE_DAY -> endDay.shortMonthDay()
            preset == DateRangePreset.ONE_WEEK -> "This week"
            preset == DateRangePreset.CUSTOM -> "${startDay.shortMonthDay()} – ${endDay.shortMonthDay()}"
            else -> "This ${dayCount}d"
        }
        val prevRangeDesc = when {
            isPartialToday -> "Yesterday (same time)"
            isTodayOneDay -> "Yesterday"
            preset == DateRangePreset.ONE_DAY -> endDay.plusDays(-1).shortMonthDay()
            preset == DateRangePreset.ONE_WEEK -> "Last week"
            else -> "Prior ${dayCount}d"
        }

        if (preset == DateRangePreset.CUSTOM) {
            val detail = if (previousMs >= MIN_COMPARISON_BASE_MS) {
                val diffStr = formatSignedDiff(currentMs - previousMs)
                "$currentRangeDesc: ${formatDurationCompact(currentMs)} vs $prevRangeDesc: ${formatDurationCompact(previousMs)} • $diffStr"
            } else {
                "$currentRangeDesc: ${formatDurationCompact(currentMs)} total"
            }
            return DeltaBadgeResult(
                label = "Custom",
                isPositiveImprovement = true,
                detailExplanation = detail
            )
        }

        if (previousMs < MIN_COMPARISON_BASE_MS) {
            val label = if (currentMs >= MIN_COMPARISON_BASE_MS) "New" else "Low base"
            val detail = "$currentRangeDesc: ${formatDurationCompact(currentMs)} vs $prevRangeDesc: ${formatDurationCompact(previousMs)} (baseline under 15m)"
            return DeltaBadgeResult(
                label = label,
                isPositiveImprovement = true,
                detailExplanation = detail
            )
        }

        val pct = (((currentMs - previousMs) * 100.0) / previousMs).roundToInt()
        val absPct = abs(pct)
        val arrow = when {
            pct < 0 -> "↓"
            pct > 0 -> "↑"
            else -> "→"
        }
        val baselineSuffix = when (preset) {
            DateRangePreset.ONE_DAY -> if (endDay == today) "vs yest." else "vs prev day"
            DateRangePreset.ONE_WEEK -> "vs last wk"
            else -> "vs prev ${dayCount}d"
        }
        val diffStr = formatSignedDiff(currentMs - previousMs)
        val detail = "$currentRangeDesc: ${formatDurationCompact(currentMs)} vs $prevRangeDesc: ${formatDurationCompact(previousMs)} • $diffStr"

        return DeltaBadgeResult(
            label = "$arrow $absPct% $baselineSuffix",
            isPositiveImprovement = pct <= 0,
            detailExplanation = detail
        )
    }

    private fun formatSignedDiff(diffMs: Long): String = when {
        diffMs < 0L -> "−${formatDurationCompact(-diffMs)}"
        diffMs > 0L -> "+${formatDurationCompact(diffMs)}"
        else -> "0m"
    }

    fun overlapWithNightWindow(
        startMs: Long,
        endMs: Long,
        cal: Calendar = Calendar.getInstance()
    ): Long {
        if (endMs <= startMs) return 0L
        var total = 0L
        var cursor = startMs
        var guard = 0
        while (cursor < endMs && guard < 48) {
            cal.timeInMillis = cursor
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.HOUR_OF_DAY, 1)
            val sliceEnd = min(endMs, cal.timeInMillis)
            if (hour >= 22 || hour < 5) {
                total += (sliceEnd - cursor).coerceAtLeast(0L)
            }
            cursor = sliceEnd
            guard++
        }
        return total
    }

    private fun overlapMs(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Long {
        val start = max(aStart, bStart)
        val end = min(aEnd, bEnd)
        return (end - start).coerceAtLeast(0L)
    }

    fun deterministicTone(packageName: String): PastelTone {
        val tones = PastelTone.entries
        val idx = (packageName.hashCode() and 0x7fffffff) % tones.size
        return tones[idx]
    }

    fun formatPackageFallback(packageName: String): String {
        return when (packageName) {
            PKG_WHATSAPP, PKG_WHATSAPP_BUSINESS -> "WhatsApp"
            PKG_INSTAGRAM -> "Instagram"
            PKG_YOUTUBE -> "YouTube"
            else -> {
                val raw = packageName.substringAfterLast('.').ifBlank { packageName }
                raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }
        }
    }

    fun formatDurationCompact(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        if (totalSeconds == 0L) return "0m"
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes}m"
            minutes > 0L && seconds > 0L && hours == 0L && minutes < 10L -> "${minutes}m ${seconds}s"
            minutes > 0L -> "${minutes}m"
            else -> "${seconds}s"
        }
    }

    private fun formatHourShort(hour: Int): String = when {
        hour == 0 -> "12a"
        hour < 12 -> "${hour}a"
        hour == 12 -> "12p"
        else -> "${hour - 12}p"
    }

    private fun formatHourRange(hour: Int): String =
        "${formatHourShort(hour)}–${formatHourShort((hour + 1) % 24)}"

    private fun formatTimeOfDay(timestampMs: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestampMs
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val amPm = if (hour < 12) "AM" else "PM"
        val h12 = if (hour % 12 == 0) 12 else hour % 12
        return String.format(Locale.US, "%d:%02d %s", h12, minute, amPm)
    }

    private fun formatTimeRangeCompact(startMs: Long, endMs: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startMs
        val startHour = cal.get(Calendar.HOUR_OF_DAY)
        val startMin = cal.get(Calendar.MINUTE)
        val startAmPm = if (startHour < 12) "AM" else "PM"
        val startH12 = if (startHour % 12 == 0) 12 else startHour % 12

        cal.timeInMillis = endMs
        val endHour = cal.get(Calendar.HOUR_OF_DAY)
        val endMin = cal.get(Calendar.MINUTE)
        val endAmPm = if (endHour < 12) "AM" else "PM"
        val endH12 = if (endHour % 12 == 0) 12 else endHour % 12

        val startClock = String.format(Locale.US, "%d:%02d", startH12, startMin)
        val endClock = String.format(Locale.US, "%d:%02d %s", endH12, endMin, endAmPm)
        return if (startAmPm == endAmPm) {
            "$startClock–$endClock"
        } else {
            "$startClock $startAmPm–$endClock"
        }
    }
}
