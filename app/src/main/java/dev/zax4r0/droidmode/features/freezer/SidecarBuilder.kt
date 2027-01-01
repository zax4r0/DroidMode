package dev.zax4r0.droidmode.features.freezer

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.Log
import com.reandroid.apk.ApkModule
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Orchestrates synthesis, signing, per-profile installation, cleanup, and state sync
 * for Freezer Sidecar APKs. Manifest patching lives in [SidecarManifestPatcher] and
 * IPC sync lives in [SidecarIpcSync].
 */
object SidecarBuilder {
    private const val TAG = "SidecarBuilder"

    /** Legacy single-package sidecar shared across profiles in older DroidMode versions. */
    const val LEGACY_SIDECAR_PACKAGE = "dev.zax4r0.droidmode.sidecar"

    /** Must match `versionCode` in `sidecar/build.gradle.kts` so outdated sidecars auto-upgrade. */
    const val SIDECAR_TEMPLATE_VERSION = 2

    private val upgradingUsers = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()

    fun currentUserId(): Int = ShizukuHelper.currentUserId()

    /**
     * Each Android user/profile (Personal u0, Work Profile u10, Private Space u11+, etc.) gets
     * its own isolated sidecar package name so PackageManager never shares one APK across profiles.
     */
    fun getSidecarPackage(userId: Int = currentUserId()): String =
        "$LEGACY_SIDECAR_PACKAGE.u$userId"

    fun getSidecarAuthority(userId: Int = currentUserId()): String =
        "${getSidecarPackage(userId)}.provider"

    fun getSidecarAction(userId: Int = currentUserId()): String =
        "${getSidecarPackage(userId)}.SET_STATE"

    fun isSidecarPackage(packageName: String): Boolean =
        packageName == LEGACY_SIDECAR_PACKAGE || packageName.startsWith("$LEGACY_SIDECAR_PACKAGE.")

    fun isSidecarInstalled(context: Context, userId: Int = currentUserId()): Boolean =
        isPackageInstalledForUser(context, getSidecarPackage(userId), userId)

    fun isLegacySidecarInstalled(context: Context, userId: Int = currentUserId()): Boolean =
        isPackageInstalledForUser(context, LEGACY_SIDECAR_PACKAGE, userId)

    internal fun parseVersionCodeFromDumpsys(output: String?): Int? {
        if (output.isNullOrBlank()) return null
        return Regex("""versionCode=(\d+)""").find(output)?.groupValues?.get(1)?.toIntOrNull()
    }

    fun getInstalledSidecarVersionCode(context: Context, userId: Int = currentUserId()): Int? {
        val pkg = getSidecarPackage(userId)
        if (userId == currentUserId()) {
            return runCatching {
                val info = context.packageManager.getPackageInfo(pkg, 0)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    info.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION")
                    info.versionCode
                }
            }.getOrNull()
        }
        if (!ShizukuHelper.hasPorterPermission()) return null
        val out = ShizukuHelper.runCommandWithOutput("dumpsys package '$pkg' | grep -m1 versionCode=")
        return parseVersionCodeFromDumpsys(out)
    }

    /**
     * Upgrades an already-installed sidecar APK when its `versionCode` is older than
     * [SIDECAR_TEMPLATE_VERSION] (e.g. pre-Drawer Bridge sidecars left over after an OTA update).
     */
    suspend fun upgradeSidecarIfOutdated(
        context: Context,
        apps: List<FreezableApp>,
        targetUserId: Int
    ): Boolean {
        if (apps.isEmpty() || !ShizukuHelper.hasPorterPermission()) return false
        val installedVersion = getInstalledSidecarVersionCode(context, targetUserId) ?: return false
        if (installedVersion >= SIDECAR_TEMPLATE_VERSION) return false
        if (!upgradingUsers.add(targetUserId)) return false
        return try {
            Log.i(TAG, "Auto-upgrading outdated sidecar for u$targetUserId (v$installedVersion -> v$SIDECAR_TEMPLATE_VERSION)")
            buildAndInstallSidecar(context, apps, targetUserId).isSuccess
        } finally {
            upgradingUsers.remove(targetUserId)
        }
    }

    internal fun isPackageInstalledForUser(
        context: Context,
        packageName: String,
        userId: Int = currentUserId()
    ): Boolean {
        if (userId == currentUserId()) {
            return runCatching {
                context.packageManager.getPackageInfo(packageName, 0) != null
            }.getOrDefault(false)
        }
        if (!ShizukuHelper.hasPorterPermission()) return false
        val out = ShizukuHelper.runCommandWithOutput("pm path --user $userId '$packageName'")
        return !out.isNullOrBlank() && out.contains("package:")
    }

    fun getProfileLabel(context: Context, userId: Int = currentUserId()): String {
        if (userId == currentUserId()) {
            return ProfileHelper.getProfileLabel(context, userId)
        }
        val ps = AppFreezerController.privateSpaceInfo.value
        if (ps != null && ps.userId == userId) {
            return ps.name.ifBlank { "Private Space" }
        }
        return "Profile u$userId"
    }

    fun sanitizePackageName(packageName: String): String =
        packageName.replace('.', '_')

    fun getAliasName(packageName: String): String =
        ".Alias_${sanitizePackageName(packageName)}"

    fun getAliasClassName(packageName: String, userId: Int = currentUserId()): String =
        "${getSidecarPackage(userId)}.Alias_${sanitizePackageName(packageName)}"

    fun getFullComponent(packageName: String, userId: Int = currentUserId()): String =
        "${getSidecarPackage(userId)}/${getAliasName(packageName)}"

    internal fun configureSidecarModule(
        module: ApkModule,
        userId: Int,
        apps: List<FreezableApp>,
        iconBytesProvider: (String) -> ByteArray
    ): Int = SidecarManifestPatcher.configureSidecarModule(module, userId, apps, iconBytesProvider)

    suspend fun buildAndInstallSidecar(
        context: Context,
        apps: List<FreezableApp>,
        targetUserId: Int = currentUserId()
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext
            val pm = appContext.packageManager
            val userId = targetUserId
            val isLocalUser = userId == currentUserId()
            val apkPathByPkg = apps.associate { it.packageName to it.apkPath }

            if (!ShizukuHelper.hasPorterPermission()) {
                return@withContext Result.failure(IllegalStateException("Porter permission required"))
            }

            val templateFile = File(appContext.cacheDir, "sidecar_template_u$userId.apk")
            appContext.assets.open("sidecar_template.apk").use { input ->
                FileOutputStream(templateFile).use { output -> input.copyTo(output) }
            }

            val module = ApkModule.loadApkFile(templateFile)
            val count = configureSidecarModule(module, userId, apps) { pkgName ->
                val iconDrawable = if (isLocalUser) {
                    runCatching { pm.getApplicationIcon(pkgName) }.getOrNull()
                } else {
                    val apkPath = apkPathByPkg[pkgName]
                        ?: SidecarManifestPatcher.resolveApkPathForUser(pkgName, userId)
                    loadDrawableFromApk(pm, apkPath)
                        ?: runCatching { pm.getApplicationIcon(pkgName) }.getOrNull()
                }
                val greyBitmap = if (iconDrawable != null) {
                    SidecarManifestPatcher.toGrayscale(SidecarManifestPatcher.drawableToBitmap(iconDrawable))
                } else {
                    Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                }
                ByteArrayOutputStream().use { bos ->
                    greyBitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
                    bos.toByteArray()
                }
            }

            val unalignedFile = File(appContext.cacheDir, "sidecar_u${userId}_unaligned.apk")
            if (unalignedFile.exists()) unalignedFile.delete()
            module.writeApk(unalignedFile)

            val signedFile = File(appContext.cacheDir, "sidecar_u${userId}_signed.apk")
            SidecarManifestPatcher.signSidecarApk(appContext, unalignedFile, signedFile)

            val (installSuccess, installMessage) = ShizukuHelper.installApk(signedFile, userId)
            if (!installSuccess) {
                return@withContext Result.failure(Exception("Porter install failed: $installMessage"))
            }

            // Remove legacy shared sidecar from this target profile only.
            if (isLegacySidecarInstalled(appContext, userId)) {
                ShizukuHelper.uninstallPackage(LEGACY_SIDECAR_PACKAGE, userId)
            }

            syncAllStates(appContext, apps, userId)

            templateFile.delete()
            unalignedFile.delete()
            signedFile.delete()

            if (!isLocalUser) {
                AppFreezerController.updatePrivateSpaceSidecarStatus(
                    installed = true,
                    legacyInstalled = false
                )
                PrivateSpaceBridgeService.syncServiceState(appContext)
            }

            Result.success(count)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to build and install sidecar for u$targetUserId", e)
            Result.failure(e)
        }
    }

    suspend fun uninstallSidecarForCurrentUser(context: Context): Boolean =
        uninstallSidecarForUser(context, currentUserId())

    suspend fun uninstallSidecarForUser(
        context: Context,
        targetUserId: Int = currentUserId()
    ): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (!ShizukuHelper.hasPorterPermission()) return@withContext false

        var removedAny = false
        if (isSidecarInstalled(appContext, targetUserId)) {
            val (ok, _) = ShizukuHelper.uninstallPackage(getSidecarPackage(targetUserId), targetUserId)
            if (ok) removedAny = true
        }
        if (isLegacySidecarInstalled(appContext, targetUserId)) {
            val (ok, _) = ShizukuHelper.uninstallPackage(LEGACY_SIDECAR_PACKAGE, targetUserId)
            if (ok) removedAny = true
        }
        if (targetUserId != currentUserId()) {
            AppFreezerController.updatePrivateSpaceSidecarStatus(
                installed = isSidecarInstalled(appContext, targetUserId),
                legacyInstalled = isLegacySidecarInstalled(appContext, targetUserId)
            )
            PrivateSpaceBridgeService.syncServiceState(appContext)
        }
        removedAny
    }

    /**
     * Automatically cleans up the old shared [LEGACY_SIDECAR_PACKAGE] in the target profile when
     * either the new isolated sidecar is already installed or this profile has no apps in the
     * freezer (prevents dummy icons from another profile leaking into Work/Private Space).
     */
    fun cleanupLegacySidecarIfNeeded(
        context: Context,
        hasSelectedApps: Boolean,
        targetUserId: Int = currentUserId()
    ) {
        val appContext = context.applicationContext
        if (!isLegacySidecarInstalled(appContext, targetUserId)) return
        if (!ShizukuHelper.hasPorterPermission()) return
        if (isSidecarInstalled(appContext, targetUserId) || !hasSelectedApps) {
            Log.i(TAG, "Cleaning up legacy shared sidecar for user $targetUserId")
            ShizukuHelper.uninstallPackage(LEGACY_SIDECAR_PACKAGE, targetUserId)
        }
    }

    internal fun buildSyncBroadcastCommand(userId: Int, packageName: String, frozen: Boolean): String =
        SidecarIpcSync.buildSyncBroadcastCommand(userId, packageName, frozen)

    internal fun buildCrossUserContentCallCommand(userId: Int, packageName: String, frozen: Boolean): String =
        SidecarIpcSync.buildCrossUserContentCallCommand(userId, packageName, frozen)

    internal fun buildCrossUserBatchContentCallCommand(userId: Int, apps: List<FreezableApp>): String =
        SidecarIpcSync.buildCrossUserBatchContentCallCommand(userId, apps)

    fun syncAliasState(
        context: Context,
        packageName: String,
        frozen: Boolean,
        targetUserId: Int = currentUserId()
    ) = SidecarIpcSync.syncAliasState(context, packageName, frozen, targetUserId)

    fun syncAllStates(
        context: Context,
        apps: List<FreezableApp>,
        targetUserId: Int = currentUserId()
    ) = SidecarIpcSync.syncAllStates(context, apps, targetUserId)

    internal fun loadDrawableFromApk(pm: PackageManager, apkPath: String?): Drawable? =
        SidecarManifestPatcher.loadDrawableFromApk(pm, apkPath)
}
