package com.example

import com.example.blocker.AdultContentBlocker
import com.example.blocker.SettingsGuardLogic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SteadyGuardUnitTest {

    @Test
    fun adultBlocker_blocksKnownDomainsSubdomainsAndSafeTestHost() {
        assertTrue(AdultContentBlocker.shouldBlockAddressBarText("pornhub.com"))
        assertTrue(AdultContentBlocker.shouldBlockAddressBarText("https://www.es.pornhub.com/video"))
        assertTrue(AdultContentBlocker.shouldBlockAddressBarText("https://m.xvideos.com/"))
        assertTrue(AdultContentBlocker.shouldBlockAddressBarText("https://example.xxx/page"))
        assertTrue(AdultContentBlocker.shouldBlockAddressBarText(AdultContentBlocker.SAFE_TEST_DOMAIN))
    }

    @Test
    fun adultBlocker_blocksExplicitSearchQueries() {
        assertTrue(
            AdultContentBlocker.shouldBlockAddressBarText(
                "https://www.google.com/search?q=free+porn+videos",
            ),
        )
        assertTrue(
            AdultContentBlocker.shouldBlockAddressBarText(
                "https://duckduckgo.com/?q=xvideos+hd",
            ),
        )
    }

    @Test
    fun adultBlocker_doesNotBlockNormalSitesOrSettings() {
        assertFalse(AdultContentBlocker.shouldBlockAddressBarText("https://www.bbc.com/news"))
        assertFalse(AdultContentBlocker.shouldBlockAddressBarText("https://en.wikipedia.org/wiki/Essex"))
        assertFalse(AdultContentBlocker.shouldBlockAddressBarText("https://example.com/analysis/class"))
        assertFalse(AdultContentBlocker.shouldBlockAddressBarText("family.cloudflare-dns.com"))
        assertFalse(AdultContentBlocker.shouldBlockAddressBarText("https://steadyguard.local/help"))
        assertFalse(AdultContentBlocker.shouldBlockAddressBarText("chrome://settings"))
        assertFalse(AdultContentBlocker.shouldBlockAddressBarText(""))
    }

    @Test
    fun settingsGuard_doesNothingBeforePermanentActivation() {
        assertFalse(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = false,
                packageName = "com.android.settings",
                visibleTexts = listOf("App info", "SteadyGuard", "Uninstall", "Force stop"),
            ),
        )
    }

    @Test
    fun settingsGuard_leavesSteadyGuardDisableAndUninstallScreensAfterActivation() {
        assertTrue(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = true,
                packageName = "com.android.settings",
                visibleTexts = listOf("App info", "SteadyGuard", "Uninstall", "Force stop"),
            ),
        )
        assertTrue(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = true,
                packageName = "com.samsung.android.settings",
                visibleTexts = listOf("SteadyGuard Blocker", "Use SteadyGuard Blocker", "Turn off"),
            ),
        )
        assertTrue(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = true,
                packageName = "com.samsung.android.packageinstaller",
                visibleTexts = listOf("SteadyGuard", "Do you want to uninstall this app?"),
            ),
        )
    }

    @Test
    fun settingsGuard_neverBlocksOtherAppsCallsUpdatesPrivateDnsOrFactoryReset() {
        // Other app info
        assertFalse(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = true,
                packageName = "com.android.settings",
                visibleTexts = listOf("App info", "Calculator", "Uninstall", "Force stop"),
            ),
        )
        // Factory reset
        assertFalse(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = true,
                packageName = "com.android.settings",
                visibleTexts = listOf("Factory data reset", "Erase all data", "SteadyGuard"),
            ),
        )
        // Software update
        assertFalse(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = true,
                packageName = "com.android.settings",
                visibleTexts = listOf("Software update", "Download and install"),
            ),
        )
        // Private DNS settings (must stay open so user can restore family.cloudflare-dns.com)
        assertFalse(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = true,
                packageName = "com.android.settings",
                visibleTexts = listOf("Private DNS", "Private DNS provider hostname", "Save"),
            ),
        )
        // Emergency & calls
        assertFalse(
            SettingsGuardLogic.shouldLeaveScreen(
                isPermanentlyActivated = true,
                packageName = "com.samsung.android.dialer",
                visibleTexts = listOf("Emergency call", "SteadyGuard"),
            ),
        )
    }
}
