package com.crowntave.checkers.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crowntave.checkers.AppViewModel
import com.crowntave.checkers.Ads
import com.crowntave.checkers.findActivity
import com.crowntave.checkers.BoardView
import com.crowntave.checkers.core.view.ThemePalette
import com.crowntave.checkers.core.view.Themes

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val privacyRequired by Ads.privacyOptionsRequired.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Settings", onBack = { vm.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle("Theme")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (t in Themes.all) ThemeSwatch(t, t.id == s.themeId) { vm.updateSettings { it.copy(themeId = t.id) } }
            }

            SectionTitle("Board view")
            for ((view, label, hint) in listOf(
                Triple(BoardView.VERTICAL_2D, "Vertical 2D", "Top-down board, best in portrait"),
                Triple(BoardView.HORIZONTAL_3D, "Horizontal 3D", "Perspective board with depth and shadows, best in landscape"),
            )) {
                Row(
                    Modifier.fillMaxWidth().selectable(s.boardView == view, role = Role.RadioButton) { vm.updateSettings { it.copy(boardView = view) } }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = s.boardView == view, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Column { Text(label); Text(hint, style = MaterialTheme.typography.bodySmall) }
                }
            }

            SectionTitle("Assistance")
            Toggle("Helper", "Hint and Why? buttons, and a badge on pieces that must capture", s.hints) { v -> vm.updateSettings { it.copy(hints = v) } }
            Toggle("Legal-move highlights", "Dots on squares you can move to and rings on movable pieces", s.legalHighlights) { v -> vm.updateSettings { it.copy(legalHighlights = v) } }

            SectionTitle("Play")
            Toggle("Sound effects", "Moves, captures, crowning and match end", s.sound) { v -> vm.updateSettings { it.copy(sound = v) } }
            Toggle("Flip board each turn (two players)", "Turns the board toward the player to move after every completed turn", s.flipBoard) { v -> vm.updateSettings { it.copy(flipBoard = v) } }

            if (privacyRequired) {
                SectionTitle("Privacy")
                OutlinedButton(onClick = { context.findActivity()?.let { Ads.showPrivacyOptions(it) } }) {
                    Text("Ad privacy options")
                }
            }

            SectionTitle("About")
            Text("CrownTave – Checkers 1.0.0", fontWeight = FontWeight.SemiBold)
            Text(
                "Plays fully offline; ads (Google AdMob) load when you're online. Board, pieces and icon are drawn in code; " +
                    "sound effects are synthesised on the device. " +
                    "No third-party art or audio is included. Rule sources are listed in the Rules guide.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Toggle(title: String, detail: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
private fun ThemeSwatch(t: ThemePalette, selected: Boolean, onClick: () -> Unit) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Column(
        Modifier
            .border(if (selected) 3.dp else 1.dp, ring, RoundedCornerShape(10.dp))
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(64.dp)) {
            val h = size.width / 2
            drawRect(t.squareLight.toColor(), Offset(0f, 0f), Size(h, h))
            drawRect(t.squareDark.toColor(), Offset(h, 0f), Size(h, h))
            drawRect(t.squareDark.toColor(), Offset(0f, h), Size(h, h))
            drawRect(t.squareLight.toColor(), Offset(h, h), Size(h, h))
            drawCircle(t.lightPiece.toColor(), h * 0.38f, Offset(h * 1.5f, h * 0.5f))
            drawCircle(t.lightPieceRim.toColor(), h * 0.38f, Offset(h * 1.5f, h * 0.5f), style = androidx.compose.ui.graphics.drawscope.Stroke(h * 0.08f))
            drawCircle(t.darkPiece.toColor(), h * 0.38f, Offset(h * 0.5f, h * 1.5f))
            drawCircle(t.darkPieceRim.toColor(), h * 0.38f, Offset(h * 0.5f, h * 1.5f), style = androidx.compose.ui.graphics.drawscope.Stroke(h * 0.08f))
        }
        Text(t.name + if (selected) " ✓" else "", style = MaterialTheme.typography.labelLarge)
    }
}
