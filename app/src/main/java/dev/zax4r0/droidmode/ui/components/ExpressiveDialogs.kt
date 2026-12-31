package dev.zax4r0.droidmode.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme
import dev.zax4r0.droidmode.utils.UpdateManager

/** Single-choice Material 3 Expressive dialog with tonal selection highlight. */
@Composable
fun ChoiceDialog(
    title: String,
    choices: List<String>,
    selected: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title, style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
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
                            .clickable { onSelect(index); onDismiss() },
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = isSelected, onClick = null)
                            Spacer(Modifier.width(AppSpacing.ItemGap))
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
                                },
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
        },
    )
}

/** App overview dialog displaying version, developer attribution, and license summary. */
@Composable
fun AboutDialog(
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowPaddingVertical),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher),
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(AppSpacing.IconWellCornerInactive)),
                )
                Column {
                    Text("DroidMode", style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        "v${UpdateManager.getCurrentVersion(context)} • by zax4r0",
                        style = DroidModeTheme.text.mono,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
            ) {
                Text(
                    "DroidMode is an advanced Android utility suite featuring Caffeine keep-awake, per-SIM/eSIM 5G network locking, Smart Network switching, App Freezer, and animation scale controls, built with Jetpack Compose and Material 3 Expressive.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue)) {
                    Text(
                        "Developer",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("zax4r0", style = MaterialTheme.typography.bodyMediumEmphasized)
                    Text(
                        "zax4r0.dev",
                        style = DroidModeTheme.text.mono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue)) {
                    Text(
                        "Open Source",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("Released under the MIT License", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenUrl("https://github.com/zax4r0/DroidMode") },
                shape = CircleShape,
            ) { Text("GitHub") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) { Text("Close") }
        },
    )
}

private data class ThirdPartyCredit(
    val name: String,
    val author: String,
    val license: String,
    val url: String,
)

private val DROIDMODE_THIRD_PARTY_CREDITS = listOf(
    ThirdPartyCredit("Essentials (sameerasw/essentials)", "Sameera Sandakelum — Caffeine, Animator, Data SIM & Freezer patterns", "MIT", "https://github.com/sameerasw/essentials"),
    ThirdPartyCredit("NetworkSwitch (UX Inspiration)", "aunchagaonkar — Quick Settings 5G/4G switch concept (no code copied)", "GPL-3.0 (Ref)", "https://github.com/aunchagaonkar/NetworkSwitch"),
    ThirdPartyCredit("Porter API (sdk-extras & shizuku-compat)", "d4rken-org (Matthias Urhahn); upstream Shizuku-API by RikkaW & thedjchi", "Apache-2.0 & MIT", "https://github.com/d4rken-org/porter-api"),
    ThirdPartyCredit("ARSCLib", "REAndroid & contributors", "Apache-2.0", "https://github.com/REAndroid/ARSCLib"),
    ThirdPartyCredit("Android APK Signing Library (apksig)", "The Android Open Source Project (Google)", "Apache-2.0", "https://android.googlesource.com/platform/tools/apksig"),
    ThirdPartyCredit("AndroidHiddenApiBypass", "LSPosed Developers", "Apache-2.0", "https://github.com/LSPosed/AndroidHiddenApiBypass"),
    ThirdPartyCredit("AndroidX, Jetpack Compose & Material 3", "The Android Open Source Project (Google)", "Apache-2.0", "https://developer.android.com/jetpack/androidx"),
    ThirdPartyCredit("Kotlin & Kotlinx Coroutines", "JetBrains s.r.o. & contributors", "Apache-2.0", "https://github.com/Kotlin/kotlinx.coroutines"),
    ThirdPartyCredit("Roboto Flex & Roboto Mono", "Google Fonts / Font Bureau / Christian Robertson", "SIL OFL 1.1 & Apache-2.0", "https://fonts.google.com"),
    ThirdPartyCredit("Shizuku-API (Historical v1.0.0–v1.3.0-pre6)", "RikkaW & contributors", "MIT", "https://github.com/RikkaApps/Shizuku-API"),
)

/** Dialog listing third-party libraries and license attributions. */
@Composable
fun OpenSourceLicensesDialog(
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Open Source Licenses", style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                Text(
                    "DroidMode is licensed under the MIT License and builds upon the following open-source libraries:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DROIDMODE_THIRD_PARTY_CREDITS.forEach { credit ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = { onOpenUrl(credit.url) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(AppSpacing.ItemGap),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(credit.name, style = MaterialTheme.typography.labelLargeEmphasized, modifier = Modifier.weight(1f))
                                Text(credit.license, style = DroidModeTheme.text.mono, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(credit.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenUrl("https://github.com/zax4r0/DroidMode/blob/main/THIRD_PARTY_LICENSES.md") },
                shape = CircleShape,
            ) { Text("Full Notices") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) { Text("Close") }
        },
    )
}

/** Release highlights dialog displayed after app updates or from Settings. */
@Composable
fun WhatsNewDialog(
    versionName: String,
    items: List<UpdateManager.WhatsNewItem>,
    onDismiss: () -> Unit,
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
                activePolygon = MaterialShapes.Sunny,
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("What's New in v$versionName", style = MaterialTheme.typography.titleLargeEmphasized)
                Text("Updated & Ready • Key Highlights", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(AppSpacing.RowPaddingVertical),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ) {
                                    Text(
                                        text = item.badge,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                    )
                                }
                                Text(item.title, style = MaterialTheme.typography.titleSmallEmphasized, modifier = Modifier.weight(1f))
                            }
                            Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    .heightIn(min = AppSpacing.TouchTargetMin),
            ) {
                Text("Awesome, Let's Go!", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        },
    )
}
