package dev.zax4r0.droidmode.ui.screens.freezer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.components.ExpressiveActionBar
import dev.zax4r0.droidmode.ui.components.ExpressiveHeroSection
import dev.zax4r0.droidmode.ui.components.ExpressiveIconBadge
import dev.zax4r0.droidmode.ui.components.HeroAccentStyle
import dev.zax4r0.droidmode.ui.components.HeroWithFloatingTabs
import dev.zax4r0.droidmode.ui.components.rememberHeroPalette
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.utils.ShizukuHelper
import eu.darken.porter.sdk.PorterAvailability

/** Renders the App Freezer hero banner, optional Personal/Private floating tabs, and action bar. */
@Composable
internal fun FreezerHeroAndActions(
    isPrivateTabSelected: Boolean,
    runningInsidePrivateSpace: Boolean,
    showProfileTabs: Boolean,
    isPrivateSpaceUnlocked: Boolean,
    isPrivateSpaceLocked: Boolean,
    activeProfileLabel: String,
    localProfileLabel: String,
    selectedCount: Int,
    frozenCount: Int,
    allFrozen: Boolean,
    sidecarInstalled: Boolean,
    bridgeRunning: Boolean,
    hasPermission: Boolean,
    isOperationBusy: Boolean,
    onSelectPersonal: () -> Unit,
    onSelectPrivate: () -> Unit,
    onBulkAction: () -> Unit,
    onAddApps: () -> Unit,
) {
    val heroPalette = rememberHeroPalette(
        if (isPrivateTabSelected || runningInsidePrivateSpace) HeroAccentStyle.Privacy else HeroAccentStyle.Primary,
    )
    val heroLabel = when {
        isPrivateTabSelected -> activeProfileLabel
        runningInsidePrivateSpace -> localProfileLabel
        else -> "App Freezer"
    }
    val heroMetric = if (isPrivateSpaceLocked) "Locked" else "$frozenCount"
    val heroUnit = if (isPrivateSpaceLocked) "" else "of $selectedCount"
    val heroDetail = when {
        isPrivateSpaceLocked -> "Unlock $heroLabel in app drawer"
        selectedCount == 0 -> "Select apps to freeze & isolate"
        isPrivateTabSelected && sidecarInstalled && bridgeRunning -> "Bridge active · $frozenCount frozen"
        sidecarInstalled -> "Sidecar synced · $frozenCount frozen"
        else -> "$frozenCount frozen · ${selectedCount - frozenCount} active"
    }
    val heroIcon = when {
        isPrivateSpaceLocked -> Icons.Rounded.Lock
        isPrivateTabSelected || runningInsidePrivateSpace -> Icons.Rounded.Shield
        else -> Icons.Rounded.AcUnit
    }
    val heroBadge = if (isPrivateTabSelected || runningInsidePrivateSpace) {
        MaterialShapes.Cookie12Sided
    } else {
        MaterialShapes.SoftBurst
    }

    Spacer(Modifier.height(AppSpacing.ScreenTop))
    if (showProfileTabs) {
        val psShortLabel = if (isPrivateSpaceUnlocked) "Private" else "Locked"
        HeroWithFloatingTabs(
            label = heroLabel,
            metric = heroMetric,
            unit = heroUnit,
            detail = heroDetail,
            icon = heroIcon,
            badgePolygon = heroBadge,
            palette = heroPalette,
            tabLabels = listOf("Personal", psShortLabel),
            selectedTab = if (isPrivateTabSelected) 1 else 0,
            onSelectTab = { idx -> if (idx == 0) onSelectPersonal() else onSelectPrivate() },
        )
    } else {
        ExpressiveHeroSection(
            label = heroLabel,
            metric = heroMetric,
            unit = heroUnit,
            detail = heroDetail,
            icon = heroIcon,
            badgePolygon = heroBadge,
            palette = heroPalette,
        )
    }
    Spacer(Modifier.height(AppSpacing.HeroToContent))

    if (!isPrivateSpaceLocked) {
        ExpressiveActionBar(
            primaryLabel = if (allFrozen) "Unfreeze all" else "Freeze all",
            primaryIcon = if (allFrozen) Icons.Rounded.PlayArrow else Icons.Rounded.AcUnit,
            primaryEnabled = hasPermission && selectedCount > 0 && !isOperationBusy,
            containerColor = heroPalette.accent,
            contentColor = heroPalette.onAccent,
            onPrimaryClick = onBulkAction,
            secondaryIcon = Icons.Rounded.Add,
            secondaryContentDescription = "Select Apps",
            onSecondaryClick = onAddApps,
        )
        Spacer(Modifier.height(AppSpacing.InlineGap))
    }
}

/** Displays compact permission, legacy sidecar, and Private Space bridge status banners. */
@Composable
internal fun FreezerStatusBanners(
    hasPermission: Boolean,
    isPorterAvailable: Boolean,
    permanentlyDenied: Boolean,
    porterAvailability: PorterAvailability?,
    backendName: String,
    activeProfileLabel: String,
    legacySidecarInstalled: Boolean,
    isPrivateSpaceLocked: Boolean,
    isPrivateTabSelected: Boolean,
    sidecarInstalled: Boolean,
    bridgeRunning: Boolean,
    hasSelectedApps: Boolean,
    isBuildingSidecar: Boolean,
    onMigrateSidecar: () -> Unit,
) {
    val context = LocalContext.current

    if (isPrivateTabSelected && !isPrivateSpaceLocked && hasSelectedApps) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                Icon(
                    if (sidecarInstalled && bridgeRunning) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = when {
                        sidecarInstalled && bridgeRunning -> "Drawer Bridge active · Tap greyscale icons to launch"
                        sidecarInstalled -> "Private Space sidecar synced from Personal space"
                        else -> "Use Sync icon in top bar for greyscale drawer icons"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (!hasPermission) {
        val isNotInstalled = porterAvailability is PorterAvailability.NotInstalled
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.RowPaddingHorizontal, vertical = AppSpacing.ItemGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            isPorterAvailable && permanentlyDenied -> "$backendName permission denied"
                            isPorterAvailable -> "$backendName permission required"
                            isNotInstalled -> "Porter not installed"
                            else -> "Porter not running"
                        },
                        style = MaterialTheme.typography.titleSmallEmphasized,
                    )
                    Text(
                        when {
                            isPorterAvailable && permanentlyDenied -> "Allow DroidMode in $backendName settings."
                            isPorterAvailable -> "Grant $backendName access to freeze apps in $activeProfileLabel."
                            isNotInstalled -> "Install Porter (or Shizuku) to enable App Freezer."
                            else -> "Start Porter to enable App Freezer."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    shape = CircleShape,
                    onClick = { ShizukuHelper.requestPermission(context) },
                ) {
                    Text(
                        when {
                            isPorterAvailable && !permanentlyDenied -> "Grant"
                            isNotInstalled -> "Setup"
                            else -> "Open"
                        },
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
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.RowPaddingHorizontal, vertical = AppSpacing.ItemGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Isolate sidecar for $activeProfileLabel", style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(
                        "Legacy shared sidecar detected. Migrate to avoid cross-profile conflicts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    shape = CircleShape,
                    enabled = hasPermission && !isBuildingSidecar,
                    onClick = onMigrateSidecar,
                ) {
                    Text(if (hasSelectedApps) "Migrate" else "Clean Up")
                }
            }
        }
    }
}

/** Empty state shown when no apps are selected for freezing yet. */
@Composable
internal fun FreezerEmptyState(
    isPrivateTabSelected: Boolean,
    profileLabel: String,
    onAddApps: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ExpressiveIconBadge(
            icon = if (isPrivateTabSelected) Icons.Rounded.Shield else Icons.Rounded.AcUnit,
            isActive = true,
            size = AppSpacing.HeroBadgeSize,
            iconSize = 34.dp,
            activePolygon = MaterialShapes.SoftBurst,
        )
        Spacer(Modifier.height(18.dp))
        Text(
            if (isPrivateTabSelected) "No $profileLabel Apps Selected" else "No Apps in Freezer",
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
        )
        Text(
            if (isPrivateTabSelected) {
                "Tap Add Apps to freeze Private Space apps directly from Personal space."
            } else {
                "Tap Add Apps to choose applications to freeze."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = AppSpacing.InlineGap),
        )
        Spacer(Modifier.height(AppSpacing.HeroToContent))
        Button(onClick = onAddApps, shape = CircleShape) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.size(AppSpacing.InlineGap))
            Text("Add Apps", style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}

/** Empty state shown when Private Space is locked in the launcher. */
@Composable
internal fun FreezerLockedState(
    profileLabel: String,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ExpressiveIconBadge(
            icon = Icons.Rounded.Lock,
            isActive = true,
            size = AppSpacing.HeroBadgeSize,
            iconSize = 34.dp,
            activePolygon = MaterialShapes.SoftBurst,
        )
        Spacer(Modifier.height(18.dp))
        Text("$profileLabel is Locked", style = MaterialTheme.typography.titleLargeEmphasized)
        Text(
            "Unlock $profileLabel from your app drawer first, then tap Refresh.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = AppSpacing.InlineGap),
        )
        Spacer(Modifier.height(AppSpacing.HeroToContent))
        Button(onClick = onRefresh, shape = CircleShape) {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
            Spacer(Modifier.size(AppSpacing.InlineGap))
            Text("Refresh", style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}
