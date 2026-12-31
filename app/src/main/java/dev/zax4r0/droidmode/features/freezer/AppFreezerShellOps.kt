package dev.zax4r0.droidmode.features.freezer

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.delay
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Snapshot parsed from the batched Private Space `pm` / `cmd package` shell query.
 */
internal data class PrivateSpacePackageSnapshot(
    val apkPathsByPackage: Map<String, String>,
    val disabledPackages: Set<String>,
    val thirdPartyPackages: Set<String>,
    val launchablePackages: Set<String>
)

/**
 * Privileged shell, binder, and package-inspection helpers used by [AppFreezerController].
 */
internal object AppFreezerShellOps {
    private const val TAG = "AppFreezerShellOps"

    fun validPackageName(packageName: String): Boolean =
        packageName.matches(Regex("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+"))

    fun buildFreezeShellCommand(userId: Int, packageName: String, frozen: Boolean): String =
        if (frozen) {
            "am force-stop --user $userId $packageName; pm disable-user --user $userId $packageName"
        } else {
            "pm enable --user $userId $packageName"
        }

    fun parseResolvedComponent(output: String?): String? {
        if (output.isNullOrBlank()) return null
        return output.lineSequence()
            .map { it.trim() }
            .lastOrNull { '/' in it && !it.startsWith("priority=") && !it.startsWith("No activity") }
    }

    fun parsePrivateSpacePackageSnapshot(output: String): PrivateSpacePackageSnapshot {
        val apkPaths = LinkedHashMap<String, String>()
        val disabled = HashSet<String>()
        val thirdParty = HashSet<String>()
        val launchable = HashSet<String>()
        var section = ""

        output.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            when (line) {
                "---ALL---", "---DISABLED---", "---THIRDPARTY---", "---LAUNCHER---" -> {
                    section = line
                    return@forEach
                }
            }
            when (section) {
                "---ALL---" -> {
                    if (line.startsWith("package:")) {
                        val body = line.removePrefix("package:")
                        val eqIdx = body.lastIndexOf('=')
                        if (eqIdx > 0 && eqIdx < body.length - 1) {
                            val path = body.substring(0, eqIdx).trim()
                            val pkg = body.substring(eqIdx + 1).trim()
                            if (pkg.isNotEmpty() && path.isNotEmpty()) {
                                apkPaths[pkg] = path
                            }
                        }
                    }
                }
                "---DISABLED---" -> {
                    if (line.startsWith("package:")) {
                        val pkg = line.removePrefix("package:").trim()
                        if (pkg.isNotEmpty()) disabled.add(pkg)
                    }
                }
                "---THIRDPARTY---" -> {
                    if (line.startsWith("package:")) {
                        val pkg = line.removePrefix("package:").trim()
                        if (pkg.isNotEmpty()) thirdParty.add(pkg)
                    }
                }
                "---LAUNCHER---" -> {
                    // Format: "com.Slack/slack.app.HomeActivity"
                    if ('/' in line && !line.startsWith("priority=") && !line.startsWith("Activity #")) {
                        val pkg = line.substringBefore('/').trim()
                        if (validPackageName(pkg)) {
                            launchable.add(pkg)
                        }
                    }
                }
            }
        }
        return PrivateSpacePackageSnapshot(
            apkPathsByPackage = apkPaths,
            disabledPackages = disabled,
            thirdPartyPackages = thirdParty,
            launchablePackages = launchable
        )
    }

    fun buildPrivateSpaceBatchCommand(psUserId: Int): String = buildString {
        append("echo '---ALL---'; pm list packages -f --user $psUserId; ")
        append("echo '---DISABLED---'; pm list packages -d --user $psUserId; ")
        append("echo '---THIRDPARTY---'; pm list packages -3 --user $psUserId; ")
        append("echo '---LAUNCHER---'; cmd package query-activities --brief --user $psUserId -a android.intent.action.MAIN -c android.intent.category.LAUNCHER")
    }

    suspend fun launchCrossProfileAppViaShell(packageName: String, userId: Int): Boolean {
        if (!ShizukuHelper.hasPorterPermission()) return false
        var component: String? = null
        var retries = 0
        while (component == null && retries < 8) {
            val out = ShizukuHelper.runCommandWithOutput(
                "cmd package resolve-activity --brief --user $userId '$packageName'"
            )
            component = parseResolvedComponent(out)
            if (component == null) {
                delay(100)
                retries++
            }
        }
        if (component != null) {
            val started = ShizukuHelper.runCommand(
                "am start --user $userId -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n '$component'"
            )
            if (started) return true
        }
        return ShizukuHelper.runCommand(
            "am start --user $userId -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p '$packageName'"
        )
    }

    fun isPackageFrozen(pm: PackageManager, packageName: String, info: ApplicationInfo): Boolean {
        val setting = runCatching { pm.getApplicationEnabledSetting(packageName) }
            .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        return setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
            setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
            !info.enabled
    }

    // Legacy PackageManager overload required for API 26–32.
    @Suppress("DEPRECATION")
    fun getApplicationInfo(pm: PackageManager, packageName: String): ApplicationInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
            )
        } else {
            pm.getApplicationInfo(packageName, PackageManager.MATCH_DISABLED_COMPONENTS)
        }

    // Legacy archive info overload required for API 26–32.
    @Suppress("DEPRECATION")
    fun resolveLabelFromApk(pm: PackageManager, apkPath: String?, fallbackPkg: String): String {
        if (!apkPath.isNullOrBlank()) {
            val fromArchive = runCatching {
                val archive = pm.getPackageArchiveInfo(apkPath, 0) ?: return@runCatching null
                val appInfo = archive.applicationInfo ?: return@runCatching null
                appInfo.sourceDir = apkPath
                appInfo.publicSourceDir = apkPath
                appInfo.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
            }.getOrNull()
            if (!fromArchive.isNullOrBlank()) return fromArchive
        }
        return runCatching {
            val info = getApplicationInfo(pm, fallbackPkg)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(fallbackPkg)
    }

    fun setEnabledWithShizuku(
        packageName: String,
        enabled: Boolean,
        targetUserId: Int
    ): Boolean {
        return try {
            if (!enabled) ShizukuHelper.runCommand("am force-stop --user $targetUserId $packageName")
            val pm = getService("package", "android.content.pm.IPackageManager\$Stub") ?: return false
            val newState = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
            }
            val caller = if (ShizukuHelper.getUid() == 0) "dev.zax4r0.droidmode" else "com.android.shell"

            val attempts = listOf<() -> Any?>(
                {
                    HiddenApiBypass.invoke(
                        pm.javaClass, pm, "setApplicationEnabledSetting", packageName, newState,
                        0, targetUserId, caller
                    )
                },
                {
                    HiddenApiBypass.invoke(
                        pm.javaClass, pm, "setApplicationEnabledSetting", packageName, newState,
                        0, targetUserId
                    )
                }
            )
            attempts.any { attempt ->
                runCatching {
                    attempt()
                    true
                }.getOrDefault(false)
            }
        } catch (error: Throwable) {
            Log.w(TAG, "Package setApplicationEnabledSetting binder call failed", error)
            false
        }
    }

    private fun getService(serviceName: String, stubClassName: String): Any? = runCatching {
        val wrappedBinder = ShizukuHelper.wrapSystemService(serviceName) ?: return null
        val stubClass = Class.forName(stubClassName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            HiddenApiBypass.invoke(stubClass, null, "asInterface", wrappedBinder)
        } else {
            stubClass.getMethod("asInterface", IBinder::class.java)
                .invoke(null, wrappedBinder)
        }
    }.getOrNull()
}
