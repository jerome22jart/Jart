package com.example.lock

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.adb.AdbKeyStore
import com.example.admin.SteadyGuardAdminReceiver

data class PrivateDnsResult(
    val success: Boolean,
    val code: Int,
    val userMessage: String,
    val activeServerName: String = "",
)

data class DeviceChecks(
    val android11OrNewer: Boolean,
    val sdkInt: Int,
    val wifiConnected: Boolean,
    val developerOptionsEnabled: Boolean,
    val wirelessDebuggingEnabled: Boolean,
    val isDeviceOwner: Boolean,
    val privateDnsMode: String,
    val privateDnsHost: String,
    val privateDnsActive: Boolean,
    val hasManagedProfile: Boolean,
    val visibleAccountCount: Int,
)

/**
 * Coordinates all real Android DevicePolicyManager actions for SteadyGuard.
 *
 * Strictly enforces user guarantees:
 * - Never blocks calls or emergency calls
 * - Never postpones or blocks system updates
 * - Never blocks factory reset (DISALLOW_FACTORY_RESET is never set)
 * - Never exposes an early-disable, shorten, or bypass function
 * - Automatically clears every restriction and Device Owner status on expiry
 */
class LockManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val dpm: DevicePolicyManager = appContext.getSystemService(DevicePolicyManager::class.java)
    private val store = LockStateStore(appContext)
    private val admin = SteadyGuardAdminReceiver.componentName(appContext)

    fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(appContext.packageName)

    fun readSnapshot(): LockClockSnapshot = store.read()

    fun dismissAccountsReminder() {
        store.markAccountsReminderDismissed()
    }

    fun clearExpiredFlag() {
        store.clearExpiredFlag()
    }

    fun collectDeviceChecks(): DeviceChecks {
        val cm = appContext.getSystemService(ConnectivityManager::class.java)
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }
        val wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val devEnabled = safeGlobalInt(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        val wirelessAdbEnabled = safeGlobalInt("adb_wifi_enabled", 0) == 1

        val dnsMode = safeGlobalString("private_dns_mode")
        val dnsSpec = safeGlobalString("private_dns_specifier")
        val linkDnsActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && linkProps != null) {
            linkProps.isPrivateDnsActive
        } else {
            false
        }
        val linkDnsHost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && linkProps != null) {
            linkProps.privateDnsServerName ?: ""
        } else {
            ""
        }

        val userManager = appContext.getSystemService(UserManager::class.java)
        val hasManagedProfile = try {
            userManager.userProfiles.size > 1
        } catch (_: Exception) {
            false
        }

        val accountCount = try {
            android.accounts.AccountManager.get(appContext).accounts.size
        } catch (_: Exception) {
            0
        }

        return DeviceChecks(
            android11OrNewer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
            sdkInt = Build.VERSION.SDK_INT,
            wifiConnected = wifiConnected,
            developerOptionsEnabled = devEnabled,
            wirelessDebuggingEnabled = wirelessAdbEnabled,
            isDeviceOwner = isDeviceOwner(),
            privateDnsMode = dnsMode,
            privateDnsHost = if (linkDnsHost.isNotBlank()) linkDnsHost else dnsSpec,
            privateDnsActive = linkDnsActive,
            hasManagedProfile = hasManagedProfile,
            visibleAccountCount = accountCount,
        )
    }

    /**
     * Configures Android global Private DNS to family.cloudflare-dns.com using Device Owner API.
     * Handles all return codes gracefully so the user knows clearly if Wi-Fi/network blocked port 853.
     */
    fun applyFamilyPrivateDns(): PrivateDnsResult {
        if (!isDeviceOwner()) {
            return PrivateDnsResult(
                success = false,
                code = -1,
                userMessage = "SteadyGuard is not Device Owner yet. Complete the pairing step first.",
            )
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val result = dpm.setGlobalPrivateDnsModeSpecifiedHost(admin, FAMILY_DNS_HOST)
                val checks = collectDeviceChecks()
                when (result) {
                    DevicePolicyManager.PRIVATE_DNS_SET_NO_ERROR -> PrivateDnsResult(
                        success = true,
                        code = result,
                        userMessage = "Private DNS is set to $FAMILY_DNS_HOST.",
                        activeServerName = checks.privateDnsHost.ifBlank { FAMILY_DNS_HOST },
                    )
                    DevicePolicyManager.PRIVATE_DNS_SET_ERROR_HOST_NOT_SERVING -> PrivateDnsResult(
                        success = false,
                        code = result,
                        userMessage = "This network couldn't reach $FAMILY_DNS_HOST (port 853 may be blocked or offline). Try a different Wi-Fi or mobile data, then retry.",
                    )
                    else -> PrivateDnsResult(
                        success = false,
                        code = result,
                        userMessage = "Android couldn't apply Private DNS right now (code $result). Check your internet connection and retry.",
                    )
                }
            } catch (e: SecurityException) {
                PrivateDnsResult(
                    success = false,
                    code = -2,
                    userMessage = "Permission denied setting Private DNS: ${e.message ?: "unknown error"}.",
                )
            } catch (e: IllegalArgumentException) {
                PrivateDnsResult(
                    success = false,
                    code = -3,
                    userMessage = "Invalid DNS host: ${e.message ?: FAMILY_DNS_HOST}.",
                )
            }
        } else {
            PrivateDnsResult(
                success = false,
                code = -4,
                userMessage = "Automatic Private DNS setup requires Android 10 or newer.",
            )
        }
    }

    /**
     * Disables Chrome's own DNS-over-HTTPS so Chrome must follow the system Private DNS filter.
     * Also applies the same policy to common Chromium browsers if installed.
     */
    fun disableChromeSecureDns(): Boolean {
        if (!isDeviceOwner()) return false
        var chromeApplied = false
        val policy = Bundle().apply {
            putString("DnsOverHttpsMode", "off")
        }
        for (pkg in CHROMIUM_PACKAGES) {
            try {
                dpm.setApplicationRestrictions(admin, pkg, policy)
                if (pkg == CHROME_PACKAGE) {
                    chromeApplied = true
                }
            } catch (_: Exception) {
                // Package might not be installed on this phone; safely ignore.
            }
        }
        return chromeApplied
    }

    /**
     * Applies the full self-commitment lock ONLY after the user gives final confirmation.
     *
     * Restrictions enabled:
     * - Private DNS locked to family.cloudflare-dns.com
     * - Chrome / Chromium Secure DNS turned off
     * - DISALLOW_CONFIG_PRIVATE_DNS
     * - DISALLOW_CONFIG_VPN
     * - DISALLOW_SAFE_BOOT
     * - DISALLOW_DEBUGGING_FEATURES (plus turns off USB & Wireless debugging)
     * - DISALLOW_CONFIG_DATE_TIME (with AUTO_TIME enabled)
     * - Uninstall blocked for SteadyGuard
     *
     * Restrictions intentionally NEVER enabled:
     * - Calls / emergency calls
     * - System updates
     * - Factory reset
     * - Adding accounts back (DISALLOW_MODIFY_ACCOUNTS is never set)
     */
    fun activateLock(duration: LockDuration): LockActivationOutcome {
        val current = store.read()
        if (current.active) {
            return LockActivationOutcome.AlreadyActive
        }
        if (!isDeviceOwner()) {
            return LockActivationOutcome.Failed("SteadyGuard must be set as Device Owner first.")
        }

        val dnsResult = applyFamilyPrivateDns()
        if (!dnsResult.success) {
            return LockActivationOutcome.Failed(dnsResult.userMessage)
        }

        val chromeApplied = disableChromeSecureDns()

        try {
            // Ensure automatic network time stays on before locking date/time edits.
            dpm.setGlobalSetting(admin, Settings.Global.AUTO_TIME, "1")
            dpm.setGlobalSetting(admin, Settings.Global.AUTO_TIME_ZONE, "1")

            LOCKED_USER_RESTRICTIONS.forEach { restriction ->
                dpm.addUserRestriction(admin, restriction)
            }

            dpm.setUninstallBlocked(admin, appContext.packageName, true)

            // Disable debugging toggles immediately so Wireless/USB debugging can't be reused.
            try {
                dpm.setGlobalSetting(admin, "adb_wifi_enabled", "0")
                dpm.setGlobalSetting(admin, Settings.Global.ADB_ENABLED, "0")
            } catch (_: Exception) {
                // Some OEM builds disallow global setting writes directly; DISALLOW_DEBUGGING_FEATURES covers it.
            }

            // Wipe the local ADB RSA keypair after activation.
            AdbKeyStore(appContext).wipe()
        } catch (e: Exception) {
            return LockActivationOutcome.Failed(
                "Could not finish applying lock settings: ${e.message ?: "unknown error"}.",
            )
        }

        val snapshot = LockClockEngine.createActive(
            duration = duration,
            nowElapsedMs = SystemClock.elapsedRealtime(),
            nowWallMs = System.currentTimeMillis(),
            bootCount = safeBootCount(),
            dnsVerifiedHost = dnsResult.activeServerName.ifBlank { FAMILY_DNS_HOST },
            chromePolicyApplied = chromeApplied,
        )
        store.write(snapshot)
        LockAlarmScheduler.scheduleNextCheck(appContext, duration.durationMs)
        postStatusNotification(
            id = NOTIF_LOCK_STARTED_ID,
            title = appContext.getString(R.string.notif_lock_started_title),
            body = appContext.getString(R.string.notif_lock_started_body, duration.shortLabel),
        )
        return LockActivationOutcome.Success(snapshot)
    }

    /**
     * Advances the tamper-resistant clock checkpoint. If the chosen duration has fully elapsed,
     * removes ALL restrictions, unblocks uninstall, resets Chrome policy and Private DNS,
     * and releases Device Owner status automatically.
     */
    fun tickAndExpireIfReady(): ClockTickResult {
        val current = store.read()
        if (!current.active) {
            return ClockTickResult(
                updatedSnapshot = current,
                remainingMs = 0L,
                isExpired = current.expired,
            )
        }

        val autoTimeEnabled = safeGlobalInt(Settings.Global.AUTO_TIME, 1) == 1
        val tick = LockClockEngine.advance(
            snapshot = current,
            nowElapsedMs = SystemClock.elapsedRealtime(),
            nowWallMs = System.currentTimeMillis(),
            bootCount = safeBootCount(),
            autoTimeEnabled = autoTimeEnabled,
        )

        if (tick.isExpired) {
            releaseAllRestrictionsAndClearOwner(tick.updatedSnapshot)
        } else {
            store.write(tick.updatedSnapshot)
            // Keep protections intact while active (in case an OS update reset Chrome policy).
            if (isDeviceOwner()) {
                LOCKED_USER_RESTRICTIONS.forEach { restriction ->
                    try {
                        dpm.addUserRestriction(admin, restriction)
                    } catch (_: Exception) {
                    }
                }
            }
            LockAlarmScheduler.scheduleNextCheck(appContext, tick.remainingMs)
        }
        return tick
    }

    /**
     * Strictly internal expiry teardown invoked ONLY when [LockClockEngine] confirms expiry.
     */
    private fun releaseAllRestrictionsAndClearOwner(finalSnapshot: LockClockSnapshot) {
        LockAlarmScheduler.cancel(appContext)
        if (isDeviceOwner()) {
            LOCKED_USER_RESTRICTIONS.forEach { restriction ->
                try {
                    dpm.clearUserRestriction(admin, restriction)
                } catch (_: Exception) {
                }
            }
            try {
                dpm.setUninstallBlocked(admin, appContext.packageName, false)
            } catch (_: Exception) {
            }
            for (pkg in CHROMIUM_PACKAGES) {
                try {
                    dpm.setApplicationRestrictions(admin, pkg, Bundle())
                } catch (_: Exception) {
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    dpm.setGlobalPrivateDnsModeOpportunistic(admin)
                } catch (_: Exception) {
                }
            }
            try {
                @Suppress("DEPRECATION")
                dpm.clearDeviceOwnerApp(appContext.packageName)
            } catch (_: Exception) {
            }
        }

        store.write(
            finalSnapshot.copy(
                active = false,
                expired = true,
                accumulatedElapsedMs = finalSnapshot.durationMs,
            ),
        )
        postStatusNotification(
            id = NOTIF_LOCK_EXPIRED_ID,
            title = appContext.getString(R.string.notif_lock_expired_title),
            body = appContext.getString(R.string.notif_lock_expired_body),
        )
    }

    private fun postStatusNotification(id: Int, title: String, body: String) {
        val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_LOCK_ID,
                appContext.getString(R.string.channel_lock_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = appContext.getString(R.string.channel_lock_desc)
            }
            nm.createNotificationChannel(channel)
        }
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            appContext,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(appContext, CHANNEL_LOCK_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(id, notif)
        } catch (_: SecurityException) {
            // Notifications permission might be denied; lock state still works normally.
        }
    }

    private fun safeGlobalInt(key: String, default: Int): Int = try {
        Settings.Global.getInt(appContext.contentResolver, key, default)
    } catch (_: Exception) {
        default
    }

    private fun safeGlobalString(key: String): String = try {
        Settings.Global.getString(appContext.contentResolver, key) ?: ""
    } catch (_: Exception) {
        ""
    }

    private fun safeBootCount(): Int = try {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: Exception) {
        -1
    }

    sealed interface LockActivationOutcome {
        data class Success(val snapshot: LockClockSnapshot) : LockActivationOutcome
        data object AlreadyActive : LockActivationOutcome
        data class Failed(val message: String) : LockActivationOutcome
    }

    companion object {
        const val FAMILY_DNS_HOST = "family.cloudflare-dns.com"
        const val CHROME_PACKAGE = "com.android.chrome"
        private const val CHANNEL_LOCK_ID = "steadyguard_lock_status"
        private const val NOTIF_LOCK_STARTED_ID = 7001
        private const val NOTIF_LOCK_EXPIRED_ID = 7002

        val LOCKED_USER_RESTRICTIONS = listOf(
            UserManager.DISALLOW_CONFIG_PRIVATE_DNS,
            UserManager.DISALLOW_CONFIG_VPN,
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_DEBUGGING_FEATURES,
            UserManager.DISALLOW_CONFIG_DATE_TIME,
        )

        val CHROMIUM_PACKAGES = listOf(
            CHROME_PACKAGE,
            "com.chrome.beta",
            "com.chrome.dev",
            "com.microsoft.emmx",
            "com.brave.browser",
            "com.opera.browser",
            "com.vivaldi.browser",
        )
    }
}
