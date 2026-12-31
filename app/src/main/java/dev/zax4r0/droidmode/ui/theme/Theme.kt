package dev.zax4r0.droidmode.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

internal val LocalStatusColors = compositionLocalOf { LightStatusColors }
internal val LocalDroidModeTextStyles = compositionLocalOf<DroidModeTextStyles> {
    error("DroidModeTheme is not installed")
}

/** Accessors for DroidMode theme extensions beyond standard Material 3 roles. */
object DroidModeTheme {
    /** Fixed semantic status colors unaffected by Material You wallpaper extraction. */
    val status: StatusColors
        @Composable @ReadOnlyComposable get() = LocalStatusColors.current

    /** Monospace and telemetry styles for package IDs, RF metrics, and numeric readouts. */
    val text: DroidModeTextStyles
        @Composable @ReadOnlyComposable get() = LocalDroidModeTextStyles.current
}

/**
 * Material 3 Expressive theme for DroidMode (my-designs/android.md § 10).
 * Uses Material You dynamic color on Android 12+, falls back to the #1660A5 blue palette,
 * supports optional AMOLED pure-black surfaces, and syncs system bar icon tint.
 */
@Composable
fun DroidModeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    amoledBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current

    var colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FallbackDarkColors
        else -> FallbackLightColors
    }
    if (darkTheme && amoledBlack) {
        colorScheme = colorScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF08080A),
            surfaceContainer = Color(0xFF0E0E10),
            surfaceContainerHigh = Color(0xFF18181B),
            surfaceContainerHighest = Color(0xFF222226),
        )
    }

    // Keep status and navigation bar icons readable across light, dark, and AMOLED themes.
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val typography = remember(context) { droidModeTypography(DroidModeFonts.uiFamily(context)) }
    val textStyles = remember(context) { droidModeTextStyles(DroidModeFonts.monoFamily(context)) }
    val reducedMotion = rememberReducedMotion()

    CompositionLocalProvider(
        LocalStatusColors provides if (darkTheme) DarkStatusColors else LightStatusColors,
        LocalDroidModeTextStyles provides textStyles,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = AppShapes,
            typography = typography,
            content = content,
        )
    }
}
