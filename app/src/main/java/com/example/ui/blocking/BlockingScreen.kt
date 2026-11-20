package com.example.ui.blocking

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.database.BlockReason
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters

@Composable
fun BlockingScreen(
  blockedAppLabel: String,
  reason: BlockReason,
  sessionTitle: String,
  goalNote: String,
  remainingMillis: Long,
  onReturnToStudy: () -> Unit,
  onReturnToYoutubeVideos: (() -> Unit)? = null,
) {
  val isShorts = reason == BlockReason.YOUTUBE_SHORTS

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.background,
              )
          )
        )
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_focus_calm),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize().alpha(0.14f),
    )

    Column(
      modifier =
        Modifier
          .widthIn(max = 520.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        modifier = Modifier.size(84.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = "Focus Guard active shield",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(42.dp),
          )
        }
      }

      Text(
        text = "Stay focused. Your study session is still running.",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("blocking_title"),
      )

      Text(
        text =
          if (isShorts) {
            "YouTube Shorts is blocked during your study session. Normal educational videos remain available."
          } else {
            "$blockedAppLabel is blocked until your focus timer finishes. Return to your study session."
          },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = if (isShorts) "GUARDED FEED: YOUTUBE SHORTS" else "GUARDED APP: ${blockedAppLabel.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = TimeFormatters.formatCountdown(remainingMillis),
            style = MaterialTheme.typography.displayLarge.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("blocking_remaining_timer"),
          )
          Text(
            text = "remaining in $sessionTitle",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text(
                text = "Study Goal Reminder",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = goalNote.ifBlank { "Stay focused on your study session." },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }

      Button(
        onClick = onReturnToStudy,
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("blocking_return_home_button"),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
      ) {
        Icon(
          imageVector = Icons.Rounded.Home,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(text = "Return to Study", style = MaterialTheme.typography.labelLarge)
      }

      if (isShorts && onReturnToYoutubeVideos != null) {
        OutlinedButton(
          onClick = onReturnToYoutubeVideos,
          modifier =
            Modifier.fillMaxWidth().height(50.dp).testTag("blocking_return_youtube_videos_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.size(8.dp))
          Text("Back to Normal YouTube Videos")
        }
      }

      Surface(
        shape = MaterialTheme.shapes.small,
        color = EmeraldSuccess.copy(alpha = 0.1f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.PhoneInTalk,
              contentDescription = "Emergency and calls remain available",
              tint = EmeraldSuccess,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Phone calls, SMS, and emergency calling remain available.",
              style = MaterialTheme.typography.labelSmall,
              color = EmeraldSuccess,
            )
          }
        }
      }
    }
  }
}
