package com.example.lock

import android.content.Context
import android.content.SharedPreferences

/**
 * Direct-Boot-aware local storage for SteadyGuard lock state.
 * Uses Device Protected Storage so boot receivers can enforce and expire locks
 * immediately after restart, even before the user unlocks the phone.
 */
class LockStateStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext
            .createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): LockClockSnapshot = LockClockSnapshot(
        active = prefs.getBoolean(KEY_ACTIVE, false),
        expired = prefs.getBoolean(KEY_EXPIRED, false),
        durationId = prefs.getString(KEY_DURATION_ID, LockDuration.THIRTY_DAYS.id)
            ?: LockDuration.THIRTY_DAYS.id,
        durationMs = prefs.getLong(KEY_DURATION_MS, 0L),
        accumulatedElapsedMs = prefs.getLong(KEY_ACCUMULATED_MS, 0L),
        lastElapsedRealtimeMs = prefs.getLong(KEY_LAST_ELAPSED_MS, 0L),
        lastWallClockMs = prefs.getLong(KEY_LAST_WALL_MS, 0L),
        lastBootCount = prefs.getInt(KEY_LAST_BOOT_COUNT, -1),
        activatedAtWallMs = prefs.getLong(KEY_ACTIVATED_WALL_MS, 0L),
        accountsReminderDismissed = prefs.getBoolean(KEY_ACCOUNTS_REMINDER_DONE, false),
        dnsVerifiedHost = prefs.getString(KEY_DNS_HOST, "") ?: "",
        chromePolicyApplied = prefs.getBoolean(KEY_CHROME_POLICY, false),
        lastError = prefs.getString(KEY_LAST_ERROR, "") ?: "",
    )

    fun write(snapshot: LockClockSnapshot) {
        prefs.edit()
            .putBoolean(KEY_ACTIVE, snapshot.active)
            .putBoolean(KEY_EXPIRED, snapshot.expired)
            .putString(KEY_DURATION_ID, snapshot.durationId)
            .putLong(KEY_DURATION_MS, snapshot.durationMs)
            .putLong(KEY_ACCUMULATED_MS, snapshot.accumulatedElapsedMs)
            .putLong(KEY_LAST_ELAPSED_MS, snapshot.lastElapsedRealtimeMs)
            .putLong(KEY_LAST_WALL_MS, snapshot.lastWallClockMs)
            .putInt(KEY_LAST_BOOT_COUNT, snapshot.lastBootCount)
            .putLong(KEY_ACTIVATED_WALL_MS, snapshot.activatedAtWallMs)
            .putBoolean(KEY_ACCOUNTS_REMINDER_DONE, snapshot.accountsReminderDismissed)
            .putString(KEY_DNS_HOST, snapshot.dnsVerifiedHost)
            .putBoolean(KEY_CHROME_POLICY, snapshot.chromePolicyApplied)
            .putString(KEY_LAST_ERROR, snapshot.lastError)
            .commit()
    }

    fun markAccountsReminderDismissed() {
        prefs.edit().putBoolean(KEY_ACCOUNTS_REMINDER_DONE, true).apply()
    }

    fun clearExpiredFlag() {
        prefs.edit().putBoolean(KEY_EXPIRED, false).apply()
    }

    companion object {
        private const val PREFS_NAME = "steadyguard_lock_state"
        private const val KEY_ACTIVE = "active"
        private const val KEY_EXPIRED = "expired"
        private const val KEY_DURATION_ID = "duration_id"
        private const val KEY_DURATION_MS = "duration_ms"
        private const val KEY_ACCUMULATED_MS = "accumulated_ms"
        private const val KEY_LAST_ELAPSED_MS = "last_elapsed_ms"
        private const val KEY_LAST_WALL_MS = "last_wall_ms"
        private const val KEY_LAST_BOOT_COUNT = "last_boot_count"
        private const val KEY_ACTIVATED_WALL_MS = "activated_wall_ms"
        private const val KEY_ACCOUNTS_REMINDER_DONE = "accounts_reminder_done"
        private const val KEY_DNS_HOST = "dns_host"
        private const val KEY_CHROME_POLICY = "chrome_policy"
        private const val KEY_LAST_ERROR = "last_error"
    }
}
