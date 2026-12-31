package dev.zax4r0.droidmode.features.freezer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper

/**
 * Snapshot produced by [AppFreezerScanner.scanPrivateSpace] so [AppFreezerController] can update
 * its [kotlinx.coroutines.flow.StateFlow]s cleanly in one step.
 */
internal data class PrivateSpaceScanResult(
    val info: ProfileHelper.PrivateSpaceInfo?,
    val apps: List<FreezableApp>,
    val sidecarInstalled: Boolean,
    val legacySidecarInstalled: Boolean,
    val keepExistingAppsWhenLocked: Boolean = false
)

/**
 * Package discovery and Private Space shell-snapshot scanning helpers for [AppFreezerController].
 */
internal object AppFreezerScanner {

    // Legacy queryIntentActivities overload required for API 26–32.
    @Suppress("DEPRECATION")
    fun loadPersonalApps(
        appContext: Context,
        userId: Int,
        selected: Set<String>,
        isExcluded: (String) -> Boolean
    ): List<FreezableApp> {
        val pm = appContext.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val flags = PackageManager.MATCH_DISABLED_COMPONENTS
        val launchable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
        } else {
            pm.queryIntentActivities(launcherIntent, flags)
        }

        val packageNames = (launchable.map { it.activityInfo.packageName } + selected)
            .asSequence()
            .filter { !isExcluded(it) }
            .distinct()
            .toList()

        SidecarBuilder.cleanupLegacySidecarIfNeeded(appContext, selected.isNotEmpty(), userId)

        return packageNames.mapNotNull { packageName ->
            runCatching {
                val info = AppFreezerShellOps.getApplicationInfo(pm, packageName)
                FreezableApp(
                    packageName = packageName,
                    label = pm.getApplicationLabel(info).toString(),
                    isSelected = packageName in selected,
                    isFrozen = AppFreezerShellOps.isPackageFrozen(pm, packageName, info),
                    userId = userId,
                    apkPath = info.publicSourceDir ?: info.sourceDir
                )
            }.getOrNull()
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    /**
     * Discovers Android Private Space (when running from Personal u0) and resolves its apps,
     * frozen states, labels, and APK paths over Porter/Shell.
     */
    fun scanPrivateSpace(
        appContext: Context,
        prefsName: String,
        existingAppsEmpty: Boolean,
        selectedPrefKey: (Int) -> String,
        selectedPackages: (Int) -> Set<String>,
        isExcluded: (String) -> Boolean
    ): PrivateSpaceScanResult {
        val info = ProfileHelper.detectPrivateSpace()
            ?: return PrivateSpaceScanResult(
                info = null,
                apps = emptyList(),
                sidecarInstalled = false,
                legacySidecarInstalled = false
            )

        val psUserId = info.userId
        if (!info.isUnlocked) {
            val savedSelected = selectedPackages(psUserId)
            // Keep placeholder entries when locked so badges remain accurate.
            val placeholderApps = if (existingAppsEmpty && savedSelected.isNotEmpty()) {
                savedSelected.map { pkg ->
                    FreezableApp(
                        packageName = pkg,
                        label = AppFreezerDrawerSync.cachedLabel(psUserId, pkg) ?: pkg,
                        isSelected = true,
                        isFrozen = true,
                        userId = psUserId
                    )
                }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            } else {
                emptyList()
            }
            return PrivateSpaceScanResult(
                info = info,
                apps = placeholderApps,
                sidecarInstalled = false,
                legacySidecarInstalled = false,
                keepExistingAppsWhenLocked = true
            )
        }

        val raw = ShizukuHelper.runCommandWithOutput(
            AppFreezerShellOps.buildPrivateSpaceBatchCommand(psUserId)
        ).orEmpty()
        val parsed = AppFreezerShellOps.parsePrivateSpacePackageSnapshot(raw)

        val sidecarPkg = SidecarBuilder.getSidecarPackage(psUserId)
        val sidecarInstalled = sidecarPkg in parsed.apkPathsByPackage
        var legacyInstalled = SidecarBuilder.LEGACY_SIDECAR_PACKAGE in parsed.apkPathsByPackage

        // Seed Private Space freeze list with already-frozen third-party apps on first load.
        val prefs = appContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val prefKey = selectedPrefKey(psUserId)
        val selected = if (!prefs.contains(prefKey)) {
            val seeded = parsed.disabledPackages
                .filter { it in parsed.thirdPartyPackages && !isExcluded(it) }
                .toSet()
            if (seeded.isNotEmpty()) {
                prefs.edit().putStringSet(prefKey, seeded).apply()
            }
            seeded
        } else {
            selectedPackages(psUserId)
        }

        if (legacyInstalled && (sidecarInstalled || selected.isEmpty())) {
            SidecarBuilder.cleanupLegacySidecarIfNeeded(appContext, selected.isNotEmpty(), psUserId)
            legacyInstalled = SidecarBuilder.isLegacySidecarInstalled(appContext, psUserId)
        }

        val candidatePackages = (parsed.launchablePackages + parsed.thirdPartyPackages + selected)
            .asSequence()
            .filter { it in parsed.apkPathsByPackage && !isExcluded(it) }
            .distinct()
            .toList()

        val apps = candidatePackages.map { pkg ->
            val apkPath = parsed.apkPathsByPackage[pkg]
            FreezableApp(
                packageName = pkg,
                label = AppFreezerDrawerSync.resolveAndCacheLabel(appContext, psUserId, pkg, apkPath),
                isSelected = pkg in selected,
                isFrozen = pkg in parsed.disabledPackages,
                userId = psUserId,
                apkPath = apkPath
            )
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })

        return PrivateSpaceScanResult(
            info = info,
            apps = apps,
            sidecarInstalled = sidecarInstalled,
            legacySidecarInstalled = legacyInstalled
        )
    }
}
