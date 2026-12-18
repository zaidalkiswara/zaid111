package com.example.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.DateRangeSelection
import com.example.model.DayDate
import com.example.model.ManageableAppItem
import com.example.model.PastelTone
import com.example.model.UsageChartBar
import com.example.model.UsageDashboardSnapshot
import com.example.model.YAxisScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

class UsageStatsRepository(private val context: Context) {

    private data class CachedIcon(val bitmap: ImageBitmap?)

    private data class CachedUsageWindow(
        val windowStartMs: Long,
        val windowEndMs: Long,
        val endDay: DayDate,
        val parsedPeriod: ParsedUsagePeriod,
        val cachedAtMs: Long
    )

    private data class ResolvedPeriods(
        val today: DayDate,
        val days: List<DayDate>,
        val nowMs: Long,
        val currentPeriod: ParsedUsagePeriod,
        val previousPeriod: ParsedUsagePeriod,
        val aggregateFallbackByPkg: Map<String, Long>
    )

    private val iconCache = ConcurrentHashMap<String, CachedIcon>()
    private val metadataCache = ConcurrentHashMap<String, AppMetadata>()

    @Volatile
    private var systemIgnoredPackagesCache: Set<String>? = null

    @Volatile
    private var userHiddenPackages: Set<String> = emptySet()

    private val cacheMutex = Mutex()

    @Volatile
    private var cachedFourteenDayWindow: CachedUsageWindow? = null

    @Volatile
    private var lastOutOfWindowPeriod: CachedUsageWindow? = null

    fun setUserHiddenPackages(hidden: Set<String>) {
        val frozen = hidden.toSet()
        if (frozen == userHiddenPackages) return
        userHiddenPackages = frozen
        cachedFourteenDayWindow = null
        lastOutOfWindowPeriod = null
    }

    fun hasUsagePermission(): Boolean = UsagePermissionHelper.hasUsageStatsPermission(context)

    suspend fun loadDashboard(
        selection: DateRangeSelection,
        forceRefresh: Boolean = false
    ): UsageDashboardSnapshot = withContext(Dispatchers.IO) {
        val resolved = resolvePeriods(selection, forceRefresh)
        val allPackages = (resolved.currentPeriod.sessions.map { it.packageName } +
            resolved.previousPeriod.sessions.map { it.packageName } +
            resolved.aggregateFallbackByPkg.keys +
            UsageStatsAnalyzer.SPOTLIGHT_CORE_PACKAGES).toSet()

        val metadataMap = allPackages.associateWith { resolveAppMetadata(it) }

        val snapshot = UsageStatsAnalyzer.buildDashboardSnapshot(
            selection = selection,
            days = resolved.days,
            currentPeriod = resolved.currentPeriod,
            previousPeriod = resolved.previousPeriod,
            metadataMap = metadataMap,
            aggregateFallbackByPkg = resolved.aggregateFallbackByPkg,
            today = resolved.today,
            nowMs = resolved.nowMs
        )

        snapshot.copy(
            apps = snapshot.apps.map { app ->
                app.copy(appIcon = loadAppIcon(app.packageName))
            },
            insights = snapshot.insights.copy(
                spotlightComparisons = snapshot.insights.spotlightComparisons.map { item ->
                    item.copy(appIcon = loadAppIcon(item.packageName))
                }
            )
        )
    }

    suspend fun loadAppChart(
        packageName: String,
        selection: DateRangeSelection
    ): Pair<YAxisScale, List<UsageChartBar>> = withContext(Dispatchers.IO) {
        val resolved = resolvePeriods(selection, forceRefresh = false)
        UsageStatsAnalyzer.buildAppChart(
            packageName = packageName,
            days = resolved.days,
            currentPeriod = resolved.currentPeriod,
            aggregateFallbackByPkg = resolved.aggregateFallbackByPkg,
            nowMs = resolved.nowMs
        )
    }

    suspend fun loadManageableApps(): List<ManageableAppItem> = withContext(Dispatchers.IO) {
        val systemIgnored = resolveSystemIgnoredPackages() + context.packageName
        val pm = context.packageManager

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installedPackages = runCatching {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
            resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
        }.getOrDefault(emptySet())

        val recentPackages = if (hasUsagePermission()) {
            val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val nowMs = System.currentTimeMillis()
            val fourteenDayStartMs = DayDate.today().plusDays(-13).startOfDayMillis()
            queryAggregateFallback(manager, fourteenDayStartMs, nowMs, systemIgnored).keys
        } else {
            emptySet()
        }

        val allCandidatePackages = (installedPackages + recentPackages + userHiddenPackages)
            .filter { it !in systemIgnored }

        allCandidatePackages.map { pkg ->
            val meta = resolveAppMetadata(pkg)
            ManageableAppItem(
                packageName = pkg,
                appName = meta.appName,
                categoryLabel = meta.categoryLabel,
                pastelTone = meta.pastelTone,
                isRecentlyUsed = pkg in recentPackages,
                appIcon = loadAppIcon(pkg)
            )
        }.sortedWith(
            compareByDescending<ManageableAppItem> { it.isRecentlyUsed }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.appName }
        )
    }

    private suspend fun resolvePeriods(
        selection: DateRangeSelection,
        forceRefresh: Boolean
    ): ResolvedPeriods = cacheMutex.withLock {
        val today = DayDate.today()
        val days = UsageStatsAnalyzer.resolveDateRange(selection, today)
        val nowMs = System.currentTimeMillis()
        val startMs = days.first().startOfDayMillis()
        val endMs = min(days.last().endOfDayMillis(), nowMs)

        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val ignoredPackages = resolveIgnoredPackages()

        val fourteenDayStartMs = today.plusDays(-13).startOfDayMillis()
        val fitsFourteenDayWindow = startMs >= fourteenDayStartMs && days.last() <= today

        if (fitsFourteenDayWindow) {
            val existing = cachedFourteenDayWindow
            val window = if (
                existing != null &&
                !forceRefresh &&
                (nowMs - existing.cachedAtMs) < USAGE_CACHE_TTL_MS &&
                startMs >= existing.windowStartMs &&
                days.last() <= existing.endDay
            ) {
                existing
            } else {
                val rawEvents = queryRawEvents(usageStatsManager, fourteenDayStartMs, nowMs)
                val parsed = UsageStatsAnalyzer.parseEvents(
                    events = rawEvents,
                    windowStartMs = fourteenDayStartMs,
                    windowEndMs = nowMs,
                    ignoredPackages = ignoredPackages
                )
                CachedUsageWindow(
                    windowStartMs = fourteenDayStartMs,
                    windowEndMs = nowMs,
                    endDay = today,
                    parsedPeriod = parsed,
                    cachedAtMs = nowMs
                ).also { cachedFourteenDayWindow = it }
            }

            val effectiveEndMs = min(days.last().endOfDayMillis(), window.windowEndMs)
            val (prevStartMs, prevEndMs) = UsageStatsAnalyzer.computePreviousWindow(days, startMs, effectiveEndMs)
            val currentPeriod = slicePeriod(window.parsedPeriod, startMs, effectiveEndMs)
            val prevPeriod = if (prevStartMs >= window.windowStartMs && prevEndMs <= window.windowEndMs) {
                slicePeriod(window.parsedPeriod, prevStartMs, prevEndMs)
            } else {
                val prevEvents = queryRawEvents(usageStatsManager, prevStartMs, prevEndMs)
                UsageStatsAnalyzer.parseEvents(
                    events = prevEvents,
                    windowStartMs = prevStartMs,
                    windowEndMs = prevEndMs,
                    ignoredPackages = ignoredPackages
                )
            }
            val aggregateFallback = if (currentPeriod.sessions.isEmpty()) {
                queryAggregateFallback(usageStatsManager, startMs, effectiveEndMs, ignoredPackages)
            } else {
                emptyMap()
            }

            return@withLock ResolvedPeriods(
                today = today,
                days = days,
                nowMs = min(nowMs, window.windowEndMs),
                currentPeriod = currentPeriod,
                previousPeriod = prevPeriod,
                aggregateFallbackByPkg = aggregateFallback
            )
        }

        // Fallback path for custom/historical ranges older than 14 days
        val cachedCustom = lastOutOfWindowPeriod
        val currentPeriod = if (
            !forceRefresh &&
            cachedCustom != null &&
            (nowMs - cachedCustom.cachedAtMs) < USAGE_CACHE_TTL_MS &&
            cachedCustom.windowStartMs == startMs &&
            cachedCustom.endDay == days.last()
        ) {
            cachedCustom.parsedPeriod
        } else {
            val currentEvents = queryRawEvents(usageStatsManager, startMs, endMs)
            UsageStatsAnalyzer.parseEvents(
                events = currentEvents,
                windowStartMs = startMs,
                windowEndMs = endMs,
                ignoredPackages = ignoredPackages
            ).also { parsed ->
                lastOutOfWindowPeriod = CachedUsageWindow(
                    windowStartMs = startMs,
                    windowEndMs = endMs,
                    endDay = days.last(),
                    parsedPeriod = parsed,
                    cachedAtMs = nowMs
                )
            }
        }

        val (prevStartMs, prevEndMs) = UsageStatsAnalyzer.computePreviousWindow(days, startMs, endMs)
        val prevEvents = queryRawEvents(usageStatsManager, prevStartMs, prevEndMs)
        val prevPeriod = UsageStatsAnalyzer.parseEvents(
            events = prevEvents,
            windowStartMs = prevStartMs,
            windowEndMs = prevEndMs,
            ignoredPackages = ignoredPackages
        )

        val aggregateFallback = if (currentPeriod.sessions.isEmpty()) {
            queryAggregateFallback(usageStatsManager, startMs, endMs, ignoredPackages)
        } else {
            emptyMap()
        }

        ResolvedPeriods(
            today = today,
            days = days,
            nowMs = nowMs,
            currentPeriod = currentPeriod,
            previousPeriod = prevPeriod,
            aggregateFallbackByPkg = aggregateFallback
        )
    }

    private fun slicePeriod(
        period: ParsedUsagePeriod,
        startMs: Long,
        endMs: Long
    ): ParsedUsagePeriod {
        if (endMs <= startMs) return ParsedUsagePeriod(emptyList(), emptyList())
        val slicedSessions = ArrayList<AppSession>()
        for (session in period.sessions) {
            if (session.endMs <= startMs || session.startMs >= endMs) continue
            val clampedStart = max(session.startMs, startMs)
            val clampedEnd = min(session.endMs, endMs)
            if (clampedEnd - clampedStart >= UsageStatsAnalyzer.MIN_SESSION_MS) {
                slicedSessions += session.copy(startMs = clampedStart, endMs = clampedEnd)
            }
        }
        val slicedPickups = period.pickupTimestampsMs.filter { it in startMs..endMs }
        return ParsedUsagePeriod(
            sessions = slicedSessions,
            pickupTimestampsMs = slicedPickups
        )
    }

    private fun queryRawEvents(
        manager: UsageStatsManager?,
        startMs: Long,
        endMs: Long
    ): List<RawUsageEvent> {
        if (manager == null || endMs <= startMs) return emptyList()
        val list = mutableListOf<RawUsageEvent>()
        try {
            val usageEvents = manager.queryEvents(startMs, endMs) ?: return emptyList()
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val pkg = event.packageName ?: ""
                list += RawUsageEvent(
                    packageName = pkg,
                    eventType = event.eventType,
                    timestampMs = event.timeStamp,
                    className = event.className
                )
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        return list
    }

    private fun queryAggregateFallback(
        manager: UsageStatsManager?,
        startMs: Long,
        endMs: Long,
        ignoredPackages: Set<String>
    ): Map<String, Long> {
        if (manager == null || endMs <= startMs) return emptyMap()
        return try {
            val statsMap = manager.queryAndAggregateUsageStats(startMs, endMs)
            statsMap.entries
                .filter { it.key !in ignoredPackages && it.value.totalTimeInForeground > 1_500L }
                .associate { it.key to it.value.totalTimeInForeground }
        } catch (_: SecurityException) {
            emptyMap()
        }
    }

    private fun resolveIgnoredPackages(): Set<String> =
        resolveSystemIgnoredPackages() + userHiddenPackages

    private fun resolveSystemIgnoredPackages(): Set<String> {
        systemIgnoredPackagesCache?.let { return it }
        val ignored = mutableSetOf(
            "android",
            "com.android.systemui",
            // Settings
            "com.android.settings",
            "com.samsung.android.settings",
            // Permission controller & package installer
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            "com.samsung.android.permissioncontroller",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            // Clock
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.oneplus.deskclock",
            "com.android.alarmclock",
            "com.coloros.alarmclock",
            // Calculator
            "com.google.android.calculator",
            "com.android.calculator2",
            "com.sec.android.app.popupcalculator",
            "com.oneplus.calculator",
            "com.miui.calculator",
            "com.coloros.calculator"
        )

        val pm = context.packageManager
        fun queryPackages(intent: Intent, systemOnly: Boolean): List<String> {
            return runCatching {
                val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, 0)
                }
                resolved.mapNotNull { info ->
                    val actInfo = info.activityInfo ?: return@mapNotNull null
                    if (systemOnly) {
                        val flags = actInfo.applicationInfo?.flags ?: 0
                        val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                            (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                        if (!isSystem) return@mapNotNull null
                    }
                    actInfo.packageName
                }
            }.getOrDefault(emptyList())
        }

        // Home launchers
        ignored += queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), systemOnly = false)
        // System Settings
        ignored += queryPackages(Intent(Settings.ACTION_SETTINGS), systemOnly = true)
        // System Clock
        ignored += queryPackages(Intent(AlarmClock.ACTION_SHOW_ALARMS), systemOnly = true)
        ignored += queryPackages(Intent(AlarmClock.ACTION_SET_ALARM), systemOnly = true)
        // System Calculator
        ignored += queryPackages(
            Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_CALCULATOR"),
            systemOnly = true
        )

        val frozen = ignored.toSet()
        systemIgnoredPackagesCache = frozen
        return frozen
    }

    private fun resolveAppMetadata(packageName: String): AppMetadata {
        metadataCache[packageName]?.let { return it }
        val pm = context.packageManager
        val meta = try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            val label = pm.getApplicationLabel(appInfo).toString().ifBlank {
                UsageStatsAnalyzer.formatPackageFallback(packageName)
            }
            val (categoryLabel, isIntentional, tone) = classifyApp(packageName, appInfo)
            AppMetadata(
                packageName = packageName,
                appName = label,
                categoryLabel = categoryLabel,
                isIntentionalCategory = isIntentional,
                pastelTone = tone
            )
        } catch (_: PackageManager.NameNotFoundException) {
            val (categoryLabel, isIntentional, tone) = classifyByPackageName(packageName)
            AppMetadata(
                packageName = packageName,
                appName = UsageStatsAnalyzer.formatPackageFallback(packageName),
                categoryLabel = categoryLabel,
                isIntentionalCategory = isIntentional,
                pastelTone = tone
            )
        }
        metadataCache[packageName] = meta
        return meta
    }

    private fun classifyApp(packageName: String, appInfo: ApplicationInfo): Triple<String, Boolean, PastelTone> {
        val lower = packageName.lowercase()
        when {
            lower.contains("whatsapp") || lower.contains("telegram") || lower.contains("signal") ||
                lower.contains("messaging") || lower.contains("dialer") ->
                return Triple("Messaging", true, PastelTone.MINT)
            lower.contains("instagram") || lower.contains("tiktok") || lower.contains("musically") ||
                lower.contains("twitter") || lower.contains("reddit") || lower.contains("facebook") ->
                return Triple("Social", false, PastelTone.PEACH)
            lower.contains("youtube") || lower.contains("netflix") || lower.contains("twitch") ->
                return Triple("Video", false, PastelTone.BUTTER)
            lower.contains("chrome") || lower.contains("browser") || lower.contains("firefox") ->
                return Triple("Browser", true, PastelTone.LAVENDER)
            lower.contains("maps") || lower.contains("docs") || lower.contains("calendar") ||
                lower.contains("slack") || lower.contains("notion") || lower.contains("gmail") ->
                return Triple("Productivity", true, PastelTone.SKY)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return when (appInfo.category) {
                ApplicationInfo.CATEGORY_SOCIAL -> Triple("Social", false, PastelTone.PEACH)
                ApplicationInfo.CATEGORY_VIDEO -> Triple("Video", false, PastelTone.BUTTER)
                ApplicationInfo.CATEGORY_GAME -> Triple("Games", false, PastelTone.PEACH)
                ApplicationInfo.CATEGORY_AUDIO -> Triple("Audio", true, PastelTone.SKY)
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> Triple("Productivity", true, PastelTone.LAVENDER)
                ApplicationInfo.CATEGORY_MAPS -> Triple("Navigation", true, PastelTone.MINT)
                ApplicationInfo.CATEGORY_NEWS -> Triple("Reading", true, PastelTone.SKY)
                else -> Triple("Utilities", true, UsageStatsAnalyzer.deterministicTone(packageName))
            }
        }
        return Triple("App", true, UsageStatsAnalyzer.deterministicTone(packageName))
    }

    private fun classifyByPackageName(packageName: String): Triple<String, Boolean, PastelTone> {
        val lower = packageName.lowercase()
        return when {
            lower.contains("instagram") || lower.contains("social") ->
                Triple("Social", false, PastelTone.PEACH)
            lower.contains("youtube") || lower.contains("video") ->
                Triple("Video", false, PastelTone.BUTTER)
            lower.contains("whatsapp") || lower.contains("chat") ->
                Triple("Messaging", true, PastelTone.MINT)
            else -> Triple("App", true, UsageStatsAnalyzer.deterministicTone(packageName))
        }
    }

    private fun loadAppIcon(packageName: String): ImageBitmap? {
        iconCache[packageName]?.let { return it.bitmap }
        val iconBitmap = try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(drawable)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
        iconCache[packageName] = CachedIcon(iconBitmap)
        return iconBitmap
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap? {
        if (drawable is BitmapDrawable) {
            val bmp = drawable.bitmap ?: return null
            if (bmp.width <= MAX_ICON_PX && bmp.height <= MAX_ICON_PX) {
                return bmp
            }
            val scale = MAX_ICON_PX.toFloat() / max(bmp.width, bmp.height).toFloat()
            val targetW = (bmp.width * scale).toInt().coerceAtLeast(1)
            val targetH = (bmp.height * scale).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(bmp, targetW, targetH, true)
        }
        val rawW = drawable.intrinsicWidth.takeIf { it > 0 } ?: MAX_ICON_PX
        val rawH = drawable.intrinsicHeight.takeIf { it > 0 } ?: MAX_ICON_PX
        val scale = if (rawW > MAX_ICON_PX || rawH > MAX_ICON_PX) {
            MAX_ICON_PX.toFloat() / max(rawW, rawH).toFloat()
        } else {
            1f
        }
        val width = (rawW * scale).toInt().coerceIn(1, MAX_ICON_PX)
        val height = (rawH * scale).toInt().coerceIn(1, MAX_ICON_PX)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private companion object {
        private const val MAX_ICON_PX = 96
        private const val USAGE_CACHE_TTL_MS = 60_000L
    }
}
