package dev.zax4r0.droidmode.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.zax4r0.droidmode.ui.theme.DarkStatusColors
import dev.zax4r0.droidmode.ui.theme.DroidModeFonts
import dev.zax4r0.droidmode.ui.theme.DroidModeTextStyles
import dev.zax4r0.droidmode.ui.theme.FallbackDarkColors
import dev.zax4r0.droidmode.ui.theme.FallbackLightColors
import dev.zax4r0.droidmode.ui.theme.LightStatusColors
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion
import dev.zax4r0.droidmode.ui.theme.StatusColors
import dev.zax4r0.droidmode.ui.theme.droidModeTextStyles
import dev.zax4r0.droidmode.ui.theme.droidModeTypography
import dev.zax4r0.droidmode.ui.theme.rememberReducedMotion

internal val LocalStatusColors = compositionLocalOf { LightStatusColors }
internal val LocalDroidModeTextStyles = compositionLocalOf<DroidModeTextStyles> {
    error("DroidModeTheme is not installed")
}

/** Accessors for DroidMode theme extensions beyond standard Material 3 roles. */
object DroidModeTheme {
    val status: StatusColors
        @Composable @ReadOnlyComposable get() = LocalStatusColors.current

    val text: DroidModeTextStyles
        @Composable @ReadOnlyComposable get() = LocalDroidModeTextStyles.current
}

/**
 * Material 3 Expressive theme for DroidMode. Uses Material You dynamic color on Android 12+ and
 * falls back to DroidMode's blue palette (#1660A5).
 */
@Composable
fun DroidModeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FallbackDarkColors
        else -> FallbackLightColors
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
            typography = typography,
            content = content,
        )
    }
}
