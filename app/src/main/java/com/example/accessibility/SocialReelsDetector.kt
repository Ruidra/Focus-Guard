package com.example.accessibility

import com.example.blocking.EssentialAppsPolicy
import com.example.database.BlockReason

data class SocialReelsDetectionResult(
  val isBlockedShortFeed: Boolean,
  val reason: BlockReason? = null,
  val matchedRule: String = "none",
  val details: String = "",
)

/**
 * Modular, fail-safe Accessibility tree detector for short-form feeds inside social media apps:
 * - Instagram Reels (keeps Direct Messages, Stories replies, and Profile accessible)
 * - Facebook Reels (keeps Messenger, Groups, Search, and regular posts accessible)
 * - TikTok For You / Following feeds (keeps Inbox / Direct Messages accessible when in selective mode)
 */
class SocialReelsDetector {

  fun detect(
    packageName: String,
    rootNode: UiNodeSnapshot?,
  ): SocialReelsDetectionResult {
    if (rootNode == null || packageName !in EssentialAppsPolicy.REELS_CAPABLE_SOCIAL_PACKAGES) {
      return SocialReelsDetectionResult(isBlockedShortFeed = false)
    }

    val flatNodes = flatten(rootNode)
    if (flatNodes.isEmpty()) return SocialReelsDetectionResult(isBlockedShortFeed = false)

    return when (packageName) {
      EssentialAppsPolicy.INSTAGRAM_PACKAGE,
      EssentialAppsPolicy.INSTAGRAM_LITE_PACKAGE -> detectInstagramReels(flatNodes)

      EssentialAppsPolicy.FACEBOOK_PACKAGE,
      EssentialAppsPolicy.FACEBOOK_LITE_PACKAGE -> detectFacebookReels(flatNodes)

      EssentialAppsPolicy.TIKTOK_PACKAGE,
      EssentialAppsPolicy.TIKTOK_ASIA_PACKAGE,
      EssentialAppsPolicy.TIKTOK_LITE_PACKAGE -> detectTikTokFeed(flatNodes)

      else -> SocialReelsDetectionResult(isBlockedShortFeed = false)
    }
  }

  private fun detectInstagramReels(nodes: List<UiNodeSnapshot>): SocialReelsDetectionResult {
    // Allow Instagram Direct Messaging screens safely
    val isMessagingUi =
      nodes.any { node ->
        val id = node.viewIdResourceName.lowercase()
        val desc = node.contentDescription.trim().lowercase()
        id.contains("direct_inbox") ||
          id.contains("direct_thread") ||
          id.contains("row_thread") ||
          id.contains("message_composer") ||
          desc == "direct messaging"
      }
    if (isMessagingUi) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = false,
        matchedRule = "instagram_dm_allowed",
        details = "Instagram Direct Messages allowed.",
      )
    }

    val reelsIdMatch =
      nodes.firstOrNull { node ->
        val id = node.viewIdResourceName.lowercase()
        INSTAGRAM_REELS_IDS.any { target -> id.endsWith(target) || id.contains(":id/$target") }
      }
    if (reelsIdMatch != null) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = true,
        reason = BlockReason.INSTAGRAM_REELS,
        matchedRule = "instagram_reels_container",
        details = "Detected Instagram Reels viewer (${reelsIdMatch.viewIdResourceName}).",
      )
    }

    val selectedReelsTab =
      nodes.firstOrNull { node ->
        if (!node.isSelected) return@firstOrNull false
        val desc = node.contentDescription.trim().lowercase()
        val txt = node.text.trim().lowercase()
        desc == "reels" || txt == "reels" || desc.startsWith("reels,") || desc.contains("reels tab")
      }
    if (selectedReelsTab != null) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = true,
        reason = BlockReason.INSTAGRAM_REELS,
        matchedRule = "instagram_reels_tab",
        details = "Detected selected Instagram Reels tab.",
      )
    }

    val hasReelsAudioOrFollow =
      nodes.any {
        val desc = it.contentDescription.lowercase()
        val txt = it.text.lowercase()
        desc.contains("original audio") || desc.contains("audio page") || txt == "reels"
      }
    val hasReelsActions =
      nodes.any {
        val desc = it.contentDescription.lowercase()
        desc.contains("like reel") || desc.contains("comment on reel") || desc.contains("remix")
      }
    if (hasReelsAudioOrFollow && hasReelsActions) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = true,
        reason = BlockReason.INSTAGRAM_REELS,
        matchedRule = "instagram_reels_controls",
        details = "Detected Instagram Reels interactive controls.",
      )
    }

    return SocialReelsDetectionResult(isBlockedShortFeed = false)
  }

  private fun detectFacebookReels(nodes: List<UiNodeSnapshot>): SocialReelsDetectionResult {
    val reelsIdMatch =
      nodes.firstOrNull { node ->
        val id = node.viewIdResourceName.lowercase()
        FACEBOOK_REELS_IDS.any { target -> id.endsWith(target) || id.contains(":id/$target") }
      }
    if (reelsIdMatch != null) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = true,
        reason = BlockReason.FACEBOOK_REELS,
        matchedRule = "facebook_reels_container",
        details = "Detected Facebook Reels viewer (${reelsIdMatch.viewIdResourceName}).",
      )
    }

    val selectedReelsTab =
      nodes.firstOrNull { node ->
        if (!node.isSelected) return@firstOrNull false
        val desc = node.contentDescription.trim().lowercase()
        val txt = node.text.trim().lowercase()
        desc == "reels" || txt == "reels" || desc.startsWith("reels,") || desc.contains("reels tab")
      }
    if (selectedReelsTab != null) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = true,
        reason = BlockReason.FACEBOOK_REELS,
        matchedRule = "facebook_reels_tab",
        details = "Detected selected Facebook Reels tab.",
      )
    }

    val hasReelsHeader =
      nodes.any { node ->
        val txt = node.text.trim().lowercase()
        val desc = node.contentDescription.trim().lowercase()
        txt == "reels" || desc == "reels player" || desc.contains("pause reel")
      }
    val hasWatchActions =
      nodes.any { node ->
        val desc = node.contentDescription.lowercase()
        desc.contains("like this reel") ||
          desc.contains("comment on this reel") ||
          desc.contains("share this reel") ||
          desc.contains("more options for this reel")
      }
    if (hasReelsHeader && hasWatchActions) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = true,
        reason = BlockReason.FACEBOOK_REELS,
        matchedRule = "facebook_reels_controls",
        details = "Detected Facebook Reels full-screen player controls.",
      )
    }

    return SocialReelsDetectionResult(isBlockedShortFeed = false)
  }

  private fun detectTikTokFeed(nodes: List<UiNodeSnapshot>): SocialReelsDetectionResult {
    // Allow TikTok Inbox / Direct Messages when user only blocks the feed
    val isInboxOrChat =
      nodes.any { node ->
        val desc = node.contentDescription.trim().lowercase()
        val txt = node.text.trim().lowercase()
        val id = node.viewIdResourceName.lowercase()
        (node.isSelected && (desc == "inbox" || txt == "inbox")) ||
          id.contains("chat_message") ||
          id.contains("im_input")
      }
    if (isInboxOrChat) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = false,
        matchedRule = "tiktok_inbox_allowed",
        details = "TikTok Inbox / messages allowed.",
      )
    }

    val hasForYouOrFeedTab =
      nodes.any { node ->
        val desc = node.contentDescription.trim().lowercase()
        val txt = node.text.trim().lowercase()
        (node.isSelected && (txt == "for you" || desc == "for you" || txt == "following" || desc == "home")) ||
          node.viewIdResourceName.lowercase().contains("feed_pager")
      }
    if (hasForYouOrFeedTab) {
      return SocialReelsDetectionResult(
        isBlockedShortFeed = true,
        reason = BlockReason.TIKTOK_FEED,
        matchedRule = "tiktok_for_you_feed",
        details = "Detected TikTok For You short-video feed.",
      )
    }

    return SocialReelsDetectionResult(isBlockedShortFeed = false)
  }

  private fun flatten(root: UiNodeSnapshot, limit: Int = 350): List<UiNodeSnapshot> {
    val result = ArrayList<UiNodeSnapshot>(48)
    val queue = ArrayDeque<UiNodeSnapshot>()
    queue.add(root)
    while (queue.isNotEmpty() && result.size < limit) {
      val current = queue.removeFirst()
      if (current.isVisibleToUser) result.add(current)
      for (child in current.children) queue.addLast(child)
    }
    return result
  }

  companion object {
    val INSTAGRAM_REELS_IDS =
      listOf(
        "clips_viewer_view_pager",
        "clips_video_container",
        "clips_ufi_component",
        "clips_overlay_container",
        "reel_viewer_root",
      )

    val FACEBOOK_REELS_IDS =
      listOf(
        "fb_shorts_viewer",
        "fb_shorts_unified_player",
        "reels_viewer_container",
        "reels_overlay_view",
      )
  }
}
