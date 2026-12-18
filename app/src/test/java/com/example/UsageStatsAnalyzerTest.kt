package com.example

import com.example.data.AppMetadata
import com.example.data.RawUsageEvent
import com.example.data.UsageStatsAnalyzer
import com.example.model.DateRangePreset
import com.example.model.DateRangeSelection
import com.example.model.DayDate
import com.example.model.PastelTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class UsageStatsAnalyzerTest {

    @Test
    fun parseEvents_computes24HoursInOneDayAndSpotlightApps() {
        val day = DayDate(2026, 12, 17)
        val dayStart = day.startOfDayMillis()
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 17, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val tenAm = cal.timeInMillis
        val tenPm = dayStart + 22 * 3600_000L

        val events = listOf(
            RawUsageEvent("android", UsageStatsAnalyzer.EVENT_SCREEN_INTERACTIVE, tenAm),
            RawUsageEvent(
                UsageStatsAnalyzer.PKG_WHATSAPP,
                UsageStatsAnalyzer.EVENT_ACTIVITY_RESUMED,
                tenAm + 2_000L,
                "com.whatsapp.Conversation"
            ),
            RawUsageEvent(UsageStatsAnalyzer.PKG_WHATSAPP, UsageStatsAnalyzer.EVENT_ACTIVITY_PAUSED, tenAm + 122_000L),
            RawUsageEvent(
                UsageStatsAnalyzer.PKG_INSTAGRAM,
                UsageStatsAnalyzer.EVENT_ACTIVITY_RESUMED,
                tenAm + 130_000L,
                "com.instagram.clips.ClipsActivity"
            ),
            RawUsageEvent(UsageStatsAnalyzer.PKG_INSTAGRAM, UsageStatsAnalyzer.EVENT_ACTIVITY_PAUSED, tenAm + 370_000L),

            RawUsageEvent("android", UsageStatsAnalyzer.EVENT_SCREEN_INTERACTIVE, tenPm),
            RawUsageEvent(UsageStatsAnalyzer.PKG_YOUTUBE, UsageStatsAnalyzer.EVENT_ACTIVITY_RESUMED, tenPm + 3_000L),
            RawUsageEvent(UsageStatsAnalyzer.PKG_YOUTUBE, UsageStatsAnalyzer.EVENT_ACTIVITY_PAUSED, tenPm + 30 * 60_000L + 3_000L)
        )

        val windowEnd = day.endOfDayMillis()
        val parsed = UsageStatsAnalyzer.parseEvents(
            events = events,
            windowStartMs = dayStart,
            windowEndMs = windowEnd,
            ignoredPackages = setOf("android", "com.android.systemui")
        )

        assertEquals(3, parsed.sessions.size)
        assertEquals(2, parsed.pickupTimestampsMs.size)

        val meta = mapOf(
            UsageStatsAnalyzer.PKG_WHATSAPP to AppMetadata(UsageStatsAnalyzer.PKG_WHATSAPP, "WhatsApp", "Messaging", true, PastelTone.MINT),
            UsageStatsAnalyzer.PKG_INSTAGRAM to AppMetadata(UsageStatsAnalyzer.PKG_INSTAGRAM, "Instagram", "Social", false, PastelTone.PEACH),
            UsageStatsAnalyzer.PKG_YOUTUBE to AppMetadata(UsageStatsAnalyzer.PKG_YOUTUBE, "YouTube", "Video", false, PastelTone.BUTTER)
        )

        val snapshot = UsageStatsAnalyzer.buildDashboardSnapshot(
            selection = DateRangeSelection.Preset(DateRangePreset.ONE_DAY, day),
            days = listOf(day),
            currentPeriod = parsed,
            previousPeriod = parsed.copy(sessions = emptyList(), pickupTimestampsMs = emptyList()),
            metadataMap = meta,
            today = day,
            nowMs = windowEnd
        )

        // All 24 hours in 1D view with non-crowded sparse axis labels
        assertEquals(24, snapshot.chartBars.size)
        assertEquals("12a", snapshot.chartBars.first().label)
        assertEquals("11p", snapshot.chartBars.last().label)
        assertEquals(7, snapshot.chartBars.count { it.showXAxisLabel })
        assertEquals("10a–11a", snapshot.chartBars[10].rangeTitle)

        // Unified apps list contains spotlight apps with tailored modes
        val spotlightApps = snapshot.apps.filter { it.isSpotlightApp }
        assertEquals(3, spotlightApps.size)
        val ig = spotlightApps.first { it.packageName == UsageStatsAnalyzer.PKG_INSTAGRAM }
        assertEquals("Reels & Short Video", ig.behaviorModes[0].title)
        assertEquals(100, ig.behaviorModes[0].percentage)

        val wa = spotlightApps.first { it.packageName == UsageStatsAnalyzer.PKG_WHATSAPP }
        assertEquals("Active Chatting", wa.behaviorModes[0].title)
        assertEquals(100, wa.behaviorModes[0].percentage)

        // Habit loop detected from WhatsApp -> Instagram transition
        assertTrue(snapshot.insights.habitLoops.isNotEmpty())
        assertEquals("WhatsApp", snapshot.insights.habitLoops.first().fromApp)
        assertEquals("Instagram", snapshot.insights.habitLoops.first().toApp)

        // Per-app charts are lazy on Overview and built on demand for AppDetailScreen
        assertTrue(ig.chartBars.isEmpty())
        val (igScale, igBars) = UsageStatsAnalyzer.buildAppChart(
            packageName = UsageStatsAnalyzer.PKG_INSTAGRAM,
            days = listOf(day),
            currentPeriod = parsed,
            nowMs = windowEnd
        )
        assertEquals(24, igBars.size)
        assertEquals(240_000L, igBars[10].durationMs)
        assertTrue(igScale.topValueMs > 0L)
    }

    @Test
    fun singlePass24hBucketing_splitsMultiHourSessionAccurately() {
        val day = DayDate(2026, 12, 17)
        val dayStart = day.startOfDayMillis()
        val windowEnd = day.endOfDayMillis()
        val sessionStart = dayStart + 10 * 3600_000L + 30 * 60_000L // 10:30 AM
        val sessionEnd = dayStart + 12 * 3600_000L + 15 * 60_000L   // 12:15 PM

        val events = listOf(
            RawUsageEvent(UsageStatsAnalyzer.PKG_YOUTUBE, UsageStatsAnalyzer.EVENT_ACTIVITY_RESUMED, sessionStart),
            RawUsageEvent(UsageStatsAnalyzer.PKG_YOUTUBE, UsageStatsAnalyzer.EVENT_ACTIVITY_PAUSED, sessionEnd)
        )
        val parsed = UsageStatsAnalyzer.parseEvents(
            events = events,
            windowStartMs = dayStart,
            windowEndMs = windowEnd,
            ignoredPackages = emptySet()
        )
        val (_, bars) = UsageStatsAnalyzer.buildAppChart(
            packageName = UsageStatsAnalyzer.PKG_YOUTUBE,
            days = listOf(day),
            currentPeriod = parsed,
            nowMs = windowEnd
        )

        assertEquals(24, bars.size)
        assertEquals(30 * 60_000L, bars[10].durationMs)
        assertEquals(60 * 60_000L, bars[11].durationMs)
        assertEquals(15 * 60_000L, bars[12].durationMs)
        assertEquals(0L, bars[13].durationMs)
    }

    @Test
    fun yAxisScale_roundsEightHourMaxToNineHours() {
        val scale = UsageStatsAnalyzer.computeYAxisScale(8 * 3600_000L, isHourly = false)
        assertEquals(9 * 3600_000L, scale.topValueMs)
        assertEquals(listOf("9h", "6h", "3h", "0h"), scale.ticks.map { it.label })
    }

    @Test
    fun dateSelection_shiftsThreeDayWindowBackOneDay() {
        val today = DayDate(2026, 12, 17)
        val initial = DateRangeSelection.Preset(DateRangePreset.THREE_DAYS, today)
        assertFalse(initial.canStepForward(today))
        assertEquals(
            listOf(DayDate(2026, 12, 15), DayDate(2026, 12, 16), DayDate(2026, 12, 17)),
            UsageStatsAnalyzer.resolveDateRange(initial, today)
        )

        val shifted = initial.shiftedBy(-1, today)
        assertTrue(shifted.canStepForward(today))
        assertEquals(
            listOf(DayDate(2026, 12, 14), DayDate(2026, 12, 15), DayDate(2026, 12, 16)),
            UsageStatsAnalyzer.resolveDateRange(shifted, today)
        )
    }

    @Test
    fun deltaBadge_formatsComparisonWordingAndFifteenMinuteGuard() {
        val today = DayDate(2026, 12, 17)
        val todayStart = today.startOfDayMillis()
        val nowSevenPm = todayStart + 19 * 3600_000L + 8 * 60_000L

        fun buildWithDurations(
            selection: DateRangeSelection,
            currentMs: Long,
            previousMs: Long,
            nowMs: Long = nowSevenPm
        ) = UsageStatsAnalyzer.buildDashboardSnapshot(
            selection = selection,
            days = UsageStatsAnalyzer.resolveDateRange(selection, today),
            currentPeriod = com.example.data.ParsedUsagePeriod(
                sessions = if (currentMs > 0L) {
                    listOf(com.example.data.AppSession(UsageStatsAnalyzer.PKG_YOUTUBE, todayStart + 3600_000L, todayStart + 3600_000L + currentMs, false))
                } else emptyList(),
                pickupTimestampsMs = emptyList()
            ),
            previousPeriod = com.example.data.ParsedUsagePeriod(
                sessions = if (previousMs > 0L) {
                    listOf(com.example.data.AppSession(UsageStatsAnalyzer.PKG_YOUTUBE, todayStart - 20 * 3600_000L, todayStart - 20 * 3600_000L + previousMs, false))
                } else emptyList(),
                pickupTimestampsMs = emptyList()
            ),
            metadataMap = emptyMap(),
            today = today,
            nowMs = nowMs
        )

        // Today partial day decrease: -21% vs yesterday same clock time
        val todayDown = buildWithDurations(
            DateRangeSelection.Preset(DateRangePreset.ONE_DAY, today),
            currentMs = 190 * 60_000L, // 3h 10m
            previousMs = 241 * 60_000L // 4h 01m -> -21.16% -> 21%
        )
        assertEquals("↓ 21% vs yest.", todayDown.deltaBadgeLabel)
        assertTrue(todayDown.deltaIsPositiveImprovement)
        assertTrue(todayDown.deltaDetailExplanation.contains("Yesterday (same time): 4h 1m"))

        // Today increase
        val todayUp = buildWithDurations(
            DateRangeSelection.Preset(DateRangePreset.ONE_DAY, today),
            currentMs = 114 * 60_000L,
            previousMs = 100 * 60_000L
        )
        assertEquals("↑ 14% vs yest.", todayUp.deltaBadgeLabel)
        assertFalse(todayUp.deltaIsPositiveImprovement)

        // Today exact match -> 0%
        val todayFlat = buildWithDurations(
            DateRangeSelection.Preset(DateRangePreset.ONE_DAY, today),
            currentMs = 60 * 60_000L,
            previousMs = 60 * 60_000L
        )
        assertEquals("→ 0% vs yest.", todayFlat.deltaBadgeLabel)

        // Past 1D day
        val pastDay = today.plusDays(-2)
        val pastSnapshot = buildWithDurations(
            DateRangeSelection.Preset(DateRangePreset.ONE_DAY, pastDay),
            currentMs = 79 * 60_000L,
            previousMs = 100 * 60_000L,
            nowMs = today.endOfDayMillis()
        )
        assertEquals("↓ 21% vs prev day", pastSnapshot.deltaBadgeLabel)

        // 1W and 3D baselines
        val weekSnapshot = buildWithDurations(
            DateRangeSelection.Preset(DateRangePreset.ONE_WEEK, today),
            currentMs = 79 * 60_000L,
            previousMs = 100 * 60_000L
        )
        assertEquals("↓ 21% vs last wk", weekSnapshot.deltaBadgeLabel)

        val threeDaySnapshot = buildWithDurations(
            DateRangeSelection.Preset(DateRangePreset.THREE_DAYS, today),
            currentMs = 79 * 60_000L,
            previousMs = 100 * 60_000L
        )
        assertEquals("↓ 21% vs prev 3d", threeDaySnapshot.deltaBadgeLabel)

        // < 15 min baseline guard
        val newUsage = buildWithDurations(
            DateRangeSelection.Preset(DateRangePreset.ONE_DAY, today),
            currentMs = 30 * 60_000L,
            previousMs = 5 * 60_000L
        )
        assertEquals("New", newUsage.deltaBadgeLabel)

        val lowBase = buildWithDurations(
            DateRangeSelection.Preset(DateRangePreset.ONE_DAY, today),
            currentMs = 10 * 60_000L,
            previousMs = 10 * 60_000L
        )
        assertEquals("Low base", lowBase.deltaBadgeLabel)
    }

    @Test
    fun computePreviousWindow_comparesPartialTodayAgainstYesterdaySameClockHours() {
        val today = DayDate(2026, 12, 17)
        val yesterday = today.plusDays(-1)
        val todayStart = today.startOfDayMillis()
        val elapsedMs = 19 * 3600_000L + 8 * 60_000L // 7:08 PM
        val partialEnd = todayStart + elapsedMs

        val (prevStart, prevEnd) = UsageStatsAnalyzer.computePreviousWindow(
            days = listOf(today),
            startMs = todayStart,
            endMs = partialEnd
        )

        assertEquals(yesterday.startOfDayMillis(), prevStart)
        assertEquals(yesterday.startOfDayMillis() + elapsedMs, prevEnd)

        // Full past day should compare against full previous calendar day
        val pastStart = yesterday.startOfDayMillis()
        val pastEnd = yesterday.endOfDayMillis()
        val twoDaysAgo = yesterday.plusDays(-1)
        val (pastPrevStart, pastPrevEnd) = UsageStatsAnalyzer.computePreviousWindow(
            days = listOf(yesterday),
            startMs = pastStart,
            endMs = pastEnd
        )
        assertEquals(twoDaysAgo.startOfDayMillis(), pastPrevStart)
        assertEquals(twoDaysAgo.endOfDayMillis(), pastPrevEnd)
    }

    @Test
    fun dailyPulse_computesMostTimeMostOpenedPeakSlot_andOmitsZeroDurationSpotlightApps() {
        val today = DayDate(2026, 12, 17)
        val dayStart = today.startOfDayMillis()

        // WhatsApp: 3 short opens (total 3m), YouTube: 1 long session (30m) at 9:00 PM
        // Instagram has metadata but 0m usage in this range -> should NOT appear in snapshot.apps.
        val sessions = listOf(
            com.example.data.AppSession(UsageStatsAnalyzer.PKG_WHATSAPP, dayStart + 9 * 3600_000L, dayStart + 9 * 3600_000L + 60_000L, false),
            com.example.data.AppSession(UsageStatsAnalyzer.PKG_WHATSAPP, dayStart + 11 * 3600_000L, dayStart + 11 * 3600_000L + 60_000L, false),
            com.example.data.AppSession(UsageStatsAnalyzer.PKG_WHATSAPP, dayStart + 13 * 3600_000L, dayStart + 13 * 3600_000L + 60_000L, false),
            com.example.data.AppSession(UsageStatsAnalyzer.PKG_YOUTUBE, dayStart + 21 * 3600_000L, dayStart + 21 * 3600_000L + 30 * 60_000L, false)
        )
        val meta = mapOf(
            UsageStatsAnalyzer.PKG_WHATSAPP to AppMetadata(UsageStatsAnalyzer.PKG_WHATSAPP, "WhatsApp", "Messaging", true, PastelTone.MINT),
            UsageStatsAnalyzer.PKG_INSTAGRAM to AppMetadata(UsageStatsAnalyzer.PKG_INSTAGRAM, "Instagram", "Social", false, PastelTone.PEACH),
            UsageStatsAnalyzer.PKG_YOUTUBE to AppMetadata(UsageStatsAnalyzer.PKG_YOUTUBE, "YouTube", "Video", false, PastelTone.BUTTER)
        )

        val snapshot = UsageStatsAnalyzer.buildDashboardSnapshot(
            selection = DateRangeSelection.Preset(DateRangePreset.ONE_DAY, today),
            days = listOf(today),
            currentPeriod = com.example.data.ParsedUsagePeriod(sessions, emptyList()),
            previousPeriod = com.example.data.ParsedUsagePeriod(emptyList(), emptyList()),
            metadataMap = meta,
            today = today,
            nowMs = today.endOfDayMillis()
        )

        // 0m Instagram is excluded
        assertEquals(2, snapshot.apps.size)
        assertFalse(snapshot.apps.any { it.packageName == UsageStatsAnalyzer.PKG_INSTAGRAM })

        // Most time = YouTube (30m of 33m = 91%)
        assertEquals(UsageStatsAnalyzer.PKG_YOUTUBE, snapshot.mostTimeAppPackage)
        assertEquals("YouTube", snapshot.mostTimeAppName)
        assertEquals(30 * 60_000L, snapshot.mostTimeDurationMs)
        assertEquals("91% of today", snapshot.mostTimeShareLabel)

        // Most opened = WhatsApp (3 opens, avg 1m each)
        assertEquals(UsageStatsAnalyzer.PKG_WHATSAPP, snapshot.mostOpenedAppPackage)
        assertEquals("WhatsApp", snapshot.mostOpenedAppName)
        assertEquals(3, snapshot.mostOpenedCount)
        assertEquals("avg 1m each", snapshot.mostOpenedAvgLabel)

        // Longest = YouTube
        assertEquals(UsageStatsAnalyzer.PKG_YOUTUBE, snapshot.longestSessionPackage)

        // Peak hour = 9p–10p (30m)
        assertEquals("Peak hour", snapshot.peakSlotTitle)
        assertEquals("9p–10p", snapshot.peakSlotLabel)
        assertEquals(30 * 60_000L, snapshot.peakSlotDurationMs)
    }

    @Test
    fun longestBreak_ignoresOvernightSleepBeforeFirstSessionAndFormatsWindow() {
        val today = DayDate(2026, 12, 17)
        val dayStart = today.startOfDayMillis()
        // First session at 12:00 PM – 1:20 PM (12h sleep/morning before first session MUST be ignored)
        // Second session at 3:30 PM – 3:45 PM -> Longest break = 2h 10m (1:20–3:30 PM)
        val firstStart = dayStart + 12 * 3600_000L
        val firstEnd = dayStart + 13 * 3600_000L + 20 * 60_000L
        val secondStart = dayStart + 15 * 3600_000L + 30 * 60_000L
        val secondEnd = dayStart + 15 * 3600_000L + 45 * 60_000L

        val sessions = listOf(
            com.example.data.AppSession(UsageStatsAnalyzer.PKG_WHATSAPP, firstStart, firstEnd, false),
            com.example.data.AppSession(UsageStatsAnalyzer.PKG_YOUTUBE, secondStart, secondEnd, false)
        )

        val snapshot = UsageStatsAnalyzer.buildDashboardSnapshot(
            selection = DateRangeSelection.Preset(DateRangePreset.ONE_DAY, today),
            days = listOf(today),
            currentPeriod = com.example.data.ParsedUsagePeriod(sessions, emptyList()),
            previousPeriod = com.example.data.ParsedUsagePeriod(emptyList(), emptyList()),
            metadataMap = emptyMap(),
            today = today,
            nowMs = secondEnd + 10 * 60_000L // 3:55 PM
        )

        assertEquals("2h 10m", snapshot.insights.longestBreakValue)
        assertEquals("Today", snapshot.insights.longestBreakDayLabel)
        assertEquals("1:20–3:30 PM", snapshot.insights.longestBreakWindowLabel)
    }

    @Test
    fun unknownActivityClasses_fallBackToLengthBucketsWithoutGuessingReelsOrShorts() {
        val today = DayDate(2026, 12, 17)
        val dayStart = today.startOfDayMillis()

        // Instagram & YouTube sessions with generic/empty activityClasses (no Reels or Shorts screen signals)
        val sessions = listOf(
            // Instagram: 30s quick check, 5m medium, 18m long
            com.example.data.AppSession(
                UsageStatsAnalyzer.PKG_INSTAGRAM,
                dayStart + 9 * 3600_000L,
                dayStart + 9 * 3600_000L + 30_000L,
                openedAfterUnlock = true,
                activityClasses = setOf("com.instagram.mainactivity.MainActivity")
            ),
            com.example.data.AppSession(
                UsageStatsAnalyzer.PKG_INSTAGRAM,
                dayStart + 12 * 3600_000L,
                dayStart + 12 * 3600_000L + 5 * 60_000L,
                openedAfterUnlock = false,
                activityClasses = emptySet()
            ),
            com.example.data.AppSession(
                UsageStatsAnalyzer.PKG_INSTAGRAM,
                dayStart + 21 * 3600_000L,
                dayStart + 21 * 3600_000L + 18 * 60_000L,
                openedAfterUnlock = false,
                activityClasses = emptySet()
            ),
            // YouTube: 4m medium + 25m long (generic WatchWhileActivity, no Shorts signal)
            com.example.data.AppSession(
                UsageStatsAnalyzer.PKG_YOUTUBE,
                dayStart + 14 * 3600_000L,
                dayStart + 14 * 3600_000L + 4 * 60_000L,
                openedAfterUnlock = false,
                activityClasses = setOf("com.google.android.apps.youtube.app.WatchWhileActivity")
            ),
            com.example.data.AppSession(
                UsageStatsAnalyzer.PKG_YOUTUBE,
                dayStart + 19 * 3600_000L,
                dayStart + 19 * 3600_000L + 25 * 60_000L,
                openedAfterUnlock = false,
                activityClasses = setOf("com.google.android.apps.youtube.app.WatchWhileActivity")
            )
        )

        val snapshot = UsageStatsAnalyzer.buildDashboardSnapshot(
            selection = DateRangeSelection.Preset(DateRangePreset.ONE_DAY, today),
            days = listOf(today),
            currentPeriod = com.example.data.ParsedUsagePeriod(sessions, emptyList()),
            previousPeriod = com.example.data.ParsedUsagePeriod(emptyList(), emptyList()),
            metadataMap = emptyMap(),
            today = today,
            nowMs = today.endOfDayMillis()
        )

        // Apps must be sorted descending by totalDurationMs (YouTube 29m > Instagram 23m30s)
        assertEquals(listOf(UsageStatsAnalyzer.PKG_YOUTUBE, UsageStatsAnalyzer.PKG_INSTAGRAM), snapshot.apps.map { it.packageName })

        // Daily pulse package names match snapshot.apps
        val appPackages = snapshot.apps.map { it.packageName }.toSet()
        assertTrue(snapshot.mostTimeAppPackage in appPackages)
        assertTrue(snapshot.mostOpenedAppPackage in appPackages)
        assertTrue(snapshot.longestSessionPackage in appPackages)
        assertEquals(UsageStatsAnalyzer.PKG_YOUTUBE, snapshot.mostTimeAppPackage)
        assertEquals(UsageStatsAnalyzer.PKG_INSTAGRAM, snapshot.mostOpenedAppPackage)
        assertEquals(UsageStatsAnalyzer.PKG_YOUTUBE, snapshot.longestSessionPackage)

        // Both apps fall back cleanly to "By length" buckets
        val ig = snapshot.apps.first { it.packageName == UsageStatsAnalyzer.PKG_INSTAGRAM }
        assertEquals("By length", ig.behaviorSourceLabel)
        assertEquals(listOf("Quick checks", "Medium", "Long"), ig.behaviorModes.map { it.title })
        assertTrue(ig.behaviorModes.all { it.sourceLabel == "By length" })
        assertFalse(ig.spotlightSummaryLine.contains("Reels"))

        val yt = snapshot.apps.first { it.packageName == UsageStatsAnalyzer.PKG_YOUTUBE }
        assertEquals("By length", yt.behaviorSourceLabel)
        assertEquals(listOf("Quick checks", "Medium", "Long"), yt.behaviorModes.map { it.title })
        assertFalse(yt.spotlightSummaryLine.contains("Shorts"))

        // Nudges must NOT claim guessed Reels or Shorts percentages
        val nudgeText = snapshot.insights.nudges.joinToString(" ") { "${it.title} ${it.description}" }
        assertFalse(nudgeText.contains("Reels"))
        assertFalse(nudgeText.contains("Shorts"))
    }

    @Test
    fun dateRangePreset_usesFullReadableLabels() {
        assertEquals("1 day", DateRangePreset.ONE_DAY.label)
        assertEquals("2 days", DateRangePreset.TWO_DAYS.label)
        assertEquals("3 days", DateRangePreset.THREE_DAYS.label)
        assertEquals("5 days", DateRangePreset.FIVE_DAYS.label)
        assertEquals("1 week", DateRangePreset.ONE_WEEK.label)
        assertEquals("Custom", DateRangePreset.CUSTOM.label)
    }

    @Test
    fun pulseGreetingProvider_rotates40SentencesEvery4HoursAndOnTimezoneChange() {
        val sentences = com.example.data.PulseGreetingProvider.checkInSentences
        assertEquals(40, sentences.size)
        assertEquals(40, sentences.toSet().size)
        assertTrue(sentences.all { it.isNotBlank() })

        assertEquals("Good morning", com.example.data.PulseGreetingProvider.greetingForHour(5))
        assertEquals("Good morning", com.example.data.PulseGreetingProvider.greetingForHour(11))
        assertEquals("Good afternoon", com.example.data.PulseGreetingProvider.greetingForHour(12))
        assertEquals("Good afternoon", com.example.data.PulseGreetingProvider.greetingForHour(17))
        assertEquals("Good night", com.example.data.PulseGreetingProvider.greetingForHour(18))
        assertEquals("Good night", com.example.data.PulseGreetingProvider.greetingForHour(2))

        val utc = java.util.TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 17, 0, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val block0Start = cal.timeInMillis
        val sameBlockLater = block0Start + 2 * 3_600_000L
        val nextBlock = block0Start + 4 * 3_600_000L

        val g0 = com.example.data.PulseGreetingProvider.currentGreeting(block0Start, utc)
        val g0Same = com.example.data.PulseGreetingProvider.currentGreeting(sameBlockLater, utc)
        val g1Next = com.example.data.PulseGreetingProvider.currentGreeting(nextBlock, utc)

        assertEquals("Good night", g0.greeting)
        assertEquals(g0.checkInSentence, g0Same.checkInSentence)
        assertFalse(g0.checkInSentence == g1Next.checkInSentence)

        val tokyo = java.util.TimeZone.getTimeZone("Asia/Tokyo")
        val gTokyo = com.example.data.PulseGreetingProvider.currentGreeting(block0Start, tokyo)
        assertEquals("Good morning", gTokyo.greeting) // 09:30 AM in Tokyo
        assertFalse(g0.checkInSentence == gTokyo.checkInSentence)
    }
}
