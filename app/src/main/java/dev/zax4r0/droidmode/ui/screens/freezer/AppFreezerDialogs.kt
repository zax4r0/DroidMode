package dev.zax4r0.droidmode.ui.screens.freezer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.features.freezer.FreezableApp
import dev.zax4r0.droidmode.features.widgets.AppFreezerWidgetProvider
import dev.zax4r0.droidmode.features.widgets.DroidModeWidgetsUpdater
import dev.zax4r0.droidmode.ui.components.PorterScaffold
import dev.zax4r0.droidmode.ui.components.PorterSearchBar
import dev.zax4r0.droidmode.ui.components.connectedGroupShape
import dev.zax4r0.droidmode.ui.components.groupPositionFor
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme

/** Overflow menu consolidating secondary App Freezer actions out of the main canvas chrome. */
@Composable
internal fun FreezerOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    canExport: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
    showPinWidget: Boolean,
    canPinWidget: Boolean,
    autoFreezeExit: Boolean,
    onToggleAutoFreezeExit: () -> Unit,
    autoFreezeLock: Boolean,
    onToggleAutoFreezeLock: () -> Unit,
    hasUsageAccess: Boolean,
    backendName: String,
    onGrantUsageAccess: () -> Unit,
    showRemoveSidecar: Boolean,
    canRemoveSidecar: Boolean,
    activeProfileLabel: String,
    onRemoveSidecar: () -> Unit,
) {
    val context = LocalContext.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Export Settings Backup") },
            leadingIcon = { Icon(Icons.Rounded.FileUpload, null) },
            enabled = canExport,
            onClick = { onDismiss(); onExport() },
        )
        DropdownMenuItem(
            text = { Text("Import Settings Backup") },
            leadingIcon = { Icon(Icons.Rounded.FileDownload, null) },
            onClick = { onDismiss(); onImport() },
        )
        if (showPinWidget) {
            DropdownMenuItem(
                text = { Text("Pin Freezer Widget") },
                leadingIcon = { Icon(Icons.Rounded.Widgets, null) },
                enabled = canPinWidget,
                onClick = {
                    onDismiss()
                    DroidModeWidgetsUpdater.requestPinWidget(
                        context, AppFreezerWidgetProvider::class.java, "App Freezer",
                    )
                },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                ) {
                    Checkbox(checked = autoFreezeExit, onCheckedChange = null)
                    Text("Auto-freeze on app exit")
                }
            },
            onClick = onToggleAutoFreezeExit,
        )
        DropdownMenuItem(
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                ) {
                    Checkbox(checked = autoFreezeLock, onCheckedChange = null)
                    Text("Auto-freeze on screen lock")
                }
            },
            onClick = onToggleAutoFreezeLock,
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = {
                Text(if (hasUsageAccess) "Usage Access: Granted" else "Grant Usage Access ($backendName)")
            },
            leadingIcon = {
                Icon(if (hasUsageAccess) Icons.Rounded.CheckCircle else Icons.Rounded.Security, null)
            },
            onClick = onGrantUsageAccess,
        )
        if (showRemoveSidecar) {
            DropdownMenuItem(
                text = { Text("Remove Sidecar ($activeProfileLabel)") },
                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                enabled = canRemoveSidecar,
                onClick = { onDismiss(); onRemoveSidecar() },
            )
        }
    }
}

/** Multi-select picker screen for choosing which apps appear in the App Freezer grid. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppSelectionScreen(
    title: String,
    apps: List<FreezableApp>,
    onBack: () -> Unit,
    onToggleSelected: (String, Boolean) -> Unit,
) {
    BackHandler(onBack = onBack)
    var pickerQuery by rememberSaveable { mutableStateOf("") }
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
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.padding(end = AppSpacing.InlineGap),
            ) {
                Text("Done", style = MaterialTheme.typography.labelMediumEmphasized)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize(),
        ) {
            PorterSearchBar(
                query = pickerQuery,
                onQueryChange = { pickerQuery = it },
                placeholder = "Search ${apps.size} installed apps…",
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.ConnectedGap),
                contentPadding = PaddingValues(
                    start = AppSpacing.ScreenHorizontal,
                    end = AppSpacing.ScreenHorizontal,
                    top = AppSpacing.ScreenTop,
                    bottom = padding.calculateBottomPadding() + AppSpacing.ScreenBottom,
                ),
            ) {
                itemsIndexed(
                    items = filteredPickerApps,
                    key = { _, app -> "${app.userId}:${app.packageName}" },
                    contentType = { _, _ -> "selectable_app_row" },
                ) { index, app ->
                    val icon = rememberAppIconBitmap(app)
                    val rowShape = connectedGroupShape(groupPositionFor(index, filteredPickerApps.size))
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
                            .combinedClickable(onClick = { onToggleSelected(app.packageName, !app.isSelected) }),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.ItemGap, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
                        ) {
                            Checkbox(
                                checked = app.isSelected,
                                onCheckedChange = { onToggleSelected(app.packageName, it) },
                            )
                            if (icon != null) {
                                Image(
                                    icon,
                                    null,
                                    Modifier
                                        .size(AppSpacing.IconWellSize)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            } else {
                                Icon(Icons.Rounded.AcUnit, null, Modifier.size(AppSpacing.IconWellSize))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    app.label,
                                    style = MaterialTheme.typography.bodyLargeEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    app.packageName,
                                    style = DroidModeTheme.text.packageId,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (app.isFrozen) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ) {
                                    Text(
                                        "Frozen",
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
