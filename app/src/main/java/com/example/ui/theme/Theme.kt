package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val NafethDarkColorScheme = darkColorScheme(
    primary = SkyPrimary,
    onPrimary = NavyVoid,
    primaryContainer = SkyContainerDark,
    onPrimaryContainer = SkyBright,
    secondary = SkyBright,
    onSecondary = NavyDeep,
    secondaryContainer = NavySoft,
    onSecondaryContainer = IceWhite,
    tertiary = SuccessMint,
    onTertiary = NavyVoid,
    background = NavyDeep,
    onBackground = IceWhite,
    surface = NavyDeep,
    onSurface = IceWhite,
    surfaceVariant = NavyCard,
    onSurfaceVariant = SlateTextMutedDark,
    surfaceContainerLowest = NavyVoid,
    surfaceContainerLow = NavyDeep,
    surfaceContainer = NavyCard,
    surfaceContainerHigh = NavyCardElevated,
    surfaceContainerHighest = NavySoft,
    outline = NavyBorder,
    outlineVariant = NavyBorder.copy(alpha = 0.6f),
    error = ErrorCoral,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val NafethLightColorScheme = lightColorScheme(
    primary = SkyDeep,
    onPrimary = Color.White,
    primaryContainer = SkyContainerLight,
    onPrimaryContainer = NavyDeep,
    secondary = NavySoft,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7EFFA),
    onSecondaryContainer = NavyDeep,
    tertiary = Color(0xFF16A34A),
    onTertiary = Color.White,
    background = SlateLight,
    onBackground = NavyDeep,
    surface = SlateLight,
    onSurface = NavyDeep,
    surfaceVariant = SlateCardLight,
    onSurfaceVariant = SlateTextMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = SlateLight,
    surfaceContainer = SlateCardLight,
    surfaceContainerHigh = Color(0xFFEAF1FA),
    surfaceContainerHighest = Color(0xFFDDE8F6),
    outline = SlateBorderLight,
    outlineVariant = SlateBorderLight.copy(alpha = 0.7f),
    error = ErrorCoral,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF991B1B)
)

val NafethShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NafethTheme(
    darkTheme: Boolean = true,
    isArabic: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NafethDarkColorScheme else NafethLightColorScheme
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = nafethTypography(isArabic = isArabic),
            shapes = NafethShapes,
            content = content
        )
    }
}
