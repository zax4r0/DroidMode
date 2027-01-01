package dev.zax4r0.droidmode.features.freezer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import dev.zax4r0.droidmode.features.widgets.DroidModeWidgetsUpdater
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import dev.zax4r0.suite.ipc.SuiteContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Snapshot of an app managed by [AppFreezerController] in Personal or Private Space.
 */
data class FreezableApp(
    val packageName: String,
    val label: String,
    val isSelected: Boolean,
    val isFrozen: Boolean,
    val userId: Int = 0,
    val apkPath: String? = null
)

/**
 * Next bulk operation derived from the current selection's frozen count.
 */
enum class BulkFreezeAction { FREEZE, UNFREEZE, NONE }

/**
 * Singleton state controller for freezing, unfreezing, launching, and tracking apps
 * in both Personal (u0) and Private Space (u10+) profiles.
 * Package discovery and Private Space scanning are delegated to [AppFreezerScanner].
 */
object AppFreezerController {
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
    ) + SuiteContract.Packages.FREEZER_PROTECTED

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

    private var initialized = false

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

    fun loadAppIconBitmap(context: Context, app: FreezableApp): Bitmap? =
        AppFreezerDrawerSync.loadAppIconBitmap(context, app)

    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        _isLoading.value = true
        try {
            val appContext = context.applicationContext
            val uid = currentUserId()
            _apps.value = AppFreezerScanner.loadPersonalApps(
                appContext = appContext,
                userId = uid,
                selected = selectedPackages(appContext, uid),
                isExcluded = { isExcludedPackage(appContext, it) }
            )
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Discovers Android Private Space (when running from Personal u0) and loads its apps,
     * frozen states, labels, and APK paths over Porter/Shell.
     */
    suspend fun refreshPrivateSpace(context: Context) = withContext(Dispatchers.IO) {
        if (currentUserId() != 0) {
            _privateSpaceInfo.value = null
            _privateSpaceApps.value = emptyList()
            return@withContext
        }
        _isPrivateSpaceLoading.value = true
        try {
            val appContext = context.applicationContext
            // Isolate Private Space discovery so failures/locks never affect Personal space (u0).
            val result = runCatching {
                AppFreezerScanner.scanPrivateSpace(
                    appContext = appContext,
                    prefsName = PREFS,
                    existingAppsEmpty = _privateSpaceApps.value.isEmpty(),
                    selectedPrefKey = ::selectedPrefKey,
                    selectedPackages = { selectedPackages(appContext, it) },
                    isExcluded = { isExcludedPackage(appContext, it) }
                )
            }.getOrElse { e ->
                android.util.Log.w("AppFreezerController", "Private Space scan failed; keeping Personal space isolated", e)
                return@withContext
            }
            _privateSpaceInfo.value = result.info
            if (result.keepExistingAppsWhenLocked) {
                if (result.apps.isNotEmpty()) _privateSpaceApps.value = result.apps
                PrivateSpaceBridgeService.syncServiceState(appContext)
                return@withContext
            }
            _privateSpaceSidecarInstalled.value = result.sidecarInstalled
            _privateSpaceLegacySidecarInstalled.value = result.legacySidecarInstalled
            _privateSpaceApps.value = result.apps
            PrivateSpaceBridgeService.syncServiceState(appContext)
            if (result.sidecarInstalled && result.info != null && result.info.isUnlocked) {
                val selectedApps = result.apps.filter { it.isSelected }
                if (selectedApps.isNotEmpty()) {
                    runCatching {
                        SidecarBuilder.upgradeSidecarIfOutdated(appContext, selectedApps, result.info.userId)
                    }.onFailure { e ->
                        android.util.Log.w("AppFreezerController", "Sidecar auto-upgrade failed for u${result.info.userId}", e)
                    }
                }
            }
        } finally {
            _isPrivateSpaceLoading.value = false
        }
    }

    internal fun parsePrivateSpacePackageSnapshot(output: String): PrivateSpacePackageSnapshot =
        AppFreezerShellOps.parsePrivateSpacePackageSnapshot(output)

    internal fun parseResolvedComponent(output: String?): String? =
        AppFreezerShellOps.parseResolvedComponent(output)

    internal fun buildFreezeShellCommand(userId: Int, packageName: String, frozen: Boolean): String =
        AppFreezerShellOps.buildFreezeShellCommand(userId, packageName, frozen)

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
    ): Boolean = withContext(Dispatchers.IO) {
        if (!AppFreezerShellOps.validPackageName(packageName) ||
            packageName == context.packageName ||
            SidecarBuilder.isSidecarPackage(packageName)
        ) return@withContext false
        if (!ShizukuHelper.hasPorterPermission()) return@withContext false

        _operation.value = if (frozen) "Freezing…" else "Unfreezing…"
        try {
            val isLocalUser = targetUserId == currentUserId()
            val success = AppFreezerShellOps.setEnabledWithShizuku(packageName, !frozen, targetUserId) ||
                ShizukuHelper.runCommand(buildFreezeShellCommand(targetUserId, packageName, frozen))
            if (success) {
                if (isLocalUser) {
                    _apps.value = _apps.value.map {
                        if (it.packageName == packageName) it.copy(isFrozen = frozen) else it
                    }
                } else {
                    _privateSpaceApps.value = _privateSpaceApps.value.map {
                        if (it.packageName == packageName) it.copy(isFrozen = frozen) else it
                    }
                }
                AppFreezerDrawerSync.syncAfterSingleChange(
                    context = context,
                    packageName = packageName,
                    frozen = frozen,
                    targetUserId = targetUserId,
                    isLocalUser = isLocalUser,
                    privateSpaceSidecarInstalled = _privateSpaceSidecarInstalled.value
                )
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
        targetUserId: Int = currentUserId(),
        forceUnfreeze: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val isLocalUser = targetUserId == currentUserId()

        if (isLocalUser) AppTrackerManager.ensureUsageStatsPermission(appContext)

        val currentList = if (isLocalUser) _apps.value else _privateSpaceApps.value
        val knownFrozen = currentList.firstOrNull { it.packageName == packageName }?.isFrozen ?: true
        if (forceUnfreeze || knownFrozen) {
            if (!setFrozen(appContext, packageName, false, targetUserId)) return@withContext false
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
                withContext(Dispatchers.Main) { appContext.startActivity(launchIntent) }
                true
            } else {
                false
            }
        } else {
            AppFreezerShellOps.launchCrossProfileAppViaShell(packageName, targetUserId)
        }

        if (launched) AppTrackerManager.startTracking(appContext, packageName, targetUserId)
        launched
    }

    suspend fun freezeAll(context: Context, targetUserId: Int = currentUserId()): Int =
        applyBulkTarget(context, targetUserId, freeze = true)

    suspend fun unfreezeAll(context: Context, targetUserId: Int = currentUserId()): Int =
        applyBulkTarget(context, targetUserId, freeze = false)

    suspend fun performBulkAction(
        context: Context,
        targetUserId: Int = currentUserId()
    ): Pair<BulkFreezeAction, Int> {
        val selected = listForUser(targetUserId).filter { it.isSelected }
        val action = nextBulkAction(selected.size, selected.count { it.isFrozen })
        if (action == BulkFreezeAction.NONE) return action to 0
        val changed = applyBulkTarget(context, targetUserId, freeze = action == BulkFreezeAction.FREEZE)
        return action to changed
    }

    fun nextBulkAction(selectedCount: Int, frozenCount: Int): BulkFreezeAction = when {
        selectedCount == 0 -> BulkFreezeAction.NONE
        frozenCount == selectedCount -> BulkFreezeAction.UNFREEZE
        else -> BulkFreezeAction.FREEZE
    }

    private suspend fun applyBulkTarget(context: Context, targetUserId: Int, freeze: Boolean): Int =
        withContext(Dispatchers.IO) {
            val targets = listForUser(targetUserId).filter { it.isSelected && it.isFrozen != freeze }
            var changed = 0
            targets.forEach { app ->
                if (setFrozen(context, app.packageName, freeze, targetUserId)) changed++
            }
            AppFreezerDrawerSync.syncSelectedStates(context, listForUser(targetUserId), targetUserId)
            if (targetUserId == currentUserId()) refresh(context) else refreshPrivateSpace(context)
            changed
        }

    private fun listForUser(userId: Int): List<FreezableApp> =
        if (userId == currentUserId()) _apps.value else _privateSpaceApps.value

    private fun isExcludedPackage(context: Context, packageName: String): Boolean =
        packageName == context.packageName ||
            SidecarBuilder.isSidecarPackage(packageName) ||
            packageName in EXCLUDED_PACKAGES

    private fun currentUserId(): Int = ShizukuHelper.currentUserId()
}
