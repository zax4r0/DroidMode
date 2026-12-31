package dev.zax4r0.droidmode.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion
import dev.zax4r0.droidmode.ui.theme.PolygonShape

/**
 * Illustrated Material 3 Expressive hero card (my-designs/android.md § 8.5):
 * - 30.dp rounded corners inside [AppSpacing.ScreenHorizontal] gutters, zero borders
 * - Decorative rolling hills + scalloped [MaterialShapes] badge outside TalkBack
 * - Tabular metric, optional unit, and 1-line detail text
 * - Reserves [AppSpacing.HeroPaddingBottomWithTabs] (48.dp) when paired with [FloatingTabs]
 */
@Composable
fun ExpressiveHeroSection(
    label: String,
    metric: String,
    detail: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    unit: String = "",
    badgePolygon: RoundedPolygon = MaterialShapes.Sunny,
    palette: ExpressiveHeroPalette = rememberHeroPalette(HeroAccentStyle.Primary),
    dashedSignalArc: Boolean = false,
    reserveBottomForTabs: Boolean = false,
    animationKey: Any = label,
) {
    val reducedMotion = LocalReducedMotion.current
    val largeFont = LocalDensity.current.fontScale >= 1.3f
    val badgeScale = remember { Animatable(if (reducedMotion) 1f else 0.78f) }
    val badgeRotation = remember { Animatable(if (reducedMotion) 0f else -24f) }

    LaunchedEffect(animationKey, reducedMotion) {
        if (reducedMotion) {
            badgeScale.snapTo(1f)
            badgeRotation.snapTo(0f)
        } else {
            badgeScale.snapTo(0.76f)
            badgeRotation.snapTo(-26f)
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f),
            )
        }
    }
    LaunchedEffect(animationKey, reducedMotion) {
        if (!reducedMotion) {
            badgeRotation.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 300f),
            )
        }
    }

    val shape = RoundedCornerShape(30.dp)
    val metricDescription = buildString {
        append(label).append(": ").append(metric)
        if (unit.isNotBlank()) append(" ").append(unit)
        if (detail.isNotBlank()) append(". ").append(detail)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.ScreenHorizontal)
            .heightIn(min = if (reserveBottomForTabs) 204.dp else 160.dp)
            .clip(shape)
            .background(palette.sky)
            .semantics(mergeDescendants = true) { contentDescription = metricDescription },
    ) {
        HeroLandscapeCanvas(
            palette = palette,
            dashedSignalArc = dashedSignalArc,
            modifier = Modifier.matchParentSize(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AppSpacing.HeroPaddingHorizontal,
                    end = AppSpacing.HeroPaddingHorizontal - 4.dp,
                    top = AppSpacing.HeroPaddingTop,
                    bottom = if (reserveBottomForTabs && !largeFont) {
                        AppSpacing.HeroPaddingBottomWithTabs
                    } else {
                        AppSpacing.HeroPaddingBottomNoTabs
                    },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = if (largeFont) 0.dp else AppSpacing.ItemGap),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = palette.onSky.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = metric,
                        style = MaterialTheme.typography.displayMediumEmphasized.copy(
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-1.5).sp,
                            lineHeight = 52.sp,
                        ),
                        color = palette.onSky,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (unit.isNotBlank()) {
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = palette.onSky.copy(alpha = 0.82f),
                            modifier = Modifier.padding(bottom = 8.dp),
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.onSky.copy(alpha = 0.84f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!largeFont) {
                Box(
                    modifier = Modifier
                        .size(AppSpacing.HeroBadgeSize)
                        .clearAndSetSemantics {}
                        .graphicsLayer {
                            scaleX = badgeScale.value
                            scaleY = badgeScale.value
                            rotationZ = badgeRotation.value
                        }
                        .clip(PolygonShape(badgePolygon))
                        .background(palette.sun),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(AppSpacing.HeroBadgeGlyph),
                        tint = palette.onSun,
                    )
                }
            }
        }
    }
}

/**
 * Combines [ExpressiveHeroSection] with an overlapping [FloatingTabs] capsule centered below the
 * hero. Reserves [AppSpacing.FloatingTabOverlap] (28.dp) in layout so content never collides, and
 * automatically switches to stacked placement at `fontScale >= 1.3f` (§ 8.5).
 */
@Composable
fun HeroWithFloatingTabs(
    label: String,
    metric: String,
    detail: String,
    icon: ImageVector,
    tabLabels: List<String>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    unit: String = "",
    badgePolygon: RoundedPolygon = MaterialShapes.Sunny,
    palette: ExpressiveHeroPalette = rememberHeroPalette(HeroAccentStyle.Primary),
    dashedSignalArc: Boolean = false,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.3f
    if (largeFont) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            ExpressiveHeroSection(
                label = label,
                metric = metric,
                unit = unit,
                detail = detail,
                icon = icon,
                badgePolygon = badgePolygon,
                palette = palette,
                dashedSignalArc = dashedSignalArc,
                reserveBottomForTabs = false,
                animationKey = "$selectedTab:$label",
            )
            FloatingTabs(
                labels = tabLabels,
                selected = selectedTab,
                onSelect = onSelectTab,
                indicatorColor = palette.accent,
                onIndicatorColor = palette.onAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.ScreenHorizontal),
            )
        }
        return
    }

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            ExpressiveHeroSection(
                label = label,
                metric = metric,
                unit = unit,
                detail = detail,
                icon = icon,
                badgePolygon = badgePolygon,
                palette = palette,
                dashedSignalArc = dashedSignalArc,
                reserveBottomForTabs = true,
                animationKey = "$selectedTab:$label",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp),
                contentAlignment = Alignment.Center,
            ) {
                FloatingTabs(
                    labels = tabLabels,
                    selected = selectedTab,
                    onSelect = onSelectTab,
                    indicatorColor = palette.accent,
                    onIndicatorColor = palette.onAccent,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) { measurables, constraints ->
        // Reserve 28.dp in layout height so the overlapping capsule doesn't collide with next item.
        val overlapPx = AppSpacing.FloatingTabOverlap.roundToPx()
        val heroPlaceable = measurables[0].measure(constraints.copy(minHeight = 0))
        val tabsPlaceable = measurables[1].measure(constraints.copy(minHeight = 0))
        val tabsY = (heroPlaceable.height - overlapPx).coerceAtLeast(0)
        val totalHeight = maxOf(heroPlaceable.height, tabsY + tabsPlaceable.height)
        layout(constraints.maxWidth, totalHeight) {
            heroPlaceable.placeRelative(0, 0)
            tabsPlaceable.placeRelative(0, tabsY)
        }
    }
}
