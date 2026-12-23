package com.example.adb

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service hosting the Direct Reply notification so the user can enter the
 * 6-digit Wireless Debugging pairing code WITHOUT dismissing the Android pairing dialog.
 */
class AdbPairingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var discovery: AdbMdnsDiscovery

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        discovery = AdbMdnsDiscovery(this)
        discovery.start()
        AdbPairingCoordinator.onDiscoveryStarted()

        val initialNotif = buildNotification(
            text = getString(R.string.notif_pairing_waiting),
            includeReplyAction = true,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                initialNotif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotif)
        }

        scope.launch {
            discovery.pairingEndpoint.collect { endpoint ->
                AdbPairingCoordinator.onPairingEndpointChanged(endpoint)
                if (endpoint != null) {
                    updateNotification(
                        text = getString(R.string.notif_pairing_found),
                        includeReplyAction = true,
                    )
                }
            }
        }
        scope.launch {
            discovery.connectEndpoint.collect { endpoint ->
                AdbPairingCoordinator.onConnectEndpointChanged(endpoint)
            }
        }
        scope.launch {
            combine(AdbPairingCoordinator.state, discovery.pairingEndpoint) { state, _ -> state }
                .collect { state ->
                    when (state) {
                        is PairingUiState.Working ->
                            updateNotification(state.statusMessage, includeReplyAction = false)
                        is PairingUiState.DeviceOwnerReady -> {
                            updateNotification(
                                getString(R.string.notif_pairing_success),
                                includeReplyAction = false,
                            )
                            // Stop discovery once Device Owner is active.
                            discovery.stop()
                            stopSelf()
                        }
                        is PairingUiState.Error ->
                            updateNotification(
                                getString(R.string.notif_pairing_error_prefix, state.message),
                                includeReplyAction = true,
                            )
                        is PairingUiState.BlockedByAccountsOrUsers ->
                            updateNotification(state.explanation, includeReplyAction = false)
                        else -> Unit
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            discovery.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        discovery.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_pairing_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.channel_pairing_desc)
            }
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String, includeReplyAction: Boolean) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        try {
            nm.notify(NOTIFICATION_ID, buildNotification(text, includeReplyAction))
        } catch (_: SecurityException) {
        }
    }

    private fun buildNotification(text: String, includeReplyAction: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            5101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notif_pairing_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)

        if (includeReplyAction) {
            val remoteInput = RemoteInput.Builder(PairingCodeReceiver.KEY_PAIRING_CODE)
                .setLabel(getString(R.string.notif_pairing_reply_label))
                .build()

            val replyIntent = Intent(this, PairingCodeReceiver::class.java).apply {
                action = PairingCodeReceiver.ACTION_SUBMIT_CODE
            }
            val replyPending = PendingIntent.getBroadcast(
                this,
                5102,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            val action = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                getString(R.string.notif_pairing_action),
                replyPending,
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(false)
                .build()
            builder.addAction(action)
        }

        return builder.build()
    }

    companion object {
        const val CHANNEL_ID = "steadyguard_wireless_pairing"
        const val NOTIFICATION_ID = 5100
        const val ACTION_START = "com.example.action.START_PAIRING_SERVICE"
        const val ACTION_STOP = "com.example.action.STOP_PAIRING_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, AdbPairingService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AdbPairingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
