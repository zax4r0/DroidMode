package dev.zax4r0.droidmode.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import dev.zax4r0.droidmode.ui.DroidModeTheme
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion

/**
 * Color palette for the decorative layered hero illustration inspired by my-designs/android.md
 * (§8.5 & §8.7). Derived from the active Material 3 color scheme or fixed semantic privacy colors
 * so light, dark, and dynamic wallpaper themes stay harmonious.
 */
@Immutable
data class ExpressiveHeroPalette(
    val sky: Color,
    val farHill: Color,
    val nearHill: Color,
    val frontHill: Color,
    val sun: Color,
    val onSun: Color,
    val onSky: Color,
    val accent: Color,
    val onAccent: Color,
)

enum class HeroAccentStyle {
    Primary,
    Tertiary,
    Privacy,
}

@Composable
fun rememberHeroPalette(style: HeroAccentStyle = HeroAccentStyle.Primary): ExpressiveHeroPalette {
    val colors = MaterialTheme.colorScheme
    val status = DroidModeTheme.status
    return when (style) {
        HeroAccentStyle.Primary -> {
            val base = colors.primaryContainer
            val ink = colors.onPrimaryContainer
            ExpressiveHeroPalette(
                sky = base,
                farHill = lerp(base, colors.primary, 0.18f),
                nearHill = lerp(base, colors.primary, 0.36f),
                frontHill = lerp(base, colors.primary, 0.56f),
                sun = lerp(status.warningContainer, Color(0xFFFFE69C), 0.55f),
                onSun = Color(0xFF302515),
                onSky = ink,
                accent = colors.primary,
                onAccent = colors.onPrimary,
            )
        }
        HeroAccentStyle.Tertiary -> {
            val base = colors.tertiaryContainer
            val ink = colors.onTertiaryContainer
            ExpressiveHeroPalette(
                sky = base,
                farHill = lerp(base, colors.tertiary, 0.18f),
                nearHill = lerp(base, colors.tertiary, 0.36f),
                frontHill = lerp(base, colors.tertiary, 0.56f),
                sun = lerp(status.warningContainer, Color(0xFFFFD993), 0.55f),
                onSun = Color(0xFF302515),
                onSky = ink,
                accent = colors.tertiary,
                onAccent = colors.onTertiary,
            )
        }
        HeroAccentStyle.Privacy -> {
            val base = status.successContainer
            val ink = status.onSuccessContainer
            ExpressiveHeroPalette(
                sky = base,
                farHill = lerp(base, status.success, 0.22f),
                nearHill = lerp(base, status.success, 0.44f),
                frontHill = lerp(base, status.success, 0.68f),
                sun = lerp(status.warningContainer, Color(0xFFFFED9B), 0.6f),
                onSun = Color(0xFF302515),
                onSky = ink,
                accent = status.success,
                onAccent = colors.surface,
            )
        }
    }
}

/**
 * Illustrated Material 3 Expressive hero card (§8.5 & §8.7):
 * - 30.dp rounded corners with 16.dp horizontal gutters
 * - Decorative layered hills, sparkles, and scalloped MaterialShapes badge (outside TalkBack)
 * - Single large tabular metric + optional unit + supporting label & detail
 * - Optional extra bottom clearance (36.dp) when an overlapping [FloatingTabs] capsule sits below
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
        append(label)
        append(": ")
        append(metric)
        if (unit.isNotBlank()) {
            append(" ")
            append(unit)
        }
        if (detail.isNotBlank()) {
            append(". ")
            append(detail)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = if (reserveBottomForTabs) 204.dp else 160.dp)
            .clip(shape)
            .background(palette.sky)
            .semantics(mergeDescendants = true) {
                contentDescription = metricDescription
            },
    ) {
        // Decorative layered landscape — excluded from accessibility tree.
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .clearAndSetSemantics {},
        ) {
            val w = size.width
            val h = size.height

            val far = Path().apply {
                moveTo(0f, h * 0.76f)
                quadraticTo(w * 0.14f, h * 0.56f, w * 0.32f, h * 0.68f)
                quadraticTo(w * 0.50f, h * 0.80f, w * 0.66f, h * 0.58f)
                quadraticTo(w * 0.83f, h * 0.44f, w, h * 0.49f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(far, color = palette.farHill)

            val near = Path().apply {
                moveTo(0f, h * 0.67f)
                cubicTo(w * 0.22f, h * 0.73f, w * 0.24f, h * 0.88f, w * 0.51f, h * 0.72f)
                cubicTo(w * 0.74f, h * 0.58f, w * 0.85f, h * 0.45f, w, h * 0.64f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(near, color = palette.nearHill)

            if (dashedSignalArc) {
                val arc = Path().apply {
                    moveTo(0f, h * 0.80f)
                    quadraticTo(w * 0.14f, h * 0.66f, w * 0.29f, h * 0.82f)
                    quadraticTo(w * 0.46f, h * 0.94f, w * 0.63f, h * 0.73f)
                    quadraticTo(w * 0.82f, h * 0.60f, w, h * 0.70f)
                }
                drawPath(
                    arc,
                    color = palette.sun.copy(alpha = 0.92f),
                    style = Stroke(
                        width = 3.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 6.dp.toPx()),
                        ),
                    ),
                )
            } else {
                // Stylized pine silhouette accents on the far ridge
                val treeXs = listOf(0.56f, 0.62f, 0.70f, 0.82f, 0.89f)
                treeXs.forEachIndexed { idx, xFrac ->
                    val cx = w * xFrac
                    val topY = h * (0.72f - (idx % 3) * 0.055f)
                    val s = (w / 380f).coerceIn(0.8f, 1.35f)
                    val tree = Path().apply {
                        moveTo(cx, topY)
                        lineTo(cx - 9f * s, topY + 20f * s)
                        lineTo(cx - 3.5f * s, topY + 20f * s)
                        lineTo(cx - 12f * s, topY + 34f * s)
                        lineTo(cx + 12f * s, topY + 34f * s)
                        lineTo(cx + 3.5f * s, topY + 20f * s)
                        lineTo(cx + 9f * s, topY + 20f * s)
                        close()
                    }
                    drawPath(tree, color = palette.frontHill)
                }
            }

            val front = Path().apply {
                moveTo(0f, h * 0.80f)
                quadraticTo(w * 0.14f, h * 0.91f, w * 0.30f, h * 0.83f)
                quadraticTo(w * 0.45f, h * 0.76f, w * 0.61f, h * 0.82f)
                quadraticTo(w * 0.80f, h * 0.88f, w, h * 0.72f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(front, color = palette.frontHill)

            // Four-point sun sparkles
            fun drawSparkle(cx: Float, cy: Float, r: Float) {
                val p = Path().apply {
                    moveTo(cx, cy - r)
                    quadraticTo(cx, cy, cx + r, cy)
                    quadraticTo(cx, cy, cx, cy + r)
                    quadraticTo(cx, cy, cx - r, cy)
                    quadraticTo(cx, cy, cx, cy - r)
                    close()
                }
                drawPath(p, color = palette.sun)
            }
            drawSparkle(w * 0.58f, h * 0.16f, 8.dp.toPx())
            drawSparkle(w * 0.66f, h * 0.36f, 5.5.dp.toPx())
            drawSparkle(w * 0.51f, h * 0.43f, 6.dp.toPx())

            // Subtle ambient highlight dot
            drawCircle(
                color = palette.sun.copy(alpha = 0.25f),
                radius = 16.dp.toPx(),
                center = Offset(w * 0.83f, h * 0.29f),
            )
        }

        // Metric copy + floating decorative badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 22.dp,
                    end = 20.dp,
                    top = 20.dp,
                    bottom = if (reserveBottomForTabs) 46.dp else 24.dp,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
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
                    color = palette.onSky.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .size(76.dp)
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
                    modifier = Modifier.size(34.dp),
                    tint = palette.onSun,
                )
            }
        }
    }
}

/**
 * Overlapping floating tab capsule (§8.5) with one sliding filled indicator behind the active tab.
 * Uses start-relative offsets so RTL follows tab order automatically and snaps under reduced motion.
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

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.surfaceContainer,
        shadowElevation = 4.dp,
        tonalElevation = 1.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
        ) {
            val slot = maxWidth / labels.size
            val target = slot * safeSelected
            val x by animateDpAsState(
                targetValue = target,
                animationSpec = if (LocalReducedMotion.current) {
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
                            .heightIn(min = 48.dp)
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
 * Combines [ExpressiveHeroSection] with an overlapping [FloatingTabs] capsule centered at ~92%
 * of the hero width, overlapping the lower edge by 28.dp while reserving the remaining height
 * properly in layout (§8.5).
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
    val overlap = 28.dp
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
        val overlapPx = overlap.roundToPx()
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

/**
 * Connected surface group corner positions (§8.7):
 * - 24.dp outer corners
 * - 6.dp inner corners
 * - 3.dp gap between adjacent rows
 */
enum class ConnectedGroupPosition {
    Single,
    First,
    Middle,
    Last,
}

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

fun groupPositionFor(index: Int, count: Int): ConnectedGroupPosition = when {
    count <= 1 -> ConnectedGroupPosition.Single
    index == 0 -> ConnectedGroupPosition.First
    index == count - 1 -> ConnectedGroupPosition.Last
    else -> ConnectedGroupPosition.Middle
}

/** Groups related preference/toggle rows with 3.dp gaps (§8.7). */
@Composable
fun ConnectedGroupColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        content = content,
    )
}

/**
 * Animated 42.dp icon well (§8.7): rounds smoothly from 15.dp to CircleShape (21.dp) when active
 * while keeping the icon glyph stationary.
 */
@Composable
fun ExpressiveIconWell(
    icon: ImageVector,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 42.dp,
    iconSize: Dp = 21.dp,
) {
    val reducedMotion = LocalReducedMotion.current
    val corner by animateDpAsState(
        targetValue = if (isActive) size / 2 else 15.dp,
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
                MaterialTheme.colorScheme.primary
            }).copy(alpha = contentAlpha),
        )
    }
}

/**
 * Full-width 56.dp pill primary action paired with an optional 56.dp rounded-square secondary
 * button (§7.4 & §8.6). Corners tighten smoothly on press and restore on release.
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
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                .heightIn(min = 56.dp),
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
                modifier = Modifier.size(56.dp),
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
