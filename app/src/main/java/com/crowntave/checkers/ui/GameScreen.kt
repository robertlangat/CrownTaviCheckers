package com.crowntave.checkers.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crowntave.checkers.AppSettings
import com.crowntave.checkers.AppViewModel
import com.crowntave.checkers.Ads
import com.crowntave.checkers.BoardView
import com.crowntave.checkers.Screen
import com.crowntave.checkers.core.GameMode
import com.crowntave.checkers.core.MatchConfig
import com.crowntave.checkers.core.ResultKind
import com.crowntave.checkers.core.SessionState
import com.crowntave.checkers.core.Side
import com.crowntave.checkers.core.Variants
import com.crowntave.checkers.core.view.Themes

@Composable
fun GameScreen(vm: AppViewModel) {
    val state by vm.session.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val config = state.config
    if (config == null) {
        Column(Modifier.padding(24.dp)) {
            Text("No match in progress.")
            Button(onClick = { vm.go(Screen.NEW_GAME) }) { Text("New game") }
        }
        return
    }
    var showMovable by rememberSaveable { mutableStateOf(false) }
    var explanation by remember { mutableStateOf<String?>(null) }
    var confirmResign by remember { mutableStateOf(false) }

    val bottom = when (config.mode) {
        GameMode.VS_COMPUTER -> config.humanSide
        GameMode.TWO_PLAYER -> if (settings.flipBoard) state.sideToMove else Side.LIGHT
    }
    val marks = BoardMarks(
        showTargets = settings.legalHighlights,
        showMovable = settings.legalHighlights && (showMovable || (state.captureRequired && state.selected == null)),
        showRequired = settings.hints,
    )
    val panel: @Composable (Modifier) -> Unit = { mod ->
        ControlPanel(
            vm, state, config, settings, showMovable,
            onToggleMovable = { showMovable = !showMovable },
            onExplain = { explanation = vm.session.explain() },
            onResign = { confirmResign = true },
            modifier = mod,
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val panelMax = maxHeight * 0.42f
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1.35f).fillMaxHeight().padding(8.dp), contentAlignment = Alignment.Center) {
                    BoardArea(vm, state, settings, marks, bottom)
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        GameHeader(vm, config, settings, state.result != null)
                        StatusRow(state, config, settings)
                        panel(Modifier)
                    }
                    AdBanner()
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                GameHeader(vm, config, settings, state.result != null)
                StatusRow(state, config, settings)
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    BoardArea(vm, state, settings, marks, bottom)
                }
                Box(Modifier.heightIn(max = panelMax).verticalScroll(rememberScrollState())) { panel(Modifier) }
                AdBanner()
            }
        }
    }

    explanation?.let { text ->
        AlertDialog(
            onDismissRequest = { explanation = null },
            title = { Text("Why?") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { explanation = null }) { Text("OK") } },
        )
    }
    if (confirmResign) {
        AlertDialog(
            onDismissRequest = { confirmResign = false },
            title = { Text("Resign this match?") },
            text = { Text("The match will be recorded as a loss.") },
            confirmButton = { TextButton(onClick = { confirmResign = false; vm.session.resign() }) { Text("Resign") } },
            dismissButton = { TextButton(onClick = { confirmResign = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BoardArea(vm: AppViewModel, state: SessionState, settings: AppSettings, marks: BoardMarks, bottom: Side) {
    if (settings.boardView == BoardView.VERTICAL_2D) {
        Board2D(state, marks, bottom, onTap = { vm.session.tap(it) }, modifier = Modifier.padding(4.dp))
    } else {
        Board3D(state, marks, bottom, onTap = { vm.session.tap(it) }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun GameHeader(vm: AppViewModel, config: MatchConfig, settings: AppSettings, finished: Boolean) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = {
            if (finished) Ads.showBetweenMatches(context) { vm.go(Screen.HOME) } else vm.go(Screen.HOME)
        }) { Text("‹ Menu") }
        Column(Modifier.weight(1f)) {
            Text(Variants.get(config.variant).displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (config.mode == GameMode.VS_COMPUTER) "vs Computer · level ${config.level} (${levelName(config.level)})" else "Two players · pass and play",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        TextButton(onClick = {
            vm.updateSettings { it.copy(boardView = if (it.boardView == BoardView.VERTICAL_2D) BoardView.HORIZONTAL_3D else BoardView.VERTICAL_2D) }
        }) { Text(if (settings.boardView == BoardView.VERTICAL_2D) "3D view" else "2D view") }
    }
}

@Composable
private fun SideSwatch(side: Side) {
    val p = LocalPalette.current
    Canvas(Modifier.size(22.dp)) {
        val fill = (if (side == Side.LIGHT) p.lightPiece else p.darkPiece).toColor()
        val rim = (if (side == Side.LIGHT) p.lightPieceRim else p.darkPieceRim).toColor()
        drawCircle(fill, size.minDimension / 2.2f)
        drawCircle(rim, size.minDimension / 2.2f, style = Stroke(size.minDimension * 0.1f))
    }
}

private fun sideName(s: Side) = if (s == Side.LIGHT) "Light" else "Dark"

@Composable
private fun StatusRow(state: SessionState, config: MatchConfig, settings: AppSettings) {
    val p = LocalPalette.current
    val result = state.result
    val text = when {
        result != null -> when {
            result.kind == ResultKind.DRAW -> "Draw"
            config.mode == GameMode.VS_COMPUTER -> if (result.winner == config.humanSide) "You win!" else "Computer wins"
            else -> "${sideName(result.winner!!)} wins"
        }
        state.thinking -> "Computer is thinking…"
        state.partial.isNotEmpty() -> "Keep jumping"
        config.mode == GameMode.VS_COMPUTER -> "Your move (${sideName(state.sideToMove)})"
        else -> "${sideName(state.sideToMove)} to move"
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SideSwatch(result?.winner ?: state.sideToMove)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (state.thinking) {
            Spacer(Modifier.width(8.dp))
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        }
        Spacer(Modifier.weight(1f))
        if (settings.hints && state.captureRequired && result == null) {
            val ink = if (Themes.contrast(p.required, 0xFF000000) > 4.5) Color.Black else Color.White
            Surface(color = p.required.toColor(), contentColor = ink, shape = MaterialTheme.shapes.small) {
                Text("! Capture required", Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ControlPanel(
    vm: AppViewModel,
    state: SessionState,
    config: MatchConfig,
    settings: AppSettings,
    showMovable: Boolean,
    onToggleMovable: () -> Unit,
    onExplain: () -> Unit,
    onResign: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val humanTurn = state.result == null && !state.thinking && !config.isComputerTurn(state.sideToMove)
    val context = LocalContext.current
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.result?.let { r ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Match over", style = MaterialTheme.typography.titleMedium)
                    Text(r.reason)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { Ads.showBetweenMatches(context) { vm.startNewMatch(config) } }) { Text("Rematch") }
                        OutlinedButton(onClick = { Ads.showBetweenMatches(context) { vm.go(Screen.NEW_GAME) } }) { Text("New game") }
                    }
                }
            }
        }
        state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (settings.hints && state.result == null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.session.requestHint() }, enabled = humanTurn && !state.hintThinking) {
                    Text(if (state.hintThinking) "Thinking…" else "Hint")
                }
                OutlinedButton(onClick = onExplain) { Text("Why?") }
                if (settings.legalHighlights) {
                    FilterChip(showMovable, onToggleMovable, label = { Text("Movable pieces") })
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.session.undo() }, enabled = state.moveCount > 0 || state.partial.isNotEmpty()) { Text("Undo") }
            if (state.result == null) OutlinedButton(onClick = onResign) { Text("Resign") }
            OutlinedButton(onClick = { vm.go(Screen.NEW_GAME) }) { Text("New game") }
            if (config.mode == GameMode.TWO_PLAYER) {
                FilterChip(settings.flipBoard, { vm.updateSettings { it.copy(flipBoard = !it.flipBoard) } }, label = { Text("Flip each turn") })
            }
        }
        if (state.notation.isNotEmpty()) {
            Text(
                "Moves: " + state.notation.takeLast(10).joinToString("  "),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}
