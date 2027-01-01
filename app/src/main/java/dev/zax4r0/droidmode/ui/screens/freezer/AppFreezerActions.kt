package dev.zax4r0.droidmode.ui.screens.freezer

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion

/** Side-by-side Freeze All, Unfreeze All, and Add Apps actions matching ExpressiveActionBar tokens. */
@Composable
internal fun FreezerBulkActionBar(
    freezeEnabled: Boolean,
    unfreezeEnabled: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onFreezeAll: () -> Unit,
    onUnfreezeAll: () -> Unit,
    onAddApps: () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val freezeInteraction = remember { MutableInteractionSource() }
    val freezePressed by freezeInteraction.collectIsPressedAsState()
    val freezeCorner by animateDpAsState(
        targetValue = if (freezePressed) 14.dp else 28.dp,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "freezeAllCorner",
    )
    val unfreezeInteraction = remember { MutableInteractionSource() }
    val unfreezePressed by unfreezeInteraction.collectIsPressedAsState()
    val unfreezeCorner by animateDpAsState(
        targetValue = if (unfreezePressed) 14.dp else 28.dp,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "unfreezeAllCorner",
    )
    val addInteraction = remember { MutableInteractionSource() }
    val addPressed by addInteraction.collectIsPressedAsState()
    val addCorner by animateDpAsState(
        targetValue = if (addPressed) 28.dp else 20.dp,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "addAppsCorner",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.ScreenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onFreezeAll,
            enabled = freezeEnabled,
            shape = RoundedCornerShape(freezeCorner),
            interactionSource = freezeInteraction,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = onAccentColor,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = AppSpacing.PrimaryActionHeight),
        ) {
            Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(AppSpacing.InlineGap))
            Text(
                text = "Freeze all",
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        FilledTonalButton(
            onClick = onUnfreezeAll,
            enabled = unfreezeEnabled,
            shape = RoundedCornerShape(unfreezeCorner),
            interactionSource = unfreezeInteraction,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = AppSpacing.PrimaryActionHeight),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(AppSpacing.InlineGap))
            Text(
                text = "Unfreeze all",
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Surface(
            onClick = onAddApps,
            interactionSource = addInteraction,
            shape = RoundedCornerShape(addCorner),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(AppSpacing.PrimaryActionHeight),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, contentDescription = "Select Apps", modifier = Modifier.size(24.dp))
            }
        }
    }
}
