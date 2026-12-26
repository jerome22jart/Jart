package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.blocker.PrivateDnsMonitor

/**
 * Opens exact Android 16 / Samsung One UI Settings screens with safe fallbacks.
 * One dedicated helper per guided step.
 */
object SettingsLauncher {

    /**
     * Opens SteadyGuard's own App Info screen so the user can tap
     * "⋮ (top-right) → Allow restricted settings" on Samsung Android 16.
     */
    fun openAppInfoForRestrictedSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchFirstAvailable(context, listOf(intent, Intent(Settings.ACTION_SETTINGS)))
    }

    /**
     * Opens Android Accessibility settings so the user can turn on "SteadyGuard Blocker".
     */
    fun openAccessibilitySettings(context: Context) {
        launchFirstAvailable(
            context,
            listOf(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    /**
     * Opens Connections / Network settings so the user can set Private DNS to
     * family.cloudflare-dns.com (on Samsung: Connections → More connection settings → Private DNS).
     */
    fun openPrivateDnsSettings(context: Context) {
        val samsungConnections = Intent().apply {
            component = ComponentName(
                "com.android.settings",
                "com.android.settings.Settings\$ConnectionsSettingsActivity",
            )
        }
        val samsungMoreConn = Intent().apply {
            component = ComponentName(
                "com.android.settings",
                "com.android.settings.Settings\$MoreConnectionSettingsActivity",
            )
        }
        launchFirstAvailable(
            context,
            listOf(
                samsungMoreConn,
                samsungConnections,
                Intent(Settings.ACTION_WIRELESS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openWifi(context: Context) {
        launchFirstAvailable(
            context,
            listOfNotNull(
                Intent(Settings.Panel.ACTION_WIFI).takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q },
                Intent(Settings.ACTION_WIFI_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openAccounts(context: Context) {
        launchFirstAvailable(
            context,
            listOf(Intent(Settings.ACTION_SYNC_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
        )
    }

    fun openUsers(context: Context) {
        launchFirstAvailable(
            context,
            listOf(Intent("android.settings.USER_SETTINGS"), Intent(Settings.ACTION_SETTINGS)),
        )
    }

    fun openAboutPhone(context: Context) {
        launchFirstAvailable(
            context,
            listOf(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
        )
    }

    fun openDeveloperOptions(context: Context) {
        launchFirstAvailable(
            context,
            listOf(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openWirelessDebugging(context: Context) {
        launchFirstAvailable(
            context,
            listOf(
                Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS"),
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun buildNumberHint(): String {
        val manufacturer = Build.MANUFACTURER.lowercase()
        return when {
            manufacturer.contains("samsung") ->
                "On Samsung: tap Software information, then tap Build number 7 times quickly."
            manufacturer.contains("xiaomi") || manufacturer.contains("redmi") || manufacturer.contains("poco") ->
                "On Xiaomi/Redmi/POCO: tap MIUI version or OS version (HyperOS) 7 times quickly."
            manufacturer.contains("oneplus") || manufacturer.contains("oppo") || manufacturer.contains("realme") ->
                "On OnePlus/OPPO/Realme: tap Version, then tap Build number 7 times quickly."
            manufacturer.contains("vivo") || manufacturer.contains("iqoo") ->
                "On Vivo/iQOO: tap Software information, then tap Build number 7 times quickly."
            manufacturer.contains("huawei") || manufacturer.contains("honor") ->
                "On Huawei/Honor: tap Build number (or MagicOS/EMUI version) 7 times quickly."
            else -> "Scroll to the bottom and tap Build number 7 times quickly until you see \"You are now a developer\"."
        }
    }

    val allBrandHints: List<Pair<String, String>> = listOf(
        "Samsung" to "About phone → Software information → tap Build number 7 times",
        "Xiaomi / Redmi / POCO" to "About phone → tap MIUI version or OS version (HyperOS) 7 times",
        "OnePlus / OPPO / Realme" to "About device → Version → tap Build number 7 times",
        "Vivo / iQOO" to "About phone → Software information → tap Build number 7 times",
        "Huawei / Honor" to "About phone → tap Build number (or MagicOS version) 7 times",
        "Google Pixel / Motorola" to "About phone → scroll to bottom → tap Build number 7 times",
    )

    fun copyDnsToClipboard(context: Context, host: String = PrivateDnsMonitor.FAMILY_DNS_HOST): Boolean {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return false
        cm.setPrimaryClip(ClipData.newPlainText("Private DNS", host))
        return true
    }

    private fun launchFirstAvailable(context: Context, intents: List<Intent>) {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Fall back to next closest Settings screen.
            }
        }
    }
}
