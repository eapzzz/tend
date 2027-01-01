package io.github.eapzzz.tend.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import tend.core.Backup
import tend.core.Kind
import tend.core.Pl

/** Ustawienia, Dane: a copy in a file, the same file every day, and the way back from one. */
@Composable
fun CopyRows() {
    val ui = LocalUi.current
    val copies = ui.app.copies
    val steady by copies.steady.collectAsStateWithLifecycle()
    var found by remember { mutableStateOf<Backup.Copy?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON)) { uri -> if (uri != null) ui.launch { ui.toast(if (copies.save(uri)) "Kopia zapisana" else "Nie udało się zapisać pliku") } }
    val keep = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON)) { uri -> if (uri != null) ui.launch { ui.toast(if (copies.keepIn(uri)) "Kopia zapisana, następna jutro" else "Tego pliku nie da się nadpisywać. Wybierz inne miejsce.") } }
    // Some drives call a JSON file something else, so everything can be picked and the content decides.
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) ui.launch { found = copies.read(uri); if (found == null) ui.toast("To nie jest kopia Tenda") } }

    GroupRow("Zapisz kopię", sub = "Wszystko w jednym pliku. Bez haseł", glyph = "download", iconHue = Hue.of("teal"), onClick = { save.launch("tend-${LocalDate.now()}.json") })
    GroupDivider()
    GroupSwitch(
        "Kopia codziennie", steady != null,
        sub = steady?.let { s -> if (s.failed) "Ostatnio się nie udało. Wyłącz i wybierz plik jeszcze raz." else "${s.name}, ${s.at?.let(Dates::relativeTime) ?: "jeszcze nie"}" } ?: "Nadpisuje jeden plik, który wskażesz, na przykład na Dysku Google",
        glyph = "cloud_sync", iconHue = Hue.of("teal"),
    ) { on -> if (on) keep.launch("tend-kopia.json") else copies.stop() }
    GroupDivider()
    GroupRow("Przywróć z kopii", sub = "Najpierw zobaczysz, co w niej jest", glyph = "settings_backup_restore", iconHue = Hue.of("teal"), onClick = { pick.launch(arrayOf("*/*")) })

    found?.let { c ->
        RestoreSheet(c, onDismiss = { found = null }) {
            ui.launch { val back = copies.restore(c); ui.undoable("Przywrócone", undo = back) }
        }
    }
}

private const val JSON = "application/json"

@Composable
private fun RestoreSheet(copy: Backup.Copy, onDismiss: () -> Unit, onRestore: () -> Unit) {
    FloatingSheet(onDismiss) {
        val close = LocalSheetClose.current
        SheetTitle("Przywróć z kopii", onDismiss)
        val made = copy.at?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }
        if (made != null) Text("Zrobiona ${Dates.short(made.toLocalDate())} o ${"%02d:%02d".format(made.hour, made.minute)}. W środku:", style = Ty.meta, color = Tok.text2)
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val parts = listOf(
                Triple(Kind.TASK, "check_circle", Triple("zadanie", "zadania", "zadań")), Triple(Kind.PROJECT, "folder", Triple("projekt", "projekty", "projektów")),
                Triple(Kind.RHYTHM, "autorenew", Triple("rytm", "rytmy", "rytmów")), Triple(Kind.WISH, "shopping_bag", Triple("zakup", "zakupy", "zakupów")),
                Triple(Kind.GAME, "sports_esports", Triple("gra", "gry", "gier")),
            )
            parts.forEach { (kind, glyph, w) ->
                val n = copy.count(kind)
                if (n > 0) CountTile(n, Pl.plural(n.toLong(), w.first, w.second, w.third), glyph)
            }
            if (copy.phone.isNotEmpty()) CountTile(null, "ustawienia i moduły", "settings")
        }
        Spacer(Modifier.height(16.dp))
        Text("To, co jest w kopii, wróci do stanu z pliku. Nowsze rzeczy, których w niej nie ma, zostaną. Na nowym telefonie do Librusa, Home Assistanta i serwera zalogujesz się od nowa.", style = Ty.meta, color = Tok.text2)
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Przywróć", glyph = "settings_backup_restore") { onRestore(); close() }
    }
}

@Composable
private fun CountTile(n: Int?, label: String, glyph: String) = Row(
    Modifier.clip(RoundedCornerShape(18.dp)).background(Tok.card).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Glyph(glyph, size = 20.dp, tint = Tok.accent)
    Spacer(Modifier.padding(start = 10.dp))
    if (n != null) Text("$n ", style = Ty.rowStrong)
    Text(label, style = Ty.meta, color = Tok.text2)
}
