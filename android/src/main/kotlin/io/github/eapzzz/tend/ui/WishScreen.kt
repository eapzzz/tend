@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.material3.toShape
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.eapzzz.tend.data.Entry
import io.github.eapzzz.tend.data.Web
import kotlinx.coroutines.launch
import tend.core.BalanceSnapshot
import tend.core.Coverage
import tend.core.Pl
import tend.core.Wish
import tend.core.coverage
import tend.core.parsePriceMinor

fun wishHue(e: Entry<Wish>): Hue = e.value.hue?.let(Hue::of) ?: Hue.auto(e.id)

/** A balance worth comparing against: a fresh or last-known reading with a number in it. */
fun usableBalance(b: BalanceSnapshot?) = b?.takeIf { it.balanceMinor != null && it.status in setOf("ok", "stale") }

/** Each wish is compared with the whole balance on its own; nothing is reserved or allocated. */
fun coverageFor(w: Wish, b: BalanceSnapshot?): Coverage? =
    b?.takeIf { it.currency == null || it.currency == w.currency }?.let { coverage(w.priceMinor, it.balanceMinor) }

private val Mint get() = Hue.of("mint")

@Composable
fun WishScreen() {
    val ui = LocalUi.current
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val bought by ui.repo.bought.collectAsStateWithLifecycle()
    val balance by ui.app.sync.balance.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Entry<Wish>?>(null) }
    var adding by remember { mutableStateOf(false) }
    var showBought by rememberSaveable { mutableStateOf(false) }
    val usable = usableBalance(balance)
    // Closest to affordable first; things without a price wait at the end.
    val sorted = remember(wishes, usable) {
        wishes.sortedWith(
            compareBy<Entry<Wish>> { coverageFor(it.value, usable) == null }
                .thenByDescending { coverageFor(it.value, usable)?.percent ?: 0 }
                .thenBy { it.value.priceMinor ?: Long.MAX_VALUE },
        )
    }
    val affordable = sorted.count { coverageFor(it.value, usable)?.affordable == true }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            TabHeader("Zakupy", when {
                wishes.isEmpty() -> "Na co zbierasz?"
                usable == null -> "${wishes.size} ${Pl.plural(wishes.size.toLong(), "rzecz", "rzeczy", "rzeczy")} na liście"
                affordable == 0 -> "Nic jeszcze w zasięgu, ale idzie"
                else -> "$affordable z ${wishes.size} w zasięgu"
            }) {
                RoundIcon(Icons.Rounded.Add, "Dodaj") { adding = true }
            }
            BalanceHero(balance, Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        }
        items(sorted, key = { it.id }) { w -> WishCard(w, usable, Modifier.animateItem()) { editing = w } }
        if (wishes.isEmpty()) item(key = "empty") {
            EmptyState(
                "🛍️", "Lista jest pusta",
                "Wklej link ze sklepu, a Tend sam pobierze nazwę, zdjęcie i cenę. Każda rzecz jest porównywana z saldem osobno.",
                Modifier.animateItem(),
            ) { BigButton("Dodaj pierwszą rzecz", icon = Icons.Rounded.Add) { adding = true } }
        }
        if (bought.isNotEmpty()) {
            item(key = "bought-toggle") {
                Row(
                    Modifier.animateItem().padding(horizontal = 14.dp, vertical = 8.dp).clip(CircleShape).clickable { showBought = !showBought }.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Kupione · ${bought.size}", style = MaterialTheme.typography.labelLarge, color = Ink.muted)
                    Icon(if (showBought) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Ink.muted)
                }
            }
            if (showBought) items(bought, key = { "b-" + it.id }) { w -> WishCard(w, null, Modifier.animateItem()) { editing = w } }
        }
        bottomClearance()
    }

    if (adding || editing != null) WishSheet(editing, usable) { adding = false; editing = null }
}

@Composable
private fun BalanceHero(b: BalanceSnapshot?, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Tok.secondaryContainer)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(androidx.compose.material3.MaterialShapes.Cookie6Sided.toShape()).background(Tok.accent), contentAlignment = Alignment.Center) {
                Glyph("savings", size = 20.dp, tint = Tok.onAccent)
            }
            Spacer(Modifier.width(10.dp))
            Text(b?.accountName ?: "Saldo", style = MaterialTheme.typography.titleSmall, color = Ink.muted, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            b?.fetchedAt?.let { Meta(Dates.relativeTime(it), icon = if (b.status == "stale") Icons.Rounded.CloudOff else null, color = if (b.status == "stale") Ink.marigold else Ink.faint) }
        }
        Spacer(Modifier.height(4.dp))
        when {
            b == null -> Text("Saldo pojawi się po pierwszej synchronizacji z serwerem.", style = MaterialTheme.typography.bodyLarge, color = Ink.muted)
            b.status == "unconfigured" -> Text("Serwer nie jest jeszcze połączony z Sure.", style = MaterialTheme.typography.bodyLarge, color = Ink.muted)
            b.balanceMinor == null -> Text("Nie udało się odczytać salda. Spróbuję przy następnej synchronizacji.", style = MaterialTheme.typography.bodyLarge, color = Ink.muted)
            else -> {
                Text(Pl.money(b.balanceMinor!!, b.currency ?: "PLN"), style = MaterialTheme.typography.displayMedium)
                if (b.status == "stale") Text("Ostatni znany odczyt: serwer chwilowo nie odpowiada.", style = MaterialTheme.typography.bodySmall, color = Ink.marigold)
            }
        }
    }
}

@Composable
private fun WishCard(e: Entry<Wish>, balance: BalanceSnapshot?, modifier: Modifier, onOpen: () -> Unit) {
    val w = e.value
    val hue = wishHue(e)
    val c = coverageFor(w, balance)
    Row(
        modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(Ink.surface1).pressable(onClick = onOpen).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WishThumb(w, hue, 76.dp, dim = w.purchasedAt != null)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(w.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                w.priceMinor?.let { Pl.money(it, w.currency) } ?: "bez ceny",
                style = MaterialTheme.typography.headlineSmall, color = if (w.priceMinor == null) Ink.faint else Ink.text,
            )
            when {
                w.purchasedAt != null -> Meta("kupione ${Dates.relativeTime(w.purchasedAt!!)}", emoji = "🎉")
                c == null && w.priceMinor != null && balance != null -> Meta("inna waluta niż konto")
                c == null -> {}
                c.affordable -> Meta("stać cię, zostanie ${Pl.money(c.remainingMinor, w.currency)}", color = Mint.color)
                else -> Meta("brakuje ${Pl.money(c.shortfallMinor, w.currency)}")
            }
        }
        if (c != null && w.purchasedAt == null) {
            Spacer(Modifier.width(10.dp))
            ProgressRing(c.percent / 100f, if (c.affordable) Mint.color else hue.color, Modifier.size(54.dp), stroke = 5.dp) {
                if (c.affordable) Icon(Icons.Rounded.Check, "Stać cię", Modifier.size(22.dp), tint = Mint.color)
                else Text("${c.percent}%", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Product photo on white (shop images usually are), or the item's emoji tile. */
@Composable
fun WishThumb(w: Wish, hue: Hue, size: Dp, dim: Boolean = false) {
    var failed by remember(w.imageUrl) { mutableStateOf(false) }
    val shape = RoundedCornerShape(size * 0.28f)
    if (w.imageUrl != null && !failed) {
        Box(Modifier.size(size).alpha(if (dim) 0.5f else 1f).clip(shape).background(Color.White)) {
            AsyncImage(
                model = w.imageUrl, contentDescription = null, contentScale = ContentScale.Fit,
                onError = { failed = true }, modifier = Modifier.fillMaxSize().padding(6.dp),
            )
        }
    } else Box(Modifier.alpha(if (dim) 0.5f else 1f)) { EmojiTile(w.emoji ?: "🎁", hue, size) }
}

private fun priceText(minor: Long) = if (minor % 100 == 0L) "${minor / 100}" else "${minor / 100},%02d".format(minor % 100)

/** Shop titles often end with " | Shop name"; keep the product part. */
private fun cleanTitle(t: String) = t.split(" | ", " – ").first().trim()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WishSheet(existing: Entry<Wish>?, balance: BalanceSnapshot?, onClose: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val w0 = existing?.value
    var link by remember { mutableStateOf(w0?.link.orEmpty()) }
    var title by remember { mutableStateOf(w0?.title.orEmpty()) }
    var price by remember { mutableStateOf(w0?.priceMinor?.let(::priceText).orEmpty()) }
    var currency by remember { mutableStateOf(w0?.currency ?: "PLN") }
    var image by remember { mutableStateOf(w0?.imageUrl) }
    var emoji by remember { mutableStateOf(w0?.emoji) }
    var hueName by remember { mutableStateOf(existing?.let { wishHue(it).name } ?: Hue.all.random().name) }
    var note by remember { mutableStateOf(w0?.note.orEmpty()) }
    var fetching by remember { mutableStateOf(false) }
    var fetchNote by remember { mutableStateOf<String?>(null) }
    val hue = Hue.of(hueName)
    val priceMinor = parsePriceMinor(price)?.takeIf { it > 0 }

    /** An address typed without "https://" is still an address. */
    fun address() = link.trim().let { if (it.isEmpty() || "://" in it) it else "https://$it" }
    fun build() = (w0 ?: Wish(title = "", createdAt = System.currentTimeMillis())).copy(
        title = title.trim().ifEmpty { w0?.title.orEmpty() }, priceMinor = priceMinor, currency = currency, link = address().ifEmpty { null },
        imageUrl = image, emoji = emoji, hue = hueName, note = note.trim().ifBlank { null },
    )

    fun fetch(url: String) {
        if (fetching) return
        fetching = true
        fetchNote = null
        scope.launch {
            val p = Web.preview(url.trim())
            fetching = false
            if (p == null) { fetchNote = "Sklep nie oddał danych. Wpisz je ręcznie."; return@launch }
            if (title.isBlank()) p.title?.let { title = cleanTitle(it) }
            if (image == null) image = p.imageUrl
            // The currency belongs to the page's price, not to one typed by hand.
            if (price.isBlank()) p.priceMinor?.let { price = priceText(it); currency = p.currency ?: currency }
            val got = listOfNotNull(p.title?.let { "nazwę" }, p.imageUrl?.let { "zdjęcie" }, p.priceMinor?.let { "cenę" })
            fetchNote = if (got.isEmpty()) "Ta strona nie podaje danych produktu. Wpisz je ręcznie." else "Pobrano ${got.joinToString(", ")}."
            if (got.isNotEmpty()) haptics.confirm()
        }
    }

    TendSheet(onClose) { Column(Modifier.verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                WishThumb(build(), hue, 88.dp)
                if (image != null) Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape).background(Ink.night.copy(alpha = 0.7f)).clickable { image = null },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, "Usuń zdjęcie", Modifier.size(14.dp), tint = Ink.text) }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Box {
                    if (title.isEmpty()) Text("Co chcesz kupić?", style = MaterialTheme.typography.headlineSmall, color = Ink.faint)
                    BasicTextField(
                        title, { title = it }, maxLines = 3,
                        textStyle = MaterialTheme.typography.headlineSmall.copy(color = Ink.text), cursorBrush = SolidColor(hue.color),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (priceMinor != null) Text(Pl.money(priceMinor, currency), style = MaterialTheme.typography.titleMedium, color = Ink.muted)
            }
        }

        SectionTitle("Link do sklepu")
        SoftField(
            link, { link = it }, "Wklej link, resztę pobiorę", accent = hue.color, icon = Icons.Rounded.Link,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            trailing = {
                when {
                    fetching -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = hue.color)
                    link.isBlank() -> Pill("Wklej", hue = hue) {
                        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                        if (text.startsWith("http")) { link = text; fetch(text) } else fetchNote = "W schowku nie ma linku."
                    }
                    else -> Pill("Pobierz", hue = hue) { fetch(address()) }
                }
            },
        )
        fetchNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Ink.muted, modifier = Modifier.padding(top = 6.dp, start = 4.dp)) }

        SectionTitle("Cena")
        SoftField(
            price, { price = it }, "0", accent = hue.color,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            trailing = { Text(if (currency == "PLN") "zł" else currency, style = MaterialTheme.typography.bodyLarge, color = Ink.muted) },
        )
        coverageFor(Wish("", 0, priceMinor = priceMinor, currency = currency), balance)?.let { c ->
            Row(Modifier.padding(top = 12.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(c.percent / 100f, if (c.affordable) Mint.color else hue.color, Modifier.size(34.dp), stroke = 4.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    if (c.affordable) "Stać cię już teraz. Po zakupie zostanie ${Pl.money(c.remainingMinor, currency)}."
                    else "Saldo pokrywa ${c.percent}% ceny. Brakuje ${Pl.money(c.shortfallMinor, currency)}.",
                    style = MaterialTheme.typography.bodyMedium, color = Ink.muted,
                )
            }
        }

        if (image == null) {
            SectionTitle("Symbol")
            EmojiPicker(emoji, hue) { emoji = it }
            SectionTitle("Kolor")
            HuePicker(hueName) { hueName = it }
        }

        SectionTitle("Notatka")
        SoftField(note, { note = it }, "Rozmiar, kolor, alternatywy…", singleLine = false, accent = hue.color)

        Spacer(Modifier.height(20.dp))
        BigButton(if (existing == null) "Dodaj do listy" else "Zapisz", Modifier.fillMaxWidth(), enabled = title.isNotBlank(), color = hue.color, onColor = hue.color.onTone) {
            haptics.confirm()
            ui.launch { ui.repo.saveWish(existing?.id, build()) }
            onClose()
        }
        if (existing != null && w0 != null) {
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (w0.purchasedAt == null) Pill("Kupione", emoji = "🎉", hue = Mint) {
                    haptics.confirm()
                    val saved = build()
                    ui.launch {
                        ui.repo.saveWish(existing.id, saved.copy(purchasedAt = System.currentTimeMillis()))
                        ui.undoable("Kupione: ${saved.title}. Miłego!") { ui.repo.saveWish(existing.id, saved) }
                    }
                    onClose()
                } else Pill("Wróć na listę", icon = Icons.AutoMirrored.Rounded.Undo) {
                    ui.launch { ui.repo.saveWish(existing.id, build().copy(purchasedAt = null)) }
                    onClose()
                }
                if (link.isNotBlank()) Pill("Otwórz sklep", icon = Icons.Rounded.OpenInNew) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address()))) }
                }
                Pill("Usuń", icon = Icons.Rounded.DeleteOutline) {
                    ui.launch {
                        ui.repo.deleteWish(existing)
                        ui.undoable("Usunięto: ${w0.title}") { ui.repo.saveWish(existing.id, w0) }
                    }
                    onClose()
                }
            }
        }
    } }
}
