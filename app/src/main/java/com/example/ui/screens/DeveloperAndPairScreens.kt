package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.adb.PairingUiState
import com.example.lock.DeviceChecks
import com.example.ui.SettingsLauncher
import com.example.ui.components.BannerTone
import com.example.ui.components.CalloutBanner
import com.example.ui.components.CalmCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryActionButton
import com.example.ui.components.StatusBadgeRow
import com.example.ui.theme.MonoFontFamily

@Composable
fun DeveloperOptionsScreen(
    checks: DeviceChecks,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    var showBrandTips by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Turn on Developer options",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "We use this briefly to turn on Wireless debugging. SteadyGuard locks and turns it back off automatically once protection starts.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CalmCard {
            Text(
                text = "What to tap inside Settings",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = SettingsLauncher.buildNumberHint(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusBadgeRow(
                label = if (checks.developerOptionsEnabled) "Developer options ON" else "Waiting for Developer options…",
                ready = checks.developerOptionsEnabled,
                detail = if (checks.developerOptionsEnabled) "Detected automatically." else "We'll move on as soon as you switch back.",
            )
        }

        if (checks.developerOptionsEnabled) {
            PrimaryActionButton(
                text = "Continue",
                onClick = onContinue,
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                testTag = "dev_options_continue",
            )
        } else {
            PrimaryActionButton(
                text = "Open About phone",
                onClick = { SettingsLauncher.openAboutPhone(context) },
                icon = Icons.Rounded.Code,
                testTag = "open_about_phone_button",
            )

            SecondaryActionButton(
                text = "Already on? Open Developer options",
                onClick = { SettingsLauncher.openDeveloperOptions(context) },
                icon = Icons.Rounded.WifiFind,
                testTag = "check_dev_options_direct_button",
            )

            TextButton(
                onClick = { showBrandTips = !showBrandTips },
                modifier = Modifier.testTag("toggle_brand_tips_button"),
            ) {
                Text(
                    text = if (showBrandTips) "Hide troubleshooting tips" else "Tapping 7 times does nothing?",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            AnimatedVisibility(visible = showBrandTips) {
                CalmCard {
                    Text(
                        text = "Try these quick fixes",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "• Tap 7 times quickly in a row (slow taps reset the count).\n" +
                            "• On many phones, Build number is hidden one menu deeper (see your brand below).\n" +
                            "• Watch the bottom of the screen for a small message — if it says \"already a developer\", tap the button above.\n" +
                            "• If the phone asks for your screen lock PIN after the 7th tap, enter it to finish.\n" +
                            "• If a Work Profile, school account, or Family Link manages the phone, Developer options may be blocked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SettingsLauncher.allBrandHints.forEach { (brand, path) ->
                        Text(
                            text = "$brand: $path",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WirelessDebuggingScreen(
    checks: DeviceChecks,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "Turn on Wireless debugging",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "In Developer options, scroll down to \"Wireless debugging\" and toggle it ON. Tap \"Allow\" if Android asks to trust this Wi-Fi network.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CalmCard {
            StatusBadgeRow(
                label = if (checks.wirelessDebuggingEnabled) "Wireless debugging ON" else "Waiting for Wireless debugging…",
                ready = checks.wirelessDebuggingEnabled,
                detail = if (checks.wirelessDebuggingEnabled) {
                    "Great! Tap Continue to pair with your 6-digit code."
                } else {
                    "Detected automatically when you return."
                },
            )
        }

        if (checks.wirelessDebuggingEnabled) {
            PrimaryActionButton(
                text = "Continue to pairing",
                onClick = onContinue,
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                testTag = "wireless_debug_continue",
            )
        } else {
            PrimaryActionButton(
                text = "Open Developer options",
                onClick = { SettingsLauncher.openDeveloperOptions(context) },
                icon = Icons.Rounded.WifiFind,
                testTag = "open_dev_options_button",
            )
        }
    }
}

@Composable
fun PairCodeScreen(
    pairingState: PairingUiState,
    manualCode: String,
    manualPort: String,
    onStartPairingService: () -> Unit,
    onManualCodeChange: (String) -> Unit,
    onManualPortChange: (String) -> Unit,
    onSubmitManual: () -> Unit,
    onRetryOwnerOnly: () -> Unit,
    onResetError: () -> Unit,
) {
    val context = LocalContext.current
    var showManual by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onStartPairingService()
        SettingsLauncher.openWirelessDebugging(context)
    }

    val launchPairingStep: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onStartPairingService()
                SettingsLauncher.openWirelessDebugging(context)
            }
        } else {
            onStartPairingService()
            SettingsLauncher.openWirelessDebugging(context)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_wireless_pair),
            contentDescription = "Notification pairing illustration showing 6-digit code entry",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(22.dp)),
        )

        Text(
            text = "Pair using the notification",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "1. Tap the button below.\n2. In Wireless debugging, tap \"Pair device with pairing code\".\n3. Stay on that popup, pull down your notifications, and type the 6 digits into SteadyGuard's notification.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when (pairingState) {
            is PairingUiState.DialogFound -> CalloutBanner(
                title = "Pairing popup detected!",
                body = "Pull down your notification shade and tap \"Enter code\" on the SteadyGuard notification. Don't close the popup.",
                tone = BannerTone.SUCCESS,
            )
            is PairingUiState.Working -> CalloutBanner(
                title = "Activating setup…",
                body = pairingState.statusMessage,
                tone = BannerTone.SUCCESS,
            )
            is PairingUiState.Error -> CalloutBanner(
                title = "Let's try that again",
                body = pairingState.message,
                tone = BannerTone.ERROR,
            )
            is PairingUiState.WaitingForDialog -> CalmCard {
                StatusBadgeRow(
                    label = "Listening for pairing popup…",
                    ready = false,
                    detail = "Notification is ready so you never have to leave the popup dialog.",
                )
            }
            else -> Unit
        }

        PrimaryActionButton(
            text = if (pairingState is PairingUiState.Working) "Pairing…" else "Open Wireless debugging",
            loading = pairingState is PairingUiState.Working,
            onClick = {
                if (pairingState is PairingUiState.Error) onResetError()
                launchPairingStep()
            },
            icon = Icons.Rounded.NotificationsActive,
            testTag = "open_wireless_debugging_pair_button",
        )

        if (pairingState is PairingUiState.Error && pairingState.message.contains("Paired successfully", ignoreCase = true)) {
            SecondaryActionButton(
                text = "Retry Device Owner step",
                onClick = onRetryOwnerOnly,
                icon = Icons.Rounded.Refresh,
                testTag = "retry_device_owner_button",
            )
        }

        TextButton(
            onClick = { showManual = !showManual },
            modifier = Modifier.testTag("toggle_manual_pair_button"),
        ) {
            Text(
                text = if (showManual) "Hide split-screen code entry" else "Using split screen? Enter code here instead",
                style = MaterialTheme.typography.labelLarge,
            )
        }

        AnimatedVisibility(visible = showManual) {
            CalmCard {
                Text(
                    text = "Manual pairing entry",
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = onManualCodeChange,
                    label = { Text("6-digit pairing code") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_pairing_code_input"),
                )
                OutlinedTextField(
                    value = manualPort,
                    onValueChange = onManualPortChange,
                    label = { Text("Pairing port (optional, auto-detected)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_pairing_port_input"),
                )
                PrimaryActionButton(
                    text = "Pair & activate Device Owner",
                    enabled = manualCode.length == 6,
                    loading = pairingState is PairingUiState.Working,
                    onClick = onSubmitManual,
                    testTag = "submit_manual_pair_button",
                )
            }
        }
    }
}
