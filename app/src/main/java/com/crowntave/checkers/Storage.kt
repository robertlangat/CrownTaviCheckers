package com.crowntave.checkers

import android.content.Context
import com.crowntave.checkers.core.GameMode
import com.crowntave.checkers.core.MatchConfig
import com.crowntave.checkers.core.Side
import com.crowntave.checkers.core.VariantId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** The single auto-saved match. Written atomically after every accepted move or jump. */
class SaveStore(private val dir: File) {
    private val file = File(dir, "current_match.txt")
    private val tmp = File(dir, "current_match.tmp")

    fun read(): String? = runCatching { if (file.exists()) file.readText() else null }.getOrNull()

    @Synchronized
    fun write(text: String) {
        runCatching {
            tmp.writeText(text)
            if (!tmp.renameTo(file)) {
                file.writeText(text)
                tmp.delete()
            }
        }
    }

    fun clear() {
        file.delete(); tmp.delete()
    }
}

enum class BoardView { VERTICAL_2D, HORIZONTAL_3D }

data class AppSettings(
    val themeId: String = "light",
    val boardView: BoardView = BoardView.VERTICAL_2D,
    /** Helper buttons and capture explanations. */
    val hints: Boolean = true,
    /** Dots on legal destinations and rings on movable pieces. */
    val legalHighlights: Boolean = true,
    val sound: Boolean = true,
    /** Two-player mode: turn the board toward the player to move after each completed turn. */
    val flipBoard: Boolean = false,
    // Remembered New Game choices
    val lastVariant: VariantId = VariantId.AMERICAN,
    val lastMode: GameMode = GameMode.VS_COMPUTER,
    val lastSide: Side = Side.LIGHT,
    val lastLevel: Int = 3,
    val lastHuffing: Boolean = false,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state

    private fun load(): AppSettings {
        val d = AppSettings()
        fun <T : Enum<T>> enumOf(values: Array<T>, key: String, def: T): T =
            prefs.getString(key, null)?.let { s -> values.firstOrNull { it.name == s } } ?: def
        return AppSettings(
            themeId = prefs.getString("theme", d.themeId) ?: d.themeId,
            boardView = enumOf(BoardView.values(), "boardView", d.boardView),
            hints = prefs.getBoolean("hints", d.hints),
            legalHighlights = prefs.getBoolean("highlights", d.legalHighlights),
            sound = prefs.getBoolean("sound", d.sound),
            flipBoard = prefs.getBoolean("flip", d.flipBoard),
            lastVariant = enumOf(VariantId.values(), "lastVariant", d.lastVariant),
            lastMode = enumOf(GameMode.values(), "lastMode", d.lastMode),
            lastSide = enumOf(Side.values(), "lastSide", d.lastSide),
            lastLevel = prefs.getInt("lastLevel", d.lastLevel).coerceIn(1, 10),
            lastHuffing = prefs.getBoolean("lastHuffing", d.lastHuffing),
        )
    }

    fun update(change: (AppSettings) -> AppSettings) {
        val s = change(_state.value)
        _state.value = s
        prefs.edit()
            .putString("theme", s.themeId)
            .putString("boardView", s.boardView.name)
            .putBoolean("hints", s.hints)
            .putBoolean("highlights", s.legalHighlights)
            .putBoolean("sound", s.sound)
            .putBoolean("flip", s.flipBoard)
            .putString("lastVariant", s.lastVariant.name)
            .putString("lastMode", s.lastMode.name)
            .putString("lastSide", s.lastSide.name)
            .putInt("lastLevel", s.lastLevel)
            .putBoolean("lastHuffing", s.lastHuffing)
            .apply()
    }

    fun rememberNewGame(c: MatchConfig) = update {
        it.copy(lastVariant = c.variant, lastMode = c.mode, lastSide = c.humanSide, lastLevel = c.level, lastHuffing = c.huffing)
    }
}
