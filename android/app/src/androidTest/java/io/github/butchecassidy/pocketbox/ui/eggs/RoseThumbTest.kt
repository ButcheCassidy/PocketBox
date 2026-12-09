// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The rose thumb is decorative: it adds no content description, so screen readers announce the slider
 * exactly as they do with the default thumb.
 */
@RunWith(AndroidJUnit4::class)
class RoseThumbTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun roseThumbHasNoContentDescription() {
        rule.setContent { RoseThumb(Modifier.testTag(ROSE_TAG)) }
        rule.onNodeWithTag(ROSE_TAG).assertIsDisplayed()
        rule.onNodeWithTag(ROSE_TAG).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    private companion object {
        const val ROSE_TAG = "rose-thumb"
    }
}
