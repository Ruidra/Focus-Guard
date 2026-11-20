package com.example

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.accessibility.DetectionConfidence
import com.example.accessibility.ShortsDetectionConfig
import com.example.accessibility.UiNodeSnapshot
import com.example.accessibility.YouTubeShortsDetector
import com.example.blocking.BlockingDecision
import com.example.blocking.BlockingPolicyEngine
import com.example.blocking.EssentialAppsPolicy
import com.example.database.BlockReason
import com.example.database.BlockedAppStat
import com.example.database.FocusDatabase
import com.example.database.FocusSessionEntity
import com.example.database.SessionStatus
import com.example.settings.ActiveSessionState
import com.example.settings.FocusPreferencesRepository
import com.example.statistics.StatisticsCalculator
import com.example.timer.FocusTimerEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FocusGuardEngineTest {

  private val detector = YouTubeShortsDetector()
  private val policyEngine = BlockingPolicyEngine(cooldownMillis = 1500L)

  private fun installMockApp(context: Context, packageName: String, label: String) {
    val shadowPm = Shadows.shadowOf(context.packageManager)
    val appInfo =
      ApplicationInfo().apply {
        this.packageName = packageName
        nonLocalizedLabel = label
      }
    val pkgInfo =
      PackageInfo().apply {
        this.packageName = packageName
        this.applicationInfo = appInfo
      }
    shadowPm.installPackage(pkgInfo)
  }

  @Test
  fun `detects only installed Instagram, Facebook, and WhatsApp packages via PackageManager`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertTrue(EssentialAppsPolicy.getInstalledFeaturedSocialApps(context).isEmpty())

    installMockApp(context, EssentialAppsPolicy.INSTAGRAM_PACKAGE, "Instagram")
    installMockApp(context, EssentialAppsPolicy.WHATSAPP_PACKAGE, "WhatsApp")

    val partial = EssentialAppsPolicy.getInstalledFeaturedSocialApps(context)
    assertEquals(2, partial.size)
    assertEquals(
      listOf(EssentialAppsPolicy.INSTAGRAM_PACKAGE, EssentialAppsPolicy.WHATSAPP_PACKAGE),
      partial.map { it.packageName },
    )
    assertFalse(partial.any { it.packageName == EssentialAppsPolicy.FACEBOOK_PACKAGE })

    installMockApp(context, EssentialAppsPolicy.FACEBOOK_PACKAGE, "Facebook")
    val allThree = EssentialAppsPolicy.getInstalledFeaturedSocialApps(context)
    assertEquals(3, allThree.size)
    assertEquals(listOf("Instagram", "Facebook", "WhatsApp"), allThree.map { it.displayName })
  }

  @Test
  fun `blocks Instagram, Facebook, and WhatsApp for 2h session while allowing unselected apps, calls, and SMS`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val protectedPackages = EssentialAppsPolicy.getProtectedPackages(context)
    val now = 1_700_000_000_000L
    val session =
      ActiveSessionState(
        isActive = true,
        sessionId = 1L,
        title = "2h Focus",
        startTimeMillis = now,
        endTimeMillis = now + 120 * 60_000L,
        totalDurationMillis = 120 * 60_000L,
        blockedPackages =
          setOf(
            EssentialAppsPolicy.INSTAGRAM_PACKAGE,
            EssentialAppsPolicy.FACEBOOK_PACKAGE,
            EssentialAppsPolicy.WHATSAPP_PACKAGE,
          ),
        smartYoutubeShortsBlocked = true,
      )

    assertTrue(
      policyEngine.evaluateForegroundPackage(
        EssentialAppsPolicy.INSTAGRAM_PACKAGE,
        session,
        protectedPackages,
        now,
      ) is BlockingDecision.BlockApp
    )
    assertTrue(
      policyEngine.evaluateForegroundPackage(
        EssentialAppsPolicy.FACEBOOK_PACKAGE,
        session,
        protectedPackages,
        now,
      ) is BlockingDecision.BlockApp
    )
    assertTrue(
      policyEngine.evaluateForegroundPackage(
        EssentialAppsPolicy.WHATSAPP_PACKAGE,
        session,
        protectedPackages,
        now,
      ) is BlockingDecision.BlockApp
    )

    // Unselected app stays allowed
    assertEquals(
      BlockingDecision.Allow,
      policyEngine.evaluateForegroundPackage("com.android.chrome", session, protectedPackages, now),
    )

    // Samsung + AOSP phone calls, emergency calling, and SMS remain allowed
    assertEquals(
      BlockingDecision.Allow,
      policyEngine.evaluateForegroundPackage("com.samsung.android.dialer", session, protectedPackages, now),
    )
    assertEquals(
      BlockingDecision.Allow,
      policyEngine.evaluateForegroundPackage("com.samsung.android.incallui", session, protectedPackages, now),
    )
    assertEquals(
      BlockingDecision.Allow,
      policyEngine.evaluateForegroundPackage("com.android.emergency", session, protectedPackages, now),
    )
    assertEquals(
      BlockingDecision.Allow,
      policyEngine.evaluateForegroundPackage("com.samsung.android.messaging", session, protectedPackages, now),
    )
    assertEquals(
      BlockingDecision.Allow,
      policyEngine.evaluateForegroundPackage("com.google.android.apps.messaging", session, protectedPackages, now),
    )

    // Anti-spam cooldown prevents relaunching blocking overlay repeatedly
    assertTrue(
      policyEngine.shouldTriggerOverlay(
        EssentialAppsPolicy.WHATSAPP_PACKAGE,
        BlockReason.BLOCKED_APP,
        now,
      )
    )
    assertFalse(
      policyEngine.shouldTriggerOverlay(
        EssentialAppsPolicy.WHATSAPP_PACKAGE,
        BlockReason.BLOCKED_APP,
        now + 500L,
      )
    )
    assertTrue(
      policyEngine.shouldTriggerOverlay(
        EssentialAppsPolicy.WHATSAPP_PACKAGE,
        BlockReason.BLOCKED_APP,
        now + 2000L,
      )
    )
  }

  @Test
  fun `restoreAfterBootOrRestart keeps unexpired session active and auto-completes expired session`() =
    runTest {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val prefs = FocusPreferencesRepository(context)
      try {
        prefs.resetAllSettingsAndSession()
        val engine = FocusTimerEngine(context, prefs, db.focusSessionDao())

        val activeId =
          engine.startSession(
            title = "2h Study",
            goalNote = "Chemistry chapters",
            durationMinutes = 120,
            blockedPackages = setOf(EssentialAppsPolicy.INSTAGRAM_PACKAGE),
            smartYoutubeShortsBlocked = true,
            strictMode = false,
          )
        engine.restoreAfterBootOrRestart()
        val restored = prefs.getActiveSessionOnce()
        assertTrue(restored.isActive)
        assertEquals(activeId, restored.sessionId)
        assertTrue(restored.remainingMillis(System.currentTimeMillis()) > 110 * 60_000L)

        // Simulate expired session across reboot
        val pastEnd = System.currentTimeMillis() - 10_000L
        prefs.setActiveSession(
          restored.copy(
            startTimeMillis = pastEnd - 120 * 60_000L,
            endTimeMillis = pastEnd,
          )
        )
        engine.restoreAfterBootOrRestart()
        val afterExpiry = prefs.getActiveSessionOnce()
        assertFalse(afterExpiry.isActive)
        val completedRow = db.focusSessionDao().getSessionById(activeId)
        assertEquals(SessionStatus.COMPLETED, completedRow?.status)
      } finally {
        prefs.resetAllSettingsAndSession()
        db.close()
      }
    }

  @Test
  fun `normal YouTube educational video playback including Like and Remix buttons is never blocked`() {
    val normalVideoTree =
      UiNodeSnapshot(
        viewIdResourceName = "com.google.android.youtube:id/next_gen_watch_layout",
        children =
          listOf(
            UiNodeSnapshot(viewIdResourceName = "com.google.android.youtube:id/watch_player"),
            UiNodeSnapshot(
              viewIdResourceName = "com.google.android.youtube:id/watch_while_time_bar_view"
            ),
            UiNodeSnapshot(contentDescription = "Enter fullscreen"),
            UiNodeSnapshot(contentDescription = "like this video along with 4,200 other people"),
            UiNodeSnapshot(text = "Remix"),
            UiNodeSnapshot(text = "Linear Algebra Lecture 1 - MIT OpenCourseWare"),
          ),
      )

    val result = detector.detect(EssentialAppsPolicy.YOUTUBE_PACKAGE, normalVideoTree)
    assertFalse(result.isShorts)
    assertEquals("standard_watch_protection", result.matchedRule)

    // Even if future YouTube renames watch_player IDs, normal watch buttons must fail safely
    val renamedWatchTree =
      UiNodeSnapshot(
        children =
          listOf(
            UiNodeSnapshot(contentDescription = "like this video along with 4,200 other people"),
            UiNodeSnapshot(text = "Remix"),
            UiNodeSnapshot(contentDescription = "Video quality"),
          )
      )
    val renamedResult = detector.detect(EssentialAppsPolicy.YOUTUBE_PACKAGE, renamedWatchTree)
    assertFalse(renamedResult.isShorts)
  }

  @Test
  fun `YouTube Home screen with visible Shorts shelf and unselected Shorts tab stays allowed`() {
    val homeWithShelf =
      UiNodeSnapshot(
        viewIdResourceName = "com.google.android.youtube:id/results",
        children =
          listOf(
            UiNodeSnapshot(contentDescription = "Home", isSelected = true),
            UiNodeSnapshot(contentDescription = "Shorts", isSelected = false),
            UiNodeSnapshot(contentDescription = "Subscriptions", isSelected = false),
            UiNodeSnapshot(text = "Shorts"), // Shelf header on Home
            UiNodeSnapshot(text = "CS50 2025 Lecture 1 - Scratch"),
          ),
      )

    val result = detector.detect(EssentialAppsPolicy.YOUTUBE_PACKAGE, homeWithShelf)
    assertFalse(result.isShorts)
  }

  @Test
  fun `YouTube Search screen including Shorts filter chip stays allowed`() {
    val searchTree =
      UiNodeSnapshot(
        viewIdResourceName = "com.google.android.youtube:id/results",
        children =
          listOf(
            UiNodeSnapshot(
              viewIdResourceName = "com.google.android.youtube:id/search_edit_text",
              text = "shorts study guide",
            ),
            UiNodeSnapshot(contentDescription = "Shorts", isSelected = true),
            UiNodeSnapshot(text = "Organic Chemistry Playlist"),
          ),
      )

    val result = detector.detect(EssentialAppsPolicy.YOUTUBE_PACKAGE, searchTree)
    assertFalse(result.isShorts)
  }

  @Test
  fun `YouTube Shorts navigation and Shorts playback are blocked`() {
    val shortsNavSelected =
      UiNodeSnapshot(
        viewIdResourceName = "com.google.android.youtube:id/bottom_bar_container",
        children =
          listOf(
            UiNodeSnapshot(contentDescription = "Home", isSelected = false),
            UiNodeSnapshot(contentDescription = "Shorts", isSelected = true),
          ),
      )
    val navResult = detector.detect(EssentialAppsPolicy.YOUTUBE_PACKAGE, shortsNavSelected)
    assertTrue(navResult.isShorts)
    assertEquals("selected_shorts_tab", navResult.matchedRule)

    val shortsPlayerTree =
      UiNodeSnapshot(
        viewIdResourceName = "com.google.android.youtube:id/reel_watch_fragment_root",
        children =
          listOf(
            UiNodeSnapshot(viewIdResourceName = "com.google.android.youtube:id/reel_recycler"),
            UiNodeSnapshot(contentDescription = "Pause short"),
            UiNodeSnapshot(contentDescription = "Remix this short"),
          ),
      )
    val playerResult = detector.detect(EssentialAppsPolicy.YOUTUBE_PACKAGE, shortsPlayerTree)
    assertTrue(playerResult.isShorts)
    assertEquals(DetectionConfidence.HIGH, playerResult.confidence)

    val controlClusterTree =
      UiNodeSnapshot(
        children =
          listOf(
            UiNodeSnapshot(contentDescription = "Pause short"),
            UiNodeSnapshot(contentDescription = "Like this short"),
          )
      )
    val clusterResult =
      detector.detect(
        EssentialAppsPolicy.YOUTUBE_PACKAGE,
        controlClusterTree,
        ShortsDetectionConfig(),
      )
    assertTrue(clusterResult.isShorts)
  }

  @Test
  fun `uncertain YouTube accessibility hierarchy fails safely without blocking`() {
    val emptyTree = UiNodeSnapshot()
    assertFalse(detector.detect(EssentialAppsPolicy.YOUTUBE_PACKAGE, emptyTree).isShorts)
    assertFalse(detector.detect(EssentialAppsPolicy.YOUTUBE_PACKAGE, null).isShorts)

    val singleWeakSignal =
      UiNodeSnapshot(
        children = listOf(UiNodeSnapshot(contentDescription = "Pause short"))
      )
    assertFalse(
      detector.detect(
        EssentialAppsPolicy.YOUTUBE_PACKAGE,
        singleWeakSignal,
        ShortsDetectionConfig(strictFallbackOnAmbiguousReel = false),
      ).isShorts
    )
  }

  @Test
  fun `persistent timer calculates remaining time across pauses and expiration`() {
    val start = 1_700_000_000_000L
    val total = 60 * 60_000L
    val active =
      ActiveSessionState(
        isActive = true,
        startTimeMillis = start,
        endTimeMillis = start + total,
        totalDurationMillis = total,
        isPaused = false,
      )

    assertEquals(45 * 60_000L, active.remainingMillis(start + 15 * 60_000L))
    assertEquals(0.25f, active.progressFraction(start + 15 * 60_000L), 0.01f)

    val paused = active.copy(isPaused = true, pausedAtMillis = start + 20 * 60_000L)
    assertEquals(40 * 60_000L, paused.remainingMillis(start + 50 * 60_000L))

    assertEquals(0L, active.remainingMillis(start + total + 5000L))
  }

  @Test
  fun `Room database and statistics calculator store and aggregate real sessions`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).allowMainThreadQueries().build()
    try {
      val now = 1_700_000_000_000L
      db.focusSessionDao()
        .insertSession(
          FocusSessionEntity(
            title = "Math Exam Prep",
            goalNote = "Chapter 4",
            durationMinutes = 90,
            startTimeMillis = now - 90 * 60_000L,
            plannedEndTimeMillis = now,
            actualEndTimeMillis = now,
            status = SessionStatus.COMPLETED,
            blockedAppsCount = 3,
          )
        )
      val saved = db.focusSessionDao().observeAllSessions().first()
      assertEquals(1, saved.size)

      val stats =
        StatisticsCalculator.compute(
          sessions = saved,
          topBlockedApps = listOf(BlockedAppStat("com.instagram.android", "Instagram", 4)),
          blockedTodayCount = 4,
          nowMillis = now,
        )
      assertEquals(90, stats.todayFocusMinutes)
      assertEquals(1, stats.completedSessionsCount)
      assertEquals(7, stats.weeklyDailyBreakdown.size)
      assertEquals(4, stats.topBlockedApps.first().attemptCount)
    } finally {
      db.close()
    }
  }
}
