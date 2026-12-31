package dev.zax4r0.droidmode.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.theme.AppSpacing

/**
 * Corner positions for items stacked inside a connected tonal group (my-designs/android.md § 8.2):
 * 24.dp outer corners, 6.dp inner corners, and [AppSpacing.ConnectedGap] (3.dp) between rows.
 */
enum class ConnectedGroupPosition {
    Single,
    First,
    Middle,
    Last,
}

/** Returns the rounded shape for a row at [position] inside a borderless connected group. */
fun connectedGroupShape(
    position: ConnectedGroupPosition,
    outerCorner: Dp = 24.dp,
    innerCorner: Dp = 6.dp,
): Shape = when (position) {
    ConnectedGroupPosition.Single -> RoundedCornerShape(outerCorner)
    ConnectedGroupPosition.First -> RoundedCornerShape(
        topStart = outerCorner,
        topEnd = outerCorner,
        bottomStart = innerCorner,
        bottomEnd = innerCorner,
    )
    ConnectedGroupPosition.Middle -> RoundedCornerShape(innerCorner)
    ConnectedGroupPosition.Last -> RoundedCornerShape(
        topStart = innerCorner,
        topEnd = innerCorner,
        bottomStart = outerCorner,
        bottomEnd = outerCorner,
    )
}

/** Resolves the [ConnectedGroupPosition] for item [index] inside a group of [count] items. */
fun groupPositionFor(index: Int, count: Int): ConnectedGroupPosition = when {
    count <= 1 -> ConnectedGroupPosition.Single
    index == 0 -> ConnectedGroupPosition.First
    index == count - 1 -> ConnectedGroupPosition.Last
    else -> ConnectedGroupPosition.Middle
}

/**
 * Connected vertical list container using pure tonal separation with [AppSpacing.ConnectedGap]
 * gaps and zero outer borders (my-designs/android.md § 8.2).
 */
@Composable
fun ConnectedGroupColumn(
    modifier: Modifier = Modifier,
    gap: Dp = AppSpacing.ConnectedGap,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.ScreenHorizontal),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/** Section header aligned optically with 24.dp card curves (my-designs/android.md § 8.2). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isFirstSection: Boolean = false,
) {
    Column(
        modifier = modifier.padding(
            start = AppSpacing.ScreenHorizontal + AppSpacing.SectionHeaderPaddingStart,
            end = AppSpacing.ScreenHorizontal,
            top = if (isFirstSection) AppSpacing.HeroToContent else AppSpacing.SectionGap,
            bottom = AppSpacing.SectionHeaderPaddingBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleSmallEmphasized,
        )
        subtitle?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
