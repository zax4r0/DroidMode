package dev.zax4r0.droidmode.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion

/** Section category header aligned with connected group cards (my-designs/android.md § 8.2). */
@Composable
fun SettingsCategory(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        modifier = modifier.padding(
            start = AppSpacing.ScreenHorizontal + AppSpacing.SectionHeaderPaddingStart,
            end = AppSpacing.ScreenHorizontal,
            top = AppSpacing.SectionGap,
            bottom = AppSpacing.SectionHeaderPaddingBottom,
        ),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmallEmphasized,
    )
}

/**
 * Uniform 40.dp icon well for list and toggle rows (my-designs/android.md § 5.2):
 * morphs smoothly from 14.dp rounded square when inactive to CircleShape when active.
 */
@Composable
fun ExpressiveIconWell(
    icon: ImageVector,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = AppSpacing.IconWellSize,
    iconSize: Dp = AppSpacing.IconWellGlyph,
) {
    val reducedMotion = LocalReducedMotion.current
    val corner by animateDpAsState(
        targetValue = if (isActive) size / 2 else AppSpacing.IconWellCornerInactive,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "iconWellCorner",
    )
    val contentAlpha = if (enabled) 1f else 0.38f

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = (if (isActive) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }).copy(alpha = contentAlpha),
        )
    }
}

/** Connected tonal action row with optional leading [ExpressiveIconWell] and trailing slot. */
@Composable
fun SettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    summary: String? = null,
    enabled: Boolean = true,
    position: ConnectedGroupPosition = ConnectedGroupPosition.Single,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    SettingsRow(
        title = title,
        icon = icon,
        summary = summary,
        enabled = enabled,
        position = position,
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
        trailing = trailing,
    )
}

/**
 * Connected tonal switch row where the entire row acts as one `Role.Switch` toggle target
 * and morphs its [ExpressiveIconWell] from 14.dp to CircleShape alongside the thumb.
 */
@Composable
fun SettingsSwitch(
    title: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    summary: String? = null,
    enabled: Boolean = true,
    position: ConnectedGroupPosition = ConnectedGroupPosition.Single,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsRow(
        title = title,
        icon = icon,
        summary = summary,
        enabled = enabled,
        isActive = checked,
        position = position,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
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
    position: ConnectedGroupPosition = ConnectedGroupPosition.Single,
    trailing: @Composable (() -> Unit)?,
) {
    val shape = connectedGroupShape(position)
    val contentAlpha = if (enabled) 1f else 0.38f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ConnectedGap / 2)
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
                .heightIn(min = AppSpacing.RowMinHeight)
                .padding(
                    horizontal = AppSpacing.RowPaddingHorizontal,
                    vertical = AppSpacing.RowPaddingVertical,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowPaddingVertical),
        ) {
            if (icon != null) {
                ExpressiveIconWell(
                    icon = icon,
                    isActive = isActive,
                    enabled = enabled,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                summary?.takeIf { it.isNotEmpty() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}
