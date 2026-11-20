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
import com.example.settings.ActiveSessionState
import com.example.settings.UserSettings
import com.example.ui.blocking.BlockingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val policyEngine = BlockingPolicyEngine(cooldownMillis = 1600L)
  private val shortsDetector = YouTubeShortsDetector()

  @Volatile private var cachedSession: ActiveSessionState = ActiveSessionState()
  @Volatile private var cachedSettings: UserSettings = UserSettings()
  @Volatile private var protectedPackages: Set<String> = emptySet()

  override fun onServiceConnected() {
    super.onServiceConnected()
    val app = application as FocusGuardApplication
    protectedPackages = EssentialAppsPolicy.getProtectedPackages(this)

    serviceScope.launch {
      app.preferencesRepository.activeSessionFlow.collect { state ->
        cachedSession = state
        if (!state.isActive) {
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
    if (!session.isActive || session.isPaused) return

    val now = System.currentTimeMillis()
    if (session.remainingMillis(now) <= 0L) {
      serviceScope.launch(Dispatchers.IO) {
        app.timerEngine.completeExpiredSessionIfNeeded()
      }
      return
    }

    val pkg = event.packageName?.toString() ?: return
    if (pkg == packageName || pkg in protectedPackages) return

    // 1. Check full-app blocking first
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

    // 2. Smart YouTube Shorts detection (allows normal educational videos, playlists, search, and Home)
    if (pkg in YouTubeShortsDetector.YOUTUBE_PACKAGES && session.smartYoutubeShortsBlocked) {
      val root = findPackageWindowRoot(pkg, event) ?: return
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
    val app = application as FocusGuardApplication
    serviceScope.launch(Dispatchers.IO) {
      app.repository.logBlockedAttempt(blockedPackage, reason)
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

  override fun onInterrupt() {
    // No persistent audio/feedback resources held
  }

  override fun onDestroy() {
    super.onDestroy()
    serviceScope.cancel()
  }
}
