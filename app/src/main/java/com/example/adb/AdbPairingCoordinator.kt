package com.example.adb

import android.content.Context
import com.example.admin.SteadyGuardAdminReceiver
import com.example.lock.LockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

sealed interface PairingUiState {
    data object Idle : PairingUiState
    data object WaitingForDialog : PairingUiState
    data class DialogFound(val endpoint: AdbEndpoint) : PairingUiState
    data class Working(val statusMessage: String) : PairingUiState
    data class BlockedByAccountsOrUsers(
        val extraUsers: List<String>,
        val accounts: List<String>,
        val explanation: String,
    ) : PairingUiState
    data object DeviceOwnerReady : PairingUiState
    data class Error(val message: String) : PairingUiState
}

/**
 * Shared coordinator connecting [AdbPairingService], [PairingCodeReceiver], and Compose UI.
 * Automates the full chain after the user types their 6-digit pairing code:
 * 1. TLS 1.3 + SPAKE2 pairing with local `_adb-tls-pairing._tcp.`
 * 2. Connect to local `_adb-tls-connect._tcp.`
 * 3. Inspect remaining accounts and extra users/work profiles
 * 4. Run `dpm set-device-owner`
 * 5. Pre-configure Private DNS to `family.cloudflare-dns.com` via Device Owner API
 */
object AdbPairingCoordinator {

    private val _state = MutableStateFlow<PairingUiState>(PairingUiState.Idle)
    val state: StateFlow<PairingUiState> = _state.asStateFlow()

    @Volatile
    private var lastPairingEndpoint: AdbEndpoint? = null

    @Volatile
    private var lastConnectEndpoint: AdbEndpoint? = null

    fun onDiscoveryStarted() {
        if (_state.value !is PairingUiState.DeviceOwnerReady &&
            _state.value !is PairingUiState.Working
        ) {
            _state.value = PairingUiState.WaitingForDialog
        }
    }

    fun onPairingEndpointChanged(endpoint: AdbEndpoint?) {
        lastPairingEndpoint = endpoint
        if (endpoint != null && _state.value !is PairingUiState.Working &&
            _state.value !is PairingUiState.DeviceOwnerReady
        ) {
            _state.value = PairingUiState.DialogFound(endpoint)
        }
    }

    fun onConnectEndpointChanged(endpoint: AdbEndpoint?) {
        lastConnectEndpoint = endpoint
    }

    fun resetError() {
        _state.value = lastPairingEndpoint?.let { PairingUiState.DialogFound(it) }
            ?: PairingUiState.WaitingForDialog
    }

    /**
     * Pairs using the 6-digit code and immediately promotes SteadyGuard to Device Owner.
     */
    suspend fun pairAndSetDeviceOwner(
        context: Context,
        code: String,
        manualPairingPort: Int? = null,
        manualConnectPort: Int? = null,
    ): PairingUiState = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val lockManager = LockManager(appContext)

        if (lockManager.isDeviceOwner()) {
            val done = PairingUiState.DeviceOwnerReady
            _state.value = done
            return@withContext done
        }

        val cleanCode = code.trim().filter { it.isDigit() }
        if (cleanCode.length != 6) {
            val err = PairingUiState.Error("Please enter the exact 6 digits shown on the Wireless debugging popup.")
            _state.value = err
            return@withContext err
        }

        val pairingTarget = when {
            manualPairingPort != null && manualPairingPort in 1..65535 ->
                AdbEndpoint("127.0.0.1", manualPairingPort, "manual")
            lastPairingEndpoint != null -> lastPairingEndpoint!!
            else -> {
                // Give NSD one brief chance to catch up.
                repeat(6) {
                    if (lastPairingEndpoint != null) return@repeat
                    delay(300)
                }
                lastPairingEndpoint
            }
        }

        if (pairingTarget == null) {
            val err = PairingUiState.Error(
                "Pairing popup wasn't detected yet. Tap \"Pair device with pairing code\" in Wireless debugging and try again.",
            )
            _state.value = err
            return@withContext err
        }

        _state.value = PairingUiState.Working("Pairing with your phone…")
        val keyStore = AdbKeyStore(appContext)
        val pairingClient = AdbPairingClient(keyStore)

        // Try loopback first (most reliable on Android 11+), then the resolved site-local IP.
        val hostCandidates = listOf("127.0.0.1", pairingTarget.host).distinct()
        var pairResult: Result<Unit> = Result.failure(IllegalStateException("Could not reach pairing popup."))
        for (host in hostCandidates) {
            pairResult = pairingClient.pair(host, pairingTarget.port, cleanCode)
            if (pairResult.isSuccess) break
        }

        if (pairResult.isFailure) {
            val msg = pairResult.exceptionOrNull()?.message
                ?: "Could not pair. Make sure the pairing code popup stayed open and try again."
            val err = PairingUiState.Error(msg)
            _state.value = err
            return@withContext err
        }

        _state.value = PairingUiState.Working("Connected! Setting up Device Owner…")
        // Allow adbd a moment to finalize the newly paired TLS key before connecting.
        delay(600)

        val connectTarget = when {
            manualConnectPort != null && manualConnectPort in 1..65535 ->
                AdbEndpoint("127.0.0.1", manualConnectPort, "manual")
            else -> {
                repeat(10) {
                    if (lastConnectEndpoint != null) return@repeat
                    delay(300)
                }
                lastConnectEndpoint
            }
        }

        if (connectTarget == null) {
            val err = PairingUiState.Error(
                "Paired successfully, but couldn't find the Wireless debugging connect port. Leave Wireless debugging ON and tap Retry.",
            )
            _state.value = err
            return@withContext err
        }

        val outcome = connectAndActivateOwner(appContext, keyStore, connectTarget)
        _state.value = outcome
        outcome
    }

    /**
     * Retries only the Device Owner step when already paired.
     */
    suspend fun retryDeviceOwnerOnly(context: Context): PairingUiState = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val lockManager = LockManager(appContext)
        if (lockManager.isDeviceOwner()) {
            val done = PairingUiState.DeviceOwnerReady
            _state.value = done
            return@withContext done
        }
        val connectTarget = lastConnectEndpoint
        if (connectTarget == null) {
            val err = PairingUiState.Error("Wireless debugging wasn't detected. Turn it ON and try again.")
            _state.value = err
            return@withContext err
        }
        _state.value = PairingUiState.Working("Checking accounts and activating setup…")
        val outcome = connectAndActivateOwner(appContext, AdbKeyStore(appContext), connectTarget)
        _state.value = outcome
        outcome
    }

    private fun connectAndActivateOwner(
        appContext: Context,
        keyStore: AdbKeyStore,
        connectTarget: AdbEndpoint,
    ): PairingUiState {
        val hosts = listOf("127.0.0.1", connectTarget.host).distinct()
        var lastException: Exception? = null

        for (host in hosts) {
            try {
                AdbShellClient(keyStore).use { shell ->
                    shell.connect(host, connectTarget.port)

                    val precheck = shell.inspectBlockingAccountsAndUsers()
                    val adminComponent = SteadyGuardAdminReceiver.flattenedName(appContext)
                    val result = shell.setDeviceOwner(adminComponent)

                    return when (result) {
                        is AdbShellClient.DeviceOwnerShellResult.Success -> {
                            // Verify & preview Private DNS right away (restrictions wait for final confirmation!).
                            shell.setPrivateDnsViaShell(LockManager.FAMILY_DNS_HOST)
                            PairingUiState.DeviceOwnerReady
                        }
                        is AdbShellClient.DeviceOwnerShellResult.BlockedByAccounts ->
                            PairingUiState.BlockedByAccountsOrUsers(
                                extraUsers = precheck.extraUsers,
                                accounts = precheck.accounts,
                                explanation = "Android still sees an account signed in. Remove all accounts listed below, then come back and tap Retry.",
                            )
                        is AdbShellClient.DeviceOwnerShellResult.BlockedByUsers ->
                            PairingUiState.BlockedByAccountsOrUsers(
                                extraUsers = precheck.extraUsers,
                                accounts = precheck.accounts,
                                explanation = "Android still sees an extra user or work profile. Remove it in Settings → System → Users (or Work profile), then tap Retry.",
                            )
                        is AdbShellClient.DeviceOwnerShellResult.Failed -> {
                            if (precheck.hasBlockers) {
                                PairingUiState.BlockedByAccountsOrUsers(
                                    extraUsers = precheck.extraUsers,
                                    accounts = precheck.accounts,
                                    explanation = "Remove the remaining accounts or extra profiles below before activating Device Owner.",
                                )
                            } else {
                                PairingUiState.Error(result.raw)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                lastException = e
            }
        }
        return PairingUiState.Error(
            "Couldn't connect to Wireless debugging: ${lastException?.message ?: "connection failed"}.",
        )
    }
}
