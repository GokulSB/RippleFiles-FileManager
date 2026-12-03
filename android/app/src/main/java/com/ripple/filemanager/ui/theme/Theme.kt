package com.ripple.filemanager.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.ripple.filemanager.DarkSurfaceStyle
import com.ripple.filemanager.ui.expressive.AmoledExpressiveColorScheme
import com.ripple.filemanager.ui.expressive.DarkExpressiveColorScheme
import com.ripple.filemanager.ui.expressive.LightExpressiveColorScheme
import com.ripple.filemanager.ui.expressive.LocalExpressiveColors
import com.ripple.filemanager.ui.expressive.ExpressiveColorScheme
import com.ripple.filemanager.ui.expressive.ExpressiveTokens

// Fixed light palette (fallback + base for everything non-accent)
val LightBackground = Color(0xFFFDF6F0)   // crisp warm cream base
val LightSurface    = Color(0xFFEAD0B4)   // warm card surface
val LightBorder     = Color(0xFF2E1B10).copy(alpha = 0.14f)
val LightTextPrimary   = Color(0xFF2E1B10)
val LightTextSecondary = Color(0xFF7A5136)

// Fixed dark palette (fallback + base for everything non-accent)
val DarkBackground = Color(0xFF1B1210)   // expressive warm cocoa base
val DarkSurface    = Color(0xFF33281E)   // storage cards & chip area (elevated brown)
val DarkSurface2   = Color(0xFF2B2218)   // bottom sheet layout (middle elevation)
val DarkBorder     = Color(0xFF4F4235)
val DarkTextPrimary   = Color(0xFFEBE0D1)
val DarkTextSecondary = Color(0xFFB5A99A)

// Fixed amber fallback accent — used when dynamic color is off/unavailable
val AmberPrimary          = Color(0xFFC1602F)
val AmberPrimaryContainer = Color(0xFFF3E3D2)
val AmberOnPrimary        = Color(0xFFFFF5EE)

// Folder category tints — NEVER dynamic, these encode folder identity
val FolderGreen  = Color(0xFF3B6D11) to Color(0xFFEAF3DE)
val FolderBlue   = Color(0xFF185FA5) to Color(0xFFE6F1FB)
val FolderTeal   = Color(0xFF0F6E56) to Color(0xFFE1F5EE)
val FolderCoral  = Color(0xFF993C1D) to Color(0xFFFAECE7)
val FolderPink   = Color(0xFF993556) to Color(0xFFFBEAF0)
val FolderViolet = Color(0xFF6B4BA3) to Color(0xFFEFE6FB)

fun hsl(h: Float, s: Float, l: Float): Color {
    val wrappedHue = ((h % 360f) + 360f) % 360f
    return Color(ColorUtils.HSLToColor(floatArrayOf(wrappedHue, s / 100f, l / 100f)))
}

// ── Skyline Ledger design tokens ──────────────────────────────────────────────
object SkylineColors {

    var Background: Color = Color(0xFF1B1210)
    var Surface: Color = Color(0xFF1F1D1B)
    var Surface2: Color = Color(0xFF282522)
    var Border: Color = Color(0xFF3D3833)
    
    var Amber: Color = Color(0xFFF1B761)
    var AmberDim: Color = Color(0xFFC08630)
    var ContainerSecondary: Color = Color(0xFF2A1F14)
    var ContainerTertiary: Color = Color(0xFF2A1F14)
    var Dust: Color = Color(0xFF7A8686)
    var Sage: Color = Color(0xFF7A867A)
    var Rust: Color = Color(0xFF867A7A)

    var TextPrimary: Color = Color(0xFFE4E4E4)
    var TextPrimary2: Color = Color(0xFFCCCCCC)
    var TextDim: Color = Color(0xFF999999)
    var TextDim2: Color = Color(0xFF666666)

    var AccentGreen: Color = Color(0xFF81C784)
    var AccentBlue: Color = Color(0xFF64B5F6)
    var AccentTeal: Color = Color(0xFF4DB6AC)
    var AccentPrimary: Color = Color(0xFFFFB74D)
    var AccentRed: Color = Color(0xFFE57373)
    var AccentPink: Color = Color(0xFFF06292)
    var AccentViolet: Color = Color(0xFFBA68C8)

    fun updateColors(isDark: Boolean, dynamicColor: Boolean, customHue: Float, lightnessOffset: Float, invertText: Boolean, context: android.content.Context, isAmoled: Boolean = false) {
        val isDynamic = dynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
        val dynamicScheme = if (isDynamic) {
            try {
                if (isDark) androidx.compose.material3.dynamicDarkColorScheme(context)
                else androidx.compose.material3.dynamicLightColorScheme(context)
            } catch (e: Exception) {
                null
            }
        } else null

        val effectiveHue = if (dynamicScheme != null) {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(dynamicScheme.primary.toArgb(), hsv)
            hsv[0]
        } else {
            customHue
        }
        val isCocoa = !isDynamic && kotlin.math.abs(customHue - 14f) < 4f

        if (isDark) {
            if (isCocoa) {
                if (isAmoled) {
                    Background = Color(0xFF000000)
                    Surface2 = Color(0xFF0A0605)
                    Surface = Color(0xFF110B09)
                    Border = Color(0xFFFFE4DC).copy(alpha = 0.10f)
                } else {
                    Background = Color(0xFF1B1210)
                    Surface2 = Color(0xFF3F2420)
                    Surface = Color(0xFF5E352D)
                    Border = Color(0xFFFFCDBE).copy(alpha = 0.14f)
                }
                Amber = Color(0xFFF8B8A8)
                AmberDim = if (isAmoled) Color(0xFF1A1210) else Color(0xFF5E352D)
                ContainerSecondary = if (isAmoled) Color(0xFF110B09) else Color(0xFF3F2420)
                ContainerTertiary = if (isAmoled) Color(0xFF1A1210) else Color(0xFF71443A)
                Dust = Color(0xFFD6A598)
                Sage = Color(0xFF7FD9C8)
                Rust = Color(0xFFFF9F88)
                AccentGreen = Color(0xFFB6DB9C)
                AccentBlue = Color(0xFF9FCBF5)
                AccentTeal = Color(0xFF7FD9C8)
                AccentPrimary = Amber
                AccentRed = Color(0xFFF5A9C3)
                AccentPink = Color(0xFFF5A9C3)
                AccentViolet = Color(0xFFB892F2)
            } else {
                if (isAmoled) {
                    Background = Color(0xFF000000)
                    Surface2 = Color(0xFF0A0605)
                    Surface = Color(0xFF110B09)
                    Border = hsl(effectiveHue, 25f, 85f).copy(alpha = 0.10f)
                } else {
                    Background = hsl(effectiveHue, 18f, (8f + lightnessOffset).coerceIn(4f, 20f))
                    Surface2 = hsl(effectiveHue, 26f, (11f + lightnessOffset).coerceIn(5f, 25f))
                    Surface = hsl(effectiveHue, 24f, (16f + lightnessOffset).coerceIn(8f, 35f))
                    Border = hsl(effectiveHue, 25f, 85f).copy(alpha = 0.14f)
                }
                Amber = hsl(effectiveHue, 82f, (74f + lightnessOffset).coerceIn(45f, 90f))
                AmberDim = if (isAmoled) Color(0xFF1A1210) else hsl(effectiveHue, 24f, 16f)
                ContainerSecondary = if (isAmoled) Color(0xFF110B09) else hsl(effectiveHue, 26f, 11f)
                ContainerTertiary = if (isAmoled) Color(0xFF1A1210) else hsl(effectiveHue, 22f, 22f)
                Dust = hsl(effectiveHue, 20f, 72f)
                Sage = hsl(effectiveHue + 90f, 40f, 75f)
                Rust = hsl(effectiveHue + 180f, 40f, 75f)
                AccentGreen = hsl(101f, 40f, 75f)
                AccentBlue = hsl(203f, 75f, 75f)
                AccentTeal = hsl(173f, 61f, 75f)
                AccentPrimary = Amber
                AccentRed = hsl(7f, 80f, 75f)
                AccentPink = hsl(339f, 80f, 78f)
                AccentViolet = hsl(263f, 78f, 78f)
            }
        } else {
            if (isCocoa) {
                Background = Color(0xFFFDF8F3)
                Surface = Color(0xFFE8CBA5)
                Surface2 = Color(0xFFF2E1CB)
                Border = Color(0xFF2B1A10).copy(alpha = 0.09f)
                Amber = Color(0xFFB85A2C)
                AmberDim = Color(0xFFF2E1CB)
                ContainerSecondary = Color(0xFFD9AE78)
                ContainerTertiary = Color(0xFFE8CBA5)
                Dust = Color(0xFF7C5A3E)
                Sage = Color(0xFF7FD9C8)
                Rust = Color(0xFFFF9F88)
                AccentGreen = Color(0xFF3B6D11)
                AccentBlue = Color(0xFF185FA5)
                AccentTeal = Color(0xFF0F6E56)
                AccentPrimary = Amber
                AccentRed = Color(0xFF993C1D)
                AccentPink = Color(0xFF993556)
                AccentViolet = Color(0xFF6B4BA3)
            } else {
                Background = hsl(effectiveHue, 25f, (97f + lightnessOffset).coerceIn(90f, 99f))
                Surface = hsl(effectiveHue, 30f, (81f + lightnessOffset).coerceIn(68f, 88f))
                Surface2 = hsl(effectiveHue, 32f, (89f + lightnessOffset).coerceIn(78f, 95f))
                Border = hsl(effectiveHue, 25f, 25f).copy(alpha = 0.14f)
                Amber = hsl(effectiveHue, 72f, (48f + lightnessOffset).coerceIn(30f, 70f))
                AmberDim = hsl(effectiveHue, 32f, 89f)
                ContainerSecondary = hsl(effectiveHue, 32f, 71f)
                ContainerTertiary = hsl(effectiveHue, 30f, 81f)
                Dust = hsl(effectiveHue, 25f, 35f)
                Sage = hsl(effectiveHue + 90f, 45f, 50f)
                Rust = hsl(effectiveHue + 180f, 45f, 50f)
                AccentGreen = hsl(101f, 40f, 50f)
                AccentBlue = hsl(203f, 75f, 50f)
                AccentTeal = hsl(173f, 61f, 45f)
                AccentPrimary = Amber
                AccentRed = hsl(7f, 70f, 50f)
                AccentPink = hsl(339f, 70f, 55f)
                AccentViolet = hsl(263f, 70f, 55f)
            }
        }
        
        if (invertText) {
            TextPrimary = if (isDark) Color.Black else Color.White
            TextPrimary2 = if (isDark) Color(0xFF222222) else Color(0xFFEEEEEE)
            TextDim = if (isDark) Color(0xFF444444) else Color(0xFFCCCCCC)
            TextDim2 = if (isDark) Color(0xFF666666) else Color(0xFFAAAAAA)
        } else {
            if (isDark) {
                TextPrimary = if (isCocoa) Color(0xFFFFE4DC) else hsl(effectiveHue, 25f, 94f)
                TextPrimary2 = TextPrimary
                TextDim = if (isCocoa) Color(0xFFD6A598) else hsl(effectiveHue, 20f, 72f)
                TextDim2 = TextDim
            } else {
                TextPrimary = if (isCocoa) Color(0xFF2B1A10) else hsl(effectiveHue, 40f, 12f)
                TextPrimary2 = TextPrimary
                TextDim = if (isCocoa) Color(0xFF7C5A3E) else hsl(effectiveHue, 25f, 35f)
                TextDim2 = TextDim
            }
        }
    }
}

/** Maps a file type string to its Skyline type-tone color. */
fun fileTypeTone(type: String): Color = when {
    type == "folder"                              -> SkylineColors.Dust
    type == "audio"                               -> SkylineColors.Amber
    type in listOf("image", "video")              -> SkylineColors.Sage
    type in listOf("apk", "system")               -> SkylineColors.AmberDim
    else                                          -> SkylineColors.Dust
}

/** Returns a 2–4 char uppercase type-code badge label. */
fun fileTypeCode(type: String): String = when (type) {
    "folder"  -> "DIR"
    "image"   -> "IMG"
    "video"   -> "VID"
    "audio"   -> "AUD"
    "pdf"     -> "PDF"
    "doc","docx" -> "DOC"
    "txt","md"   -> "TXT"
    "json"       -> "JSON"
    "zip","rar","7z" -> "ARC"
    "apk"     -> "APK"
    else      -> "SYS"
}

@Composable
fun SiftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    darkSurfaceStyle: DarkSurfaceStyle = DarkSurfaceStyle.STANDARD,
    dynamicColor: Boolean = true,
    customHue: Float = 262f,
    lightnessOffset: Float = 0f,
    fontStyle: String = "System",
    textDecorations: Set<String> = emptySet(),
    mainTextScale: Float = 1.0f,
    subTextScale: Float = 1.0f,
    invertText: Boolean = false,
    cornerRoundness: Float = 0.5f,
    gridCardScale: Float = 1.0f,
    folderContainerStyle: com.ripple.filemanager.FolderContainerStyle = com.ripple.filemanager.FolderContainerStyle.BLURRED,
    iconShape: com.ripple.filemanager.IconShapeType = com.ripple.filemanager.IconShapeType.COOKIE,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isAmoled = darkTheme && darkSurfaceStyle == DarkSurfaceStyle.AMOLED
    val isDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicScheme = if (isDynamic) {
        try {
            if (darkTheme) androidx.compose.material3.dynamicDarkColorScheme(context)
            else androidx.compose.material3.dynamicLightColorScheme(context)
        } catch (e: Exception) {
            null
        }
    } else null

    val effectiveHue = if (dynamicScheme != null) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(dynamicScheme.primary.toArgb(), hsv)
        hsv[0]
    } else {
        customHue
    }
    val isCocoa = !isDynamic && kotlin.math.abs(customHue - 14f) < 4f

    SkylineColors.updateColors(darkTheme, dynamicColor, customHue, lightnessOffset, invertText, context, isAmoled)
    
    val colorScheme = when {
        darkTheme -> darkColorScheme(
            primary              = SkylineColors.Amber,
            onPrimary            = Color(0xFF111111),
            primaryContainer     = SkylineColors.AmberDim,
            onPrimaryContainer   = SkylineColors.TextPrimary,
            secondary            = SkylineColors.Dust,
            onSecondary          = Color(0xFF111111),
            secondaryContainer   = SkylineColors.ContainerSecondary,
            onSecondaryContainer = SkylineColors.TextPrimary,
            tertiary             = SkylineColors.Sage,
            onTertiary           = Color(0xFF111111),
            tertiaryContainer    = SkylineColors.ContainerTertiary,
            onTertiaryContainer  = SkylineColors.TextPrimary,
            error                = SkylineColors.Rust,
            onError              = SkylineColors.TextPrimary,
            errorContainer       = Color(0xFF5A2015),
            onErrorContainer     = SkylineColors.TextPrimary,
            background           = SkylineColors.Background,
            onBackground         = SkylineColors.TextPrimary,
            surface              = SkylineColors.Surface,
            onSurface            = SkylineColors.TextPrimary,
            surfaceVariant       = SkylineColors.Surface2,
            onSurfaceVariant     = SkylineColors.TextDim,
            surfaceContainer     = SkylineColors.Surface2,
            surfaceContainerHigh = if (isAmoled) Color(0xFF1A1210) else Color(0xFF2F2218),
            outline              = SkylineColors.Border,
            outlineVariant       = Color(0xFF2A1F14),
            inverseSurface       = SkylineColors.TextPrimary,
            inverseOnSurface     = Color(0xFF111111),
            inversePrimary       = SkylineColors.AmberDim,
            scrim                = Color(0xCC000000)
        )

        else -> lightColorScheme(
            primary            = SkylineColors.Amber,
            onPrimary          = Color(0xFFFFFFFF),
            primaryContainer   = SkylineColors.AmberDim,
            onPrimaryContainer = SkylineColors.TextPrimary,
            secondaryContainer = SkylineColors.ContainerSecondary,
            onSecondaryContainer = SkylineColors.TextPrimary,
            tertiaryContainer  = SkylineColors.ContainerTertiary,
            onTertiaryContainer = SkylineColors.TextPrimary,
            background         = SkylineColors.Background,
            surface            = SkylineColors.Surface,
            onSurface          = LightTextPrimary,
            onSurfaceVariant   = LightTextSecondary,
            outline            = SkylineColors.Border,
            outlineVariant     = SkylineColors.Border,
            surfaceVariant     = SkylineColors.Surface2,
            surfaceContainer   = SkylineColors.Surface2,
            surfaceContainerHigh = SkylineColors.Border
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            if (Build.VERSION.SDK_INT < 35) {
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
            }
            if (Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..34) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val customTypography = getSkylineTypography(fontStyle, textDecorations, mainTextScale, subTextScale)

    val expressiveColors = if (darkTheme) {
        if (isAmoled) {
            if (isCocoa) {
                AmoledExpressiveColorScheme.copy(
                    text = if (invertText) Color.Black else ExpressiveTokens.DarkText,
                    muted = if (invertText) Color(0xFF444444) else ExpressiveTokens.DarkMuted
                )
            } else {
                AmoledExpressiveColorScheme.copy(
                    accent = hsl(effectiveHue, 82f, (74f + lightnessOffset).coerceIn(45f, 90f)),
                    ink = hsl(effectiveHue, 40f, 15f),
                    sand = hsl(effectiveHue + 25f, 70f, 75f),
                    text = if (invertText) Color.Black else hsl(effectiveHue, 25f, 94f),
                    muted = if (invertText) Color(0xFF444444) else hsl(effectiveHue, 20f, 72f),
                    line = hsl(effectiveHue, 25f, 85f),
                    lineAlpha = 0.10f,
                    shadow = Color(0x99000000),
                    glow = hsl(effectiveHue, 25f, 35f).let {
                        it.copy(alpha = it.alpha * 0.50f)
                    }
                )
            }
        } else if (isCocoa) {
            DarkExpressiveColorScheme.copy(
                text = if (invertText) Color.Black else ExpressiveTokens.DarkText,
                muted = if (invertText) Color(0xFF444444) else ExpressiveTokens.DarkMuted
            )
        } else {
            ExpressiveColorScheme(
                bg = hsl(effectiveHue, 18f, (8f + lightnessOffset).coerceIn(4f, 20f)),
                container = hsl(effectiveHue, 24f, (16f + lightnessOffset).coerceIn(8f, 35f)),
                card = hsl(effectiveHue, 22f, (22f + lightnessOffset).coerceIn(12f, 45f)),
                insetCard = hsl(effectiveHue, 26f, (11f + lightnessOffset).coerceIn(5f, 25f)),
                accent = hsl(effectiveHue, 82f, (74f + lightnessOffset).coerceIn(45f, 90f)),
                ink = hsl(effectiveHue, 40f, 15f),
                sand = hsl(effectiveHue + 25f, 70f, 75f),
                text = if (invertText) Color.Black else hsl(effectiveHue, 25f, 94f),
                muted = if (invertText) Color(0xFF444444) else hsl(effectiveHue, 20f, 72f),
                line = hsl(effectiveHue, 25f, 85f),
                lineAlpha = 0.14f,
                shadow = Color(0x47000000),
                glow = hsl(effectiveHue, 25f, 35f)
            )
        }
    } else {
        if (isCocoa) {
            LightExpressiveColorScheme.copy(
                text = if (invertText) Color.White else ExpressiveTokens.LightText,
                muted = if (invertText) Color(0xFFCCCCCC) else ExpressiveTokens.LightMuted
            )
        } else {
            ExpressiveColorScheme(
                bg = hsl(effectiveHue, 25f, (97f + lightnessOffset).coerceIn(90f, 99f)),
                container = hsl(effectiveHue, 32f, (89f + lightnessOffset).coerceIn(78f, 95f)),
                card = hsl(effectiveHue, 30f, (81f + lightnessOffset).coerceIn(68f, 88f)),
                insetCard = hsl(effectiveHue, 32f, (71f + lightnessOffset).coerceIn(58f, 80f)),
                accent = hsl(effectiveHue, 72f, (48f + lightnessOffset).coerceIn(30f, 70f)),
                ink = Color(0xFFFFF8F2),
                sand = hsl(effectiveHue + 25f, 65f, 35f),
                text = if (invertText) Color.White else hsl(effectiveHue, 40f, 12f),
                muted = if (invertText) Color(0xFFCCCCCC) else hsl(effectiveHue, 25f, 35f),
                line = hsl(effectiveHue, 25f, 25f),
                lineAlpha = 0.09f,
                shadow = hsl(effectiveHue, 35f, 25f).copy(alpha = 0.22f),
                glow = hsl(effectiveHue, 45f, (80f + lightnessOffset).coerceIn(60f, 85f)).copy(alpha = 0.4f)
            )
        }
    }

    val currentAppFont = getFontFamilyForStyle(fontStyle)

    CompositionLocalProvider(
        LocalExpressiveColors provides expressiveColors,
        com.ripple.filemanager.ui.expressive.LocalCornerRoundness provides cornerRoundness,
        com.ripple.filemanager.ui.expressive.LocalGridCardScale provides gridCardScale,
        com.ripple.filemanager.ui.expressive.LocalFolderContainerStyle provides folderContainerStyle,
        com.ripple.filemanager.ui.expressive.LocalIconShapeType provides iconShape,
        LocalAppFont provides currentAppFont
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = customTypography,
            content = content
        )
    }
}
