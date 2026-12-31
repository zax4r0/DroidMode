package dev.zax4r0.droidmode.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.zax4r0.droidmode.features.freezer.AppFreezerController
import dev.zax4r0.droidmode.features.freezer.AppTrackerManager
import dev.zax4r0.droidmode.features.freezer.FreezableApp
import dev.zax4r0.droidmode.features.freezer.PrivateSpaceBridgeService
import dev.zax4r0.droidmode.features.freezer.SidecarBuilder
import dev.zax4r0.droidmode.features.widgets.AppFreezerWidgetProvider
import dev.zax4r0.droidmode.features.widgets.DroidModeWidgetsUpdater
import dev.zax4r0.droidmode.ui.DroidModeTheme
import dev.zax4r0.droidmode.ui.PorterScaffold
import dev.zax4r0.droidmode.ui.PorterSearchBar
import dev.zax4r0.droidmode.ui.components.ExpressiveIconBadge
import dev.zax4r0.droidmode.ui.components.ExpressiveLoadingSpinner
import dev.zax4r0.droidmode.ui.components.PolygonShape
import dev.zax4r0.droidmode.utils.BackupRestoreManager
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class FreezerProfileTab {
    PERSONAL,
    PRIVATE_SPACE
}

@Composable
fun AppFreezerScreen(
    bottomInset: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val personalApps by AppFreezerController.apps.collectAsState()
    val personalLoading by AppFreezerController.isLoading.collectAsState()
    val privateSpaceInfo by AppFreezerController.privateSpaceInfo.collectAsState()
    val privateSpaceApps by AppFreezerController.privateSpaceApps.collectAsState()
    val privateSpaceLoading by AppFreezerController.isPrivateSpaceLoading.collectAsState()
    val privateSpaceSidecarInstalled by AppFreezerController.privateSpaceSidecarInstalled.collectAsState()
    val privateSpaceLegacySidecarInstalled by AppFreezerController.privateSpaceLegacySidecarInstalled.collectAsState()
    val bridgeRunning by PrivateSpaceBridgeService.isRunning.collectAsState()

    val operation by AppFreezerController.operation.collectAsState()
    val isPorterAvailable by ShizukuHelper.isAvailable.collectAsState()
    val hasPermission by ShizukuHelper.hasPermission.collectAsState()
    val permanentlyDenied by ShizukuHelper.permanentlyDenied.collectAsState()
    val activeBackend by ShizukuHelper.backend.collectAsState()
    val porterAvailability by ShizukuHelper.availability.collectAsState()
    val backendName = ShizukuHelper.activeBackendLabel(activeBackend)

    val currentUserId = remember { SidecarBuilder.currentUserId() }
    val runningInsidePrivateSpace = remember { ProfileHelper.isPrivateSpace(context) }
    val localProfileLabel = remember { SidecarBuilder.getProfileLabel(context, currentUserId) }

    var activeTab by remember { mutableStateOf(FreezerProfileTab.PERSONAL) }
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

    var query by remember { mutableStateOf("") }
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

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            scope.launch {
                try {
                    context.contentResolver.openOutputStream(it)?.use { out ->
                        val res = BackupRestoreManager.exportSettings(context, out)
                        if (res.isSuccess) {
                            Toast.makeText(context, "Exported ${res.getOrNull()} settings successfully!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Export failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            scope.launch {
                try {
                    context.contentResolver.openInputStream(it)?.use { input ->
                        val res = BackupRestoreManager.importSettings(context, input)
                        if (res.isSuccess) {
                            AppFreezerController.refreshPrivateSpace(context)
                            Toast.makeText(context, "Restored ${res.getOrNull()} settings successfully!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Import failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Import error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (onBack != null) BackHandler(onBack = onBack)

    suspend fun refreshAllProfiles() {
        AppFreezerController.refresh(context)
        personalSidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
        personalLegacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)
        if (currentUserId == 0) {
            AppFreezerController.refreshPrivateSpace(context)
        }
    }

    LaunchedEffect(hasPermission) {
        refreshAllProfiles()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch { refreshAllProfiles() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val selected = apps.filter { it.isSelected }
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
            }
        )
        return
    }

    PorterScaffold(
        title = "App Freezer",
        onBack = onBack,
        onMenuClick = onMenuClick,
        titleBadge = if (isPrivateTabSelected || currentUserId != 0) {
            if (isPrivateSpaceLocked) {
                "$activeProfileLabel • Locked"
            } else {
                "$activeProfileLabel • ${selected.count { it.isFrozen }}/${selected.size} frozen"
            }
        } else {
            "${selected.count { it.isFrozen }}/${selected.size} frozen"
        },
        actions = {
            IconButton(
                onClick = { exportLauncher.launch("droidmode_backup_${System.currentTimeMillis()}.json") },
                enabled = personalSelectedCount > 0 || privateSelectedCount > 0
            ) {
                Icon(Icons.Rounded.FileUpload, "Export Settings Backup")
            }
            IconButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }
            ) {
                Icon(Icons.Rounded.FileDownload, "Import Settings Backup")
            }
            Box {
                IconButton(onClick = { showMoreMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, "More Options")
                }
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(checked = autoFreezeExit, onCheckedChange = null)
                                Text("Auto-freeze on app exit")
                            }
                        },
                        onClick = {
                            val newVal = !autoFreezeExit
                            autoFreezeExit = newVal
                            AppFreezerController.setAutoFreezeOnExit(context, newVal)
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(checked = autoFreezeLock, onCheckedChange = null)
                                Text("Auto-freeze on screen lock")
                            }
                        },
                        onClick = {
                            val newVal = !autoFreezeLock
                            autoFreezeLock = newVal
                            AppFreezerController.setAutoFreezeOnLock(context, newVal)
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(if (hasUsageAccess) "Usage Access: Granted" else "Grant Usage Access ($backendName)")
                        },
                        leadingIcon = {
                            Icon(if (hasUsageAccess) Icons.Rounded.CheckCircle else Icons.Rounded.Security, null)
                        },
                        onClick = {
                            scope.launch {
                                val granted = AppTrackerManager.ensureUsageStatsPermission(context)
                                hasUsageAccess = granted
                                Toast.makeText(
                                    context,
                                    if (granted) "Usage Access granted!" else "Failed to grant Usage Access",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    if (sidecarInstalled || legacySidecarInstalled) {
                        DropdownMenuItem(
                            text = { Text("Remove Sidecar Icons ($activeProfileLabel)") },
                            leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                            enabled = hasPermission && !isBuildingSidecar && !isPrivateSpaceLocked,
                            onClick = {
                                showMoreMenu = false
                                scope.launch {
                                    isBuildingSidecar = true
                                    val removed = SidecarBuilder.uninstallSidecarForUser(context, activeUserId)
                                    isBuildingSidecar = false
                                    if (!isPrivateTabSelected) {
                                        personalSidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                                        personalLegacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)
                                    }
                                    Toast.makeText(
                                        context,
                                        if (removed) "Removed sidecar icons for $activeProfileLabel" else "No sidecar removed",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Segmented Personal | Private Space profile switcher (only shown in Personal u0 when Private Space exists)
            if (showProfileTabs) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ProfileTabPill(
                            label = "Personal",
                            badge = if (personalSelectedCount > 0) "$personalSelectedCount" else null,
                            icon = Icons.Rounded.Person,
                            selected = effectiveTab == FreezerProfileTab.PERSONAL,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                activeTab = FreezerProfileTab.PERSONAL
                                query = ""
                            }
                        )
                        val psUnlocked = privateSpaceInfo?.isUnlocked == true
                        ProfileTabPill(
                            label = privateSpaceInfo?.name?.ifBlank { "Private Space" } ?: "Private Space",
                            badge = when {
                                !psUnlocked -> "Locked"
                                privateSelectedCount > 0 -> "$privateSelectedCount"
                                else -> null
                            },
                            icon = if (psUnlocked) Icons.Rounded.Shield else Icons.Rounded.Lock,
                            selected = effectiveTab == FreezerProfileTab.PRIVATE_SPACE,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                activeTab = FreezerProfileTab.PRIVATE_SPACE
                                query = ""
                                scope.launch { AppFreezerController.refreshPrivateSpace(context) }
                            }
                        )
                    }
                }
            }

            if (!isPrivateSpaceLocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        enabled = hasPermission && selected.isNotEmpty() && operation == null,
                        onClick = { scope.launch { AppFreezerController.performBulkAction(context, activeUserId) } }
                    ) {
                        Icon(
                            if (selected.isNotEmpty() && selected.all { it.isFrozen }) Icons.Rounded.PlayArrow else Icons.Rounded.AcUnit,
                            null,
                            Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            if (selected.isNotEmpty() && selected.all { it.isFrozen }) "Unfreeze all" else "Freeze all",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1
                        )
                    }

                    FilledTonalButton(
                        onClick = { isAppPickerOpen = true },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Select Apps", style = MaterialTheme.typography.labelLargeEmphasized)
                    }

                    FilledTonalIconButton(
                        onClick = {
                            scope.launch {
                                isBuildingSidecar = true
                                val result = SidecarBuilder.buildAndInstallSidecar(context, selected, activeUserId)
                                isBuildingSidecar = false
                                if (!isPrivateTabSelected) {
                                    personalSidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                                    personalLegacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)
                                }
                                if (result.isSuccess) {
                                    Toast.makeText(
                                        context,
                                        "Isolated sidecar synced for $activeProfileLabel (${result.getOrNull()} icons)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(context, "Sidecar error: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = hasPermission && selected.isNotEmpty() && !isBuildingSidecar
                    ) {
                        if (isBuildingSidecar) {
                            ExpressiveLoadingSpinner(size = 22.dp)
                        } else {
                            Icon(Icons.Rounded.Apps, "Sync Drawer Icons")
                        }
                    }

                    if (!runningInsidePrivateSpace && !isPrivateTabSelected) {
                        FilledTonalIconButton(
                            onClick = {
                                DroidModeWidgetsUpdater.requestPinWidget(
                                    context, AppFreezerWidgetProvider::class.java, "App Freezer"
                                )
                            },
                            enabled = selected.isNotEmpty()
                        ) {
                            Icon(Icons.Rounded.Widgets, "Pin Widget")
                        }
                    }
                }
            }

            // Helpful status banner for Private Space tab when managed from Personal space
            if (isPrivateTabSelected && !isPrivateSpaceLocked && selected.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (sidecarInstalled && bridgeRunning) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = when {
                                sidecarInstalled && bridgeRunning ->
                                    "Drawer Bridge active • Tap greyscale icons in Private Space or here to unfreeze & launch"
                                sidecarInstalled ->
                                    "Private Space sidecar installed • Managed directly from Personal space (no 2nd app needed)"
                                else ->
                                    "Managed from Personal space • Tap the grid icon above to sync greyscale icons into Private Space"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!hasPermission) {
                val isInstalledStopped = porterAvailability is eu.darken.porter.sdk.PorterAvailability.InstalledNotConnected
                val isNotInstalled = porterAvailability is eu.darken.porter.sdk.PorterAvailability.NotInstalled
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    isPorterAvailable && permanentlyDenied -> "$backendName permission denied"
                                    isPorterAvailable -> "$backendName permission required"
                                    isNotInstalled -> "Porter not installed"
                                    else -> "Porter not running"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                when {
                                    isPorterAvailable && permanentlyDenied ->
                                        "Allow DroidMode in $backendName settings to freeze apps in $activeProfileLabel."
                                    isPorterAvailable ->
                                        "Grant $backendName access in $activeProfileLabel to freeze apps and sync isolated drawer icons."
                                    isNotInstalled ->
                                        "Install Porter (or Shizuku) to enable App Freezer in $activeProfileLabel."
                                    else ->
                                        "Start Porter to enable App Freezer in $activeProfileLabel."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                            )
                        }
                        Button(
                            shape = CircleShape,
                            onClick = { ShizukuHelper.requestPermission(context) }
                        ) {
                            Text(
                                when {
                                    isPorterAvailable && permanentlyDenied -> "Open"
                                    isPorterAvailable -> "Grant"
                                    isInstalledStopped -> "Open"
                                    isNotInstalled -> "Setup"
                                    else -> "Open"
                                }
                            )
                        }
                    }
                }
            }

            if (legacySidecarInstalled && !isPrivateSpaceLocked) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Isolate sidecar for $activeProfileLabel",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "Legacy shared sidecar detected. Migrate to prevent icon conflicts across Personal and Private Space.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Button(
                            shape = CircleShape,
                            enabled = hasPermission && !isBuildingSidecar,
                            onClick = {
                                scope.launch {
                                    isBuildingSidecar = true
                                    if (selected.isNotEmpty()) {
                                        val res = SidecarBuilder.buildAndInstallSidecar(context, selected, activeUserId)
                                        Toast.makeText(
                                            context,
                                            if (res.isSuccess) "Migrated sidecar for $activeProfileLabel" else "Migration failed: ${res.exceptionOrNull()?.message}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        SidecarBuilder.uninstallSidecarForUser(context, activeUserId)
                                        Toast.makeText(context, "Cleaned up legacy sidecar for $activeProfileLabel", Toast.LENGTH_SHORT).show()
                                    }
                                    isBuildingSidecar = false
                                    if (!isPrivateTabSelected) {
                                        personalSidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                                        personalLegacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context, currentUserId)
                                    }
                                }
                            }
                        ) {
                            Text(if (selected.isNotEmpty()) "Migrate" else "Clean Up")
                        }
                    }
                }
            }

            if (isPrivateSpaceLocked) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    ExpressiveIconBadge(
                        icon = Icons.Rounded.Lock,
                        isActive = true,
                        size = 72.dp,
                        iconSize = 36.dp,
                        activePolygon = MaterialShapes.SoftBurst
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "$activeProfileLabel is Locked",
                        style = MaterialTheme.typography.titleLargeEmphasized
                    )
                    Text(
                        "Unlock $activeProfileLabel from your app drawer first, then tap Refresh to manage or freeze its apps from here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = { scope.launch { AppFreezerController.refreshPrivateSpace(context) } },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Refresh", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
            } else {
                PorterSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search ${selected.size} apps in $activeProfileLabel…"
                )

                if (loading && selected.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveLoadingSpinner(size = 56.dp)
                    }
                } else if (selected.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        ExpressiveIconBadge(
                            icon = if (isPrivateTabSelected) Icons.Rounded.Shield else Icons.Rounded.AcUnit,
                            isActive = true,
                            size = 72.dp,
                            iconSize = 36.dp,
                            activePolygon = MaterialShapes.SoftBurst
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            if (isPrivateTabSelected) "No $activeProfileLabel Apps Selected" else "No Apps in Freezer",
                            style = MaterialTheme.typography.titleLargeEmphasized
                        )
                        Text(
                            if (isPrivateTabSelected) {
                                "Tap 'Select Apps' above to freeze Private Space apps directly from Personal space — no second DroidMode install needed."
                            } else {
                                "Tap 'Select Apps' above to choose applications to freeze."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = { isAppPickerOpen = true },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Add Apps", style = MaterialTheme.typography.labelLargeEmphasized)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 84.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = bottomInset + 32.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredSelected, key = { "${it.userId}:${it.packageName}" }) { app ->
                            FreezeGridItem(
                                app = app,
                                showAppInfoOption = !isPrivateTabSelected,
                                enabled = hasPermission && operation == null,
                                onToggleFreeze = {
                                    scope.launch {
                                        AppFreezerController.setFrozen(context, app.packageName, !app.isFrozen, activeUserId)
                                    }
                                },
                                onLaunch = {
                                    scope.launch {
                                        if (app.isFrozen) {
                                            Toast.makeText(context, "Unfreezing ${app.label}…", Toast.LENGTH_SHORT).show()
                                        }
                                        val launched = AppFreezerController.launchApp(context, app.packageName, activeUserId)
                                        if (!launched) {
                                            Toast.makeText(context, "Cannot launch ${app.label}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                onRemove = {
                                    AppFreezerController.setSelected(context, app.packageName, false, activeUserId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTabPill(
    label: String,
    badge: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!badge.isNullOrBlank()) {
                Spacer(Modifier.size(6.dp))
                Surface(
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberAppIconBitmap(app: FreezableApp): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, app.userId, app.packageName, app.apkPath) {
        value = withContext(Dispatchers.IO) {
            AppFreezerController.loadAppIconBitmap(context, app)?.asImageBitmap()
        }
    }
    return bitmap
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FreezeGridItem(
    app: FreezableApp,
    showAppInfoOption: Boolean,
    enabled: Boolean,
    onToggleFreeze: () -> Unit,
    onLaunch: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val icon = rememberAppIconBitmap(app)
    val grayscaleMatrix = remember { ColorMatrix().apply { setToSaturation(0.2f) } }
    val itemShape = RoundedCornerShape(20.dp)

    Surface(
        shape = itemShape,
        color = if (app.isFrozen) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .combinedClickable(
                onClick = {
                    if (enabled) {
                        if (app.isFrozen) onLaunch() else onToggleFreeze()
                    }
                },
                onLongClick = { showMenu = true }
            )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = app.label,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Fit,
                        colorFilter = if (app.isFrozen) ColorFilter.colorMatrix(grayscaleMatrix) else null,
                        alpha = if (app.isFrozen) 0.55f else 1f
                    )
                } else {
                    Icon(
                        Icons.Rounded.AcUnit,
                        contentDescription = app.label,
                        modifier = Modifier.size(42.dp),
                        tint = if (app.isFrozen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (app.isFrozen) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 4.dp, y = (-4).dp)
                            .size(22.dp)
                            .clip(PolygonShape(MaterialShapes.SoftBurst))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.AcUnit,
                            contentDescription = "Frozen",
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = app.label,
                style = MaterialTheme.typography.labelSmallEmphasized,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (app.isFrozen) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(if (app.isFrozen) "Unfreeze" else "Freeze") },
                    onClick = {
                        showMenu = false
                        onToggleFreeze()
                    },
                    leadingIcon = {
                        Icon(if (app.isFrozen) Icons.Rounded.PlayArrow else Icons.Rounded.AcUnit, null)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Launch App") },
                    onClick = {
                        showMenu = false
                        onLaunch()
                    },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Rounded.Launch, null)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Remove from List") },
                    onClick = {
                        showMenu = false
                        onRemove()
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Delete, null)
                    }
                )
                if (showAppInfoOption) {
                    DropdownMenuItem(
                        text = { Text("App Info") },
                        onClick = {
                            showMenu = false
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", app.packageName, null)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Info, null)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppSelectionScreen(
    title: String,
    apps: List<FreezableApp>,
    onBack: () -> Unit,
    onToggleSelected: (String, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)
    var pickerQuery by remember { mutableStateOf("") }
    val filteredPickerApps = remember(apps, pickerQuery) {
        if (pickerQuery.isBlank()) apps else apps.filter {
            it.label.contains(pickerQuery, ignoreCase = true) || it.packageName.contains(pickerQuery, ignoreCase = true)
        }
    }
    val selectedCount = remember(apps) { apps.count { it.isSelected } }

    PorterScaffold(
        title = title,
        onBack = onBack,
        titleBadge = "$selectedCount selected",
        actions = {
            FilledTonalButton(
                onClick = onBack,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text("Done", style = MaterialTheme.typography.labelMediumEmphasized)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            PorterSearchBar(
                query = pickerQuery,
                onQueryChange = { pickerQuery = it },
                placeholder = "Search ${apps.size} installed apps…"
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                items(filteredPickerApps, key = { "${it.userId}:${it.packageName}" }) { app ->
                    val icon = rememberAppIconBitmap(app)
                    val rowShape = RoundedCornerShape(18.dp)
                    Surface(
                        shape = rowShape,
                        color = if (app.isSelected) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .combinedClickable(onClick = { onToggleSelected(app.packageName, !app.isSelected) })
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Checkbox(
                                checked = app.isSelected,
                                onCheckedChange = { onToggleSelected(app.packageName, it) }
                            )
                            if (icon != null) {
                                Image(
                                    icon,
                                    null,
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Icon(Icons.Rounded.AcUnit, null, Modifier.size(40.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    app.label,
                                    style = MaterialTheme.typography.bodyLargeEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    app.packageName,
                                    style = DroidModeTheme.text.packageId,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (app.isFrozen) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Text(
                                        "Frozen",
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
