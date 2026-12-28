package dev.zax4r0.droidmode.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.ui.PorterScaffold
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion
import dev.zax4r0.droidmode.ui.theme.expressiveSharedAxisTransition
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.launch

@Composable
fun CellularScreen(
    bottomInset: Dp = 0.dp,
    initialSubTab: Int = 0,
    onMenuClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var subTab by rememberSaveable { mutableIntStateOf(initialSubTab) }
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsState()
    val isNetworkLoading by NetworkModeController.isLoading.collectAsState()

    PorterScaffold(
        title = "Cellular & Dual SIM",
        onMenuClick = onMenuClick,
        titleBadge = if (hasPorterPermission) "Porter Ready" else null,
        actions = {
            IconButton(
                onClick = { scope.launch { NetworkModeController.refresh(context) } },
                enabled = !isNetworkLoading,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh SIMs")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            PrimaryTabRow(
                selectedTabIndex = subTab,
                containerColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    text = { Text("SIMs & 5G Radios", style = MaterialTheme.typography.labelLargeEmphasized) },
                    icon = { Icon(Icons.Rounded.SimCard, contentDescription = null) }
                )
                Tab(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    text = { Text("Smart Net Engine", style = MaterialTheme.typography.labelLargeEmphasized) },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) }
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = subTab,
                    transitionSpec = {
                        expressiveSharedAxisTransition(
                            forward = targetState >= initialState,
                            reducedMotion = reducedMotion,
                            rtl = isRtl
                        )
                    },
                    label = "cellularTabAnim"
                ) { target ->
                    when (target) {
                        0 -> SimManagerScreen(bottomInset = bottomInset, includeScaffold = false)
                        else -> SmartNetworkScreen(bottomInset = bottomInset, includeScaffold = false)
                    }
                }
            }
        }
    }
}
