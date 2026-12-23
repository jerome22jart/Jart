package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.SetupStep
import com.example.ui.SteadyGuardViewModel
import com.example.ui.components.SetupTopBar
import com.example.ui.screens.AccountsStepScreen
import com.example.ui.screens.ActiveLockScreen
import com.example.ui.screens.CheckPhoneScreen
import com.example.ui.screens.ChooseLengthScreen
import com.example.ui.screens.ConfirmLockScreen
import com.example.ui.screens.DeveloperOptionsScreen
import com.example.ui.screens.ExpiredLockScreen
import com.example.ui.screens.PairCodeScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.screens.WifiStepScreen
import com.example.ui.screens.WirelessDebuggingScreen
import com.example.ui.theme.SteadyGuardTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SteadyGuardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            SteadyGuardTheme {
                SteadyGuardApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SteadyGuardApp(viewModel: SteadyGuardViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto-detect completed settings steps whenever the user returns to the app.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshStatus(autoAdvance = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = !state.isLocked && !state.isExpiredScreen && state.step != SetupStep.WELCOME) {
        viewModel.goBack()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!state.isLocked && !state.isExpiredScreen) {
                SetupTopBar(
                    step = state.step,
                    onBack = if (state.step != SetupStep.WELCOME) {
                        { viewModel.goBack() }
                    } else {
                        null
                    },
                    modifier = Modifier.statusBarsPadding(),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(
                    if (state.isLocked || state.isExpiredScreen) {
                        Modifier.statusBarsPadding()
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .navigationBarsPadding(),
            ) {
                val screenKey = when {
                    state.isLocked -> "locked"
                    state.isExpiredScreen -> "expired"
                    else -> state.step.name
                }
                AnimatedContent(
                    targetState = screenKey,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screen_transition",
                ) { key ->
                    when (key) {
                        "locked" -> ActiveLockScreen(
                            snapshot = state.lockSnapshot,
                            remainingMs = state.remainingMs,
                            suspiciousClockWarning = state.suspiciousClockWarning,
                            onDismissAccountsReminder = viewModel::dismissAccountsReminder,
                        )
                        "expired" -> ExpiredLockScreen(
                            onStartAgain = viewModel::startSetup,
                        )
                        SetupStep.WELCOME.name -> WelcomeScreen(
                            dnsCopied = state.dnsCopiedBanner,
                            onCopyDns = viewModel::copyBasicDns,
                            onStartSetup = viewModel::startSetup,
                        )
                        SetupStep.CHECK_PHONE.name -> CheckPhoneScreen(
                            checks = state.checks,
                            dnsCopied = state.dnsCopiedBanner,
                            onCopyDns = viewModel::copyBasicDns,
                            onContinue = viewModel::proceedFromPhoneCheck,
                        )
                        SetupStep.WIFI.name -> WifiStepScreen(
                            checks = state.checks,
                            onContinue = { viewModel.goToStep(SetupStep.ACCOUNTS) },
                        )
                        SetupStep.ACCOUNTS.name -> AccountsStepScreen(
                            checks = state.checks,
                            pairingState = state.pairingState,
                            acknowledged = state.accountsWarningAcknowledged,
                            onAcknowledgeChanged = viewModel::setAccountsAcknowledged,
                            onContinue = viewModel::proceedFromAccountsWarning,
                        )
                        SetupStep.DEVELOPER_OPTIONS.name -> DeveloperOptionsScreen(
                            checks = state.checks,
                            onContinue = { viewModel.goToStep(SetupStep.WIRELESS_DEBUGGING) },
                        )
                        SetupStep.WIRELESS_DEBUGGING.name -> WirelessDebuggingScreen(
                            checks = state.checks,
                            onContinue = { viewModel.goToStep(SetupStep.PAIR_CODE) },
                        )
                        SetupStep.PAIR_CODE.name -> PairCodeScreen(
                            pairingState = state.pairingState,
                            manualCode = state.manualCodeInput,
                            manualPort = state.manualPairingPort,
                            onStartPairingService = viewModel::startPairingService,
                            onManualCodeChange = viewModel::updateManualCode,
                            onManualPortChange = viewModel::updateManualPort,
                            onSubmitManual = viewModel::submitManualPairingCode,
                            onRetryOwnerOnly = viewModel::retryDeviceOwnerOnly,
                            onResetError = viewModel::resetPairingError,
                        )
                        SetupStep.CHOOSE_LENGTH.name -> ChooseLengthScreen(
                            dnsResult = state.dnsPreviewResult,
                            selectedDuration = state.selectedDuration,
                            onRetryDns = viewModel::testPrivateDnsPreview,
                            onSelectDuration = viewModel::selectDuration,
                            onContinue = { viewModel.goToStep(SetupStep.CONFIRM) },
                        )
                        SetupStep.CONFIRM.name -> ConfirmLockScreen(
                            duration = state.selectedDuration,
                            acknowledged = state.confirmAcknowledged,
                            activating = state.activating,
                            activationError = state.activationError,
                            onAcknowledgeChanged = viewModel::setConfirmAcknowledged,
                            onActivate = viewModel::activateLockNow,
                        )
                    }
                }
            }
        }
    }
}
