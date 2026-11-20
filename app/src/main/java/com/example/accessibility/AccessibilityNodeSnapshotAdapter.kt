package com.example.accessibility

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Converts Android AccessibilityNodeInfo into a lightweight, privacy-safe UiNodeSnapshot.
 * Only invoked for YouTube packages during an active focus session, and explicitly skips
 * password fields or unrelated input text.
 */
object AccessibilityNodeSnapshotAdapter {

  fun captureSafeSnapshot(
    root: AccessibilityNodeInfo?,
    maxDepth: Int = 14,
    maxNodes: Int = 450,
  ): UiNodeSnapshot? {
    if (root == null) return null
    val counter = IntArray(1)
    return convertNode(root, depth = 0, maxDepth = maxDepth, counter = counter, maxNodes = maxNodes)
  }

  private fun convertNode(
    node: AccessibilityNodeInfo,
    depth: Int,
    maxDepth: Int,
    counter: IntArray,
    maxNodes: Int,
  ): UiNodeSnapshot? {
    if (depth > maxDepth || counter[0] >= maxNodes) return null
    if (node.isPassword) return null

    counter[0] += 1

    val childSnapshots = mutableListOf<UiNodeSnapshot>()
    val childCount = node.childCount
    for (i in 0 until childCount) {
      if (counter[0] >= maxNodes) break
      val child = node.getChild(i) ?: continue
      convertNode(child, depth + 1, maxDepth, counter, maxNodes)?.let { childSnapshots.add(it) }
    }

    val safeText =
      if (node.isEditable) {
        // Never capture typed search/input text
        ""
      } else {
        node.text?.toString()?.take(48).orEmpty()
      }

    return UiNodeSnapshot(
      viewIdResourceName = node.viewIdResourceName.orEmpty(),
      className = node.className?.toString().orEmpty(),
      contentDescription = node.contentDescription?.toString()?.take(64).orEmpty(),
      text = safeText,
      isSelected = node.isSelected,
      isVisibleToUser = node.isVisibleToUser,
      children = childSnapshots,
    )
  }
}
