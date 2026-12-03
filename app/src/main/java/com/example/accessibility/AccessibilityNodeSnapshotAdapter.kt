package com.example.accessibility

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Converts Android AccessibilityNodeInfo into a lightweight, privacy-safe UiNodeSnapshot.
 * Invoked only for YouTube, selective Reels apps, or supported browser URL bars during active focus.
 * Explicitly skips password fields and non-URL editable message/search inputs.
 */
object AccessibilityNodeSnapshotAdapter {

  private val URL_BAR_ID_HINTS =
    listOf(
      "url_bar",
      "location_bar",
      "url_field",
      "address_bar",
      "toolbar_url",
      "omnibox",
      "search_url",
    )

  fun captureSafeSnapshot(
    root: AccessibilityNodeInfo?,
    allowEditableUrlBars: Boolean = false,
    maxDepth: Int = 14,
    maxNodes: Int = 450,
  ): UiNodeSnapshot? {
    if (root == null) return null
    val counter = IntArray(1)
    return convertNode(
      node = root,
      depth = 0,
      maxDepth = maxDepth,
      counter = counter,
      maxNodes = maxNodes,
      allowEditableUrlBars = allowEditableUrlBars,
    )
  }

  private fun convertNode(
    node: AccessibilityNodeInfo,
    depth: Int,
    maxDepth: Int,
    counter: IntArray,
    maxNodes: Int,
    allowEditableUrlBars: Boolean,
  ): UiNodeSnapshot? {
    if (depth > maxDepth || counter[0] >= maxNodes) return null
    if (node.isPassword) return null

    counter[0] += 1

    val viewId = node.viewIdResourceName.orEmpty()
    val isUrlBar =
      allowEditableUrlBars &&
        URL_BAR_ID_HINTS.any { hint -> viewId.lowercase().contains(hint) }

    val childSnapshots = mutableListOf<UiNodeSnapshot>()
    val childCount = node.childCount
    for (i in 0 until childCount) {
      if (counter[0] >= maxNodes) break
      val child = node.getChild(i) ?: continue
      convertNode(
        node = child,
        depth = depth + 1,
        maxDepth = maxDepth,
        counter = counter,
        maxNodes = maxNodes,
        allowEditableUrlBars = allowEditableUrlBars,
      )?.let { childSnapshots.add(it) }
    }

    val safeText =
      when {
        isUrlBar -> node.text?.toString()?.take(180).orEmpty()
        node.isEditable -> ""
        else -> node.text?.toString()?.take(64).orEmpty()
      }

    return UiNodeSnapshot(
      viewIdResourceName = viewId,
      className = node.className?.toString().orEmpty(),
      contentDescription = node.contentDescription?.toString()?.take(80).orEmpty(),
      text = safeText,
      isSelected = node.isSelected,
      isVisibleToUser = node.isVisibleToUser,
      children = childSnapshots,
    )
  }
}
