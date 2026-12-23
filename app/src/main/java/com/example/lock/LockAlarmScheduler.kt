package com.example.lock

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock

/**
 * Schedules both an AlarmManager wakeup (using ELAPSED_REALTIME_WAKEUP so date changes
 * never affect it) and a persisted JobScheduler heartbeat so lock expiry runs reliably
 * offline and across restarts even if the user never reopens SteadyGuard.
 */
object LockAlarmScheduler {

    const val ACTION_CHECK_LOCK_EXPIRY = "com.example.action.CHECK_LOCK_EXPIRY"
    private const val ALARM_REQUEST_CODE = 4401
    private const val JOB_ID = 4402
    private const val CHECKPOINT_INTERVAL_MS = 15L * 60L * 1000L

    fun scheduleNextCheck(context: Context, remainingMs: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pendingIntent = buildPendingIntent(context)

        // Schedule next monotonic wakeup: either at exact remaining time (for short tests
        // or final stretch) or every 15 minutes to persist checkpoints safely.
        val delayMs = remainingMs.coerceIn(5_000L, CHECKPOINT_INTERVAL_MS)
        val triggerAtElapsed = SystemClock.elapsedRealtime() + delayMs

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent,
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent,
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsed,
                pendingIntent,
            )
        }

        // Also register a persisted periodic JobScheduler watchdog across reboots.
        val scheduler = context.getSystemService(JobScheduler::class.java)
        val jobInfo = JobInfo.Builder(
            JOB_ID,
            ComponentName(context, LockExpiryJobService::class.java),
        )
            .setPeriodic(CHECKPOINT_INTERVAL_MS)
            .setPersisted(true)
            .build()
        scheduler?.schedule(jobInfo)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager?.cancel(buildPendingIntent(context))
        val scheduler = context.getSystemService(JobScheduler::class.java)
        scheduler?.cancel(JOB_ID)
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, LockBootReceiver::class.java).apply {
            action = ACTION_CHECK_LOCK_EXPIRY
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
