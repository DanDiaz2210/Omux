package com.omux.launcher.service

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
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

    /**
     * ACTION_ADD_DEVICE_ADMIN must be started with startActivityForResult (without
     * FLAG_ACTIVITY_NEW_TASK); otherwise Android's DeviceAdminAdd closes immediately
     * because getCallingActivity() is null.
     */
    fun createAddAdminIntent(context: Context): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_description)
            )
        }

    fun openSecuritySettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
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
