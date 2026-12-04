package com.crowntave.checkers.core

/**
 * A small board example in the rules guide. The expectations are checked by unit tests against the
 * real move generator, so the guide can never drift from what the game enforces.
 */
data class RuleExample(
    val title: String,
    val variant: VariantId,
    /** Top row first; 'w'/'W' light man/king, 'b'/'B' dark man/king, '.' empty. */
    val diagram: String,
    val toMove: Side,
    val caption: String,
    /** Exact set of legal moves in coordinate notation (a1 = bottom-left, Light's side). */
    val expectedMoves: Set<String>,
) {
    val spec: RulesSpec get() = Variants.get(variant)
    fun position(): Position = Position.parse(spec, diagram, toMove)
}

data class GuideSection(val heading: String, val body: String)

data class VariantGuide(
    val variant: VariantId,
    val summary: String,
    val sections: List<GuideSection>,
    val examples: List<RuleExample>,
    val sources: List<String>,
) {
    val spec: RulesSpec get() = Variants.get(variant)

    /** Text used by the guide's search box. */
    fun searchableText(): String = buildString {
        append(spec.displayName).append(' ').append(summary).append(' ')
        sections.forEach { append(it.heading).append(' ').append(it.body).append(' ') }
        examples.forEach { append(it.title).append(' ').append(it.caption).append(' ') }
        spec.unresolvedNotes.forEach { append(it).append(' ') }
    }

    fun matches(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        val text = searchableText()
        return q.split(Regex("\\s+")).all { text.contains(it, ignoreCase = true) }
    }
}

object RulesGuide {
    private const val FMJD_GUIDE =
        "FMJD – A Guide to Checkers Families and Rules (S. Ratrout, 2018): https://www.fmjd.org/downloads/variants/Checkers_families_and_rules_28-9-2018.pdf"

    // ---- Shared diagrams (8x8, a1 dark) ----
    private const val MAJORITY_8 = """
........
........
........
....b...
.......w
..b...b.
.w......
........"""

    private const val FLYING_8 = """
........
........
........
........
...b....
........
........
W......."""

    private const val CROWN_IN_CAPTURE_8 = """
........
..b.....
.w...b..
........
........
........
........
........"""

    private const val CZECH_KING_FIRST = """
........
........
........
........
.....b..
..b.w...
........
W......."""

    // ---- Spanish / Italian diagrams (8x8, a1 light) ----
    private const val QUALITY_8 = """
........
........
........
........
........
.B...b..
w...w...
........"""

    private const val KING_CAPTURES_FIRST_8 = """
........
........
........
........
........
.b...b..
W...w...
........"""

    // ---- Turkish ----
    private const val TURKISH_SIDEWAYS = """
........
........
........
...b....
...wb...
...b....
........
........"""

    // ---- 10x10 ----
    private const val MAJORITY_10_DARK_CORNER = """
..........
..........
..........
..........
..........
....b.....
.......w..
..b...b...
.w........
.........."""

    private const val MAJORITY_10_LIGHT_CORNER = """
..........
..........
..........
..........
..........
.....b....
..w.......
...b...b..
........w.
.........."""

    val examples: List<RuleExample> = listOf(
        RuleExample(
            "Free choice of capture", VariantId.AMERICAN, MAJORITY_8, Side.LIGHT,
            "Men capture forwards only, so b2 is the only piece that can capture. It must finish the double jump.",
            setOf("b2xd4xf6"),
        ),
        RuleExample(
            "Men capture backwards", VariantId.RUSSIAN, MAJORITY_8, Side.LIGHT,
            "The same position under Russian rules: h4 may also capture backwards, and either capture may be chosen.",
            setOf("b2xd4xf6", "h4xf2"),
        ),
        RuleExample(
            "Majority capture", VariantId.BRAZILIAN, MAJORITY_8, Side.LIGHT,
            "Brazilian rules force the sequence that takes the most pieces, so the single capture h4xf2 is illegal.",
            setOf("b2xd4xf6"),
        ),
        RuleExample(
            "Any capture, finished completely", VariantId.POOL, MAJORITY_8, Side.LIGHT,
            "Pool checkers allows either capture, but the chosen sequence must be completed.",
            setOf("b2xd4xf6", "h4xf2"),
        ),
        RuleExample(
            "Flying king", VariantId.RUSSIAN, FLYING_8, Side.LIGHT,
            "A Russian king captures from a distance and may land on any free square beyond the captured man.",
            setOf("a1xe5", "a1xf6", "a1xg7", "a1xh8"),
        ),
        RuleExample(
            "Short king", VariantId.AMERICAN, FLYING_8, Side.LIGHT,
            "An American king moves one square at a time, so the distant man on d4 cannot be captured.",
            setOf("a1-b2"),
        ),
        RuleExample(
            "King stops right behind", VariantId.THAI, FLYING_8, Side.LIGHT,
            "A Thai king captures from a distance but must land on the square directly behind the captured piece.",
            setOf("a1xe5"),
        ),
        RuleExample(
            "Crowned mid-capture, keeps going", VariantId.RUSSIAN, CROWN_IN_CAPTURE_8, Side.LIGHT,
            "Reaching d8 crowns the man at once, and it continues capturing as a flying king.",
            setOf("b6xd8xg5", "b6xd8xh4"),
        ),
        RuleExample(
            "Crowned only at the end", VariantId.BRAZILIAN, CROWN_IN_CAPTURE_8, Side.LIGHT,
            "Under Brazilian rules the man stays a man while it captures; f6 is out of a man's reach, so it stops on d8 and is crowned.",
            setOf("b6xd8"),
        ),
        RuleExample(
            "Crowning ends the move", VariantId.CZECH, CROWN_IN_CAPTURE_8, Side.LIGHT,
            "In Czech checkers a man that reaches the far row is crowned and the move ends.",
            setOf("b6xd8"),
        ),
        RuleExample(
            "A king must capture first", VariantId.CZECH, CZECH_KING_FIRST, Side.LIGHT,
            "Both the king on a1 and the man on e3 can capture. Czech rules require the king, which must also land on e5 so it can keep capturing.",
            setOf("a1xe5xg3", "a1xe5xh2"),
        ),
        RuleExample(
            "Quality rule", VariantId.SPANISH, QUALITY_8, Side.LIGHT,
            "Both captures take one piece. Spanish rules then require taking the king on b3.",
            setOf("a2xc4"),
        ),
        RuleExample(
            "Men cannot capture kings", VariantId.ITALIAN, QUALITY_8, Side.LIGHT,
            "The same position in Italian checkers: a man may not jump a king, so only e2xg4 is legal.",
            setOf("e2xg4"),
        ),
        RuleExample(
            "Capture with the king", VariantId.ITALIAN, KING_CAPTURES_FIRST_8, Side.LIGHT,
            "Both captures take one man. Italian rules make the king capture.",
            setOf("a2xc4"),
        ),
        RuleExample(
            "Flying king takes the most", VariantId.SPANISH, KING_CAPTURES_FIRST_8, Side.LIGHT,
            "The same position in Spanish checkers: the flying king can land on d5 and go on to take f3 as well, so the two-piece capture is compulsory.",
            setOf("a2xd5xg2", "a2xd5xh1"),
        ),
        RuleExample(
            "Orthogonal captures", VariantId.TURKISH, TURKISH_SIDEWAYS, Side.LIGHT,
            "Turkish men capture forwards or sideways along files and ranks, never backwards (d3 is safe).",
            setOf("d4xd6", "d4xf4"),
        ),
        RuleExample(
            "Majority capture on 10×10", VariantId.INTERNATIONAL, MAJORITY_10_DARK_CORNER, Side.LIGHT,
            "International rules force the capture of the most pieces.",
            setOf("b2xd4xf6"),
        ),
        RuleExample(
            "Free choice on 10×10", VariantId.GHANAIAN, MAJORITY_10_LIGHT_CORNER, Side.LIGHT,
            "Damii lets you choose any capture, provided you complete it. Note the mirrored board (a1 is light).",
            setOf("i2xg4xe6", "c4xe2"),
        ),
        RuleExample(
            "Free choice on 10×10", VariantId.NIGERIAN, MAJORITY_10_LIGHT_CORNER, Side.LIGHT,
            "Nigerian Drafts also allows any complete capture sequence.",
            setOf("i2xg4xe6", "c4xe2"),
        ),
    )

    private fun ex(v: VariantId) = examples.filter { it.variant == v }

    val guides: List<VariantGuide> = listOf(
        VariantGuide(
            VariantId.AMERICAN,
            "8×8, 12 men each, Dark moves first. Short kings, men capture forwards only, any capture may be chosen.",
            listOf(
                GuideSection("Board", "Dark squares of an 8×8 board, with a dark square in each player's lower-left corner. Each side has 12 men on its first three rows. Dark (Black) moves first."),
                GuideSection("Men", "Move one square diagonally forwards. Capture by jumping an adjacent enemy piece diagonally forwards. Men may capture kings."),
                GuideSection("Kings", "Move and capture one square diagonally in any direction (no flying)."),
                GuideSection("Captures", "Capturing is compulsory. You may choose any capture sequence, but you must finish every jump in it. Jumped pieces are removed after the move."),
                GuideSection("Promotion", "A man reaching the far row is crowned and the move ends, even if more jumps would be possible."),
                GuideSection("End of game", "You win when your opponent has no pieces or no legal move. Draws: threefold repetition, or 40 moves each without a capture or a man move."),
            ),
            ex(VariantId.AMERICAN),
            listOf("Wikipedia – English draughts (WCDF/ACF rules): https://en.wikipedia.org/wiki/English_draughts", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.RUSSIAN,
            "8×8, 12 men each, White moves first. Flying kings, men capture backwards, free choice, crowning mid-capture.",
            listOf(
                GuideSection("Board", "Dark squares of an 8×8 board, a1 dark. 12 men each on the first three rows. Light (White) moves first."),
                GuideSection("Men", "Move one square diagonally forwards. Capture forwards and backwards."),
                GuideSection("Kings", "Flying: move any distance diagonally and capture a piece any distance away, landing on any free square beyond it."),
                GuideSection("Captures", "Compulsory, with free choice between sequences. You cannot jump the same piece twice; captured pieces are removed when the move ends (Turkish strike). A flying king that can keep capturing must land where it can."),
                GuideSection("Promotion", "A man that reaches the far row during a capture becomes a king at once and continues capturing as a king."),
                GuideSection("End of game", "Win by capturing or blocking every enemy piece. Draws: threefold repetition; 15 moves each with only kings moving and no capture; three or more kings against a lone king that survives 15 moves."),
            ),
            ex(VariantId.RUSSIAN),
            listOf("Wikipedia – Russian draughts: https://en.wikipedia.org/wiki/Russian_draughts", "MindSports – Russian draughts: https://mindsports.nl/index.php/the-pit/594-russian-draughts", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.BRAZILIAN,
            "International rules on an 8×8 board: flying kings, backward captures and compulsory majority capture.",
            listOf(
                GuideSection("Board", "8×8, a1 dark, 12 men each. Light moves first."),
                GuideSection("Men", "Move diagonally forwards; capture forwards and backwards."),
                GuideSection("Kings", "Flying kings."),
                GuideSection("Captures", "You must take the greatest number of pieces. Kings and men count the same."),
                GuideSection("Promotion", "A man is crowned only if its move ends on the far row. Passing through it during a capture does not crown it."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces. Draws: threefold repetition; 25 moves each with only kings and no capture; a lone king holding out 16 moves against up to three pieces including a king."),
            ),
            ex(VariantId.BRAZILIAN),
            listOf("Wikipedia – Brazilian draughts: https://en.wikipedia.org/wiki/Brazilian_draughts", "FMJD – Official rules of draughts-64: https://www.fmjd.org/downloads/64cb/Official_Rules_of_the_game_in_64_classic_draughts.pdf", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.INTERNATIONAL,
            "10×10, 20 men each, flying kings, backward captures and compulsory majority capture.",
            listOf(
                GuideSection("Board", "Dark squares of a 10×10 board, a1 dark. 20 men each on the first four rows. Light (White) moves first."),
                GuideSection("Men", "Move one square diagonally forwards; capture forwards and backwards."),
                GuideSection("Kings", "Flying kings move and capture over any distance."),
                GuideSection("Captures", "You must take the most pieces possible; kings and men count equally. Pieces are removed after the move and may not be jumped twice."),
                GuideSection("Promotion", "Only when the move ends on the far row."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces. Draws: threefold repetition; 25 moves each with only kings and no capture; lone king endings (16 moves)."),
            ),
            ex(VariantId.INTERNATIONAL),
            listOf("FMJD – Official rules: https://www.fmjd.org", "PlayStrategy – International (FMJD rules): https://playstrategy.org/variant/international", "Wikipedia – International draughts: https://en.wikipedia.org/wiki/International_draughts"),
        ),
        VariantGuide(
            VariantId.SPANISH,
            "8×8 on the mirrored board, flying kings, men capture forwards only, maximum then quality capture.",
            listOf(
                GuideSection("Board", "8×8 with a light square at each player's lower-left (mirrored board). 12 men each. Light moves first."),
                GuideSection("Men", "Move and capture diagonally forwards only."),
                GuideSection("Kings", "Flying kings."),
                GuideSection("Captures", "Quantity rule: take the most pieces. Quality rule: if tied, take the most kings."),
                GuideSection("Promotion", "A man reaching the far row is crowned and the move ends."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces. Draws: threefold repetition; 20 king moves each without capture; three kings failing to beat one king in 13 moves."),
            ),
            ex(VariantId.SPANISH),
            listOf("Ludoteka – Spanish draughts rules: https://ludoteka.com/games/spanish-draughts/rules", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.ITALIAN,
            "8×8 mirrored board, short kings, men cannot capture kings, detailed capture priorities.",
            listOf(
                GuideSection("Board", "8×8 with a light square at each player's lower-left. 12 men each. Light moves first."),
                GuideSection("Men", "Move and capture diagonally forwards only. A man may never capture a king."),
                GuideSection("Kings", "Move and capture one square diagonally in any direction."),
                GuideSection("Captures", "In order: 1) take the most pieces; 2) if equal, capture with a king rather than a man; 3) take the most kings; 4) take the sequence that meets a king first. Otherwise choose freely."),
                GuideSection("Promotion", "A man reaching the far row is crowned and the move ends."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces. Draws: threefold repetition; 40 moves each without a capture or a man move."),
            ),
            ex(VariantId.ITALIAN),
            listOf("Wikipedia – Italian draughts: https://en.wikipedia.org/wiki/Italian_draughts", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.THAI,
            "8×8, only 8 men each, kings fly but stop right behind each captured piece; captured pieces vanish at once.",
            listOf(
                GuideSection("Board", "8×8, a1 dark. 8 men each on the first two rows. Dark moves first."),
                GuideSection("Men", "Move and capture diagonally forwards only."),
                GuideSection("Kings", "Move any distance diagonally. When capturing, a king jumps a piece at any distance but must land on the square directly behind it, and may then turn, even back the way it came."),
                GuideSection("Captures", "Compulsory with free choice of sequence. Captured pieces are removed immediately as they are jumped."),
                GuideSection("Promotion", "A man reaching the far row is crowned and the move ends."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces. Draws: threefold repetition; 25 king moves each without capture."),
            ),
            ex(VariantId.THAI),
            listOf("MindSports – Thai checkers: https://mindsports.nl/index.php/arena/draughts/500-thai-checkers", "Jocly – Thai draughts rules: https://unpkg.com/jocly@0.9.13/dist/browser/games/checkers/rules-thai-draughts.html", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.TURKISH,
            "8×8, all squares, 16 men each; moves and captures are orthogonal; majority capture; flying rook-like kings.",
            listOf(
                GuideSection("Board", "All 64 squares are used. 16 men each on the second and third rows; the back rows start empty. Light moves first."),
                GuideSection("Men", "Move one square forwards or sideways (never backwards or diagonally) and capture the same way by jumping."),
                GuideSection("Kings", "Move any distance along a rank or file, and capture a piece any distance away, landing on any free square beyond."),
                GuideSection("Captures", "Compulsory; you must take the most pieces (kings and men count equally). Captured pieces are removed at once, and a 180° turn between two jumps is not allowed."),
                GuideSection("Promotion", "A man that reaches the last row during a capture keeps capturing as a man and is crowned when the move ends."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces. Draws: threefold repetition; 16 king moves each without capture; one piece each (unless the player to move can capture)."),
            ),
            ex(VariantId.TURKISH),
            listOf("Ludoteka – Turkish draughts rules: https://www.ludoteka.com/games/turkish-draughts/rules", "Wikipedia – Turkish draughts: https://en.wikipedia.org/wiki/Turkish_draughts", "Türkiye Dama Federasyonu rules (Turkish): http://www.turkdamasi.org.tr", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.CZECH,
            "8×8, flying kings, men capture forwards only; a king must capture when it can.",
            listOf(
                GuideSection("Board", "8×8, a1 dark, 12 men each. Light moves first."),
                GuideSection("Men", "Move and capture diagonally forwards only. Men may capture kings."),
                GuideSection("Kings", "Flying kings."),
                GuideSection("Captures", "Compulsory. If a king can capture, you must capture with a king; otherwise any sequence, completed in full."),
                GuideSection("Promotion", "A man reaching the far row is crowned and the move ends."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces. Draws: threefold repetition; 15 king moves each without capture."),
            ),
            ex(VariantId.CZECH),
            listOf("Wikipedia – Czech draughts: https://en.wikipedia.org/wiki/Czech_draughts", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.POOL,
            "8×8 American Pool: flying kings, backward captures, free choice; crowned only when the move ends on the king row.",
            listOf(
                GuideSection("Board", "8×8, a1 dark, 12 men each. Dark moves first."),
                GuideSection("Men", "Move diagonally forwards; capture forwards and backwards."),
                GuideSection("Kings", "Flying kings."),
                GuideSection("Captures", "Compulsory with free choice of sequence; pieces are removed when the move ends and cannot be jumped twice."),
                GuideSection("Promotion", "A man passing through the king row while it still has jumps to make continues as a man; it is crowned only if the move ends there."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces. Draws: threefold repetition; 25 king moves each without a capture or man move; lone king holding out 13 moves."),
            ),
            ex(VariantId.POOL),
            listOf("APCA rulebook (via RulesPal): https://rulespal.com/pool-checkers/rulebook", "Ludoteka – Pool checkers: https://www.ludoteka.com/pool_checkers.html", FMJD_GUIDE),
        ),
        VariantGuide(
            VariantId.GHANAIAN,
            "10×10 mirrored board, flying kings, backward captures, free choice; a single remaining piece loses.",
            listOf(
                GuideSection("Board", "10×10 with a light square at each player's lower-left. 20 men each on the first four rows. Light moves first."),
                GuideSection("Men", "Move diagonally forwards; capture forwards and backwards."),
                GuideSection("Kings", "Flying kings."),
                GuideSection("Captures", "Any sequence may be chosen, but every capture in it must be made. Captures are compulsory unless the optional huffing rule is on."),
                GuideSection("Huffing (optional)", "With huffing on, a king that could capture may make another move instead, but it is forfeited (removed) at once. Men's captures stay compulsory."),
                GuideSection("Promotion", "Crowned only when the move ends on the far row."),
                GuideSection("End of game", "A player left with a single piece (man or king) loses. Otherwise win by capturing or blocking all pieces. Draws: threefold repetition; 25 king moves each without capture."),
            ),
            ex(VariantId.GHANAIAN),
            listOf(FMJD_GUIDE, "Wikipedia – Draughts, national variants table: https://en.wikipedia.org/wiki/Draughts", "Mats Winther – Checkers variants (Damii, Nigerian): https://mats-winther.github.io/bg/checkersvariants.htm"),
        ),
        VariantGuide(
            VariantId.NIGERIAN,
            "10×10 mirrored board, flying kings, backward captures, free choice, optional huffing.",
            listOf(
                GuideSection("Board", "10×10 with a light square at each player's lower-left. 20 men each. Light moves first in this app."),
                GuideSection("Men", "Move diagonally forwards; capture forwards and backwards."),
                GuideSection("Kings", "Flying kings."),
                GuideSection("Captures", "Any sequence may be chosen, but every capture in it must be made."),
                GuideSection("Huffing (optional)", "With huffing on, you may skip a capture, but the piece that could have captured is removed at once."),
                GuideSection("Promotion", "Crowned only when the move ends on the far row."),
                GuideSection("End of game", "Win by capturing or blocking all enemy pieces (no single-piece rule, unlike Damii). Draws: threefold repetition; 25 king moves each without capture."),
            ),
            ex(VariantId.NIGERIAN),
            listOf(FMJD_GUIDE, "Mats Winther – Checkers variants (Nigerian = Damii without the single-piece rule): https://mats-winther.github.io/bg/checkersvariants.htm"),
        ),
    )

    fun guide(v: VariantId) = guides.first { it.variant == v }
}
