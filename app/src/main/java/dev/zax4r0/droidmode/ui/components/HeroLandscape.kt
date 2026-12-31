package dev.zax4r0.droidmode.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme

/**
 * Color palette for the decorative layered hero illustration (my-designs/android.md § 8.5).
 * Derived from active Material 3 and fixed semantic status roles — zero hardcoded decorative hexes.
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

/** Semantic accent family for hero cards and their paired floating tab indicator. */
enum class HeroAccentStyle {
    Primary,
    Tertiary,
    Privacy,
}

/** Derives a theme-harmonized [ExpressiveHeroPalette] for light, dark, AMOLED, and dynamic themes. */
@Composable
fun rememberHeroPalette(style: HeroAccentStyle = HeroAccentStyle.Primary): ExpressiveHeroPalette {
    val colors = MaterialTheme.colorScheme
    val status = DroidModeTheme.status
    return when (style) {
        HeroAccentStyle.Primary -> {
            val base = colors.primaryContainer
            ExpressiveHeroPalette(
                sky = base,
                farHill = lerp(base, colors.primary, 0.18f),
                nearHill = lerp(base, colors.primary, 0.36f),
                frontHill = lerp(base, colors.primary, 0.56f),
                sun = status.warningContainer,
                onSun = status.onWarningContainer,
                onSky = colors.onPrimaryContainer,
                accent = colors.primary,
                onAccent = colors.onPrimary,
            )
        }
        HeroAccentStyle.Tertiary -> {
            val base = colors.tertiaryContainer
            ExpressiveHeroPalette(
                sky = base,
                farHill = lerp(base, colors.tertiary, 0.18f),
                nearHill = lerp(base, colors.tertiary, 0.36f),
                frontHill = lerp(base, colors.tertiary, 0.56f),
                sun = colors.secondaryContainer,
                onSun = colors.onSecondaryContainer,
                onSky = colors.onTertiaryContainer,
                accent = colors.tertiary,
                onAccent = colors.onTertiary,
            )
        }
        HeroAccentStyle.Privacy -> {
            val base = status.successContainer
            ExpressiveHeroPalette(
                sky = base,
                farHill = lerp(base, status.success, 0.22f),
                nearHill = lerp(base, status.success, 0.44f),
                frontHill = lerp(base, status.success, 0.68f),
                sun = status.warningContainer,
                onSun = status.onWarningContainer,
                onSky = status.onSuccessContainer,
                accent = status.success,
                onAccent = colors.surface,
            )
        }
    }
}

/**
 * Decorative rolling-hills landscape drawn behind hero metrics.
 * Wrapped in [clearAndSetSemantics] so TalkBack skips decorative shapes.
 */
@Composable
internal fun HeroLandscapeCanvas(
    palette: ExpressiveHeroPalette,
    dashedSignalArc: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.clearAndSetSemantics {}) {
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
                moveTo(0f, h * 0.82f)
                quadraticTo(w * 0.14f, h * 0.68f, w * 0.29f, h * 0.84f)
                quadraticTo(w * 0.46f, h * 0.94f, w * 0.63f, h * 0.75f)
                quadraticTo(w * 0.82f, h * 0.62f, w, h * 0.72f)
            }
            drawPath(
                arc,
                color = palette.sun.copy(alpha = 0.88f),
                style = Stroke(
                    width = 3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
                ),
            )
        } else {
            // Stylized ridge silhouettes for non-radio hero cards.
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
            moveTo(0f, h * 0.82f)
            quadraticTo(w * 0.14f, h * 0.91f, w * 0.30f, h * 0.84f)
            quadraticTo(w * 0.45f, h * 0.78f, w * 0.61f, h * 0.84f)
            quadraticTo(w * 0.80f, h * 0.89f, w, h * 0.74f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(front, color = palette.frontHill)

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

        drawCircle(
            color = palette.sun.copy(alpha = 0.25f),
            radius = 16.dp.toPx(),
            center = Offset(w * 0.83f, h * 0.29f),
        )
    }
}
