package io.github.eapzzz.tend.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import tend.core.BalanceSnapshot
import tend.core.Pl
import tend.core.Wish
import tend.core.coverage
import tend.core.parsePriceMinor

@Composable
fun WishScreen() {
    val ui = LocalUi.current
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val bought by ui.repo.bought.collectAsStateWithLifecycle()
    val balance by ui.app.sync.balance.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Entry<Wish>?>(null) }
    var adding by remember { mutableStateOf(false) }
    var showBought by rememberSaveable { mutableStateOf(false) }
    val usable = balance?.takeIf { it.balanceMinor != null && it.status in setOf("ok", "stale") }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            ScreenHeader("Zakupy", "Na co już cię stać") { IconButton(onClick = { adding = true }) { Icon(Icons.Rounded.Add, "Dodaj") } }
            BalanceCard(balance)
        }
        items(wishes.sortedBy { it.value.createdAt }, key = { it.id }) { w ->
            WishCard(w, usable, Modifier.animateItem()) { editing = w }
        }
        if (wishes.isEmpty()) item(key = "empty") {
            EmptyState(Icons.Rounded.ShoppingBag, "Na co zbierasz?", "Dodaj większą rzecz, np. monitor albo telefon. Każda jest porównywana z saldem osobno.")
        }
        if (bought.isNotEmpty()) {
            item(key = "bought-toggle") {
                TextButton(onClick = { showBought = !showBought }, modifier = Modifier.padding(start = 12.dp).animateItem()) {
                    Text(if (showBought) "Ukryj kupione" else "Kupione (${bought.size})")
                }
            }
            if (showBought) items(bought, key = { it.id }) { w -> WishCard(w, null, Modifier.animateItem()) { editing = w } }
        }
        bottomClearance()
    }

    if (adding || editing != null) WishSheet(editing) { adding = false; editing = null }
}

@Composable
private fun BalanceCard(b: BalanceSnapshot?) {
    val text = when {
        b == null -> "Saldo pojawi się po synchronizacji z serwerem."
        b.status == "unconfigured" -> "Serwer nie ma jeszcze połączenia z Sure."
        b.balanceMinor == null -> "Nie udało się odczytać salda."
        else -> buildString {
            append("Saldo: ").append(Pl.money(b.balanceMinor!!, b.currency ?: "PLN"))
            b.accountName?.let { append(" · ").append(it) }
            b.fetchedAt?.let { append(" · ").append(Dates.relativeTime(it)) }
            if (b.status == "stale") append(" (ostatni znany odczyt)")
        }
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (b?.status == "stale" || b?.status == "error") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

@Composable
private fun WishCard(e: Entry<Wish>, balance: BalanceSnapshot?, modifier: Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val w = e.value
    val sameCurrency = balance?.currency == null || balance.currency == w.currency
    val c = if (sameCurrency) coverage(w.priceMinor, balance?.balanceMinor) else null
    val progress by animateFloatAsState((c?.percent ?: 0) / 100f, tween(600), label = "coverage")
    Surface(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.clickable(onClick = onOpen).padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(w.title, style = MaterialTheme.typography.titleMedium)
                    Text(w.priceMinor?.let { Pl.money(it, w.currency) } ?: "bez ceny", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                w.link?.let { link ->
                    IconButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) } }) { Icon(Icons.Rounded.Link, "Otwórz link") }
                }
            }
            if (w.purchasedAt == null && c != null) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(end = 12.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    if (c.affordable) "Stać cię · zostanie ${Pl.money(c.remainingMinor, w.currency)}" else "${c.percent}% · brakuje ${Pl.money(c.shortfallMinor, w.currency)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (c.affordable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (w.purchasedAt == null && !sameCurrency) {
                Text("Inna waluta niż konto — brak porównania", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WishSheet(existing: Entry<Wish>?, onClose: () -> Unit) {
    val ui = LocalUi.current
    val w = existing?.value
    var title by remember { mutableStateOf(w?.title.orEmpty()) }
    var price by remember { mutableStateOf(w?.priceMinor?.let { Pl.money(it, "PLN").removeSuffix(" zł").replace(" ", "") }.orEmpty()) }
    var link by remember { mutableStateOf(w?.link.orEmpty()) }
    var note by remember { mutableStateOf(w?.note.orEmpty()) }
    val priceMinor = parsePriceMinor(price)

    fun save(purchasedAt: Long? = w?.purchasedAt) {
        if (title.isBlank()) return
        val value = (w ?: Wish(title = "", createdAt = System.currentTimeMillis())).copy(
            title = title.trim(), priceMinor = priceMinor, link = link.trim().ifBlank { null }, note = note.trim().ifBlank { null }, purchasedAt = purchasedAt,
        )
        if (value != w) ui.launch { ui.repo.saveWish(existing?.id, value) }
    }

    ModalBottomSheet(onDismissRequest = { save(); onClose() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (existing == null) "Nowa rzecz" else "Edytuj", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(title, { title = it }, label = { Text("Co") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                price, { price = it }, label = { Text("Cena (zł)") }, singleLine = true,
                isError = price.isNotBlank() && priceMinor == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(link, { link = it }, label = { Text("Link (opcjonalnie)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(note, { note = it }, label = { Text("Notatka, np. warianty") }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (existing != null) {
                    TextButton(onClick = {
                        ui.launch { ui.repo.deleteWish(existing) }
                        ui.undoable("Usunięto: ${existing.value.title}") { ui.repo.saveWish(existing.id, existing.value) }
                        onClose()
                    }) { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(6.dp)); Text("Usuń", color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.weight(1f))
                if (existing != null && w?.purchasedAt == null) {
                    Button(onClick = { save(System.currentTimeMillis()); onClose() }) { Text("Kupione!") }
                } else if (existing == null) {
                    Button(onClick = { save(); onClose() }, enabled = title.isNotBlank()) { Text("Dodaj") }
                }
            }
        }
    }
}
