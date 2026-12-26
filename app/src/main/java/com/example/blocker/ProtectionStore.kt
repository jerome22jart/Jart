package com.example.blocker

import android.content.Context
import android.content.SharedPreferences

/**
 * Local-only state store for SteadyGuard. All data stays strictly on this phone.
 *
 * Notice what is intentionally absent once [isPermanentlyActivated] is true:
 * - No timer or end date
 * - No off button or reset method
 * - No remote control, password, or cloud sync
 */
class ProtectionStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext
            .createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isPermanentlyActivated: Boolean
        get() = prefs.getBoolean(KEY_PERMANENT_ACTIVE, false)

    val isTestModeEnabled: Boolean
        get() = !isPermanentlyActivated && prefs.getBoolean(KEY_TEST_MODE, false)

    val isBlockingEnabledNow: Boolean
        get() = isPermanentlyActivated || isTestModeEnabled

    val hasSeenDnsOk: Boolean
        get() = prefs.getBoolean(KEY_SEEN_DNS_OK, false)

    val lastDnsWarningTimeMs: Long
        get() = prefs.getLong(KEY_LAST_DNS_WARN_MS, 0L)

    fun setTestModeEnabled(enabled: Boolean) {
        if (isPermanentlyActivated) return
        prefs.edit().putBoolean(KEY_TEST_MODE, enabled).apply()
    }

    /**
     * One-way permanent activation. Once called, blocking remains active with no off button
     * and Settings protection is turned on permanently.
     */
    fun activatePermanently() {
        prefs.edit()
            .putBoolean(KEY_PERMANENT_ACTIVE, true)
            .putBoolean(KEY_TEST_MODE, false)
            .commit()
    }

    fun markDnsSeenOk() {
        prefs.edit().putBoolean(KEY_SEEN_DNS_OK, true).apply()
    }

    fun recordDnsWarningSent(nowMs: Long) {
        prefs.edit().putLong(KEY_LAST_DNS_WARN_MS, nowMs).apply()
    }

    companion object {
        private const val PREFS_NAME = "steadyguard_local_state"
        private const val KEY_PERMANENT_ACTIVE = "permanent_active"
        private const val KEY_TEST_MODE = "test_mode_enabled"
        private const val KEY_SEEN_DNS_OK = "seen_dns_ok"
        private const val KEY_LAST_DNS_WARN_MS = "last_dns_warn_ms"
    }
}
