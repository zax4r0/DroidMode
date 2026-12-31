package dev.zax4r0.droidmode.features.freezer

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import com.android.apksig.ApkSigner
import com.reandroid.apk.ApkModule
import com.reandroid.archive.ByteInputSource
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

object SidecarBuilder {
    private const val TAG = "SidecarBuilder"

    /** Legacy single-package sidecar shared across profiles in older DroidMode versions. */
    const val LEGACY_SIDECAR_PACKAGE = "dev.zax4r0.droidmode.sidecar"

    private const val SIDECAR_TRAMPOLINE_CLASS = "$LEGACY_SIDECAR_PACKAGE.TrampolineActivity"
    private const val SIDECAR_PROVIDER_CLASS = "$LEGACY_SIDECAR_PACKAGE.SidecarProvider"
    private const val SIDECAR_RECEIVER_CLASS = "$LEGACY_SIDECAR_PACKAGE.SidecarReceiver"
    private const val EXTRA_EXPECTED_USER_ID = "expected_user_id"

    private const val ATTR_LABEL = 0x01010001
    private const val ATTR_ICON = 0x01010002
    private const val ATTR_NAME = 0x01010003
    private const val ATTR_ENABLED = 0x0101000e
    private const val ATTR_EXPORTED = 0x01010010
    private const val ATTR_AUTHORITIES = 0x01010018
    private const val ATTR_VALUE = 0x01010024
    private const val ATTR_TARGET_ACTIVITY = 0x01010202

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
    ): Int {
        val sidecarPkg = getSidecarPackage(userId)
        val authority = getSidecarAuthority(userId)
        val action = getSidecarAction(userId)

        @Suppress("DEPRECATION")
        val manifest = module.androidManifestBlock
        manifest.packageName = sidecarPkg
        val appElement = manifest.applicationElement

        // Keep compiled DEX class names fully-qualified under LEGACY_SIDECAR_PACKAGE
        // even after rewriting the manifest package name to dev.zax4r0.droidmode.sidecar.u<userId>.
        for (activity in appElement.listElements("activity")) {
            val nameAttr = activity.searchAttributeByResourceId(ATTR_NAME)
            val currentName = nameAttr?.valueAsString
            if (currentName == ".TrampolineActivity" || currentName == SIDECAR_TRAMPOLINE_CLASS) {
                activity.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(SIDECAR_TRAMPOLINE_CLASS)
            }
        }
        for (provider in appElement.listElements("provider")) {
            val nameAttr = provider.searchAttributeByResourceId(ATTR_NAME)
            val currentName = nameAttr?.valueAsString
            if (currentName == ".SidecarProvider" || currentName == SIDECAR_PROVIDER_CLASS) {
                provider.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(SIDECAR_PROVIDER_CLASS)
            }
            provider.getOrCreateAndroidAttribute("authorities", ATTR_AUTHORITIES).setValueAsString(authority)
        }
        for (receiver in appElement.listElements("receiver")) {
            val nameAttr = receiver.searchAttributeByResourceId(ATTR_NAME)
            val currentName = nameAttr?.valueAsString
            if (currentName == ".SidecarReceiver" || currentName == SIDECAR_RECEIVER_CLASS) {
                receiver.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(SIDECAR_RECEIVER_CLASS)
            }
            for (filter in receiver.listElements("intent-filter")) {
                for (actionElem in filter.listElements("action")) {
                    actionElem.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(action)
                }
            }
        }

        // Remove existing activity-alias elements so we rebuild cleanly
        appElement.removeElementsIf { it.name == "activity-alias" }

        val tableBlock = module.tableBlock
        val pkgBlock = tableBlock.getPackageBlockById(0x7f)?.apply { name = sidecarPkg }
            ?: tableBlock.getOrCreatePackage(0x7f, sidecarPkg)

        var count = 0
        for (app in apps) {
            val sanitized = sanitizePackageName(app.packageName)
            val drawablePath = "res/drawable-nodpi/ic_$sanitized.png"
            val pngBytes = iconBytesProvider(app.packageName)

            // Add image to APK
            module.add(ByteInputSource(pngBytes, drawablePath))

            // Add drawable resource entry
            val entry = pkgBlock.getOrCreate("", "drawable", "ic_$sanitized")
            entry.setValueAsString(drawablePath)
            val resId = entry.getResourceId()

            // Add activity-alias
            val alias = appElement.newElement("activity-alias")
            alias.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(getAliasName(app.packageName))
            alias.getOrCreateAndroidAttribute("targetActivity", ATTR_TARGET_ACTIVITY)
                .setValueAsString(SIDECAR_TRAMPOLINE_CLASS)
            alias.getOrCreateAndroidAttribute("label", ATTR_LABEL).setValueAsString(app.label)
            alias.getOrCreateAndroidAttribute("icon", ATTR_ICON).setValueAsResourceId(resId)
            alias.getOrCreateAndroidAttribute("exported", ATTR_EXPORTED).setValueAsBoolean(true)
            // Initial enabled state: enabled if currently frozen, disabled if unfrozen
            alias.getOrCreateAndroidAttribute("enabled", ATTR_ENABLED).setValueAsBoolean(app.isFrozen)

            val filter = alias.newElement("intent-filter")
            val filterAction = filter.newElement("action")
            filterAction.getOrCreateAndroidAttribute("name", ATTR_NAME)
                .setValueAsString("android.intent.action.MAIN")
            val cat = filter.newElement("category")
            cat.getOrCreateAndroidAttribute("name", ATTR_NAME)
                .setValueAsString("android.intent.category.LAUNCHER")

            // meta-data for target_package and profile_user_id
            val meta = alias.newElement("meta-data")
            meta.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString("target_package")
            meta.getOrCreateAndroidAttribute("value", ATTR_VALUE).setValueAsString(app.packageName)

            val userMeta = alias.newElement("meta-data")
            userMeta.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString("profile_user_id")
            userMeta.getOrCreateAndroidAttribute("value", ATTR_VALUE).setValueAsString(userId.toString())

            count++
        }

        return count
    }

    suspend fun buildAndInstallSidecar(
        context: Context,
        apps: List<FreezableApp>,
        targetUserId: Int = currentUserId()
    ): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val pm = appContext.packageManager
                val userId = targetUserId
                val isLocalUser = userId == currentUserId()
                val apkPathByPkg = apps.associate { it.packageName to it.apkPath }

                if (!ShizukuHelper.hasPorterPermission()) {
                    return@withContext Result.failure(IllegalStateException("Porter permission required"))
                }

                // 1. Copy sidecar_template.apk from assets to cache
                val templateFile = File(appContext.cacheDir, "sidecar_template_u$userId.apk")
                appContext.assets.open("sidecar_template.apk").use { input ->
                    FileOutputStream(templateFile).use { output -> input.copyTo(output) }
                }

                // 2. Load APK module and configure per-user isolated manifest + icons
                val module = ApkModule.loadApkFile(templateFile)
                val count = configureSidecarModule(module, userId, apps) { pkgName ->
                    val iconDrawable = if (isLocalUser) {
                        runCatching { pm.getApplicationIcon(pkgName) }.getOrNull()
                    } else {
                        val apkPath = apkPathByPkg[pkgName]
                            ?: resolveApkPathForUser(pkgName, userId)
                        loadDrawableFromApk(pm, apkPath)
                            ?: runCatching { pm.getApplicationIcon(pkgName) }.getOrNull()
                    }
                    val greyBitmap = if (iconDrawable != null) {
                        toGrayscale(drawableToBitmap(iconDrawable))
                    } else {
                        Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                    }
                    ByteArrayOutputStream().use { bos ->
                        greyBitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
                        bos.toByteArray()
                    }
                }

                // 3. Write unaligned APK
                val unalignedFile = File(appContext.cacheDir, "sidecar_u${userId}_unaligned.apk")
                if (unalignedFile.exists()) unalignedFile.delete()
                module.writeApk(unalignedFile)

                // 4. Sign APK with bundled keystore
                val signedFile = File(appContext.cacheDir, "sidecar_u${userId}_signed.apk")
                if (signedFile.exists()) signedFile.delete()

                val ks = KeyStore.getInstance("PKCS12")
                appContext.assets.open("sidecar.p12").use { ks.load(it, "droidmode".toCharArray()) }
                val privateKey = ks.getKey("sidecar", "droidmode".toCharArray()) as PrivateKey
                val cert = ks.getCertificate("sidecar") as X509Certificate

                @Suppress("DEPRECATION")
                val signerConfig = ApkSigner.SignerConfig.Builder("sidecar", privateKey, listOf(cert)).build()
                ApkSigner.Builder(listOf(signerConfig))
                    .setInputApk(unalignedFile)
                    .setOutputApk(signedFile)
                    .setV1SigningEnabled(true)
                    .setV2SigningEnabled(true)
                    .build()
                    .sign()

                // 5. Install strictly for the target profile/user via Porter stream
                val (installSuccess, installMessage) = ShizukuHelper.installApk(signedFile, userId)
                if (!installSuccess) {
                    return@withContext Result.failure(Exception("Porter install failed: $installMessage"))
                }

                // 6. Remove legacy shared sidecar from THIS target profile only (never affects other profiles)
                if (isLegacySidecarInstalled(appContext, userId)) {
                    ShizukuHelper.uninstallPackage(LEGACY_SIDECAR_PACKAGE, userId)
                }

                // 7. Sync enabled states for each component via isolated Sidecar IPC
                syncAllStates(appContext, apps, userId)

                // Clean temporary APKs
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

    internal fun buildSyncBroadcastCommand(userId: Int, packageName: String, frozen: Boolean): String {
        val sidecarPkg = getSidecarPackage(userId)
        val action = getSidecarAction(userId)
        val aliasClass = getAliasClassName(packageName, userId)
        return "am broadcast --user $userId " +
            "-a $action " +
            "-n $sidecarPkg/$SIDECAR_RECEIVER_CLASS " +
            "--es package $packageName " +
            "--es alias $aliasClass " +
            "--ez enabled $frozen " +
            "--ei $EXTRA_EXPECTED_USER_ID $userId " +
            "--include-stopped-packages"
    }

    internal fun buildCrossUserContentCallCommand(userId: Int, packageName: String, frozen: Boolean): String {
        val authority = getSidecarAuthority(userId)
        val aliasClass = getAliasClassName(packageName, userId)
        return "content call --user $userId " +
            "--uri content://$authority " +
            "--method set_state " +
            "--extra package:s:$packageName " +
            "--extra alias:s:$aliasClass " +
            "--extra enabled:b:$frozen " +
            "--extra $EXTRA_EXPECTED_USER_ID:i:$userId"
    }

    internal fun buildCrossUserBatchContentCallCommand(userId: Int, apps: List<FreezableApp>): String {
        val authority = getSidecarAuthority(userId)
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
        targetUserId: Int = currentUserId()
    ) {
        val appContext = context.applicationContext
        val userId = targetUserId
        val isLocalUser = userId == currentUserId()

        if (isLocalUser) {
            if (!isSidecarInstalled(appContext, userId)) return

            val sidecarPkg = getSidecarPackage(userId)
            val authority = getSidecarAuthority(userId)
            val action = getSidecarAction(userId)
            val aliasClass = getAliasClassName(packageName, userId)
            var synced = false

            // 1. Synchronous ContentProvider IPC (strictly within the calling user)
            try {
                val extras = android.os.Bundle().apply {
                    putString("package", packageName)
                    putString("alias", aliasClass)
                    putBoolean("enabled", frozen)
                    putInt(EXTRA_EXPECTED_USER_ID, userId)
                }
                val res = appContext.contentResolver.call(
                    android.net.Uri.parse("content://$authority"),
                    "set_state",
                    null,
                    extras
                )
                if (res?.getBoolean("success", false) == true) {
                    synced = true
                }
            } catch (e: Throwable) {
                Log.w(TAG, "ContentProvider sync failed for u$userId: ${e.message}")
            }

            // 2. Explicit local Broadcast fallback (strictly within the calling user)
            if (!synced) {
                try {
                    val intent = android.content.Intent(action).apply {
                        setPackage(sidecarPkg)
                        component = android.content.ComponentName(sidecarPkg, SIDECAR_RECEIVER_CLASS)
                        putExtra("package", packageName)
                        putExtra("alias", aliasClass)
                        putExtra("enabled", frozen)
                        putExtra(EXTRA_EXPECTED_USER_ID, userId)
                        addFlags(android.content.Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                    }
                    appContext.sendBroadcast(intent)
                } catch (e: Throwable) {
                    Log.w(TAG, "sendBroadcast sync failed for u$userId: ${e.message}")
                }
            }

            // 3. Fallback: Shell am broadcast strictly scoped with --user $userId
            if (!synced && ShizukuHelper.hasPorterPermission()) {
                ShizukuHelper.runCommand(buildSyncBroadcastCommand(userId, packageName, frozen))
            }
            return
        }

        // Cross-profile sync (e.g. Personal u0 controlling Private Space u10 sidecar via Porter shell)
        if (!ShizukuHelper.hasPorterPermission()) return
        val out = ShizukuHelper.runCommandWithOutput(
            buildCrossUserContentCallCommand(userId, packageName, frozen)
        )
        val ok = out?.contains("success=true", ignoreCase = true) == true
        if (!ok) {
            ShizukuHelper.runCommand(buildSyncBroadcastCommand(userId, packageName, frozen))
        }
    }

    fun syncAllStates(
        context: Context,
        apps: List<FreezableApp>,
        targetUserId: Int = currentUserId()
    ) {
        val appContext = context.applicationContext
        val userId = targetUserId
        if (apps.isEmpty()) return

        if (userId == currentUserId()) {
            if (!isSidecarInstalled(appContext, userId)) return

            val authority = getSidecarAuthority(userId)
            var synced = false
            try {
                val pkgs = apps.map { it.packageName }.toTypedArray()
                val states = apps.map { it.isFrozen }.toBooleanArray()
                val extras = android.os.Bundle().apply {
                    putStringArray("packages", pkgs)
                    putBooleanArray("states", states)
                    putInt(EXTRA_EXPECTED_USER_ID, userId)
                }
                val res = appContext.contentResolver.call(
                    android.net.Uri.parse("content://$authority"),
                    "set_all_states",
                    null,
                    extras
                )
                if (res?.getBoolean("success", false) == true) {
                    synced = true
                }
            } catch (e: Throwable) {
                Log.w(TAG, "ContentProvider set_all_states failed for u$userId: ${e.message}")
            }

            if (!synced) {
                for (app in apps) {
                    syncAliasState(appContext, app.packageName, app.isFrozen, userId)
                }
            }
            return
        }

        // Cross-profile batch sync in a single shell call via set_all_states_csv
        if (!ShizukuHelper.hasPorterPermission()) return
        val out = ShizukuHelper.runCommandWithOutput(buildCrossUserBatchContentCallCommand(userId, apps))
        val ok = out?.contains("success=true", ignoreCase = true) == true
        if (!ok) {
            for (app in apps) {
                syncAliasState(appContext, app.packageName, app.isFrozen, userId)
            }
        }
    }

    private fun resolveApkPathForUser(packageName: String, userId: Int): String? {
        val out = ShizukuHelper.runCommandWithOutput("pm path --user $userId '$packageName'") ?: return null
        return out.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("package:") }
            ?.removePrefix("package:")
    }

    @Suppress("DEPRECATION")
    internal fun loadDrawableFromApk(pm: PackageManager, apkPath: String?): Drawable? {
        if (apkPath.isNullOrBlank()) return null
        return runCatching {
            val archive = pm.getPackageArchiveInfo(apkPath, 0) ?: return null
            val appInfo = archive.applicationInfo ?: return null
            appInfo.sourceDir = apkPath
            appInfo.publicSourceDir = apkPath
            appInfo.loadIcon(pm)
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun toGrayscale(src: Bitmap): Bitmap {
        val dest = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dest)
        val paint = Paint()
        val matrix = ColorMatrix().apply { setSaturation(0f) }
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return dest
    }
}
