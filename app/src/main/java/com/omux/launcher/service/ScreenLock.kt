package com.omux.launcher.service

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.omux.launcher.R

/**
 * Device admin receiver whose only declared policy is `force-lock`.
 * Replaces the former AccessibilityService: banking apps (e.g. Nubank) flag
 * sideloaded apps that hold an active accessibility service.
 */
class ScreenLockAdminReceiver : DeviceAdminReceiver()

object ScreenLock {

    private fun component(context: Context) =
        ComponentName(context, ScreenLockAdminReceiver::class.java)

    private fun dpm(context: Context) =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    fun isEnabled(context: Context): Boolean =
        dpm(context).isAdminActive(component(context))

    fun lockScreen(context: Context): Boolean {
        if (!isEnabled(context)) return false
        return runCatching { dpm(context).lockNow() }.isSuccess
    }

    fun requestAdmin(context: Context) {
        runCatching {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    context.getString(R.string.device_admin_description)
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /** Lets the user revoke the permission before uninstalling. */
    fun removeAdmin(context: Context) {
        runCatching { dpm(context).removeActiveAdmin(component(context)) }
    }
}
