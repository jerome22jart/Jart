package com.example.adb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives the 6-digit Wireless Debugging pairing code entered directly from the notification.
 */
class PairingCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_SUBMIT_CODE) return
        val remoteInput = RemoteInput.getResultsFromIntent(intent) ?: return
        val code = remoteInput.getCharSequence(KEY_PAIRING_CODE)?.toString().orEmpty()
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AdbPairingCoordinator.pairAndSetDeviceOwner(context, code)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SUBMIT_CODE = "com.example.action.SUBMIT_PAIRING_CODE"
        const val KEY_PAIRING_CODE = "steadyguard_pairing_code"
    }
}
