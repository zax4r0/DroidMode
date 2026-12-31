package dev.zax4r0.droidmode.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion
import dev.zax4r0.droidmode.ui.theme.PolygonShape

/** Material 3 Expressive wavy progress bar for determinate downloads. Stops waving under reduced motion. */
@Composable
fun WavyDownloadProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primaryContainer,
) {
    val reduced = LocalReducedMotion.current
    LinearWavyProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth(),
        color = color,
        trackColor = trackColor,
        waveSpeed = if (reduced) 0.dp else 20.dp,
    )
}

/** Material 3 Expressive indeterminate wavy progress bar. Flat when animations are disabled. */
@Composable
fun WavyBusyProgress(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primaryContainer,
) {
    val reduced = LocalReducedMotion.current
    LinearWavyProgressIndicator(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        color = color,
        trackColor = trackColor,
        amplitude = if (reduced) 0f else 1f,
    )
}

/** Material 3 Expressive morphing polygon loading spinner (falls back to static cookie under reduced motion). */
@Composable
fun ExpressiveLoadingSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    if (LocalReducedMotion.current) {
        Box(
            modifier
                .size(size)
                .clip(PolygonShape(MaterialShapes.Cookie9Sided))
                .background(color)
        )
    } else {
        LoadingIndicator(
            modifier = modifier.size(size),
            color = color,
        )
    }
}

/** Compact circular wavy score gauge for Smart Network quality telemetry. */
@Composable
fun QualityScoreRing(
    score: Int,
    grade: String,
    modifier: Modifier = Modifier,
    ringSize: Dp = 56.dp,
) {
    val reduced = LocalReducedMotion.current
    val statusColors = DroidModeTheme.status
    val fraction = (score / 100f).coerceIn(0f, 1f)
    val accent = when {
        score >= 70 -> statusColors.success
        score >= 45 -> statusColors.warning
        else -> MaterialTheme.colorScheme.error
    }
    val track = when {
        score >= 70 -> statusColors.successContainer
        score >= 45 -> statusColors.warningContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val density = LocalDensity.current
    val stroke = with(density) { Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round) }

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center,
    ) {
        CircularWavyProgressIndicator(
            progress = { fraction },
            modifier = Modifier.size(ringSize),
            color = accent,
            trackColor = track,
            stroke = stroke,
            trackStroke = stroke,
            waveSpeed = if (reduced) 0.dp else 14.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                style = DroidModeTheme.text.mono,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = grade.take(4),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
            )
        }
    }
}
