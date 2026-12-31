package dev.zax4r0.droidmode.ui.screens.freezer

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import dev.zax4r0.droidmode.features.freezer.AppFreezerController
import dev.zax4r0.droidmode.features.freezer.FreezableApp
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Asynchronously loads an app launcher icon bitmap off the UI thread. */
@Composable
internal fun rememberAppIconBitmap(app: FreezableApp): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, app.userId, app.packageName, app.apkPath) {
        value = withContext(Dispatchers.IO) {
            AppFreezerController.loadAppIconBitmap(context, app)?.asImageBitmap()
        }
    }
    return bitmap
}

/**
 * Adaptive app grid (my-designs/android.md § 8.6):
 * 3 columns on compact phones (`< 412.dp`), 4 columns on wide phones (`>= 412.dp`),
 * and 5 columns on tablets (`>= 720.dp`).
 */
@Composable
internal fun FreezerGridSection(
    apps: List<FreezableApp>,
    showAppInfoOption: Boolean,
    enabled: Boolean,
    bottomClearance: Dp,
    onToggleFreeze: (FreezableApp) -> Unit,
    onLaunch: (FreezableApp) -> Unit,
    onRemove: (FreezableApp) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= AppSpacing.TwoPaneBreakpoint -> 5
            maxWidth >= 412.dp -> 4
            else -> 3
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = AppSpacing.ScreenHorizontal,
                end = AppSpacing.ScreenHorizontal,
                top = AppSpacing.InlineGap,
                bottom = bottomClearance,
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(
                items = apps,
                key = { "${it.userId}:${it.packageName}" },
                contentType = { "freezer_app_tile" },
            ) { app ->
                FreezeGridItem(
                    app = app,
                    showAppInfoOption = showAppInfoOption,
                    enabled = enabled,
                    onToggleFreeze = { onToggleFreeze(app) },
                    onLaunch = { onLaunch(app) },
                    onRemove = { onRemove(app) },
                )
            }
        }
    }
}

/**
 * Individual grid tile with a centered 48.dp app icon and an offset 20.dp frozen state badge
 * framed by a 2.dp surface ring cutout so the badge never covers the app logo.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FreezeGridItem(
    app: FreezableApp,
    showAppInfoOption: Boolean,
    enabled: Boolean,
    onToggleFreeze: () -> Unit,
    onLaunch: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val icon = rememberAppIconBitmap(app)
    val grayscaleMatrix = remember { ColorMatrix().apply { setToSaturation(0.2f) } }
    val itemShape = RoundedCornerShape(20.dp)
    val tileColor = if (app.isFrozen) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = itemShape,
        color = tileColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .combinedClickable(
                onClick = { if (enabled) if (app.isFrozen) onLaunch() else onToggleFreeze() },
                onLongClick = { showMenu = true },
            ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(56.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(AppSpacing.IconWellCornerInactive)),
                        contentScale = ContentScale.Fit,
                        colorFilter = if (app.isFrozen) ColorFilter.colorMatrix(grayscaleMatrix) else null,
                        alpha = if (app.isFrozen) 0.55f else 1f,
                    )
                } else {
                    Icon(
                        Icons.Rounded.AcUnit,
                        contentDescription = app.label,
                        modifier = Modifier.size(40.dp),
                        tint = if (app.isFrozen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (app.isFrozen) {
                    // Surface ring cutout keeps the 20.dp badge visually separated from the logo.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(tileColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.AcUnit,
                                contentDescription = "Frozen",
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(AppSpacing.InlineGap))

            Text(
                text = app.label,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (app.isFrozen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )

            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text(if (app.isFrozen) "Unfreeze" else "Freeze") },
                    onClick = { showMenu = false; onToggleFreeze() },
                    leadingIcon = { Icon(if (app.isFrozen) Icons.Rounded.PlayArrow else Icons.Rounded.AcUnit, null) },
                )
                DropdownMenuItem(
                    text = { Text("Launch App") },
                    onClick = { showMenu = false; onLaunch() },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Launch, null) },
                )
                DropdownMenuItem(
                    text = { Text("Remove from List") },
                    onClick = { showMenu = false; onRemove() },
                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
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
                        leadingIcon = { Icon(Icons.Rounded.Info, null) },
                    )
                }
            }
        }
    }
}
