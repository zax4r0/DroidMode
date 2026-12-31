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
import com.android.apksig.ApkSigner
import com.reandroid.apk.ApkModule
import com.reandroid.archive.ByteInputSource
import dev.zax4r0.droidmode.utils.ShizukuHelper
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

/**
 * Rewrites the template sidecar APK manifest, injects grayscale launcher icons,
 * and signs the synthesized APK for per-profile installation.
 */
internal object SidecarManifestPatcher {
    private const val SIDECAR_TRAMPOLINE_CLASS = "${SidecarBuilder.LEGACY_SIDECAR_PACKAGE}.TrampolineActivity"
    private const val SIDECAR_PROVIDER_CLASS = "${SidecarBuilder.LEGACY_SIDECAR_PACKAGE}.SidecarProvider"
    const val SIDECAR_RECEIVER_CLASS = "${SidecarBuilder.LEGACY_SIDECAR_PACKAGE}.SidecarReceiver"

    private const val ATTR_LABEL = 0x01010001
    private const val ATTR_ICON = 0x01010002
    private const val ATTR_NAME = 0x01010003
    private const val ATTR_ENABLED = 0x0101000e
    private const val ATTR_EXPORTED = 0x01010010
    private const val ATTR_AUTHORITIES = 0x01010018
    private const val ATTR_VALUE = 0x01010024
    private const val ATTR_TARGET_ACTIVITY = 0x01010202

    fun configureSidecarModule(
        module: ApkModule,
        userId: Int,
        apps: List<FreezableApp>,
        iconBytesProvider: (String) -> ByteArray
    ): Int {
        val sidecarPkg = SidecarBuilder.getSidecarPackage(userId)
        val authority = SidecarBuilder.getSidecarAuthority(userId)
        val action = SidecarBuilder.getSidecarAction(userId)

        // Required by ARSCLib 1.4.x to access the binary manifest block.
        @Suppress("DEPRECATION")
        val manifest = module.androidManifestBlock
        manifest.packageName = sidecarPkg
        val appElement = manifest.applicationElement

        // Keep compiled DEX class names fully-qualified under LEGACY_SIDECAR_PACKAGE
        // even after rewriting the manifest package name to dev.zax4r0.droidmode.sidecar.u<userId>.
        for (activity in appElement.listElements("activity")) {
            val currentName = activity.searchAttributeByResourceId(ATTR_NAME)?.valueAsString
            if (currentName == ".TrampolineActivity" || currentName == SIDECAR_TRAMPOLINE_CLASS) {
                activity.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(SIDECAR_TRAMPOLINE_CLASS)
            }
        }
        for (provider in appElement.listElements("provider")) {
            val currentName = provider.searchAttributeByResourceId(ATTR_NAME)?.valueAsString
            if (currentName == ".SidecarProvider" || currentName == SIDECAR_PROVIDER_CLASS) {
                provider.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(SIDECAR_PROVIDER_CLASS)
            }
            provider.getOrCreateAndroidAttribute("authorities", ATTR_AUTHORITIES).setValueAsString(authority)
        }
        for (receiver in appElement.listElements("receiver")) {
            val currentName = receiver.searchAttributeByResourceId(ATTR_NAME)?.valueAsString
            if (currentName == ".SidecarReceiver" || currentName == SIDECAR_RECEIVER_CLASS) {
                receiver.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(SIDECAR_RECEIVER_CLASS)
            }
            for (filter in receiver.listElements("intent-filter")) {
                for (actionElem in filter.listElements("action")) {
                    actionElem.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(action)
                }
            }
        }

        // Remove existing activity-alias elements so we rebuild cleanly.
        appElement.removeElementsIf { it.name == "activity-alias" }

        val tableBlock = module.tableBlock
        val pkgBlock = tableBlock.getPackageBlockById(0x7f)?.apply { name = sidecarPkg }
            ?: tableBlock.getOrCreatePackage(0x7f, sidecarPkg)

        var count = 0
        for (app in apps) {
            val sanitized = SidecarBuilder.sanitizePackageName(app.packageName)
            val drawablePath = "res/drawable-nodpi/ic_$sanitized.png"
            module.add(ByteInputSource(iconBytesProvider(app.packageName), drawablePath))

            val entry = pkgBlock.getOrCreate("", "drawable", "ic_$sanitized")
            entry.setValueAsString(drawablePath)
            val resId = entry.getResourceId()

            val alias = appElement.newElement("activity-alias")
            alias.getOrCreateAndroidAttribute("name", ATTR_NAME).setValueAsString(SidecarBuilder.getAliasName(app.packageName))
            alias.getOrCreateAndroidAttribute("targetActivity", ATTR_TARGET_ACTIVITY)
                .setValueAsString(SIDECAR_TRAMPOLINE_CLASS)
            alias.getOrCreateAndroidAttribute("label", ATTR_LABEL).setValueAsString(app.label)
            alias.getOrCreateAndroidAttribute("icon", ATTR_ICON).setValueAsResourceId(resId)
            alias.getOrCreateAndroidAttribute("exported", ATTR_EXPORTED).setValueAsBoolean(true)
            // Initial state: alias is visible only while the target app is frozen.
            alias.getOrCreateAndroidAttribute("enabled", ATTR_ENABLED).setValueAsBoolean(app.isFrozen)

            val filter = alias.newElement("intent-filter")
            filter.newElement("action").getOrCreateAndroidAttribute("name", ATTR_NAME)
                .setValueAsString("android.intent.action.MAIN")
            filter.newElement("category").getOrCreateAndroidAttribute("name", ATTR_NAME)
                .setValueAsString("android.intent.category.LAUNCHER")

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

    fun signSidecarApk(context: Context, unalignedFile: File, signedFile: File) {
        if (signedFile.exists()) signedFile.delete()
        val ks = KeyStore.getInstance("PKCS12")
        context.assets.open("sidecar.p12").use { ks.load(it, "droidmode".toCharArray()) }
        val privateKey = ks.getKey("sidecar", "droidmode".toCharArray()) as PrivateKey
        val cert = ks.getCertificate("sidecar") as X509Certificate

        // apksig 8.7 still expects SignerConfig.Builder for PKCS12 keystores.
        @Suppress("DEPRECATION")
        val signerConfig = ApkSigner.SignerConfig.Builder("sidecar", privateKey, listOf(cert)).build()
        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(unalignedFile)
            .setOutputApk(signedFile)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .build()
            .sign()
    }

    fun resolveApkPathForUser(packageName: String, userId: Int): String? {
        val out = ShizukuHelper.runCommandWithOutput("pm path --user $userId '$packageName'") ?: return null
        return out.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("package:") }
            ?.removePrefix("package:")
    }

    // Legacy getPackageArchiveInfo overload required for API 26–32.
    @Suppress("DEPRECATION")
    fun loadDrawableFromApk(pm: PackageManager, apkPath: String?): Drawable? {
        if (apkPath.isNullOrBlank()) return null
        return runCatching {
            val archive = pm.getPackageArchiveInfo(apkPath, 0) ?: return null
            val appInfo = archive.applicationInfo ?: return null
            appInfo.sourceDir = apkPath
            appInfo.publicSourceDir = apkPath
            appInfo.loadIcon(pm)
        }.getOrNull()
    }

    fun drawableToBitmap(drawable: Drawable): Bitmap {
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

    fun toGrayscale(src: Bitmap): Bitmap {
        val dest = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dest)
        val paint = Paint()
        val matrix = ColorMatrix().apply { setSaturation(0f) }
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return dest
    }
}
