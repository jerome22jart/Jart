package com.example.lock

import kotlin.math.max
import kotlin.math.min

/**
 * Immutable persisted clock state for an active lock.
 *
 * Anti-date-change design:
 * 1. Within the same boot session, elapsed time is measured strictly from
 *    [android.os.SystemClock.elapsedRealtime], which is monotonic and unaffected
 *    by manual or network date/time changes.
 * 2. Across a reboot (when [currentBootCount] changes or [currentElapsedRealtimeMs]
 *    drops below [lastElapsedRealtimeMs]), we never blindly trust an arbitrary forward
 *    jump in wall-clock time. Power-off duration is credited conservatively (capped
 *    at [MAX_OFFLINE_REBOOT_CREDIT_MS] per reboot and ignored completely if time went
 *    backwards or auto-time wasn't enforced).
 */
data class LockClockSnapshot(
    val active: Boolean = false,
    val expired: Boolean = false,
    val durationId: String = LockDuration.THIRTY_DAYS.id,
    val durationMs: Long = 0L,
    val accumulatedElapsedMs: Long = 0L,
    val lastElapsedRealtimeMs: Long = 0L,
    val lastWallClockMs: Long = 0L,
    val lastBootCount: Int = -1,
    val activatedAtWallMs: Long = 0L,
    val accountsReminderDismissed: Boolean = false,
    val dnsVerifiedHost: String = "",
    val chromePolicyApplied: Boolean = false,
    val lastError: String = "",
)

data class ClockTickResult(
    val updatedSnapshot: LockClockSnapshot,
    val remainingMs: Long,
    val isExpired: Boolean,
    val suspiciousClockJumpDetected: Boolean = false,
)

object LockClockEngine {

    /**
     * Conservative cap on power-off time credited from wall clock across a single reboot.
     * Prevents a forward clock jump during reboot from wiping out a 30-day or 90-day lock.
     */
    const val MAX_OFFLINE_REBOOT_CREDIT_MS: Long = 6L * 60L * 60L * 1000L // 6 hours

    /**
     * For the 10-minute test, never allow a wall-clock jump across reboot to skip the whole test
     * instantly; credit at most 2 minutes from wall clock when rebooted.
     */
    const val MAX_SHORT_TEST_REBOOT_CREDIT_MS: Long = 2L * 60L * 1000L // 2 minutes

    fun createActive(
        duration: LockDuration,
        nowElapsedMs: Long,
        nowWallMs: Long,
        bootCount: Int,
        dnsVerifiedHost: String,
        chromePolicyApplied: Boolean,
    ): LockClockSnapshot = LockClockSnapshot(
        active = true,
        expired = false,
        durationId = duration.id,
        durationMs = duration.durationMs,
        accumulatedElapsedMs = 0L,
        lastElapsedRealtimeMs = max(0L, nowElapsedMs),
        lastWallClockMs = nowWallMs,
        lastBootCount = bootCount,
        activatedAtWallMs = nowWallMs,
        accountsReminderDismissed = false,
        dnsVerifiedHost = dnsVerifiedHost,
        chromePolicyApplied = chromePolicyApplied,
        lastError = "",
    )

    fun advance(
        snapshot: LockClockSnapshot,
        nowElapsedMs: Long,
        nowWallMs: Long,
        bootCount: Int,
        autoTimeEnabled: Boolean,
    ): ClockTickResult {
        if (!snapshot.active || snapshot.durationMs <= 0L) {
            return ClockTickResult(
                updatedSnapshot = snapshot,
                remainingMs = 0L,
                isExpired = snapshot.expired,
            )
        }

        val safeNowElapsed = max(0L, nowElapsedMs)
        val sameBoot = (bootCount >= 0 && snapshot.lastBootCount >= 0 && bootCount == snapshot.lastBootCount && safeNowElapsed >= snapshot.lastElapsedRealtimeMs) ||
            (bootCount < 0 && safeNowElapsed >= snapshot.lastElapsedRealtimeMs)

        var suspiciousJump = false
        val addedMs: Long = if (sameBoot) {
            // Strictly monotonic elapsedRealtime delta — completely immune to wall-clock changes.
            val monotonicDelta = safeNowElapsed - snapshot.lastElapsedRealtimeMs
            val wallDelta = nowWallMs - snapshot.lastWallClockMs
            if (wallDelta < -60_000L || wallDelta > monotonicDelta + 300_000L) {
                suspiciousJump = true
            }
            monotonicDelta
        } else {
            // Device rebooted: elapsedRealtime reset to ~0, so credit current boot uptime
            // plus a strictly bounded offline power-off estimate.
            val wallGap = nowWallMs - snapshot.lastWallClockMs
            val rebootCap = if (snapshot.durationMs <= 15L * 60L * 1000L) {
                MAX_SHORT_TEST_REBOOT_CREDIT_MS
            } else {
                MAX_OFFLINE_REBOOT_CREDIT_MS
            }
            val offTimeCredit = if (autoTimeEnabled && wallGap > 0L) {
                if (wallGap > rebootCap) {
                    suspiciousJump = true
                }
                min(wallGap, rebootCap)
            } else {
                if (wallGap < -60_000L || wallGap > rebootCap) {
                    suspiciousJump = true
                }
                0L
            }
            safeNowElapsed + offTimeCredit
        }

        val newAccumulated = max(snapshot.accumulatedElapsedMs, snapshot.accumulatedElapsedMs + max(0L, addedMs))
        val remaining = max(0L, snapshot.durationMs - newAccumulated)
        val expired = remaining == 0L

        val updated = snapshot.copy(
            accumulatedElapsedMs = min(newAccumulated, snapshot.durationMs),
            lastElapsedRealtimeMs = safeNowElapsed,
            // Only advance wall checkpoint if wall clock didn't leap suspiciously forward during same boot
            lastWallClockMs = if (sameBoot && suspiciousJump) {
                snapshot.lastWallClockMs + max(0L, safeNowElapsed - snapshot.lastElapsedRealtimeMs)
            } else {
                max(snapshot.lastWallClockMs, nowWallMs)
            },
            lastBootCount = if (bootCount >= 0) bootCount else snapshot.lastBootCount,
        )

        return ClockTickResult(
            updatedSnapshot = updated,
            remainingMs = remaining,
            isExpired = expired,
            suspiciousClockJumpDetected = suspiciousJump,
        )
    }

    fun formatRemaining(remainingMs: Long): String {
        val totalSeconds = max(0L, (remainingMs + 999L) / 1000L)
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L

        return when {
            days > 0 -> "${days}d ${hours.toString().padStart(2, '0')}h ${minutes.toString().padStart(2, '0')}m"
            hours > 0 -> "${hours}h ${minutes.toString().padStart(2, '0')}m ${seconds.toString().padStart(2, '0')}s"
            else -> "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        }
    }
}
