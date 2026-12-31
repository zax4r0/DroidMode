package dev.zax4r0.droidmode.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.ui.components.ExpressiveIconBadge
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.StatusShape
import dev.zax4r0.droidmode.utils.UpdateManager

/** Widest single-pane content column on tablets and unfolded foldables, matching LibreWrist. */
val SinglePaneMaxWidth = 680.dp

@Composable
fun PorterScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
    subtitle: String? = null,
    @DrawableRes titleIcon: Int? = null,
    titleBadge: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val isReadyBadge = titleBadge?.contains("Ready", ignoreCase = true) == true

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        titleIcon?.let {
                            Image(
                                painterResource(it),
                                contentDescription = null,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = title,
                                    modifier = Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (titleBadge != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isReadyBadge) {
                                            DroidModeTheme.status.successContainer
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        },
                                        contentColor = if (isReadyBadge) {
                                            DroidModeTheme.status.onSuccessContainer
                                        } else {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        }
                                    ) {
                                        Text(
                                            titleBadge,
                                            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            subtitle?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    when {
                        onBack != null -> {
                            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    stringResource(R.string.porter_navigate_back)
                                )
                            }
                        }
                        onMenuClick != null -> {
                            IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    Icons.Rounded.Menu,
                                    contentDescription = "Menu"
                                )
                            }
                        }
                    }
                },
                actions = actions,
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Top
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = SinglePaneMaxWidth)
                    .fillMaxSize()
            ) {
                content(innerPadding)
            }
        }
    }
}

/** Expressive container card used across DroidMode screens. */
@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    containerColor: Color = if (isActive) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    },
    borderColor: Color = if (isActive) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    },
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Warning / permission callout card using fixed semantic status colors + expressive shape. */
@Composable
fun ExpressiveStatusBanner(
    title: String,
    summary: String,
    status: ExpressiveStatus = ExpressiveStatus.Warning,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = DroidModeTheme.status
    val container = when (status) {
        ExpressiveStatus.Success -> statusColors.successContainer
        ExpressiveStatus.Warning -> statusColors.warningContainer
        ExpressiveStatus.Error -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val onContainer = when (status) {
        ExpressiveStatus.Success -> statusColors.onSuccessContainer
        ExpressiveStatus.Warning -> statusColors.onWarningContainer
        ExpressiveStatus.Error -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val shape = RoundedCornerShape(24.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = container,
        contentColor = onContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StatusShape(status = status, size = 32.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = onContainer,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
fun SettingsCategory(title: String) {
    Text(
        title,
        Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmallEmphasized
    )
}

@Composable
fun PorterSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        )
    )
}

@Composable
fun SettingsItem(
    title: String,
    icon: ImageVector? = null,
    summary: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    SettingsRow(
        title = title,
        icon = icon,
        summary = summary,
        enabled = enabled,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
        trailing = trailing
    )
}

@Composable
fun SettingsSwitch(
    title: String,
    icon: ImageVector? = null,
    checked: Boolean,
    summary: String? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingsRow(
        title = title,
        icon = icon,
        summary = summary,
        enabled = enabled,
        isActive = checked,
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange
        )
    ) {
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun SettingsRow(
    title: String,
    icon: ImageVector?,
    summary: String?,
    enabled: Boolean,
    modifier: Modifier,
    isActive: Boolean = false,
    trailing: @Composable (() -> Unit)?
) {
    val shape = RoundedCornerShape(20.dp)
    val contentAlpha = if (enabled) 1f else 0.38f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .clip(shape)
            .then(modifier),
        shape = shape,
        color = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (icon != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            null,
                            Modifier.size(20.dp),
                            tint = (if (isActive) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }).copy(alpha = contentAlpha)
                        )
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
                )
                summary?.takeIf { it.isNotEmpty() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun ChoiceDialog(
    title: String,
    choices: List<String>,
    selected: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                choices.forEachIndexed { index, choice ->
                    val isSelected = index == selected
                    val rowShape = RoundedCornerShape(16.dp)
                    Surface(
                        shape = rowShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .clickable { onSelect(index); onDismiss() }
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                choice,
                                style = if (isSelected) {
                                    MaterialTheme.typography.bodyLargeEmphasized
                                } else {
                                    MaterialTheme.typography.bodyLarge
                                },
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text("Cancel", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    )
}

@Composable
fun AboutDialog(
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher),
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column {
                    Text("DroidMode", style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        "v${UpdateManager.getCurrentVersion(context)} • by zax4r0",
                        style = DroidModeTheme.text.mono,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "DroidMode is an advanced Android utility suite featuring Caffeine keep-awake, per-SIM/eSIM 5G network locking, Smart Network switching, App Freezer, and animation scale controls, built with Jetpack Compose and Material 3 Expressive.",
                    style = MaterialTheme.typography.bodyMedium
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Developer",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("zax4r0", style = MaterialTheme.typography.bodyMediumEmphasized)
                    Text(
                        "zax4r0.dev",
                        style = DroidModeTheme.text.mono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Open Source",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Released under the MIT License", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenUrl("https://github.com/zax4r0/DroidMode") },
                shape = CircleShape
            ) {
                Text("GitHub")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text("Close")
            }
        }
    )
}

private data class ThirdPartyCredit(
    val name: String,
    val author: String,
    val license: String,
    val url: String
)

private val DROIDMODE_THIRD_PARTY_CREDITS = listOf(
    ThirdPartyCredit(
        name = "Essentials (sameerasw/essentials)",
        author = "Sameera Sandakelum — Caffeine, Animator, Data SIM & Freezer patterns",
        license = "MIT",
        url = "https://github.com/sameerasw/essentials"
    ),
    ThirdPartyCredit(
        name = "NetworkSwitch (UX Inspiration)",
        author = "aunchagaonkar — Quick Settings 5G/4G switch concept (no code copied)",
        license = "GPL-3.0 (Ref)",
        url = "https://github.com/aunchagaonkar/NetworkSwitch"
    ),
    ThirdPartyCredit(
        name = "Porter API (sdk-extras & shizuku-compat)",
        author = "d4rken-org (Matthias Urhahn); upstream Shizuku-API by RikkaW & thedjchi",
        license = "Apache-2.0 & MIT",
        url = "https://github.com/d4rken-org/porter-api"
    ),
    ThirdPartyCredit(
        name = "ARSCLib",
        author = "REAndroid & contributors",
        license = "Apache-2.0",
        url = "https://github.com/REAndroid/ARSCLib"
    ),
    ThirdPartyCredit(
        name = "Android APK Signing Library (apksig)",
        author = "The Android Open Source Project (Google)",
        license = "Apache-2.0",
        url = "https://android.googlesource.com/platform/tools/apksig"
    ),
    ThirdPartyCredit(
        name = "AndroidHiddenApiBypass",
        author = "LSPosed Developers",
        license = "Apache-2.0",
        url = "https://github.com/LSPosed/AndroidHiddenApiBypass"
    ),
    ThirdPartyCredit(
        name = "AndroidX, Jetpack Compose & Material 3",
        author = "The Android Open Source Project (Google)",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx"
    ),
    ThirdPartyCredit(
        name = "Kotlin & Kotlinx Coroutines",
        author = "JetBrains s.r.o. & contributors",
        license = "Apache-2.0",
        url = "https://github.com/Kotlin/kotlinx.coroutines"
    ),
    ThirdPartyCredit(
        name = "Roboto Flex & Roboto Mono",
        author = "Google Fonts / Font Bureau / Christian Robertson",
        license = "SIL OFL 1.1 & Apache-2.0",
        url = "https://fonts.google.com"
    ),
    ThirdPartyCredit(
        name = "Shizuku-API (Historical v1.0.0–v1.3.0-pre6)",
        author = "RikkaW & contributors",
        license = "MIT",
        url = "https://github.com/RikkaApps/Shizuku-API"
    )
)

@Composable
fun OpenSourceLicensesDialog(
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                "Open Source Licenses",
                style = MaterialTheme.typography.titleLargeEmphasized
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "DroidMode is licensed under the MIT License and builds upon the following open-source libraries:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                DROIDMODE_THIRD_PARTY_CREDITS.forEach { credit ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = { onOpenUrl(credit.url) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    credit.name,
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    credit.license,
                                    style = DroidModeTheme.text.mono,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                credit.author,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onOpenUrl("https://github.com/zax4r0/DroidMode/blob/main/THIRD_PARTY_LICENSES.md")
                },
                shape = CircleShape
            ) {
                Text("Full Notices")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text("Close")
            }
        }
    )
}

@Composable
fun WhatsNewDialog(
    versionName: String,
    items: List<UpdateManager.WhatsNewItem>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            ExpressiveIconBadge(
                icon = Icons.Rounded.AutoAwesome,
                isActive = true,
                size = 52.dp,
                iconSize = 26.dp,
                activePolygon = MaterialShapes.Sunny
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "What's New in v$versionName",
                    style = MaterialTheme.typography.titleLargeEmphasized
                )
                Text(
                    text = "Updated & Ready • Key Highlights",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Text(
                                        text = item.badge,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmallEmphasized
                                    )
                                }
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Awesome, Let's Go!", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    )
}
