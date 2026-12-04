package com.crowntave.checkers.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSessionTest {

    private suspend fun waitFor(timeoutMs: Long = 15_000, cond: () -> Boolean) {
        withTimeout(timeoutMs) { while (!cond()) delay(10) }
    }

    private fun CoroutineScope.session(saved: MutableList<String>, scale: Double = 0.2) =
        GameSession(this, Dispatchers.Default, { saved += it }, aiTimeScale = scale, randomSeed = 1)

    @Test fun allTenLevelsSelectableAndComputerMovesLegally() = runBlocking {
        for (level in 1..10) {
            val saved = ArrayList<String>()
            val s = session(saved, scale = 0.05)
            // Human plays Dark in Russian, so the computer (Light) moves first.
            s.newMatch(MatchConfig(VariantId.RUSSIAN, GameMode.VS_COMPUTER, Side.DARK, level))
            assertEquals(level, s.state.value.config!!.level)
            waitFor { s.state.value.moveCount == 1 && !s.state.value.thinking }
            assertEquals(Side.DARK, s.state.value.sideToMove)
            // The save written after the computer's move reproduces the same position.
            val restored = SaveCodec.decode(saved.last())!!
            assertEquals(s.match!!.position.key(), restored.position.key())
        }
    }

    @Test fun replacingMatchCancelsOutdatedSearch() = runBlocking {
        val saved = ArrayList<String>()
        val s = session(saved, scale = 1.0)
        s.newMatch(MatchConfig(VariantId.INTERNATIONAL, GameMode.VS_COMPUTER, Side.DARK, 10))
        assertTrue(s.state.value.thinking)
        delay(50)
        // Replace with a match where the human moves first; the old result must never land.
        s.newMatch(MatchConfig(VariantId.INTERNATIONAL, GameMode.VS_COMPUTER, Side.LIGHT, 10))
        delay(3500)
        assertEquals(0, s.state.value.moveCount)
        assertEquals(Side.LIGHT, s.state.value.sideToMove)
        assertFalse(s.state.value.thinking)
    }

    @Test fun undoDuringComputerTurnCancelsSearchAndReturnsToHuman() = runBlocking {
        val saved = ArrayList<String>()
        val s = session(saved, scale = 1.0)
        s.newMatch(MatchConfig(VariantId.AMERICAN, GameMode.VS_COMPUTER, Side.DARK, 10))
        // Human is Dark and American Dark moves first: human to move.
        assertTrue(s.isHumanTurn())
        val first = s.match!!.legalMoves().first()
        s.tap(first.from); s.tap(first.to)
        assertEquals(1, s.state.value.moveCount)
        assertTrue(s.state.value.thinking)
        s.undo()
        assertEquals(0, s.state.value.moveCount)
        assertFalse(s.state.value.thinking)
        delay(3000)
        assertEquals(0, s.state.value.moveCount)
    }

    @Test fun resumeAfterProcessDeathRestartsComputerTurn() = runBlocking {
        val saved = ArrayList<String>()
        val s1 = session(saved, scale = 0.05)
        s1.newMatch(MatchConfig(VariantId.CZECH, GameMode.VS_COMPUTER, Side.LIGHT, 4))
        val mv = s1.match!!.legalMoves().first()
        s1.tap(mv.from); s1.tap(mv.to)
        // Simulate the process dying while the computer thinks: drop s1, keep only the save text.
        s1.cancelSearches()
        val text = saved.last()
        assertEquals(Side.DARK, SaveCodec.decode(text)!!.sideToMove)

        val s2 = session(ArrayList(), scale = 0.05)
        assertTrue(s2.restore(text))
        waitFor { s2.state.value.moveCount == 2 }
        assertEquals(Side.LIGHT, s2.state.value.sideToMove)
    }

    @Test fun midJumpSaveRestoresHighlightsInNewSession() = runBlocking {
        val saved = ArrayList<String>()
        val s1 = session(saved)
        val v = Variants.AMERICAN
        // Find a standard-game multi-jump via a seeded two-player playout.
        s1.newMatch(MatchConfig(VariantId.AMERICAN, GameMode.TWO_PLAYER))
        val rnd = kotlin.random.Random(5)
        var jump: Move? = null
        for (i in 0 until 200) {
            val m = s1.match!!
            if (m.result != null) { s1.newMatch(MatchConfig(VariantId.AMERICAN, GameMode.TWO_PLAYER)); continue }
            jump = m.legalMoves().firstOrNull { it.captures.size >= 2 }
            if (jump != null) break
            val mv = m.legalMoves().let { it[rnd.nextInt(it.size)] }
            for (t in mv.taps()) s1.tap(t)
        }
        assertNotNull(jump); jump!!
        val taps = jump.taps()
        s1.tap(taps[0]); s1.tap(taps[1])
        assertEquals(taps.take(2), s1.state.value.partial)

        val s2 = session(ArrayList())
        assertTrue(s2.restore(saved.last()))
        val st = s2.state.value
        assertEquals(taps.take(2), st.partial)
        assertEquals(taps[1], st.selected)
        assertTrue(taps[2] in st.targets)
        for (i in 2 until taps.size) s2.tap(taps[i])
        assertTrue(s2.state.value.partial.isEmpty())
        assertNull(s2.state.value.selected)
        assertEquals(v.id, s2.state.value.config!!.variant)
    }

    @Test fun helperExplainsAndSuggestsWithoutMoving() = runBlocking {
        val s = session(ArrayList())
        s.newMatch(MatchConfig(VariantId.BRAZILIAN, GameMode.TWO_PLAYER))
        val before = s.state.value.moveCount
        s.requestHint()
        waitFor { !s.state.value.hintThinking && s.state.value.hint != null }
        val hint = s.state.value.hint!!
        assertTrue(s.match!!.legalMoves().any { it.samePath(hint) })
        assertEquals(before, s.state.value.moveCount)
        assertTrue(s.explain().contains("No capture"))
    }

    @Test fun tappingWrongPieceDuringForcedCaptureExplains() = runBlocking {
        val s = session(ArrayList())
        s.newMatch(MatchConfig(VariantId.AMERICAN, GameMode.TWO_PLAYER))
        val m = s.match!!
        // Play until a capture is forced for the side to move.
        val rnd = kotlin.random.Random(2)
        var guard = 0
        while (!m.captureRequired && guard++ < 200) {
            if (m.result != null) return@runBlocking
            val mv = m.legalMoves().let { it[rnd.nextInt(it.size)] }
            for (t in mv.taps()) s.tap(t)
        }
        val movers = m.movablePieces()
        val other = (0 until m.spec.squares).first {
            val p = m.position[it]; p != 0 && Piece.side(p) == m.sideToMove && it !in movers
        }
        s.tap(other)
        assertTrue(s.state.value.message!!.contains("compulsory"))
        assertTrue(Helper.explain(m).contains("must capture"))
    }
}
