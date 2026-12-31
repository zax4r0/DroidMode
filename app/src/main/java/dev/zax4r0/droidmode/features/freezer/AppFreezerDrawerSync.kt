package dev.zax4r0.droidmode.features.freezer

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import dev.zax4r0.droidmode.features.widgets.DroidModeWidgetsUpdater
import dev.zax4r0.droidmode.utils.ShizukuHelper
import java.util.concurrent.ConcurrentHashMap

/**
 * Handles cross-profile icon/label caching and sidecar/widget/bridge synchronization
 * after freeze state changes in [AppFreezerController].
 */
internal object AppFreezerDrawerSync {
    // In-memory cache avoids re-parsing cross-profile APKs during LazyColumn scrolling.
    private val iconCache = ConcurrentHashMap<String, Bitmap>()
    private val labelCache = ConcurrentHashMap<String, String>()

    fun cachedLabel(userId: Int, packageName: String): String? =
        labelCache["$userId:$packageName"]

    fun resolveAndCacheLabel(context: Context, userId: Int, packageName: String, apkPath: String?): String {
        val cacheKey = "$userId:$packageName"
        return labelCache[cacheKey] ?: AppFreezerShellOps
            .resolveLabelFromApk(context.packageManager, apkPath, packageName)
            .also { labelCache[cacheKey] = it }
    }

    fun loadAppIconBitmap(context: Context, app: FreezableApp): Bitmap? {
        val cacheKey = "${app.userId}:${app.packageName}"
        iconCache[cacheKey]?.let { return it }
        val pm = context.applicationContext.packageManager
        val drawable = if (app.userId == ShizukuHelper.currentUserId()) {
            runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        } else {
            SidecarBuilder.loadDrawableFromApk(pm, app.apkPath)
                ?: runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        } ?: return null
        val bmp = runCatching { drawable.toBitmap(96, 96) }.getOrNull() ?: return null
        iconCache[cacheKey] = bmp
        return bmp
    }

    fun syncAfterSingleChange(
        context: Context,
        packageName: String,
        frozen: Boolean,
        targetUserId: Int,
        isLocalUser: Boolean,
        privateSpaceSidecarInstalled: Boolean
    ) {
        if (isLocalUser) {
            if (SidecarBuilder.isSidecarInstalled(context, targetUserId)) {
                SidecarBuilder.syncAliasState(context, packageName, frozen, targetUserId)
            }
            DroidModeWidgetsUpdater.updateAll(context.applicationContext)
        } else if (privateSpaceSidecarInstalled || SidecarBuilder.isSidecarInstalled(context, targetUserId)) {
            SidecarBuilder.syncAliasState(context, packageName, frozen, targetUserId)
        }
    }

    fun syncSelectedStates(context: Context, updatedList: List<FreezableApp>, targetUserId: Int) {
        if (SidecarBuilder.isSidecarInstalled(context, targetUserId)) {
            SidecarBuilder.syncAllStates(context, updatedList.filter { it.isSelected }, targetUserId)
        }
    }
}
