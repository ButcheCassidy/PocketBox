// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Strict 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import io.github.butchecassidy.pocketbox.ui.theme.LocalSpacing
import io.github.butchecassidy.pocketbox.ui.theme.Spacing
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.floor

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
private val THUMB_HEIGHT = 44.dp
private val THUMB_ICON_SIZE = 24.dp
private val TRIANGLE_SIZE = 24.dp
private val SQRT_3 = sqrt(3f)

/** Zebra stripes that fit in the played part: floor(played / pitch), or 0 for an empty or invalid span. */
fun zebraStripeCount(playedWidthPx: Float, pitchPx: Float): Int {
    if (playedWidthPx <= 0f || pitchPx <= 0f) return 0
    return floor(playedWidthPx / pitchPx).toInt()
}

/**
 * Abbey Road seek bar: the played part is filled with zebra-crossing stripes, the rest is the normal track
 * colour. Stripe pitch is the spacing token [Spacing.half]. The walker is the thumb (see [WalkerThumb]).
 */
@Composable
fun ZebraTrack(progress: Float, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val pitch = with(density) { LocalSpacing.current.half.toPx() }
    val strokeWidth = WavyProgressIndicatorDefaults.linearIndicatorStroke.width
    val height = with(density) { (strokeWidth * CONTAINER_STROKES).toDp() }
    Box(modifier.height(height)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val cy = size.height / 2f
            val playedX = progress.coerceIn(0f, 1f) * w
            val count = zebraStripeCount(playedX, pitch)
            for (i in 0 until count) {
                drawRect(
                    color = colors.primary,
                    topLeft = Offset(i * pitch, 0f),
                    size = Size(pitch / 2f, size.height),
                )
            }
            drawLine(
                color = colors.secondaryContainer,
                start = Offset(playedX, cy),
                end = Offset(w, cy),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** The walking figure as the Abbey Road thumb, in the Material slider handle's 44 dp height. */
@Composable
fun WalkerThumb(modifier: Modifier = Modifier) {
    Box(modifier.size(THUMB_HEIGHT), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.ic_egg_walker),
            contentDescription = null,
            modifier = Modifier.size(THUMB_ICON_SIZE),
        )
    }
}

/** The Guns N' Roses thumb: a rose in the handle's 44 dp height. The track is the standard slider track. */
@Composable
fun RoseThumb(modifier: Modifier = Modifier) {
    Box(modifier.size(THUMB_HEIGHT), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.ic_egg_rose),
            contentDescription = null,
            modifier = Modifier.size(THUMB_ICON_SIZE),
        )
    }
}

/** The spectrum stops the Pink Floyd bar and triangle use, red to violet. */
private val SPECTRUM = listOf(
    Color(0xFFFF4D4D),
    Color(0xFFFF9A3D),
    Color(0xFFFFE14D),
    Color(0xFF4DD17A),
    Color(0xFF4DB8FF),
    Color(0xFF8A6BFF),
)

/** The spectrum colours, in order from red to violet. Stable across calls. */
fun spectrumStops(): List<Color> = SPECTRUM

/** The spectrum colour at [progress] (0f..1f), blending between neighbouring stops. */
fun spectrumColorAt(progress: Float): Color {
    val scaled = progress.coerceIn(0f, 1f) * (SPECTRUM.size - 1)
    val index = floor(scaled).toInt().coerceAtMost(SPECTRUM.size - 2)
    return lerp(SPECTRUM[index], SPECTRUM[index + 1], scaled - index)
}

/**
 * Pink Floyd seek bar: the wave straightens as [amplitude] (0f..1f, animated by the caller) falls to 0f,
 * the played part fills with the spectrum, and the rest is the normal track colour.
 */
@Composable
fun PrismTrack(progress: Float, amplitude: Float, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val strokeWidth = WavyProgressIndicatorDefaults.linearIndicatorStroke.width
    val height = with(density) { (strokeWidth * CONTAINER_STROKES).toDp() }
    val waveAmplitude = (strokeWidth * CONTAINER_STROKES - strokeWidth) / 2f * amplitude
    val wavelength = strokeWidth * WAVELENGTH_STROKES
    Box(modifier.height(height)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val cy = size.height / 2f
            val playedX = progress.coerceIn(0f, 1f) * w
            clipRectPart(0f, playedX, size.height) {
                drawPath(
                    wavePath(w, cy, waveAmplitude, wavelength),
                    Brush.horizontalGradient(SPECTRUM, startX = 0f, endX = w),
                    style = Stroke(strokeWidth, cap = StrokeCap.Round),
                )
            }
            clipRectPart(playedX, w, size.height) {
                drawPath(
                    wavePath(w, cy, waveAmplitude, wavelength),
                    colors.secondaryContainer,
                    style = Stroke(strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
    }
}

/** The Pink Floyd thumb: a small equilateral triangle that turns at [rotationDeg] and takes its colour from [progress]. */
@Composable
fun TriangleThumb(progress: Float, rotationDeg: Float, modifier: Modifier = Modifier) {
    Box(modifier.size(THUMB_HEIGHT), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(TRIANGLE_SIZE).graphicsLayer { rotationZ = rotationDeg }) {
            val side = size.width
            val path = Path().apply {
                moveTo(side / 2f, 0f)
                lineTo(side, side * SQRT_3 / 2f)
                lineTo(0f, side * SQRT_3 / 2f)
                close()
            }
            drawPath(path, spectrumColorAt(progress))
        }
    }
}

/** The frame time, in ms, that a clock with [minIntervalMs] between updates can show. Low Power caps the rate. */
internal fun frameIntervalMs(targetFps: Int): Long = (1_000L / targetFps) - 1L

/**
 * Advances [clock] from its current value once per frame until it reaches [untilMs]. Frames closer together than
 * [minIntervalMs] skip an update, which caps the rate for Low Power.
 */
internal suspend fun advanceClock(clock: MutableLongState, untilMs: Long, minIntervalMs: Long) {
    val start = clock.longValue
    var origin = -1L
    var lastMs = Long.MIN_VALUE
    while (clock.longValue < untilMs) {
        withFrameNanos { nanos ->
            val ms = nanos / 1_000_000L
            if (origin < 0L) origin = ms
            val now = start + (ms - origin)
            if (lastMs == Long.MIN_VALUE || now - lastMs >= minIntervalMs) {
                clock.longValue = now
                lastMs = now
            }
        }
    }
}

/** A clock in ms that runs only while [running] is true, and keeps its value when it stops. */
@Composable
internal fun rememberEggClock(running: Boolean, minIntervalMs: Long): MutableLongState {
    val clock = remember { mutableLongStateOf(0L) }
    LaunchedEffect(running, minIntervalMs) {
        if (running) advanceClock(clock, Long.MAX_VALUE, minIntervalMs)
    }
    return clock
}

/** One turn of the Pink Floyd triangle, in ms. */
private const val TRIANGLE_TURN_MS = 4_000L

/** The triangle's rotation in degrees for [timeMs]: one turn every [TRIANGLE_TURN_MS]. */
internal fun triangleRotationDeg(timeMs: Long): Float = (timeMs % TRIANGLE_TURN_MS).toFloat() / TRIANGLE_TURN_MS * 360f
