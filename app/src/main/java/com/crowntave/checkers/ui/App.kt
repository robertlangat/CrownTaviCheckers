package com.crowntave.checkers.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crowntave.checkers.AppViewModel
import com.crowntave.checkers.Screen
import com.crowntave.checkers.core.view.Themes

@Composable
fun CrownTaveApp(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val screen by vm.screen.collectAsStateWithLifecycle()
    val palette = Themes.byId(settings.themeId)

    CrownTaveTheme(palette) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BackHandler(enabled = screen != Screen.HOME) { vm.back() }
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                when (screen) {
                    Screen.HOME -> HomeScreen(vm)
                    Screen.NEW_GAME -> NewGameScreen(vm)
                    Screen.GAME -> GameScreen(vm)
                    Screen.RULES -> RulesScreen(onBack = { vm.back() })
                    Screen.SETTINGS -> SettingsScreen(vm)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(vm: AppViewModel) {
    val saved by vm.saved.collectAsStateWithLifecycle()
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(96.dp)) {
            val r = size.minDimension * 0.42f
            drawCircle(palette.darkPiece.toColor(), r, center + Offset(0f, r * 0.12f))
            drawCircle(palette.lightPiece.toColor(), r, center)
            drawCircle(palette.lightPieceRim.toColor(), r * 0.66f, center, style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.07f))
        }
        Spacer(Modifier.height(12.dp))
        Text("CrownTave", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text("Checkers · 12 rule sets", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(28.dp))

        val wide = Modifier.fillMaxWidth().widthIn(max = 420.dp)
        saved?.let { s ->
            Card(wide.padding(bottom = 12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text(if (s.finished) "Last match" else "Saved match", style = MaterialTheme.typography.labelLarge)
                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                    Text(s.detail, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = { vm.continueMatch() }, modifier = wide.height(52.dp)) {
                Text(if (s.finished) "Review last match" else "Continue")
            }
            Spacer(Modifier.height(10.dp))
        }
        Button(onClick = { vm.go(Screen.NEW_GAME) }, modifier = wide.height(52.dp)) { Text("New game") }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { vm.go(Screen.RULES) }, modifier = wide.height(48.dp)) { Text("Rules guide") }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { vm.go(Screen.SETTINGS) }, modifier = wide.height(48.dp)) { Text("Settings") }
        Spacer(Modifier.height(24.dp))
        Text(
            "Plays offline. Your match saves after every move.",
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
        )
    }
    AdBanner()
    }
}
