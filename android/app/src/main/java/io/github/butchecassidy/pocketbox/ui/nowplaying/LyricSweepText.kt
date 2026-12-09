// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Strict 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.butchecassidy.pocketbox.domain.model.LyricLine
import io.github.butchecassidy.pocketbox.ui.theme.LocalReduceMotion

/**
 * A timed lyric line whose colour sweeps from [restColor] to [activeColor] as it is sung. A word-level line
 * sweeps each word on its own timing, in a centred flow of words; a line-level line sweeps as one piece.
 * Sung items lift by [LIFT_DP] while being sung and settle by [SETTLE_DP] once passed. With reduce motion on
 * only the colour moves. [lineEndMs] is when this line stops being sung.
 */
@Composable
fun SweptLyricLine(
    line: LyricLine,
    lineEndMs: Long,
    positionMs: Long,
    style: TextStyle,
    activeColor: Color,
    restColor: Color,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    if (line.words.isEmpty()) {
        val sweep = sweepFraction(line.timeMs, lineEndMs, positionMs)
        Text(
            line.text.ifEmpty { "♪" },
            style = style.sweptBy(sweep, activeColor, restColor),
            textAlign = TextAlign.Center,
            modifier = modifier.offset(y = sweepOffset(sweep, reduceMotion)),
        )
        return
    }
    FlowRow(modifier, horizontalArrangement = Arrangement.Center) {
        line.words.forEachIndexed { i, word ->
            // A word is sung until the next word starts, or until the line ends for the last word.
            val endMs = line.words.getOrNull(i + 1)?.timeMs ?: lineEndMs
            val sweep = sweepFraction(word.timeMs, endMs, positionMs)
            Text(
                word.text,
                style = style.sweptBy(sweep, activeColor, restColor),
                modifier = Modifier.offset(y = sweepOffset(sweep, reduceMotion)),
            )
        }
    }
}

/** The style with a hard-edged horizontal gradient: [activeColor] left of [sweep], [restColor] right of it. */
private fun TextStyle.sweptBy(sweep: Float, activeColor: Color, restColor: Color): TextStyle {
    val edge = sweep.coerceIn(0f, 1f)
    val brush = Brush.horizontalGradient(
        0f to activeColor,
        edge to activeColor,
        edge to restColor,
        1f to restColor,
    )
    return copy(brush = brush)
}

/** Vertical offset of a sung item: rises with the lift bell, then settles below rest once it has been passed. */
private fun sweepOffset(sweep: Float, reduceMotion: Boolean): Dp {
    if (reduceMotion) return 0.dp
    val settle = if (sweep >= 1f) SETTLE_DP else 0f
    return (-LIFT_DP * liftFraction(sweep) + settle).dp
}
