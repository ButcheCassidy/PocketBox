// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

/**
 * AGSL prism: a slow river of spectral curtains on black. Uniforms: [resolution] in pixels, [time] in
 * seconds, [particleFraction] for how many of the six layers are drawn. Output is premultiplied and
 * peaks at 30% alpha, so the overlay's own alpha scales it further. Kept under 60 lines.
 */
private const val PRISM_SHADER_SRC = """
uniform float2 resolution;
uniform float time;
uniform float particleFraction;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / resolution;
    float3 col = float3(0.0);
    float weight = 0.0;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float on = 1.0 - step(particleFraction, fi / 6.0); // layer i is on when i/6 < fraction
        float speed = 0.04 + 0.015 * fi;
        // Each curtain drifts across the screen and bends with height, like a river.
        float x = uv.x * 0.8 - time * speed + fi * 0.17 + 0.12 * sin(uv.y * 5.0 + time * 0.3 + fi);
        float band = fract(x);
        float shape = smoothstep(0.0, 0.2, band) * (1.0 - smoothstep(0.2, 0.45, band));
        float sheen = 0.5 + 0.5 * sin(uv.y * 9.0 - time * 0.6 + fi * 1.3);
        float3 hue = 0.5 + 0.5 * cos(6.2831853 * (fi / 6.0 + uv.y * 0.4 + float3(0.0, 0.33, 0.67)));
        float w = shape * sheen * on;
        col += hue * w;
        weight += w;
    }
    float3 colour = clamp(col / max(weight, 0.001), 0.0, 1.0);
    float a = 0.30 * clamp(weight, 0.0, 1.0);
    return half4(half3(colour * a), half(a));
}
"""

/**
 * The prism drawn over the screen at [alpha] (0f..1f); draws nothing at 0f. When [PrismProfile.animate]
 * is on it advances with frame callbacks, throttled to [PrismProfile.targetFps], and requests that
 * refresh rate from the window. Otherwise it draws one static frame at time 0.
 *
 * Render scale: the shader draws into a canvas of [PrismProfile.renderScale] times the window size, held
 * in an offscreen layer and scaled back up. Fewer pixels are shaded, so the work drops with the scale.
 */
@Composable
fun PrismOverlay(profile: PrismProfile, alpha: Float, modifier: Modifier = Modifier, playing: Boolean = true) {
    if (alpha <= 0f || Build.VERSION.SDK_INT < 33) return
    val moving = profile.animate && playing
    if (moving) RequestFrameRate(profile.targetFps)
    val shader = remember { RuntimeShader(PRISM_SHADER_SRC) }
    val brush = remember(shader) { ShaderBrush(shader) }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(profile.animate, profile.targetFps, playing) {
        if (!profile.animate) {
            time = 0f
            return@LaunchedEffect
        }
        // Paused: hold the current frame.
        if (!playing) return@LaunchedEffect
        // 90 % of a frame, so vsync jitter does not skip frames at the target rate.
        val frameNs = 1_000_000_000L / profile.targetFps * 9 / 10
        var start = 0L
        var lastDrawn = Long.MIN_VALUE
        while (true) {
            withFrameNanos { now ->
                // Continue from the current time, so a power-mode change does not jump the curtains.
                if (lastDrawn == Long.MIN_VALUE) start = now - (time * 1_000_000_000L).toLong()
                if (lastDrawn == Long.MIN_VALUE || now - lastDrawn >= frameNs) {
                    lastDrawn = now
                    time = (now - start) / 1_000_000_000f
                }
            }
        }
    }
    val scale = profile.renderScale.coerceIn(0.1f, 1f)
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val width: Dp = maxWidth * scale
        val height: Dp = maxHeight * scale
        Canvas(
            Modifier
                .requiredSize(width, height)
                .graphicsLayer {
                    // Scale the small offscreen layer back up to the window; the layer alpha is the overlay alpha.
                    scaleX = 1f / scale
                    scaleY = 1f / scale
                    transformOrigin = TransformOrigin(0f, 0f)
                    compositingStrategy = CompositingStrategy.Offscreen
                    this.alpha = alpha
                },
        ) {
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("time", time)
            shader.setFloatUniform("particleFraction", profile.particleFraction)
            drawRect(brush)
        }
    }
}
