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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crowntave.checkers.core.MoveGenerator
import com.crowntave.checkers.core.RuleExample
import com.crowntave.checkers.core.RulesGuide
import com.crowntave.checkers.core.VariantGuide

@Composable
fun RulesScreen(onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val guides = remember(query) { RulesGuide.guides.filter { it.matches(query) } }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Rules guide", onBack)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search rules (e.g. flying king, huffing)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            if (guides.isEmpty()) item { Text("No rule set mentions \"$query\".") }
            items(guides, key = { it.variant.name }) { g ->
                GuideCard(g, expanded == g.variant.name || query.isNotBlank()) {
                    expanded = if (expanded == g.variant.name) null else g.variant.name
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun GuideCard(g: VariantGuide, open: Boolean, onToggle: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(g.spec.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(g.summary, style = MaterialTheme.typography.bodySmall)
                }
                Text(if (open) "▲" else "▼")
            }
            if (open) {
                for (s in g.sections) {
                    Spacer(Modifier.height(8.dp))
                    Text(s.heading, fontWeight = FontWeight.SemiBold)
                    Text(s.body, style = MaterialTheme.typography.bodyMedium)
                }
                for (e in g.examples) ExampleView(e)
                if (g.spec.unresolvedNotes.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Implementation notes (regional differences)", fontWeight = FontWeight.SemiBold)
                    for (n in g.spec.unresolvedNotes) Text("• $n", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
                Text("Sources", fontWeight = FontWeight.SemiBold)
                for (src in g.sources) Text(src, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ExampleView(e: RuleExample) {
    val position = remember(e) { e.position() }
    val moves = remember(e) { MoveGenerator.legalMoves(position) }
    Spacer(Modifier.height(10.dp))
    HorizontalDivider()
    Spacer(Modifier.height(8.dp))
    Text("Example: ${e.title}", fontWeight = FontWeight.SemiBold)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        MiniBoard(position, moves, Modifier.widthIn(max = 160.dp).weight(1f).padding(top = 6.dp, end = 10.dp))
        Column(Modifier.weight(1.3f)) {
            Text(e.caption, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Legal: " + moves.joinToString(", ") { it.notation(e.spec) },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
