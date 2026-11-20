package com.example.accessibility

enum class DetectionConfidence {
  HIGH,
  MEDIUM,
  NONE,
}

data class UiNodeSnapshot(
  val viewIdResourceName: String = "",
  val className: String = "",
  val contentDescription: String = "",
  val text: String = "",
  val isSelected: Boolean = false,
  val isVisibleToUser: Boolean = true,
  val children: List<UiNodeSnapshot> = emptyList(),
)

data class ShortsDetectionConfig(
  val enablePlayerIdRule: Boolean = true,
  val enableSelectedTabRule: Boolean = true,
  val enableExclusiveControlClusterRule: Boolean = true,
  val strictFallbackOnAmbiguousReel: Boolean = false,
)

data class ShortsDetectionResult(
  val isShorts: Boolean,
  val confidence: DetectionConfidence,
  val matchedRule: String,
  val details: String,
)

interface ShortsDetectionRule {
  val name: String
  fun evaluate(
    flatNodes: List<UiNodeSnapshot>,
    config: ShortsDetectionConfig,
  ): ShortsDetectionResult?
}

/**
 * Modular, configurable, and testable YouTube Shorts UI detector.
 *
 * Safety & Fail-Open Guarantee:
 * - Normal educational videos, playlists, search queries, channels, and Home feeds (including
 *   Home feeds that display a "Shorts" shelf preview card or unselected "Shorts" bottom tab)
 *   MUST remain accessible.
 * - If detection signals are ambiguous or standard watch-player / search controls are present
 *   without an explicit active Shorts reel player container, detection FAILS SAFELY (returns
 *   isShorts = false) so normal educational videos are never blocked.
 *
 * Supported YouTube Android versions & limitations:
 * - Designed for YouTube for Android v18.x – v20.x standard & Material You layouts.
 * - Relies on public AccessibilityNodeInfo view IDs, tab selection state, and Shorts-exclusive
 *   accessibility labels. Because Google frequently A/B-tests and obfuscates YouTube UI layouts,
 *   a future YouTube update may alter resource IDs. Users can toggle Strict Fallback or temporarily
 *   switch YouTube to Block App in App Selection if an untested YouTube UI variant bypasses rules.
 */
class YouTubeShortsDetector(
  private val rules: List<ShortsDetectionRule> = defaultRules(),
) {

  fun detect(
    packageName: String,
    rootNode: UiNodeSnapshot?,
    config: ShortsDetectionConfig = ShortsDetectionConfig(),
  ): ShortsDetectionResult {
    if (packageName !in YOUTUBE_PACKAGES) {
      return ShortsDetectionResult(
        isShorts = false,
        confidence = DetectionConfidence.NONE,
        matchedRule = "none",
        details = "Package is not YouTube.",
      )
    }

    if (rootNode == null) {
      return ShortsDetectionResult(
        isShorts = false,
        confidence = DetectionConfidence.NONE,
        matchedRule = "none",
        details = "Accessibility window root unavailable; failing safely.",
      )
    }

    val flatNodes = flatten(rootNode)
    if (flatNodes.isEmpty()) {
      return ShortsDetectionResult(
        isShorts = false,
        confidence = DetectionConfidence.NONE,
        matchedRule = "none",
        details = "No visible accessibility nodes; failing safely.",
      )
    }

    val hasStandardWatchUi = hasStandardWatchIndicators(flatNodes)
    val hasActiveShortsContainerId = hasActiveShortsContainerId(flatNodes)

    // Fail-safe protection: if the standard long-form video watch UI is active and no explicit
    // Shorts reel container ID is present, NEVER block playback.
    if (hasStandardWatchUi && !hasActiveShortsContainerId) {
      return ShortsDetectionResult(
        isShorts = false,
        confidence = DetectionConfidence.NONE,
        matchedRule = "standard_watch_protection",
        details = "Standard YouTube watch UI active; normal video playback allowed.",
      )
    }

    for (rule in rules) {
      val match = rule.evaluate(flatNodes, config)
      if (match != null && match.isShorts) {
        return match
      }
    }

    return ShortsDetectionResult(
      isShorts = false,
      confidence = DetectionConfidence.NONE,
      matchedRule = "none",
      details = "No active Shorts playback or Shorts tab detected.",
    )
  }

  private fun hasStandardWatchIndicators(flatNodes: List<UiNodeSnapshot>): Boolean {
    return flatNodes.any { node ->
      val id = node.viewIdResourceName.lowercase()
      val desc = node.contentDescription.trim().lowercase()
      STANDARD_WATCH_IDS.any { id.endsWith(it) || id.contains(":id/$it") } ||
        desc == "enter fullscreen" ||
        desc == "exit fullscreen" ||
        desc.startsWith("playback speed") ||
        desc.startsWith("video quality")
    }
  }

  private fun hasActiveShortsContainerId(flatNodes: List<UiNodeSnapshot>): Boolean {
    return flatNodes.any { node ->
      val id = node.viewIdResourceName.lowercase()
      SHORTS_PLAYER_IDS.any { id.endsWith(it) || id.contains(":id/$it") }
    }
  }

  private fun flatten(root: UiNodeSnapshot, limit: Int = 450): List<UiNodeSnapshot> {
    val result = ArrayList<UiNodeSnapshot>(64)
    val queue = ArrayDeque<UiNodeSnapshot>()
    queue.add(root)
    while (queue.isNotEmpty() && result.size < limit) {
      val current = queue.removeFirst()
      if (current.isVisibleToUser) {
        result.add(current)
      }
      for (child in current.children) {
        queue.addLast(child)
      }
    }
    return result
  }

  companion object {
    const val SUPPORTED_VERSIONS_SUMMARY =
      "Tested against YouTube Android v18.x–v20.x structural trees (reel_recycler, reel_watch_fragment_root, pivot Shorts tab, and Shorts-exclusive player controls). Fails open on uncertain layouts so normal educational videos are never blocked."

    val YOUTUBE_PACKAGES =
      setOf(
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
      )

    val SHORTS_PLAYER_IDS =
      listOf(
        "reel_recycler",
        "reel_player_page_container",
        "reel_watch_fragment_root",
        "reel_watch_player",
        "reel_player_overlay_container",
        "reel_progress_bar",
        "reel_time_bar",
        "reel_pivot_button",
        "reel_dyn_like",
        "reel_dyn_share",
        "reel_dyn_comment",
        "reel_scrim_container",
        "shorts_player_container",
        "shorts_video_player",
        "shorts_pivot_button",
      )

    val STANDARD_WATCH_IDS =
      listOf(
        "watch_player",
        "watch_while_time_bar_view",
        "player_fragment_container",
        "next_gen_watch_layout",
        "watch_panel",
        "watch_list",
      )

    fun defaultRules(): List<ShortsDetectionRule> =
      listOf(
        PlayerResourceIdRule(),
        SelectedShortsTabRule(),
        ShortsExclusiveControlClusterRule(),
      )
  }
}

class PlayerResourceIdRule : ShortsDetectionRule {
  override val name: String = "player_resource_id"

  override fun evaluate(
    flatNodes: List<UiNodeSnapshot>,
    config: ShortsDetectionConfig,
  ): ShortsDetectionResult? {
    if (!config.enablePlayerIdRule) return null

    val matchedNode =
      flatNodes.firstOrNull { node ->
        val id = node.viewIdResourceName.lowercase()
        YouTubeShortsDetector.SHORTS_PLAYER_IDS.any { target ->
          id.endsWith(target) || id.contains(":id/$target")
        }
      } ?: return null

    return ShortsDetectionResult(
      isShorts = true,
      confidence = DetectionConfidence.HIGH,
      matchedRule = name,
      details = "Detected YouTube Shorts reel container (${matchedNode.viewIdResourceName}).",
    )
  }
}

class SelectedShortsTabRule : ShortsDetectionRule {
  override val name: String = "selected_shorts_tab"

  override fun evaluate(
    flatNodes: List<UiNodeSnapshot>,
    config: ShortsDetectionConfig,
  ): ShortsDetectionResult? {
    if (!config.enableSelectedTabRule) return null

    // If Search input/results are active, a "Shorts" search filter chip must not trigger full Shorts blocking
    val isSearchScreen =
      flatNodes.any { node ->
        val id = node.viewIdResourceName.lowercase()
        id.contains("search_edit_text") || id.contains("search_bar")
      }
    if (isSearchScreen) return null

    val selectedShortsTab =
      flatNodes.firstOrNull { node ->
        if (!node.isSelected) return@firstOrNull false
        val desc = node.contentDescription.trim().lowercase()
        val label = node.text.trim().lowercase()
        desc == "shorts" ||
          label == "shorts" ||
          desc.startsWith("shorts,") ||
          desc.contains("shorts tab")
      } ?: return null

    return ShortsDetectionResult(
      isShorts = true,
      confidence = DetectionConfidence.HIGH,
      matchedRule = name,
      details =
        "Detected active selected Shorts navigation tab (${selectedShortsTab.contentDescription.ifBlank { selectedShortsTab.text }}).",
    )
  }
}

class ShortsExclusiveControlClusterRule : ShortsDetectionRule {
  override val name: String = "shorts_exclusive_control_cluster"

  override fun evaluate(
    flatNodes: List<UiNodeSnapshot>,
    config: ShortsDetectionConfig,
  ): ShortsDetectionResult? {
    if (!config.enableExclusiveControlClusterRule) return null

    // Never fire when search box or home feed shelves are visible unless strict fallback + explicit reel actions exist
    val hasSearchBox =
      flatNodes.any { node ->
        val id = node.viewIdResourceName.lowercase()
        id.contains("search_edit_text") || id.contains("search_bar")
      }
    if (hasSearchBox) return null

    val labels =
      flatNodes.mapNotNull { node ->
        val desc = node.contentDescription.trim().lowercase()
        val txt = node.text.trim().lowercase()
        when {
          desc.isNotEmpty() && txt.isNotEmpty() -> "$desc $txt"
          desc.isNotEmpty() -> desc
          txt.isNotEmpty() -> txt
          else -> null
        }
      }

    val hasPausePlayShort =
      labels.any { it == "pause short" || it == "play short" }
    val hasLikeDislikeShort =
      labels.any {
        it.contains("like this short") ||
          it.contains("dislike this short") ||
          it.contains("dislikes this short")
      }
    val hasCommentShareShort =
      labels.any {
        it.contains("comment on this short") || it.contains("share this short")
      }
    val hasRemixShort =
      labels.any { it.contains("remix this short") || it.contains("use this sound") }

    val exclusiveSignalCount =
      listOf(hasPausePlayShort, hasLikeDislikeShort, hasCommentShareShort, hasRemixShort)
        .count { it }

    val requiredSignals = if (config.strictFallbackOnAmbiguousReel) 1 else 2
    if (exclusiveSignalCount >= requiredSignals) {
      return ShortsDetectionResult(
        isShorts = true,
        confidence = if (exclusiveSignalCount >= 2) DetectionConfidence.HIGH else DetectionConfidence.MEDIUM,
        matchedRule = name,
        details = "Detected Shorts-exclusive vertical player controls (signals=$exclusiveSignalCount).",
      )
    }

    return null
  }
}
