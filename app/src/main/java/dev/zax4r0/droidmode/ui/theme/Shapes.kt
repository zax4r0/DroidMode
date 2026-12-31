package dev.zax4r0.droidmode.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.toPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/**
 * Corner radius scale aligned with my-designs/android.md § 5.1.
 * Hero cards use 30.dp; pills, buttons, tabs, and badges use CircleShape (50%).
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),   // ConnectedGroup inner corners
    small = RoundedCornerShape(14.dp),       // Icon wells (inactive), code blocks, pressed pill
    medium = RoundedCornerShape(20.dp),      // Standalone compact cards, bottom-sheet option rows
    large = RoundedCornerShape(24.dp),       // ConnectedGroup outer corners, feature/bento cards
    extraLarge = RoundedCornerShape(28.dp),  // AlertDialog, ModalBottomSheet top corners
)

/**
 * A [Shape] backed by an `androidx.graphics.shapes.Morph` between two Material polygons.
 * Reads [progress] inside [createOutline] so animating morphs never triggers recomposition.
 */
class MorphShape(
    private val morph: Morph,
    private val progress: () -> Float,
) : Shape {
    private val path = Path()
    private val matrix = Matrix()

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        path.rewind()
        morph.toPath(progress().coerceIn(0f, 1f), path)
        matrix.reset()
        matrix.scale(size.width, size.height)
        val scaled = Path()
        scaled.addPath(path)
        scaled.transform(matrix)
        return Outline.Generic(scaled)
    }
}

/** Static Material 3 Expressive polygon as a Compose [Shape]. */
fun PolygonShape(polygon: RoundedPolygon): Shape = MorphShape(Morph(polygon, polygon)) { 0f }
