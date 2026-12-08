package io.github.eapzzz.tend.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import tend.core.Game
import tend.core.GameStatus

private val statusLabel = mapOf(
    GameStatus.PLAYING to "Gram teraz",
    GameStatus.QUEUED to "Kolejka",
    GameStatus.PAUSED to "Wstrzymane",
    GameStatus.COMPLETED to "Ukończone",
    GameStatus.DROPPED to "Porzucone",
)

@Composable
fun GamesScreen() {
    val ui = LocalUi.current
    val haptic = LocalHapticFeedback.current
    val games by ui.repo.games.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<Entry<Game>?>(null) }
    var adding by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf<Entry<Game>?>(null) }
    var showFinished by rememberSaveable { mutableStateOf(false) }
    val groups = games.groupBy { it.value.status }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            ScreenHeader("Gry", "W co zagrać") {
                val queue = groups[GameStatus.QUEUED].orEmpty()
                if (queue.isNotEmpty()) IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); pick = queue.random() }) {
                    Icon(Icons.Rounded.Casino, "Wylosuj grę z kolejki")
                }
                IconButton(onClick = { adding = true }) { Icon(Icons.Rounded.Add, "Dodaj grę") }
            }
        }
        listOf(GameStatus.PLAYING, GameStatus.QUEUED, GameStatus.PAUSED).forEach { s ->
            groups[s]?.takeIf { it.isNotEmpty() }?.let { list ->
                sectionLabel(statusLabel.getValue(s), "s-$s")
                items(list.sortedBy { it.value.createdAt }, key = { it.id }) { g -> GameRow(g, Modifier.animateItem()) { open = g } }
            }
        }
        val finished = groups[GameStatus.COMPLETED].orEmpty() + groups[GameStatus.DROPPED].orEmpty()
        if (finished.isNotEmpty()) {
            item(key = "finished-toggle") {
                TextButton(onClick = { showFinished = !showFinished }, Modifier.padding(start = 12.dp).animateItem()) {
                    Text(if (showFinished) "Ukryj zakończone" else "Zakończone (${finished.size})")
                }
            }
            if (showFinished) items(finished, key = { it.id }) { g -> GameRow(g, Modifier.animateItem()) { open = g } }
        }
        if (games.isEmpty()) item(key = "empty") {
            EmptyState(Icons.Rounded.SportsEsports, "Kolejka jest pusta", "Dodaj gry, w które chcesz zagrać. Postęp ze Steama dojdzie później.")
        }
        bottomClearance()
    }

    if (adding) NameDialog("Nowa gra", "np. Outer Wilds", { adding = false }) { ui.launch { ui.repo.saveGame(null, Game(title = it, createdAt = System.currentTimeMillis())) } }
    open?.let { g -> GameSheet(games.firstOrNull { it.id == g.id } ?: g) { open = null } }
    pick?.let { g ->
        AlertDialog(
            onDismissRequest = { pick = null },
            icon = { Icon(Icons.Rounded.Casino, null) },
            title = { Text(g.value.title) },
            text = { Text("Może dziś to?") },
            confirmButton = { Button(onClick = { ui.launch { ui.repo.setGameStatus(g, GameStatus.PLAYING) }; pick = null }) { Text("Zaczynam") } },
            dismissButton = { TextButton(onClick = { pick = groups[GameStatus.QUEUED].orEmpty().random() }) { Text("Losuj jeszcze raz") } },
        )
    }
}

@Composable
private fun GameRow(g: Entry<Game>, modifier: Modifier, onOpen: () -> Unit) {
    Surface(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.clickable(onClick = onOpen).padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(g.value.title, style = MaterialTheme.typography.titleMedium)
            g.value.leftOff?.let { Text("Skończyłem: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameSheet(g: Entry<Game>, onClose: () -> Unit) {
    val ui = LocalUi.current
    var title by remember(g.id) { mutableStateOf(g.value.title) }
    var leftOff by remember(g.id) { mutableStateOf(g.value.leftOff.orEmpty()) }
    fun close() {
        val updated = g.value.copy(title = title.trim().ifBlank { g.value.title }, leftOff = leftOff.trim().ifBlank { null })
        if (updated != g.value) ui.launch { ui.repo.saveGame(g.id, updated) }
        onClose()
    }
    ModalBottomSheet(onDismissRequest = ::close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Tytuł") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Field("Status") {
                GameStatus.entries.forEach { s ->
                    Choice(statusLabel.getValue(s), g.value.status == s) { ui.launch { ui.repo.setGameStatus(g, s) } }
                }
            }
            OutlinedTextField(leftOff, { leftOff = it }, label = { Text("Gdzie skończyłem") }, placeholder = { Text("np. przed bossem w kopalni") }, modifier = Modifier.fillMaxWidth())
            Row {
                TextButton(onClick = {
                    ui.launch { ui.repo.deleteGame(g) }
                    ui.undoable("Usunięto: ${g.value.title}") { ui.repo.saveGame(g.id, g.value) }
                    onClose()
                }) { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(6.dp)); Text("Usuń", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
