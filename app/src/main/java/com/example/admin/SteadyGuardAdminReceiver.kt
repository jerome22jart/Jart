package com.example.admin

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Device Admin / Device Owner receiver for SteadyGuard.
 *
 * Notice what this receiver intentionally omits:
 * - No remote command handler
 * - No early-disable password or bypass
 * - No blocking of calls, emergency calls, system updates, or factory reset
 */
class SteadyGuardAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "SteadyGuard stays active until your chosen timer ends, then removes itself automatically."
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, SteadyGuardAdminReceiver::class.java)

        fun flattenedName(context: Context): String =
            componentName(context).flattenToShortString()
    }
}
