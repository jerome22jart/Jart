package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lock.LockDuration
import com.example.lock.PrivateDnsResult
import com.example.ui.components.BannerTone
import com.example.ui.components.CalloutBanner
import com.example.ui.components.CalmCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryActionButton
import com.example.ui.components.StatusBadgeRow
import com.example.ui.theme.LocalSemanticColors

@Composable
fun ChooseLengthScreen(
    dnsResult: PrivateDnsResult?,
    selectedDuration: LockDuration,
    onRetryDns: () -> Unit,
    onSelectDuration: (LockDuration) -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Choose lock length",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Nothing is locked yet. Start with the 10-minute test first so you know how everything feels before choosing 30 or 90 days.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when {
            dnsResult == null -> CalmCard {
                StatusBadgeRow(
                    label = "Testing family.cloudflare-dns.com…",
                    ready = false,
                    detail = "Making sure your network supports encrypted Private DNS before locking.",
                )
            }
            dnsResult.success -> CalloutBanner(
                title = "Family DNS check passed",
                body = dnsResult.userMessage,
                tone = BannerTone.SUCCESS,
            )
            else -> {
                CalloutBanner(
                    title = "Private DNS test failed",
                    body = dnsResult.userMessage,
                    tone = BannerTone.ERROR,
                )
                SecondaryActionButton(
                    text = "Retry Private DNS test",
                    onClick = onRetryDns,
                    icon = Icons.Rounded.Refresh,
                    testTag = "retry_dns_button",
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LockDuration.entries.forEach { option ->
                val selected = option == selectedDuration
                val semantic = LocalSemanticColors.current
                Surface(
                    onClick = { onSelectDuration(option) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duration_${option.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                )
                                if (option.isTest) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = semantic.cautionContainer,
                                    ) {
                                        Text(
                                            text = "Recommended first",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = semantic.onCautionContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }

        PrimaryActionButton(
            text = "Review final confirmation",
            enabled = dnsResult?.success != false,
            onClick = onContinue,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "duration_continue_button",
        )
    }
}

@Composable
fun ConfirmLockScreen(
    duration: LockDuration,
    acknowledged: Boolean,
    activating: Boolean,
    activationError: String?,
    onAcknowledgeChanged: (Boolean) -> Unit,
    onActivate: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Final confirmation",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Once you tap Activate Lock, SteadyGuard will stay locked for ${duration.shortLabel} with no off button, password, or early unlock.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CalmCard {
            Text(
                text = "Will be locked for ${duration.shortLabel}",
                style = MaterialTheme.typography.titleMedium,
            )
            StatusBadgeRow("Private DNS", true, "Set to family.cloudflare-dns.com and locked.")
            StatusBadgeRow("Chrome Secure DNS", true, "Turned off so Chrome follows the family filter.")
            StatusBadgeRow("VPN & Safe Mode", true, "Blocked from being added or used to bypass.")
            StatusBadgeRow("Debugging & Uninstall", true, "USB/Wireless debugging turned off and blocked.")
            StatusBadgeRow("Date & time changes", true, "Protected with automatic time so the timer cannot be shortened.")
        }

        CalmCard(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Text(
                text = "Never blocked",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Phone calls, emergency calls, Android system updates, adding your accounts back, and factory reset always remain available.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (activationError != null) {
            CalloutBanner(
                title = "Couldn't activate yet",
                body = activationError,
                tone = BannerTone.ERROR,
            )
        }

        Surface(
            onClick = { onAcknowledgeChanged(!acknowledged) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("confirm_lock_checkbox"),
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
                    text = "I understand there is no off button or password, and this lock removes itself only after ${duration.shortLabel}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        PrimaryActionButton(
            text = "Activate ${duration.shortLabel} lock",
            enabled = acknowledged,
            loading = activating,
            onClick = onActivate,
            icon = Icons.Rounded.Lock,
            testTag = "activate_lock_button",
        )
    }
}
