package com.example.services

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ServiceDiagnosticsSnapshot(
  val monitorServiceActive: Boolean = false,
  val lastSuccessfulCheckMillis: Long = 0L,
  val accessibilityEventsInspected: Long = 0L,
  val accessibilityBlocksTriggered: Long = 0L,
  val usagePollsExecuted: Long = 0L,
  val lastEventNote: String = "Idle",
)

object ServiceDiagnosticsTracker {

  private val _diagnostics = MutableStateFlow(ServiceDiagnosticsSnapshot())
  val diagnostics: StateFlow<ServiceDiagnosticsSnapshot> = _diagnostics.asStateFlow()

  fun markMonitorServiceState(active: Boolean, note: String? = null) {
    val now = System.currentTimeMillis()
    _diagnostics.update { current ->
      current.copy(
        monitorServiceActive = active,
        lastSuccessfulCheckMillis = now,
        lastEventNote = note ?: current.lastEventNote,
      )
    }
  }

  fun markAccessibilityCheck(blocked: Boolean = false, note: String? = null) {
    val now = System.currentTimeMillis()
    _diagnostics.update { current ->
      current.copy(
        lastSuccessfulCheckMillis = now,
        accessibilityEventsInspected = current.accessibilityEventsInspected + 1L,
        accessibilityBlocksTriggered =
          if (blocked) current.accessibilityBlocksTriggered + 1L else current.accessibilityBlocksTriggered,
        lastEventNote = note ?: current.lastEventNote,
      )
    }
  }

  fun markUsagePoll(note: String? = null) {
    val now = System.currentTimeMillis()
    _diagnostics.update { current ->
      current.copy(
        lastSuccessfulCheckMillis = now,
        usagePollsExecuted = current.usagePollsExecuted + 1L,
        lastEventNote = note ?: current.lastEventNote,
      )
    }
  }
}
