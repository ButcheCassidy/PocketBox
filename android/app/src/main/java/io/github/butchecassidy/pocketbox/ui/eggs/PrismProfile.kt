// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

/** How the prism is drawn: frame rate, particle share, render scale, and whether it moves at all. */
data class PrismProfile(
    val targetFps: Int,
    val particleFraction: Float,
    val renderScale: Float,
    val animate: Boolean,
)

private const val NORMAL_FPS = 120
private const val LOW_POWER_FPS = 60
private const val LOW_POWER_FRACTION = 0.5f

/**
 * The prism profile for the current power and motion settings. Low Power halves the frame rate,
 * the particles and the render size. Reduce motion keeps the profile but draws one static frame.
 */
fun prismProfileFor(powerSave: Boolean, reduceMotion: Boolean): PrismProfile {
    val base = if (powerSave) {
        PrismProfile(LOW_POWER_FPS, LOW_POWER_FRACTION, LOW_POWER_FRACTION, animate = true)
    } else {
        PrismProfile(NORMAL_FPS, 1f, 1f, animate = true)
    }
    return if (reduceMotion) base.copy(animate = false) else base
}
