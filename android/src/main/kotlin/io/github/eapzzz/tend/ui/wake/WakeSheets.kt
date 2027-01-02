@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.wake

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.home.HomeError
import io.github.eapzzz.tend.home.Line
import io.github.eapzzz.tend.ui.Burst
import io.github.eapzzz.tend.ui.FloatingSheet
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Group
import io.github.eapzzz.tend.ui.GroupDivider
import io.github.eapzzz.tend.ui.GroupRow
import io.github.eapzzz.tend.ui.GroupSwitch
import io.github.eapzzz.tend.ui.Hue
import io.github.eapzzz.tend.ui.LocalSheetClose
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.TimeWheel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.home.FatSlider
import io.github.eapzzz.tend.ui.home.words
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.wake.Wake
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.datetime.toKotlinLocalDate
import tend.core.home.Kind
import tend.core.home.Thing
import tend.core.home.shines
import tend.core.wake.BedSensor
import tend.core.wake.Morning
import tend.core.wake.Nap
import tend.core.wake.Off
import tend.core.wake.Once
import tend.core.wake.WakePlan

@Composable
private fun Top(title: String, sub: String? = null) {
    Text(title, style = Ty.navTitle, color = Tok.text, modifier = Modifier.padding(start = 6.dp))
    if (sub != null) Text(sub, style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(start = 6.dp, top = 4.dp, end = 6.dp))
}

/** The quiet second answer under the big button. */
@Composable
private fun Second(label: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(48.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Text(label, style = Ty.button, color = Tok.text2) }
}

/** One hour, for one day or for several at once. */
@Composable
internal fun DaySheet(plan: WakePlan, day: Int, onDismiss: () -> Unit, onKeep: (WakePlan) -> Boolean) = FloatingSheet(onDismiss, scroll = false) {
    val close = LocalSheetClose.current
    val haptics = rememberHaptics()
    var at by remember { mutableIntStateOf(plan.week[day].at) }
    var days by remember { mutableStateOf(setOf(day)) }
    fun put(on: Boolean) { if (onKeep(plan.copy(week = plan.week.mapIndexed { i, m -> if (i in days) Morning(if (on) at else m.at, on) else m }))) { haptics.complete(); close() } }
    Top(if (days.size == 1) DAYS[days.first()] else named(days))
    Spacer(Modifier.height(10.dp))
    TimeWheel(at, 0) { at = it }
    SectionLabel("Ta sama godzina")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DAYS.forEachIndexed { i, name ->
            val on = i in days
            val bg by animateColorAsState(if (on) Tok.accent else Tok.control, Motion.effect(), label = "same")
            val r by animateDpAsState(if (on) 22.dp else 14.dp, Motion.fastSpatial(), label = "sameShape")
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(r)).background(bg).clickable(i != day || days.size > 1) { haptics.tick(); days = if (on) (days - i).ifEmpty { days } else days + i }.semantics { selected = on; contentDescription = name }, contentAlignment = Alignment.Center) {
                Text(SHORT[i], style = Ty.chip, color = if (on) Tok.onAccent else Tok.text)
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    PrimaryButton("Budź o ${tend.core.Day.label(at).removePrefix("0")}", glyph = "alarm") { put(true) }
    if (days.any { plan.week[it].on }) Second(if (days.size == 1) "Nie budź w ten dzień" else "Nie budź w te dni") { put(false) }
}

private fun named(days: Set<Int>) = when (days) { (0..4).toSet() -> "Dni robocze"; setOf(5, 6) -> "Weekend"; (0..6).toSet() -> "Codziennie"; else -> days.sorted().joinToString(", ") { DAYS[it].lowercase() }.replaceFirstChar { it.uppercase() } }

/** The coming morning, differently, with the week left alone. */
@Composable
internal fun OtherSheet(plan: WakePlan, next: Long?, onDismiss: () -> Unit, onKeep: (WakePlan) -> Boolean) = FloatingSheet(onDismiss, scroll = false) {
    val close = LocalSheetClose.current
    val haptics = rememberHaptics()
    val was = remember { next?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) } }
    var at by remember { mutableIntStateOf(was?.let { it.hour * 60 + it.minute } ?: plan.week[LocalDate.now().plusDays(1).dayOfWeek.ordinal].at) }
    // With nothing ahead it is for the next time the clock shows this hour.
    val date = was?.toLocalDate() ?: if (LocalTime.of(at / 60, at % 60) > LocalTime.now()) LocalDate.now() else LocalDate.now().plusDays(1)
    var easy by remember { mutableStateOf(plan.once?.takeIf { it.date == date.toKotlinLocalDate() }?.easy == true) }
    fun put(o: Once) { if (onKeep(plan.copy(once = o))) { haptics.complete(); close() } }
    Top(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", PL)).replaceFirstChar { it.uppercase() }, "Tylko ten jeden raz. Tydzień zostaje, jak jest.")
    Spacer(Modifier.height(10.dp))
    TimeWheel(at, 0) { at = it }
    Spacer(Modifier.height(16.dp))
    if (plan.off != Off.BUTTON) { Group { GroupSwitch("Wystarczy przycisk", easy, sub = "Na noc poza domem", glyph = "touch_app", iconHue = Hue.of("sky")) { easy = it } }; Spacer(Modifier.height(16.dp)) }
    PrimaryButton("Budź o ${tend.core.Day.label(at).removePrefix("0")}", glyph = "alarm") { put(Once(date.toKotlinLocalDate(), at, easy)) }
    if (was != null) Second("Tego dnia nie budź") { put(Once(date.toKotlinLocalDate())) }
}

/** Any code that hangs or stands where the owner should be when they are awake. */
@Composable
internal fun CodeSheet(onDismiss: () -> Unit, onCode: (String) -> Boolean) = FloatingSheet(onDismiss) {
    val context = LocalContext.current
    val close = LocalSheetClose.current
    val haptics = rememberHaptics()
    var may by remember { mutableStateOf(mayLook(context)) }
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { may = it; asked = true }
    LaunchedEffect(Unit) { if (!may) ask.launch(Manifest.permission.CAMERA) }
    var torch by remember { mutableStateOf(false) }
    var blind by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(done) { if (done != null) { delay(1_300); close() } }
    Top("Kod, który ją wyłącza", "Weź coś, co stoi daleko od łóżka: pastę do zębów, kawę, płyn do naczyń. Kod w paski i QR działają tak samo.")
    Spacer(Modifier.height(18.dp))
    Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(280.dp).clip(MaterialShapes.Cookie12Sided.toShape()).background(Tok.card), contentAlignment = Alignment.Center) {
            AnimatedContent(if (done != null) 2 else if (may && !blind) 1 else 0, transitionSpec = { (fadeIn(tween(220)) + scaleIn(Motion.spatial(), 0.85f)) togetherWith fadeOut(tween(140)) }, contentAlignment = Alignment.Center, label = "code") { at ->
                when (at) {
                    2 -> Box(Modifier.fillMaxSize().background(Tok.accent), contentAlignment = Alignment.Center) { Glyph("check", size = 96.dp, tint = Tok.onAccent) }
                    1 -> Scanner(torch, Modifier.fillMaxSize(), onBlind = { blind = true }) { text, square -> if (done == null && onCode(Wake.print(text))) { haptics.complete(); done = if (square) "Kod QR zapamiętany" else "Kod w paski zapamiętany" } else if (done == null) close() }
                    else -> Column(Modifier.padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) { Glyph("qr_code_scanner", size = 56.dp, tint = Tok.text3); Text(if (blind) "Aparat nie odpowiada." else "Potrzebny aparat.", style = Ty.meta, color = Tok.text2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp)) }
                }
            }
        }
        Burst(if (done != null) 1 else 0, Tok.accent, Modifier.requiredSize(360.dp))
    }
    Spacer(Modifier.height(16.dp))
    Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
        when {
            done != null -> Text(done!!, style = Ty.rowStrong, color = Tok.text)
            !may && asked -> PrimaryButton("Otwórz ustawienia Androida") { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))) }
            may && !blind -> RoundButton("flashlight_on", 56.dp, bg = if (torch) Tok.accent else Tok.control, tint = if (torch) Tok.onAccent else Tok.text, label = if (torch) "Zgaś latarkę" else "Zapal latarkę") { torch = !torch }
        }
    }
    Text("Nie da się go odczytać? Po pięciu minutach dzwonienia wystarczy palec.", style = Ty.footnote, color = Tok.text3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
}

@Composable
internal fun TagSheet(onDismiss: () -> Unit, onTag: (String) -> Boolean) = FloatingSheet(onDismiss) {
    val context = LocalContext.current
    val close = LocalSheetClose.current
    val haptics = rememberHaptics()
    var done by remember { mutableStateOf(false) }
    var fickle by remember { mutableStateOf(false) }
    val on = remember { android.nfc.NfcAdapter.getDefaultAdapter(context)?.isEnabled == true }
    LaunchedEffect(done) { if (done) { delay(1_300); close() } }
    if (on) TagReader { id -> if (done) Unit else if (id == null) { haptics.thud(); fickle = true } else if (onTag(id)) { haptics.complete(); done = true } else close() }
    Top("Tag, który ją wyłącza", "Przyklej go daleko od łóżka i przyłóż do niego teraz tył telefonu. Nic na nim nie zapisuję.")
    Spacer(Modifier.height(18.dp))
    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
        io.github.eapzzz.tend.ui.mini.Emblem(on && !done, if (done) "check" else "contactless")
        Burst(if (done) 1 else 0, Tok.accent, Modifier.requiredSize(300.dp))
    }
    Spacer(Modifier.height(16.dp))
    when {
        done -> Text("Tag zapamiętany", style = Ty.rowStrong, color = Tok.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        !on -> PrimaryButton("Włącz NFC") { context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
        fickle -> Text("Ta karta przedstawia się za każdym razem inaczej, jak karty płatnicze i telefony. Weź zwykłą naklejkę NFC.", style = Ty.meta, color = Tok.palette("orange"), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        else -> Text("Rano najpierw odblokujesz telefon: Android czyta tagi tylko wtedy.", style = Ty.footnote, color = Tok.text3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/** Which sensor is the bed, and for one that speaks in numbers, from which number on it means a person. */
@Composable
internal fun BedSheet(plan: WakePlan, night: Boolean, onDismiss: () -> Unit, onBed: (BedSensor) -> Boolean) = FloatingSheet(onDismiss) {
    val ui = LocalUi.current
    val close = LocalSheetClose.current
    val haptics = rememberHaptics()
    val home = ui.app.home
    val house by home.house.collectAsStateWithLifecycle()
    if (night) Top("Twoje łóżko", "Po nim poznam, że się kładziesz albo wstajesz.") else Top("Łóżko, które ją wyłącza", "Dzwoni, póki leżysz. Ucicha dwie sekundy po wstaniu.")
    Spacer(Modifier.height(16.dp))
    if (house == null) {
        Text("Potrzebna mata albo czujnik obecności w Home Assistant. Najpierw połącz z nim Dom.", style = Ty.row, color = Tok.text2, modifier = Modifier.padding(horizontal = 6.dp))
        Spacer(Modifier.height(18.dp))
        PrimaryButton("Połącz Dom", glyph = "home") { close(); ui.openLink("mini/home") }
        return@FloatingSheet
    }
    var all by remember { mutableStateOf<List<Thing>?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var again by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf(plan.bed) }
    LaunchedEffect(again) { failed = null; try { all = home.beds() } catch (e: HomeError) { failed = words(e) } }
    LaunchedEffect(Unit) { home.watch() }
    val things by home.things.collectAsStateWithLifecycle()
    val line by home.line.collectAsStateWithLifecycle()
    DisposableEffect(chosen?.id) { home.also("sheet", setOfNotNull(chosen?.id)); onDispose { home.also("sheet", emptySet()) } }
    var battery by remember(chosen?.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(chosen?.id) { chosen?.let { battery = try { home.battery(it.id) } catch (e: HomeError) { null } } }
    val bed = chosen
    when {
        bed != null -> {
            val t = things[bed.id].takeIf { line == Line.LIVE }
            val value = t?.state?.toDoubleOrNull()
            val says = bed.says(t)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(if (says == true) Tok.accentContainer else Tok.card).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(if (says == true) MaterialShapes.Cookie9Sided.toShape() else CircleShape).background(if (says == true) Tok.accent else Tok.control), contentAlignment = Alignment.Center) { Glyph(if (says == true) "hotel" else "bed", size = 30.dp, tint = if (says == true) Tok.onAccent else Tok.text) }
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(when (says) { true -> "Ktoś leży"; false -> "Łóżko puste"; null -> "Czujnik milczy" }, style = Ty.taskTitle, color = Tok.text)
                    Text(listOfNotNull(bed.name, value?.takeIf { bed.over != null }?.let { "teraz ${it.roundToInt()}" }, battery?.let { "bateria $it%" }).joinToString(" · "), style = Ty.meta, color = Tok.text2)
                }
            }
            if (bed.over != null) {
                // The heaviest it has been: whoever picks the mat standing next to it only has to lie down once.
                var top by remember(bed.id) { mutableDoubleStateOf(maxOf(bed.over!! / BedSensor.SHARE, value ?: 0.0)) }
                var mine by remember(bed.id) { mutableStateOf(plan.bed?.id == bed.id) }
                LaunchedEffect(value) { if (value != null && value > top) { top = value; if (!mine) chosen = bed.copy(over = BedSensor.guess(value)) } }
                val most = top * 1.15
                SectionLabel("Od ilu to człowiek")
                FatSlider((bed.over!! / most).toFloat(), "Próg", "${bed.over!!.roundToInt()}", Tok.accent, glyph = "bed") { v -> mine = true; chosen = bed.copy(over = (v * most).roundToInt().coerceAtLeast(1).toDouble()) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 6.dp, end = 6.dp)) { Text("Połóż się na chwilę, to ustawię go sam: trochę poniżej połowy tego, co widać, gdy leżysz. Potem wstań i zobacz, czy u góry się zmienia.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.weight(1f)); Text("${bed.over!!.roundToInt()}", style = Ty.rowStrong, color = Tok.text, modifier = Modifier.padding(start = 12.dp)) }
            } else Text("Połóż się i wstań: u góry ma się zmieniać.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(top = 10.dp, start = 6.dp))
            Spacer(Modifier.height(20.dp))
            PrimaryButton("To moje łóżko", glyph = "check") { if (onBed(bed)) { haptics.complete(); close() } }
            Second("Inny czujnik") { chosen = null }
        }
        failed != null -> { Text(failed!!, style = Ty.row, color = Tok.text2, modifier = Modifier.padding(horizontal = 6.dp)); Spacer(Modifier.height(16.dp)); PrimaryButton("Spróbuj ponownie") { again++ } }
        all == null -> Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Tok.accent) }
        all!!.isEmpty() -> Text("Nie widzę w Home Assistant niczego, co wyglądałoby na czujnik łóżka. Nazwij go tak, żeby było w nim słowo „łóżko” albo „bed”.", style = Ty.row, color = Tok.text2, modifier = Modifier.padding(horizontal = 6.dp))
        else -> Group {
            all!!.take(12).forEachIndexed { i, t ->
                if (i > 0) GroupDivider()
                val n = t.state.toDoubleOrNull()
                GroupRow(t.name, sub = n?.let { "teraz ${it.roundToInt()}" } ?: if (t.on) "ktoś jest" else "pusto", glyph = "bed", iconHue = Hue.of("night")) { haptics.tick(); chosen = BedSensor(t.id, t.name, if (t.domain == "sensor") BedSensor.guess(n ?: 0.0) else null) }
            }
        }
    }
}

/** Lamps that rise with the owner. Only ones that can be dimmed: a lamp at full in one second is no sunrise. */
@Composable
internal fun LampsSheet(plan: WakePlan, onDismiss: () -> Unit, onKeep: (WakePlan) -> Boolean) = FloatingSheet(onDismiss) {
    val ui = LocalUi.current
    val close = LocalSheetClose.current
    val home = ui.app.home
    val house by home.house.collectAsStateWithLifecycle()
    val picks by home.picks.collectAsStateWithLifecycle()
    val things by home.things.collectAsStateWithLifecycle()
    LaunchedEffect(house) { if (house != null) home.watch() }
    Top("Wschód słońca", "Lampy rosną od jednego procenta do pełni, najcieplejszym światłem, jakie mają.")
    Spacer(Modifier.height(16.dp))
    val lamps = picks.mapNotNull { p -> things[p.id]?.takeIf { it.kind == Kind.LIGHT && (it.dims || p.id in plan.lamps) }?.let { p to it } }
    if (lamps.isEmpty()) {
        Text(if (house == null) "Lampy bierze z Domu, więc najpierw połącz go z Home Assistantem." else "W Domu nie masz pod ręką żadnej lampy, którą da się przyciemnić. Dodaj ją tam, a pojawi się tutaj.", style = Ty.row, color = Tok.text2, modifier = Modifier.padding(horizontal = 6.dp))
        Spacer(Modifier.height(18.dp))
        PrimaryButton("Otwórz Dom", glyph = "home") { close(); ui.openLink("mini/home") }
        return@FloatingSheet
    }
    Group {
        lamps.forEachIndexed { i, (p, t) ->
            if (i > 0) GroupDivider()
            GroupSwitch(p.name ?: t.name, p.id in plan.lamps, glyph = "lightbulb", iconHue = Hue.of("marigold")) { on -> onKeep(plan.copy(lamps = if (on) plan.lamps + p.id else plan.lamps - p.id)) }
        }
    }
    SectionLabel("Ile wcześniej")
    Choices(listOf(5 to "5 min", 10 to "10 min", 20 to "20 min", 30 to "30 min"), plan.sunriseMin) { onKeep(plan.copy(sunriseMin = it)) }
    Spacer(Modifier.height(8.dp))
    Text("Lampy, która już się świeci albo którą ruszysz w trakcie, nie dotykam.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(6.dp))
}

/** A nap until any hour within twelve. */
@Composable
internal fun NapSheet(onDismiss: () -> Unit, onNap: (Nap) -> Unit) = FloatingSheet(onDismiss, scroll = false) {
    val ui = LocalUi.current
    val close = LocalSheetClose.current
    var now by remember { mutableStateOf(java.time.ZonedDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = java.time.ZonedDateTime.now() } }
    var at by remember { mutableIntStateOf((now.hour * 60 + now.minute + 64) / 5 * 5 % (24 * 60)) }
    var pair by remember { mutableStateOf(false) }
    val end = now.toLocalDate().atTime(at / 60, at % 60).atZone(now.zone).let { if (it > now) it else it.toLocalDate().plusDays(1).atTime(at / 60, at % 60).atZone(now.zone) }
    val long = end.toInstant().toEpochMilli() - now.toInstant().toEpochMilli()
    Top("Drzemka", "Najpierw dzwoni łagodnie, a po ${if (pair) 5 else 10} minutach na całego.")
    Spacer(Modifier.height(10.dp))
    TimeWheel(at, 0) { at = it }
    Spacer(Modifier.height(16.dp))
    Group {
        GroupSwitch("We dwoje", pair, sub = "Łagodna część trwa 5 minut zamiast 10", glyph = "favorite", iconHue = Hue.of("rose")) { pair = it }
        GroupDivider()
        SoundRow("Łagodny dźwięk", "Ten sam co rano, tylko ciszej", { ui.app.wake.gentle }) { ui.app.wake.gentle = it }
    }
    Spacer(Modifier.height(20.dp))
    val far = long > 12 * 3_600_000L
    PrimaryButton(if (far) "Najwyżej 12 godzin" else "Śpij ${left(long)}", enabled = !far, glyph = "hotel") { onNap(Nap(end.toInstant().toEpochMilli(), pair)); close() }
}

/** Which lamps go out as somebody lies down, from when on, and what is left for whoever gets up at night. */
@Composable
internal fun NightSheet(plan: WakePlan, onDismiss: () -> Unit, onBed: () -> Unit, onKeep: (WakePlan) -> Boolean) = FloatingSheet(onDismiss) {
    val ui = LocalUi.current
    val close = LocalSheetClose.current
    val home = ui.app.home
    val house by home.house.collectAsStateWithLifecycle()
    val picks by home.picks.collectAsStateWithLifecycle()
    val things by home.things.collectAsStateWithLifecycle()
    LaunchedEffect(house) { if (house != null) home.watch() }
    val night = plan.night
    fun put(n: tend.core.wake.Night) = onKeep(plan.copy(night = n))
    Top("Dobranoc", "Kładziesz się, a lampy powoli gasną. Wstajesz w nocy, a zapala się nikłe światło.")
    Spacer(Modifier.height(16.dp))
    val lamps = picks.mapNotNull { p -> things[p.id]?.takeIf { it.shines || it.kind == Kind.SWITCH || p.id in night.lamps }?.let { p to it } }.sortedByDescending { (_, t) -> t.dims }
    if (house == null || lamps.isEmpty()) {
        Text(if (house == null) "Lampy i łóżko bierze z Domu, więc najpierw połącz go z Home Assistantem." else "W Domu nie masz pod ręką żadnej lampy. Dodaj ją tam, a pojawi się tutaj.", style = Ty.row, color = Tok.text2, modifier = Modifier.padding(horizontal = 6.dp))
        Spacer(Modifier.height(18.dp))
        PrimaryButton("Otwórz Dom", glyph = "home") { close(); ui.openLink("mini/home") }
        return@FloatingSheet
    }
    if (plan.bed == null) {
        Text("O tym, że leżysz, mówi mata albo czujnik obecności w łóżku.", style = Ty.row, color = Tok.text2, modifier = Modifier.padding(horizontal = 6.dp))
        Spacer(Modifier.height(18.dp))
        PrimaryButton("Wybierz czujnik łóżka", glyph = "bed") { onBed() }
        return@FloatingSheet
    }
    Group {
        lamps.forEachIndexed { i, (p, t) ->
            if (i > 0) GroupDivider()
            GroupSwitch(p.name ?: t.name, p.id in night.lamps, sub = if (t.dims) null else "Bez przyciemniania, zgaśnie w połowie", glyph = "lightbulb", iconHue = Hue.of("marigold")) { on -> put(night.copy(lamps = if (on) night.lamps + p.id else night.lamps - p.id)) }
        }
    }
    // 18:00 to 3:00, a quarter at a time.
    fun hourAt(v: Float) = (EVE + (v * LATEST / 15).roundToInt() * 15) % (24 * 60)
    var held by remember { mutableStateOf<Float?>(null) }
    val from = tend.core.Day.label(held?.let(::hourAt) ?: night.from)
    SectionLabel("Od $from")
    FatSlider(((night.from - EVE + 24 * 60) % (24 * 60)) / LATEST, "Od godziny", from, Tok.accent, glyph = "bedtime", onMove = { held = it }) { v -> put(night.copy(from = hourAt(v))) }
    SectionLabel("Gdy wstaniesz w nocy")
    Choices(listOf(0 to "Ciemno", 1 to "1%", 10 to "10%", 25 to "25%"), night.glow) { put(night.copy(glow = it)) }
    Spacer(Modifier.height(10.dp))
    Text("Gasną o procent na sekundę, aż do wschodu słońca albo budzika. Lampy, którą ruszysz w trakcie, nie dotykam. Telefon musi być w domowej sieci.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(horizontal = 6.dp))
    Second("Zmień czujnik łóżka") { onBed() }
}

private const val EVE = 18 * 60
private const val LATEST = 9 * 60f
