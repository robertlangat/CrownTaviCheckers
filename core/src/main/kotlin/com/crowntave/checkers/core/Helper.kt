package com.crowntave.checkers.core

/** Plain-language explanations for the in-game Helper. Never changes the match. */
object Helper {

    fun explain(match: Match): String {
        val spec = match.spec
        match.result?.let { return "Game over: ${it.reason}." }
        val moves = match.legalMoves()
        if (match.partial.size >= 2) {
            val jumped = match.partial.size - 1
            return "Keep jumping: you have captured $jumped so far and must continue. " +
                "Tap a highlighted square to make the next jump."
        }
        val captures = moves.filter { it.isCapture }
        if (captures.isEmpty()) return "No capture is available. Move any highlighted piece one step " +
            (if (spec.orthogonal) "forward or sideways." else "diagonally forward.") +
            if (spec.flyingKings) " Kings may slide any distance." else ""

        val all = MoveGenerator.allCaptures(match.position)
        val reason = StringBuilder("A capture is available, so you must capture")
        if (moves.any { !it.isCapture }) {
            reason.append(" — huffing is on, so skipping it costs you the piece that could have captured")
        }
        reason.append(". ")
        when (spec.captureRule) {
            CaptureRule.FREE -> reason.append(
                "${spec.shortName} rules let you choose any capture, but once you start you must finish every jump in it."
            )
            CaptureRule.MAX_PIECES -> {
                val max = captures.maxOf { it.captures.size }
                reason.append("${spec.shortName} rules require the sequence that takes the most pieces ($max).")
                if (all.size > captures.size) reason.append(" Shorter captures are not allowed.")
            }
            CaptureRule.MAX_PIECES_THEN_KINGS -> reason.append(
                "Spanish rules: take the most pieces; if tied, take the most kings."
            )
            CaptureRule.ITALIAN -> reason.append(
                "Italian rules: take the most pieces; if tied, capture with a king; then take the most kings; " +
                    "then the sequence that meets a king first. Men cannot capture kings."
            )
            CaptureRule.KING_FIRST -> reason.append(
                if (captures.all { it.byKing } && all.any { !it.byKing }) "Czech rules: when a king can capture, a king must capture."
                else "Czech rules: choose any capture, but a king capture comes first when one exists."
            )
        }
        val longest = captures.maxOf { it.captures.size }
        if (longest > 1) reason.append(" The longest available jump takes $longest pieces.")
        return reason.toString()
    }

    /** A suggested move from a mid-strength search, or null when nothing can be suggested. */
    fun suggest(match: Match, isCancelled: () -> Boolean = { false }): Move? {
        if (match.result != null) return null
        val partial = match.partial
        val candidates = match.movesMatchingPartial()
        if (candidates.isEmpty()) return null
        if (candidates.size == 1 || partial.isNotEmpty()) {
            if (partial.isNotEmpty()) {
                val ai = ComputerPlayer(match.config.huffing)
                val best = candidates.maxByOrNull { m ->
                    -ai.evaluate(MoveGenerator.apply(match.position, m))
                }
                return best
            }
            return candidates[0]
        }
        return ComputerPlayer(match.config.huffing, kotlin.random.Random(7))
            .chooseMove(match.position, 7, isCancelled)?.move
    }
}
