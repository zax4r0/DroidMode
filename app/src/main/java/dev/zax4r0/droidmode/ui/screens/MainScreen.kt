package dev.zax4r0.droidmode.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.ui.WhatsNewDialog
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
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val showWhatsNew by UpdateManager.showWhatsNew.collectAsState()
    val isShizukuAvailable by ShizukuHelper.isAvailable.collectAsState()
    val hasShizukuPermission by ShizukuHelper.hasPermission.collectAsState()

    val primaryItems = remember {
        listOf(
            DrawerNavItem(0, "Home", Icons.Outlined.Home),
            DrawerNavItem(1, "App Freezer", Icons.Outlined.AcUnit),
            DrawerNavItem(2, "Cellular & Dual SIM", Icons.Outlined.CellTower),
            DrawerNavItem(3, "Wi-Fi Priority", Icons.Outlined.Wifi)
        )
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

    BackHandler(enabled = !drawerState.isOpen && selectedTab != 0) {
        selectedTab = 0
    }

    val shizukuSubtitle = when {
        hasShizukuPermission -> "Shizuku mode (Ready)"
        isShizukuAvailable -> "Shizuku detected (Authorize)"
        else -> "Shizuku not running"
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(304.dp),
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
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = shizukuSubtitle,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "Tools",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )

                    primaryItems.forEach { item ->
                        NavigationDrawerItem(
                            label = { Text(item.label, fontSize = 14.sp) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            selected = selectedTab == item.index,
                            onClick = {
                                selectedTab = item.index
                                scope.launch { drawerState.close() }
                            },
                            shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                unselectedContainerColor = Color.Transparent,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.padding(end = 12.dp, bottom = 2.dp)
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Text(
                        text = "Other",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )

                    NavigationDrawerItem(
                        label = { Text("Settings & About", fontSize = 14.sp) },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        selected = selectedTab == 4,
                        onClick = {
                            selectedTab = 4
                            scope.launch { drawerState.close() }
                        },
                        shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            unselectedContainerColor = Color.Transparent,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.padding(end = 12.dp, bottom = 2.dp)
                    )
                }
            }
        }
    ) {
        val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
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
