package com.example

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.accessibility.DetectionConfidence
import com.example.accessibility.ShortFormUrlDetector
import com.example.accessibility.ShortsDetectionConfig
import com.example.accessibility.SocialReelsDetector
import com.example.accessibility.UiNodeSnapshot
import com.example.accessibility.YouTubeShortsDetector
import com.example.audio.FocusSoundscapeEngine
import com.example.audio.SoundscapePreset
import com.example.blocking.BlockingDecision
import com.example.blocking.BlockingPolicyEngine
import com.example.blocking.EssentialAppsPolicy
import com.example.database.BlockReason
import com.example.database.BlockedAppStat
import com.example.database.DailyStudyGoalEntity
import com.example.database.FocusDatabase
import com.example.database.FocusSessionEntity
import com.example.database.ScheduledSessionEntity
import com.example.database.SessionPhase
import com.example.database.SessionStatus
import com.example.database.StudyMode
import com.example.database.StudyTaskEntity
import com.example.services.FocusNotificationHelper
import com.example.services.ScheduleAlarmScheduler
import com.example.services.ScheduleConflictDetector
import com.example.settings.ActiveSessionState
import com.example.settings.FocusPreferencesRepository
import com.example.statistics.StatisticsCalculator
import com.example.statistics.StatisticsCsvExporter
import com.example.timer.FocusTimerEngine
import com.example.ui.FocusSessionState
import com.example.ui.FocusViewModel
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
  private val socialReelsDetector = SocialReelsDetector()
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
  fun `pomodoro focus-break cycle transitions suspend blocking during break and skipBreak advances cycle`() =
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
        val protectedPackages = EssentialAppsPolicy.getProtectedPackages(context)

        val sessionId =
          engine.startSession(
            title = "Pomodoro Physics",
            goalNote = "2 cycles",
            durationMinutes = 25,
            blockedPackages = setOf(EssentialAppsPolicy.INSTAGRAM_PACKAGE),
            smartYoutubeShortsBlocked = true,
            strictMode = true,
            studyMode = StudyMode.POMODORO_25_5,
            breakMinutes = 5,
            totalCycles = 2,
          )

        val focusState = prefs.getActiveSessionOnce()
        assertEquals(SessionPhase.FOCUS, focusState.currentPhase)
        assertEquals(1, focusState.currentCycle)
        assertEquals(2, focusState.totalCycles)
        assertTrue(
          policyEngine.evaluateForegroundPackage(
            EssentialAppsPolicy.INSTAGRAM_PACKAGE,
            focusState,
            protectedPackages,
            System.currentTimeMillis(),
          ) is BlockingDecision.BlockApp
        )

        // Expire focus phase -> transitions into BREAK
        val now = System.currentTimeMillis()
        prefs.setActiveSession(focusState.copy(endTimeMillis = now - 5_000L))
        assertTrue(engine.completeExpiredSessionIfNeeded())

        val breakState = prefs.getActiveSessionOnce()
        assertTrue(breakState.isActive)
        assertEquals(SessionPhase.BREAK, breakState.currentPhase)
        assertTrue(breakState.isBreakActive)
        // Distraction blocking is temporarily suspended during breaks
        assertEquals(
          BlockingDecision.Allow,
          policyEngine.evaluateForegroundPackage(
            EssentialAppsPolicy.INSTAGRAM_PACKAGE,
            breakState,
            protectedPackages,
            now,
          ),
        )

        // Skipping break immediately starts cycle 2 FOCUS
        assertTrue(engine.skipBreak())
        val cycle2State = prefs.getActiveSessionOnce()
        assertEquals(SessionPhase.FOCUS, cycle2State.currentPhase)
        assertEquals(2, cycle2State.currentCycle)

        // Completing final cycle finalizes Room record as COMPLETED
        prefs.setActiveSession(cycle2State.copy(endTimeMillis = System.currentTimeMillis() - 2_000L))
        assertTrue(engine.completeExpiredSessionIfNeeded())
        assertFalse(prefs.getActiveSessionOnce().isActive)
        assertEquals(SessionStatus.COMPLETED, db.focusSessionDao().getSessionById(sessionId)?.status)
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
  fun `social reels detector blocks Instagram Reels, Facebook Reels, TikTok feed while keeping messages open`() {
    val igReels =
      UiNodeSnapshot(
        children =
          listOf(
            UiNodeSnapshot(viewIdResourceName = "com.instagram.android:id/clips_viewer_view_pager"),
            UiNodeSnapshot(contentDescription = "Like reel"),
          )
      )
    val igReelsResult = socialReelsDetector.detect(EssentialAppsPolicy.INSTAGRAM_PACKAGE, igReels)
    assertTrue(igReelsResult.isBlockedShortFeed)
    assertEquals(BlockReason.INSTAGRAM_REELS, igReelsResult.reason)

    val igDirect =
      UiNodeSnapshot(
        children =
          listOf(
            UiNodeSnapshot(viewIdResourceName = "com.instagram.android:id/direct_thread"),
            UiNodeSnapshot(viewIdResourceName = "com.instagram.android:id/message_composer"),
          )
      )
    assertFalse(socialReelsDetector.detect(EssentialAppsPolicy.INSTAGRAM_PACKAGE, igDirect).isBlockedShortFeed)

    val fbReels =
      UiNodeSnapshot(
        children = listOf(UiNodeSnapshot(viewIdResourceName = "com.facebook.katana:id/fb_shorts_viewer"))
      )
    val fbResult = socialReelsDetector.detect(EssentialAppsPolicy.FACEBOOK_PACKAGE, fbReels)
    assertTrue(fbResult.isBlockedShortFeed)
    assertEquals(BlockReason.FACEBOOK_REELS, fbResult.reason)

    val fbFeedPost =
      UiNodeSnapshot(
        children =
          listOf(
            UiNodeSnapshot(contentDescription = "Home", isSelected = true),
            UiNodeSnapshot(text = "University Study Group"),
          )
      )
    assertFalse(socialReelsDetector.detect(EssentialAppsPolicy.FACEBOOK_PACKAGE, fbFeedPost).isBlockedShortFeed)

    val tiktokForYou =
      UiNodeSnapshot(
        children = listOf(UiNodeSnapshot(text = "For You", isSelected = true))
      )
    val ttResult = socialReelsDetector.detect(EssentialAppsPolicy.TIKTOK_PACKAGE, tiktokForYou)
    assertTrue(ttResult.isBlockedShortFeed)
    assertEquals(BlockReason.TIKTOK_FEED, ttResult.reason)

    val tiktokInbox =
      UiNodeSnapshot(
        children = listOf(UiNodeSnapshot(contentDescription = "Inbox", isSelected = true))
      )
    assertFalse(socialReelsDetector.detect(EssentialAppsPolicy.TIKTOK_PACKAGE, tiktokInbox).isBlockedShortFeed)
  }

  @Test
  fun `browser URL detector blocks Shorts, Reels, TikTok URLs while keeping educational YouTube links allowed`() {
    assertEquals(
      BlockReason.YOUTUBE_SHORTS,
      ShortFormUrlDetector.inspectUrlText("https://m.youtube.com/shorts/abc123").reason,
    )
    assertEquals(
      BlockReason.INSTAGRAM_REELS,
      ShortFormUrlDetector.inspectUrlText("https://www.instagram.com/reel/XYZ/").reason,
    )
    assertEquals(
      BlockReason.FACEBOOK_REELS,
      ShortFormUrlDetector.inspectUrlText("https://www.facebook.com/reel/998877").reason,
    )
    assertEquals(
      BlockReason.TIKTOK_FEED,
      ShortFormUrlDetector.inspectUrlText("https://www.tiktok.com/@creator/video/1").reason,
    )

    assertFalse(ShortFormUrlDetector.inspectUrlText("https://www.youtube.com/watch?v=kjBOesZCoqc").isBlockedUrl)
    assertFalse(ShortFormUrlDetector.inspectUrlText("https://www.youtube.com/playlist?list=PLZHQObOWTQDPD3MizzM2xVFitgF8hE_ab").isBlockedUrl)
    assertFalse(ShortFormUrlDetector.inspectUrlText("https://m.youtube.com/results?search_query=organic+chemistry").isBlockedUrl)
    assertFalse(ShortFormUrlDetector.inspectUrlText("https://youtu.be/dQw4w9WgXcQ").isBlockedUrl)

    val chromeTree =
      UiNodeSnapshot(
        children =
          listOf(
            UiNodeSnapshot(
              viewIdResourceName = "com.android.chrome:id/url_bar",
              text = "m.youtube.com/shorts/d2f1a",
            )
          )
      )
    val match =
      ShortFormUrlDetector.detectInBrowserTree(
        packageName = "com.android.chrome",
        rootNode = chromeTree,
        blockYoutubeShorts = true,
        blockSocialReels = true,
      )
    assertTrue(match.isBlockedUrl)
    assertEquals(BlockReason.YOUTUBE_SHORTS, match.reason)
  }

  @Test
  fun `schedule conflict detector and alarm computation find overlaps and next occurrence accurately`() {
    val morning =
      ScheduledSessionEntity(
        id = 1L,
        title = "Morning Biology",
        hourOfDay = 8,
        minute = 0,
        durationMinutes = 120,
        daysOfWeekCsv = "Mon,Tue,Wed",
        isEnabled = true,
      )
    val overlapping =
      ScheduleConflictDetector.findConflict(
        candidateHour = 9,
        candidateMinute = 30,
        candidateDurationMinutes = 60,
        candidateDaysCsv = "Wed,Thu",
        existingSchedules = listOf(morning),
      )
    assertNotNull(overlapping)
    assertEquals(listOf("Wed"), overlapping?.sharedDays)

    val nonOverlappingDay =
      ScheduleConflictDetector.findConflict(
        candidateHour = 9,
        candidateMinute = 0,
        candidateDurationMinutes = 60,
        candidateDaysCsv = "Thu,Fri",
        existingSchedules = listOf(morning),
      )
    assertNull(nonOverlappingDay)

    val nonOverlappingTime =
      ScheduleConflictDetector.findConflict(
        candidateHour = 10,
        candidateMinute = 0,
        candidateDurationMinutes = 60,
        candidateDaysCsv = "Mon,Tue",
        existingSchedules = listOf(morning),
      )
    assertNull(nonOverlappingTime)

    val monday7am =
      Calendar.getInstance().apply {
        set(Calendar.YEAR, 2026)
        set(Calendar.MONTH, Calendar.NOVEMBER)
        set(Calendar.DAY_OF_MONTH, 30) // Monday
        set(Calendar.HOUR_OF_DAY, 7)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val nextTrigger = ScheduleAlarmScheduler.computeNextTriggerMillis(morning, monday7am.timeInMillis)
    assertNotNull(nextTrigger)
    val triggerCal = Calendar.getInstance().apply { timeInMillis = nextTrigger!! }
    assertEquals(Calendar.MONDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
    assertEquals(8, triggerCal.get(Calendar.HOUR_OF_DAY))
    assertEquals(0, triggerCal.get(Calendar.MINUTE))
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
  fun `Room database, statistics calculator streaks, Pomodoro metrics, and CSV exporter produce accurate analytics`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).allowMainThreadQueries().build()
    try {
      val now = 1_700_000_000_000L
      val dayMillis = 86_400_000L
      db.focusSessionDao()
        .insertSession(
          FocusSessionEntity(
            title = "Math, Exam Prep",
            goalNote = "Chapter 4",
            durationMinutes = 90,
            startTimeMillis = now - 90 * 60_000L,
            plannedEndTimeMillis = now,
            actualEndTimeMillis = now,
            status = SessionStatus.COMPLETED,
            blockedAppsCount = 3,
            studyModeName = StudyMode.POMODORO_25_5.name,
          )
        )
      db.focusSessionDao()
        .insertSession(
          FocusSessionEntity(
            title = "Yesterday Chemistry",
            goalNote = "Lab",
            durationMinutes = 50,
            startTimeMillis = now - dayMillis,
            plannedEndTimeMillis = now - dayMillis + 50 * 60_000L,
            actualEndTimeMillis = now - dayMillis + 50 * 60_000L,
            status = SessionStatus.COMPLETED,
            blockedAppsCount = 2,
            studyModeName = StudyMode.DEEP_50_10.name,
          )
        )
      db.focusSessionDao()
        .insertSession(
          FocusSessionEntity(
            title = "Interrupted Draft",
            goalNote = "Notes",
            durationMinutes = 25,
            startTimeMillis = now - 2 * dayMillis,
            plannedEndTimeMillis = now - 2 * dayMillis + 25 * 60_000L,
            actualEndTimeMillis = now - 2 * dayMillis + 10 * 60_000L,
            status = SessionStatus.CANCELLED,
            blockedAppsCount = 1,
            studyModeName = StudyMode.POMODORO_25_5.name,
          )
        )
      val saved = db.focusSessionDao().observeAllSessions().first()
      assertEquals(3, saved.size)

      val stats =
        StatisticsCalculator.compute(
          sessions = saved,
          topBlockedApps = listOf(BlockedAppStat("com.instagram.android", "Instagram", 4)),
          blockedTodayCount = 4,
          totalBlockedAllTime = 9,
          tasksCompletedCount = 3,
          nowMillis = now,
        )
      assertEquals(90, stats.todayFocusMinutes)
      assertEquals(150, stats.totalFocusMinutes)
      assertEquals(150, stats.monthlyFocusMinutes)
      assertEquals(2, stats.completedSessionsCount)
      assertEquals(1, stats.interruptedSessionsCount)
      assertEquals(3, stats.pomodoroTotalCount)
      assertEquals(2, stats.pomodoroCompletedCount)
      assertEquals(67, stats.pomodoroCompletionRatePercent)
      assertEquals(3, stats.currentStreakDays)
      assertEquals(3, stats.longestStreakDays)
      assertEquals(3, stats.tasksCompletedCount)
      assertTrue(stats.rank.level >= 2)
      assertTrue(stats.rank.score >= 300)
      assertEquals(4, stats.timeOfDayBreakdown.size)
      assertEquals(150, stats.timeOfDayBreakdown.sumOf { it.minutesFocused })
      assertEquals(7, stats.weeklyDailyBreakdown.size)
      assertEquals(30, stats.monthlyDailyBreakdown.size)
      assertEquals(28, stats.streakCalendarDays.size)
      assertEquals(9, stats.totalBlockedAllTime)

      val csv = StatisticsCsvExporter.buildCsv(stats, saved)
      assertTrue(csv.contains("# Focus Guard Productivity Summary"))
      assertTrue(csv.contains("Total Focus Minutes,150"))
      assertTrue(csv.contains("Pomodoro Completion Rate,67%"))
      assertTrue(csv.contains("\"Math, Exam Prep\""))
    } finally {
      db.close()
    }
  }

  @Test
  fun `study task checklist DAO inserts, completes, counts, and clears completed tasks`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).allowMainThreadQueries().build()
    try {
      val dao = db.studyTaskDao()
      val id1 = dao.insertTask(StudyTaskEntity(title = "Finish Calculus Ch. 4", createdAtMillis = 100L))
      val id2 = dao.insertTask(StudyTaskEntity(title = "Review Organic Notes", createdAtMillis = 200L))

      assertEquals(2, dao.observeTasks().first().size)
      assertEquals(0, dao.observeCompletedCount().first())

      dao.setCompleted(id1, true, 300L)
      assertEquals(1, dao.observeCompletedCount().first())

      dao.clearCompleted()
      val remaining = dao.observeTasks().first()
      assertEquals(1, remaining.size)
      assertEquals(id2, remaining.first().id)
    } finally {
      db.close()
    }
  }

  @Test
  fun `extendActiveSession extends active focus deadline and Room session duration`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).allowMainThreadQueries().build()
    val prefs = FocusPreferencesRepository(context)
    try {
      prefs.resetAllSettingsAndSession()
      val engine = FocusTimerEngine(context, prefs, db.focusSessionDao())
      val sessionId =
        engine.startSession(
          title = "Flow Block",
          goalNote = "Read research paper",
          durationMinutes = 25,
          blockedPackages = setOf(EssentialAppsPolicy.INSTAGRAM_PACKAGE),
          smartYoutubeShortsBlocked = true,
          strictMode = false,
        )
      val initial = prefs.getActiveSessionOnce()
      assertTrue(engine.extendActiveSession(15))
      val extended = prefs.getActiveSessionOnce()
      assertEquals(initial.endTimeMillis + 15 * 60_000L, extended.endTimeMillis)
      assertEquals(initial.totalDurationMillis + 15 * 60_000L, extended.totalDurationMillis)
      assertEquals(40, extended.workDurationMinutes)

      val dbRow = db.focusSessionDao().getSessionById(sessionId)
      assertEquals(40, dbRow?.durationMinutes)
    } finally {
      prefs.resetAllSettingsAndSession()
      db.close()
    }
  }

  @Test
  fun `FocusSoundscapeEngine switches presets, updates volume, and stops cleanly offline`() {
    FocusSoundscapeEngine.stop()
    FocusSoundscapeEngine.setVolume(0.6f)
    FocusSoundscapeEngine.selectPreset(SoundscapePreset.SOFT_RAIN)
    assertEquals(SoundscapePreset.SOFT_RAIN, FocusSoundscapeEngine.state.value.preset)
    assertEquals(0.6f, FocusSoundscapeEngine.state.value.volume, 0.01f)
    assertTrue(FocusSoundscapeEngine.state.value.isPlaying)

    FocusSoundscapeEngine.stop()
    assertEquals(SoundscapePreset.OFF, FocusSoundscapeEngine.state.value.preset)
    assertFalse(FocusSoundscapeEngine.state.value.isPlaying)
  }

  @Test
  fun `daily study goal DAO persists target hours and logged study minutes`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).allowMainThreadQueries().build()
    try {
      val dao = db.dailyStudyGoalDao()
      dao.upsertGoal(DailyStudyGoalEntity(dateKey = "2026-12-03", targetHours = 4.5f, loggedMinutes = 90))
      val loaded = dao.observeGoalForDate("2026-12-03").first()
      assertNotNull(loaded)
      assertEquals(4.5f, loaded?.targetHours ?: 0f, 0.01f)
      assertEquals(90, loaded?.loggedMinutes)

      dao.upsertGoal(DailyStudyGoalEntity(dateKey = "2026-12-03", targetHours = 5.0f, loggedMinutes = 150))
      val updated = dao.getGoalForDateOnce("2026-12-03")
      assertEquals(5.0f, updated?.targetHours ?: 0f, 0.01f)
      assertEquals(150, updated?.loggedMinutes)
      assertEquals(1, dao.observeRecentGoals().first().size)
    } finally {
      db.close()
    }
  }

  @Test
  fun `ViewModel FocusSessionState transitions to Active, posts system-wide notification, and clears on stop`() =
    runBlocking {
      val app = ApplicationProvider.getApplicationContext<FocusGuardApplication>()
      Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
      app.preferencesRepository.resetAllSettingsAndSession()
      val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      notifManager.cancelAll()
      val shadowNotif = Shadows.shadowOf(notifManager)
      val mainLooper = Shadows.shadowOf(Looper.getMainLooper())

      val viewModel = FocusViewModel(app)
      mainLooper.idle()
      assertTrue(viewModel.focusSessionState.value is FocusSessionState.Idle)

      viewModel.startFocusSession(
        title = "Algorithms Sprint",
        goalNote = "Dynamic programming",
        durationMinutes = 45,
        strictMode = false,
      )

      var attempts = 0
      while (viewModel.focusSessionState.value !is FocusSessionState.Active && attempts < 60) {
        mainLooper.idle()
        delay(50L)
        attempts++
      }
      val activeState = viewModel.focusSessionState.value
      assertTrue(activeState is FocusSessionState.Active)
      assertEquals("Algorithms Sprint", (activeState as FocusSessionState.Active).title)

      var notifAttempts = 0
      while (shadowNotif.getNotification(FocusNotificationHelper.NOTIFICATION_ID_SYSTEM_FOCUS) == null &&
        notifAttempts < 60
      ) {
        mainLooper.idle()
        delay(50L)
        notifAttempts++
      }
      val posted = shadowNotif.getNotification(FocusNotificationHelper.NOTIFICATION_ID_SYSTEM_FOCUS)
      assertNotNull(posted)

      viewModel.stopSessionEarly()
      var stopAttempts = 0
      while (
        (viewModel.focusSessionState.value !is FocusSessionState.Idle ||
          shadowNotif.getNotification(FocusNotificationHelper.NOTIFICATION_ID_SYSTEM_FOCUS) != null) &&
          stopAttempts < 60
      ) {
        mainLooper.idle()
        delay(50L)
        stopAttempts++
      }
      assertTrue(viewModel.focusSessionState.value is FocusSessionState.Idle)
      assertNull(shadowNotif.getNotification(FocusNotificationHelper.NOTIFICATION_ID_SYSTEM_FOCUS))
      app.preferencesRepository.resetAllSettingsAndSession()
    }
}
