package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.example.FocusGuardApplication
import com.example.blocking.BlockingDecision
import com.example.blocking.BlockingPolicyEngine
import com.example.blocking.EssentialAppsPolicy
import com.example.database.BlockReason
import com.example.services.FocusNotificationHelper
import com.example.services.ServiceDiagnosticsTracker
import com.example.settings.ActiveSessionState
import com.example.settings.UserSettings
import com.example.ui.blocking.BlockingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val policyEngine = BlockingPolicyEngine(cooldownMillis = 1600L)
  private val shortsDetector = YouTubeShortsDetector()
  private val socialReelsDetector = SocialReelsDetector()

  @Volatile private var cachedSession: ActiveSessionState = ActiveSessionState()
  @Volatile private var cachedSettings: UserSettings = UserSettings()
  @Volatile private var protectedPackages: Set<String> = emptySet()
  private var lastTreeScanTimeMillis: Long = 0L
  private var lastTreeScanPackage: String = ""
  private var pendingRetryJob: Job? = null
  private var currentTargetPackage: String = ""

  override fun onServiceConnected() {
    super.onServiceConnected()
    val app = application as FocusGuardApplication
    protectedPackages = EssentialAppsPolicy.getProtectedPackages(this)

    serviceScope.launch {
      app.preferencesRepository.activeSessionFlow.collect { state ->
        cachedSession = state
        if (!state.isActive || state.isBreakActive) {
          policyEngine.resetCooldown()
        }
      }
    }

    serviceScope.launch {
      app.preferencesRepository.settingsFlow.collect { settings ->
        cachedSettings = settings
      }
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    val app = application as FocusGuardApplication
    val session = cachedSession
    if (!session.isActive || session.isPaused || session.isShortBreakActive) return

    val now = System.currentTimeMillis()
    if (session.remainingMillis(now) <= 0L) {
      serviceScope.launch(Dispatchers.IO) {
        app.timerEngine.completeExpiredSessionIfNeeded()
      }
      return
    }

    if (session.isBreakActive) return

    val pkg = event.packageName?.toString() ?: return
    if (pkg == packageName || pkg in protectedPackages) return

    if (pkg != currentTargetPackage) {
      pendingRetryJob?.cancel()
      currentTargetPackage = pkg
    }

    val decision =
      policyEngine.evaluateForegroundPackage(
        packageName = pkg,
        sessionState = session,
        protectedPackages = protectedPackages,
        nowMillis = now,
      )

    if (decision is BlockingDecision.BlockApp) {
      if (policyEngine.shouldTriggerOverlay(pkg, decision.reason, now)) {
        triggerBlockingScreen(
          blockedPackage = pkg,
          reason = decision.reason,
          session = session,
        )
      }
      return
    }

    val needsYoutubeCheck =
      pkg in YouTubeShortsDetector.YOUTUBE_PACKAGES && session.smartYoutubeShortsBlocked
    val needsReelsCheck =
      pkg in session.reelsOnlyPackages && session.smartSocialReelsBlocked
    val needsBrowserCheck =
      pkg in EssentialAppsPolicy.BROWSER_PACKAGES &&
        (session.smartBrowserShortsBlocked || session.smartYoutubeShortsBlocked)

    if (!needsYoutubeCheck && !needsReelsCheck && !needsBrowserCheck) return

    if (
      event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
        pkg == lastTreeScanPackage &&
        (now - lastTreeScanTimeMillis) < TREE_SCAN_THROTTLE_MS
    ) {
      return
    }
    lastTreeScanTimeMillis = now
    lastTreeScanPackage = pkg
    ServiceDiagnosticsTracker.markAccessibilityCheck(blocked = false, note = "Scanned $pkg")

    val root = findPackageWindowRoot(pkg, event)
    if (root == null) {
      // Bounded cold-start retry buffer with lifecycle & target package checks
      if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
        pendingRetryJob?.cancel()
        pendingRetryJob = serviceScope.launch(Dispatchers.Main) {
          delay(65L)
          if (currentTargetPackage == pkg) {
            val retryRoot = findPackageWindowRoot(pkg, event)
            if (retryRoot != null) {
              ServiceDiagnosticsTracker.markAccessibilityCheck(blocked = false, note = "Cold-start retry succeeded: $pkg")
              evaluateAndBlockIfNeeded(pkg, retryRoot, session, System.currentTimeMillis(), needsYoutubeCheck, needsReelsCheck, needsBrowserCheck)
            } else {
              ServiceDiagnosticsTracker.markAccessibilityCheck(blocked = false, note = "Cold-start retry failed (null root): $pkg")
            }
          } else {
            ServiceDiagnosticsTracker.markAccessibilityCheck(blocked = false, note = "Cold-start retry cancelled (package changed)")
          }
        }
      }
      return
    }

    evaluateAndBlockIfNeeded(pkg, root, session, now, needsYoutubeCheck, needsReelsCheck, needsBrowserCheck)
  }

  private fun evaluateAndBlockIfNeeded(
    pkg: String,
    root: AccessibilityNodeInfo,
    session: ActiveSessionState,
    now: Long,
    needsYoutubeCheck: Boolean,
    needsReelsCheck: Boolean,
    needsBrowserCheck: Boolean,
  ) {
    if (needsYoutubeCheck) {
      val snapshot = AccessibilityNodeSnapshotAdapter.captureSafeSnapshot(root)
      val config =
        ShortsDetectionConfig(
          strictFallbackOnAmbiguousReel = cachedSettings.youtubeShortsStrictFallback,
        )
      val detection = shortsDetector.detect(pkg, snapshot, config)
      if (detection.isShorts) {
        if (policyEngine.shouldTriggerOverlay(pkg, BlockReason.YOUTUBE_SHORTS, now)) {
          if (cachedSettings.youtubeShortsAutoBack) {
            performGlobalAction(GLOBAL_ACTION_BACK)
          }
          triggerBlockingScreen(
            blockedPackage = pkg,
            reason = BlockReason.YOUTUBE_SHORTS,
            session = session,
          )
        }
      }
      return
    }

    if (needsReelsCheck) {
      val snapshot = AccessibilityNodeSnapshotAdapter.captureSafeSnapshot(root)
      val reelsMatch = socialReelsDetector.detect(pkg, snapshot)
      if (reelsMatch.isBlockedShortFeed && reelsMatch.reason != null) {
        if (policyEngine.shouldTriggerOverlay(pkg, reelsMatch.reason, now)) {
          if (cachedSettings.youtubeShortsAutoBack) {
            performGlobalAction(GLOBAL_ACTION_BACK)
          }
          triggerBlockingScreen(
            blockedPackage = pkg,
            reason = reelsMatch.reason,
            session = session,
          )
        }
      }
      return
    }

    if (needsBrowserCheck) {
      val snapshot =
        AccessibilityNodeSnapshotAdapter.captureSafeSnapshot(
          root = root,
          allowEditableUrlBars = true,
        )
      val urlMatch =
        ShortFormUrlDetector.detectInBrowserTree(
          packageName = pkg,
          rootNode = snapshot,
          blockYoutubeShorts = session.smartYoutubeShortsBlocked,
          blockSocialReels = session.smartBrowserShortsBlocked,
        )
      if (urlMatch.isBlockedUrl && urlMatch.reason != null) {
        if (policyEngine.shouldTriggerOverlay(pkg, urlMatch.reason, now)) {
          if (cachedSettings.youtubeShortsAutoBack) {
            performGlobalAction(GLOBAL_ACTION_BACK)
          }
          triggerBlockingScreen(
            blockedPackage = pkg,
            reason = urlMatch.reason,
            session = session,
          )
        }
      }
    }
  }

  private fun findPackageWindowRoot(
    packageName: String,
    event: AccessibilityEvent,
  ): AccessibilityNodeInfo? {
    val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
    if (activeRoot != null && activeRoot.packageName?.toString() == packageName) {
      return activeRoot
    }

    val matchingWindowRoot =
      runCatching {
        windows
          ?.firstOrNull { window ->
            window.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
              window.root?.packageName?.toString() == packageName
          }
          ?.root
      }.getOrNull()

    if (matchingWindowRoot != null) return matchingWindowRoot

    val source = runCatching { event.source }.getOrNull()
    if (source != null && source.packageName?.toString() == packageName) {
      return source
    }
    return null
  }

  private fun triggerBlockingScreen(
    blockedPackage: String,
    reason: BlockReason,
    session: ActiveSessionState,
  ) {
    ServiceDiagnosticsTracker.markAccessibilityCheck(
      blocked = true,
      note = "Blocked $blockedPackage (${reason.displayName})",
    )
    val app = application as FocusGuardApplication
    val settingsSnapshot = cachedSettings
    serviceScope.launch(Dispatchers.IO) {
      val displayName = app.appCatalogManager.getAppDisplayName(blockedPackage)
      app.repository.logBlockedAttempt(blockedPackage, reason)
      FocusNotificationHelper.showDistractionBlockedNotification(
        context = this@FocusAccessibilityService,
        settings = settingsSnapshot,
        appName = displayName,
        reason = reason,
        sessionTitle = session.title,
      )
    }

    val intent =
      Intent(this, BlockingActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        putExtra(BlockingActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage)
        putExtra(BlockingActivity.EXTRA_BLOCK_REASON, reason.name)
        putExtra(BlockingActivity.EXTRA_SESSION_TITLE, session.title)
        putExtra(BlockingActivity.EXTRA_GOAL_NOTE, session.goalNote)
        putExtra(BlockingActivity.EXTRA_END_MILLIS, session.endTimeMillis)
      }
    startActivity(intent)
  }

  override fun onInterrupt() {}

  override fun onDestroy() {
    super.onDestroy()
    pendingRetryJob?.cancel()
    serviceScope.cancel()
  }

  companion object {
    private const val TREE_SCAN_THROTTLE_MS = 150L
  }
}
