// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import io.github.butchecassidy.pocketbox.domain.model.ArtShape
import io.github.butchecassidy.pocketbox.domain.model.ColorSource
import io.github.butchecassidy.pocketbox.domain.model.LyricAnimation
import io.github.butchecassidy.pocketbox.domain.model.ThemeMode
import io.github.butchecassidy.pocketbox.domain.model.UserSettings
import io.github.butchecassidy.pocketbox.ui.theme.color.SchemeFactory
import io.github.butchecassidy.pocketbox.ui.theme.color.ThemeSeed

/** The album-art outline the user picked, as a Compose shape. */
val LocalArtShape = staticCompositionLocalOf<Shape> { RoundedCornerShape(ART_FALLBACK_CORNER_PERCENT) }

private const val ART_FALLBACK_CORNER_PERCENT = 12

/**
 * Inputs to the theme. [artSeed] is the current album's colour, when the colour source is album art (null: no usable cover).
 * [blackFade] (0f..1f) fades the app's surfaces to black for the Pink Floyd egg; 0f is the chosen colour.
 */
data class ThemeConfig(
    val mode: ThemeMode,
    val amoled: Boolean,
    val source: ColorSource,
    val customSeed: Int,
    val artSeed: Int?,
    val artShape: ArtShape,
    val haptics: Boolean,
    val lyricAnimation: LyricAnimation,
    val blackFade: Float = 0f,
) {
    companion object {
        fun from(settings: UserSettings, artSeed: Int?) = ThemeConfig(
            mode = settings.themeMode,
            amoled = settings.amoledBlack,
            source = settings.colorSource,
            customSeed = settings.customSeedColor,
            artSeed = artSeed,
            artShape = settings.artShape,
            haptics = settings.hapticsEnabled,
            lyricAnimation = settings.lyricAnimation,
        )
    }
}

/**
 * Pocket Box's single theme: Material 3 Expressive with spring motion, colours from Material You,
 * album art or a custom colour, light/dark/AMOLED. Every screen, dialog and sheet sits inside it.
 */
@Composable
fun PocketBoxTheme(config: ThemeConfig, content: @Composable () -> Unit) {
    val dark = when (config.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = rememberColorScheme(config, dark)
    val reduceMotion = rememberReduceMotion()
    val artShape = artShapeFor(config.artShape)
    CompositionLocalProvider(
        LocalSpacing provides Spacing(),
        LocalSizes provides Sizes(),
        LocalReduceMotion provides reduceMotion,
        LocalArtShape provides artShape,
        LocalHapticsEnabled provides config.haptics,
        LocalLyricAnimation provides config.lyricAnimation,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = if (reduceMotion) MotionScheme.standard() else MotionScheme.expressive(),
            content = content,
        )
    }
}

@Composable
fun rememberColorScheme(config: ThemeConfig, dark: Boolean): ColorScheme {
    val context = LocalContext.current
    val base = remember(config.source, config.customSeed, config.artSeed, dark, config.amoled) {
        colorSchemeFor(context, config.source, config.customSeed, config.artSeed, dark, config.amoled)
    }
    if (config.blackFade <= 0f) return base
    // The Pink Floyd look: the same colours as a dark AMOLED theme. Built once; each fade frame only blends.
    val black = remember(config.source, config.customSeed, config.artSeed) {
        colorSchemeFor(context, config.source, config.customSeed, config.artSeed, dark = true, amoled = true)
    }
    return remember(base, black, config.blackFade) { base.blendTowards(black, config.blackFade) }
}

/**
 * The colour scheme for one set of choices; shared by the app and the home-screen widget. [blackFade]
 * (0f..1f) is the Pink Floyd fade; the widget leaves it at 0f.
 */
fun colorSchemeFor(
    context: Context,
    source: ColorSource,
    customSeed: Int,
    artSeed: Int?,
    dark: Boolean,
    amoled: Boolean,
    blackFade: Float = 0f,
): ColorScheme {
    val scheme = when (val seed = ThemeSeed.resolve(source, customSeed, artSeed)) {
        ThemeSeed.Dynamic -> if (dark) {
            dynamicDarkColorScheme(context).let { if (amoled) SchemeFactory.amoled(it) else it }
        } else {
            dynamicLightColorScheme(context)
        }
        ThemeSeed.Neutral -> if (dark) SchemeFactory.neutralDark(amoled) else SchemeFactory.neutralLight()
        is ThemeSeed.Seed -> if (dark) SchemeFactory.dark(seed.argb, amoled) else SchemeFactory.light(seed.argb)
    }
    if (blackFade <= 0f) return scheme
    return scheme.blendTowards(colorSchemeFor(context, source, customSeed, artSeed, dark = true, amoled = true), blackFade)
}

/**
 * Blends every colour role towards [target] by [fade] (0f keeps this scheme, 1f is [target]). The Pink Floyd
 * fade blends to the dark AMOLED scheme, so text roles turn light as surfaces turn black, in light mode too.
 */
internal fun ColorScheme.blendTowards(target: ColorScheme, fade: Float): ColorScheme {
    if (fade <= 0f) return this
    val t = fade.coerceAtMost(1f)
    return copy(
        primary = lerp(primary, target.primary, t),
        onPrimary = lerp(onPrimary, target.onPrimary, t),
        primaryContainer = lerp(primaryContainer, target.primaryContainer, t),
        onPrimaryContainer = lerp(onPrimaryContainer, target.onPrimaryContainer, t),
        inversePrimary = lerp(inversePrimary, target.inversePrimary, t),
        secondary = lerp(secondary, target.secondary, t),
        onSecondary = lerp(onSecondary, target.onSecondary, t),
        secondaryContainer = lerp(secondaryContainer, target.secondaryContainer, t),
        onSecondaryContainer = lerp(onSecondaryContainer, target.onSecondaryContainer, t),
        tertiary = lerp(tertiary, target.tertiary, t),
        onTertiary = lerp(onTertiary, target.onTertiary, t),
        tertiaryContainer = lerp(tertiaryContainer, target.tertiaryContainer, t),
        onTertiaryContainer = lerp(onTertiaryContainer, target.onTertiaryContainer, t),
        background = lerp(background, target.background, t),
        onBackground = lerp(onBackground, target.onBackground, t),
        surface = lerp(surface, target.surface, t),
        onSurface = lerp(onSurface, target.onSurface, t),
        surfaceVariant = lerp(surfaceVariant, target.surfaceVariant, t),
        onSurfaceVariant = lerp(onSurfaceVariant, target.onSurfaceVariant, t),
        surfaceTint = lerp(surfaceTint, target.surfaceTint, t),
        inverseSurface = lerp(inverseSurface, target.inverseSurface, t),
        inverseOnSurface = lerp(inverseOnSurface, target.inverseOnSurface, t),
        error = lerp(error, target.error, t),
        onError = lerp(onError, target.onError, t),
        errorContainer = lerp(errorContainer, target.errorContainer, t),
        onErrorContainer = lerp(onErrorContainer, target.onErrorContainer, t),
        outline = lerp(outline, target.outline, t),
        outlineVariant = lerp(outlineVariant, target.outlineVariant, t),
        scrim = lerp(scrim, target.scrim, t),
        surfaceBright = lerp(surfaceBright, target.surfaceBright, t),
        surfaceDim = lerp(surfaceDim, target.surfaceDim, t),
        surfaceContainer = lerp(surfaceContainer, target.surfaceContainer, t),
        surfaceContainerHigh = lerp(surfaceContainerHigh, target.surfaceContainerHigh, t),
        surfaceContainerHighest = lerp(surfaceContainerHighest, target.surfaceContainerHighest, t),
        surfaceContainerLow = lerp(surfaceContainerLow, target.surfaceContainerLow, t),
        surfaceContainerLowest = lerp(surfaceContainerLowest, target.surfaceContainerLowest, t),
    )
}

@Composable
private fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Maps the stored choice to an official MaterialShapes outline (remembered by toShape()). */
@Composable
fun artShapeFor(shape: ArtShape): Shape = when (shape) {
    ArtShape.ROUNDED_SQUARE -> MaterialShapes.Square
    ArtShape.CIRCLE -> MaterialShapes.Circle
    ArtShape.COOKIE -> MaterialShapes.Cookie9Sided
    ArtShape.CLOVER -> MaterialShapes.Clover4Leaf
    ArtShape.SUNNY -> MaterialShapes.Sunny
    ArtShape.ARCH -> MaterialShapes.Arch
    ArtShape.SLANTED -> MaterialShapes.Slanted
    ArtShape.PILL -> MaterialShapes.Pill
}.toShape()

/**
 * Picks a seed colour from album art, on the device, with AndroidX Palette. Returns null for covers
 * with no real colour (blank, transparent, black, white or grey), so the theme falls back to neutral
 * greys instead of inventing a hue from empty pixels.
 */
object ArtColors {
    fun seedFrom(bitmap: Bitmap): Int? {
        if (bitmap.width <= 0 || bitmap.height <= 0) return null
        val palette = Palette.from(bitmap).maximumColorCount(MAX_COLORS).generate()
        return listOfNotNull(palette.vibrantSwatch, palette.dominantSwatch, palette.mutedSwatch)
            .map { it.rgb }
            .firstOrNull(ThemeSeed::isColourful)
    }

    private const val MAX_COLORS = 16
}
