package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.database.StudyMode
import com.example.navigation.FocusRoutes
import com.example.ui.FocusUiState
import com.example.ui.FocusViewModel
import com.example.ui.components.ActiveSessionMiniBar
import com.example.ui.screens.ActiveFocusScreen
import com.example.ui.screens.AppSelectionScreen
import com.example.ui.screens.FocusSetupScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.theme.FocusGuardTheme
import com.example.utils.TimeFormatters

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: FocusViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      FocusGuardTheme(
        themeMode = uiState.settings.themeMode,
        isFocusSessionActive = uiState.isFocusSessionActive,
        isBreakActive = uiState.liveTimer.session.isBreakActive,
      ) {
        if (uiState.isLoaded) {
          FocusGuardRoot(viewModel = viewModel, uiState = uiState)
        } else {
          Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Loading Focus Guard",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
              )
            }
          }
        }
      }
    }
  }
}

private data class TopLevelDestination(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val topLevelDestinations =
  listOf(
    TopLevelDestination(
      route = FocusRoutes.HOME,
      label = "Home",
      selectedIcon = Icons.Rounded.Home,
      unselectedIcon = Icons.Outlined.Home,
      testTag = "nav_home",
    ),
    TopLevelDestination(
      route = FocusRoutes.APPS,
      label = "Apps",
      selectedIcon = Icons.Rounded.Apps,
      unselectedIcon = Icons.Outlined.Apps,
      testTag = "nav_apps",
    ),
    TopLevelDestination(
      route = FocusRoutes.SCHEDULE,
      label = "Schedule",
      selectedIcon = Icons.Rounded.CalendarMonth,
      unselectedIcon = Icons.Outlined.CalendarMonth,
      testTag = "nav_schedule",
    ),
    TopLevelDestination(
      route = FocusRoutes.STATS,
      label = "Statistics",
      selectedIcon = Icons.Rounded.BarChart,
      unselectedIcon = Icons.Outlined.BarChart,
      testTag = "nav_stats",
    ),
    TopLevelDestination(
      route = FocusRoutes.SETTINGS,
      label = "Settings",
      selectedIcon = Icons.Rounded.Settings,
      unselectedIcon = Icons.Outlined.Settings,
      testTag = "nav_settings",
    ),
  )

@Composable
private fun FocusGuardRoot(
  viewModel: FocusViewModel,
  uiState: FocusUiState,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val currentRoute = currentDestination?.route

  val showChrome = currentRoute in topLevelDestinations.map { it.route }
  val startDestination =
    if (uiState.settings.onboardingCompleted) FocusRoutes.HOME else FocusRoutes.ONBOARDING

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.statusBars,
      bottomBar = {
        if (showChrome && !useNavigationRail) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            topLevelDestinations.forEach { dest ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == dest.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTopLevel(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label,
                  )
                },
                label = { Text(dest.label, maxLines = 1) },
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (showChrome && useNavigationRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            topLevelDestinations.forEach { dest ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == dest.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTopLevel(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label,
                  )
                },
                label = { Text(dest.label) },
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
          val activeSession = uiState.liveTimer.session
          AnimatedVisibility(
            visible =
              activeSession.isActive &&
                currentRoute in
                  listOf(FocusRoutes.APPS, FocusRoutes.SCHEDULE, FocusRoutes.STATS, FocusRoutes.SETTINGS),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            ActiveSessionMiniBar(
              title = activeSession.title,
              remainingText = TimeFormatters.formatCountdown(uiState.liveTimer.remainingMillis),
              isPaused = activeSession.isPaused,
              isBreak = activeSession.isBreakActive,
              onClick = { navController.navigate(FocusRoutes.ACTIVE_FOCUS) },
            )
          }

          NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.weight(1f).fillMaxSize(),
          ) {
            composable(FocusRoutes.ONBOARDING) {
              OnboardingScreen(
                permissions = uiState.permissions,
                onRefreshPermissions = viewModel::refreshPermissions,
                onCompleteOnboarding = {
                  viewModel.completeOnboarding()
                  navController.navigate(FocusRoutes.HOME) {
                    popUpTo(FocusRoutes.ONBOARDING) { inclusive = true }
                  }
                },
              )
            }

            composable(FocusRoutes.HOME) {
              HomeScreen(
                uiState = uiState,
                getAppIcon = viewModel::getAppIcon,
                onSelectPresetMinutes = viewModel::selectPresetMinutes,
                onSelectStudyMode = viewModel::selectStudyMode,
                onSetAppBlockMode = viewModel::setAppBlockMode,
                onQuickStartSession = { minutes ->
                  val mode = uiState.selectedStudyMode
                  val workMins =
                    when (mode) {
                      StudyMode.POMODORO_25_5 -> 25
                      StudyMode.DEEP_50_10 -> 50
                      StudyMode.CUSTOM_INTERVALS -> uiState.settings.customWorkMinutes
                      StudyMode.CUSTOM_TIMER -> minutes
                    }
                  viewModel.startFocusSession(
                    title =
                      if (mode == StudyMode.CUSTOM_TIMER) "Deep Study" else mode.displayName,
                    goalNote =
                      uiState.quickGoalNote.ifBlank { "Stay focused on your study session" },
                    durationMinutes = workMins,
                    strictMode = uiState.settings.strictModeDefault,
                    studyMode = mode,
                    onStarted = { navController.navigate(FocusRoutes.ACTIVE_FOCUS) },
                  )
                },
                onEndActiveSession = { viewModel.stopSessionEarly() },
                onOpenFocusSetup = { navController.navigate(FocusRoutes.FOCUS_SETUP) },
                onOpenActiveSession = { navController.navigate(FocusRoutes.ACTIVE_FOCUS) },
                onOpenAppSelection = { navigateTopLevel(FocusRoutes.APPS) },
                onOpenSchedule = { navigateTopLevel(FocusRoutes.SCHEDULE) },
                onOpenSettings = { navigateTopLevel(FocusRoutes.SETTINGS) },
                onUpdateQuickGoal = viewModel::updateQuickGoalNote,
                onApplyProfile = viewModel::applyProfile,
                onAddStudyTask = viewModel::addStudyTask,
                onToggleStudyTask = viewModel::toggleStudyTask,
                onDeleteStudyTask = viewModel::deleteStudyTask,
                onClearCompletedTasks = viewModel::clearCompletedStudyTasks,
                onOpenStatistics = { navigateTopLevel(FocusRoutes.STATS) },
                onUpdateDailyGoalHours = viewModel::setDailyStudyGoalHours,
                onLogManualStudyMinutes = viewModel::logManualStudyMinutes,
              )
            }

            composable(FocusRoutes.APPS) {
              AppSelectionScreen(
                uiState = uiState,
                getAppIcon = viewModel::getAppIcon,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onSelectCategory = viewModel::selectCategoryFilter,
                onSetAppBlockMode = viewModel::setAppBlockMode,
                onSetAppCategory = viewModel::setAppCategory,
                onApplyRecommended = viewModel::applyRecommendedDistractions,
                onSelectAllDistracting = viewModel::selectAllDistractingApps,
                onAllowAllApps = viewModel::allowAllApps,
                onApplyProfile = viewModel::applyProfile,
                onCreateProfile = viewModel::createCustomProfile,
                onDeleteProfile = viewModel::deleteProfile,
                onRefreshApps = viewModel::refreshInstalledApps,
              )
            }

            composable(FocusRoutes.SCHEDULE) {
              ScheduleScreen(
                uiState = uiState,
                onStartModeSession = { mode, workMins, breakMins, cycles, strict ->
                  viewModel.startFocusSession(
                    title = mode.displayName,
                    goalNote = "Scheduled interval focus",
                    durationMinutes = workMins,
                    strictMode = strict,
                    studyMode = mode,
                    breakMinutes = breakMins,
                    totalCycles = cycles,
                    onStarted = { navController.navigate(FocusRoutes.ACTIVE_FOCUS) },
                  )
                },
                onSaveCustomIntervals = viewModel::setCustomIntervals,
                onAddSchedule = viewModel::addSchedule,
                onToggleSchedule = viewModel::toggleSchedule,
                onDeleteSchedule = viewModel::deleteSchedule,
              )
            }

            composable(FocusRoutes.FOCUS_SETUP) {
              FocusSetupScreen(
                uiState = uiState,
                onApplyProfile = viewModel::applyProfile,
                onStartSession = { title, goal, durationMinutes, strict ->
                  viewModel.startFocusSession(
                    title = title,
                    goalNote = goal,
                    durationMinutes = durationMinutes,
                    strictMode = strict,
                    onStarted = {
                      navController.navigate(FocusRoutes.ACTIVE_FOCUS) {
                        popUpTo(FocusRoutes.HOME)
                      }
                    },
                  )
                },
                onAddSchedule = { title, hour, min, dur, days, strict ->
                  viewModel.addSchedule(title, hour, min, dur, days, strict, StudyMode.CUSTOM_TIMER)
                },
                onToggleSchedule = viewModel::toggleSchedule,
                onDeleteSchedule = viewModel::deleteSchedule,
                onOpenAppSelection = { navigateTopLevel(FocusRoutes.APPS) },
                onBack = { navController.popBackStack() },
              )
            }

            composable(FocusRoutes.ACTIVE_FOCUS) {
              ActiveFocusScreen(
                uiState = uiState,
                onPause = viewModel::pauseSession,
                onResume = viewModel::resumeSession,
                onSkipBreak = viewModel::skipBreak,
                onStopSession = {
                  viewModel.stopSessionEarly {
                    navController.popBackStack(FocusRoutes.HOME, inclusive = false)
                  }
                },
                onBackToHome = {
                  navController.popBackStack(FocusRoutes.HOME, inclusive = false)
                },
                onExtendSession = viewModel::extendActiveSession,
                onSelectSoundscape = viewModel::selectSoundscape,
                onSetSoundscapeVolume = viewModel::setSoundscapeVolume,
                onAddStudyTask = viewModel::addStudyTask,
                onToggleStudyTask = viewModel::toggleStudyTask,
                onDeleteStudyTask = viewModel::deleteStudyTask,
                onClearCompletedTasks = viewModel::clearCompletedStudyTasks,
                onStartShortBreak = viewModel::startShortBreak,
                onEndShortBreak = viewModel::endShortBreak,
              )
            }

            composable(FocusRoutes.STATS) {
              StatisticsScreen(
                uiState = uiState,
                onExportCsvRequested = viewModel::buildCsvReport,
              )
            }

            composable(FocusRoutes.SETTINGS) {
              SettingsScreen(
                uiState = uiState,
                onSetThemeMode = viewModel::setThemeMode,
                onSetDefaultDuration = viewModel::setDefaultDurationMinutes,
                onSetDailyGoalMinutes = viewModel::setDailyGoalMinutes,
                onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                onSetNotificationPreferences = viewModel::setNotificationPreferences,
                onSetSmartYoutubeShorts = viewModel::setSmartYoutubeShortsEnabled,
                onSetSmartSocialReels = viewModel::setSmartSocialReelsEnabled,
                onSetSmartBrowserShorts = viewModel::setSmartBrowserShortsEnabled,
                onSetYoutubeAutoBack = viewModel::setYoutubeShortsAutoBack,
                onSetYoutubeStrictFallback = viewModel::setYoutubeShortsStrictFallback,
                onSetStrictModeDefault = viewModel::setStrictModeDefault,
                onSetStrictRecoveryConfig = viewModel::setStrictRecoveryConfig,
                onRefreshPermissions = viewModel::refreshPermissions,
                onResetAllData = viewModel::resetAllLocalData,
                onOpenPrivacyAndAbout = { navController.navigate(FocusRoutes.PRIVACY) },
              )
            }

            composable(FocusRoutes.PRIVACY) {
              PrivacyPolicyScreen(onBack = { navController.popBackStack() })
            }
          }
        }
      }
    }
  }
}
