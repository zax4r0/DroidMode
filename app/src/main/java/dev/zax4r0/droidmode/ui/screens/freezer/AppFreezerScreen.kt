package dev.zax4r0.droidmode.ui.screens.freezer

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.zax4r0.droidmode.features.freezer.AppFreezerController
import dev.zax4r0.droidmode.features.freezer.AppTrackerManager
import dev.zax4r0.droidmode.features.freezer.PrivateSpaceBridgeService
import dev.zax4r0.droidmode.features.freezer.SidecarBuilder
import dev.zax4r0.droidmode.ui.components.ExpressiveLoadingSpinner
import dev.zax4r0.droidmode.ui.components.PorterScaffold
import dev.zax4r0.droidmode.ui.components.PorterSearchBar
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.utils.BackupRestoreManager
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.launch

private enum class FreezerProfileTab { PERSONAL, PRIVATE_SPACE }

/**
 * App Freezer screen supporting both Personal and Private Space profiles.
 * Hosts Sync Drawer Icons inside the TopAppBar alongside a single overflow menu and one primary
 * action row (my-designs/android.md § 8.6).
 */
@Composable
fun AppFreezerScreen(
    bottomInset: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val personalApps by AppFreezerController.apps.collectAsStateWithLifecycle()
    val personalLoading by AppFreezerController.isLoading.collectAsStateWithLifecycle()
    val privateSpaceInfo by AppFreezerController.privateSpaceInfo.collectAsStateWithLifecycle()
    val privateSpaceApps by AppFreezerController.privateSpaceApps.collectAsStateWithLifecycle()
    val privateSpaceLoading by AppFreezerController.isPrivateSpaceLoading.collectAsStateWithLifecycle()
    val privateSpaceSidecarInstalled by AppFreezerController.privateSpaceSidecarInstalled.collectAsStateWithLifecycle()
    val privateSpaceLegacySidecarInstalled by AppFreezerController.privateSpaceLegacySidecarInstalled.collectAsStateWithLifecycle()
    val bridgeRunning by PrivateSpaceBridgeService.isRunning.collectAsStateWithLifecycle()

    val operation by AppFreezerController.operation.collectAsStateWithLifecycle()
    val isPorterAvailable by ShizukuHelper.isAvailable.collectAsStateWithLifecycle()
    val hasPermission by ShizukuHelper.hasPermission.collectAsStateWithLifecycle()
    val permanentlyDenied by ShizukuHelper.permanentlyDenied.collectAsStateWithLifecycle()
    val activeBackend by ShizukuHelper.backend.collectAsStateWithLifecycle()
    val porterAvailability by ShizukuHelper.availability.collectAsStateWithLifecycle()
    val backendName = ShizukuHelper.activeBackendLabel(activeBackend)

    val currentUserId = remember { SidecarBuilder.currentUserId() }
    val runningInsidePrivateSpace = remember { ProfileHelper.isPrivateSpace(context) }
    val localProfileLabel = remember { SidecarBuilder.getProfileLabel(context, currentUserId) }

    var activeTab by rememberSaveable { mutableStateOf(FreezerProfileTab.PERSONAL) }
    val showProfileTabs = currentUserId == 0 && privateSpaceInfo != null
    val effectiveTab = if (showProfileTabs) activeTab else FreezerProfileTab.PERSONAL
    val isPrivateTabSelected = effectiveTab == FreezerProfileTab.PRIVATE_SPACE && privateSpaceInfo != null
    val activeUserId = if (isPrivateTabSelected) privateSpaceInfo!!.userId else currentUserId
    val activeProfileLabel = if (isPrivateTabSelected) {
        privateSpaceInfo?.name?.ifBlank { "Private Space" } ?: "Private Space"
    } else {
        localProfileLabel
    }
    val isPrivateSpaceLocked = isPrivateTabSelected && privateSpaceInfo?.isUnlocked == false

    var query by rememberSaveable { mutableStateOf("") }
    var isBuildingSidecar by remember { mutableStateOf(false) }
    var personalSidecarInstalled by remember { mutableStateOf(SidecarBuilder.isSidecarInstalled(context, currentUserId)) }
    var personalLegacySidecarInstalled by remember { mutableStateOf(SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)) }
    var isAppPickerOpen by remember { mutableStateOf(false) }
    var autoFreezeExit by remember { mutableStateOf(AppFreezerController.isAutoFreezeOnExit(context)) }
    var autoFreezeLock by remember { mutableStateOf(AppFreezerController.isAutoFreezeOnLock(context)) }
    var hasUsageAccess by remember { mutableStateOf(AppTrackerManager.hasUsageStatsPermission(context)) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val apps = if (isPrivateTabSelected) privateSpaceApps else personalApps
    val loading = if (isPrivateTabSelected) privateSpaceLoading else personalLoading
    val sidecarInstalled = if (isPrivateTabSelected) privateSpaceSidecarInstalled else personalSidecarInstalled
    val legacySidecarInstalled = if (isPrivateTabSelected) privateSpaceLegacySidecarInstalled else personalLegacySidecarInstalled

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(it)?.use { out ->
                        val res = BackupRestoreManager.exportSettings(context, out)
                        val msg = if (res.isSuccess) "Exported ${res.getOrNull()} settings" else "Export failed: ${res.exceptionOrNull()?.message}"
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { e -> Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(it)?.use { input ->
                        val res = BackupRestoreManager.importSettings(context, input)
                        if (res.isSuccess) AppFreezerController.refreshPrivateSpace(context)
                        val msg = if (res.isSuccess) "Restored ${res.getOrNull()} settings" else "Import failed: ${res.exceptionOrNull()?.message}"
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { e -> Toast.makeText(context, "Import error: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    if (onBack != null) BackHandler(onBack = onBack)

    suspend fun refreshAllProfiles() {
        AppFreezerController.refresh(context)
        personalSidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
        personalLegacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)
        if (currentUserId == 0) {
            scope.launch { runCatching { AppFreezerController.refreshPrivateSpace(context) } }
        }
    }

    LaunchedEffect(hasPermission) { refreshAllProfiles() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) scope.launch { refreshAllProfiles() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val selected = remember(apps) { apps.filter { it.isSelected } }
    val frozenCount = remember(selected) { selected.count { it.isFrozen } }
    val personalSelectedCount = remember(personalApps) { personalApps.count { it.isSelected } }
    val privateSelectedCount = remember(privateSpaceApps) { privateSpaceApps.count { it.isSelected } }
    val filteredSelected = remember(selected, query) {
        if (query.isBlank()) selected else selected.filter {
            it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }
    }

    if (isAppPickerOpen) {
        AppSelectionScreen(
            title = if (isPrivateTabSelected) "Select $activeProfileLabel Apps" else "Select Apps",
            apps = apps,
            onBack = { isAppPickerOpen = false },
            onToggleSelected = { pkg, isSelected ->
                AppFreezerController.setSelected(context, pkg, isSelected, activeUserId)
            },
        )
        return
    }

    val syncSidecar: () -> Unit = {
        scope.launch {
            isBuildingSidecar = true
            val result = SidecarBuilder.buildAndInstallSidecar(context, selected, activeUserId)
            isBuildingSidecar = false
            if (!isPrivateTabSelected) {
                personalSidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                personalLegacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)
            }
            val msg = if (result.isSuccess) "Sidecar synced (${result.getOrNull()} icons)" else "Sidecar error: ${result.exceptionOrNull()?.message}"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    PorterScaffold(
        title = "App Freezer",
        onBack = onBack,
        onMenuClick = onMenuClick,
        titleBadge = if (isPrivateSpaceLocked) "Locked" else "$frozenCount/${selected.size} frozen",
        actions = {
            if (!isPrivateSpaceLocked) {
                IconButton(
                    onClick = syncSidecar,
                    enabled = hasPermission && selected.isNotEmpty() && !isBuildingSidecar,
                    modifier = Modifier.size(AppSpacing.TouchTargetMin),
                ) {
                    if (isBuildingSidecar) ExpressiveLoadingSpinner(size = 22.dp)
                    else Icon(Icons.Rounded.Apps, contentDescription = "Sync Drawer Icons")
                }
            }
            Box {
                IconButton(
                    onClick = { showMoreMenu = true },
                    modifier = Modifier.size(AppSpacing.TouchTargetMin),
                ) { Icon(Icons.Rounded.MoreVert, contentDescription = "More Options") }
                FreezerOverflowMenu(
                    expanded = showMoreMenu,
                    onDismiss = { showMoreMenu = false },
                    canExport = personalSelectedCount > 0 || privateSelectedCount > 0,
                    onExport = { exportLauncher.launch("droidmode_backup_${System.currentTimeMillis()}.json") },
                    onImport = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    showPinWidget = !runningInsidePrivateSpace && !isPrivateTabSelected,
                    canPinWidget = selected.isNotEmpty(),
                    autoFreezeExit = autoFreezeExit,
                    onToggleAutoFreezeExit = {
                        autoFreezeExit = !autoFreezeExit
                        AppFreezerController.setAutoFreezeOnExit(context, autoFreezeExit)
                    },
                    autoFreezeLock = autoFreezeLock,
                    onToggleAutoFreezeLock = {
                        autoFreezeLock = !autoFreezeLock
                        AppFreezerController.setAutoFreezeOnLock(context, autoFreezeLock)
                    },
                    hasUsageAccess = hasUsageAccess,
                    backendName = backendName,
                    onGrantUsageAccess = {
                        scope.launch {
                            val granted = AppTrackerManager.ensureUsageStatsPermission(context)
                            hasUsageAccess = granted
                            Toast.makeText(context, if (granted) "Usage Access granted!" else "Grant failed", Toast.LENGTH_SHORT).show()
                        }
                    },
                    showRemoveSidecar = sidecarInstalled || legacySidecarInstalled,
                    canRemoveSidecar = hasPermission && !isBuildingSidecar && !isPrivateSpaceLocked,
                    activeProfileLabel = activeProfileLabel,
                    onRemoveSidecar = {
                        scope.launch {
                            isBuildingSidecar = true
                            val removed = SidecarBuilder.uninstallSidecarForUser(context, activeUserId)
                            isBuildingSidecar = false
                            if (!isPrivateTabSelected) {
                                personalSidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                                personalLegacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)
                            }
                            Toast.makeText(context, if (removed) "Removed sidecar for $activeProfileLabel" else "No sidecar removed", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            FreezerHeroAndActions(
                isPrivateTabSelected = isPrivateTabSelected,
                runningInsidePrivateSpace = runningInsidePrivateSpace,
                showProfileTabs = showProfileTabs,
                isPrivateSpaceUnlocked = privateSpaceInfo?.isUnlocked == true,
                isPrivateSpaceLocked = isPrivateSpaceLocked,
                activeProfileLabel = activeProfileLabel,
                localProfileLabel = localProfileLabel,
                selectedCount = selected.size,
                frozenCount = frozenCount,
                sidecarInstalled = sidecarInstalled,
                bridgeRunning = bridgeRunning,
                hasPermission = hasPermission,
                isOperationBusy = operation != null,
                onSelectPersonal = { activeTab = FreezerProfileTab.PERSONAL; query = "" },
                onSelectPrivate = {
                    activeTab = FreezerProfileTab.PRIVATE_SPACE
                    query = ""
                    scope.launch { AppFreezerController.refreshPrivateSpace(context) }
                },
                onFreezeAll = { scope.launch { AppFreezerController.freezeAll(context, activeUserId) } },
                onUnfreezeAll = { scope.launch { AppFreezerController.unfreezeAll(context, activeUserId) } },
                onAddApps = { isAppPickerOpen = true },
            )

            FreezerStatusBanners(
                hasPermission = hasPermission,
                isPorterAvailable = isPorterAvailable,
                permanentlyDenied = permanentlyDenied,
                porterAvailability = porterAvailability,
                backendName = backendName,
                activeProfileLabel = activeProfileLabel,
                legacySidecarInstalled = legacySidecarInstalled,
                isPrivateSpaceLocked = isPrivateSpaceLocked,
                isPrivateTabSelected = isPrivateTabSelected,
                sidecarInstalled = sidecarInstalled,
                bridgeRunning = bridgeRunning,
                hasSelectedApps = selected.isNotEmpty(),
                isBuildingSidecar = isBuildingSidecar,
                onMigrateSidecar = {
                    scope.launch {
                        isBuildingSidecar = true
                        if (selected.isNotEmpty()) {
                            val res = SidecarBuilder.buildAndInstallSidecar(context, selected, activeUserId)
                            Toast.makeText(context, if (res.isSuccess) "Migrated sidecar" else "Migration failed", Toast.LENGTH_SHORT).show()
                        } else {
                            SidecarBuilder.uninstallSidecarForUser(context, activeUserId)
                            Toast.makeText(context, "Cleaned up legacy sidecar", Toast.LENGTH_SHORT).show()
                        }
                        isBuildingSidecar = false
                        if (!isPrivateTabSelected) {
                            personalSidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                            personalLegacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)
                        }
                    }
                },
            )

            val bottomClearance = padding.calculateBottomPadding() + bottomInset + AppSpacing.ScreenBottom
            if (isPrivateSpaceLocked) {
                FreezerLockedState(activeProfileLabel) { scope.launch { AppFreezerController.refreshPrivateSpace(context) } }
            } else {
                PorterSearchBar(query = query, onQueryChange = { query = it }, placeholder = "Search ${selected.size} apps in $activeProfileLabel…")
                when {
                    loading && selected.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ExpressiveLoadingSpinner(size = 56.dp) }
                    selected.isEmpty() -> FreezerEmptyState(isPrivateTabSelected, activeProfileLabel) { isAppPickerOpen = true }
                    else -> FreezerGridSection(
                        apps = filteredSelected,
                        showAppInfoOption = !isPrivateTabSelected,
                        enabled = hasPermission && operation == null,
                        bottomClearance = bottomClearance,
                        onToggleFreeze = { app -> scope.launch { AppFreezerController.setFrozen(context, app.packageName, !app.isFrozen, activeUserId) } },
                        onLaunch = { app ->
                            scope.launch {
                                if (app.isFrozen) Toast.makeText(context, "Unfreezing ${app.label}…", Toast.LENGTH_SHORT).show()
                                if (!AppFreezerController.launchApp(context, app.packageName, activeUserId)) {
                                    Toast.makeText(context, "Cannot launch ${app.label}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onRemove = { app -> AppFreezerController.setSelected(context, app.packageName, false, activeUserId) },
                    )
                }
            }
        }
    }
}
