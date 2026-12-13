package com.kmpstarter.generator_web.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** True when the user asked the OS for less motion; every animation in the app then snaps. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** [spec], or an instant change under reduced motion. */
@Composable
fun <T> motion(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else spec

/** [spec], or an instant change when [reduced]; for places that can't read composition locals (transition specs). */
fun <T> motion(reduced: Boolean, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
    if (reduced) snap() else spec

/** Brand colors from the KMP Starter logo: cyan, indigo and violet. Used by the background and gradients. */
object Brand {
    val Cyan = Color(0xFF22C8F5)
    val Indigo = Color(0xFF3D4BE6)
    val Violet = Color(0xFFA66CF6)
}

// Indigo with a cyan accent, after the logo.
private val LightColors = lightColorScheme(
    primary = Color(0xFF4648D4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE1E0FF),
    onPrimaryContainer = Color(0xFF0C0A6E),
    secondary = Color(0xFF5C5D72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE1E0F9),
    onSecondaryContainer = Color(0xFF191A2C),
    tertiary = Color(0xFF00658E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC6E7FF),
    onTertiaryContainer = Color(0xFF001E2E),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE3E1EC),
    onSurfaceVariant = Color(0xFF46464F),
    outline = Color(0xFF777680),
    outlineVariant = Color(0xFFC7C5D0),
    inverseSurface = Color(0xFF303036),
    inverseOnSurface = Color(0xFFF2EFF7),
    inversePrimary = Color(0xFFC0C1FF),
    surfaceTint = Color(0xFF4648D4),
    surfaceBright = Color(0xFFFBF8FF),
    surfaceDim = Color(0xFFDBD9E0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2FA),
    surfaceContainer = Color(0xFFEFEDF4),
    surfaceContainerHigh = Color(0xFFEAE7EF),
    surfaceContainerHighest = Color(0xFFE4E1E9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC0C1FF),
    onPrimary = Color(0xFF1A1890),
    primaryContainer = Color(0xFF3434BB),
    onPrimaryContainer = Color(0xFFE1E0FF),
    secondary = Color(0xFFC5C4DD),
    onSecondary = Color(0xFF2E2F42),
    secondaryContainer = Color(0xFF444559),
    onSecondaryContainer = Color(0xFFE1E0F9),
    tertiary = Color(0xFF82CFFF),
    onTertiary = Color(0xFF00344C),
    tertiaryContainer = Color(0xFF004C6C),
    onTertiaryContainer = Color(0xFFC6E7FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF121318),
    onBackground = Color(0xFFE4E1E9),
    surface = Color(0xFF121318),
    onSurface = Color(0xFFE4E1E9),
    surfaceVariant = Color(0xFF46464F),
    onSurfaceVariant = Color(0xFFC7C5D0),
    outline = Color(0xFF918F9A),
    outlineVariant = Color(0xFF46464F),
    inverseSurface = Color(0xFFE4E1E9),
    inverseOnSurface = Color(0xFF303036),
    inversePrimary = Color(0xFF4648D4),
    surfaceTint = Color(0xFFC0C1FF),
    surfaceBright = Color(0xFF39393F),
    surfaceDim = Color(0xFF121318),
    surfaceContainerLowest = Color(0xFF0D0E13),
    surfaceContainerLow = Color(0xFF1B1B21),
    surfaceContainer = Color(0xFF1F1F25),
    surfaceContainerHigh = Color(0xFF2A292F),
    surfaceContainerHighest = Color(0xFF34343A),
)

private val BaseTypography = Typography()

private val GeneratorTypography = BaseTypography.copy(
    displaySmall = BaseTypography.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
    headlineSmall = BaseTypography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

private val GeneratorShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun GeneratorTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = animated(if (dark) DarkColors else LightColors),
        typography = GeneratorTypography,
        shapes = GeneratorShapes,
        content = content,
    )
}

/** Cross-fades the colors the app uses when the theme flips. */
@Composable
private fun animated(target: ColorScheme): ColorScheme =
    target.copy(
        primary = target.primary.fade(),
        onPrimary = target.onPrimary.fade(),
        primaryContainer = target.primaryContainer.fade(),
        onPrimaryContainer = target.onPrimaryContainer.fade(),
        secondaryContainer = target.secondaryContainer.fade(),
        onSecondaryContainer = target.onSecondaryContainer.fade(),
        tertiaryContainer = target.tertiaryContainer.fade(),
        onTertiaryContainer = target.onTertiaryContainer.fade(),
        background = target.background.fade(),
        onBackground = target.onBackground.fade(),
        surface = target.surface.fade(),
        onSurface = target.onSurface.fade(),
        onSurfaceVariant = target.onSurfaceVariant.fade(),
        outline = target.outline.fade(),
        outlineVariant = target.outlineVariant.fade(),
        surfaceContainerLowest = target.surfaceContainerLowest.fade(),
        surfaceContainerLow = target.surfaceContainerLow.fade(),
        surfaceContainer = target.surfaceContainer.fade(),
        surfaceContainerHigh = target.surfaceContainerHigh.fade(),
        surfaceContainerHighest = target.surfaceContainerHighest.fade(),
    )

@Composable
private fun Color.fade(): Color =
    animateColorAsState(this, motion(tween(durationMillis = 350)), label = "theme").value
