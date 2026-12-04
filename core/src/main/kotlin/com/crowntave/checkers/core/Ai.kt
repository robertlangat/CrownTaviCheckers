package com.crowntave.checkers.core

import kotlin.random.Random

/** Tuning for one of the ten difficulty levels. All levels use the same legal-move engine. */
data class LevelProfile(
    val level: Int,
    val maxDepth: Int,
    val timeMs: Long,
    /** Chance of playing a uniformly random legal move (forgiving beginner levels). */
    val randomMoveChance: Double,
    /** Uniform noise (in centi-men) added to root scores before choosing. */
    val noise: Int,
    /** Positional evaluation terms on/off (off = material only). */
    val positional: Boolean,
    /** Capture-sequence extension at the search horizon. */
    val quiescence: Boolean,
) {
    companion object {
        val all: List<LevelProfile> = listOf(
            LevelProfile(1, 1, 150, 0.50, 120, positional = false, quiescence = false),
            LevelProfile(2, 1, 200, 0.30, 80, positional = false, quiescence = false),
            LevelProfile(3, 2, 250, 0.18, 50, positional = false, quiescence = true),
            LevelProfile(4, 3, 300, 0.10, 30, positional = true, quiescence = true),
            LevelProfile(5, 4, 400, 0.05, 18, positional = true, quiescence = true),
            LevelProfile(6, 5, 500, 0.02, 10, positional = true, quiescence = true),
            LevelProfile(7, 6, 700, 0.0, 4, positional = true, quiescence = true),
            LevelProfile(8, 8, 1000, 0.0, 0, positional = true, quiescence = true),
            LevelProfile(9, 10, 1600, 0.0, 0, positional = true, quiescence = true),
            LevelProfile(10, 20, 2500, 0.0, 0, positional = true, quiescence = true),
        )

        fun of(level: Int): LevelProfile = all[(level.coerceIn(1, 10)) - 1]
    }
}

class SearchCancelled : RuntimeException() {
    override fun fillInStackTrace(): Throwable = this
}

data class AiDecision(val move: Move, val score: Int, val depthReached: Int, val nodes: Long)

/**
 * Alpha-beta (negamax) searcher with iterative deepening and a capture extension.
 * Call from a background thread; [isCancelled] is polled frequently so an outdated search stops fast.
 */
class ComputerPlayer(
    private val huffing: Boolean = false,
    private val random: Random = Random.Default,
    private val clock: () -> Long = { System.nanoTime() },
) {
    private var nodes = 0L
    private var deadline = 0L
    private var cancelled: () -> Boolean = { false }
    private var positional = true
    private var quiescence = true

    fun chooseMove(
        position: Position,
        level: Int,
        isCancelled: () -> Boolean = { false },
        timeScale: Double = 1.0,
    ): AiDecision? {
        val profile = LevelProfile.of(level)
        val moves = MoveGenerator.legalMoves(position, huffing)
        if (moves.isEmpty()) return null
        if (moves.size == 1) return AiDecision(moves[0], 0, 0, 0)
        if (profile.randomMoveChance > 0 && random.nextDouble() < profile.randomMoveChance) {
            return AiDecision(moves[random.nextInt(moves.size)], 0, 0, 0)
        }
        positional = profile.positional
        quiescence = profile.quiescence
        cancelled = isCancelled
        nodes = 0
        deadline = clock() + (profile.timeMs * timeScale * 1_000_000).toLong()

        var ordered = order(moves)
        var bestScores: IntArray? = null
        var reached = 0
        for (depth in 1..profile.maxDepth) {
            val scores = IntArray(ordered.size)
            try {
                var alpha = -INF
                for ((i, m) in ordered.withIndex()) {
                    val child = applyFor(position, m)
                    // Noisy levels need exact scores for every root move; strong levels use alpha-beta.
                    val upper = if (profile.noise > 0) INF else -alpha
                    val s = -negamax(child, depth - 1, -INF, upper, 1, 0)
                    scores[i] = s
                    if (s > alpha) alpha = s
                }
            } catch (e: SearchCancelled) {
                if (isCancelled()) throw e
                break // time out: keep the last finished depth
            }
            bestScores = scores
            reached = depth
            // Reorder by score for the next iteration.
            val idx = ordered.indices.sortedByDescending { scores[it] }
            ordered = idx.map { ordered[it] }
            bestScores = idx.map { scores[it] }.toIntArray()
            if (bestScores[0] >= MATE - 1000) break
            if (clock() > deadline) break
        }
        val scores = bestScores ?: return AiDecision(ordered[0], 0, 0, nodes)
        val pick = if (profile.noise > 0) {
            ordered.indices.maxByOrNull { scores[it] + random.nextInt(-profile.noise, profile.noise + 1) }!!
        } else 0
        return AiDecision(ordered[pick], scores[pick], reached, nodes)
    }

    /** Exact best score at fixed depth (no time limit) – used by tests and the Helper. */
    fun analyse(position: Position, depth: Int): List<Pair<Move, Int>> {
        positional = true; quiescence = true; cancelled = { false }; deadline = Long.MAX_VALUE
        return order(MoveGenerator.legalMoves(position, huffing)).map { m ->
            m to -negamax(applyFor(position, m), depth - 1, -INF, INF, 1, 0)
        }.sortedByDescending { it.second }
    }

    private fun applyFor(pos: Position, m: Move): Position {
        val next = MoveGenerator.apply(pos, m)
        if (huffing) MoveGenerator.huffedSquare(pos, m, true)?.let { next.cells[it] = 0 }
        return next
    }

    private fun order(moves: List<Move>, first: Int = -1): List<Move> {
        if (moves.size <= 1) return moves
        val sorted = if (moves[0].isCapture) {
            moves.sortedWith(compareByDescending<Move> { it.captures.size }.thenByDescending { it.kingsCaptured })
        } else if (moves.any { it.promotes }) {
            moves.filter { it.promotes } + moves.filter { !it.promotes }
        } else moves
        if (first < 0 || first >= moves.size) return sorted
        val f = moves[first]
        return listOf(f) + sorted.filter { it !== f }
    }

    // ---- transposition table (Zobrist hashing) ----
    private val ttKey = LongArray(TT_SIZE)
    private val ttDepth = ByteArray(TT_SIZE)
    private val ttScore = IntArray(TT_SIZE)
    private val ttFlag = ByteArray(TT_SIZE)
    private val ttBest = ShortArray(TT_SIZE)

    private fun hash(pos: Position): Long {
        var h = if (pos.sideToMove == Side.LIGHT) SIDE_KEY else 0L
        val c = pos.cells
        for (i in c.indices) {
            val v = c[i]
            if (v != 0) h = h xor ZOBRIST[i * 4 + (v + 2).let { if (it > 2) it - 1 else it }]
        }
        return h xor (pos.spec.id.ordinal.toLong() * -0x61c8864680b583ebL)
    }

    private fun negamax(pos: Position, depth: Int, alphaIn: Int, betaIn: Int, ply: Int, ext: Int): Int {
        if ((++nodes and 1023L) == 0L && (clock() > deadline || cancelled())) throw SearchCancelled()
        val spec = pos.spec
        val side = pos.sideToMove
        if (spec.singlePieceLoses && pos.count(side) <= 1) return -(MATE - ply)
        val moves = MoveGenerator.legalMoves(pos, huffing)
        if (moves.isEmpty()) return -(MATE - ply)
        if (spec.onePieceEachDraw && pos.count(side) == 1 && pos.count(side.opponent) == 1 && moves.none { it.isCapture }) return 0
        val forcing = moves[0].isCapture
        if (depth <= 0) {
            if (!(quiescence && forcing && ext < 10)) return evaluate(pos)
        }
        var alpha = alphaIn
        var beta = betaIn
        val useTt = depth > 0
        val key = if (useTt) hash(pos) else 0L
        val idx = (key and (TT_SIZE - 1).toLong()).toInt()
        var ttMove = -1
        if (useTt && ttKey[idx] == key) {
            ttMove = ttBest[idx].toInt()
            if (ttDepth[idx] >= depth) {
                val s = fromTt(ttScore[idx], ply)
                when (ttFlag[idx].toInt()) {
                    EXACT -> return s
                    LOWER -> if (s > alpha) alpha = s
                    UPPER -> if (s < beta) beta = s
                }
                if (alpha >= beta) return s
            }
        }
        val alphaStart = alpha
        val nextDepth = if (depth <= 0) 0 else depth - 1
        val nextExt = if (depth <= 0) ext + 1 else ext
        var best = -INF
        var bestMove: Move? = null
        for (m in order(moves, ttMove)) {
            val s = -negamax(applyFor(pos, m), nextDepth, -beta, -alpha, ply + 1, nextExt)
            if (s > best) { best = s; bestMove = m }
            if (s > alpha) alpha = s
            if (alpha >= beta) break
        }
        if (useTt) {
            ttKey[idx] = key
            ttDepth[idx] = depth.coerceAtMost(127).toByte()
            ttScore[idx] = toTt(best, ply)
            ttFlag[idx] = (if (best <= alphaStart) UPPER else if (best >= beta) LOWER else EXACT).toByte()
            ttBest[idx] = moves.indexOf(bestMove).toShort()
        }
        return best
    }

    private fun toTt(s: Int, ply: Int) = when {
        s > MATE - 1000 -> s + ply
        s < -(MATE - 1000) -> s - ply
        else -> s
    }

    private fun fromTt(s: Int, ply: Int) = when {
        s > MATE - 1000 -> s - ply
        s < -(MATE - 1000) -> s + ply
        else -> s
    }

    /** Static evaluation from the side to move's point of view, in centi-men. */
    fun evaluate(pos: Position): Int {
        val spec = pos.spec
        val kingValue = when {
            spec.orthogonal -> 260
            spec.flyingKings -> 300
            else -> 165
        }
        var light = 0
        var dark = 0
        val n = spec.size
        val center = (n - 1) / 2.0
        for (sq in 0 until spec.squares) {
            val v = pos.cells[sq]
            if (v == 0) continue
            val r = spec.row(sq); val c = spec.col(sq)
            var value: Int
            if (Piece.isKing(v)) {
                value = kingValue
                if (positional) value += (6 - (kotlin.math.abs(c - center) + kotlin.math.abs(r - center)).toInt()).coerceAtLeast(0)
            } else {
                value = 100
                if (positional) {
                    val adv = if (v > 0) r else n - 1 - r
                    value += adv * 4 + if (adv >= n - 3) 6 else 0
                    if (adv == 0) value += 8 // back-rank guard
                    if (c in 2..n - 3) value += 3
                }
            }
            if (v > 0) light += value else dark += value
        }
        val total = light + dark
        var score = light - dark
        // When ahead, trading down is good: scale the edge by how empty the board is.
        if (positional && total > 0) score += score * 40 / total
        return if (pos.sideToMove == Side.LIGHT) score else -score
    }

    companion object {
        const val INF = 1_000_000
        const val MATE = 100_000
        private const val TT_SIZE = 1 shl 17
        private const val EXACT = 0
        private const val LOWER = 1
        private const val UPPER = 2
        private val ZOBRIST: LongArray = kotlin.random.Random(0x5EED).let { r -> LongArray(100 * 4) { r.nextLong() } }
        private val SIDE_KEY = kotlin.random.Random(0xC0FFEE).nextLong()
    }
}
