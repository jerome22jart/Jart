package com.example.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.blocker.PrivateDnsMonitor
import com.example.blocker.PrivateDnsStatus
import com.example.blocker.ProtectionStore
import com.example.blocker.SteadyGuardAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val step: SetupStep = SetupStep.WELCOME,
    val isPermanentlyActivated: Boolean = false,
    val testModeEnabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val dnsStatus: PrivateDnsStatus = PrivateDnsStatus(
        mode = "",
        configuredHost = "",
        activeLinkHost = "",
        isLinkPrivateDnsActive = false,
        isSetToFamilyDns = false,
        isActiveAndWorking = false,
    ),
    val confirmAcknowledged: Boolean = false,
    val confirmBypassUnderstood: Boolean = false,
    val dnsCopiedBanner: Boolean = false,
    val restrictedSettingsOpenedOnce: Boolean = false,
)

class SteadyGuardViewModel(application: Application) : AndroidViewModel(application) {

    private val store = ProtectionStore(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        refreshStatus()
    }

    fun refreshStatus() {
        val context = getApplication<Application>()
        val permanent = store.isPermanentlyActivated
        val testMode = store.isTestModeEnabled
        val accEnabled = isAccessibilityServiceEnabled(context)
        val dns = PrivateDnsMonitor.checkAndWarnIfChanged(context)

        _uiState.update { current ->
            val nextStep = if (!permanent && current.step == SetupStep.ACCESSIBILITY && accEnabled) {
                if (dns.isSetToFamilyDns) SetupStep.TEST_MODE else SetupStep.PRIVATE_DNS
            } else {
                current.step
            }
            current.copy(
                step = nextStep,
                isPermanentlyActivated = permanent,
                testModeEnabled = testMode,
                accessibilityEnabled = accEnabled,
                dnsStatus = dns,
            )
        }
    }

    fun startSetup() {
        val current = _uiState.value
        val target = when {
            !current.accessibilityEnabled -> SetupStep.RESTRICTED_SETTINGS
            !current.dnsStatus.isSetToFamilyDns -> SetupStep.PRIVATE_DNS
            else -> SetupStep.TEST_MODE
        }
        _uiState.update { it.copy(step = target) }
    }

    fun goToStep(step: SetupStep) {
        if (_uiState.value.isPermanentlyActivated) return
        _uiState.update { it.copy(step = step) }
    }

    fun goBack(): Boolean {
        val current = _uiState.value
        if (current.isPermanentlyActivated) return false
        val prev = SetupStep.entries.getOrNull(current.step.ordinal - 1) ?: return false
        _uiState.update { it.copy(step = prev) }
        return true
    }

    fun markRestrictedSettingsOpened() {
        _uiState.update { it.copy(restrictedSettingsOpenedOnce = true) }
    }

    fun setTestModeEnabled(enabled: Boolean) {
        if (_uiState.value.isPermanentlyActivated) return
        store.setTestModeEnabled(enabled)
        _uiState.update { it.copy(testModeEnabled = store.isTestModeEnabled) }
    }

    fun setConfirmAcknowledged(value: Boolean) {
        _uiState.update { it.copy(confirmAcknowledged = value) }
    }

    fun setConfirmBypassUnderstood(value: Boolean) {
        _uiState.update { it.copy(confirmBypassUnderstood = value) }
    }

    /**
     * One-way activation after the user reads all warnings and checks both confirmations.
     * No timer, no end date, no off button.
     */
    fun activatePermanently() {
        val state = _uiState.value
        if (state.isPermanentlyActivated) return
        if (!state.confirmAcknowledged || !state.confirmBypassUnderstood) return

        store.activatePermanently()
        refreshStatus()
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

    companion object {
        fun isAccessibilityServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, SteadyGuardAccessibilityService::class.java)
            val enabledServices = try {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                )
            } catch (_: Exception) {
                null
            } ?: return false

            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val component = ComponentName.unflattenFromString(splitter.next())
                if (component == expected) return true
            }
            return false
        }
    }
}
