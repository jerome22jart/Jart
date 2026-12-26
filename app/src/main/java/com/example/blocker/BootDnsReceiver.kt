package com.example.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Checks Private DNS after phone restart or app reinstall and warns locally if changed.
 */
class BootDnsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        PrivateDnsMonitor.checkAndWarnIfChanged(context)
    }
}
