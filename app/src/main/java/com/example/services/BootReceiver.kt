package com.example.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.FocusGuardApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    if (
      action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED
    ) {
      return
    }
    val pendingResult = goAsync()
    val app = context.applicationContext as? FocusGuardApplication
    if (app == null) {
      pendingResult.finish()
      return
    }
    CoroutineScope(Dispatchers.IO).launch {
      try {
        app.timerEngine.restoreAfterBootOrRestart()
      } finally {
        pendingResult.finish()
      }
    }
  }
}
