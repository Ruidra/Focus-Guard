package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.permissions.PermissionStatusHelper
import com.example.permissions.PermissionSummary
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess

@Composable
fun OnboardingScreen(
  permissions: PermissionSummary,
  onRefreshPermissions: () -> Unit,
  onCompleteOnboarding: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        onRefreshPermissions()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notificationLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
      onResult = { onRefreshPermissions() },
    )

  Column(
    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Image(
          painter = painterResource(id = R.drawable.img_focus_hero),
          contentDescription = "Focus Guard protective study shield artwork",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(176.dp)
              .clip(MaterialTheme.shapes.large),
        )
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Welcome to Focus Guard",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("onboarding_title"),
          )
          Text(
            text =
              "Block selected distracting apps and YouTube Shorts while keeping incoming phone calls, emergency calls, SMS notifications, and unselected apps available.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item {
        FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = "Local privacy guarantee",
              tint = EmeraldSuccess,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "100% On-Device Privacy",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "No account, no internet access, no message reading, and no analytics uploads. Everything stays locally on your phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item {
        Text(
          text = "Setup Checklist",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      item {
        PermissionChecklistCard(
          icon = Icons.Rounded.AccessibilityNew,
          title = "Accessibility Service (Recommended)",
          reason =
            "Detects when a blocked app or YouTube Shorts player opens during an active focus session. Never reads passwords, chats, or personal inputs.",
          isGranted = permissions.accessibilityEnabled,
          buttonText = if (permissions.accessibilityEnabled) "Enabled" else "Enable Service",
          testTag = "onboarding_accessibility_button",
          onClick = {
            PermissionStatusHelper.openSettingsSafely(
              context,
              PermissionStatusHelper.accessibilitySettingsIntent(),
            )
          },
        )
      }

      item {
        PermissionChecklistCard(
          icon = Icons.Rounded.QueryStats,
          title = "Usage Access (Optional Fallback)",
          reason =
            "Allows Focus Guard to monitor foreground app transitions as a fallback if Accessibility is off.",
          isGranted = permissions.usageAccessGranted,
          buttonText = if (permissions.usageAccessGranted) "Granted" else "Grant Access",
          testTag = "onboarding_usage_button",
          onClick = {
            PermissionStatusHelper.openSettingsSafely(
              context,
              PermissionStatusHelper.usageAccessSettingsIntent(),
            )
          },
        )
      }

      item {
        PermissionChecklistCard(
          icon = Icons.Rounded.NotificationsActive,
          title = "Timer Notifications",
          reason =
            "Displays your ongoing focus countdown and notifies you when your session completes.",
          isGranted = permissions.notificationsGranted,
          buttonText = if (permissions.notificationsGranted) "Allowed" else "Allow Notifications",
          testTag = "onboarding_notifications_button",
          onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              PermissionStatusHelper.openSettingsSafely(
                context,
                PermissionStatusHelper.appNotificationSettingsIntent(context),
              )
            }
          },
        )
      }

      item {
        PermissionChecklistCard(
          icon = Icons.Rounded.BatteryChargingFull,
          title = "Battery Optimization (Optional)",
          reason =
            "Helps prevent Samsung/Android battery savers from pausing the focus timer during long 2–4 hour study sessions.",
          isGranted = permissions.batteryOptimizationIgnored,
          buttonText =
            if (permissions.batteryOptimizationIgnored) "Unrestricted" else "Review Battery",
          testTag = "onboarding_battery_button",
          onClick = {
            PermissionStatusHelper.openSettingsSafely(
              context,
              PermissionStatusHelper.batteryOptimizationSettingsIntent(),
            )
          },
        )
      }

      item {
        FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.PhoneInTalk,
              contentDescription = "Calls and emergency safety",
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text =
                "Incoming calls, emergency calling, and SMS notifications always remain enabled.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
      tonalElevation = 4.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier =
          Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Button(
          onClick = onCompleteOnboarding,
          modifier =
            Modifier.fillMaxWidth().height(52.dp).testTag("onboarding_get_started_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text =
              if (permissions.coreBlockingReady) "Enter Focus Guard"
              else "Continue & Configure Later",
            style = MaterialTheme.typography.labelLarge,
          )
        }
        TextButton(
          onClick = onCompleteOnboarding,
          modifier = Modifier.fillMaxWidth().testTag("onboarding_skip_button"),
        ) {
          Text("Skip optional steps for now")
        }
      }
    }
  }
}

@Composable
private fun PermissionChecklistCard(
  icon: ImageVector,
  title: String,
  reason: String,
  isGranted: Boolean,
  buttonText: String,
  testTag: String,
  onClick: () -> Unit,
) {
  FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
          modifier = Modifier.size(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = title,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Text(text = title, style = MaterialTheme.typography.titleMedium)
      }
      StatusPill(
        label = if (isGranted) "Ready" else "Optional",
        isReady = isGranted,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = reason,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedButton(
      onClick = onClick,
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag(testTag),
      shape = MaterialTheme.shapes.small,
    ) {
      if (isGranted) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          tint = EmeraldSuccess,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(6.dp))
      }
      Text(buttonText)
    }
  }
}
