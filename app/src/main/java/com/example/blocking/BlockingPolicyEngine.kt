package com.example.blocking

import com.example.database.BlockReason
import com.example.settings.ActiveSessionState

sealed interface BlockingDecision {
  data object Allow : BlockingDecision

  data class BlockApp(
    val packageName: String,
    val reason: BlockReason,
  ) : BlockingDecision
}

class BlockingPolicyEngine(
  private val cooldownMillis: Long = 1800L,
) {
  private var lastBlockedKey: String? = null
  private var lastBlockedAtMillis: Long = 0L

  fun evaluateForegroundPackage(
    packageName: String,
    sessionState: ActiveSessionState,
    protectedPackages: Set<String>,
    nowMillis: Long = System.currentTimeMillis(),
  ): BlockingDecision {
    if (!sessionState.isActive || sessionState.isPaused || sessionState.isBreakActive) {
      return BlockingDecision.Allow
    }
    if (sessionState.remainingMillis(nowMillis) <= 0L) return BlockingDecision.Allow
    if (packageName.isBlank()) return BlockingDecision.Allow
    if (packageName in protectedPackages) return BlockingDecision.Allow

    if (packageName in sessionState.blockedPackages) {
      return BlockingDecision.BlockApp(packageName = packageName, reason = BlockReason.BLOCKED_APP)
    }

    return BlockingDecision.Allow
  }

  fun shouldTriggerOverlay(
    packageName: String,
    reason: BlockReason,
    nowMillis: Long = System.currentTimeMillis(),
  ): Boolean {
    val key = "${packageName}:${reason.name}"
    if (key == lastBlockedKey && (nowMillis - lastBlockedAtMillis) < cooldownMillis) {
      return false
    }
    lastBlockedKey = key
    lastBlockedAtMillis = nowMillis
    return true
  }

  fun resetCooldown() {
    lastBlockedKey = null
    lastBlockedAtMillis = 0L
  }
}
