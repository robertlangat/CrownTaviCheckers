package com.crowntave.checkers.core

/**
 * Compact text save format. A match is stored as its configuration, the taps of every committed
 * move and the taps of any unfinished multi-jump. Replaying reproduces the exact board, turn,
 * history and every draw-rule counter.
 *
 * ```
 * crowntave-save 1
 * variant=RUSSIAN
 * mode=VS_COMPUTER
 * human=LIGHT
 * level=5
 * huffing=0
 * moves=21-17;9-13;...      (squares separated by '-', moves by ';')
 * partial=26-17             (empty when no jump is in progress)
 * result=                   (only informative: recomputed on load)
 * ```
 */
object SaveCodec {
    private const val HEADER = "crowntave-save 1"

    fun encode(match: Match): String = buildString {
        appendLine(HEADER)
        appendLine("variant=${match.config.variant.name}")
        appendLine("mode=${match.config.mode.name}")
        appendLine("human=${match.config.humanSide.name}")
        appendLine("level=${match.config.level}")
        appendLine("huffing=${if (match.config.huffing) 1 else 0}")
        appendLine("moves=" + match.moves.joinToString(";") { m -> m.taps().joinToString("-") })
        appendLine("partial=" + match.partial.joinToString("-"))
        appendLine("result=" + (match.result?.kind?.name ?: ""))
    }

    fun decode(text: String): Match? = runCatching {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != HEADER) return null
        val map = lines.drop(1).mapNotNull { line ->
            val i = line.indexOf('=')
            if (i <= 0) null else line.substring(0, i) to line.substring(i + 1)
        }.toMap()
        val config = MatchConfig(
            variant = VariantId.valueOf(map.getValue("variant")),
            mode = GameMode.valueOf(map.getValue("mode")),
            humanSide = Side.valueOf(map["human"] ?: "LIGHT"),
            level = (map["level"] ?: "3").toInt().coerceIn(1, 10),
            huffing = map["huffing"] == "1",
        )
        val moves = (map["moves"] ?: "").split(';').filter { it.isNotBlank() }.map { mv ->
            mv.split('-').map { it.toInt() }
        }
        val partial = (map["partial"] ?: "").split('-').filter { it.isNotBlank() }.map { it.toInt() }
        Match.replay(config, moves, partial)
    }.getOrNull()
}
