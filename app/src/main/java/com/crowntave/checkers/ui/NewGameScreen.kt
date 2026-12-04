package com.crowntave.checkers.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crowntave.checkers.AppViewModel
import com.crowntave.checkers.core.GameMode
import com.crowntave.checkers.core.HuffRule
import com.crowntave.checkers.core.MatchConfig
import com.crowntave.checkers.core.RulesGuide
import com.crowntave.checkers.core.Side
import com.crowntave.checkers.core.Variants

fun levelName(level: Int) = when (level) {
    1, 2 -> "Beginner"
    3, 4 -> "Casual"
    5, 6 -> "Intermediate"
    7, 8 -> "Advanced"
    else -> "Expert"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var variant by rememberSaveable { mutableStateOf(settings.lastVariant) }
    var mode by rememberSaveable { mutableStateOf(settings.lastMode) }
    var side by rememberSaveable { mutableStateOf(settings.lastSide) }
    var level by rememberSaveable { mutableFloatStateOf(settings.lastLevel.toFloat()) }
    var huffing by rememberSaveable { mutableStateOf(settings.lastHuffing) }
    var confirm by rememberSaveable { mutableStateOf(false) }

    val spec = Variants.get(variant)
    fun config() = MatchConfig(variant, mode, side, level.toInt(), huffing && spec.huffRule != HuffRule.NONE)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("New game", onBack = { vm.back() })
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { SectionTitle("Rules") }
            items(Variants.all, key = { it.id.name }) { v ->
                val selected = v.id == variant
                Card(
                    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { variant = v.id },
                    colors = if (selected) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors(),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(v.displayName, fontWeight = FontWeight.SemiBold)
                            Text(RulesGuide.guide(v.id).summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item { SectionTitle("Players") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(mode == GameMode.VS_COMPUTER, { mode = GameMode.VS_COMPUTER }, label = { Text("Play vs computer") })
                    FilterChip(mode == GameMode.TWO_PLAYER, { mode = GameMode.TWO_PLAYER }, label = { Text("Two players (one device)") })
                }
            }
            if (mode == GameMode.VS_COMPUTER) {
                item {
                    Column {
                        Text("Your pieces", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(side == Side.LIGHT, { side = Side.LIGHT }, label = { Text("Light") })
                            FilterChip(side == Side.DARK, { side = Side.DARK }, label = { Text("Dark") })
                        }
                        val first = if (spec.firstMover == Side.LIGHT) "Light" else "Dark"
                        Text("$first moves first in ${spec.shortName}.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    Column {
                        Text("Difficulty: ${level.toInt()} – ${levelName(level.toInt())}", style = MaterialTheme.typography.labelLarge)
                        Slider(value = level, onValueChange = { level = it }, valueRange = 1f..10f, steps = 8)
                    }
                }
            }
            if (spec.huffRule != HuffRule.NONE) {
                item {
                    Row(Modifier.fillMaxWidth().clickable { huffing = !huffing }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Traditional huffing")
                            Text(
                                if (spec.huffRule == HuffRule.KINGS_ONLY) "A king that skips a capture is removed."
                                else "A piece that skips a capture is removed.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(checked = huffing, onCheckedChange = { huffing = it })
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        Button(
            onClick = { if (vm.wouldReplaceProgress()) confirm = true else vm.startNewMatch(config()) },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
        ) { Text("Start ${spec.shortName} game") }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Replace saved match?") },
            text = { Text("Starting a new game will replace your unfinished saved match.") },
            confirmButton = { TextButton(onClick = { confirm = false; vm.startNewMatch(config()) }) { Text("Start new game") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep playing saved match") } },
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text("‹ Back") }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}
