package dev.zax4r0.droidmode.ui.screens

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.animator.AnimatorController
import dev.zax4r0.droidmode.features.animator.AnimatorTileService
import dev.zax4r0.droidmode.ui.components.ChoiceDialog
import dev.zax4r0.droidmode.ui.components.ExpressiveCard
import dev.zax4r0.droidmode.ui.components.ExpressiveStatusBanner
import dev.zax4r0.droidmode.ui.components.PorterScaffold
import dev.zax4r0.droidmode.ui.components.SettingsCategory
import dev.zax4r0.droidmode.ui.components.SettingsItem
import dev.zax4r0.droidmode.ui.components.SettingsSwitch
import dev.zax4r0.droidmode.ui.screens.home.AnimationScaleSlider
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme
import dev.zax4r0.droidmode.ui.components.ExpressiveActionBar
import dev.zax4r0.droidmode.ui.components.ExpressiveHeroSection
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.HeroAccentStyle
import dev.zax4r0.droidmode.ui.components.rememberHeroPalette
import dev.zax4r0.droidmode.utils.QuickSettingsTileManager
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.launch

@Composable
fun AnimatorScreen(
    bottomInset: Dp = 0.dp,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isPorterRunning by ShizukuHelper.isAvailable.collectAsStateWithLifecycle()
    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsStateWithLifecycle()

    val windowScale by AnimatorController.windowScale.collectAsStateWithLifecycle()
    val transitionScale by AnimatorController.transitionScale.collectAsStateWithLifecycle()
    val animatorScale by AnimatorController.animatorScale.collectAsStateWithLifecycle()
    val isAnimatorLinked by AnimatorController.isLinked.collectAsStateWithLifecycle()

    var showAnimatorVariantDialog by remember { mutableStateOf(false) }

    fun addTile(serviceClass: Class<*>, title: String, @DrawableRes iconRes: Int) {
        scope.launch {
            QuickSettingsTileManager.addTileToLast(context, serviceClass, title, iconRes) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showAnimatorVariantDialog) {
        val choices = listOf(
            "Speed Boost (Toggle 0.5x / 1.0x animations)",
            "Animations Off (Toggle 0.0x / 1.0x animations)"
        )
        ChoiceDialog(
            title = "Choose Animator Tile Variant",
            choices = choices,
            selected = 0,
            onDismiss = { showAnimatorVariantDialog = false },
            onSelect = { _ ->
                showAnimatorVariantDialog = false
                addTile(AnimatorTileService::class.java, "Animator", R.drawable.ic_speed)
            }
        )
    }

    PorterScaffold(
        title = stringResource(R.string.animator_title),
        onBack = onBack,
        titleBadge = if (hasPorterPermission) "Porter Ready" else null,
        actions = {
            IconButton(
                onClick = { AnimatorController.setAllScales(context, 1.0f) },
                enabled = AnimatorController.canModify(context),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset to 1.0x")
            }
        }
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
            item(key = "hero_animator") {
                Spacer(Modifier.height(4.dp))
                ExpressiveHeroSection(
                    label = "Animation scale",
                    metric = if (windowScale == 0f) "Off" else String.format("%.2f", windowScale),
                    unit = if (windowScale == 0f) "" else "×",
                    detail = if (isAnimatorLinked) {
                        "Linked across window, transition & duration"
                    } else {
                        "Win ${windowScale}x · Trans ${transitionScale}x · Dur ${animatorScale}x"
                    },
                    icon = Icons.Rounded.Speed,
                    badgePolygon = MaterialShapes.PuffyDiamond,
                    palette = rememberHeroPalette(
                        if (windowScale != 1.0f) HeroAccentStyle.Tertiary else HeroAccentStyle.Primary,
                    ),
                )
            }

            if (!AnimatorController.canModify(context)) {
                item(key = "porter_warning") {
                    ExpressiveStatusBanner(
                        title = if (!isPorterRunning) "Porter is not running" else "Permission required",
                        summary = "Grant Porter or WRITE_SECURE_SETTINGS permission to adjust system animations",
                        status = if (!isPorterRunning) ExpressiveStatus.Error else ExpressiveStatus.Warning,
                        onClick = { ShizukuHelper.requestPermission(context) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            item(key = "category_presets") {
                SettingsCategory("Animation Speed Presets")
            }

            item(key = "presets_card") {
                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    isActive = windowScale != 1.0f
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "One-Tap Speed Presets",
                            style = MaterialTheme.typography.titleSmallEmphasized
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = if (windowScale == 0f) "Animations Off" else "${windowScale}x Speed",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = DroidModeTheme.text.mono
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatorController.PRESET_VALUES.forEach { preset ->
                            val isCurrent = (windowScale == preset)
                            val label = if (preset == 0f) "Off" else "${preset}x"
                            if (isCurrent) {
                                Button(
                                    onClick = { AnimatorController.applyPreset(context, preset) },
                                    enabled = AnimatorController.canModify(context),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMediumEmphasized)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { AnimatorController.applyPreset(context, preset) },
                                    enabled = AnimatorController.canModify(context),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "category_fine_tune") {
                SettingsCategory("Fine-Tune Scales")
            }

            item(key = "link_scales") {
                SettingsSwitch(
                    title = "Link All Scales",
                    icon = Icons.Rounded.Tune,
                    checked = isAnimatorLinked,
                    summary = "Adjust Window, Transition, and Animator duration scales together",
                    onCheckedChange = { AnimatorController.setLinked(context, it) }
                )
            }

            item(key = "sliders_card") {
                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    AnimationScaleSlider(
                        title = stringResource(R.string.animator_window_scale),
                        value = windowScale,
                        enabled = AnimatorController.canModify(context),
                        onValueChange = { AnimatorController.setWindowScale(context, it) }
                    )

                    if (!isAnimatorLinked) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        AnimationScaleSlider(
                            title = stringResource(R.string.animator_transition_scale),
                            value = transitionScale,
                            enabled = AnimatorController.canModify(context),
                            onValueChange = { AnimatorController.setTransitionScale(context, it) }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        AnimationScaleSlider(
                            title = stringResource(R.string.animator_duration_scale),
                            value = animatorScale,
                            enabled = AnimatorController.canModify(context),
                            onValueChange = { AnimatorController.setAnimatorScale(context, it) }
                        )
                    }
                }
            }

            item(key = "reset_btn") {
                ExpressiveActionBar(
                    primaryLabel = "Reset all scales to 1.0x",
                    primaryIcon = Icons.Rounded.RestartAlt,
                    primaryEnabled = AnimatorController.canModify(context),
                    onPrimaryClick = { AnimatorController.setAllScales(context, 1.0f) },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }

            item(key = "sandbox_card") {
                var isToggled by remember { mutableStateOf(false) }
                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    isActive = isToggled
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Live Motion Sandbox",
                            style = MaterialTheme.typography.titleMediumEmphasized
                        )
                        Button(
                            onClick = { isToggled = !isToggled },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                if (isToggled) "Reset" else "Test Speed",
                                style = MaterialTheme.typography.labelMediumEmphasized
                            )
                        }
                    }
                    Text(
                        "Tap 'Test Speed' to visually inspect your current system animation scales with expressive spring curves.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        this@ExpressiveCard.AnimatedVisibility(
                            visible = isToggled,
                            enter = slideInHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(),
                            exit = slideOutHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        "Expressive Motion Preview",
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        style = MaterialTheme.typography.labelLargeEmphasized
                                    )
                                }
                            }
                        }
                        if (!isToggled) {
                            Text(
                                "Tap 'Test Speed' to play",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "category_qs") {
                SettingsCategory("Quick Settings Tile")
            }

            item(key = "qs_animator_tile") {
                SettingsItem(
                    title = "Animation Speed Tile",
                    icon = Icons.Rounded.Speed,
                    summary = "Choose variant (Speed Boost 0.5x vs Off 0.0x) • Appends to QS panel",
                    trailing = {
                        FilledTonalButton(
                            onClick = { showAnimatorVariantDialog = true },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Add", style = MaterialTheme.typography.labelMediumEmphasized)
                        }
                    },
                    onClick = { showAnimatorVariantDialog = true }
                )
            }

            item(key = "end_spacer") {
                Spacer(Modifier.height(AppSpacing.InlineGap))
            }
        }
    }
}
