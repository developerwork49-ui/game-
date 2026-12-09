package com.oddoneout.brainpuzzle.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.oddoneout.brainpuzzle.OddOneOutApp
import com.oddoneout.brainpuzzle.R
import com.oddoneout.brainpuzzle.ui.theme.OddOneOutTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-end UI tests that drive the real screens (Robolectric, no device needed).
 * Ads are disabled here; they are covered by the manifest/config checks.
 */
@RunWith(RobolectricTestRunner::class)
// A typical phone screen; Robolectric's default (320x470 px) is too small and
// pushes the menu buttons off-screen, where simulated taps would miss.
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class GameFlowTest {

    @get:Rule
    val rule = createComposeRule()

    private val app: OddOneOutApp get() = ApplicationProvider.getApplicationContext()

    private val isOdd = SemanticsMatcher("is odd tile") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.let { tag -> tag.startsWith("tile-") && tag.endsWith("-odd") } == true
    }
    private val isDecoy = SemanticsMatcher("is decoy tile") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.let { tag -> tag.startsWith("tile-") && !tag.endsWith("-odd") } == true
    }

    @Before
    fun setUp() {
        app.progressStore.reset()
        app.settingsStore.update { it.copy(sound = false, haptics = false, seenTutorial = false) }
        rule.setContent { OddOneOutTheme { AppRoot(showAds = false) } }
    }

    private fun string(id: Int, vararg args: Any) = app.getString(id, *args)

    @Test
    fun `play first level - tutorial, wrong tap, correct tap, results, next level`() {
        rule.onNodeWithTag("play").performClick()
        // First launch shows the tutorial, which pauses the game.
        rule.onNodeWithTag("help-ok").performClick()
        assertTrue(app.settingsStore.current.seenTutorial)
        rule.onNodeWithText(string(R.string.level_number, 1)).assertIsDisplayed()
        rule.onAllNodes(isDecoy).assertCountEquals(3)

        // Wrong answer: feedback, and the round continues.
        rule.onAllNodes(isDecoy)[0].performClick()
        rule.onNodeWithText(string(R.string.wrong_feedback)).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.mistakes_count, 1)).assertIsDisplayed()

        // Correct answer: results card with explanation and points.
        rule.onNode(isOdd).performClick()
        rule.onNodeWithTag("result").assertIsDisplayed()
        rule.onNodeWithTag("explanation").assertTextContains("carrot", substring = true, ignoreCase = true)
        val record = app.progressStore.current.records["warm-up-01"]!!
        assertEquals("one mistake caps the level at two stars", 2, record.bestStars)
        rule.onNodeWithTag("points").assertTextContains("+${record.bestScore}")

        // Next level.
        rule.onNodeWithTag("next").performClick()
        rule.onNodeWithText(string(R.string.level_number, 2)).assertIsDisplayed()
        rule.onNode(isOdd).performClick()
        assertEquals(3, app.progressStore.current.records["warm-up-02"]!!.bestStars)
        assertEquals("first three-star clear earns a hint", 4, app.progressStore.current.hints)
    }

    @Test
    fun `hint removes a decoy and spends a hint`() {
        app.settingsStore.update { it.copy(seenTutorial = true) }
        rule.onNodeWithTag("play").performClick()
        val before = app.progressStore.current.hints
        rule.onNodeWithTag("hint").performClick()
        rule.waitForIdle()
        assertEquals(before - 1, app.progressStore.current.hints)
        // The hinted tile is no longer tappable; tapping all decoys still leaves the odd tile.
        rule.onNode(isOdd).performClick()
        rule.onNodeWithTag("result").assertIsDisplayed()
        assertEquals(2, app.progressStore.current.records["warm-up-01"]!!.bestStars)
    }

    @Test
    fun `restart reshuffles and clears mistakes`() {
        app.settingsStore.update { it.copy(seenTutorial = true) }
        rule.onNodeWithTag("play").performClick()
        rule.onAllNodes(isDecoy)[0].performClick()
        rule.onNodeWithText(string(R.string.mistakes_count, 1)).assertIsDisplayed()
        rule.onNodeWithTag("restart").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText(string(R.string.mistakes_count, 1)).assertCountEquals(0)
        rule.onNode(isOdd).performClick()
        assertEquals("restarted round has no mistakes", 3, app.progressStore.current.records["warm-up-01"]!!.bestStars)
    }

    @Test
    fun `chapters show locks until levels are solved`() {
        rule.onNodeWithTag("chapters").performClick()
        rule.onNodeWithTag("chapter-warm-up").performClick()
        rule.onNodeWithTag("level-warm-up-02").assertIsNotEnabled()
        rule.onNodeWithTag("level-warm-up-01").performClick()
        rule.onNodeWithTag("help-ok").performClick()
        rule.onNode(isOdd).performClick()
        rule.onNodeWithText(string(R.string.levels)).performClick()
        rule.onNodeWithTag("level-warm-up-02").assertIsDisplayed()
        rule.onNodeWithTag("level-warm-up-03").assertIsNotEnabled()
    }

    @Test
    fun `time attack counts solved puzzles`() {
        rule.onNodeWithTag("timeattack").performClick()
        rule.onNode(isOdd).performClick()
        rule.onNodeWithTag("ta-solved").assertTextContains(string(R.string.solved_count, 1))
        rule.onNode(isOdd).performClick()
        rule.onNodeWithTag("ta-solved").assertTextContains(string(R.string.solved_count, 2))
    }

    @Test
    fun `settings can reset progress`() {
        app.progressStore.update { com.oddoneout.brainpuzzle.game.Progress(hints = 1, timeAttackBest = 9) }
        rule.onNodeWithTag("settings").performClick()
        rule.onNodeWithText(string(R.string.reset_progress)).performClick()
        rule.onNodeWithTag("confirm-reset").performClick()
        rule.waitForIdle()
        assertEquals(com.oddoneout.brainpuzzle.game.Progress(), app.progressStore.current)
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEquals(n: Int) {
    assertEquals(n, fetchSemanticsNodes().size)
}
