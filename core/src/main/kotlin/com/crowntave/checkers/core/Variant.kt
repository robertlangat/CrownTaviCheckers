package com.crowntave.checkers.core

/** The two sides. LIGHT always starts on rows 0.. (the bottom of the default view). */
enum class Side(val sign: Int) {
    LIGHT(1), DARK(-1);

    val opponent: Side get() = if (this == LIGHT) DARK else LIGHT
    /** Row delta that means "forward" for this side. */
    val forward: Int get() = sign
}

/** How a sequence must be chosen when several captures are available. */
enum class CaptureRule {
    /** Any complete capture sequence may be chosen. */
    FREE,
    /** The sequence capturing the most pieces is compulsory (kings and men count equally). */
    MAX_PIECES,
    /** Spanish: most pieces, then most kings. */
    MAX_PIECES_THEN_KINGS,
    /** Italian: most pieces, then capture with a king, then most kings, then the king met earliest. */
    ITALIAN,
    /** Czech: if a king can capture, a king must capture; otherwise free choice. */
    KING_FIRST,
}

/** What happens to a man that reaches the far row in the middle of a capture. */
enum class PromotionRule {
    /** The move ends there and the man is crowned (American, Spanish, Italian, Czech, Thai). */
    STOP_AND_CROWN,
    /** The man is crowned at once and keeps capturing as a king (Russian). */
    CONTINUE_AS_KING,
    /** The man keeps capturing as a man; it is crowned only if the move ends on the far row. */
    CROWN_ONLY_IF_ENDS,
}

/** Traditional "huffing" penalty for a missed capture (only active when the player enables it). */
enum class HuffRule { NONE, KINGS_ONLY, ANY_PIECE }

enum class VariantId {
    AMERICAN, RUSSIAN, BRAZILIAN, INTERNATIONAL, SPANISH, ITALIAN,
    THAI, TURKISH, CZECH, POOL, GHANAIAN, NIGERIAN,
}

/**
 * Complete, UI-independent description of one rule set. Every rule the move generator,
 * the computer opponent and the Helper use is read from here.
 */
data class RulesSpec(
    val id: VariantId,
    val displayName: String,
    val shortName: String,
    val size: Int,
    /** Number of rows of men per side at the start (Turkish uses [orthogonal] layout instead). */
    val menRows: Int,
    /** True when the lower-left corner (from the LIGHT player's side) is a playable dark square. */
    val bottomLeftDark: Boolean,
    val firstMover: Side,
    /** Turkish: all squares used, orthogonal moves/captures. */
    val orthogonal: Boolean = false,
    val menCaptureBackward: Boolean,
    val flyingKings: Boolean,
    /** Thai: a flying king must land on the square directly behind each captured piece. */
    val kingLandsDirectlyBehind: Boolean = false,
    /** Captured pieces leave the board as they are jumped (Thai, Turkish); otherwise at the end. */
    val immediateRemoval: Boolean = false,
    /** Turkish: a 180-degree turn between two jumps is not allowed. */
    val no180Turn: Boolean = false,
    /** Italian: men may not capture kings. */
    val menCaptureKings: Boolean = true,
    val captureRule: CaptureRule,
    val promotionRule: PromotionRule,
    /** Ghanaian Damii: a player reduced to a single piece loses. */
    val singlePieceLoses: Boolean = false,
    /** Huffing rule available as an option for this variant. */
    val huffRule: HuffRule = HuffRule.NONE,
    /** Draw when this many plies pass with only king moves and no capture (0 = off). */
    val quietKingPlyLimit: Int,
    /**
     * Draw when one side is reduced to a single king against [endgameMaxPieces] or fewer pieces
     * (at least one king) and the stronger side fails to win in this many plies (0 = off).
     */
    val endgamePlyLimit: Int = 0,
    val endgameMaxPieces: Int = 3,
    /** Turkish: one piece each is a draw unless the player to move captures at once. */
    val onePieceEachDraw: Boolean = false,
    /** Rules that could not be confirmed from a governing body and are documented as such. */
    val unresolvedNotes: List<String> = emptyList(),
) {
    val squares: Int get() = size * size
    fun row(sq: Int) = sq / size
    fun col(sq: Int) = sq % size
    fun sq(r: Int, c: Int) = r * size + c
    fun onBoard(r: Int, c: Int) = r in 0 until size && c in 0 until size

    fun isPlayable(r: Int, c: Int): Boolean {
        if (orthogonal) return true
        val darkParity = if (bottomLeftDark) 0 else 1
        return (r + c) % 2 == darkParity
    }

    fun isPlayable(sq: Int) = isPlayable(row(sq), col(sq))
    fun promotionRow(side: Side) = if (side == Side.LIGHT) size - 1 else 0
    val piecesPerSide: Int
        get() = if (orthogonal) size * 2 else menRows * size / 2
}

object Variants {
    val AMERICAN = RulesSpec(
        id = VariantId.AMERICAN, displayName = "American Checkers (English Draughts)", shortName = "American",
        size = 8, menRows = 3, bottomLeftDark = true, firstMover = Side.DARK,
        menCaptureBackward = false, flyingKings = false,
        captureRule = CaptureRule.FREE, promotionRule = PromotionRule.STOP_AND_CROWN,
        quietKingPlyLimit = 80,
        unresolvedNotes = listOf(
            "The ACF/WCDF 40-move rule needs a claim and a referee; the app applies it automatically " +
                "after 40 moves per side without a capture or a man move.",
        ),
    )
    val RUSSIAN = RulesSpec(
        id = VariantId.RUSSIAN, displayName = "Russian Checkers (Shashki)", shortName = "Russian",
        size = 8, menRows = 3, bottomLeftDark = true, firstMover = Side.LIGHT,
        menCaptureBackward = true, flyingKings = true,
        captureRule = CaptureRule.FREE, promotionRule = PromotionRule.CONTINUE_AS_KING,
        quietKingPlyLimit = 30, endgamePlyLimit = 30, endgameMaxPieces = 3,
    )
    val BRAZILIAN = RulesSpec(
        id = VariantId.BRAZILIAN, displayName = "Brazilian Checkers", shortName = "Brazilian",
        size = 8, menRows = 3, bottomLeftDark = true, firstMover = Side.LIGHT,
        menCaptureBackward = true, flyingKings = true,
        captureRule = CaptureRule.MAX_PIECES, promotionRule = PromotionRule.CROWN_ONLY_IF_ENDS,
        quietKingPlyLimit = 50, endgamePlyLimit = 32,
    )
    val INTERNATIONAL = RulesSpec(
        id = VariantId.INTERNATIONAL, displayName = "International Checkers (Polish)", shortName = "International",
        size = 10, menRows = 4, bottomLeftDark = true, firstMover = Side.LIGHT,
        menCaptureBackward = true, flyingKings = true,
        captureRule = CaptureRule.MAX_PIECES, promotionRule = PromotionRule.CROWN_ONLY_IF_ENDS,
        quietKingPlyLimit = 50, endgamePlyLimit = 32,
        unresolvedNotes = listOf(
            "FMJD's shorter limit for 2 pieces against 1 king (5 moves) is simplified to the 16-move limit.",
        ),
    )
    val SPANISH = RulesSpec(
        id = VariantId.SPANISH, displayName = "Spanish Checkers", shortName = "Spanish",
        size = 8, menRows = 3, bottomLeftDark = false, firstMover = Side.LIGHT,
        menCaptureBackward = false, flyingKings = true,
        captureRule = CaptureRule.MAX_PIECES_THEN_KINGS, promotionRule = PromotionRule.STOP_AND_CROWN,
        quietKingPlyLimit = 40, endgamePlyLimit = 26,
        unresolvedNotes = listOf(
            "The 13-move limit for three kings against one is applied without the main-diagonal condition.",
        ),
    )
    val ITALIAN = RulesSpec(
        id = VariantId.ITALIAN, displayName = "Italian Checkers", shortName = "Italian",
        size = 8, menRows = 3, bottomLeftDark = false, firstMover = Side.LIGHT,
        menCaptureBackward = false, flyingKings = false, menCaptureKings = false,
        captureRule = CaptureRule.ITALIAN, promotionRule = PromotionRule.STOP_AND_CROWN,
        quietKingPlyLimit = 80,
        unresolvedNotes = listOf(
            "No FID move-count draw rule was confirmed; the app uses 40 moves per side without a capture or man move.",
        ),
    )
    val THAI = RulesSpec(
        id = VariantId.THAI, displayName = "Thai Checkers (Makhos)", shortName = "Thai",
        size = 8, menRows = 2, bottomLeftDark = true, firstMover = Side.DARK,
        menCaptureBackward = false, flyingKings = true, kingLandsDirectlyBehind = true,
        immediateRemoval = true,
        captureRule = CaptureRule.FREE, promotionRule = PromotionRule.STOP_AND_CROWN,
        quietKingPlyLimit = 50,
        unresolvedNotes = listOf(
            "Sources disagree on who moves first (FMJD guide: Black; Jocly and MindSports: White). The app uses Black.",
            "No authoritative Makhos draw-count rule was found; the app uses threefold repetition and 25 king moves per side without capture.",
        ),
    )
    val TURKISH = RulesSpec(
        id = VariantId.TURKISH, displayName = "Turkish Checkers (Dama)", shortName = "Turkish",
        size = 8, menRows = 2, bottomLeftDark = true, firstMover = Side.LIGHT, orthogonal = true,
        menCaptureBackward = false, flyingKings = true, immediateRemoval = true, no180Turn = true,
        captureRule = CaptureRule.MAX_PIECES, promotionRule = PromotionRule.CROWN_ONLY_IF_ENDS,
        quietKingPlyLimit = 32, onePieceEachDraw = true,
    )
    val CZECH = RulesSpec(
        id = VariantId.CZECH, displayName = "Czech Checkers", shortName = "Czech",
        size = 8, menRows = 3, bottomLeftDark = true, firstMover = Side.LIGHT,
        menCaptureBackward = false, flyingKings = true,
        captureRule = CaptureRule.KING_FIRST, promotionRule = PromotionRule.STOP_AND_CROWN,
        quietKingPlyLimit = 30,
        unresolvedNotes = listOf(
            "Czech federation draw counts were not confirmed; the app uses threefold repetition and 15 king moves per side without capture.",
        ),
    )
    val POOL = RulesSpec(
        id = VariantId.POOL, displayName = "Pool Checkers (American Pool)", shortName = "Pool",
        size = 8, menRows = 3, bottomLeftDark = true, firstMover = Side.DARK,
        menCaptureBackward = true, flyingKings = true,
        captureRule = CaptureRule.FREE, promotionRule = PromotionRule.CROWN_ONLY_IF_ENDS,
        quietKingPlyLimit = 50, endgamePlyLimit = 26,
        unresolvedNotes = listOf(
            "Sources conflict on a man that reaches the king row mid-capture. The app follows the APCA rulebook: it " +
                "continues as a man and is crowned only if the move ends there.",
        ),
    )
    val GHANAIAN = RulesSpec(
        id = VariantId.GHANAIAN, displayName = "Ghanaian Checkers (Damii)", shortName = "Damii",
        size = 10, menRows = 4, bottomLeftDark = false, firstMover = Side.LIGHT,
        menCaptureBackward = true, flyingKings = true,
        captureRule = CaptureRule.FREE, promotionRule = PromotionRule.CROWN_ONLY_IF_ENDS,
        singlePieceLoses = true, huffRule = HuffRule.KINGS_ONLY,
        quietKingPlyLimit = 50,
        unresolvedNotes = listOf(
            "Huffing: Wikipedia says only a king that misses a capture is forfeited; the FMJD guide says huffing is " +
                "enforced without that detail. The app's optional huffing removes a king that missed a capture.",
            "Huffing is applied automatically, with no opponent choice. It is off by default, and then captures are compulsory.",
            "No Ghanaian federation draw rule was found; the app uses threefold repetition and 25 king moves per side without capture.",
        ),
    )
    val NIGERIAN = RulesSpec(
        id = VariantId.NIGERIAN, displayName = "Nigerian Checkers (Drafts)", shortName = "Drafts",
        size = 10, menRows = 4, bottomLeftDark = false, firstMover = Side.LIGHT,
        menCaptureBackward = true, flyingKings = true,
        captureRule = CaptureRule.FREE, promotionRule = PromotionRule.CROWN_ONLY_IF_ENDS,
        huffRule = HuffRule.ANY_PIECE,
        quietKingPlyLimit = 50,
        unresolvedNotes = listOf(
            "The FMJD guide allows either colour to move first; the app uses White (Light).",
            "Huffing (optional, off by default) removes the piece that missed a capture automatically.",
            "No Nigerian federation draw rule was found; the app uses threefold repetition and 25 king moves per side without capture.",
        ),
    )

    val all: List<RulesSpec> = listOf(
        AMERICAN, RUSSIAN, BRAZILIAN, INTERNATIONAL, SPANISH, ITALIAN,
        THAI, TURKISH, CZECH, POOL, GHANAIAN, NIGERIAN,
    )

    fun get(id: VariantId): RulesSpec = all.first { it.id == id }
}
