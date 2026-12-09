// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Strict 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.butchecassidy.pocketbox.R
import kotlin.math.PI
import kotlin.math.sin

/**
 * The point on the Hotel California wave at [progress] (0f..1f of [width]). The wave is
 * `amplitude * sin(2 * PI * x / wavelength)` around y = 0, so |y| never exceeds [amplitude].
 */
fun hotelPathPoint(progress: Float, width: Float, amplitude: Float, wavelength: Float): Offset {
    val x = progress.coerceIn(0f, 1f) * width
    val y = amplitude * sin(2.0 * PI * x / wavelength).toFloat()
    return Offset(x, y)
}

/**
 * Hotel California seek bar: a static wave, the played part solid and the rest hollow (two thin
 * outlines with a dotted centre stripe), the dot riding the wave, and the hotel at the end.
 */
@Composable
fun HotelTrack(progress: Float, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val strokeWidth = WavyProgressIndicatorDefaults.linearIndicatorStroke.width
    val wavelength = strokeWidth * WAVELENGTH_STROKES
    val containerPx = strokeWidth * CONTAINER_STROKES
    val height = with(density) { containerPx.toDp() }
    val amplitude = (containerPx - strokeWidth) / 2f
    val thin = strokeWidth / HOLLOW_LINE_DIVISOR
    Box(modifier.height(height), contentAlignment = Alignment.CenterEnd) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val cy = size.height / 2f
            val playedX = progress.coerceIn(0f, 1f) * w
            val centre = wavePath(w, cy, amplitude, wavelength)
            val upper = wavePath(w, cy - strokeWidth, amplitude, wavelength)
            val lower = wavePath(w, cy + strokeWidth, amplitude, wavelength)
            clipRectPart(0f, playedX, size.height) {
                drawPath(centre, colors.primary, style = Stroke(strokeWidth, cap = StrokeCap.Round))
            }
            clipRectPart(playedX, w, size.height) {
                drawPath(upper, colors.onSurfaceVariant, style = Stroke(thin))
                drawPath(lower, colors.onSurfaceVariant, style = Stroke(thin))
                val dash = PathEffect.dashPathEffect(floatArrayOf(thin * 3f, thin * 3f))
                drawPath(centre, colors.onSurfaceVariant, style = Stroke(thin, pathEffect = dash))
            }
            val dot = hotelPathPoint(progress, w, amplitude, wavelength)
            drawCircle(colors.primary, radius = strokeWidth, center = Offset(dot.x, cy + dot.y))
        }
        Image(
            painter = painterResource(R.drawable.ic_egg_hotel),
            contentDescription = null,
            modifier = Modifier.size(HOTEL_SIZE),
        )
    }
}

/** A sampled sine wave from x = 0 to [width] around [centreY]. */
private fun wavePath(width: Float, centreY: Float, amplitude: Float, wavelength: Float): Path {
    val path = Path()
    var x = 0f
    path.moveTo(0f, centreY)
    while (x < width) {
        x = minOf(x + WAVE_STEP_PX, width)
        path.lineTo(x, centreY + amplitude * sin(2.0 * PI * x / wavelength).toFloat())
    }
    return path
}

/** Clips the drawing to the horizontal band [from]..[to], full height. */
private inline fun DrawScope.clipRectPart(
    from: Float,
    to: Float,
    height: Float,
    crossinline block: DrawScope.() -> Unit,
) {
    if (to <= from) return
    clipRect(left = from, top = 0f, right = to, bottom = height) { block() }
}

/**
 * Track geometry in indicator strokes. Material 3 1.5.0 does not expose its container height or wavelength to
 * Kotlin here (unresolved), so the box and wave are sized from the indicator stroke it does expose.
 */
private const val CONTAINER_STROKES = 3f
private const val WAVELENGTH_STROKES = 6f
private const val HOLLOW_LINE_DIVISOR = 4f
private const val WAVE_STEP_PX = 2f
private val HOTEL_SIZE = 24.dp
