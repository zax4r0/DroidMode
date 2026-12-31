package dev.zax4r0.droidmode.features.freezer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import dev.zax4r0.droidmode.utils.ShizukuHelper

/**
 * Isolated per-user IPC helpers for toggling sidecar `activity-alias` launcher icons
 * via ContentProvider call, explicit broadcast, or scoped Porter shell commands.
 */
internal object SidecarIpcSync {
    private const val TAG = "SidecarIpcSync"
    private const val EXTRA_EXPECTED_USER_ID = "expected_user_id"

    fun buildSyncBroadcastCommand(userId: Int, packageName: String, frozen: Boolean): String {
        val sidecarPkg = SidecarBuilder.getSidecarPackage(userId)
        val action = SidecarBuilder.getSidecarAction(userId)
        val aliasClass = SidecarBuilder.getAliasClassName(packageName, userId)
        return "am broadcast --user $userId " +
            "-a $action " +
            "-n $sidecarPkg/${SidecarManifestPatcher.SIDECAR_RECEIVER_CLASS} " +
            "--es package $packageName " +
            "--es alias $aliasClass " +
            "--ez enabled $frozen " +
            "--ei $EXTRA_EXPECTED_USER_ID $userId " +
            "--include-stopped-packages"
    }

    fun buildCrossUserContentCallCommand(userId: Int, packageName: String, frozen: Boolean): String {
        val authority = SidecarBuilder.getSidecarAuthority(userId)
        val aliasClass = SidecarBuilder.getAliasClassName(packageName, userId)
        return "content call --user $userId " +
            "--uri content://$authority " +
            "--method set_state " +
            "--extra package:s:$packageName " +
            "--extra alias:s:$aliasClass " +
            "--extra enabled:b:$frozen " +
            "--extra $EXTRA_EXPECTED_USER_ID:i:$userId"
    }

    fun buildCrossUserBatchContentCallCommand(userId: Int, apps: List<FreezableApp>): String {
        val authority = SidecarBuilder.getSidecarAuthority(userId)
        val pairs = apps.joinToString(",") { "${it.packageName}=${if (it.isFrozen) 1 else 0}" }
        return "content call --user $userId " +
            "--uri content://$authority " +
            "--method set_all_states_csv " +
            "--extra pairs:s:$pairs " +
            "--extra $EXTRA_EXPECTED_USER_ID:i:$userId"
    }

    fun syncAliasState(
        context: Context,
        packageName: String,
        frozen: Boolean,
        targetUserId: Int
    ) {
        val appContext = context.applicationContext
        val isLocalUser = targetUserId == SidecarBuilder.currentUserId()

        if (isLocalUser) {
            if (!SidecarBuilder.isSidecarInstalled(appContext, targetUserId)) return
            syncAliasLocal(appContext, packageName, frozen, targetUserId)
            return
        }

        // Cross-profile sync (e.g. Personal u0 controlling Private Space u10 sidecar via Porter shell).
        if (!ShizukuHelper.hasPorterPermission()) return
        val out = ShizukuHelper.runCommandWithOutput(
            buildCrossUserContentCallCommand(targetUserId, packageName, frozen)
        )
        val ok = out?.contains("success=true", ignoreCase = true) == true
        if (!ok) {
            ShizukuHelper.runCommand(buildSyncBroadcastCommand(targetUserId, packageName, frozen))
        }
    }

    fun syncAllStates(
        context: Context,
        apps: List<FreezableApp>,
        targetUserId: Int
    ) {
        val appContext = context.applicationContext
        if (apps.isEmpty()) return

        if (targetUserId == SidecarBuilder.currentUserId()) {
            if (!SidecarBuilder.isSidecarInstalled(appContext, targetUserId)) return

            val authority = SidecarBuilder.getSidecarAuthority(targetUserId)
            var synced = false
            try {
                val extras = Bundle().apply {
                    putStringArray("packages", apps.map { it.packageName }.toTypedArray())
                    putBooleanArray("states", apps.map { it.isFrozen }.toBooleanArray())
                    putInt(EXTRA_EXPECTED_USER_ID, targetUserId)
                }
                val res = appContext.contentResolver.call(
                    Uri.parse("content://$authority"),
                    "set_all_states",
                    null,
                    extras
                )
                synced = res?.getBoolean("success", false) == true
            } catch (e: Throwable) {
                Log.w(TAG, "ContentProvider set_all_states failed for u$targetUserId: ${e.message}")
            }

            if (!synced) {
                for (app in apps) {
                    syncAliasState(appContext, app.packageName, app.isFrozen, targetUserId)
                }
            }
            return
        }

        if (!ShizukuHelper.hasPorterPermission()) return
        val out = ShizukuHelper.runCommandWithOutput(buildCrossUserBatchContentCallCommand(targetUserId, apps))
        val ok = out?.contains("success=true", ignoreCase = true) == true
        if (!ok) {
            for (app in apps) {
                syncAliasState(appContext, app.packageName, app.isFrozen, targetUserId)
            }
        }
    }

    private fun syncAliasLocal(
        appContext: Context,
        packageName: String,
        frozen: Boolean,
        userId: Int
    ) {
        val sidecarPkg = SidecarBuilder.getSidecarPackage(userId)
        val authority = SidecarBuilder.getSidecarAuthority(userId)
        val action = SidecarBuilder.getSidecarAction(userId)
        val aliasClass = SidecarBuilder.getAliasClassName(packageName, userId)
        var synced = false

        try {
            val extras = Bundle().apply {
                putString("package", packageName)
                putString("alias", aliasClass)
                putBoolean("enabled", frozen)
                putInt(EXTRA_EXPECTED_USER_ID, userId)
            }
            val res = appContext.contentResolver.call(
                Uri.parse("content://$authority"),
                "set_state",
                null,
                extras
            )
            synced = res?.getBoolean("success", false) == true
        } catch (e: Throwable) {
            Log.w(TAG, "ContentProvider sync failed for u$userId: ${e.message}")
        }

        if (!synced) {
            try {
                val intent = Intent(action).apply {
                    setPackage(sidecarPkg)
                    component = ComponentName(sidecarPkg, SidecarManifestPatcher.SIDECAR_RECEIVER_CLASS)
                    putExtra("package", packageName)
                    putExtra("alias", aliasClass)
                    putExtra("enabled", frozen)
                    putExtra(EXTRA_EXPECTED_USER_ID, userId)
                    addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                }
                appContext.sendBroadcast(intent)
            } catch (e: Throwable) {
                Log.w(TAG, "sendBroadcast sync failed for u$userId: ${e.message}")
            }
        }

        if (!synced && ShizukuHelper.hasPorterPermission()) {
            ShizukuHelper.runCommand(buildSyncBroadcastCommand(userId, packageName, frozen))
        }
    }
}
