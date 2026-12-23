package com.example.lock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Direct-Boot-aware receiver that saves monotonic checkpoints on shutdown/time changes
 * and runs expiry checks on boot, app update, or AlarmManager wakeup.
 */
class LockBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val manager = LockManager(context)
        manager.tickAndExpireIfReady()
    }
}
