package dev.zax4r0.droidmode.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.components.AboutDialog
import dev.zax4r0.droidmode.ui.components.OpenSourceLicensesDialog
import dev.zax4r0.droidmode.ui.components.PorterScaffold
import dev.zax4r0.droidmode.ui.screens.AnimatorScreen
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.QuickSettingsTileManager
import dev.zax4r0.droidmode.utils.SettingsHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import dev.zax4r0.droidmode.utils.UpdateManager
import kotlinx.coroutines.launch

/**
 * Settings, OTA updates, Quick Settings tiles, home-screen widgets, permissions, and app info.
 */
@Composable
fun SettingsScreen(
    bottomInset: Dp = 0.dp,
    onMenuClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPrivateSpace = remember { ProfileHelper.isPrivateSpace(context) }

    val isPorterRunning by ShizukuHelper.isAvailable.collectAsStateWithLifecycle()
    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsStateWithLifecycle()
    val activeBackend by ShizukuHelper.backend.collectAsStateWithLifecycle()
    val porterAvailability by ShizukuHelper.availability.collectAsStateWithLifecycle()
    val backendName = ShizukuHelper.activeBackendLabel(activeBackend)
    val hasWriteSecure = remember(hasPorterPermission) {
        SettingsHelper.hasWriteSecureSettings(context)
    }

    var showCaffeineVariantDialog by remember { mutableStateOf(false) }
    var showNetworkVariantDialog by remember { mutableStateOf(false) }
    var showSmartNetTileDialog by remember { mutableStateOf(false) }
    var showAnimatorVariantDialog by remember { mutableStateOf(false) }
    var showAnimatorScreen by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    if (showAnimatorScreen) {
        AnimatorScreen(
            bottomInset = bottomInset,
            onBack = { showAnimatorScreen = false },
        )
        return
    }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    val availableUpdate by UpdateManager.availableUpdate.collectAsStateWithLifecycle()
    val downloadState by UpdateManager.downloadState.collectAsStateWithLifecycle()
    val includePreReleases by UpdateManager.includePreReleases.collectAsStateWithLifecycle()

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Cannot open browser: $url", Toast.LENGTH_SHORT).show()
        }
    }

    fun addTile(serviceClass: Class<*>, title: String, @DrawableRes iconRes: Int) {
        scope.launch {
            QuickSettingsTileManager.addTileToLast(context, serviceClass, title, iconRes) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val checkForUpdates: () -> Unit = {
        when (downloadState) {
            is UpdateManager.DownloadState.Downloading -> showUpdateDialog = true
            is UpdateManager.DownloadState.ReadyToInstall -> UpdateManager.installDownloadedUpdate(context)
            else -> {
                if (availableUpdate?.isUpdateAvailable == true) {
                    showUpdateDialog = true
                } else if (!isCheckingUpdate) {
                    scope.launch {
                        isCheckingUpdate = true
                        val info = UpdateManager.checkForUpdate(context)
                        isCheckingUpdate = false
                        if (info != null && info.isUpdateAvailable) {
                            showUpdateDialog = true
                        } else {
                            Toast.makeText(
                                context,
                                "You are using the latest version (v${UpdateManager.getCurrentVersion(context)})",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            }
        }
    }

    if (showCaffeineVariantDialog) {
        CaffeineVariantDialog(
            onDismiss = { showCaffeineVariantDialog = false },
            onAddTile = ::addTile,
        )
    }
    if (showNetworkVariantDialog) {
        NetworkVariantDialog(
            onDismiss = { showNetworkVariantDialog = false },
            onAddTile = ::addTile,
        )
    }
    if (showSmartNetTileDialog) {
        SmartNetTileDialog(
            onDismiss = { showSmartNetTileDialog = false },
            onAddTile = ::addTile,
        )
    }
    if (showAnimatorVariantDialog) {
        AnimatorVariantDialog(
            onDismiss = { showAnimatorVariantDialog = false },
            onAddTile = ::addTile,
        )
    }
    if (showAboutDialog) {
        AboutDialog(
            onDismiss = { showAboutDialog = false },
            onOpenUrl = { url -> showAboutDialog = false; openUrl(url) },
        )
    }
    if (showLicensesDialog) {
        OpenSourceLicensesDialog(
            onDismiss = { showLicensesDialog = false },
            onOpenUrl = { url -> showLicensesDialog = false; openUrl(url) },
        )
    }
    if (showUpdateDialog && availableUpdate != null) {
        UpdateAvailableDialog(
            update = availableUpdate!!,
            downloadState = downloadState,
            onDismiss = { showUpdateDialog = false },
            onOpenUrl = ::openUrl,
        )
    }

    PorterScaffold(
        title = "Settings & About",
        onMenuClick = onMenuClick,
        titleBadge = "v${UpdateManager.getCurrentVersion(context)}",
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize(),
            contentPadding = PaddingValues(
                top = AppSpacing.ScreenTop,
                bottom = padding.calculateBottomPadding() + bottomInset + AppSpacing.ScreenBottom,
            ),
        ) {
            updatesSection(
                isCheckingUpdate = isCheckingUpdate,
                availableUpdate = availableUpdate,
                downloadState = downloadState,
                includePreReleases = includePreReleases,
                onCheckUpdates = checkForUpdates,
                onTogglePreRelease = { UpdateManager.setIncludePreReleases(context, it) },
            )

            if (!isPrivateSpace) {
                powerToolsSection(
                    onOpenAnimator = { showAnimatorScreen = true },
                )
                quickSettingsTilesSection(
                    onAddCaffeine = { showCaffeineVariantDialog = true },
                    onAddSmartNet = { showSmartNetTileDialog = true },
                    onAddNetwork = { showNetworkVariantDialog = true },
                    onAddAnimator = { showAnimatorVariantDialog = true },
                )
                widgetsSection()
            }

            permissionsSection(
                isPrivateSpace = isPrivateSpace,
                isPorterRunning = isPorterRunning,
                hasPorterPermission = hasPorterPermission,
                hasWriteSecure = hasWriteSecure,
                backendName = backendName,
                porterAvailability = porterAvailability,
            )

            aboutSection(
                onOpenAbout = { showAboutDialog = true },
                onOpenLicenses = { showLicensesDialog = true },
                onOpenUrl = ::openUrl,
            )
        }
    }
}
