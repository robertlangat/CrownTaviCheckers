package com.crowntave.checkers.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class AiTest {

    @Test fun tenDistinctLevels() {
        assertEquals((1..10).toList(), LevelProfile.all.map { it.level })
        val depths = LevelProfile.all.map { it.maxDepth }
        assertEquals(depths.sorted(), depths)
        val randomness = LevelProfile.all.map { it.randomMoveChance }
        assertEquals(randomness.sortedDescending(), randomness)
        assertEquals(LevelProfile.of(1), LevelProfile.of(-5))
        assertEquals(LevelProfile.of(10), LevelProfile.of(99))
    }

    /** Computer vs computer in every variant; Match.play throws on any illegal move. */
    @Test fun computerAlwaysPlaysLegalMovesInEveryVariant() {
        for (v in Variants.all) for (huff in listOf(false, true)) {
            if (huff && v.huffRule == HuffRule.NONE) continue
            val m = Match(MatchConfig(v.id, GameMode.TWO_PLAYER, huffing = huff))
            val rnd = Random(v.ordinalSeed())
            var plies = 0
            while (m.result == null && plies < 120) {
                val level = 1 + rnd.nextInt(10)
                val ai = ComputerPlayer(huff, rnd)
                val d = ai.chooseMove(m.position.copy(), level, timeScale = 0.02)!!
                assertTrue("${v.shortName} L$level illegal ${d.move}", m.legalMoves().any { it.samePath(d.move) })
                m.play(d.move)
                plies++
            }
        }
    }

    private fun RulesSpec.ordinalSeed() = id.ordinal * 7919L + 13

    /**
     * Builds tactical test positions from seeded playouts: positions where the best move (by a deep
     * fixed-depth search) is at least a man better than the second-best alternative.
     */
    private fun tacticalPositions(v: RulesSpec, wanted: Int): List<Pair<Position, Int>> {
        val out = ArrayList<Pair<Position, Int>>()
        val judge = ComputerPlayer()
        var seed = 1
        while (out.size < wanted && seed < 4000) {
            val rnd = Random(seed++)
            var p = Position.initial(v)
            val plies = 10 + rnd.nextInt(30)
            var ok = true
            repeat(plies) {
                if (!ok) return@repeat
                val ms = MoveGenerator.legalMoves(p)
                if (ms.isEmpty()) { ok = false; return@repeat }
                p = MoveGenerator.apply(p, ms[rnd.nextInt(ms.size)])
            }
            if (!ok) continue
            val ms = MoveGenerator.legalMoves(p)
            if (ms.size < 3) continue
            val scored = judge.analyse(p, 5)
            if (scored[0].second - scored[1].second >= 150 && kotlin.math.abs(scored[0].second) < 50_000) {
                out += p to scored[0].second
            }
        }
        return out
    }

    @Test fun strongerLevelsSolveMoreTactics() {
        val variants = listOf(Variants.AMERICAN, Variants.RUSSIAN, Variants.INTERNATIONAL, Variants.TURKISH)
        val positions = variants.flatMap { v -> tacticalPositions(v, 10) }
        assertTrue("found ${positions.size} positions", positions.size >= 32)
        val judge = ComputerPlayer()
        val rates = DoubleArray(11)
        val report = StringBuilder("Level | solved / ${positions.size} tactical positions (American, Russian, International, Turkish)\n")
        for (level in 1..10) {
            var solved = 0
            positions.forEachIndexed { i, (p, best) ->
                val ai = ComputerPlayer(random = Random(1000L * level + i))
                val d = ai.chooseMove(p.copy(), level, timeScale = 0.25)!!
                // Score the chosen move with the same deep judge.
                val s = -judge.analyse(MoveGenerator.apply(p, d.move), 4).let { if (it.isEmpty()) -ComputerPlayer.MATE else it[0].second }
                if (s >= best - 60) solved++
            }
            rates[level] = solved.toDouble() / positions.size
            report.append(String.format("%5d | %d (%.0f%%)\n", level, solved, rates[level] * 100))
        }
        println(report)
        File("build/reports").mkdirs()
        File("build/reports/ai-strength.txt").writeText(report.toString())
        assertTrue("level 10 ${rates[10]} vs level 1 ${rates[1]}", rates[10] > rates[1] + 0.2)
        assertTrue("level 8 ${rates[8]} vs level 3 ${rates[3]}", rates[8] >= rates[3])
        assertTrue("levels 8-10 should solve most tactics", (rates[8] + rates[9] + rates[10]) / 3 >= 0.75)
    }

    @Test fun strongLevelBeatsBeginnerLevel() {
        var strongPoints = 0.0
        var games = 0
        for (v in listOf(Variants.AMERICAN, Variants.RUSSIAN, Variants.BRAZILIAN)) for (strongSide in Side.values()) {
            val m = Match(MatchConfig(v.id, GameMode.TWO_PLAYER))
            val rnd = Random(games * 31L + 7)
            while (m.result == null && m.moves.size < 200) {
                val level = if (m.sideToMove == strongSide) 8 else 2
                val d = ComputerPlayer(random = rnd).chooseMove(m.position.copy(), level, timeScale = 0.08)!!
                m.play(d.move)
            }
            games++
            strongPoints += when (m.result?.winner) { strongSide -> 1.0; null -> 0.5; else -> 0.0 }
        }
        println("Level 8 vs level 2: $strongPoints / $games points")
        File("build/reports").mkdirs()
        File("build/reports/ai-match.txt").writeText("Level 8 vs level 2 (American, Russian, Brazilian, both colours): $strongPoints / $games points\n")
        assertTrue(strongPoints >= games * 0.75)
    }

    @Test fun cancelledSearchStopsQuickly() {
        val p = Position.initial(Variants.INTERNATIONAL)
        var calls = 0
        val start = System.nanoTime()
        try {
            ComputerPlayer().chooseMove(p, 10, isCancelled = { ++calls > 3 })
        } catch (e: SearchCancelled) { /* expected */ }
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue("took $ms ms", ms < 1000)
    }
}
