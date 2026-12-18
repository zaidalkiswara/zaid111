package com.example

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.UsagePermissionHelper
import com.example.model.AppThemeMode
import com.example.ui.PulseViewModel
import com.example.ui.components.PulseBottomNavBar
import com.example.ui.components.PulseTab
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.BehavioralInsightsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UsageDashboardScreen
import com.example.ui.theme.PulseTheme
import kotlinx.coroutines.launch

private const val ROUTE_MAIN_TABS = "main_tabs"
private const val ROUTE_APP_DETAIL = "app_detail/{packageName}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            PulseApp()
        }
    }
}

@Composable
fun PulseApp(viewModel: PulseViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val navController = rememberNavController()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val appCharts by viewModel.appCharts.collectAsStateWithLifecycle()
    val selectedRange by viewModel.selectedRange.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val hiddenPackages by viewModel.hiddenPackages.collectAsStateWithLifecycle()
    val manageableApps by viewModel.manageableApps.collectAsStateWithLifecycle()
    val hasPermission by viewModel.hasPermission.collectAsStateWithLifecycle()
    val isDark = themeMode == AppThemeMode.DARK

    LaunchedEffect(isDark) {
        val barStyle = if (isDark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        activity?.enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle
        )
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshUsageData(forceRefresh = false)
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val activeTab = when (pagerState.currentPage) {
        1 -> PulseTab.INSIGHTS
        2 -> PulseTab.SETTINGS
        else -> PulseTab.OVERVIEW
    }
    val pagerProgress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 2f)

    val navigateToTab: (PulseTab) -> Unit = { tab ->
        val targetPage = tab.ordinal
        if (currentRoute != ROUTE_MAIN_TABS) {
            navController.navigate(ROUTE_MAIN_TABS) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
        coroutineScope.launch {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    PulseTheme(darkTheme = isDark) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                PulseBottomNavBar(
                    activeTab = activeTab,
                    pagerProgress = pagerProgress,
                    onSelectTab = navigateToTab
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = ROUTE_MAIN_TABS,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() }
            ) {
                composable(ROUTE_MAIN_TABS) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (page) {
                            0 -> UsageDashboardScreen(
                                uiState = uiState,
                                selectedRange = selectedRange,
                                onSelectPreset = viewModel::selectPreset,
                                onShiftDate = viewModel::shiftDate,
                                onSelectCustomRange = viewModel::selectCustomRange,
                                onGrantUsageAccess = { UsagePermissionHelper.openUsageAccessSettings(context) },
                                onRefresh = { viewModel.refreshUsageData(forceRefresh = true) },
                                onNavigateToInsights = { navigateToTab(PulseTab.INSIGHTS) },
                                onNavigateToAppDetail = { pkg ->
                                    navController.navigate("app_detail/${Uri.encode(pkg)}")
                                }
                            )

                            1 -> BehavioralInsightsScreen(
                                uiState = uiState,
                                selectedRange = selectedRange,
                                onSelectPreset = viewModel::selectPreset,
                                onShiftDate = viewModel::shiftDate,
                                onSelectCustomRange = viewModel::selectCustomRange,
                                onGrantUsageAccess = { UsagePermissionHelper.openUsageAccessSettings(context) },
                                onRefresh = { viewModel.refreshUsageData(forceRefresh = true) },
                                onNavigateToAppDetail = { pkg ->
                                    navController.navigate("app_detail/${Uri.encode(pkg)}")
                                }
                            )

                            else -> SettingsScreen(
                                themeMode = themeMode,
                                hasUsagePermission = hasPermission,
                                hiddenPackages = hiddenPackages,
                                manageableApps = manageableApps,
                                onSelectTheme = viewModel::setThemeMode,
                                onGrantUsageAccess = { UsagePermissionHelper.openUsageAccessSettings(context) },
                                onRefreshPermission = { viewModel.refreshUsageData(forceRefresh = true) },
                                onLoadManageableApps = { viewModel.loadManageableApps(forceReload = true) },
                                onToggleHiddenApp = viewModel::toggleHiddenApp
                            )
                        }
                    }
                }

                composable(
                    route = ROUTE_APP_DETAIL,
                    arguments = listOf(
                        navArgument("packageName") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val encodedPkg = backStackEntry.arguments?.getString("packageName").orEmpty()
                    val packageName = Uri.decode(encodedPkg)
                    AppDetailScreen(
                        packageName = packageName,
                        uiState = uiState,
                        appCharts = appCharts,
                        selectedRange = selectedRange,
                        onEnsureAppChart = viewModel::ensureAppChartLoaded,
                        onSelectPreset = viewModel::selectPreset,
                        onShiftDate = viewModel::shiftDate,
                        onSelectCustomRange = viewModel::selectCustomRange,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToInsights = { navigateToTab(PulseTab.INSIGHTS) }
                    )
                }
            }
        }
    }
}
