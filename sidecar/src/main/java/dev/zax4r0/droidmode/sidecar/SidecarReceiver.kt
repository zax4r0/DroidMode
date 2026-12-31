package dev.zax4r0.droidmode.sidecar

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.util.Log

class SidecarReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val expectedAction = "${context.packageName}.SET_STATE"
        if (intent.action != expectedAction) return

        val myUserId = Process.myUid() / 100_000
        if (intent.hasExtra(EXTRA_EXPECTED_USER_ID)) {
            val expectedUserId = intent.getIntExtra(EXTRA_EXPECTED_USER_ID, -1)
            if (expectedUserId != myUserId) {
                Log.w(TAG, "Ignoring broadcast for user $expectedUserId in user $myUserId (${context.packageName})")
                return
            }
        }

        val targetPkg = intent.getStringExtra(EXTRA_PACKAGE)
        val alias = intent.getStringExtra(EXTRA_ALIAS)
            ?: targetPkg?.let { "${context.packageName}.Alias_${it.replace('.', '_')}" }
            ?: return

        val enabled = intent.getBooleanExtra(EXTRA_ENABLED, false)
        val newState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        val comp = ComponentName(context.packageName, alias)
        try {
            context.packageManager.setComponentEnabledSetting(
                comp,
                newState,
                PackageManager.DONT_KILL_APP
            )
            Log.d(TAG, "SidecarReceiver(${context.packageName}) set $alias -> $newState")
        } catch (e: Exception) {
            Log.e(TAG, "SidecarReceiver failed for $alias in ${context.packageName}", e)
        }
    }

    companion object {
        private const val TAG = "SidecarReceiver"
        const val EXTRA_PACKAGE = "package"
        const val EXTRA_ALIAS = "alias"
        const val EXTRA_ENABLED = "enabled"
        const val EXTRA_EXPECTED_USER_ID = "expected_user_id"
    }
}
