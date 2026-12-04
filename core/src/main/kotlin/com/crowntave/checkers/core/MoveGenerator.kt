package com.crowntave.checkers.core

/**
 * The single legal-move engine shared by the board UI, the computer opponent and the Helper.
 */
object MoveGenerator {

    private val DIAG = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
    private val ORTH = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))

    private fun kingDirs(spec: RulesSpec): List<IntArray> = if (spec.orthogonal) ORTH_L else DIAG_L
    private val DIAG_L = DIAG.toList()
    private val ORTH_L = ORTH.toList()

    // Direction lists are fixed per (geometry, side, rule), so they are built once and reused.
    private val ORTH_MAN = Side.values().associateWith { s -> listOf(intArrayOf(s.forward, 0), intArrayOf(0, 1), intArrayOf(0, -1)) }
    private val DIAG_FWD = Side.values().associateWith { s -> DIAG.filter { it[0] == s.forward } }

    private fun manMoveDirs(spec: RulesSpec, side: Side): List<IntArray> =
        if (spec.orthogonal) ORTH_MAN.getValue(side) else DIAG_FWD.getValue(side)

    private fun manCaptureDirs(spec: RulesSpec, side: Side): List<IntArray> = when {
        spec.orthogonal -> ORTH_MAN.getValue(side)
        spec.menCaptureBackward -> DIAG_L
        else -> DIAG_FWD.getValue(side)
    }

    /** All legal moves for the side to move. [huffing] enables the optional traditional huffing rule. */
    fun legalMoves(pos: Position, huffing: Boolean = false): List<Move> {
        val captures = filterByPriority(pos.spec, allCaptures(pos))
        if (captures.isEmpty()) return quietMoves(pos)
        if (huffing && huffAllowsSkipping(pos.spec, captures)) return captures + quietMoves(pos)
        return captures
    }

    /** Damii huffing only covers a missed king capture; other variants allow skipping any capture. */
    private fun huffAllowsSkipping(spec: RulesSpec, captures: List<Move>) = when (spec.huffRule) {
        HuffRule.NONE -> false
        HuffRule.ANY_PIECE -> true
        HuffRule.KINGS_ONLY -> captures.all { it.byKing }
    }

    /** The piece forfeited when [move] skips an available capture under huffing, or null. */
    fun huffedSquare(before: Position, move: Move, huffing: Boolean): Int? {
        if (!huffing || move.isCapture || before.spec.huffRule == HuffRule.NONE) return null
        val captures = filterByPriority(before.spec, allCaptures(before))
        if (captures.isEmpty()) return null
        val offender = captures.maxByOrNull { it.captures.size }!!.from
        return if (offender == move.from) move.to else offender
    }

    fun quietMoves(pos: Position): List<Move> {
        val spec = pos.spec
        val side = pos.sideToMove
        val out = ArrayList<Move>()
        for (sq in 0 until spec.squares) {
            val v = pos.cells[sq]
            if (v == 0 || Piece.side(v) != side) continue
            val king = Piece.isKing(v)
            val r = spec.row(sq); val c = spec.col(sq)
            val dirs = if (king) kingDirs(spec) else manMoveDirs(spec, side)
            for (d in dirs) {
                var rr = r + d[0]; var cc = c + d[1]
                while (spec.onBoard(rr, cc) && pos.cells[spec.sq(rr, cc)] == 0 && spec.isPlayable(rr, cc)) {
                    val to = spec.sq(rr, cc)
                    val promotes = !king && rr == spec.promotionRow(side)
                    out += Move(sq, intArrayOf(to), IntArray(0), BooleanArray(0), king, promotes)
                    if (!(king && spec.flyingKings)) break
                    rr += d[0]; cc += d[1]
                }
            }
        }
        return out
    }

    /** Every complete capture sequence, before capture-priority rules are applied. */
    fun allCaptures(pos: Position): List<Move> {
        val spec = pos.spec
        val side = pos.sideToMove
        val result = LinkedHashSet<Move>()
        val board = pos.cells.copyOf()
        val dead = BooleanArray(spec.squares)
        for (sq in 0 until spec.squares) {
            val v = board[sq]
            if (v == 0 || Piece.side(v) != side) continue
            val search = CaptureSearch(spec, side, board, dead, sq, Piece.isKing(v), result)
            board[sq] = 0
            search.run()
            board[sq] = v
        }
        return result.toList()
    }

    fun filterByPriority(spec: RulesSpec, caps: List<Move>): List<Move> {
        if (caps.size <= 1) return caps
        return when (spec.captureRule) {
            CaptureRule.FREE -> caps
            CaptureRule.MAX_PIECES -> keepMax(caps) { it.captures.size }
            CaptureRule.MAX_PIECES_THEN_KINGS -> keepMax(keepMax(caps) { it.captures.size }) { it.kingsCaptured }
            CaptureRule.KING_FIRST -> if (caps.any { it.byKing }) caps.filter { it.byKing } else caps
            CaptureRule.ITALIAN -> {
                var c = keepMax(caps) { it.captures.size }
                if (c.any { it.byKing }) c = c.filter { it.byKing }
                c = keepMax(c) { it.kingsCaptured }
                keepMax(c) { -it.firstKingIndex }
            }
        }
    }

    private inline fun keepMax(list: List<Move>, crossinline f: (Move) -> Int): List<Move> {
        val best = list.maxOf { f(it) }
        return list.filter { f(it) == best }
    }

    private class CaptureSearch(
        val spec: RulesSpec,
        val side: Side,
        val board: IntArray,
        val dead: BooleanArray,
        val from: Int,
        val startKing: Boolean,
        val out: MutableCollection<Move>,
    ) {
        private val path = ArrayList<Int>()
        private val caps = ArrayList<Int>()
        private val capKings = ArrayList<Boolean>()

        fun run() {
            search(from, startKing, 0, 0)
        }

        private fun dirsFor(isKing: Boolean): List<IntArray> =
            if (isKing) kingDirs(spec) else manCaptureDirs(spec, side)

        /** Returns true when at least one capture is possible from [cur]. */
        private fun search(cur: Int, isKing: Boolean, lastDr: Int, lastDc: Int): Boolean {
            var any = false
            val r = spec.row(cur); val c = spec.col(cur)
            for (d in dirsFor(isKing)) {
                val dr = d[0]; val dc = d[1]
                if (spec.no180Turn && caps.isNotEmpty() && dr == -lastDr && dc == -lastDc) continue
                var mid = -1
                val landings = ArrayList<Int>(4)
                if (!isKing || !spec.flyingKings) {
                    val r1 = r + dr; val c1 = c + dc; val r2 = r + 2 * dr; val c2 = c + 2 * dc
                    if (!spec.onBoard(r2, c2)) continue
                    val m = spec.sq(r1, c1)
                    val v = board[m]
                    if (v == 0 || Piece.side(v) == side || dead[m]) continue
                    if (!isKing && !spec.menCaptureKings && Piece.isKing(v)) continue
                    val land = spec.sq(r2, c2)
                    if (board[land] != 0 || !spec.isPlayable(r2, c2)) continue
                    mid = m; landings += land
                } else {
                    var rr = r + dr; var cc = c + dc
                    while (spec.onBoard(rr, cc) && board[spec.sq(rr, cc)] == 0) { rr += dr; cc += dc }
                    if (!spec.onBoard(rr, cc)) continue
                    val m = spec.sq(rr, cc)
                    val v = board[m]
                    if (Piece.side(v) == side || dead[m]) continue
                    rr += dr; cc += dc
                    while (spec.onBoard(rr, cc) && board[spec.sq(rr, cc)] == 0) {
                        landings += spec.sq(rr, cc)
                        if (spec.kingLandsDirectlyBehind) break
                        rr += dr; cc += dc
                    }
                    if (landings.isEmpty()) continue
                    mid = m
                }
                any = true
                val capturedIsKing = Piece.isKing(board[mid])
                val terminal = ArrayList<Move>()
                var anyContinues = false
                for (land in landings) {
                    val saved = board[mid]
                    if (spec.immediateRemoval) board[mid] = 0 else dead[mid] = true
                    path += land; caps += mid; capKings += capturedIsKing

                    var nowKing = isKing
                    var stop = false
                    if (!isKing && spec.row(land) == spec.promotionRow(side)) {
                        when (spec.promotionRule) {
                            PromotionRule.STOP_AND_CROWN -> stop = true
                            PromotionRule.CONTINUE_AS_KING -> nowKing = true
                            PromotionRule.CROWN_ONLY_IF_ENDS -> {}
                        }
                    }
                    val continues = !stop && search(land, nowKing, dr, dc)
                    if (continues) anyContinues = true else terminal += record(land, nowKing)

                    path.removeAt(path.size - 1); caps.removeAt(caps.size - 1); capKings.removeAt(capKings.size - 1)
                    if (spec.immediateRemoval) board[mid] = saved else dead[mid] = false
                }
                // A flying king must land where it can keep capturing, if any such square exists.
                if (!anyContinues) out.addAll(terminal)
            }
            return any
        }

        private fun record(last: Int, kingAtEnd: Boolean): Move {
            val promotes = !startKing && (kingAtEnd || spec.row(last) == spec.promotionRow(side))
            return Move(
                from, path.toIntArray(), caps.toIntArray(), capKings.toBooleanArray(),
                byKing = startKing, promotes = promotes,
            )
        }
    }

    /** Returns a new position with [move] applied and the turn passed. */
    fun apply(pos: Position, move: Move): Position {
        val next = pos.copy()
        applyInPlace(next, move)
        return next
    }

    fun applyInPlace(pos: Position, move: Move) {
        val piece = pos.cells[move.from]
        pos.cells[move.from] = 0
        for (c in move.captures) pos.cells[c] = 0
        val side = Piece.side(piece) ?: pos.sideToMove
        pos.cells[move.to] = if (move.promotes) Piece.king(side) else piece
        pos.sideToMove = pos.sideToMove.opponent
    }
}
