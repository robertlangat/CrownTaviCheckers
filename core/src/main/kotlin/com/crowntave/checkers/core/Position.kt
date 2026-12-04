package com.crowntave.checkers.core

import kotlin.math.abs

/** Piece codes stored in [Position.cells]. Positive = LIGHT, negative = DARK, 2 = king. */
object Piece {
    const val EMPTY = 0
    const val LIGHT_MAN = 1
    const val LIGHT_KING = 2
    const val DARK_MAN = -1
    const val DARK_KING = -2

    fun side(code: Int): Side? = when {
        code > 0 -> Side.LIGHT
        code < 0 -> Side.DARK
        else -> null
    }

    fun isKing(code: Int) = abs(code) == 2
    fun man(side: Side) = side.sign
    fun king(side: Side) = 2 * side.sign
}

/** A board position: piece placement plus the side to move. Mutable for fast search; copy before sharing. */
class Position(val spec: RulesSpec, val cells: IntArray, var sideToMove: Side) {

    fun copy() = Position(spec, cells.copyOf(), sideToMove)

    operator fun get(sq: Int) = cells[sq]

    fun count(side: Side): Int = cells.count { it != 0 && Piece.side(it) == side }
    fun kings(side: Side): Int = cells.count { it == Piece.king(side) }
    fun men(side: Side): Int = cells.count { it == Piece.man(side) }

    /** Stable key for repetition detection. */
    fun key(): String {
        val sb = StringBuilder(cells.size + 1)
        sb.append(if (sideToMove == Side.LIGHT) 'w' else 'b')
        for (c in cells) sb.append(
            when (c) {
                Piece.LIGHT_MAN -> 'l'; Piece.LIGHT_KING -> 'L'
                Piece.DARK_MAN -> 'd'; Piece.DARK_KING -> 'D'
                else -> '.'
            }
        )
        return sb.toString()
    }

    override fun equals(other: Any?) =
        other is Position && other.spec.id == spec.id && other.sideToMove == sideToMove && other.cells.contentEquals(cells)

    override fun hashCode() = cells.contentHashCode() * 31 + sideToMove.hashCode()

    /** Human-readable board, top row first (row size-1). */
    override fun toString(): String {
        val sb = StringBuilder()
        for (r in spec.size - 1 downTo 0) {
            for (c in 0 until spec.size) {
                val v = cells[spec.sq(r, c)]
                sb.append(
                    when (v) {
                        Piece.LIGHT_MAN -> 'w'; Piece.LIGHT_KING -> 'W'
                        Piece.DARK_MAN -> 'b'; Piece.DARK_KING -> 'B'
                        else -> if (spec.isPlayable(r, c)) '.' else ' '
                    }
                )
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    companion object {
        fun initial(spec: RulesSpec): Position {
            val cells = IntArray(spec.squares)
            val n = spec.size
            if (spec.orthogonal) {
                // Turkish: rows 1-2 for LIGHT, rows n-3..n-2 for DARK; back rows empty.
                for (c in 0 until n) {
                    cells[spec.sq(1, c)] = Piece.LIGHT_MAN; cells[spec.sq(2, c)] = Piece.LIGHT_MAN
                    cells[spec.sq(n - 2, c)] = Piece.DARK_MAN; cells[spec.sq(n - 3, c)] = Piece.DARK_MAN
                }
            } else {
                for (r in 0 until spec.menRows) for (c in 0 until n) {
                    if (spec.isPlayable(r, c)) cells[spec.sq(r, c)] = Piece.LIGHT_MAN
                }
                for (r in n - spec.menRows until n) for (c in 0 until n) {
                    if (spec.isPlayable(r, c)) cells[spec.sq(r, c)] = Piece.DARK_MAN
                }
            }
            return Position(spec, cells, spec.firstMover)
        }

        /**
         * Builds a position from a diagram, top row first. 'w'/'W' light man/king, 'b'/'B' dark man/king,
         * any other character is empty. Lines must be exactly spec.size long (spaces allowed).
         */
        fun parse(spec: RulesSpec, diagram: String, toMove: Side): Position {
            val lines = diagram.trimIndent().lines().filter { it.isNotEmpty() }
            require(lines.size == spec.size) { "Expected ${spec.size} rows, got ${lines.size}" }
            val cells = IntArray(spec.squares)
            lines.forEachIndexed { i, line ->
                val r = spec.size - 1 - i
                require(line.length == spec.size) { "Row $i length ${line.length} != ${spec.size}: '$line'" }
                line.forEachIndexed { c, ch ->
                    val v = when (ch) {
                        'w' -> Piece.LIGHT_MAN; 'W' -> Piece.LIGHT_KING
                        'b' -> Piece.DARK_MAN; 'B' -> Piece.DARK_KING
                        else -> Piece.EMPTY
                    }
                    if (v != 0) require(spec.isPlayable(r, c)) { "Piece on unplayable square r=$r c=$c" }
                    cells[spec.sq(r, c)] = v
                }
            }
            return Position(spec, cells, toMove)
        }
    }
}

/**
 * One complete move. [path] lists every landing square in order (one entry for a simple move).
 * [captures] lists the captured squares in the order they were jumped.
 */
class Move(
    val from: Int,
    val path: IntArray,
    val captures: IntArray,
    val capturedKings: BooleanArray,
    val byKing: Boolean,
    val promotes: Boolean,
) {
    val to: Int get() = path[path.size - 1]
    val isCapture: Boolean get() = captures.isNotEmpty()
    val kingsCaptured: Int get() = capturedKings.count { it }
    val firstKingIndex: Int get() = capturedKings.indexOfFirst { it }.let { if (it < 0) Int.MAX_VALUE else it }

    fun samePath(other: Move) = from == other.from && path.contentEquals(other.path)

    /** Squares in the order the player taps them: origin then each landing. */
    fun taps(): List<Int> = listOf(from) + path.toList()

    override fun equals(other: Any?) = other is Move && samePath(other)
    override fun hashCode() = from * 31 + path.contentHashCode()

    fun notation(spec: RulesSpec): String {
        val sep = if (isCapture) "x" else "-"
        return (listOf(from) + path.toList()).joinToString(sep) { squareName(spec, it) }
    }

    override fun toString() = "Move(${from}->${path.joinToString(",")} x[${captures.joinToString(",")}])"

    companion object {
        fun squareName(spec: RulesSpec, sq: Int): String {
            val file = 'a' + spec.col(sq)
            return "$file${spec.row(sq) + 1}"
        }
    }
}
