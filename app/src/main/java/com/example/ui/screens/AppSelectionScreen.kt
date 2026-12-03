package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blocking.EssentialAppsPolicy
import com.example.database.AppBlockMode
import com.example.database.AppCategory
import com.example.database.BlockProfileEntity
import com.example.database.TrackedAppEntity
import com.example.ui.FocusUiState
import com.example.ui.components.AppDrawableIcon
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldSuccess

@Composable
fun AppSelectionScreen(
  uiState: FocusUiState,
  getAppIcon: (String) -> Drawable?,
  onSearchQueryChange: (String) -> Unit,
  onSelectCategory: (AppCategory?) -> Unit,
  onSetAppBlockMode: (String, AppBlockMode) -> Unit,
  onSetAppCategory: (String, AppCategory) -> Unit,
  onApplyRecommended: () -> Unit,
  onSelectAllDistracting: () -> Unit,
  onAllowAllApps: () -> Unit,
  onApplyProfile: (BlockProfileEntity) -> Unit,
  onCreateProfile: (String, String) -> Unit,
  onDeleteProfile: (Long) -> Unit,
  onRefreshApps: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showCreateProfileDialog by remember { mutableStateOf(false) }

  val filteredApps =
    remember(uiState.apps, uiState.searchQuery, uiState.selectedCategory) {
      uiState.apps.filter { app ->
        val matchesQuery =
          uiState.searchQuery.isBlank() ||
            app.appName.contains(uiState.searchQuery, ignoreCase = true) ||
            app.packageName.contains(uiState.searchQuery, ignoreCase = true)
        val matchesCat =
          uiState.selectedCategory == null || app.category == uiState.selectedCategory
        matchesQuery && matchesCat
      }
    }

  val youtubeApp =
    remember(uiState.apps) {
      uiState.apps.firstOrNull { it.packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE }
    }

  AtmosphericBackdrop(modifier = modifier) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "App Rules",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text =
                  "${uiState.blockedApps.size} blocked • ${uiState.reelsProtectedApps.size} Reels/Feed guarded",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = onRefreshApps,
              modifier = Modifier.testTag("apps_refresh_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Refresh installed applications",
              )
            }
          }
        }

        if (uiState.isWhatsAppBlocked) {
          item {
            FocusSurfaceCard(
              borderColor = AmberWarning.copy(alpha = 0.45f),
              containerColor = AmberWarning.copy(alpha = 0.08f),
              modifier = Modifier.fillMaxWidth().testTag("apps_whatsapp_warning"),
            ) {
              Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Info,
                  contentDescription = "WhatsApp blocking notice",
                  tint = AmberWarning,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text =
                    "WhatsApp is set to Block: opening WhatsApp to read or send messages will also be blocked during active sessions. Phone calls & SMS stay available.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        // Dedicated Smart YouTube Guard Card
        item {
          val currentYtMode = youtubeApp?.blockMode ?: AppBlockMode.SMART_YOUTUBE_SHORTS
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.SmartDisplay,
                contentDescription = "YouTube Smart Guard",
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Smart YouTube Control",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    "Allow educational videos, search & playlists while blocking YouTube Shorts.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
            val modes =
              listOf(
                AppBlockMode.ALLOW to "Allow All",
                AppBlockMode.SMART_YOUTUBE_SHORTS to "Block Shorts",
                AppBlockMode.BLOCK to "Block App",
              )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              modes.forEachIndexed { idx, (mode, label) ->
                SegmentedButton(
                  selected = currentYtMode == mode,
                  onClick = {
                    onSetAppBlockMode(EssentialAppsPolicy.YOUTUBE_PACKAGE, mode)
                  },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                  modifier = Modifier.testTag("youtube_mode_${mode.name}"),
                ) {
                  Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
              }
            }
          }
        }

        // Custom Blocklist Profiles Row
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(text = "Study Profiles", style = MaterialTheme.typography.titleMedium)
              TextButton(
                onClick = { showCreateProfileDialog = true },
                modifier = Modifier.testTag("apps_save_profile_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text("Save Current")
              }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(uiState.profiles, key = { it.id }) { profile ->
                Surface(
                  onClick = { onApplyProfile(profile) },
                  shape = MaterialTheme.shapes.medium,
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier.testTag("profile_chip_${profile.id}"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Bookmark,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(profile.name, style = MaterialTheme.typography.labelLarge)
                    if (!profile.isDefault) {
                      IconButton(
                        onClick = { onDeleteProfile(profile.id) },
                        modifier = Modifier.size(20.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.DeleteOutline,
                          contentDescription = "Delete profile ${profile.name}",
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        // Search Bar & Quick Actions
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = uiState.searchQuery,
              onValueChange = onSearchQueryChange,
              placeholder = { Text("Search installed apps or packages...") },
              leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = "Search apps")
              },
              trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchQueryChange("") }) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Clear search")
                  }
                }
              },
              singleLine = true,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth().testTag("apps_search_input"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = onApplyRecommended,
                modifier = Modifier.weight(1f).height(48.dp).testTag("apps_recommended_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 8.dp),
              ) {
                Text("Smart Study", maxLines = 1, style = MaterialTheme.typography.labelMedium)
              }
              OutlinedButton(
                onClick = onSelectAllDistracting,
                modifier =
                  Modifier.weight(1f).height(48.dp).testTag("apps_select_distracting_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 8.dp),
              ) {
                Text("Block Social", maxLines = 1, style = MaterialTheme.typography.labelMedium)
              }
              OutlinedButton(
                onClick = onAllowAllApps,
                modifier = Modifier.weight(1f).height(48.dp).testTag("apps_allow_all_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 8.dp),
              ) {
                Text("Allow All", maxLines = 1, style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }

        // Category Filter Chips
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
              FilterChip(
                selected = uiState.selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All (${uiState.apps.size})") },
                modifier = Modifier.testTag("category_chip_ALL"),
              )
            }
            items(AppCategory.entries) { category ->
              FilterChip(
                selected = uiState.selectedCategory == category,
                onClick = {
                  onSelectCategory(if (uiState.selectedCategory == category) null else category)
                },
                label = { Text(category.displayName) },
                modifier = Modifier.testTag("category_chip_${category.name}"),
              )
            }
          }
        }

        // Installed Applications List
        if (filteredApps.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Search,
              title = "No matching apps found",
              subtitle = "Try clearing your search query or switching category filters.",
            )
          }
        } else {
          items(filteredApps, key = { it.packageName }) { app ->
            AppSelectionRow(
              app = app,
              iconDrawable = getAppIcon(app.packageName),
              onSetMode = { nextMode -> onSetAppBlockMode(app.packageName, nextMode) },
              onChangeCategory = { newCategory -> onSetAppCategory(app.packageName, newCategory) },
            )
          }
        }
      }
    }
  }

  if (showCreateProfileDialog) {
    CreateProfileDialog(
      onDismiss = { showCreateProfileDialog = false },
      onCreate = { name, desc ->
        onCreateProfile(name, desc)
        showCreateProfileDialog = false
      },
    )
  }
}

@Composable
private fun AppSelectionRow(
  app: TrackedAppEntity,
  iconDrawable: Drawable?,
  onSetMode: (AppBlockMode) -> Unit,
  onChangeCategory: (AppCategory) -> Unit,
) {
  var showCategoryMenu by remember { mutableStateOf(false) }
  val isBlocked = app.blockMode == AppBlockMode.BLOCK
  val isSmartShorts = app.blockMode == AppBlockMode.SMART_YOUTUBE_SHORTS
  val isSmartReels = app.blockMode == AppBlockMode.SMART_REELS_ONLY
  val supportsReels = EssentialAppsPolicy.supportsSelectiveReels(app.packageName)

  FocusSurfaceCard(modifier = Modifier.fillMaxWidth().testTag("app_row_${app.packageName}")) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        AppDrawableIcon(
          drawable = iconDrawable,
          contentDescription = "${app.appName} icon",
          modifier = Modifier.size(44.dp),
        )

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = app.appName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = app.packageName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box {
              Surface(
                onClick = { showCategoryMenu = true },
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
              ) {
                Text(
                  text = app.category.displayName,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              DropdownMenu(
                expanded = showCategoryMenu,
                onDismissRequest = { showCategoryMenu = false },
              ) {
                AppCategory.entries.forEach { cat ->
                  DropdownMenuItem(
                    text = { Text(cat.displayName) },
                    onClick = {
                      onChangeCategory(cat)
                      showCategoryMenu = false
                    },
                  )
                }
              }
            }

            when {
              app.isSystemEssential -> {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Essential communication protected",
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(12.dp),
                  )
                  Text(
                    text = "Essential",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldSuccess,
                  )
                }
              }
              isSmartShorts -> {
                Text(
                  text = "Shorts Blocked",
                  style = MaterialTheme.typography.labelSmall,
                  color = EmeraldSuccess,
                )
              }
              isSmartReels -> {
                Text(
                  text = "Reels / Feed Blocked",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              isBlocked -> {
                Text(
                  text = "App Blocked",
                  style = MaterialTheme.typography.labelSmall,
                  color = CoralDanger,
                )
              }
            }
          }
        }

        if (app.isSystemEssential) {
          Text(
            text = "Allowed",
            style = MaterialTheme.typography.labelMedium,
            color = EmeraldSuccess,
          )
        } else if (!supportsReels && app.packageName != EssentialAppsPolicy.YOUTUBE_PACKAGE) {
          Switch(
            checked = isBlocked,
            onCheckedChange = { shouldBlock ->
              onSetMode(if (shouldBlock) AppBlockMode.BLOCK else AppBlockMode.ALLOW)
            },
            modifier = Modifier.testTag("app_toggle_${app.packageName}"),
          )
        }
      }

      if (!app.isSystemEssential && supportsReels) {
        val modes =
          listOf(
            AppBlockMode.ALLOW to "Allow",
            AppBlockMode.SMART_REELS_ONLY to "Block Reels",
            AppBlockMode.BLOCK to "Block App",
          )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          modes.forEachIndexed { idx, (mode, label) ->
            SegmentedButton(
              selected = app.blockMode == mode,
              onClick = { onSetMode(mode) },
              shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
              modifier = Modifier.testTag("app_mode_${app.packageName}_${mode.name}"),
            ) {
              Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CreateProfileDialog(
  onDismiss: () -> Unit,
  onCreate: (String, String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Save Blocklist Profile") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Save your currently selected blocked apps as a reusable study profile.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Profile name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Description (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(name, description) },
        enabled = name.isNotBlank(),
        modifier = Modifier.testTag("profile_save_confirm_button"),
      ) {
        Text("Save Profile")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
