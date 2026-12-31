package dev.zax4r0.droidmode.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.animator.AnimatorController
import dev.zax4r0.droidmode.features.caffeine.CaffeineController
import dev.zax4r0.droidmode.ui.components.ExpressiveCard
import dev.zax4r0.droidmode.ui.components.ExpressiveIconWell
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme

/** Dashboard summary card for App Freezer bulk actions. */
@Composable
internal fun AppFreezerHomeCard(
    selectedCount: Int,
    frozenCount: Int,
    hasPorterPermission: Boolean,
    onOpenFreezer: () -> Unit,
    onFreezeAll: () -> Unit,
    onThawAll: () -> Unit,
) {
    ExpressiveCard(
        modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal),
        isActive = frozenCount > 0,
        onClick = onOpenFreezer,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            ExpressiveIconWell(icon = Icons.Rounded.AcUnit, isActive = frozenCount > 0)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                ) {
                    Text("App Freezer", style = MaterialTheme.typography.titleMediumEmphasized)
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "Open App Freezer",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    if (selectedCount == 0) "Choose apps to freeze with Porter"
                    else "$frozenCount/$selectedCount selected apps frozen",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (frozenCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                onClick = onOpenFreezer,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) { Text("Grid", style = MaterialTheme.typography.labelMediumEmphasized) }
        }

        if (selectedCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                OutlinedButton(
                    onClick = onFreezeAll,
                    enabled = hasPorterPermission && frozenCount < selectedCount,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Freeze All", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onThawAll,
                    enabled = hasPorterPermission && frozenCount > 0,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Thaw All", style = MaterialTheme.typography.labelMediumEmphasized)
                }
            }
        }
    }
}

/** Dashboard summary card for Caffeine keep-awake presets. */
@Composable
internal fun CaffeineHomeCard(
    isActive: Boolean,
    remainingSeconds: Int,
    selectedTimeout: Int,
    abortOnScreenOff: Boolean,
) {
    val context = LocalContext.current
    ExpressiveCard(
        modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal),
        isActive = isActive,
        onClick = { CaffeineController.toggle(context) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            ExpressiveIconWell(icon = Icons.Rounded.LocalCafe, isActive = isActive)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Caffeine Keep-Awake", style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    text = if (isActive) {
                        "Screen awake · ${CaffeineController.formatDuration(remainingSeconds)}"
                    } else {
                        "Normal sleep · Preset: ${CaffeineController.formatPreset(selectedTimeout)}"
                    },
                    style = if (isActive) DroidModeTheme.text.mono else MaterialTheme.typography.bodySmall,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(checked = isActive, onCheckedChange = { CaffeineController.toggle(context) })
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CaffeineController.PRESETS.forEach { preset ->
                val selected = selectedTimeout == preset
                FilterChip(
                    selected = selected,
                    shape = CircleShape,
                    onClick = {
                        CaffeineController.setTimeout(context, preset)
                        if (isActive) CaffeineController.start(context, preset)
                    },
                    label = { Text(CaffeineController.formatShortPreset(preset), style = MaterialTheme.typography.labelMedium) },
                )
            }
            FilterChip(
                selected = abortOnScreenOff,
                shape = CircleShape,
                onClick = { CaffeineController.setAbortOnScreenOff(context, !abortOnScreenOff) },
                label = { Text("Lock Off", style = MaterialTheme.typography.labelMedium) },
                leadingIcon = if (abortOnScreenOff) {
                    { Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(16.dp)) }
                } else null,
            )
        }
    }
}

/** Dashboard summary card for system animation speed presets and optional sliders. */
@Composable
internal fun AnimationSpeedHomeCard(
    windowScale: Float,
    transitionScale: Float,
    animatorScale: Float,
    isLinked: Boolean,
    showSliders: Boolean,
    onToggleSliders: () -> Unit,
) {
    val context = LocalContext.current
    ExpressiveCard(
        modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal),
        isActive = windowScale != 1.0f,
        onClick = onToggleSliders,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            ExpressiveIconWell(icon = Icons.Rounded.Speed, isActive = windowScale != 1.0f)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Animation Speed", style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    text = if (windowScale == 0f) "Animations Off (0.0x)" else "Current scale: ${windowScale}x",
                    style = DroidModeTheme.text.mono,
                    color = if (windowScale != 1.0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                onClick = onToggleSliders,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(if (showSliders) "Hide" else "Sliders", style = MaterialTheme.typography.labelMediumEmphasized)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(0.0f, 0.5f, 0.75f, 1.0f, 1.5f).forEach { preset ->
                val isCurrent = windowScale == preset
                val label = if (preset == 0f) "Off" else "${preset}x"
                if (isCurrent) {
                    Button(
                        onClick = { AnimatorController.applyPreset(context, preset) },
                        enabled = AnimatorController.canModify(context),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text(label, style = MaterialTheme.typography.labelMediumEmphasized) }
                } else {
                    OutlinedButton(
                        onClick = { AnimatorController.applyPreset(context, preset) },
                        enabled = AnimatorController.canModify(context),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text(label, style = MaterialTheme.typography.labelMedium) }
                }
            }
        }

        AnimatedVisibility(visible = showSliders) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Link All 3 Scales", style = MaterialTheme.typography.bodyMediumEmphasized)
                    Switch(checked = isLinked, onCheckedChange = { AnimatorController.setLinked(context, it) })
                }
                AnimationScaleSlider(
                    title = stringResource(R.string.animator_window_scale),
                    value = windowScale,
                    enabled = AnimatorController.canModify(context),
                    onValueChange = { AnimatorController.setWindowScale(context, it) },
                )
                if (!isLinked) {
                    AnimationScaleSlider(
                        title = stringResource(R.string.animator_transition_scale),
                        value = transitionScale,
                        enabled = AnimatorController.canModify(context),
                        onValueChange = { AnimatorController.setTransitionScale(context, it) },
                    )
                    AnimationScaleSlider(
                        title = stringResource(R.string.animator_duration_scale),
                        value = animatorScale,
                        enabled = AnimatorController.canModify(context),
                        onValueChange = { AnimatorController.setAnimatorScale(context, it) },
                    )
                }
            }
        }
    }
}
