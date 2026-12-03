package com.example.accessibility

import com.example.blocking.EssentialAppsPolicy
import com.example.database.BlockReason

data class ShortFormUrlMatch(
  val isBlockedUrl: Boolean,
  val reason: BlockReason? = null,
  val matchedUrl: String = "",
)

/**
 * Detects short-form entertainment URLs in mobile browsers and webviews
 * while preserving normal educational YouTube watch/playlist/search/channel URLs.
 */
object ShortFormUrlDetector {

  private val youtubeShortsUrlRegex =
    Regex("""(?:https?://)?(?:www\.|m\.)?(?:youtube\.com|youtube-nocookie\.com)/shorts(?:/|\?|$)""", RegexOption.IGNORE_CASE)

  private val youtubeNormalAllowedRegex =
    Regex("""(?:https?://)?(?:www\.|m\.)?(?:youtube\.com/(?:watch|playlist|results|channel|c/|@|feed/subscriptions)|youtu\.be/)""", RegexOption.IGNORE_CASE)

  private val instagramReelsUrlRegex =
    Regex("""(?:https?://)?(?:www\.|m\.)?instagram\.com/(?:reels|reel)(?:/|\?|$)""", RegexOption.IGNORE_CASE)

  private val facebookReelsUrlRegex =
    Regex("""(?:https?://)?(?:www\.|m\.|web\.)?(?:facebook\.com/reel(?:/|\?|$)|fb\.watch/)""", RegexOption.IGNORE_CASE)

  private val tiktokUrlRegex =
    Regex("""(?:https?://)?(?:www\.|m\.|vm\.|vt\.)?tiktok\.com(?:/|\?|$)""", RegexOption.IGNORE_CASE)

  private val urlBarIdHints =
    listOf("url_bar", "location_bar", "url_field", "address_bar", "toolbar_url", "omnibox")

  fun inspectUrlText(
    rawText: String,
    blockYoutubeShorts: Boolean = true,
    blockSocialReels: Boolean = true,
  ): ShortFormUrlMatch {
    val text = rawText.trim()
    if (text.isBlank()) return ShortFormUrlMatch(false)

    // Never block normal YouTube video links, playlists, searches, or channels
    if (youtubeNormalAllowedRegex.containsMatchIn(text)) {
      return ShortFormUrlMatch(false)
    }

    if (blockYoutubeShorts && youtubeShortsUrlRegex.containsMatchIn(text)) {
      return ShortFormUrlMatch(
        isBlockedUrl = true,
        reason = BlockReason.YOUTUBE_SHORTS,
        matchedUrl = text,
      )
    }

    if (blockSocialReels) {
      if (instagramReelsUrlRegex.containsMatchIn(text)) {
        return ShortFormUrlMatch(
          isBlockedUrl = true,
          reason = BlockReason.INSTAGRAM_REELS,
          matchedUrl = text,
        )
      }
      if (facebookReelsUrlRegex.containsMatchIn(text)) {
        return ShortFormUrlMatch(
          isBlockedUrl = true,
          reason = BlockReason.FACEBOOK_REELS,
          matchedUrl = text,
        )
      }
      if (tiktokUrlRegex.containsMatchIn(text)) {
        return ShortFormUrlMatch(
          isBlockedUrl = true,
          reason = BlockReason.TIKTOK_FEED,
          matchedUrl = text,
        )
      }
    }

    return ShortFormUrlMatch(false)
  }

  fun detectInBrowserTree(
    packageName: String,
    rootNode: UiNodeSnapshot?,
    blockYoutubeShorts: Boolean,
    blockSocialReels: Boolean,
  ): ShortFormUrlMatch {
    if (packageName !in EssentialAppsPolicy.BROWSER_PACKAGES || rootNode == null) {
      return ShortFormUrlMatch(false)
    }
    val nodes = flattenLimited(rootNode)
    for (node in nodes) {
      val id = node.viewIdResourceName.lowercase()
      val isUrlNode = urlBarIdHints.any { id.contains(it) }
      if (!isUrlNode) continue
      val candidates = listOf(node.text, node.contentDescription).filter { it.isNotBlank() }
      for (candidate in candidates) {
        val match =
          inspectUrlText(
            rawText = candidate,
            blockYoutubeShorts = blockYoutubeShorts,
            blockSocialReels = blockSocialReels,
          )
        if (match.isBlockedUrl) return match
      }
    }
    return ShortFormUrlMatch(false)
  }

  private fun flattenLimited(root: UiNodeSnapshot, limit: Int = 200): List<UiNodeSnapshot> {
    val result = ArrayList<UiNodeSnapshot>(32)
    val queue = ArrayDeque<UiNodeSnapshot>()
    queue.add(root)
    while (queue.isNotEmpty() && result.size < limit) {
      val current = queue.removeFirst()
      if (current.isVisibleToUser) result.add(current)
      for (child in current.children) queue.addLast(child)
    }
    return result
  }
}
