// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.nowplaying

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.butchecassidy.pocketbox.domain.model.LyricLine
import io.github.butchecassidy.pocketbox.domain.model.LyricWord
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The sweep line renders for a line without words and for a two-word line, mid-sweep, without crashing. */
@RunWith(AndroidJUnit4::class)
class LyricSweepTextTest {
    @get:Rule
    val rule = createComposeRule()

    private val style = TextStyle(fontWeight = FontWeight.Bold)

    @Test
    fun lineLevelLineRenders() {
        val line = LyricLine(timeMs = 1_000L, text = "Hello there")
        rule.setContent {
            SweptLyricLine(line, lineEndMs = 3_000L, positionMs = 1_500L, style = style, activeColor = Color.Red, restColor = Color.Gray)
        }
        rule.onNodeWithText("Hello there").assertIsDisplayed()
    }

    @Test
    fun wordLevelLineRenders() {
        val line = LyricLine(
            timeMs = 1_000L,
            text = "Hello world",
            words = listOf(LyricWord(1_000L, "Hello "), LyricWord(1_500L, "world")),
        )
        rule.setContent {
            SweptLyricLine(line, lineEndMs = 2_500L, positionMs = 1_700L, style = style, activeColor = Color.Red, restColor = Color.Gray)
        }
        rule.onNodeWithText("Hello", substring = true).assertIsDisplayed()
        rule.onNodeWithText("world").assertIsDisplayed()
    }
}
