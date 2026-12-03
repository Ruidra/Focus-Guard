package com.example.ui.blocking

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.FocusGuardApplication
import com.example.MainActivity
import com.example.blocking.EssentialAppsPolicy
import com.example.database.BlockReason
import com.example.settings.UserSettings
import com.example.ui.theme.FocusGuardTheme
import kotlinx.coroutines.flow.MutableStateFlow

private data class BlockingPayload(
  val blockedPackage: String = "",
  val appLabel: String = "App",
  val reason: BlockReason = BlockReason.BLOCKED_APP,
  val fallbackTitle: String = "Focus Session",
  val fallbackGoal: String = "Stay focused on your study session.",
)

class BlockingActivity : ComponentActivity() {

  private val payloadFlow = MutableStateFlow(BlockingPayload())

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    updatePayloadFromIntent(intent)

    val app = application as FocusGuardApplication
    setContent {
      val settings by
        app.preferencesRepository.settingsFlow.collectAsStateWithLifecycle(
          initialValue = UserSettings()
        )
      val snapshot by app.timerEngine.liveSnapshot.collectAsStateWithLifecycle()
      val payload by payloadFlow.collectAsStateWithLifecycle()

      var sawActiveSession by remember { mutableStateOf(false) }
      LaunchedEffect(snapshot.session.isActive, snapshot.session.isBreakActive) {
        if (snapshot.session.isActive && !snapshot.session.isBreakActive) {
          sawActiveSession = true
        } else if (sawActiveSession || snapshot.session.isBreakActive) {
          finish()
        }
      }

      BackHandler {
        navigateToStudyHome()
      }

      FocusGuardTheme(themeMode = settings.themeMode) {
        BlockingScreen(
          blockedAppLabel = payload.appLabel,
          reason = payload.reason,
          sessionTitle = snapshot.session.title.ifBlank { payload.fallbackTitle },
          goalNote = snapshot.session.goalNote.ifBlank { payload.fallbackGoal },
          remainingMillis = snapshot.remainingMillis,
          onReturnToStudy = { navigateToStudyHome() },
          onReturnToYoutubeVideos =
            if (payload.reason == BlockReason.YOUTUBE_SHORTS) {
              { navigateBackToYoutubeHome() }
            } else null,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    updatePayloadFromIntent(intent)
  }

  private fun updatePayloadFromIntent(intent: Intent?) {
    val blockedPkg = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
    val reasonName = intent?.getStringExtra(EXTRA_BLOCK_REASON).orEmpty()
    val reason = BlockReason.entries.firstOrNull { it.name == reasonName } ?: BlockReason.BLOCKED_APP
    val fallbackTitle = intent?.getStringExtra(EXTRA_SESSION_TITLE) ?: "Focus Session"
    val fallbackGoal =
      intent?.getStringExtra(EXTRA_GOAL_NOTE) ?: "Stay focused on your study session."

    val appLabel =
      runCatching {
        val appInfo = packageManager.getApplicationInfo(blockedPkg, 0)
        packageManager.getApplicationLabel(appInfo).toString()
      }.getOrElse {
        if (blockedPkg.isBlank()) "Blocked App"
        else blockedPkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
      }

    payloadFlow.value =
      BlockingPayload(
        blockedPackage = blockedPkg,
        appLabel = appLabel,
        reason = reason,
        fallbackTitle = fallbackTitle,
        fallbackGoal = fallbackGoal,
      )
  }

  private fun navigateToStudyHome() {
    val homeIntent =
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    startActivity(homeIntent)
    finish()
  }

  private fun navigateBackToYoutubeHome() {
    val launchYt =
      packageManager.getLaunchIntentForPackage(EssentialAppsPolicy.YOUTUBE_PACKAGE)?.apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
      }
    if (launchYt != null) {
      runCatching { startActivity(launchYt) }
    } else {
      navigateToStudyHome()
    }
    finish()
  }

  companion object {
    const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
    const val EXTRA_BLOCK_REASON = "extra_block_reason"
    const val EXTRA_SESSION_TITLE = "extra_session_title"
    const val EXTRA_GOAL_NOTE = "extra_goal_note"
    const val EXTRA_END_MILLIS = "extra_end_millis"
  }
}
