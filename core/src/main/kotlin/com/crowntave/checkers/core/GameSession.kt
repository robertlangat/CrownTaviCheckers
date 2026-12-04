package com.crowntave.checkers.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the board UI needs to draw one frame. Immutable snapshot. */
data class SessionState(
    val revision: Long = 0,
    val config: MatchConfig? = null,
    val position: Position? = null,
    val sideToMove: Side = Side.LIGHT,
    val selected: Int? = null,
    val targets: Set<Int> = emptySet(),
    val movable: Set<Int> = emptySet(),
    val partial: List<Int> = emptyList(),
    val pendingCaptures: List<Int> = emptyList(),
    val lastMove: Move? = null,
    val captureRequired: Boolean = false,
    val result: GameResult? = null,
    val thinking: Boolean = false,
    val hint: Move? = null,
    val hintThinking: Boolean = false,
    val message: String? = null,
    val moveCount: Int = 0,
    val notation: List<String> = emptyList(),
)

sealed class SessionEvent {
    data class Moved(val event: MoveEvent, val byComputer: Boolean) : SessionEvent()
    data class Jumped(val square: Int) : SessionEvent()
    object Illegal : SessionEvent()
}

/**
 * UI-independent controller for one match: taps, multi-jumps, the computer opponent, hints, undo
 * and auto-save. Runs the search on [aiDispatcher] and applies results on [scope]'s dispatcher.
 * Every search is tied to a generation number, so a result that arrives after the match was
 * replaced, a move was undone or a new hint was requested is discarded.
 */
class GameSession(
    private val scope: CoroutineScope,
    private val aiDispatcher: CoroutineDispatcher,
    private val persist: (String) -> Unit,
    private val onEvent: (SessionEvent) -> Unit = {},
    private val aiTimeScale: Double = 1.0,
    private val randomSeed: Long? = null,
) {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state

    var match: Match? = null
        private set
    private var selected: Int? = null
    private var hint: Move? = null
    private var message: String? = null
    private var thinking = false
    private var hintThinking = false
    private var aiJob: Job? = null
    private var hintJob: Job? = null
    @Volatile private var generation = 0L
    private var revision = 0L

    val hasMatch: Boolean get() = match != null

    fun newMatch(config: MatchConfig) {
        cancelSearches()
        match = Match(config)
        resetUi()
        save()
        publish()
        maybeStartComputer()
    }

    /** Restores a saved match exactly; returns false if the save is missing or unreadable. */
    fun restore(saved: String?): Boolean {
        val m = saved?.let { SaveCodec.decode(it) } ?: return false
        cancelSearches()
        match = m
        resetUi()
        if (m.partial.size >= 2) selected = m.partial.last()
        publish()
        maybeStartComputer()
        return true
    }

    private fun resetUi() {
        selected = null; hint = null; message = null; thinking = false; hintThinking = false
    }

    fun isHumanTurn(): Boolean {
        val m = match ?: return false
        return m.result == null && !m.config.isComputerTurn(m.sideToMove)
    }

    /** Handles a tap on board square [sq]: select, reselect, jump or move. */
    fun tap(sq: Int) {
        val m = match ?: return
        if (!isHumanTurn() || thinking) return
        val piece = m.displayPosition().cells[sq]
        val mine = piece != 0 && Piece.side(piece) == m.sideToMove

        if (m.partial.size >= 2) {
            // Mid multi-jump: only the next landing square is accepted.
            if (sq in m.nextTargets(null)) doStep(m, m.partial.last(), sq)
            else { message = "Finish the capture: tap a highlighted square."; publish() }
            return
        }
        val sel = selected
        if (sel != null && sq in m.nextTargets(sel)) { doStep(m, sel, sq); return }
        if (mine && sq in m.movablePieces()) {
            selected = if (sel == sq) null else sq
            message = null
        } else if (mine) {
            selected = null
            message = if (m.captureRequired) "A capture is compulsory — that piece cannot capture." else "That piece has no legal move."
            onEvent(SessionEvent.Illegal)
        } else {
            selected = null
            if (sel != null) onEvent(SessionEvent.Illegal)
        }
        publish()
    }

    private fun doStep(m: Match, origin: Int, target: Int) {
        hint = null
        when (val out = m.step(origin, target)) {
            StepOutcome.Illegal -> { onEvent(SessionEvent.Illegal); publish() }
            StepOutcome.Continued -> {
                selected = target
                message = "Keep jumping."
                save()
                onEvent(SessionEvent.Jumped(target))
                publish()
            }
            is StepOutcome.Completed -> {
                selected = null
                message = out.event.huffed?.let { "Huffed: the piece on ${Move.squareName(m.spec, it)} missed a capture and was removed." }
                save()
                onEvent(SessionEvent.Moved(out.event, byComputer = false))
                publish()
                maybeStartComputer()
            }
        }
    }

    fun deselect() { selected = null; publish() }

    /** Starts the computer's search if it is its turn. Safe to call repeatedly. */
    fun maybeStartComputer() {
        val m = match ?: return
        if (m.result != null || !m.config.isComputerTurn(m.sideToMove) || aiJob?.isActive == true) return
        val gen = generation
        val pos = m.position.copy()
        val level = m.config.level
        val huffing = m.config.huffing
        val rng = randomSeed?.let { kotlin.random.Random(it + m.moves.size) } ?: kotlin.random.Random.Default
        thinking = true
        publish()
        aiJob = scope.launch {
            val decision = try {
                withContext(aiDispatcher) {
                    val ai = ComputerPlayer(huffing, rng)
                    ai.chooseMove(pos, level, isCancelled = { !isActive || gen != generation }, timeScale = aiTimeScale)
                }
            } catch (e: SearchCancelled) { null }
            if (gen != generation || match !== m) return@launch // stale result: ignore
            thinking = false
            if (decision == null) { publish(); return@launch }
            val event = m.play(decision.move)
            message = event.huffed?.let { "Huffed: the computer's piece on ${Move.squareName(m.spec, it)} was removed." }
            save()
            onEvent(SessionEvent.Moved(event, byComputer = true))
            publish()
            maybeStartComputer()
        }
    }

    fun requestHint() {
        val m = match ?: return
        if (!isHumanTurn()) return
        hintJob?.cancel()
        val gen = generation
        // The search works on a private copy so the live match is never touched off the main thread.
        val snapshot = Match.replay(m.config, m.moves.map { it.taps() }, m.partial.toList())
        hintThinking = true
        publish()
        hintJob = scope.launch {
            val mv = withContext(aiDispatcher) {
                try { Helper.suggest(snapshot) { !isActive || gen != generation } } catch (e: SearchCancelled) { null }
            }
            if (gen != generation || match !== m) return@launch
            hintThinking = false
            hint = mv
            message = mv?.let { "Suggested: ${it.notation(m.spec)}" } ?: "No suggestion available."
            publish()
        }
    }

    fun explain(): String = match?.let { Helper.explain(it) } ?: ""

    /** Undo: an unfinished jump first; otherwise the last move (back to the human's turn vs computer). */
    fun undo(): Boolean {
        val m = match ?: return false
        cancelSearches()
        if (m.partial.isNotEmpty()) {
            m.clearPartial(); selected = null; save(); publish(); return true
        }
        if (m.moves.isEmpty()) { publish(); return false }
        val taps = m.moves.map { it.taps() }.toMutableList()
        taps.removeAt(taps.size - 1)
        var rebuilt = Match.replay(m.config, taps, emptyList())
        if (m.config.mode == GameMode.VS_COMPUTER) {
            while (rebuilt.config.isComputerTurn(rebuilt.sideToMove) && taps.isNotEmpty()) {
                taps.removeAt(taps.size - 1)
                rebuilt = Match.replay(m.config, taps, emptyList())
            }
        }
        match = rebuilt
        resetUi()
        save()
        publish()
        maybeStartComputer()
        return true
    }

    fun resign() {
        val m = match ?: return
        cancelSearches()
        val side = if (m.config.mode == GameMode.VS_COMPUTER) m.config.humanSide else m.sideToMove
        m.resign(side)
        save(); publish()
    }

    /** Stops any running search and invalidates results that are still in flight. */
    fun cancelSearches() {
        generation++
        aiJob?.cancel(); aiJob = null
        hintJob?.cancel(); hintJob = null
        thinking = false; hintThinking = false
    }

    private fun save() { match?.let { persist(SaveCodec.encode(it)) } }

    fun saveText(): String? = match?.let { SaveCodec.encode(it) }

    private fun publish() {
        val m = match
        if (m == null) { _state.value = SessionState(revision = ++revision); return }
        val humanTurn = isHumanTurn()
        val targets = if (humanTurn) m.nextTargets(selected) else emptySet()
        _state.value = SessionState(
            revision = ++revision,
            config = m.config,
            position = m.displayPosition(),
            sideToMove = m.sideToMove,
            selected = selected,
            targets = targets,
            movable = if (humanTurn) m.movablePieces() else emptySet(),
            partial = m.partial.toList(),
            pendingCaptures = m.pendingCaptures(),
            lastMove = m.lastMove,
            captureRequired = humanTurn && m.captureRequired,
            result = m.result,
            thinking = thinking,
            hint = hint,
            hintThinking = hintThinking,
            message = message,
            moveCount = m.moves.size,
            notation = m.moves.map { it.notation(m.spec) },
        )
    }
}
