package com.example.blocker

import java.util.Locale

/**
 * Pure-Kotlin decision rules for leaving Settings screens that would turn off or uninstall
 * SteadyGuard AFTER permanent activation.
 *
 * Explicit safety guarantees:
 * - NEVER blocks calls or emergency calls
 * - NEVER blocks Android / Samsung software updates
 * - NEVER blocks Factory data reset
 * - NEVER blocks Private DNS settings (so the user can always restore family.cloudflare-dns.com)
 */
object SettingsGuardLogic {

    val MONITORED_PACKAGES: Set<String> = setOf(
        "com.android.settings",
        "com.samsung.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.samsung.android.lool", // Samsung Device Care
        "com.android.vending",      // Play Store app info / uninstall
    )

    val NEVER_BLOCK_PACKAGES: Set<String> = setOf(
        "com.android.phone",
        "com.android.dialer",
        "com.samsung.android.dialer",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.samsung.android.emergency",
        "com.wssyncmldm",              // Samsung Software Update
        "com.sec.android.soagent",     // Samsung Software Update agent
        "com.google.android.configupdater",
    )

    private val APP_LABELS = listOf(
        "steadyguard blocker",
        "steadyguard",
        "com.aistudio.steadyguard.kvnqmr",
    )

    private val NEVER_BLOCK_SCREEN_MARKERS = listOf(
        "factory data reset",
        "erase all data",
        "reset all settings",
        "software update",
        "system update",
        "security update",
        "download and install",
        "emergency call",
        "emergency sos",
        "private dns",
        "private dns provider hostname",
    )

    private val DISABLE_OR_UNINSTALL_MARKERS = listOf(
        "uninstall",
        "force stop",
        "app info",
        "disable",
        "clear storage",
        "clear data",
        "delete app",
        "turn off",
        "use steadyguard blocker",
        "stop steadyguard",
        "put app to sleep",
        "deep sleeping",
        "remove app",
    )

    /**
     * Returns true ONLY when permanent activation is ON and the current screen would allow
     * disabling, force-stopping, or uninstalling SteadyGuard.
     */
    fun shouldLeaveScreen(
        isPermanentlyActivated: Boolean,
        packageName: String?,
        visibleTexts: List<String>,
    ): Boolean {
        if (!isPermanentlyActivated) return false
        if (packageName.isNullOrBlank()) return false
        if (packageName in NEVER_BLOCK_PACKAGES) return false
        if (packageName !in MONITORED_PACKAGES) return false

        val joined = visibleTexts
            .filter { it.isNotBlank() }
            .joinToString("\n") { it.lowercase(Locale.US) }

        if (joined.isBlank()) return false

        // Safety first: never block Private DNS fixing, updates, emergency calls, or factory reset.
        if (NEVER_BLOCK_SCREEN_MARKERS.any { joined.contains(it) }) {
            return false
        }

        // Must be specifically targeting SteadyGuard — normal app settings & general Settings stay open.
        val mentionsSteadyGuard = APP_LABELS.any { joined.contains(it) }
        if (!mentionsSteadyGuard) return false

        return DISABLE_OR_UNINSTALL_MARKERS.any { joined.contains(it) }
    }
}
