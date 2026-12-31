package dev.zax4r0.droidmode.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.ui.components.WhatsNewDialog
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.StatusShape
import dev.zax4r0.droidmode.ui.screens.freezer.AppFreezerScreen
import dev.zax4r0.droidmode.ui.screens.home.HomeScreen
import dev.zax4r0.droidmode.ui.screens.settings.SettingsScreen
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion
import dev.zax4r0.droidmode.ui.theme.expressiveSharedAxisTransition
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import dev.zax4r0.droidmode.utils.UpdateManager
import kotlinx.coroutines.launch

private data class DrawerNavItem(
    val index: Int,
    val label: String,
    val icon: ImageVector
)

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPrivateSpace = remember { ProfileHelper.isPrivateSpace(context) }
    val defaultTab = if (isPrivateSpace) 1 else 0
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var selectedTab by rememberSaveable { mutableIntStateOf(defaultTab) }
    val showWhatsNew by UpdateManager.showWhatsNew.collectAsStateWithLifecycle()
    val isShizukuAvailable by ShizukuHelper.isAvailable.collectAsStateWithLifecycle()
    val hasShizukuPermission by ShizukuHelper.hasPermission.collectAsStateWithLifecycle()
    val activeBackend by ShizukuHelper.backend.collectAsStateWithLifecycle()
    val incompatibility by ShizukuHelper.incompatibility.collectAsStateWithLifecycle()
    val backendName = ShizukuHelper.activeBackendLabel(activeBackend)
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val primaryItems = remember(isPrivateSpace) {
        if (isPrivateSpace) {
            listOf(
                DrawerNavItem(1, "App Freezer", Icons.Rounded.AcUnit)
            )
        } else {
            listOf(
                DrawerNavItem(0, "Home", Icons.Rounded.Home),
                DrawerNavItem(1, "App Freezer", Icons.Rounded.AcUnit),
                DrawerNavItem(2, "Cellular & Dual SIM", Icons.Rounded.CellTower),
                DrawerNavItem(3, "Wi-Fi Priority", Icons.Rounded.Wifi)
            )
        }
    }

    if (showWhatsNew) {
        val currentVersion = remember { UpdateManager.getCurrentVersion(context) }
        val highlights = remember(currentVersion) { UpdateManager.getWhatsNewHighlights(currentVersion) }
        WhatsNewDialog(
            versionName = currentVersion,
            items = highlights,
            onDismiss = { UpdateManager.dismissWhatsNew(context) }
        )
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    BackHandler(enabled = !drawerState.isOpen && selectedTab != defaultTab) {
        selectedTab = defaultTab
    }

    val shizukuStatus = when {
        hasShizukuPermission -> ExpressiveStatus.Success
        isShizukuAvailable -> ExpressiveStatus.Warning
        else -> ExpressiveStatus.Error
    }
    val shizukuSubtitle = when {
        hasShizukuPermission -> "$backendName Ready"
        isShizukuAvailable -> "$backendName detected (Authorize)"
        incompatibility != null -> if (incompatibility!!.serverTooOld) "Update Porter" else "Update DroidMode for Porter"
        else -> "Porter not running"
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(308.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isPrivateSpace) {
                            Text(
                                text = "Private Space • Freezer Only",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusShape(
                                status = shizukuStatus,
                                size = 20.dp,
                                description = shizukuSubtitle
                            )
                            Text(
                                text = shizukuSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Text(
                        text = "Tools",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )

                    primaryItems.forEach { item ->
                        val isSelected = selectedTab == item.index
                        NavigationDrawerItem(
                            label = {
                                Text(
                                    item.label,
                                    style = if (isSelected) {
                                        MaterialTheme.typography.labelLargeEmphasized
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    }
                                )
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            selected = isSelected,
                            onClick = {
                                selectedTab = item.index
                                scope.launch { drawerState.close() }
                            },
                            shape = CircleShape,
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                unselectedContainerColor = Color.Transparent,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )

                    Text(
                        text = "Other",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )

                    val settingsSelected = selectedTab == 4
                    NavigationDrawerItem(
                        label = {
                            Text(
                                "Settings & About",
                                style = if (settingsSelected) {
                                    MaterialTheme.typography.labelLargeEmphasized
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                }
                            )
                        },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        selected = settingsSelected,
                        onClick = {
                            selectedTab = 4
                            scope.launch { drawerState.close() }
                        },
                        shape = CircleShape,
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            unselectedContainerColor = Color.Transparent,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    ) {
        val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
        val effectiveTab = if (isPrivateSpace && selectedTab != 1 && selectedTab != 4) 1 else selectedTab
        AnimatedContent(
            targetState = effectiveTab,
            transitionSpec = {
                expressiveSharedAxisTransition(
                    forward = targetState >= initialState,
                    reducedMotion = reducedMotion,
                    rtl = isRtl
                )
            },
            label = "mainDrawerTransition"
        ) { tab ->
            when (tab) {
                0 -> HomeScreen(
                    bottomInset = 0.dp,
                    onNavigateToTab = { selectedTab = it },
                    onOpenFreezer = { selectedTab = 1 },
                    onMenuClick = openDrawer
                )
                1 -> AppFreezerScreen(
                    bottomInset = 0.dp,
                    onBack = null,
                    onMenuClick = openDrawer
                )
                2 -> CellularScreen(
                    bottomInset = 0.dp,
                    onMenuClick = openDrawer
                )
                3 -> WifiPriorityScreen(
                    bottomInset = 0.dp,
                    onMenuClick = openDrawer
                )
                else -> SettingsScreen(
                    bottomInset = 0.dp,
                    onMenuClick = openDrawer
                )
            }
        }
    }
}
