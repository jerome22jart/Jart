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
import com.example.ui.SettingsLauncher
import com.example.ui.SetupStep
import com.example.ui.SteadyGuardViewModel
import com.example.ui.components.SetupTopBar
import com.example.ui.screens.AccessibilityStepScreen
import com.example.ui.screens.ActiveProtectionScreen
import com.example.ui.screens.ConfirmActivateScreen
import com.example.ui.screens.PrivateDnsStepScreen
import com.example.ui.screens.RestrictedSettingsStepScreen
import com.example.ui.screens.TestModeScreen
import com.example.ui.screens.WelcomeScreen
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

    // Re-check Accessibility and Private DNS every time the user returns to SteadyGuard.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = !state.isPermanentlyActivated && state.step != SetupStep.WELCOME) {
        viewModel.goBack()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!state.isPermanentlyActivated) {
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
                    if (state.isPermanentlyActivated) {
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
                val screenKey = if (state.isPermanentlyActivated) "active" else state.step.name
                AnimatedContent(
                    targetState = screenKey,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screen_transition",
                ) { key ->
                    when (key) {
                        "active" -> ActiveProtectionScreen(
                            accessibilityEnabled = state.accessibilityEnabled,
                            dnsStatus = state.dnsStatus,
                            dnsCopied = state.dnsCopiedBanner,
                            onCopyDns = viewModel::copyBasicDns,
                        )
                        SetupStep.WELCOME.name -> WelcomeScreen(
                            dnsCopied = state.dnsCopiedBanner,
                            onCopyDns = viewModel::copyBasicDns,
                            onStartSetup = viewModel::startSetup,
                        )
                        SetupStep.RESTRICTED_SETTINGS.name -> RestrictedSettingsStepScreen(
                            openedOnce = state.restrictedSettingsOpenedOnce,
                            accessibilityAlreadyEnabled = state.accessibilityEnabled,
                            onOpened = viewModel::markRestrictedSettingsOpened,
                            onContinue = { viewModel.goToStep(SetupStep.ACCESSIBILITY) },
                        )
                        SetupStep.ACCESSIBILITY.name -> AccessibilityStepScreen(
                            accessibilityEnabled = state.accessibilityEnabled,
                            onContinue = { viewModel.goToStep(SetupStep.PRIVATE_DNS) },
                        )
                        SetupStep.PRIVATE_DNS.name -> PrivateDnsStepScreen(
                            dnsStatus = state.dnsStatus,
                            dnsCopied = state.dnsCopiedBanner,
                            onCopyDns = viewModel::copyBasicDns,
                            onContinue = { viewModel.goToStep(SetupStep.TEST_MODE) },
                        )
                        SetupStep.TEST_MODE.name -> TestModeScreen(
                            testModeEnabled = state.testModeEnabled,
                            accessibilityEnabled = state.accessibilityEnabled,
                            dnsStatus = state.dnsStatus,
                            onToggleTestMode = viewModel::setTestModeEnabled,
                            onOpenAccessibility = {
                                SettingsLauncher.openAccessibilitySettings(viewModel.getApplication())
                            },
                            onContinueToConfirm = { viewModel.goToStep(SetupStep.CONFIRM_ACTIVATE) },
                        )
                        SetupStep.CONFIRM_ACTIVATE.name -> ConfirmActivateScreen(
                            accessibilityEnabled = state.accessibilityEnabled,
                            dnsStatus = state.dnsStatus,
                            confirmNoOff = state.confirmAcknowledged,
                            confirmCanBypass = state.confirmBypassUnderstood,
                            onConfirmNoOffChange = viewModel::setConfirmAcknowledged,
                            onConfirmCanBypassChange = viewModel::setConfirmBypassUnderstood,
                            onActivate = viewModel::activatePermanently,
                        )
                    }
                }
            }
        }
    }
}
