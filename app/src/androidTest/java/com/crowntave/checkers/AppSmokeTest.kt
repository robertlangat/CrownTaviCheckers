package com.crowntave.checkers

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.crowntave.checkers.core.GameMode
import com.crowntave.checkers.core.MatchConfig
import com.crowntave.checkers.core.VariantId
import com.crowntave.checkers.core.view.Themes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device smoke tests: every theme in both board views, and a match surviving activity
 * recreation (rotation / theme change). Run with ./gradlew connectedDebugAndroidTest.
 */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun vm() = ViewModelProvider(rule.activity)[AppViewModel::class.java]

    @Test
    fun everyThemeAndBoardViewShowsTheBoard() {
        rule.runOnUiThread { vm().startNewMatch(MatchConfig(VariantId.RUSSIAN, GameMode.TWO_PLAYER)) }
        for (theme in Themes.all) for (view in BoardView.values()) {
            rule.runOnUiThread { vm().updateSettings { it.copy(themeId = theme.id, boardView = view) } }
            rule.waitForIdle()
            rule.onNodeWithContentDescription("Checkers board", substring = true).assertExists()
        }
    }

    @Test
    fun matchSurvivesRecreation() {
        rule.runOnUiThread {
            val v = vm()
            v.startNewMatch(MatchConfig(VariantId.AMERICAN, GameMode.TWO_PLAYER))
            val m = v.session.match!!.legalMoves().first()
            v.session.tap(m.from); v.session.tap(m.to)
        }
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.runOnUiThread { assertEquals(1, vm().session.state.value.moveCount) }
    }
}
