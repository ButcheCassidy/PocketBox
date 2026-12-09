// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.Spacer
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
import kotlin.math.sqrt
import kotlin.math.floor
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
private const val HALO_STROKES = 3f
private const val CORE_STROKES = 0.6f
private const val WISP_RISE_STROKES = 4f
private val EMBER_CORE = Color(0xFFFF7A1A)
private val EMBER_HALO = Color(0xFFE53A00)
private val SMOKE_GREY = Color(0xFF9E9E9E)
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
            // Tinted with the theme's text colour, so the walker shows on dark and light surfaces.
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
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

/**
 * The Pink Floyd thumb: a small equilateral triangle that turns at [rotationDeg] (read while drawing, so turning
 * never recomposes) and takes its colour from [progress].
 */
@Composable
fun TriangleThumb(progress: Float, rotationDeg: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier.size(THUMB_HEIGHT), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier.size(TRIANGLE_SIZE)
                .graphicsLayer { rotationZ = rotationDeg() }
                .drawWithCache {
                    val side = size.width
                    val path = Path().apply {
                        moveTo(side / 2f, 0f)
                        lineTo(side, side * SQRT_3 / 2f)
                        lineTo(0f, side * SQRT_3 / 2f)
                        close()
                    }
                    onDrawBehind { drawPath(path, spectrumColorAt(progress)) }
                },
        )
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

/** Length of one ember breath, in ms. */
internal const val EMBER_CYCLE_MS = 6_000L

/** The ember's glow at rest, between breaths. */
internal const val EMBER_IDLE = 0.25f

/** Wisps per cycle at full particle share; Low Power scales this down. */
internal const val SMOKE_PARTICLES_FULL = 14

/** Wisps drawn when the motion is reduced: one static frame. */
internal const val SMOKE_STATIC_WISPS = 3

/** How long a wisp lives, in ms. */
private const val SMOKE_LIFETIME_MS = 3_000L

/** A new wisp is released every this many ms while exhaling. */
private const val SMOKE_PUFF_INTERVAL_MS = 200L

/** The glow for a static frame with motion reduced. */
private const val EMBER_STATIC_GLOW = 0.6f

/** Exhale starts at this fraction of the cycle; most smoke is released here. */
private const val EXHALE_START = 0.5f

/** The breath: inhale rises over the first 40 %, holds to 50 %, exhale falls back to idle by the cycle end. */
fun emberGlow(timeMs: Long): Float {
    val phase = (timeMs % EMBER_CYCLE_MS).toFloat() / EMBER_CYCLE_MS
    return when {
        phase < 0.4f -> EMBER_IDLE + (1f - EMBER_IDLE) * (phase / 0.4f)
        phase < EXHALE_START -> 1f
        else -> 1f - (1f - EMBER_IDLE) * ((phase - EXHALE_START) / (1f - EXHALE_START))
    }
}

/** How many wisps to draw for [profile]: a share of [SMOKE_PARTICLES_FULL] (at least 1), or [SMOKE_STATIC_WISPS] when not animating. */
fun smokeParticleCount(profile: PrismProfile): Int =
    if (profile.animate) maxOf(1, Math.round(SMOKE_PARTICLES_FULL * profile.particleFraction)) else SMOKE_STATIC_WISPS

/**
 * Bob Marley seek bar: the wave straightens with [amplitude] (0f..1f, animated by the caller), and the far end of the
 * bar is a lit ember that breathes. Grey wisps rise from it, drawn outside the bar so layout does not change.
 * The wisps and ember follow [profile]: Low Power halves them and reduce motion draws one static frame.
 */
@Composable
fun SmokeTrack(progress: Float, isPlaying: Boolean, profile: PrismProfile, amplitude: Float, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val strokeWidth = WavyProgressIndicatorDefaults.linearIndicatorStroke.width
    val height = with(density) { (strokeWidth * CONTAINER_STROKES).toDp() }
    val waveAmplitude = (strokeWidth * CONTAINER_STROKES - strokeWidth) / 2f * amplitude
    val wavelength = strokeWidth * WAVELENGTH_STROKES
    val count = smokeParticleCount(profile)
    val clock = remember { mutableLongStateOf(0L) }
    // Time only moves while playing, and for SMOKE_LIFETIME_MS after a pause so the wisps in flight finish.
    val stoppedAt = remember { mutableLongStateOf(Long.MAX_VALUE) }
    val frameInterval = frameIntervalMs(profile.targetFps)
    LaunchedEffect(isPlaying, profile.animate, frameInterval) {
        if (!profile.animate) return@LaunchedEffect
        if (isPlaying) {
            stoppedAt.longValue = Long.MAX_VALUE
            advanceClock(clock, Long.MAX_VALUE, frameInterval)
        } else {
            stoppedAt.longValue = clock.longValue
            advanceClock(clock, clock.longValue + SMOKE_LIFETIME_MS, frameInterval)
        }
    }
    Box(Modifier.height(height).graphicsLayer { clip = false }) {
        // The wave is built once per size and amplitude; each smoke frame only redraws it.
        Spacer(Modifier.fillMaxSize().drawWithCache {
            val wave = wavePath(size.width, size.height / 2f, waveAmplitude, wavelength)
            onDrawBehind {
            val w = size.width
            val cy = size.height / 2f
            val playedX = progress.coerceIn(0f, 1f) * w
            clipRectPart(0f, playedX, size.height) {
                drawPath(wave, colors.primary, style = Stroke(strokeWidth, cap = StrokeCap.Round))
            }
            clipRectPart(playedX, w, size.height) {
                drawPath(wave, colors.secondaryContainer, style = Stroke(strokeWidth, cap = StrokeCap.Round))
            }
            // The clock is read only while drawing, so each frame redraws without recomposing.
            val glow = if (!profile.animate) EMBER_STATIC_GLOW else if (isPlaying) emberGlow(clock.longValue) else EMBER_IDLE
            // The ember is the far end of the bar (the dot keeps the playback position), so the thumb never hides it.
            drawWisps(
                originX = w,
                originY = cy - strokeWidth,
                strokeWidth = strokeWidth,
                count = count,
                now = clock.longValue,
                lastPuffMs = stoppedAt.longValue,
                animate = profile.animate,
            )
            drawEmber(w, cy, strokeWidth, glow)
            }
        })
    }
}

/** The lit end of the cigarette: a warm core with a soft halo at most 3 track strokes wide. */
private fun DrawScope.drawEmber(x: Float, y: Float, strokeWidth: Float, glow: Float) {
    val halo = strokeWidth * HALO_STROKES
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(EMBER_CORE.copy(alpha = 0.6f), EMBER_HALO.copy(alpha = 0f)),
            center = Offset(x, y),
            radius = halo,
        ),
        radius = halo,
        center = Offset(x, y),
        alpha = glow,
    )
    drawCircle(EMBER_CORE, radius = strokeWidth * CORE_STROKES, center = Offset(x, y), alpha = glow)
}

/**
 * Draws the wisps. Animated: a puff is released every [SMOKE_PUFF_INTERVAL_MS] while exhaling, up to [lastPuffMs].
 * Static: [SMOKE_STATIC_WISPS] wisps at fixed ages.
 */
private fun DrawScope.drawWisps(
    originX: Float,
    originY: Float,
    strokeWidth: Float,
    count: Int,
    now: Long,
    lastPuffMs: Long,
    animate: Boolean,
) {
    if (!animate) {
        for (i in 0 until count) {
            val age = (i + 1) * SMOKE_LIFETIME_MS / (SMOKE_STATIC_WISPS + 1)
            drawWisp(originX, originY, strokeWidth, age / SMOKE_LIFETIME_MS.toFloat(), i)
        }
        return
    }
    var drawn = 0
    var puff = minOf(now, lastPuffMs) / SMOKE_PUFF_INTERVAL_MS
    while (puff >= 0 && drawn < count) {
        val born = puff * SMOKE_PUFF_INTERVAL_MS
        val age = now - born
        if (age >= SMOKE_LIFETIME_MS) break
        val cyclePhase = (born % EMBER_CYCLE_MS).toFloat() / EMBER_CYCLE_MS
        if (cyclePhase >= EXHALE_START) {
            drawWisp(originX, originY, strokeWidth, age / SMOKE_LIFETIME_MS.toFloat(), puff.toInt())
            drawn++
        }
        puff--
    }
}

/** One wisp at life fraction [t] (0f..1f): it rises out of the bar, sways, grows and fades. */
private fun DrawScope.drawWisp(originX: Float, originY: Float, strokeWidth: Float, t: Float, seed: Int) {
    val rise = t * strokeWidth * WISP_RISE_STROKES
    val sway = kotlin.math.sin(2.0 * Math.PI * (t * 1.5 + seed * 0.37)).toFloat() * strokeWidth * t * 2f
    val radius = strokeWidth * (0.6f + 1.4f * t)
    drawCircle(
        color = SMOKE_GREY,
        radius = radius,
        center = Offset(originX + sway, originY - rise),
        alpha = 0.35f * (1f - t),
    )
}

/** One turn of the Pink Floyd triangle, in ms. */
private const val TRIANGLE_TURN_MS = 4_000L

/** The triangle's rotation in degrees for [timeMs]: one turn every [TRIANGLE_TURN_MS]. */
internal fun triangleRotationDeg(timeMs: Long): Float = (timeMs % TRIANGLE_TURN_MS).toFloat() / TRIANGLE_TURN_MS * 360f
