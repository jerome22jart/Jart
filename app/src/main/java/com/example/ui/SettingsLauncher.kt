package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Opens the exact Android Settings screen for each setup step, falling back cleanly
 * to the closest screen allowed by the device's OEM build.
 */
object SettingsLauncher {

    fun openWifi(context: Context) {
        val candidates = listOf(
            Intent(Settings.Panel.ACTION_WIFI).takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q },
            Intent(Settings.ACTION_WIFI_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        ).filterNotNull()
        launchFirstAvailable(context, candidates)
    }

    fun openAccounts(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_SYNC_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        launchFirstAvailable(context, candidates)
    }

    fun openUsers(context: Context) {
        val candidates = listOf(
            Intent("android.settings.USER_SETTINGS"),
            Intent(Settings.ACTION_SETTINGS),
        )
        launchFirstAvailable(context, candidates)
    }

    fun openAboutPhone(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        launchFirstAvailable(context, candidates)
    }

    fun openDeveloperOptions(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        launchFirstAvailable(context, candidates)
    }

    fun openWirelessDebugging(context: Context) {
        // Android 11+ does not guarantee a public intent directly to Wireless Debugging on all OEMs;
        // try the AOSP action, then fall back straight to Developer Options.
        val candidates = listOf(
            Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS"),
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        launchFirstAvailable(context, candidates)
    }

    fun openNetworkSettings(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        launchFirstAvailable(context, candidates)
    }

    fun copyDnsToClipboard(context: Context, host: String = "family.cloudflare-dns.com"): Boolean {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return false
        cm.setPrimaryClip(ClipData.newPlainText("Private DNS", host))
        return true
    }

    fun buildNumberHint(): String {
        val mfg = Build.MANUFACTURER.lowercase()
        return when {
            mfg.contains("samsung") -> "On Samsung: tap Software information, then tap Build number 7 times quickly."
            mfg.contains("xiaomi") || mfg.contains("redmi") || mfg.contains("poco") ->
                "On Xiaomi/Redmi/POCO: tap MIUI version or OS version (HyperOS) 7 times quickly."
            mfg.contains("oneplus") || mfg.contains("oppo") || mfg.contains("realme") ->
                "On OnePlus/OPPO/Realme: tap Version, then tap Build number 7 times quickly."
            mfg.contains("vivo") || mfg.contains("iqoo") ->
                "On Vivo/iQOO: tap Software information, then tap Build number 7 times quickly."
            mfg.contains("huawei") || mfg.contains("honor") ->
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

    private fun launchFirstAvailable(context: Context, intents: List<Intent>) {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Try next fallback screen.
            }
        }
    }
}
