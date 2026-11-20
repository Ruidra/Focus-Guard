package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.accessibility.YouTubeShortsDetector
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.FocusSurfaceCard

@Composable
fun PrivacyPolicyScreen(
  onBack: () -> Unit,
) {
  AtmosphericBackdrop(modifier = Modifier.navigationBarsPadding()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("privacy_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Settings",
              )
            }
            Text(
              text = "Privacy & About",
              style = MaterialTheme.typography.headlineMedium,
            )
          }
        }

        item {
          PolicySection(
            title = "Zero Internet & Zero Account",
            body =
              "Focus Guard does not request internet permission, does not create user accounts, and never transmits app usage, focus history, or personal data to any server.",
          )
        }

        item {
          PolicySection(
            title = "How AccessibilityService Is Used",
            body =
              "When you explicitly enable Focus Guard's AccessibilityService, it activates only during an active focus session to:\n• Detect when a user-selected blocked app enters the foreground.\n• Inspect structural YouTube view IDs and tab selection flags to detect YouTube Shorts reels.\n\nFocus Guard explicitly ignores password fields, editable text inputs, private messages, and non-YouTube window contents.",
          )
        }

        item {
          PolicySection(
            title = "Supported YouTube Versions & Limitations",
            body =
              "${YouTubeShortsDetector.SUPPORTED_VERSIONS_SUMMARY}\n\nIf an unfamiliar YouTube update prevents Shorts detection, you can enable Strict Fallback in Settings or block YouTube fully for an exam session.",
          )
        }

        item {
          PolicySection(
            title = "Essential Communication Guarantee",
            body =
              "Incoming phone calls, emergency calling, SMS messaging, and Focus Guard's own recovery controls are never placed on the blocklist.",
          )
        }

        item {
          PolicySection(
            title = "About Focus Guard",
            body = "Version ${BuildConfig.VERSION_NAME} • Local Room & DataStore Persistence",
          )
        }
      }
    }
  }
}

@Composable
private fun PolicySection(
  title: String,
  body: String,
) {
  FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
