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
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.zax4r0.droidmode.features.freezer.AppFreezerController
import dev.zax4r0.droidmode.features.freezer.AppTrackerManager
import dev.zax4r0.droidmode.features.freezer.FreezableApp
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppFreezerScreen(
    bottomInset: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val apps by AppFreezerController.apps.collectAsState()
    val loading by AppFreezerController.isLoading.collectAsState()
    val operation by AppFreezerController.operation.collectAsState()
    val isPorterAvailable by ShizukuHelper.isAvailable.collectAsState()
    val hasPermission by ShizukuHelper.hasPermission.collectAsState()
    val permanentlyDenied by ShizukuHelper.permanentlyDenied.collectAsState()
    val activeBackend by ShizukuHelper.backend.collectAsState()
    val porterAvailability by ShizukuHelper.availability.collectAsState()
    val backendName = ShizukuHelper.activeBackendLabel(activeBackend)
    var query by remember { mutableStateOf("") }
    var isBuildingSidecar by remember { mutableStateOf(false) }
    val currentUserId = remember { SidecarBuilder.currentUserId() }
    val isPrivateSpace = remember { ProfileHelper.isPrivateSpace(context) }
    val profileLabel = remember { SidecarBuilder.getProfileLabel(context, currentUserId) }
    var sidecarInstalled by remember { mutableStateOf(SidecarBuilder.isSidecarInstalled(context, currentUserId)) }
    var legacySidecarInstalled by remember { mutableStateOf(SidecarBuilder.isLegacySidecarInstalled(context)) }
    var isAppPickerOpen by remember { mutableStateOf(false) }
    var autoFreezeExit by remember { mutableStateOf(AppFreezerController.isAutoFreezeOnExit(context)) }
    var autoFreezeLock by remember { mutableStateOf(AppFreezerController.isAutoFreezeOnLock(context)) }
    var hasUsageAccess by remember { mutableStateOf(AppTrackerManager.hasUsageStatsPermission(context)) }
    var showMoreMenu by remember { mutableStateOf(false) }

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

    LaunchedEffect(Unit) {
        AppFreezerController.refresh(context)
        sidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
        legacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    AppFreezerController.refresh(context)
                    sidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                    legacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val selected = apps.filter { it.isSelected }
    val filteredSelected = remember(selected, query) {
        if (query.isBlank()) selected else selected.filter {
            it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }
    }

    if (isAppPickerOpen) {
        AppSelectionScreen(
            apps = apps,
            onBack = { isAppPickerOpen = false },
            onToggleSelected = { pkg, isSelected ->
                AppFreezerController.setSelected(context, pkg, isSelected)
            }
        )
        return
    }

    PorterScaffold(
        title = "App Freezer",
        onBack = onBack,
        onMenuClick = onMenuClick,
        titleBadge = if (currentUserId != 0) {
            "$profileLabel • ${selected.count { it.isFrozen }}/${selected.size} frozen"
        } else {
            "${selected.count { it.isFrozen }}/${selected.size} frozen"
        },
        actions = {
            IconButton(
                onClick = { exportLauncher.launch("droidmode_backup_${System.currentTimeMillis()}.json") },
                enabled = selected.isNotEmpty()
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
                            text = { Text("Remove Sidecar Icons ($profileLabel)") },
                            leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                            enabled = hasPermission && !isBuildingSidecar,
                            onClick = {
                                showMoreMenu = false
                                scope.launch {
                                    isBuildingSidecar = true
                                    val removed = SidecarBuilder.uninstallSidecarForCurrentUser(context)
                                    isBuildingSidecar = false
                                    sidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                                    legacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context)
                                    Toast.makeText(
                                        context,
                                        if (removed) "Removed sidecar icons for $profileLabel" else "No sidecar removed",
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
                    onClick = { scope.launch { AppFreezerController.performBulkAction(context) } }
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
                            val result = SidecarBuilder.buildAndInstallSidecar(context, selected)
                            isBuildingSidecar = false
                            sidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                            legacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context)
                            if (result.isSuccess) {
                                Toast.makeText(
                                    context,
                                    "Isolated sidecar synced for $profileLabel (${result.getOrNull()} icons)",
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

                if (!isPrivateSpace) {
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
                                        "Allow DroidMode in $backendName settings to freeze apps in $profileLabel."
                                    isPorterAvailable ->
                                        "Grant $backendName access in $profileLabel to freeze apps and sync isolated drawer icons."
                                    isNotInstalled ->
                                        "Install Porter (or Shizuku) to enable App Freezer in $profileLabel."
                                    else ->
                                        "Start Porter to enable App Freezer in $profileLabel."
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

            if (legacySidecarInstalled) {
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
                                "Isolate sidecar for $profileLabel",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "Legacy shared sidecar detected. Migrate to prevent icon conflicts across Personal, Work, and Private Space.",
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
                                        val res = SidecarBuilder.buildAndInstallSidecar(context, selected)
                                        Toast.makeText(
                                            context,
                                            if (res.isSuccess) "Migrated sidecar for $profileLabel" else "Migration failed: ${res.exceptionOrNull()?.message}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        SidecarBuilder.uninstallSidecarForCurrentUser(context)
                                        Toast.makeText(context, "Cleaned up legacy sidecar for $profileLabel", Toast.LENGTH_SHORT).show()
                                    }
                                    isBuildingSidecar = false
                                    sidecarInstalled = SidecarBuilder.isSidecarInstalled(context, currentUserId)
                                    legacySidecarInstalled = SidecarBuilder.isLegacySidecarInstalled(context)
                                }
                            }
                        ) {
                            Text(if (selected.isNotEmpty()) "Migrate" else "Clean Up")
                        }
                    }
                }
            }

            PorterSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search ${selected.size} apps in freezer…"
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
                        icon = Icons.Rounded.AcUnit,
                        isActive = true,
                        size = 72.dp,
                        iconSize = 36.dp,
                        activePolygon = MaterialShapes.SoftBurst
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "No Apps in Freezer",
                        style = MaterialTheme.typography.titleLargeEmphasized
                    )
                    Text(
                        "Tap 'Select Apps' above to choose applications to freeze.",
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
                    items(filteredSelected, key = { it.packageName }) { app ->
                        FreezeGridItem(
                            app = app,
                            enabled = hasPermission && operation == null,
                            onToggleFreeze = {
                                scope.launch {
                                    AppFreezerController.setFrozen(context, app.packageName, !app.isFrozen)
                                }
                            },
                            onLaunch = {
                                scope.launch {
                                    if (app.isFrozen) {
                                        Toast.makeText(context, "Unfreezing ${app.label}…", Toast.LENGTH_SHORT).show()
                                        AppFreezerController.setFrozen(context, app.packageName, false)
                                        delay(150)
                                    }
                                    val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                    if (launchIntent != null) {
                                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(launchIntent)
                                        AppTrackerManager.startTracking(context.applicationContext, app.packageName)
                                    } else {
                                        Toast.makeText(context, "Cannot launch ${app.label}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onRemove = {
                                AppFreezerController.setSelected(context, app.packageName, false)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FreezeGridItem(
    app: FreezableApp,
    enabled: Boolean,
    onToggleFreeze: () -> Unit,
    onLaunch: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val icon = remember(app.packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(app.packageName).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
    }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppSelectionScreen(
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
        title = "Select Apps",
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
                items(filteredPickerApps, key = { it.packageName }) { app ->
                    val context = LocalContext.current
                    val icon = remember(app.packageName) {
                        runCatching {
                            context.packageManager.getApplicationIcon(app.packageName).toBitmap(96, 96).asImageBitmap()
                        }.getOrNull()
                    }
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
