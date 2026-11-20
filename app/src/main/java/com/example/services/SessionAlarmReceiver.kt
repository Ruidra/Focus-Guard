package com.example.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.FocusGuardApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SessionAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val pendingResult = goAsync()
    val app = context.applicationContext as? FocusGuardApplication
    if (app == null) {
      pendingResult.finish()
      return
    }
    CoroutineScope(Dispatchers.IO).launch {
      try {
        app.timerEngine.completeExpiredSessionIfNeeded()
      } finally {
        pendingResult.finish()
      }
    }
  }
}
