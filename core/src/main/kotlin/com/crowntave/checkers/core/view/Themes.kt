package com.crowntave.checkers.core.view

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class Finish { WOOD, STONE, POLISHED, LACQUER, MARBLE }

/** All colours are ARGB longs so this file stays free of Android types (and can be unit tested). */
data class ThemePalette(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val background: Long,
    val surface: Long,
    val onSurface: Long,
    val accent: Long,
    val frame: Long,
    val squareLight: Long,
    val squareDark: Long,
    val boardFinish: Finish,
    val lightPiece: Long,
    val lightPieceRim: Long,
    val darkPiece: Long,
    val darkPieceRim: Long,
    val pieceFinish: Finish,
    val crown: Long,
    val destination: Long,
    val lastMove: Long,
    val selected: Long,
    val required: Long,
)

object Themes {
    val WHITE = ThemePalette(
        "white", "White", false,
        background = 0xFFFAFAF7, surface = 0xFFFFFFFF, onSurface = 0xFF1B1B1F, accent = 0xFF2F5D8A,
        frame = 0xFFD9D4C7, squareLight = 0xFFF4F1EA, squareDark = 0xFF5F7389, boardFinish = Finish.MARBLE,
        lightPiece = 0xFFFFFFFF, lightPieceRim = 0xFF8A8A8A, darkPiece = 0xFF1E2328, darkPieceRim = 0xFF000000,
        pieceFinish = Finish.POLISHED, crown = 0xFFC9A227,
        destination = 0xFFC8F7C5, lastMove = 0xFFFFD54F, selected = 0xFF9BE7FF, required = 0xFFFFC9C2,
    )
    val DARK = ThemePalette(
        "dark", "Dark", true,
        background = 0xFF121316, surface = 0xFF1E2024, onSurface = 0xFFE6E1E5, accent = 0xFF8AB4F8,
        frame = 0xFF2B2E33, squareLight = 0xFF5D636C, squareDark = 0xFF262A30, boardFinish = Finish.STONE,
        lightPiece = 0xFFEADBB8, lightPieceRim = 0xFF9C8B66, darkPiece = 0xFFC2453D, darkPieceRim = 0xFFFF8A80,
        pieceFinish = Finish.POLISHED, crown = 0xFFFFD54F,
        destination = 0xFF69F0AE, lastMove = 0xFFFFD54F, selected = 0xFF82B1FF, required = 0xFFFF8A80,
    )
    val LIGHT = ThemePalette(
        "light", "Light", false,
        background = 0xFFFFF8EE, surface = 0xFFFFFDF8, onSurface = 0xFF2A1E14, accent = 0xFF8D5524,
        frame = 0xFF6B4226, squareLight = 0xFFEED8B0, squareDark = 0xFFA0703F, boardFinish = Finish.WOOD,
        lightPiece = 0xFFFAF1E0, lightPieceRim = 0xFFB89E77, darkPiece = 0xFF2A1A10, darkPieceRim = 0xFF0E0804,
        pieceFinish = Finish.WOOD, crown = 0xFFD4A017,
        destination = 0xFF0A2E0F, lastMove = 0xFFFFF176, selected = 0xFF0A1F5C, required = 0xFFFFFFFF,
    )
    val GREY = ThemePalette(
        "grey", "Grey", false,
        background = 0xFFECEDEF, surface = 0xFFF6F7F8, onSurface = 0xFF1C1D20, accent = 0xFF455A64,
        frame = 0xFF5F6368, squareLight = 0xFFCDD0D4, squareDark = 0xFF6F757C, boardFinish = Finish.STONE,
        lightPiece = 0xFFF4F4F2, lightPieceRim = 0xFF9E9E9E, darkPiece = 0xFF1F2226, darkPieceRim = 0xFF000000,
        pieceFinish = Finish.MARBLE, crown = 0xFFE0B000,
        destination = 0xFFB9F6CA, lastMove = 0xFFFFE082, selected = 0xFFB3E5FC, required = 0xFFFFCDD2,
    )
    val GOLD = ThemePalette(
        "gold", "Gold", true,
        background = 0xFF1A1206, surface = 0xFF261A0A, onSurface = 0xFFF5E6C4, accent = 0xFFE6B54A,
        frame = 0xFF8C6A1F, squareLight = 0xFFE3C67B, squareDark = 0xFF5A3A1C, boardFinish = Finish.WOOD,
        lightPiece = 0xFFFFF3D1, lightPieceRim = 0xFFC9A24A, darkPiece = 0xFF120C08, darkPieceRim = 0xFFC9A24A,
        pieceFinish = Finish.POLISHED, crown = 0xFFFFC107,
        destination = 0xFF76FF03, lastMove = 0xFFFFE57F, selected = 0xFF40C4FF, required = 0xFFFF6E40,
    )
    val ART = ThemePalette(
        "art", "Art", false,
        background = 0xFFFDF6EC, surface = 0xFFFFFBF5, onSurface = 0xFF1D1B33, accent = 0xFFD9534F,
        frame = 0xFF1D1B33, squareLight = 0xFFF6E7C8, squareDark = 0xFF2E7A7E, boardFinish = Finish.LACQUER,
        lightPiece = 0xFFF79A6B, lightPieceRim = 0xFFFFE0CC, darkPiece = 0xFF1F2A6B, darkPieceRim = 0xFF0A0F2E,
        pieceFinish = Finish.LACQUER, crown = 0xFFFFE066,
        destination = 0xFFFFF59D, lastMove = 0xFFFFD54F, selected = 0xFFFFFFFF, required = 0xFFFFE3E8,
    )
    val BLACK = ThemePalette(
        "black", "Black", true,
        background = 0xFF000000, surface = 0xFF0C0C0C, onSurface = 0xFFEDEDED, accent = 0xFFB0BEC5,
        frame = 0xFF1A1A1A, squareLight = 0xFF505050, squareDark = 0xFF141414, boardFinish = Finish.STONE,
        lightPiece = 0xFFE9E9E9, lightPieceRim = 0xFF8F8F8F, darkPiece = 0xFFD84343, darkPieceRim = 0xFF7A1C1C,
        pieceFinish = Finish.POLISHED, crown = 0xFFFFD740,
        destination = 0xFF00E676, lastMove = 0xFFFFEA00, selected = 0xFF40C4FF, required = 0xFFFF80AB,
    )

    val all = listOf(WHITE, DARK, LIGHT, GREY, GOLD, ART, BLACK)
    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: LIGHT

    fun luminance(argb: Long): Double {
        fun ch(v: Long): Double {
            val c = (v and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch(argb shr 16) + 0.7152 * ch(argb shr 8) + 0.0722 * ch(argb)
    }

    /** WCAG contrast ratio between two colours (1..21). */
    fun contrast(a: Long, b: Long): Double {
        val la = luminance(a); val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }
}
