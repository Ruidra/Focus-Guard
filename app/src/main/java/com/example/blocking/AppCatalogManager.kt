package com.example.blocking

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.example.database.AppBlockMode
import com.example.database.AppCategory
import com.example.database.TrackedAppEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
  val packageName: String,
  val appName: String,
  val suggestedCategory: AppCategory,
  val isSystemEssential: Boolean,
)

class AppCatalogManager(private val context: Context) {

  private val iconCache = LruCache<String, Drawable>(140)

  fun getAppIcon(packageName: String): Drawable? {
    iconCache.get(packageName)?.let { return it }
    return runCatching {
      val drawable = context.packageManager.getApplicationIcon(packageName)
      iconCache.put(packageName, drawable)
      drawable
    }.getOrNull()
  }

  fun getAppDisplayName(packageName: String): String {
    return runCatching {
      val pm = context.packageManager
      val info =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.getApplicationInfo(packageName, 0)
        }
      pm.getApplicationLabel(info).toString()
    }.getOrNull()?.takeIf { it.isNotBlank() }
      ?: packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
  }

  suspend fun loadLaunchableApps(): List<InstalledAppInfo> =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val protectedPackages = EssentialAppsPolicy.getProtectedPackages(context)
      val launcherIntent =
        Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }

      val resolved =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(
            launcherIntent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
          )
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        }

      resolved
        .asSequence()
        .mapNotNull { info ->
          val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
          if (pkg == context.packageName) return@mapNotNull null
          val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
          val appInfo = info.activityInfo?.applicationInfo
          val category = classifyApp(pkg, label, appInfo)
          val isEssential = EssentialAppsPolicy.isEssentialPackage(pkg, protectedPackages)
          InstalledAppInfo(
            packageName = pkg,
            appName = label,
            suggestedCategory = category,
            isSystemEssential = isEssential,
          )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.appName.lowercase() }
        .toList()
    }

  fun mergeWithExisting(
    installed: List<InstalledAppInfo>,
    existingMap: Map<String, TrackedAppEntity>,
  ): List<TrackedAppEntity> {
    val now = System.currentTimeMillis()
    return installed.map { app ->
      val existing = existingMap[app.packageName]
      if (existing != null) {
        existing.copy(
          appName = app.appName,
          isSystemEssential = app.isSystemEssential,
          blockMode = if (app.isSystemEssential) AppBlockMode.ALLOW else existing.blockMode,
          lastUpdatedAt = now,
        )
      } else {
        // Default suggestions: Keep essential/education/comms open; suggest Smart Shorts/Reels for video feeds
        val initialMode =
          when {
            app.isSystemEssential -> AppBlockMode.ALLOW
            app.packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE ->
              AppBlockMode.SMART_YOUTUBE_SHORTS
            EssentialAppsPolicy.supportsSelectiveReels(app.packageName) ->
              AppBlockMode.SMART_REELS_ONLY
            else -> AppBlockMode.ALLOW
          }
        TrackedAppEntity(
          packageName = app.packageName,
          appName = app.appName,
          category = app.suggestedCategory,
          blockMode = initialMode,
          isSystemEssential = app.isSystemEssential,
          userOverridden = false,
          lastUpdatedAt = now,
        )
      }
    }
  }

  companion object {
    private val socialKeywords =
      listOf(
        "instagram",
        "facebook",
        "tiktok",
        "musically",
        "snapchat",
        "twitter",
        "x.android",
        "reddit",
        "threads",
        "pinterest",
        "tumblr",
      )
    private val entertainmentKeywords =
      listOf(
        "youtube",
        "netflix",
        "twitch",
        "disney",
        "primevideo",
        "hulu",
        "spotify",
        "vimeo",
        "dailymotion",
        "hotstar",
        "max",
      )
    private val communicationKeywords =
      listOf(
        "whatsapp",
        "telegram",
        "signal",
        "messaging",
        "dialer",
        "contacts",
        "mms",
        "slack",
        "discord",
        "teams",
        "zoom",
        "meet",
        "gmail",
        "outlook",
      )
    private val educationKeywords =
      listOf(
        "duolingo",
        "anki",
        "khan",
        "coursera",
        "udemy",
        "edx",
        "quizlet",
        "photomath",
        "wolfram",
        "scholar",
        "classroom",
        "canvas",
        "brilliant",
        "wikipedia",
      )
    private val productivityKeywords =
      listOf(
        "notion",
        "obsidian",
        "docs",
        "sheets",
        "slides",
        "drive",
        "calendar",
        "keep",
        "todo",
        "tasks",
        "trello",
        "evernote",
        "onenote",
        "calculator",
        "clock",
        "chrome",
        "browser",
        "firefox",
        "pdf",
        "reader",
      )
    private val gameKeywords =
      listOf(
        "game",
        "supercell",
        "roblox",
        "minecraft",
        "pubg",
        "freefire",
        "genshin",
        "candycrush",
        "chess",
        "clash",
        "fortnite",
        "amongus",
      )

    fun classifyApp(
      packageName: String,
      appName: String,
      appInfo: ApplicationInfo? = null,
    ): AppCategory {
      val combined = "${packageName.lowercase()} ${appName.lowercase()}"

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
        when (appInfo.category) {
          ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
          ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
          ApplicationInfo.CATEGORY_VIDEO,
          ApplicationInfo.CATEGORY_AUDIO -> {
            if (communicationKeywords.none { combined.contains(it) }) {
              return AppCategory.ENTERTAINMENT
            }
          }
          ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
        }
      }

      return when {
        socialKeywords.any { combined.contains(it) } -> AppCategory.SOCIAL
        communicationKeywords.any { combined.contains(it) } -> AppCategory.COMMUNICATION
        educationKeywords.any { combined.contains(it) } -> AppCategory.EDUCATION
        gameKeywords.any { combined.contains(it) } -> AppCategory.GAMES
        entertainmentKeywords.any { combined.contains(it) } -> AppCategory.ENTERTAINMENT
        productivityKeywords.any { combined.contains(it) } -> AppCategory.PRODUCTIVITY
        else -> AppCategory.OTHER
      }
    }
  }
}
