package com.example.blocker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

data class PrivateDnsStatus(
    val mode: String,
    val configuredHost: String,
    val activeLinkHost: String,
    val isLinkPrivateDnsActive: Boolean,
    val isSetToFamilyDns: Boolean,
    val isActiveAndWorking: Boolean,
) {
    val displayHost: String
        get() = activeLinkHost.ifBlank { configuredHost }
}

/**
 * Checks Android Private DNS locally and warns the user if it changes away from
 * `family.cloudflare-dns.com`. No network requests are made.
 */
object PrivateDnsMonitor {

    const val FAMILY_DNS_HOST = "family.cloudflare-dns.com"
    private const val CHANNEL_ID = "steadyguard_dns_warning"
    private const val NOTIFICATION_ID = 8201
    private const val WARN_COOLDOWN_MS = 60_000L

    fun readStatus(context: Context): PrivateDnsStatus {
        val appContext = context.applicationContext
        val mode = try {
            Settings.Global.getString(appContext.contentResolver, "private_dns_mode") ?: ""
        } catch (_: Exception) {
            ""
        }
        val configuredHost = try {
            Settings.Global.getString(appContext.contentResolver, "private_dns_specifier") ?: ""
        } catch (_: Exception) {
            ""
        }

        val cm = appContext.getSystemService(ConnectivityManager::class.java)
        val linkProps = cm?.activeNetwork?.let { cm.getLinkProperties(it) }
        val linkActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && linkProps != null) {
            linkProps.isPrivateDnsActive
        } else {
            false
        }
        val linkHost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && linkProps != null) {
            linkProps.privateDnsServerName ?: ""
        } else {
            ""
        }

        val matchesHost = configuredHost.equals(FAMILY_DNS_HOST, ignoreCase = true) ||
            linkHost.equals(FAMILY_DNS_HOST, ignoreCase = true)
        val modeHostname = mode.equals("hostname", ignoreCase = true)
        val setOk = (modeHostname && configuredHost.equals(FAMILY_DNS_HOST, ignoreCase = true)) ||
            (linkActive && linkHost.equals(FAMILY_DNS_HOST, ignoreCase = true))

        return PrivateDnsStatus(
            mode = mode,
            configuredHost = configuredHost,
            activeLinkHost = linkHost,
            isLinkPrivateDnsActive = linkActive,
            isSetToFamilyDns = setOk,
            isActiveAndWorking = setOk && (linkActive || matchesHost),
        )
    }

    /**
     * Checks status and posts a local warning notification if Private DNS changed away from
     * `family.cloudflare-dns.com` while blocking (Test Mode or Permanent Mode) is active.
     */
    fun checkAndWarnIfChanged(context: Context): PrivateDnsStatus {
        val status = readStatus(context)
        val store = ProtectionStore(context)

        if (status.isSetToFamilyDns) {
            store.markDnsSeenOk()
            cancelWarning(context)
            return status
        }

        // Warn whenever permanent blocking is ON, or if the user had set Family DNS and it changed.
        val shouldWarn = store.isPermanentlyActivated || (store.isTestModeEnabled && store.hasSeenDnsOk)
        if (!shouldWarn) return status

        val now = System.currentTimeMillis()
        if (now - store.lastDnsWarningTimeMs < WARN_COOLDOWN_MS) {
            return status
        }
        store.recordDnsWarningSent(now)

        val message = if (status.configuredHost.isBlank() || status.mode != "hostname") {
            context.getString(R.string.notif_dns_off_body)
        } else {
            context.getString(R.string.notif_dns_changed_body)
        }
        postWarningNotification(context, message)
        return status
    }

    fun cancelWarning(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.cancel(NOTIFICATION_ID)
    }

    private fun postWarningNotification(context: Context, body: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_dns_warning_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.channel_dns_warning_desc)
            }
            nm.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notif_dns_changed_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        try {
            nm.notify(NOTIFICATION_ID, notif)
        } catch (_: SecurityException) {
            // Notification permission may be declined; in-app warning banner still shows.
        }
    }
}
