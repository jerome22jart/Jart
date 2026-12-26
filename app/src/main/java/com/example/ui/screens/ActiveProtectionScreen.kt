package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Dns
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.blocker.PrivateDnsStatus
import com.example.ui.SettingsLauncher
import com.example.ui.components.BannerTone
import com.example.ui.components.BasicDnsChip
import com.example.ui.components.CalloutBanner
import com.example.ui.components.CalmCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.StatusBadgeRow
import com.example.ui.theme.MonoFontFamily

/**
 * Shown permanently after confirmation.
 * Intentionally has NO off button, NO timer, NO end date, NO pause control, and NO bypass.
 */
@Composable
fun ActiveProtectionScreen(
    accessibilityEnabled: Boolean,
    dnsStatus: PrivateDnsStatus,
    dnsCopied: Boolean,
    onCopyDns: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_locked_peace),
            contentDescription = "Calm horizon representing active steady protection",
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
                    text = "PERMANENT PROTECTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                )
                Text(
                    text = "Blocking is ON",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("active_protection_title"),
                )
                Text(
                    text = "No timer · No end date · No off button",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (!accessibilityEnabled) {
            CalloutBanner(
                title = "Warning: Accessibility is turned off",
                body = "Browser blocking and Settings protection are paused until SteadyGuard Blocker is turned back on.",
                tone = BannerTone.ERROR,
            )
            PrimaryActionButton(
                text = "Turn Accessibility back ON",
                onClick = { SettingsLauncher.openAccessibilitySettings(context) },
                icon = Icons.Rounded.AccessibilityNew,
                testTag = "reenable_accessibility_button",
            )
        }

        if (!dnsStatus.isSetToFamilyDns) {
            CalloutBanner(
                title = "Warning: Private DNS changed",
                body = "Your Private DNS is currently \"${dnsStatus.displayHost.ifBlank { dnsStatus.mode.ifBlank { "off / automatic" } }}\". Set it back to family.cloudflare-dns.com for stronger filtering.",
                tone = BannerTone.ERROR,
            )
            BasicDnsChip(copied = dnsCopied, onCopy = onCopyDns)
            PrimaryActionButton(
                text = "Open Private DNS settings",
                onClick = { SettingsLauncher.openPrivateDnsSettings(context) },
                icon = Icons.Rounded.Dns,
                testTag = "fix_private_dns_button",
            )
        }

        CalmCard {
            Text(
                text = "Protection status",
                style = MaterialTheme.typography.titleMedium,
            )
            StatusBadgeRow(
                label = "Browser blocking",
                ready = accessibilityEnabled,
                detail = "Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo, Vivaldi & more.",
            )
            StatusBadgeRow(
                label = "Settings screen guard",
                ready = accessibilityEnabled,
                detail = "Leaves Settings screens that would disable or uninstall SteadyGuard.",
            )
            StatusBadgeRow(
                label = "Private DNS watch",
                ready = dnsStatus.isSetToFamilyDns,
                detail = if (dnsStatus.isSetToFamilyDns) {
                    "Set to family.cloudflare-dns.com"
                } else {
                    "Changed away from family.cloudflare-dns.com — tap above to fix."
                },
            )
            Text(
                text = "family.cloudflare-dns.com",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        CalmCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(
                text = "Always open & honest disclosure",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "• Calls, emergency calls, Samsung/Android updates, and factory reset are never blocked.\n" +
                    "• This approach can be bypassed (it does not use Developer Mode, ADB, or Device Owner).\n" +
                    "• All data stays on this phone. SteadyGuard has no internet permission and saves no browsing history.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
