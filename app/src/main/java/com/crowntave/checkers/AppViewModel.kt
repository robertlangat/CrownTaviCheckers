package com.crowntave.checkers

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.crowntave.checkers.core.GameMode
import com.crowntave.checkers.core.GameSession
import com.crowntave.checkers.core.MatchConfig
import com.crowntave.checkers.core.SaveCodec
import com.crowntave.checkers.core.SessionEvent
import com.crowntave.checkers.core.Side
import com.crowntave.checkers.core.Variants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class Screen { HOME, NEW_GAME, GAME, RULES, SETTINGS }

/** What the Home screen shows about the auto-saved match. */
data class SavedSummary(
    val title: String,
    val detail: String,
    val finished: Boolean,
)

/**
 * Owns the match for the whole app process. Survives rotation, theme and board-view changes;
 * the auto-save file plus [SavedStateHandle] restore it after process death or a reboot.
 */
class AppViewModel(app: Application, private val handle: SavedStateHandle) : AndroidViewModel(app) {
    private val saveStore = SaveStore(app.filesDir)
    private val settingsStore = SettingsStore(app)
    private val sound = SoundEngine()

    val settings: StateFlow<AppSettings> = settingsStore.state

    val session = GameSession(
        scope = viewModelScope,
        aiDispatcher = Dispatchers.Default,
        persist = { text -> saveStore.write(text); refreshSaved(text) },
        onEvent = ::onSessionEvent,
    )

    private val _screen = MutableStateFlow(
        handle.get<String>(KEY_SCREEN)?.let { s -> Screen.values().firstOrNull { it.name == s } } ?: Screen.HOME
    )
    val screen: StateFlow<Screen> = _screen

    private val _saved = MutableStateFlow<SavedSummary?>(null)
    val saved: StateFlow<SavedSummary?> = _saved

    init {
        val text = saveStore.read()
        refreshSaved(text)
        // Process was killed while a match was on screen: put the exact match back.
        if (_screen.value == Screen.GAME && !session.restore(text)) go(Screen.HOME)
    }

    fun go(s: Screen) {
        _screen.value = s
        handle[KEY_SCREEN] = s.name
    }

    fun back() {
        when (_screen.value) {
            Screen.HOME -> Unit
            else -> go(Screen.HOME)
        }
    }

    /** Continue: the live match if there is one, otherwise the saved file. */
    fun continueMatch() {
        if (!session.hasMatch && !session.restore(saveStore.read())) return
        session.maybeStartComputer()
        go(Screen.GAME)
    }

    /** True when starting a new game would discard an unfinished saved match. */
    fun wouldReplaceProgress(): Boolean = _saved.value?.let { !it.finished } ?: false

    fun startNewMatch(config: MatchConfig) {
        settingsStore.rememberNewGame(config)
        session.newMatch(config)
        go(Screen.GAME)
    }

    fun updateSettings(change: (AppSettings) -> AppSettings) = settingsStore.update(change)

    private fun refreshSaved(text: String?) {
        val m = text?.let { SaveCodec.decode(it) }
        _saved.value = m?.let {
            val mode = if (it.config.mode == GameMode.VS_COMPUTER) "vs Computer (level ${it.config.level})" else "Two players"
            val status = it.result?.let { r -> "Finished: ${r.reason}" }
                ?: "${it.moves.size} moves played · ${if (it.sideToMove == Side.LIGHT) "Light" else "Dark"} to move"
            SavedSummary(Variants.get(it.config.variant).displayName, "$mode · $status", it.result != null)
        }
    }

    private fun onSessionEvent(e: SessionEvent) {
        if (!settings.value.sound) return
        when (e) {
            is SessionEvent.Moved -> sound.play(
                when {
                    e.event.result != null -> Sfx.END
                    e.event.move.promotes -> Sfx.CROWN
                    e.event.move.isCapture -> Sfx.CAPTURE
                    else -> Sfx.MOVE
                }
            )
            is SessionEvent.Jumped -> sound.play(Sfx.CAPTURE)
            SessionEvent.Illegal -> Unit
        }
    }

    override fun onCleared() {
        session.cancelSearches()
        sound.release()
    }

    private companion object {
        const val KEY_SCREEN = "screen"
    }
}
