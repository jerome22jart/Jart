package com.example.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.adb.AdbPairingCoordinator
import com.example.adb.AdbPairingService
import com.example.adb.PairingUiState
import com.example.lock.DeviceChecks
import com.example.lock.LockClockEngine
import com.example.lock.LockClockSnapshot
import com.example.lock.LockDuration
import com.example.lock.LockManager
import com.example.lock.PrivateDnsResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val step: SetupStep = SetupStep.WELCOME,
    val checks: DeviceChecks = DeviceChecks(
        android11OrNewer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
        sdkInt = Build.VERSION.SDK_INT,
        wifiConnected = false,
        developerOptionsEnabled = false,
        wirelessDebuggingEnabled = false,
        isDeviceOwner = false,
        privateDnsMode = "",
        privateDnsHost = "",
        privateDnsActive = false,
        hasManagedProfile = false,
        visibleAccountCount = 0,
    ),
    val lockSnapshot: LockClockSnapshot = LockClockSnapshot(),
    val remainingMs: Long = 0L,
    val pairingState: PairingUiState = PairingUiState.Idle,
    val selectedDuration: LockDuration = LockDuration.TEN_MINUTES,
    val dnsPreviewResult: PrivateDnsResult? = null,
    val confirmAcknowledged: Boolean = false,
    val accountsWarningAcknowledged: Boolean = false,
    val activating: Boolean = false,
    val activationError: String? = null,
    val dnsCopiedBanner: Boolean = false,
    val manualCodeInput: String = "",
    val manualPairingPort: String = "",
    val suspiciousClockWarning: Boolean = false,
) {
    val isLocked: Boolean get() = lockSnapshot.active
    val isExpiredScreen: Boolean get() = !lockSnapshot.active && lockSnapshot.expired
}

class SteadyGuardViewModel(application: Application) : AndroidViewModel(application) {

    private val lockManager = LockManager(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null

    init {
        refreshStatus(autoAdvance = true)

        viewModelScope.launch {
            AdbPairingCoordinator.state.collect { pState ->
                _uiState.update { it.copy(pairingState = pState) }
                when (pState) {
                    is PairingUiState.DeviceOwnerReady -> {
                        val checks = lockManager.collectDeviceChecks()
                        _uiState.update { current ->
                            current.copy(
                                checks = checks,
                                step = if (current.step.stepNumber < SetupStep.CHOOSE_LENGTH.stepNumber && !current.isLocked) {
                                    SetupStep.CHOOSE_LENGTH
                                } else {
                                    current.step
                                },
                            )
                        }
                        testPrivateDnsPreview()
                    }
                    is PairingUiState.BlockedByAccountsOrUsers -> {
                        _uiState.update { current ->
                            current.copy(
                                step = SetupStep.ACCOUNTS,
                                accountsWarningAcknowledged = false,
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    /**
     * Re-checks live phone state every time the app resumes so completed steps advance automatically.
     */
    fun refreshStatus(autoAdvance: Boolean = true) {
        val tick = lockManager.tickAndExpireIfReady()
        val checks = lockManager.collectDeviceChecks()

        _uiState.update { current ->
            val nextStep = if (!tick.updatedSnapshot.active && autoAdvance) {
                computeAutoAdvancedStep(current.step, checks, current.accountsWarningAcknowledged)
            } else {
                current.step
            }
            current.copy(
                checks = checks,
                lockSnapshot = tick.updatedSnapshot,
                remainingMs = tick.remainingMs,
                step = nextStep,
                suspiciousClockWarning = current.suspiciousClockWarning || tick.suspiciousClockJumpDetected,
            )
        }

        if (tick.updatedSnapshot.active) {
            ensureTickerRunning()
        } else {
            tickerJob?.cancel()
            tickerJob = null
        }

        // Keep pairing discovery notification running while on pairing step.
        val activeStep = _uiState.value.step
        if (!_uiState.value.isLocked &&
            !checks.isDeviceOwner &&
            (activeStep == SetupStep.WIRELESS_DEBUGGING || activeStep == SetupStep.PAIR_CODE) &&
            checks.wirelessDebuggingEnabled
        ) {
            try {
                AdbPairingService.start(getApplication())
            } catch (_: Exception) {
                // Foreground service might require notification permission first.
            }
        }
    }

    private fun computeAutoAdvancedStep(
        current: SetupStep,
        checks: DeviceChecks,
        accountsAck: Boolean,
    ): SetupStep {
        if (checks.isDeviceOwner && current.stepNumber in SetupStep.CHECK_PHONE.stepNumber..SetupStep.PAIR_CODE.stepNumber) {
            return SetupStep.CHOOSE_LENGTH
        }
        return when (current) {
            SetupStep.CHECK_PHONE -> if (checks.android11OrNewer) current else current
            SetupStep.WIFI -> if (checks.wifiConnected) SetupStep.ACCOUNTS else current
            SetupStep.ACCOUNTS -> if (accountsAck && checks.developerOptionsEnabled && checks.wirelessDebuggingEnabled) {
                SetupStep.PAIR_CODE
            } else {
                current
            }
            SetupStep.DEVELOPER_OPTIONS -> if (checks.developerOptionsEnabled) SetupStep.WIRELESS_DEBUGGING else current
            SetupStep.WIRELESS_DEBUGGING -> if (checks.wirelessDebuggingEnabled) SetupStep.PAIR_CODE else current
            else -> current
        }
    }

    fun startSetup() {
        lockManager.clearExpiredFlag()
        _uiState.update {
            it.copy(
                step = SetupStep.CHECK_PHONE,
                lockSnapshot = it.lockSnapshot.copy(expired = false),
            )
        }
        refreshStatus(autoAdvance = false)
    }

    fun goToStep(step: SetupStep) {
        if (_uiState.value.isLocked) return
        _uiState.update { it.copy(step = step, activationError = null) }
    }

    fun goBack(): Boolean {
        val current = _uiState.value
        if (current.isLocked || current.isExpiredScreen) return false
        val prev = SetupStep.entries.getOrNull(current.step.ordinal - 1) ?: return false
        _uiState.update { it.copy(step = prev, activationError = null) }
        return true
    }

    fun proceedFromPhoneCheck() {
        val checks = lockManager.collectDeviceChecks()
        if (checks.android11OrNewer) {
            _uiState.update {
                it.copy(
                    checks = checks,
                    step = if (checks.wifiConnected) SetupStep.ACCOUNTS else SetupStep.WIFI,
                )
            }
        }
    }

    fun setAccountsAcknowledged(value: Boolean) {
        _uiState.update { it.copy(accountsWarningAcknowledged = value) }
    }

    fun proceedFromAccountsWarning() {
        val checks = lockManager.collectDeviceChecks()
        _uiState.update {
            it.copy(
                accountsWarningAcknowledged = true,
                checks = checks,
                step = when {
                    checks.isDeviceOwner -> SetupStep.CHOOSE_LENGTH
                    checks.wirelessDebuggingEnabled -> SetupStep.PAIR_CODE
                    checks.developerOptionsEnabled -> SetupStep.WIRELESS_DEBUGGING
                    else -> SetupStep.DEVELOPER_OPTIONS
                },
            )
        }
    }

    fun startPairingService() {
        try {
            AdbPairingService.start(getApplication())
        } catch (_: Exception) {
        }
    }

    fun updateManualCode(input: String) {
        val digits = input.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(manualCodeInput = digits) }
    }

    fun updateManualPort(input: String) {
        val digits = input.filter { it.isDigit() }.take(5)
        _uiState.update { it.copy(manualPairingPort = digits) }
    }

    fun submitManualPairingCode() {
        val code = _uiState.value.manualCodeInput
        val port = _uiState.value.manualPairingPort.toIntOrNull()
        viewModelScope.launch {
            AdbPairingCoordinator.pairAndSetDeviceOwner(
                context = getApplication(),
                code = code,
                manualPairingPort = port,
            )
        }
    }

    fun retryDeviceOwnerOnly() {
        viewModelScope.launch {
            AdbPairingCoordinator.retryDeviceOwnerOnly(getApplication())
        }
    }

    fun resetPairingError() {
        AdbPairingCoordinator.resetError()
    }

    fun testPrivateDnsPreview() {
        viewModelScope.launch(Dispatchers.IO) {
            val res = lockManager.applyFamilyPrivateDns()
            val checks = lockManager.collectDeviceChecks()
            _uiState.update {
                it.copy(
                    dnsPreviewResult = res,
                    checks = checks,
                )
            }
        }
    }

    fun selectDuration(duration: LockDuration) {
        _uiState.update { it.copy(selectedDuration = duration, activationError = null) }
    }

    fun setConfirmAcknowledged(value: Boolean) {
        _uiState.update { it.copy(confirmAcknowledged = value) }
    }

    fun activateLockNow() {
        val state = _uiState.value
        if (!state.confirmAcknowledged || state.activating || state.isLocked) return

        _uiState.update { it.copy(activating = true, activationError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = lockManager.activateLock(state.selectedDuration)
            when (outcome) {
                is LockManager.LockActivationOutcome.Success -> {
                    try {
                        AdbPairingService.stop(getApplication())
                    } catch (_: Exception) {
                    }
                    _uiState.update {
                        it.copy(
                            activating = false,
                            lockSnapshot = outcome.snapshot,
                            remainingMs = outcome.snapshot.durationMs,
                            checks = lockManager.collectDeviceChecks(),
                        )
                    }
                    ensureTickerRunning()
                }
                is LockManager.LockActivationOutcome.AlreadyActive -> {
                    _uiState.update { it.copy(activating = false) }
                    refreshStatus(autoAdvance = false)
                }
                is LockManager.LockActivationOutcome.Failed -> {
                    _uiState.update {
                        it.copy(
                            activating = false,
                            activationError = outcome.message,
                        )
                    }
                }
            }
        }
    }

    fun dismissAccountsReminder() {
        lockManager.dismissAccountsReminder()
        _uiState.update {
            it.copy(lockSnapshot = it.lockSnapshot.copy(accountsReminderDismissed = true))
        }
    }

    fun copyBasicDns() {
        val ok = SettingsLauncher.copyDnsToClipboard(getApplication())
        if (ok) {
            _uiState.update { it.copy(dnsCopiedBanner = true) }
            viewModelScope.launch {
                delay(2_600)
                _uiState.update { it.copy(dnsCopiedBanner = false) }
            }
        }
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (true) {
                val tick = lockManager.tickAndExpireIfReady()
                _uiState.update {
                    it.copy(
                        lockSnapshot = tick.updatedSnapshot,
                        remainingMs = tick.remainingMs,
                        suspiciousClockWarning = it.suspiciousClockWarning || tick.suspiciousClockJumpDetected,
                    )
                }
                if (!tick.updatedSnapshot.active) break
                delay(1_000L)
            }
        }
    }

    fun formattedRemaining(): String = LockClockEngine.formatRemaining(_uiState.value.remainingMs)
}
