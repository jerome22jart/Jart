package com.example.ui

/**
 * Simple step-by-step setup flow with NO Developer mode, NO ADB, and NO Device Owner.
 */
enum class SetupStep(val stepNumber: Int, val label: String) {
    WELCOME(0, "Overview"),
    RESTRICTED_SETTINGS(1, "Restricted settings"),
    ACCESSIBILITY(2, "Accessibility"),
    PRIVATE_DNS(3, "Private DNS"),
    TEST_MODE(4, "Test mode"),
    CONFIRM_ACTIVATE(5, "Confirm");

    companion object {
        const val TOTAL_GUIDED_STEPS = 5
    }
}
