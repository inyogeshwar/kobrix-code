package com.kobrix.code.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.AccentPreset

data class KobrixPalette(
    val isDark: Boolean,
    val bgCanvas: Color,
    val auraTopStart: Color,
    val auraTopMid: Color,
    val cardBg: Color,
    val cardElevated: Color,
    val cardStroke: Color,
    val crimsonPrimary: Color,
    val crimsonBright: Color,
    val crimsonSoft: Color,
    val crimsonRail: Color,
    val userBubbleBg: Color,
    val userBubbleText: Color,
    val darkTerminalBg: Color,
    val darkTerminalBorder: Color,
    val emeraldBadge: Color,
    val emeraldSoft: Color,
    val amberBadge: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val inputPillBg: Color,
    val dividerHairline: Color
)

val LightRosePalette = KobrixPalette(
    isDark = false,
    bgCanvas = Color(0xFFF7F7F9),
    auraTopStart = Color(0xFFD9435E),
    auraTopMid = Color(0xFFF2B6C2),
    cardBg = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFFBFBFD),
    cardStroke = Color(0xFFEBECEF),
    crimsonPrimary = Color(0xFFC81E3D),
    crimsonBright = Color(0xFFE11D48),
    crimsonSoft = Color(0xFFFCE8EC),
    crimsonRail = Color(0xFFE23B59),
    userBubbleBg = Color(0xFFF6E3E7),
    userBubbleText = Color(0xFF18181B),
    darkTerminalBg = Color(0xFF191A1F),
    darkTerminalBorder = Color(0xFF2B2D35),
    emeraldBadge = Color(0xFF10B981),
    emeraldSoft = Color(0xFFE6F7F0),
    amberBadge = Color(0xFFF59E0B),
    textPrimary = Color(0xFF18181B),
    textSecondary = Color(0xFF52525B),
    textMuted = Color(0xFF8A8A94),
    inputPillBg = Color(0xFFFFFFFF),
    dividerHairline = Color(0xFFEEEEF2)
)

val LightTerracottaPalette = LightRosePalette.copy(
    auraTopStart = Color(0xFFC46A47),
    auraTopMid = Color(0xFFF0CAB9),
    crimsonPrimary = Color(0xFF9C3E24),
    crimsonBright = Color(0xFFC45535),
    crimsonSoft = Color(0xFFFAEDE8),
    crimsonRail = Color(0xFFC46A47),
    userBubbleBg = Color(0xFFE7EFF8),
    userBubbleText = Color(0xFF18181B)
)

val LightIndigoPalette = LightRosePalette.copy(
    auraTopStart = Color(0xFF3B82F6),
    auraTopMid = Color(0xFFBFDBFE),
    crimsonPrimary = Color(0xFF2563EB),
    crimsonBright = Color(0xFF3B82F6),
    crimsonSoft = Color(0xFFEFF6FF),
    crimsonRail = Color(0xFF3B82F6),
    userBubbleBg = Color(0xFFE2EEFF),
    userBubbleText = Color(0xFF18181B)
)

val DarkStudioPalette = KobrixPalette(
    isDark = true,
    bgCanvas = Color(0xFF0C0D12),
    auraTopStart = Color(0xFF4A1321),
    auraTopMid = Color(0xFF241219),
    cardBg = Color(0xFF161820),
    cardElevated = Color(0xFF1D202B),
    cardStroke = Color(0xFF2A2E3C),
    crimsonPrimary = Color(0xFFFB4D6D),
    crimsonBright = Color(0xFFFF6B84),
    crimsonSoft = Color(0xFF3A1822),
    crimsonRail = Color(0xFFFB4D6D),
    userBubbleBg = Color(0xFF2A2D39),
    userBubbleText = Color(0xFFF8FAFC),
    darkTerminalBg = Color(0xFF101218),
    darkTerminalBorder = Color(0xFF2A2E3C),
    emeraldBadge = Color(0xFF10B981),
    emeraldSoft = Color(0xFF112C24),
    amberBadge = Color(0xFFFBBF24),
    textPrimary = Color(0xFFF4F4F6),
    textSecondary = Color(0xFFA1A1AA),
    textMuted = Color(0xFF71717A),
    inputPillBg = Color(0xFF1A1C24),
    dividerHairline = Color(0xFF252834)
)

// Warm Charcoal Espresso matching 245167.mp4 dark mode
val DarkEspressoPalette = DarkStudioPalette.copy(
    bgCanvas = Color(0xFF151210),
    auraTopStart = Color(0xFF4A2518),
    auraTopMid = Color(0xFF241813),
    cardBg = Color(0xFF1F1A17),
    cardElevated = Color(0xFF28221E),
    cardStroke = Color(0xFF362E29),
    crimsonPrimary = Color(0xFFD97757),
    crimsonBright = Color(0xFFE88D6D),
    crimsonSoft = Color(0xFF3B241B),
    crimsonRail = Color(0xFFD97757),
    userBubbleBg = Color(0xFF302824),
    inputPillBg = Color(0xFF221D1A),
    dividerHairline = Color(0xFF2E2723)
)

val DarkIndigoPalette = DarkStudioPalette.copy(
    auraTopStart = Color(0xFF172554),
    auraTopMid = Color(0xFF0F172A),
    crimsonPrimary = Color(0xFF60A5FA),
    crimsonBright = Color(0xFF93C5FD),
    crimsonSoft = Color(0xFF1E3A8A),
    crimsonRail = Color(0xFF60A5FA)
)

val LocalKobrixPalette = staticCompositionLocalOf { LightRosePalette }

object KobrixColors {
    val ObsidianBg @Composable get() = LocalKobrixPalette.current.bgCanvas
    val SurfaceDark @Composable get() = LocalKobrixPalette.current.cardBg
    val CardSurface @Composable get() = LocalKobrixPalette.current.cardBg
    val CardElevated @Composable get() = LocalKobrixPalette.current.cardElevated
    val BorderSubtle @Composable get() = LocalKobrixPalette.current.cardStroke

    val CyanAccent @Composable get() = LocalKobrixPalette.current.crimsonPrimary
    val VioletAccent @Composable get() = LocalKobrixPalette.current.crimsonBright
    val EmeraldOk @Composable get() = LocalKobrixPalette.current.emeraldBadge
    val AmberWarn @Composable get() = LocalKobrixPalette.current.amberBadge
    val CoralError @Composable get() = LocalKobrixPalette.current.crimsonBright

    val TextPrimary @Composable get() = LocalKobrixPalette.current.textPrimary
    val TextSecondary @Composable get() = LocalKobrixPalette.current.textSecondary
    val TextMuted @Composable get() = LocalKobrixPalette.current.textMuted
}

private val KobrixTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.6).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 22.5.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.2.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.05.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KobrixTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    accentPreset: AccentPreset = AccentPreset.CRIMSON_ROSE,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val basePalette = when {
        darkTheme && accentPreset == AccentPreset.WARM_TERRACOTTA -> DarkEspressoPalette
        darkTheme && accentPreset == AccentPreset.OCEAN_INDIGO -> DarkIndigoPalette
        darkTheme -> DarkStudioPalette
        accentPreset == AccentPreset.WARM_TERRACOTTA -> LightTerracottaPalette
        accentPreset == AccentPreset.OCEAN_INDIGO -> LightIndigoPalette
        else -> LightRosePalette
    }

    val dynamicScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null

    val palette = if (dynamicScheme != null) {
        basePalette.copy(
            crimsonPrimary = dynamicScheme.primary,
            crimsonBright = dynamicScheme.secondary,
            crimsonSoft = dynamicScheme.primaryContainer,
            crimsonRail = dynamicScheme.primary,
            auraTopStart = dynamicScheme.primary.copy(alpha = 0.72f),
            auraTopMid = dynamicScheme.primaryContainer
        )
    } else basePalette

    val colorScheme = dynamicScheme ?: if (darkTheme) {
        darkColorScheme(
            primary = palette.crimsonPrimary,
            onPrimary = Color.White,
            secondary = palette.crimsonBright,
            tertiary = palette.emeraldBadge,
            background = palette.bgCanvas,
            onBackground = palette.textPrimary,
            surface = palette.cardBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardStroke
        )
    } else {
        lightColorScheme(
            primary = palette.crimsonPrimary,
            onPrimary = Color.White,
            secondary = palette.crimsonBright,
            tertiary = palette.emeraldBadge,
            background = palette.bgCanvas,
            onBackground = palette.textPrimary,
            surface = palette.cardBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardStroke
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? android.app.Activity ?: return@SideEffect
            WindowCompat.getInsetsController(activity.window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = (baseDensity.fontScale * fontScale).coerceIn(0.8f, 1.5f)
    )
    // Remove harsh grey rectangular tap/ripple shadow on every button, card, and pill
    CompositionLocalProvider(
        LocalKobrixPalette provides palette,
        LocalDensity provides scaledDensity,
        LocalRippleConfiguration provides null
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KobrixTypography,
            content = content
        )
    }
}

@Composable
fun KobrixAuraBackground(
    modifier: Modifier = Modifier,
    strongAura: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalKobrixPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.bgCanvas)
            .background(
                Brush.linearGradient(
                    0.0f to p.auraTopStart.copy(alpha = if (strongAura) 0.85f else 0.72f),
                    0.18f to p.auraTopMid.copy(alpha = if (strongAura) 0.65f else 0.45f),
                    0.40f to p.bgCanvas.copy(alpha = 0.0f),
                    start = Offset(0f, 0f),
                    end = Offset(180f, 950f)
                )
            ),
        content = content
    )
}
