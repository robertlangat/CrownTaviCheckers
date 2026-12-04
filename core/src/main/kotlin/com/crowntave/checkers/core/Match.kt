package com.crowntave.checkers.core

enum class GameMode { VS_COMPUTER, TWO_PLAYER }

enum class ResultKind { LIGHT_WINS, DARK_WINS, DRAW }

data class GameResult(val kind: ResultKind, val reason: String) {
    val winner: Side? get() = when (kind) {
        ResultKind.LIGHT_WINS -> Side.LIGHT
        ResultKind.DARK_WINS -> Side.DARK
        ResultKind.DRAW -> null
    }
}

data class MatchConfig(
    val variant: VariantId,
    val mode: GameMode,
    /** The side the human plays in a computer match (ignored in two-player mode). */
    val humanSide: Side = Side.LIGHT,
    val level: Int = 3,
    val huffing: Boolean = false,
) {
    val spec: RulesSpec get() = Variants.get(variant)
    fun isComputerTurn(side: Side) = mode == GameMode.VS_COMPUTER && side != humanSide
}

/** What happened when a move was committed, for sounds, animation and the Helper. */
data class MoveEvent(
    val move: Move,
    val mover: Side,
    val huffed: Int?,
    val result: GameResult?,
)

/**
 * A whole match: committed moves, the in-progress multi-jump, and every counter needed to apply
 * the draw rules. The full state is reproducible from [config], [moves] and [partial] alone, which is
 * exactly what is saved.
 */
class Match(
    val config: MatchConfig,
    /** Custom start position (tests and rule examples). Saved games always start from the standard setup. */
    start: Position? = null,
    /** Lets tests shrink draw limits; the app always uses the published rules. */
    specOverride: RulesSpec? = null,
) {
    val spec: RulesSpec = specOverride ?: config.spec

    private val _moves = ArrayList<Move>()
    val moves: List<Move> get() = _moves

    /** Squares tapped so far in an unfinished move: origin first, then each landing. */
    private val _partial = ArrayList<Int>()
    val partial: List<Int> get() = _partial

    var position: Position = start?.let { Position(spec, it.cells.copyOf(), it.sideToMove) } ?: Position.initial(spec); private set
    var result: GameResult? = null; private set
    var lastHuffed: Int? = null; private set

    private val repetition = HashMap<String, Int>()
    var quietKingPlies = 0; private set
    var endgamePlies = 0; private set
    private var legalCache: List<Move>? = null

    init { repetition[position.key()] = 1 }

    val sideToMove: Side get() = position.sideToMove
    val lastMove: Move? get() = _moves.lastOrNull()

    fun legalMoves(): List<Move> {
        if (result != null) return emptyList()
        return legalCache ?: MoveGenerator.legalMoves(position, config.huffing).also { legalCache = it }
    }

    /** Moves consistent with the squares tapped so far. */
    fun movesMatchingPartial(): List<Move> {
        if (_partial.isEmpty()) return legalMoves()
        return legalMoves().filter { m ->
            val taps = m.taps()
            taps.size >= _partial.size && (0 until _partial.size).all { taps[it] == _partial[it] }
        }
    }

    /** Pieces the player may pick up now. */
    fun movablePieces(): Set<Int> =
        if (_partial.size > 1) setOf(_partial.last()) else legalMoves().map { it.from }.toSet()

    /** Squares that can be tapped next, given the selection/partial path. */
    fun nextTargets(selected: Int?): Set<Int> {
        val prefix: List<Int> = when {
            _partial.isNotEmpty() -> _partial
            selected != null -> listOf(selected)
            else -> return emptySet()
        }
        return legalMoves().mapNotNull { m ->
            val taps = m.taps()
            if (taps.size > prefix.size && prefix.indices.all { taps[it] == prefix[it] }) taps[prefix.size] else null
        }.toSet()
    }

    val captureRequired: Boolean get() = legalMoves().any { it.isCapture } && !legalMoves().any { !it.isCapture }

    /**
     * Advance the in-progress move with one more tapped square ([origin] is the selected piece when
     * nothing has been committed yet). Returns the committed event when the move completes, or null
     * when more jumps are required. Returns null and changes nothing for an illegal step.
     */
    fun step(origin: Int, target: Int): StepOutcome {
        if (result != null) return StepOutcome.Illegal
        val prefix = if (_partial.isEmpty()) listOf(origin) else _partial.toList()
        val candidate = prefix + target
        val matching = legalMoves().filter { m ->
            val taps = m.taps()
            taps.size >= candidate.size && candidate.indices.all { taps[it] == candidate[it] }
        }
        if (matching.isEmpty()) return StepOutcome.Illegal
        val complete = matching.firstOrNull { it.taps().size == candidate.size }
        if (complete != null && matching.size == 1) {
            _partial.clear()
            return StepOutcome.Completed(commit(complete))
        }
        if (complete != null) {
            // Several legal moves share this prefix but one ends here (possible only when a different
            // capture order passes the same squares). Prefer finishing; it is legal.
            _partial.clear()
            return StepOutcome.Completed(commit(complete))
        }
        _partial.clear(); _partial.addAll(candidate)
        return StepOutcome.Continued
    }

    fun clearPartial() { _partial.clear() }

    /** Restores an unfinished multi-jump from a save; ignores it if it is no longer a legal prefix. */
    fun restorePartial(taps: List<Int>) {
        _partial.clear()
        if (taps.size < 2) return
        val ok = legalMoves().any { m ->
            val t = m.taps(); t.size > taps.size && taps.indices.all { t[it] == taps[it] }
        }
        if (ok) _partial.addAll(taps)
    }

    /** Commit a complete legal move (used by the computer and by [step]). */
    fun play(move: Move): MoveEvent {
        val legal = legalMoves().firstOrNull { it.samePath(move) }
            ?: throw IllegalArgumentException("Illegal move ${move.notation(spec)} in\n$position")
        _partial.clear()
        return commit(legal)
    }

    private fun commit(move: Move): MoveEvent {
        val before = position
        val mover = before.sideToMove
        val huffed = MoveGenerator.huffedSquare(before, move, config.huffing)
        val movedPieceIsMan = !Piece.isKing(before.cells[move.from])
        val next = MoveGenerator.apply(before, move)
        if (huffed != null) next.cells[huffed] = 0
        position = next
        _moves += move
        lastHuffed = huffed
        legalCache = null

        val materialBefore = materialSignature(before)
        quietKingPlies = if (move.isCapture || movedPieceIsMan || huffed != null) 0 else quietKingPlies + 1
        endgamePlies = if (isEndgameBalance(next)) {
            if (materialSignature(next) == materialBefore && isEndgameBalance(before)) endgamePlies + 1 else 1
        } else 0
        val key = next.key()
        repetition[key] = (repetition[key] ?: 0) + 1

        result = evaluateResult()
        return MoveEvent(move, mover, huffed, result)
    }

    private fun materialSignature(p: Position) =
        listOf(p.men(Side.LIGHT), p.kings(Side.LIGHT), p.men(Side.DARK), p.kings(Side.DARK))

    /** A lone king against a small force with at least one king. */
    private fun isEndgameBalance(p: Position): Boolean {
        if (spec.endgamePlyLimit == 0) return false
        for (weak in Side.values()) {
            val strong = weak.opponent
            if (p.count(weak) == 1 && p.kings(weak) == 1 &&
                p.count(strong) in 1..spec.endgameMaxPieces && p.kings(strong) >= 1
            ) {
                // Russian rule counts three or more kings; others count any small force with a king.
                if (spec.id == VariantId.RUSSIAN && p.kings(strong) < 3) continue
                return true
            }
        }
        return false
    }

    private fun evaluateResult(): GameResult? {
        val p = position
        val toMove = p.sideToMove
        if (spec.singlePieceLoses) {
            for (s in listOf(toMove, toMove.opponent)) {
                if (p.count(s) == 1) return win(s.opponent, "${name(s)} is down to a single piece (Damii rule)")
            }
        }
        val moves = MoveGenerator.legalMoves(p, config.huffing)
        if (moves.isEmpty()) {
            val why = if (p.count(toMove) == 0) "${name(toMove)} has no pieces left" else "${name(toMove)} is blocked"
            return win(toMove.opponent, why)
        }
        if (spec.onePieceEachDraw && p.count(Side.LIGHT) == 1 && p.count(Side.DARK) == 1 && moves.none { it.isCapture }) {
            return GameResult(ResultKind.DRAW, "One piece each")
        }
        if ((repetition[p.key()] ?: 0) >= 3) return GameResult(ResultKind.DRAW, "Threefold repetition")
        if (spec.quietKingPlyLimit > 0 && quietKingPlies >= spec.quietKingPlyLimit) {
            return GameResult(ResultKind.DRAW, "${spec.quietKingPlyLimit / 2} moves each with only kings moving and no capture")
        }
        if (spec.endgamePlyLimit > 0 && endgamePlies >= spec.endgamePlyLimit) {
            return GameResult(ResultKind.DRAW, "Lone king held out for ${spec.endgamePlyLimit / 2} moves")
        }
        return null
    }

    private fun win(side: Side, why: String) =
        GameResult(if (side == Side.LIGHT) ResultKind.LIGHT_WINS else ResultKind.DARK_WINS, why)

    fun resign(side: Side) {
        if (result == null) result = win(side.opponent, "${name(side)} resigned")
    }

    fun agreeDraw() { if (result == null) result = GameResult(ResultKind.DRAW, "Draw agreed") }

    /**
     * Position shown while a multi-jump is unfinished: the piece sits on its latest landing square.
     * Pieces already jumped are listed in [pendingCaptures]; variants that remove them immediately
     * (Thai, Turkish) show them gone.
     */
    fun displayPosition(): Position {
        if (_partial.size < 2) return position
        val p = position.copy()
        val piece = p.cells[_partial.first()]
        p.cells[_partial.first()] = 0
        if (spec.immediateRemoval) for (c in pendingCaptures()) p.cells[c] = 0
        p.cells[_partial.last()] = piece
        return p
    }

    fun pendingCaptures(): List<Int> {
        if (_partial.size < 2) return emptyList()
        val m = movesMatchingPartial().firstOrNull() ?: return emptyList()
        return m.captures.take(_partial.size - 1)
    }

    companion object {
        fun name(s: Side) = if (s == Side.LIGHT) "Light" else "Dark"

        /** Rebuild a match by replaying moves (validating each). Stops at the first invalid move. */
        fun replay(config: MatchConfig, taps: List<List<Int>>, partial: List<Int>): Match {
            val m = Match(config)
            for (t in taps) {
                if (m.result != null) break
                val mv = m.legalMoves().firstOrNull { it.taps() == t } ?: break
                m.play(mv)
            }
            m.restorePartial(partial)
            return m
        }
    }
}

sealed class StepOutcome {
    object Illegal : StepOutcome()
    object Continued : StepOutcome()
    data class Completed(val event: MoveEvent) : StepOutcome()
}
