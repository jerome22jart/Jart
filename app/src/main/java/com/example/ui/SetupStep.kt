package com.example.ui

/**
 * Single-screen-per-step flow matching the non-technical guided setup.
 */
enum class SetupStep(val stepNumber: Int, val label: String) {
    WELCOME(0, "Overview"),
    CHECK_PHONE(1, "Check phone"),
    WIFI(2, "Connect Wi-Fi"),
    ACCOUNTS(3, "Remove accounts"),
    DEVELOPER_OPTIONS(4, "Developer options"),
    WIRELESS_DEBUGGING(5, "Wireless debugging"),
    PAIR_CODE(6, "Pair with code"),
    CHOOSE_LENGTH(7, "Choose length"),
    CONFIRM(8, "Confirm lock");

    companion object {
        const val TOTAL_GUIDED_STEPS = 8
    }
}
