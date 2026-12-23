package com.example.lock

/**
 * Fixed self-commitment lock lengths allowed by SteadyGuard.
 * No custom shorter option, password override, or early exit exists.
 */
enum class LockDuration(
    val id: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val durationMs: Long,
    val isTest: Boolean,
) {
    TEN_MINUTES(
        id = "10m",
        label = "10 minutes (test)",
        shortLabel = "10 minutes",
        subtitle = "Try everything safely first — tests Private DNS, blocked toggles, restart recovery, and automatic unlock.",
        durationMs = 10L * 60L * 1000L,
        isTest = true,
    ),
    THIRTY_DAYS(
        id = "30d",
        label = "30 days",
        shortLabel = "30 days",
        subtitle = "One full month to build a steady habit. Cannot be shortened or turned off early.",
        durationMs = 30L * 24L * 60L * 60L * 1000L,
        isTest = false,
    ),
    NINETY_DAYS(
        id = "90d",
        label = "90 days",
        shortLabel = "90 days",
        subtitle = "Three full months of uninterrupted protection. Cannot be shortened or turned off early.",
        durationMs = 90L * 24L * 60L * 60L * 1000L,
        isTest = false,
    );

    companion object {
        fun fromId(id: String?): LockDuration =
            entries.firstOrNull { it.id == id } ?: THIRTY_DAYS
    }
}
