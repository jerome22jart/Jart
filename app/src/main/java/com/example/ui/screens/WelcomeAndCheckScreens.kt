package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.GroupRemove
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.adb.PairingUiState
import com.example.lock.DeviceChecks
import com.example.ui.SettingsLauncher
import com.example.ui.components.BannerTone
import com.example.ui.components.BasicDnsChip
import com.example.ui.components.CalloutBanner
import com.example.ui.components.CalmCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryActionButton
import com.example.ui.components.StatusBadgeRow

@Composable
fun LegacyWelcomeScreen(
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
                text = "Block adult sites on your own phone.",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "SteadyGuard uses Android's built-in family filter and locks changes until your chosen timer ends. No computer, cable, account, or server required.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        CalmCard {
            Text(
                text = "Plain truth before you start",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatusBadgeRow(
                label = "Completely offline",
                ready = true,
                detail = "No accounts, tracking, updates, passwords, or remote control.",
            )
            StatusBadgeRow(
                label = "Cannot be shortened early",
                ready = true,
                detail = "No off button exists once you confirm. Try the 10-minute test first.",
            )
            StatusBadgeRow(
                label = "Essentials stay safe",
                ready = true,
                detail = "Calls, emergency calls, system updates, and factory reset are never blocked.",
            )
        }

        PrimaryActionButton(
            text = "Start guided setup",
            onClick = onStartSetup,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "start_setup_button",
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Want the simple, unlockable option first?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BasicDnsChip(copied = dnsCopied, onCopy = onCopyDns)
        }
    }
}

@Composable
fun CheckPhoneScreen(
    checks: DeviceChecks,
    dnsCopied: Boolean,
    onCopyDns: () -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "Check your phone",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "SteadyGuard needs Android 11 or newer so it can set itself up directly on your phone without a computer.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CalmCard {
            StatusBadgeRow(
                label = if (checks.android11OrNewer) "Android 11+ supported" else "Older Android version",
                ready = checks.android11OrNewer,
                detail = "This phone runs Android API ${checks.sdkInt}.",
            )
            StatusBadgeRow(
                label = "Wi-Fi ready",
                ready = checks.wifiConnected,
                detail = if (checks.wifiConnected) "Connected to Wi-Fi." else "Needed briefly during setup.",
            )
            StatusBadgeRow(
                label = "Device Owner status",
                ready = checks.isDeviceOwner,
                detail = if (checks.isDeviceOwner) {
                    "Already activated — ready to choose lock length."
                } else {
                    "Will be enabled automatically using a 6-digit code."
                },
            )
        }

        if (!checks.android11OrNewer) {
            CalloutBanner(
                title = "Use the basic Private DNS method instead",
                body = "This phone is older than Android 11, so built-in Wireless Debugging setup isn't available. You can still paste family.cloudflare-dns.com into Settings → Private DNS.",
                tone = BannerTone.CAUTION,
            )
            BasicDnsChip(copied = dnsCopied, onCopy = onCopyDns)
        } else {
            PrimaryActionButton(
                text = if (checks.isDeviceOwner) "Choose lock length" else "Looks good — continue",
                onClick = onContinue,
                icon = Icons.Rounded.Shield,
                testTag = "check_phone_continue",
            )
        }
    }
}

@Composable
fun WifiStepScreen(
    checks: DeviceChecks,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "Connect to Wi-Fi",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Android only allows Wireless Debugging while connected to any Wi-Fi network. Once the lock starts, SteadyGuard works completely offline.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (checks.wifiConnected) {
            CalloutBanner(
                title = "Wi-Fi is connected",
                body = "Come back to SteadyGuard and tap Continue to move to the next step.",
                tone = BannerTone.SUCCESS,
            )
            PrimaryActionButton(
                text = "Continue",
                onClick = onContinue,
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                testTag = "wifi_continue_button",
            )
        } else {
            CalmCard {
                StatusBadgeRow(
                    label = "Waiting for Wi-Fi…",
                    ready = false,
                    detail = "We'll detect your connection automatically as soon as you return.",
                )
            }
            PrimaryActionButton(
                text = "Open Wi-Fi settings",
                onClick = { SettingsLauncher.openWifi(context) },
                icon = Icons.Rounded.Wifi,
                testTag = "open_wifi_button",
            )
        }
    }
}

@Composable
fun AccountsStepScreen(
    checks: DeviceChecks,
    pairingState: PairingUiState,
    acknowledged: Boolean,
    onAcknowledgeChanged: (Boolean) -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    val adbBlockers = pairingState as? PairingUiState.BlockedByAccountsOrUsers

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Temporarily remove accounts",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        CalloutBanner(
            title = "Read this warning first — data loss risk",
            body = "Android only allows one Device Owner when no Google accounts, extra users, or Work Profiles exist.\n\n" +
                "• Removing a Google account signs you out temporarily — make sure your photos, contacts, and backups are synced first.\n" +
                "• Deleting an extra user or Work Profile permanently erases data stored inside that profile.",
            tone = BannerTone.CAUTION,
        )

        if (adbBlockers != null) {
            CalloutBanner(
                title = "Still found on this phone",
                body = buildString {
                    append(adbBlockers.explanation)
                    if (adbBlockers.extraUsers.isNotEmpty()) {
                        append("\n\nExtra users/profiles: ")
                        append(adbBlockers.extraUsers.joinToString(", "))
                    }
                    if (adbBlockers.accounts.isNotEmpty()) {
                        append("\n\nAccounts: ")
                        append(adbBlockers.accounts.joinToString(", "))
                    }
                },
                tone = BannerTone.ERROR,
            )
        } else if (checks.hasManagedProfile || checks.visibleAccountCount > 0) {
            CalmCard {
                if (checks.hasManagedProfile) {
                    StatusBadgeRow(
                        label = "Work profile or extra user detected",
                        ready = false,
                        detail = "Remove it before activation (data inside it will be erased).",
                    )
                }
                if (checks.visibleAccountCount > 0) {
                    StatusBadgeRow(
                        label = "${checks.visibleAccountCount} account(s) still visible",
                        ready = false,
                        detail = "Sign out all accounts temporarily. You'll add them right back after activation.",
                    )
                }
            }
        }

        PrimaryActionButton(
            text = "Open Accounts settings",
            onClick = { SettingsLauncher.openAccounts(context) },
            icon = Icons.Rounded.ManageAccounts,
            testTag = "open_accounts_button",
        )

        SecondaryActionButton(
            text = "Open Users / Profiles settings",
            onClick = { SettingsLauncher.openUsers(context) },
            icon = Icons.Rounded.GroupRemove,
            testTag = "open_users_button",
        )

        Surface(
            onClick = { onAcknowledgeChanged(!acknowledged) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("accounts_ack_checkbox"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = acknowledged,
                    onCheckedChange = onAcknowledgeChanged,
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "I backed up what I need and removed my accounts & extra profiles.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        PrimaryActionButton(
            text = "I'm done — continue",
            enabled = acknowledged,
            onClick = onContinue,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "accounts_continue_button",
        )

        Text(
            text = "Tip: SteadyGuard will check exact account & user status right before activating and remind you to sign back in immediately afterward.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
