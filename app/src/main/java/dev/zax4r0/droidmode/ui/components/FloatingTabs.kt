package dev.zax4r0.droidmode.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion

/**
 * Overlapping Material 3 Expressive floating tab capsule (my-designs/android.md § 8.5).
 * Uses `surfaceContainerHigh` in dark mode and `surface` in light mode with `4.dp` shadow and
 * `3.dp` tonal elevation so the capsule clearly floats above dark and AMOLED backgrounds.
 * Caller supplies 2..4 short labels and a valid [selected] index.
 */
@Composable
fun FloatingTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    onIndicatorColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    require(labels.isNotEmpty()) { "FloatingTabs requires at least one tab" }
    val safeSelected = selected.coerceIn(0, labels.lastIndex)
    val colors = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val capsuleColor = if (isSystemInDarkTheme()) colors.surfaceContainerHigh else colors.surface

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = capsuleColor,
        shadowElevation = 4.dp,
        tonalElevation = 3.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.FloatingTabInset),
        ) {
            val slot = maxWidth / labels.size
            val x by animateDpAsState(
                targetValue = slot * safeSelected,
                animationSpec = if (reducedMotion) {
                    snap()
                } else {
                    MaterialTheme.motionScheme.fastSpatialSpec()
                },
                label = "floatingTabIndicator",
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = x)
                        .width(slot)
                        .fillMaxHeight()
                        .background(indicatorColor, CircleShape),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                labels.forEachIndexed { index, title ->
                    val isSelected = index == safeSelected
                    Tab(
                        selected = isSelected,
                        onClick = { if (safeSelected != index) onSelect(index) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = AppSpacing.TouchTargetMin)
                            .clip(CircleShape),
                        selectedContentColor = onIndicatorColor,
                        unselectedContentColor = colors.onSurface,
                    ) {
                        Text(
                            text = title,
                            style = if (isSelected) {
                                MaterialTheme.typography.labelLargeEmphasized
                            } else {
                                MaterialTheme.typography.labelLarge
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-width 56.dp pill primary action paired with an optional 56.dp rounded-square secondary
 * button (my-designs/android.md § 8.6). Corners tighten smoothly on press and restore on release.
 */
@Composable
fun ExpressiveActionBar(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    secondaryIcon: ImageVector? = null,
    secondaryContentDescription: String? = null,
    secondaryEnabled: Boolean = true,
    onSecondaryClick: (() -> Unit)? = null,
) {
    val reducedMotion = LocalReducedMotion.current
    val primaryInteraction = remember { MutableInteractionSource() }
    val primaryPressed by primaryInteraction.collectIsPressedAsState()
    val primaryCorner by animateDpAsState(
        targetValue = if (primaryPressed) 14.dp else 28.dp,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "primaryActionCorner",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.ScreenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onPrimaryClick,
            enabled = primaryEnabled,
            shape = RoundedCornerShape(primaryCorner),
            interactionSource = primaryInteraction,
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = AppSpacing.PrimaryActionHeight),
        ) {
            Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (secondaryIcon != null && onSecondaryClick != null) {
            val secondaryInteraction = remember { MutableInteractionSource() }
            val secondaryPressed by secondaryInteraction.collectIsPressedAsState()
            val secondaryCorner by animateDpAsState(
                targetValue = if (secondaryPressed) 28.dp else 20.dp,
                animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "secondaryActionCorner",
            )
            Surface(
                onClick = onSecondaryClick,
                enabled = secondaryEnabled,
                interactionSource = secondaryInteraction,
                shape = RoundedCornerShape(secondaryCorner),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(AppSpacing.PrimaryActionHeight),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = secondaryIcon,
                        contentDescription = secondaryContentDescription,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
