package com.example.lock

import android.app.job.JobParameters
import android.app.job.JobService

/**
 * Periodic offline JobScheduler watchdog persisted across reboots.
 */
class LockExpiryJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        LockManager(this).tickAndExpireIfReady()
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}
