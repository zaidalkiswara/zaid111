package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import java.util.Calendar

enum class AppThemeMode {
    LIGHT,
    DARK
}

@Immutable
data class DayDate(
    val year: Int,
    val month: Int, // 1..12
    val dayOfMonth: Int // 1..31
) : Comparable<DayDate> {

    override fun compareTo(other: DayDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return dayOfMonth.compareTo(other.dayOfMonth)
    }

    fun startOfDayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, dayOfMonth, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun endOfDayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, dayOfMonth, 23, 59, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun plusDays(days: Int): DayDate {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, dayOfMonth, 12, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, days)
        return DayDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, 1, 12, 0, 0)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDayOfWeekOffset(): Int {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, 1, 12, 0, 0)
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    fun dayOfWeekShort(): String {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, dayOfMonth, 12, 0, 0)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "Sun"
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            else -> "Sat"
        }
    }

    fun shortMonthDay(): String = "${shortMonthName(month)} $dayOfMonth"

    fun monthYearLabel(): String = "${fullMonthName(month)} $year"

    companion object {
        fun today(): DayDate {
            val cal = Calendar.getInstance()
            return DayDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun fromMillis(millis: Long): DayDate {
            val cal = Calendar.getInstance()
            cal.timeInMillis = millis
            return DayDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun shortMonthName(month: Int): String = when (month) {
            1 -> "Jan"
            2 -> "Feb"
            3 -> "Mar"
            4 -> "Apr"
            5 -> "May"
            6 -> "Jun"
            7 -> "Jul"
            8 -> "Aug"
            9 -> "Sep"
            10 -> "Oct"
            11 -> "Nov"
            else -> "Dec"
        }

        fun fullMonthName(month: Int): String = when (month) {
            1 -> "January"
            2 -> "February"
            3 -> "March"
            4 -> "April"
            5 -> "May"
            6 -> "June"
            7 -> "July"
            8 -> "August"
            9 -> "September"
            10 -> "October"
            11 -> "November"
            else -> "December"
        }
    }
}

enum class DateRangePreset(val label: String) {
    ONE_DAY("1 day"),
    TWO_DAYS("2 days"),
    THREE_DAYS("3 days"),
    FIVE_DAYS("5 days"),
    ONE_WEEK("1 week"),
    CUSTOM("Custom")
}

sealed interface DateRangeSelection {
    val preset: DateRangePreset

    data class Preset(
        override val preset: DateRangePreset,
        val anchorEndDate: DayDate = DayDate.today()
    ) : DateRangeSelection

    data class Custom(
        val startDate: DayDate,
        val endDate: DayDate
    ) : DateRangeSelection {
        override val preset: DateRangePreset = DateRangePreset.CUSTOM
    }

    fun endDate(): DayDate = when (this) {
        is Preset -> anchorEndDate
        is Custom -> maxOf(startDate, endDate)
    }

    fun canStepForward(today: DayDate = DayDate.today()): Boolean = endDate() < today

    fun shiftedBy(deltaDays: Int, today: DayDate = DayDate.today()): DateRangeSelection {
        return when (this) {
            is Preset -> {
                val target = anchorEndDate.plusDays(deltaDays)
                val clamped = if (target > today) today else target
                copy(anchorEndDate = clamped)
            }
            is Custom -> {
                val orderedStart = minOf(startDate, endDate)
                val orderedEnd = maxOf(startDate, endDate)
                val candidateEnd = orderedEnd.plusDays(deltaDays)
                if (candidateEnd > today) {
                    val span = deltaDaysForSpan(orderedStart, orderedEnd)
                    Custom(today.plusDays(-span), today)
                } else {
                    Custom(orderedStart.plusDays(deltaDays), candidateEnd)
                }
            }
        }
    }

    companion object {
        private fun deltaDaysForSpan(start: DayDate, end: DayDate): Int {
            val diffMs = (end.startOfDayMillis() - start.startOfDayMillis()).coerceAtLeast(0L)
            return (diffMs / 86_400_000L).toInt()
        }
    }
}

enum class PastelTone {
    LAVENDER,
    PEACH,
    MINT,
    BUTTER,
    SKY
}

enum class BarTone {
    PRIMARY,
    SECONDARY,
    TERTIARY
}

@Immutable
data class YAxisTick(
    val label: String,
    val fractionFromBottom: Float
)

@Immutable
data class YAxisScale(
    val topValueMs: Long,
    val ticks: List<YAxisTick> // Ordered top-to-bottom
)

@Immutable
data class UsageChartBar(
    val id: String,
    val label: String,
    val showXAxisLabel: Boolean = true,
    val rangeTitle: String,
    val durationMs: Long,
    val heightFraction: Float,
    val pillCount: Int,
    val tone: BarTone
)

@Immutable
data class AppBehaviorMode(
    val title: String,
    val subtitle: String,
    val durationMs: Long,
    val percentage: Int,
    val tone: PastelTone,
    val sourceLabel: String = "By length"
)

@Immutable
data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val categoryLabel: String,
    val isSpotlightApp: Boolean,
    val totalDurationMs: Long,
    val sharePercent: Int,
    val relativeProgress: Float,
    val sessionCount: Int,
    val pickupsPerDay: String,
    val avgSessionDurationMs: Long,
    val longestSessionMs: Long,
    val quickCheckCount: Int,
    val lateNightDurationMs: Long,
    val pastelTone: PastelTone,
    val yAxisScale: YAxisScale? = null,
    val chartBars: List<UsageChartBar> = emptyList(),
    val behaviorModes: List<AppBehaviorMode>,
    val behaviorSourceLabel: String = "By length",
    val spotlightSummaryLine: String,
    val habitInsight: String,
    val appIcon: ImageBitmap? = null
)

@Immutable
data class ManageableAppItem(
    val packageName: String,
    val appName: String,
    val categoryLabel: String,
    val pastelTone: PastelTone,
    val isRecentlyUsed: Boolean,
    val appIcon: ImageBitmap? = null
)

@Immutable
data class TimeWindowBreakdown(
    val label: String,
    val sublabel: String,
    val durationMs: Long,
    val heightFraction: Float,
    val pillCount: Int,
    val topAppName: String,
    val tone: BarTone
)

@Immutable
data class HabitLoopItem(
    val fromApp: String,
    val toApp: String,
    val countPerDayLabel: String,
    val summary: String,
    val tone: PastelTone
)

@Immutable
data class ActionableNudgeItem(
    val title: String,
    val description: String,
    val impactBadge: String,
    val tone: PastelTone
)

@Immutable
data class SpotlightComparisonItem(
    val packageName: String,
    val appName: String,
    val totalDurationMs: Long,
    val summaryText: String,
    val tone: PastelTone,
    val appIcon: ImageBitmap? = null
)

@Immutable
data class BehavioralInsightsSummary(
    val rangeTitle: String,
    val rangeBadge: String,
    val headline: String,
    val summaryBody: String,
    val quickGlanceValue: String,
    val quickGlanceLabel: String,
    val deepFocusValue: String,
    val deepFocusLabel: String,
    val longestBreakValue: String,
    val longestBreakDayLabel: String,
    val longestBreakWindowLabel: String,
    val peakWindowLabel: String,
    val peakWindowDescription: String,
    val windowYAxisScale: YAxisScale,
    val timeWindows: List<TimeWindowBreakdown>,
    val habitLoops: List<HabitLoopItem>,
    val spotlightComparisons: List<SpotlightComparisonItem>,
    val nudges: List<ActionableNudgeItem>
)

@Immutable
data class UsageDashboardSnapshot(
    val eyebrow: String,
    val headerRangeLabel: String,
    val prominentDateLabel: String,
    val canStepForward: Boolean,
    val totalDurationMs: Long,
    val secondarySummaryLabel: String,
    val deltaBadgeLabel: String,
    val deltaIsPositiveImprovement: Boolean,
    val deltaDetailExplanation: String,
    val chartModeLabel: String,
    val yAxisScale: YAxisScale,
    val chartBars: List<UsageChartBar>,
    val mostTimeAppPackage: String?,
    val mostTimeAppName: String,
    val mostTimeDurationMs: Long,
    val mostTimeShareLabel: String,
    val mostOpenedAppPackage: String?,
    val mostOpenedAppName: String,
    val mostOpenedCount: Int,
    val mostOpenedAvgLabel: String,
    val longestSessionPackage: String?,
    val longestSessionMs: Long,
    val longestSessionDetail: String,
    val peakSlotTitle: String,
    val peakSlotLabel: String,
    val peakSlotDurationMs: Long,
    val nightWindDownPercent: Int,
    val apps: List<AppUsageSummary>,
    val insights: BehavioralInsightsSummary
)
