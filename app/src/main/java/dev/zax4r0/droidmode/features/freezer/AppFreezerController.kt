package dev.zax4r0.droidmode.features.freezer

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import dev.zax4r0.droidmode.features.widgets.DroidModeWidgetsUpdater
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.util.concurrent.ConcurrentHashMap

data class FreezableApp(
    val packageName: String,
    val label: String,
    val isSelected: Boolean,
    val isFrozen: Boolean,
    val userId: Int = 0,
    val apkPath: String? = null
)

enum class BulkFreezeAction { FREEZE, UNFREEZE, NONE }

object AppFreezerController {
    private const val TAG = "AppFreezerController"
    private const val PREFS = "app_freezer"
    private const val KEY_SELECTED = "selected_packages"
    const val KEY_AUTO_FREEZE_EXIT = "auto_freeze_on_exit"
    const val KEY_AUTO_FREEZE_LOCK = "auto_freeze_on_lock"

    private val EXCLUDED_PACKAGES = setOf(
        "dev.zax4r0.permissionmanager",
        "com.android.privatespace",
        "eu.zax4r0.porter",
        "eu.zax4r0.porter.compat",
        "eu.darken.porter",
        "com.google.android.safetycore",
        "com.google.android.contactkeys"
    )

    fun isAutoFreezeOnExit(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_FREEZE_EXIT, true)

    fun setAutoFreezeOnExit(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_FREEZE_EXIT, enabled).apply()
    }

    fun isAutoFreezeOnLock(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_FREEZE_LOCK, true)

    fun setAutoFreezeOnLock(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_FREEZE_LOCK, enabled).apply()
    }

    private val _apps = MutableStateFlow<List<FreezableApp>>(emptyList())
    val apps: StateFlow<List<FreezableApp>> = _apps

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _privateSpaceInfo = MutableStateFlow<ProfileHelper.PrivateSpaceInfo?>(null)
    val privateSpaceInfo: StateFlow<ProfileHelper.PrivateSpaceInfo?> = _privateSpaceInfo

    private val _privateSpaceApps = MutableStateFlow<List<FreezableApp>>(emptyList())
    val privateSpaceApps: StateFlow<List<FreezableApp>> = _privateSpaceApps

    private val _isPrivateSpaceLoading = MutableStateFlow(false)
    val isPrivateSpaceLoading: StateFlow<Boolean> = _isPrivateSpaceLoading

    private val _privateSpaceSidecarInstalled = MutableStateFlow(false)
    val privateSpaceSidecarInstalled: StateFlow<Boolean> = _privateSpaceSidecarInstalled

    private val _privateSpaceLegacySidecarInstalled = MutableStateFlow(false)
    val privateSpaceLegacySidecarInstalled: StateFlow<Boolean> = _privateSpaceLegacySidecarInstalled

    private val _operation = MutableStateFlow<String?>(null)
    val operation: StateFlow<String?> = _operation

    // In-memory cache for cross-profile APK icons & labels so scrolling/recomposition never re-parses APKs.
    private val iconCache = ConcurrentHashMap<String, Bitmap>()
    private val labelCache = ConcurrentHashMap<String, String>()

    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val uid = currentUserId()
        val selected = selectedPackages(context, uid)
        _apps.value = selected.map { FreezableApp(it, it, isSelected = true, isFrozen = false, userId = uid) }
    }

    internal fun selectedPrefKey(userId: Int): String =
        if (userId == currentUserId()) KEY_SELECTED else "${KEY_SELECTED}_u$userId"

    fun selectedPackages(context: Context, userId: Int = currentUserId()): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(selectedPrefKey(userId), emptySet())?.toSet().orEmpty()

    internal fun updatePrivateSpaceSidecarStatus(installed: Boolean, legacyInstalled: Boolean) {
        _privateSpaceSidecarInstalled.value = installed
        _privateSpaceLegacySidecarInstalled.value = legacyInstalled
    }

    fun loadAppIconBitmap(context: Context, app: FreezableApp): Bitmap? {
        val cacheKey = "${app.userId}:${app.packageName}"
        iconCache[cacheKey]?.let { return it }
        val pm = context.applicationContext.packageManager
        val drawable = if (app.userId == currentUserId()) {
            runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        } else {
            SidecarBuilder.loadDrawableFromApk(pm, app.apkPath)
                ?: runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        } ?: return null
        val bmp = runCatching { drawable.toBitmap(96, 96) }.getOrNull() ?: return null
        iconCache[cacheKey] = bmp
        return bmp
    }

    @Suppress("DEPRECATION")
    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        _isLoading.value = true
        try {
            val appContext = context.applicationContext
            val pm = appContext.packageManager
            val uid = currentUserId()
            val selected = selectedPackages(appContext, uid)
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val flags = PackageManager.MATCH_DISABLED_COMPONENTS
            val launchable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
            } else {
                pm.queryIntentActivities(launcherIntent, flags)
            }

            val packageNames = (launchable.map { it.activityInfo.packageName } + selected)
                .asSequence()
                .filter { !isExcludedPackage(appContext, it) }
                .distinct()
                .toList()

            SidecarBuilder.cleanupLegacySidecarIfNeeded(appContext, selected.isNotEmpty(), uid)

            _apps.value = packageNames.mapNotNull { packageName ->
                runCatching {
                    val info = getApplicationInfo(pm, packageName)
                    FreezableApp(
                        packageName = packageName,
                        label = pm.getApplicationLabel(info).toString(),
                        isSelected = packageName in selected,
                        isFrozen = isPackageFrozen(pm, packageName, info),
                        userId = uid,
                        apkPath = info.publicSourceDir ?: info.sourceDir
                    )
                }.getOrNull()
            }.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.label }
            )
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Discovers Android Private Space (when running from Personal u0) and loads its apps,
     * frozen states, labels, and APK paths over Porter/Shell.
     */
    @Suppress("DEPRECATION")
    suspend fun refreshPrivateSpace(context: Context) = withContext(Dispatchers.IO) {
        if (currentUserId() != 0) {
            _privateSpaceInfo.value = null
            _privateSpaceApps.value = emptyList()
            return@withContext
        }
        _isPrivateSpaceLoading.value = true
        try {
            val appContext = context.applicationContext
            val info = ProfileHelper.detectPrivateSpace()
            _privateSpaceInfo.value = info
            if (info == null) {
                _privateSpaceApps.value = emptyList()
                _privateSpaceSidecarInstalled.value = false
                _privateSpaceLegacySidecarInstalled.value = false
                PrivateSpaceBridgeService.syncServiceState(appContext)
                return@withContext
            }

            val psUserId = info.userId
            if (!info.isUnlocked) {
                val savedSelected = selectedPackages(appContext, psUserId)
                // Keep placeholder entries when locked so badges remain accurate
                if (_privateSpaceApps.value.isEmpty() && savedSelected.isNotEmpty()) {
                    _privateSpaceApps.value = savedSelected.map { pkg ->
                        FreezableApp(
                            packageName = pkg,
                            label = labelCache["$psUserId:$pkg"] ?: pkg,
                            isSelected = true,
                            isFrozen = true,
                            userId = psUserId
                        )
                    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
                }
                return@withContext
            }

            // Single shell command gathers: all packages + apk paths, disabled packages, third-party packages, and launchable activities.
            val batchCmd = buildString {
                append("echo '---ALL---'; pm list packages -f --user $psUserId; ")
                append("echo '---DISABLED---'; pm list packages -d --user $psUserId; ")
                append("echo '---THIRDPARTY---'; pm list packages -3 --user $psUserId; ")
                append("echo '---LAUNCHER---'; cmd package query-activities --brief --user $psUserId -a android.intent.action.MAIN -c android.intent.category.LAUNCHER")
            }
            val raw = ShizukuHelper.runCommandWithOutput(batchCmd).orEmpty()
            val parsed = parsePrivateSpacePackageSnapshot(raw)

            val sidecarPkg = SidecarBuilder.getSidecarPackage(psUserId)
            val sidecarInstalled = sidecarPkg in parsed.apkPathsByPackage
            val legacyInstalled = SidecarBuilder.LEGACY_SIDECAR_PACKAGE in parsed.apkPathsByPackage
            _privateSpaceSidecarInstalled.value = sidecarInstalled
            _privateSpaceLegacySidecarInstalled.value = legacyInstalled

            // First-time migration convenience: if the Private Space freeze list has never been saved
            // in Personal space yet, pre-populate it with currently frozen third-party apps in u10.
            val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val prefKey = selectedPrefKey(psUserId)
            val selected = if (!prefs.contains(prefKey)) {
                val seeded = parsed.disabledPackages
                    .filter { it in parsed.thirdPartyPackages && !isExcludedPackage(appContext, it) }
                    .toSet()
                if (seeded.isNotEmpty()) {
                    prefs.edit().putStringSet(prefKey, seeded).apply()
                }
                seeded
            } else {
                selectedPackages(appContext, psUserId)
            }

            if (legacyInstalled && (sidecarInstalled || selected.isEmpty())) {
                SidecarBuilder.cleanupLegacySidecarIfNeeded(appContext, selected.isNotEmpty(), psUserId)
                _privateSpaceLegacySidecarInstalled.value =
                    SidecarBuilder.isLegacySidecarInstalled(appContext, psUserId)
            }

            val candidatePackages = (
                parsed.launchablePackages +
                    parsed.thirdPartyPackages +
                    selected
                )
                .asSequence()
                .filter { it in parsed.apkPathsByPackage && !isExcludedPackage(appContext, it) }
                .distinct()
                .toList()

            val pm = appContext.packageManager
            val loadedApps = candidatePackages.map { pkg ->
                val apkPath = parsed.apkPathsByPackage[pkg]
                val cacheKey = "$psUserId:$pkg"
                val label = labelCache[cacheKey] ?: resolveLabelFromApk(pm, apkPath, pkg).also {
                    labelCache[cacheKey] = it
                }
                FreezableApp(
                    packageName = pkg,
                    label = label,
                    isSelected = pkg in selected,
                    isFrozen = pkg in parsed.disabledPackages,
                    userId = psUserId,
                    apkPath = apkPath
                )
            }.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.label }
            )

            _privateSpaceApps.value = loadedApps
            PrivateSpaceBridgeService.syncServiceState(appContext)
        } finally {
            _isPrivateSpaceLoading.value = false
        }
    }

    internal data class PrivateSpacePackageSnapshot(
        val apkPathsByPackage: Map<String, String>,
        val disabledPackages: Set<String>,
        val thirdPartyPackages: Set<String>,
        val launchablePackages: Set<String>
    )

    internal fun parsePrivateSpacePackageSnapshot(output: String): PrivateSpacePackageSnapshot {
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

    @Suppress("DEPRECATION")
    private fun resolveLabelFromApk(pm: PackageManager, apkPath: String?, fallbackPkg: String): String {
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

    fun setSelected(
        context: Context,
        packageName: String,
        selected: Boolean,
        targetUserId: Int = currentUserId()
    ) {
        val updated = selectedPackages(context, targetUserId).toMutableSet().apply {
            if (selected) add(packageName) else remove(packageName)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(selectedPrefKey(targetUserId), updated).apply()

        if (targetUserId == currentUserId()) {
            _apps.value = _apps.value.map {
                if (it.packageName == packageName) it.copy(isSelected = selected) else it
            }
            DroidModeWidgetsUpdater.updateAll(context.applicationContext)
        } else {
            _privateSpaceApps.value = _privateSpaceApps.value.map {
                if (it.packageName == packageName) it.copy(isSelected = selected) else it
            }
            PrivateSpaceBridgeService.syncServiceState(context.applicationContext)
        }
    }

    suspend fun setFrozen(
        context: Context,
        packageName: String,
        frozen: Boolean,
        targetUserId: Int = currentUserId()
    ): Boolean =
        withContext(Dispatchers.IO) {
            if (!validPackageName(packageName) ||
                packageName == context.packageName ||
                SidecarBuilder.isSidecarPackage(packageName)
            ) return@withContext false
            if (!ShizukuHelper.hasPorterPermission()) return@withContext false

            _operation.value = if (frozen) "Freezing…" else "Unfreezing…"
            try {
                val isLocalUser = targetUserId == currentUserId()
                val success = setEnabledWithShizuku(packageName, !frozen, targetUserId) ||
                    ShizukuHelper.runCommand(buildFreezeShellCommand(targetUserId, packageName, frozen))
                if (success) {
                    if (isLocalUser) {
                        _apps.value = _apps.value.map {
                            if (it.packageName == packageName) it.copy(isFrozen = frozen) else it
                        }
                        if (SidecarBuilder.isSidecarInstalled(context, targetUserId)) {
                            SidecarBuilder.syncAliasState(context, packageName, frozen, targetUserId)
                        }
                        DroidModeWidgetsUpdater.updateAll(context.applicationContext)
                    } else {
                        _privateSpaceApps.value = _privateSpaceApps.value.map {
                            if (it.packageName == packageName) it.copy(isFrozen = frozen) else it
                        }
                        if (_privateSpaceSidecarInstalled.value ||
                            SidecarBuilder.isSidecarInstalled(context, targetUserId)
                        ) {
                            SidecarBuilder.syncAliasState(context, packageName, frozen, targetUserId)
                        }
                    }
                }
                success
            } finally {
                _operation.value = null
            }
        }

    /**
     * Unfreezes (if needed) and launches an app in either Personal space (u0) or Private Space (u10+),
     * then starts foreground tracking for automatic re-freezing on exit / screen off.
     */
    suspend fun launchApp(
        context: Context,
        packageName: String,
        targetUserId: Int = currentUserId()
    ): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val isLocalUser = targetUserId == currentUserId()

        // Ensure Usage Stats permission for Personal tracking
        if (isLocalUser) {
            AppTrackerManager.ensureUsageStatsPermission(appContext)
        }

        val currentList = if (isLocalUser) _apps.value else _privateSpaceApps.value
        val knownFrozen = currentList.firstOrNull { it.packageName == packageName }?.isFrozen ?: true
        if (knownFrozen) {
            val unfroze = setFrozen(appContext, packageName, false, targetUserId)
            if (!unfroze) return@withContext false
            delay(150)
        }

        val launched = if (isLocalUser) {
            var launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName)
            var retries = 0
            while (launchIntent == null && retries < 8) {
                delay(80)
                launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName)
                retries++
            }
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                withContext(Dispatchers.Main) {
                    appContext.startActivity(launchIntent)
                }
                true
            } else {
                false
            }
        } else {
            launchCrossProfileAppViaShell(packageName, targetUserId)
        }

        if (launched) {
            AppTrackerManager.startTracking(appContext, packageName, targetUserId)
        }
        launched
    }

    internal fun parseResolvedComponent(output: String?): String? {
        if (output.isNullOrBlank()) return null
        return output.lineSequence()
            .map { it.trim() }
            .lastOrNull { '/' in it && !it.startsWith("priority=") && !it.startsWith("No activity") }
    }

    private suspend fun launchCrossProfileAppViaShell(packageName: String, userId: Int): Boolean {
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

    suspend fun freezeAll(context: Context, targetUserId: Int = currentUserId()): Int = withContext(Dispatchers.IO) {
        val currentList = if (targetUserId == currentUserId()) _apps.value else _privateSpaceApps.value
        val selected = currentList.filter { it.isSelected && !it.isFrozen }
        var changed = 0
        selected.forEach { app ->
            if (setFrozen(context, app.packageName, true, targetUserId)) changed++
        }
        val updatedList = if (targetUserId == currentUserId()) _apps.value else _privateSpaceApps.value
        if (SidecarBuilder.isSidecarInstalled(context, targetUserId)) {
            SidecarBuilder.syncAllStates(context, updatedList.filter { it.isSelected }, targetUserId)
        }
        if (targetUserId == currentUserId()) refresh(context) else refreshPrivateSpace(context)
        changed
    }

    suspend fun unfreezeAll(context: Context, targetUserId: Int = currentUserId()): Int = withContext(Dispatchers.IO) {
        val currentList = if (targetUserId == currentUserId()) _apps.value else _privateSpaceApps.value
        val selected = currentList.filter { it.isSelected && it.isFrozen }
        var changed = 0
        selected.forEach { app ->
            if (setFrozen(context, app.packageName, false, targetUserId)) changed++
        }
        val updatedList = if (targetUserId == currentUserId()) _apps.value else _privateSpaceApps.value
        if (SidecarBuilder.isSidecarInstalled(context, targetUserId)) {
            SidecarBuilder.syncAllStates(context, updatedList.filter { it.isSelected }, targetUserId)
        }
        if (targetUserId == currentUserId()) refresh(context) else refreshPrivateSpace(context)
        changed
    }

    suspend fun performBulkAction(
        context: Context,
        targetUserId: Int = currentUserId()
    ): Pair<BulkFreezeAction, Int> {
        val currentList = if (targetUserId == currentUserId()) _apps.value else _privateSpaceApps.value
        val selected = currentList.filter { it.isSelected }
        val action = nextBulkAction(selected.size, selected.count { it.isFrozen })
        if (action == BulkFreezeAction.NONE) return action to 0

        var changed = 0
        selected.forEach { app ->
            val targetFrozen = action == BulkFreezeAction.FREEZE
            if (app.isFrozen != targetFrozen && setFrozen(context, app.packageName, targetFrozen, targetUserId)) {
                changed++
            }
        }
        val updatedList = if (targetUserId == currentUserId()) _apps.value else _privateSpaceApps.value
        if (SidecarBuilder.isSidecarInstalled(context, targetUserId)) {
            SidecarBuilder.syncAllStates(context, updatedList.filter { it.isSelected }, targetUserId)
        }
        if (targetUserId == currentUserId()) refresh(context) else refreshPrivateSpace(context)
        return action to changed
    }

    fun nextBulkAction(selectedCount: Int, frozenCount: Int): BulkFreezeAction = when {
        selectedCount == 0 -> BulkFreezeAction.NONE
        frozenCount == selectedCount -> BulkFreezeAction.UNFREEZE
        else -> BulkFreezeAction.FREEZE
    }

    private fun isExcludedPackage(context: Context, packageName: String): Boolean =
        packageName == context.packageName ||
            SidecarBuilder.isSidecarPackage(packageName) ||
            packageName in EXCLUDED_PACKAGES

    private fun validPackageName(packageName: String): Boolean =
        packageName.matches(Regex("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+"))

    private fun isPackageFrozen(pm: PackageManager, packageName: String, info: ApplicationInfo): Boolean {
        val setting = runCatching { pm.getApplicationEnabledSetting(packageName) }
            .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        return setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
            setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
            !info.enabled
    }

    @Suppress("DEPRECATION")
    private fun getApplicationInfo(pm: PackageManager, packageName: String): ApplicationInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
            )
        } else {
            pm.getApplicationInfo(packageName, PackageManager.MATCH_DISABLED_COMPONENTS)
        }

    // Android assigns each user a block of 100,000 UIDs; the app's UID identifies its profile.
    private fun currentUserId(): Int = ShizukuHelper.currentUserId()

    internal fun buildFreezeShellCommand(userId: Int, packageName: String, frozen: Boolean): String =
        if (frozen) {
            "am force-stop --user $userId $packageName; pm disable-user --user $userId $packageName"
        } else {
            "pm enable --user $userId $packageName"
        }

    private fun setEnabledWithShizuku(
        packageName: String,
        enabled: Boolean,
        targetUserId: Int = currentUserId()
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
