package com.crowntave.checkers.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MatchAndSaveTest {

    /** Plays seeded random moves from the start until the side to move has a multi-jump available. */
    private fun reachMultiJump(variant: VariantId): Match {
        for (seed in 1..2000) {
            val rnd = Random(seed)
            val m = Match(MatchConfig(variant, GameMode.TWO_PLAYER))
            repeat(80) {
                if (m.result != null) return@repeat
                val legal = m.legalMoves()
                if (legal.any { it.captures.size >= 2 }) return m
                m.play(legal[rnd.nextInt(legal.size)])
            }
        }
        error("no multi-jump found")
    }

    @Test fun saveAndResumeMidwayThroughMultiJump_allVariants() {
        for (v in Variants.all) {
            val m = reachMultiJump(v.id)
            val jump = m.legalMoves().first { it.captures.size >= 2 }
            val taps = jump.taps()
            assertEquals(StepOutcome.Continued, m.step(taps[0], taps[1]))
            assertEquals(taps.take(2), m.partial)
            val saved = SaveCodec.encode(m)

            // "Process death": rebuild everything from the saved text alone.
            val restored = SaveCodec.decode(saved)
            assertNotNull(v.shortName, restored)
            restored!!
            assertEquals(v.shortName, m.position.key(), restored.position.key())
            assertEquals(m.partial, restored.partial)
            assertEquals(m.displayPosition().key(), restored.displayPosition().key())
            assertEquals(m.pendingCaptures(), restored.pendingCaptures())
            assertEquals(m.moves.map { it.taps() }, restored.moves.map { it.taps() })
            assertEquals(m.quietKingPlies, restored.quietKingPlies)
            assertEquals(setOf(taps[2]), restored.nextTargets(null).intersect(setOf(taps[2])))

            // Finish the jump on the restored match.
            var outcome: StepOutcome = StepOutcome.Continued
            for (i in 2 until taps.size) outcome = restored.step(taps[i - 1], taps[i])
            assertTrue(v.shortName, outcome is StepOutcome.Completed)
            assertEquals(m.moves.size + 1, restored.moves.size)
        }
    }

    @Test fun saveRoundTripPreservesEverything() {
        val cfg = MatchConfig(VariantId.INTERNATIONAL, GameMode.VS_COMPUTER, Side.DARK, level = 7, huffing = false)
        val m = Match(cfg)
        val rnd = Random(3)
        repeat(30) { if (m.result == null) m.play(m.legalMoves().let { it[rnd.nextInt(it.size)] }) }
        val r = SaveCodec.decode(SaveCodec.encode(m))!!
        assertEquals(cfg, r.config)
        assertEquals(m.position.key(), r.position.key())
        assertEquals(m.sideToMove, r.sideToMove)
        assertEquals(m.result, r.result)
        assertEquals(m.endgamePlies, r.endgamePlies)
    }

    @Test fun corruptSaveIsRejectedOrTruncatedSafely() {
        assertNull(SaveCodec.decode("garbage"))
        val m = SaveCodec.decode("crowntave-save 1\nvariant=AMERICAN\nmode=TWO_PLAYER\nmoves=41-32;99-1\npartial=\n")
        assertNotNull(m)
        assertEquals(1, m!!.moves.size) // stops at the first invalid move
    }

    @Test fun finishedMatchIsSavedWithResult() {
        val m = matchFrom(Variants.AMERICAN, """
            ........
            ........
            ........
            ........
            ...b....
            ..w.....
            ........
            ........
        """, Side.LIGHT)
        m.playN("c3xe5")
        assertEquals(ResultKind.LIGHT_WINS, m.result?.kind)
        assertTrue(SaveCodec.encode(m).contains("result=LIGHT_WINS"))
    }

    @Test fun localTwoPlayerAlternatesTurns() {
        val m = Match(MatchConfig(VariantId.RUSSIAN, GameMode.TWO_PLAYER))
        val rnd = Random(11)
        var expected = Side.LIGHT
        repeat(20) {
            if (m.result != null) return@repeat
            assertEquals(expected, m.sideToMove)
            assertTrue(m.legalMoves().all { Piece.side(m.position[it.from]) == expected })
            m.play(m.legalMoves()[rnd.nextInt(m.legalMoves().size)])
            expected = expected.opponent
        }
        assertTrue(!m.config.isComputerTurn(Side.LIGHT) && !m.config.isComputerTurn(Side.DARK))
    }

    @Test fun tapFlowShowsTargetsAndCompletesMultiJump() {
        val v = Variants.AMERICAN
        val m = matchFrom(v, """
            ........
            ........
            .....b..
            ........
            ...b....
            ..w.....
            ........
            w.......
        """, Side.LIGHT)
        assertEquals(setOf(sq(v, "c3")), m.movablePieces())
        assertTrue(m.captureRequired)
        assertEquals(setOf(sq(v, "e5")), m.nextTargets(sq(v, "c3")))
        assertEquals(StepOutcome.Continued, m.step(sq(v, "c3"), sq(v, "e5")))
        assertEquals(setOf(sq(v, "e5")), m.movablePieces())
        assertEquals(listOf(sq(v, "d4")), m.pendingCaptures())
        assertEquals(Piece.LIGHT_MAN, m.displayPosition()[sq(v, "e5")])
        assertEquals(setOf(sq(v, "g7")), m.nextTargets(null))
        assertTrue(m.step(sq(v, "e5"), sq(v, "g7")) is StepOutcome.Completed)
    }
}
