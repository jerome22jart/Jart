package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.blocker.AdultContentBlocker
import com.example.blocker.PrivateDnsStatus
import com.example.ui.BlockedActivity
import com.example.ui.SettingsLauncher
import com.example.ui.components.BannerTone
import com.example.ui.components.BasicDnsChip
import com.example.ui.components.CalloutBanner
import com.example.ui.components.CalmCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryActionButton
import com.example.ui.components.StatusBadgeRow
import com.example.ui.theme.MonoFontFamily

@Composable
fun WelcomeScreen(
    dnsCopied: Boolean,
    onCopyDns: () -> Unit,
    onStartSetup: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_calm_shield),
            contentDescription = "Calm shield illustration representing steady phone protection",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp)),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Block adult sites on your Samsung phone.",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "No Developer Mode, no ADB, no Device Owner, and no computer needed. Built for Samsung phones running Android 16.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        CalmCard {
            Text(
                text = "Plain truth before you begin",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatusBadgeRow(
                label = "All data stays on this phone",
                ready = true,
                detail = "No internet permission, accounts, tracking, or browsing history saved.",
            )
            StatusBadgeRow(
                label = "No timer or off button after activation",
                ready = true,
                detail = "Try Test Mode first (you can switch it off freely). Once activated, blocking stays on.",
            )
            StatusBadgeRow(
                label = "Essentials stay open",
                ready = true,
                detail = "Calls, emergency calls, updates, and factory reset are never blocked.",
            )
        }

        CalloutBanner(
            title = "Honest note: this can be bypassed",
            body = "Because this app does not use Device Owner or ADB, a determined adult can still find ways around it (for example via Safe Mode, other apps, or factory reset). It adds calm friction to help break automatic habits.",
            tone = BannerTone.CAUTION,
        )

        PrimaryActionButton(
            text = "Start setup",
            onClick = onStartSetup,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "start_setup_button",
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Quick Private DNS copy:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BasicDnsChip(copied = dnsCopied, onCopy = onCopyDns)
        }
    }
}

@Composable
fun RestrictedSettingsStepScreen(
    openedOnce: Boolean,
    accessibilityAlreadyEnabled: Boolean,
    onOpened: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "Allow restricted settings",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Android 16 hides the Accessibility switch for apps installed directly from an APK until you allow restricted settings once.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CalmCard {
            Text(
                text = "What to tap on Samsung (Android 16)",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "1. Tap the button below to open SteadyGuard's App Info page.\n" +
                    "2. Tap the 3 dots (⋮) in the top-right corner.\n" +
                    "3. Tap \"Allow restricted settings\".\n" +
                    "4. Confirm your PIN, pattern, or fingerprint, then come back here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (accessibilityAlreadyEnabled) {
            CalloutBanner(
                title = "Already allowed!",
                body = "Accessibility is already turned on for SteadyGuard.",
                tone = BannerTone.SUCCESS,
            )
        }

        PrimaryActionButton(
            text = "Open App Info (Allow restricted settings)",
            onClick = {
                onOpened()
                SettingsLauncher.openAppInfoForRestrictedSettings(context)
            },
            icon = Icons.Rounded.AdminPanelSettings,
            testTag = "open_restricted_settings_button",
        )

        SecondaryActionButton(
            text = if (openedOnce || accessibilityAlreadyEnabled) "Done — next step" else "Skip if already allowed",
            onClick = onContinue,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "restricted_settings_continue_button",
        )

        Text(
            text = "Don't see the 3 dots? That usually means Android already allowed restricted settings (or you can move straight to the Accessibility step).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AccessibilityStepScreen(
    accessibilityEnabled: Boolean,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "Turn on Accessibility",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "SteadyGuard uses Android's Accessibility Service to close adult sites in common browsers and — only after you confirm activation — leave Settings screens that try to turn it off or uninstall it.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CalmCard {
            Text(
                text = "What to tap on Samsung (Android 16)",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "1. Tap the button below.\n" +
                    "2. Tap \"Installed apps\".\n" +
                    "3. Tap \"SteadyGuard Blocker\".\n" +
                    "4. Switch it ON and tap Allow.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusBadgeRow(
                label = if (accessibilityEnabled) "SteadyGuard Blocker is ON" else "Waiting for Accessibility…",
                ready = accessibilityEnabled,
                detail = if (accessibilityEnabled) "Detected automatically." else "We'll move forward automatically as soon as you switch back.",
            )
        }

        if (accessibilityEnabled) {
            PrimaryActionButton(
                text = "Continue",
                onClick = onContinue,
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                testTag = "accessibility_continue_button",
            )
        } else {
            PrimaryActionButton(
                text = "Open Accessibility settings",
                onClick = { SettingsLauncher.openAccessibilitySettings(context) },
                icon = Icons.Rounded.AccessibilityNew,
                testTag = "open_accessibility_button",
            )
            SecondaryActionButton(
                text = "Continue later",
                onClick = onContinue,
                testTag = "accessibility_skip_button",
            )
        }
    }
}

@Composable
fun PrivateDnsStepScreen(
    dnsStatus: PrivateDnsStatus,
    dnsCopied: Boolean,
    onCopyDns: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        SettingsLauncher.openPrivateDnsSettings(context)
    }

    val openDnsWithNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                SettingsLauncher.openPrivateDnsSettings(context)
            }
        } else {
            SettingsLauncher.openPrivateDnsSettings(context)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Set Private DNS",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Private DNS adds a second layer of filtering across apps and browsers. SteadyGuard will warn you if Private DNS ever changes away from this address.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        BasicDnsChip(copied = dnsCopied, onCopy = onCopyDns)

        CalmCard {
            Text(
                text = "What to tap on Samsung (Android 16)",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "1. Tap the button below.\n" +
                    "2. Go to Connections → More connection settings → Private DNS.\n" +
                    "3. Pick \"Private DNS provider hostname\".\n" +
                    "4. Paste family.cloudflare-dns.com and tap Save.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusBadgeRow(
                label = if (dnsStatus.isSetToFamilyDns) "Private DNS matches!" else "Not set yet",
                ready = dnsStatus.isSetToFamilyDns,
                detail = if (dnsStatus.isSetToFamilyDns) {
                    "Active host: ${dnsStatus.displayHost.ifBlank { "family.cloudflare-dns.com" }}"
                } else {
                    "Current mode: ${dnsStatus.mode.ifBlank { "automatic / unknown" }}"
                },
            )
        }

        if (dnsStatus.isSetToFamilyDns) {
            CalloutBanner(
                title = "Family DNS is active",
                body = "If Private DNS ever changes later, SteadyGuard will notify you right away.",
                tone = BannerTone.SUCCESS,
            )
        } else if (dnsStatus.configuredHost.isNotBlank() && dnsStatus.configuredHost != "family.cloudflare-dns.com") {
            CalloutBanner(
                title = "Warning: different Private DNS detected",
                body = "Currently set to ${dnsStatus.configuredHost}. Change it to family.cloudflare-dns.com for adult-site filtering.",
                tone = BannerTone.CAUTION,
            )
        }

        PrimaryActionButton(
            text = "Open Private DNS settings",
            onClick = openDnsWithNotifPermission,
            icon = Icons.Rounded.Dns,
            testTag = "open_private_dns_button",
        )

        SecondaryActionButton(
            text = if (dnsStatus.isSetToFamilyDns) "Continue to Test Mode" else "Continue anyway",
            onClick = onContinue,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "private_dns_continue_button",
        )
    }
}

@Composable
fun TestModeScreen(
    testModeEnabled: Boolean,
    accessibilityEnabled: Boolean,
    dnsStatus: PrivateDnsStatus,
    onToggleTestMode: (Boolean) -> Unit,
    onOpenAccessibility: () -> Unit,
    onContinueToConfirm: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Try Test Mode first",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Test blocking freely before activating permanent mode. You can switch Test Mode off anytime, and SteadyGuard will NOT leave Settings screens yet.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!accessibilityEnabled) {
            CalloutBanner(
                title = "Accessibility is still OFF",
                body = "Turn on SteadyGuard Blocker in Accessibility settings so browser blocking can work.",
                tone = BannerTone.ERROR,
            )
            SecondaryActionButton(
                text = "Open Accessibility settings",
                onClick = onOpenAccessibility,
                icon = Icons.Rounded.AccessibilityNew,
                testTag = "test_mode_fix_accessibility_button",
            )
        }

        if (!dnsStatus.isSetToFamilyDns) {
            CalloutBanner(
                title = "Private DNS isn't set to Family DNS",
                body = "Set Private DNS to family.cloudflare-dns.com for stronger filtering across apps.",
                tone = BannerTone.CAUTION,
            )
        }

        CalmCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Test Mode blocking",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = if (testModeEnabled) {
                            "ON — blocks adult sites in browsers. Settings stay unlocked."
                        } else {
                            "OFF — turn ON to test browser blocking safely."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = testModeEnabled,
                    onCheckedChange = onToggleTestMode,
                    modifier = Modifier.testTag("test_mode_switch"),
                )
            }
        }

        CalmCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(
                text = "How to test without seeing anything explicit",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Switch Test Mode ON above, then open Chrome or Samsung Internet and type this safe fake address:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = AdultContentBlocker.SAFE_TEST_DOMAIN,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        SecondaryActionButton(
            text = "Preview block screen",
            onClick = {
                context.startActivity(
                    Intent(context, BlockedActivity::class.java).apply {
                        putExtra(BlockedActivity.EXTRA_IS_PREVIEW, true)
                    },
                )
            },
            icon = Icons.Rounded.Visibility,
            testTag = "preview_block_screen_button",
        )

        PrimaryActionButton(
            text = "Ready to activate permanently",
            onClick = onContinueToConfirm,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "go_to_confirm_button",
        )
    }
}

@Composable
fun ConfirmActivateScreen(
    accessibilityEnabled: Boolean,
    dnsStatus: PrivateDnsStatus,
    confirmNoOff: Boolean,
    confirmCanBypass: Boolean,
    onConfirmNoOffChange: (Boolean) -> Unit,
    onConfirmCanBypassChange: (Boolean) -> Unit,
    onActivate: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Read carefully before activating",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        CalloutBanner(
            title = "No timer, no end date, no off button",
            body = "Once you tap Activate below, blocking stays ON permanently with no off button or password. SteadyGuard will also automatically leave Settings screens that try to disable or uninstall it.",
            tone = BannerTone.ERROR,
        )

        CalloutBanner(
            title = "This can be bypassed",
            body = "Without Developer Mode, ADB, or Device Owner, SteadyGuard is not unbreakable. Someone determined could still get around it using Safe Mode, another app, uninstalling quickly, or factory resetting the phone. It is designed to help break habits with friction.",
            tone = BannerTone.CAUTION,
        )

        CalmCard {
            Text(
                text = "Current setup check",
                style = MaterialTheme.typography.titleMedium,
            )
            StatusBadgeRow(
                label = "Accessibility Service",
                ready = accessibilityEnabled,
                detail = if (accessibilityEnabled) "ON — ready to block and guard Settings." else "OFF — turn on SteadyGuard Blocker first.",
            )
            StatusBadgeRow(
                label = "Private DNS",
                ready = dnsStatus.isSetToFamilyDns,
                detail = if (dnsStatus.isSetToFamilyDns) {
                    "Set to family.cloudflare-dns.com."
                } else {
                    "Not set to family.cloudflare-dns.com yet (you'll get a warning)."
                },
            )
            StatusBadgeRow(
                label = "Never blocked",
                ready = true,
                detail = "Calls, emergency calls, updates, Private DNS settings, and factory reset stay open.",
            )
            StatusBadgeRow(
                label = "All data stays on this phone",
                ready = true,
                detail = "Zero internet permission, zero accounts, zero tracking.",
            )
        }

        Surface(
            onClick = { onConfirmNoOffChange(!confirmNoOff) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("confirm_no_off_checkbox"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = confirmNoOff,
                    onCheckedChange = onConfirmNoOffChange,
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "I understand blocking stays ON with no timer, end date, or off button, and will leave Settings screens that try to disable or uninstall it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Surface(
            onClick = { onConfirmCanBypassChange(!confirmCanBypass) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("confirm_bypass_checkbox"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = confirmCanBypass,
                    onCheckedChange = onConfirmCanBypassChange,
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "I understand this can be bypassed and that all data stays strictly on my phone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        PrimaryActionButton(
            text = "Activate permanently",
            enabled = confirmNoOff && confirmCanBypass && accessibilityEnabled,
            onClick = onActivate,
            icon = Icons.Rounded.Lock,
            testTag = "activate_permanent_button",
        )
    }
}
