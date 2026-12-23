package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.lock.LockClockEngine
import com.example.lock.LockClockSnapshot
import com.example.lock.LockDuration
import com.example.ui.SettingsLauncher
import com.example.ui.components.BannerTone
import com.example.ui.components.CalloutBanner
import com.example.ui.components.CalmCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.StatusBadgeRow
import com.example.ui.theme.MonoFontFamily

/**
 * Active lock screen.
 * Intentionally has NO off button, NO shorten option, NO password, NO settings toggle,
 * and NO hidden bypass.
 */
@Composable
fun ActiveLockScreen(
    snapshot: LockClockSnapshot,
    remainingMs: Long,
    suspiciousClockWarning: Boolean,
    onDismissAccountsReminder: () -> Unit,
) {
    val context = LocalContext.current
    val duration = LockDuration.fromId(snapshot.durationId)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_locked_peace),
            contentDescription = "Calm morning horizon representing active protection",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(24.dp)),
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "PROTECTION ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                )
                Text(
                    text = LockClockEngine.formatRemaining(remainingMs),
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("lock_countdown_text"),
                )
                Text(
                    text = "${duration.shortLabel} commitment · removes itself automatically at zero",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (!snapshot.accountsReminderDismissed) {
            CalloutBanner(
                title = "Add your accounts back now",
                body = "Your lock is safely active. You can sign back into Google, email, and other accounts now — they won't affect the lock.",
                tone = BannerTone.CAUTION,
            )
            PrimaryActionButton(
                text = "Open Accounts settings",
                onClick = { SettingsLauncher.openAccounts(context) },
                icon = Icons.Rounded.AccountCircle,
                testTag = "add_accounts_back_button",
            )
            TextButton(
                onClick = onDismissAccountsReminder,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("dismiss_accounts_reminder_button"),
            ) {
                Text("I've added my accounts back")
            }
        }

        if (suspiciousClockWarning) {
            CalloutBanner(
                title = "Clock change ignored",
                body = "A date or time jump was detected. Your remaining time stays protected using Android's internal uptime clock.",
                tone = BannerTone.CAUTION,
            )
        }

        CalmCard {
            Text(
                text = "What is active right now",
                style = MaterialTheme.typography.titleMedium,
            )
            StatusBadgeRow(
                label = "Private DNS locked",
                ready = true,
                detail = snapshot.dnsVerifiedHost.ifBlank { "family.cloudflare-dns.com" },
            )
            StatusBadgeRow(
                label = "Chrome Secure DNS off",
                ready = snapshot.chromePolicyApplied,
                detail = if (snapshot.chromePolicyApplied) {
                    "Browser follows Android's family filter."
                } else {
                    "Chrome wasn't installed or policy applied to installed Chromium apps."
                },
            )
            StatusBadgeRow(
                label = "Settings locked",
                ready = true,
                detail = "Private DNS, VPN, Safe Mode, debugging, date/time, and uninstall blocked.",
            )
        }

        CalmCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(
                text = "Always available",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Calls, emergency calls, Android system updates, and factory reset remain open. There is no off button or password bypass.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ExpiredLockScreen(
    onStartAgain: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_freedom_leaf),
            contentDescription = "Open padlock turning into a leaf representing completed protection period",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp)),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Your protection period ended",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "SteadyGuard automatically removed all restrictions, restored Private DNS to automatic, reset Chrome's policy, and cleared Device Owner status.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        CalmCard {
            StatusBadgeRow("All restrictions cleared", true, "VPN, Private DNS, debugging, and Safe Mode unlocked.")
            StatusBadgeRow("Device Owner removed", true, "You can uninstall SteadyGuard anytime or start a new lock.")
        }

        CalloutBanner(
            title = "Done testing?",
            body = "If you just finished testing your 10-minute run, remember to delete your copies of the source code and any temporary signing key before starting a long lock.",
            tone = BannerTone.CAUTION,
        )

        PrimaryActionButton(
            text = "Start a new setup",
            onClick = onStartAgain,
            icon = Icons.Rounded.Shield,
            testTag = "start_new_setup_button",
        )
    }
}
