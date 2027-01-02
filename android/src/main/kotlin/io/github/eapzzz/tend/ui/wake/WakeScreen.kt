@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.wake

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.RingActivity
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Group
import io.github.eapzzz.tend.ui.GroupDivider
import io.github.eapzzz.tend.ui.GroupRow
import io.github.eapzzz.tend.ui.GroupSwitch
import io.github.eapzzz.tend.ui.Hue
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pill
import io.github.eapzzz.tend.ui.Pitch
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.home.FatSlider
import io.github.eapzzz.tend.ui.mini.MiniApp
import io.github.eapzzz.tend.ui.mini.MiniHeader
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.mini.StatusShade
import io.github.eapzzz.tend.ui.mini.card
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.wake.WakeService
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Day
import tend.core.Pl
import tend.core.wake.Nap
import tend.core.wake.Off
import tend.core.wake.Once
import tend.core.wake.Past
import tend.core.wake.Ring
import tend.core.wake.WakePlan
import tend.core.wake.Why
import tend.core.wake.cycles

val WakeApp = MiniApp(
    id = "wake", title = "Pobudka", glyph = "alarm", base = Color(0xFFE0B020), shape = MaterialShapes.Sunny,
    words = listOf("pobudka", "budzik", "alarm", "wstawanie", "drzemka", "budzenie", "sen", "dobranoc", "nfc", "qr"),
    line = { it.wake.line() },
    shortcut = "Pobudka",
    pitch = Pitch(
        "Budzik, który wyłączysz dopiero na nogach",
        listOf(
            "alarm" to "Inna godzina na każdy dzień i „jutro inaczej” bez psucia tygodnia",
            "qr_code_scanner" to "Wyłącza go przycisk, kod z łazienki albo tag NFC",
            "bed" to "Z matą w łóżku ucicha, gdy wstaniesz, i wraca, gdy się położysz",
            "wb_twilight" to "Lampy z Domu gasną, gdy się kładziesz, i rozjaśniają się przed budzikiem",
        ),
        "Działa od razu, bez internetu. Mata i lampy wymagają Home Assistanta w module Dom.",
    ),
    screen = { WakeScreen(it) },
)

internal val PL: Locale = Locale.forLanguageTag("pl")
internal val DAYS = listOf("Poniedziałek", "Wtorek", "Środa", "Czwartek", "Piątek", "Sobota", "Niedziela")
internal val SHORT = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
private val LONG_DAY = DateTimeFormatter.ofPattern("EEEE, d MMMM", PL)
private val PAST_DAY = DateTimeFormatter.ofPattern("EEEE d.MM", PL)

/** Until when nothing that ends the alarm may change, in words; null when nothing goes on. */
internal fun lockedFor(r: Ring?): String? = when {
    r == null || r.why == Why.TEST -> null
    r.off != Off.BED -> "dopóki dzwoni"
    r.until <= System.currentTimeMillis() -> "dopóki nie wstaniesz"
    else -> "do ${hour(r.until)}"
}

/** What lies open over the screen. */
private sealed interface Over { data class Of(val day: Int) : Over; data object Other : Over; data object Code : Over; data object Tag : Over; data object Bed : Over; data object Lamps : Over; data object Nap : Over; data object Night : Over; data object NightBed : Over }

@Composable
fun WakeScreen(nav: MiniNav) {
    val ui = LocalUi.current
    val source = ui.data.wake
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val plan by source.plan.collectAsStateWithLifecycle()
    val nap by source.nap.collectAsStateWithLifecycle()
    val past by source.past.collectAsStateWithLifecycle()
    val ring by source.ring.collectAsStateWithLifecycle()
    val locked = lockedFor(ring)
    var over by remember { mutableStateOf<Over?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1_000) } }
    val askNotes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    /** An hour that can be seen must ring, also when the module was put away and this screen came from a link. */
    fun wanted() { if (!ui.data.demo) { ui.app.settings.update { it.copy(hidden = it.hidden - "wake") }; ui.app.wake.shown = true } }
    fun keep(p: WakePlan): Boolean {
        if (!source.keep(p)) { haptics.thud(); ui.toast("Zablokowane ${lockedFor(source.ring.value) ?: ""}".trim()); return false }
        wanted()
        if (!ui.data.demo && Build.VERSION.SDK_INT >= 33 && !context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) askNotes.launch(Manifest.permission.POST_NOTIFICATIONS)
        return true
    }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).navigationBarsPadding()) {
            MiniHeader(nav, "Pobudka", null, first = true)
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(4.dp))
                Next(source.next().let { remember(plan, nap, now / 1000) { it } }, locked != null, plan, now, onOther = { over = Over.Other }) { keep(it) }
                Trouble(plan)
                AnimatedVisibility(LocalTime.now().hour.let { it >= 18 || it < 4 }, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
                    Cycles(source.next()?.first, now) { ms ->
                        val at = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
                        val date = at.toLocalDate().toKotlinLocalDate()
                        val p = plan
                        if (keep(p.copy(once = Once(date, at.hour * 60 + at.minute, p.once?.let { it.date == date && it.easy } == true)))) { haptics.complete(); ui.undoable("Pobudka o ${hour(ms)}, tylko raz") { source.keep(p) } }
                    }
                }
                SectionLabel("Tydzień")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    plan.week.forEachIndexed { i, m -> DayPill(SHORT[i], DAYS[i], m.at, m.on, LocalDate.now().dayOfWeek.ordinal == i, Modifier.weight(1f)) { over = Over.Of(i) } }
                }
                SectionLabel("Drzemka")
                Nap(nap, now, { over = Over.Nap }) { n -> if (n != null) { haptics.complete(); wanted() }; source.nap(n) }
                AnimatedVisibility(locked != null, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) { Lock(ring) }
                Locked(locked) {
                    SectionLabel("Co ją wyłącza")
                    Ends(plan, ui.data.demo, { keep(plan.copy(off = it)) }) { over = when (it) { Off.CODE -> Over.Code; Off.TAG -> Over.Tag; else -> Over.Bed } }
                    AnimatedVisibility(plan.off == Off.BED, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
                        Column {
                            SectionLabel("Ile pilnuje po wstaniu")
                            Choices(listOf(0 to "Wcale", 15 to "15 min", 30 to "30 min", 60 to "1 godz.", 180 to "3 godz."), plan.guardMin) { keep(plan.copy(guardMin = it)) }
                        }
                    }
                    Sounds(plan, { keep(it) }) { over = Over.Lamps }
                }
                SectionLabel("Wieczorem")
                Group { GroupRow("Dobranoc", sub = if (plan.night.lamps.isEmpty()) "Lampy gasną, gdy się kładziesz" else "Od ${Day.label(plan.night.from)} lampy gasną, gdy się kładziesz", glyph = "bedtime", iconHue = Hue.of("night")) { if (!ui.data.demo) over = Over.Night } }
                Spacer(Modifier.height(22.dp))
                if (!ui.data.demo) {
                    PrimaryButton("Zadzwoń na próbę", glyph = "play_arrow") { ui.app.wake.test(); context.startActivity(RingActivity.intent(context)) }
                    Text("Cicho i od razu. Kończy się dokładnie tak, jak prawdziwa.", style = Ty.footnote, color = Tok.text2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                }
                Before(past)
                Spacer(Modifier.height(32.dp))
            }
        }
        StatusShade(scroll.value > 20)
    }
    when (val o = over) {
        is Over.Of -> DaySheet(plan, o.day, { over = null }) { keep(it) }
        Over.Other -> OtherSheet(plan, source.next()?.takeIf { it.second == Why.MORNING }?.first, { over = null }) { keep(it) }
        Over.Code -> CodeSheet({ over = null }) { keep(plan.copy(off = Off.CODE, code = it)) }
        Over.Tag -> TagSheet({ over = null }) { keep(plan.copy(off = Off.TAG, tag = it)) }
        Over.Bed -> BedSheet(plan, false, { over = null }) { keep(plan.copy(off = Off.BED, bed = it)) }
        Over.Lamps -> LampsSheet(plan, { over = null }) { keep(it) }
        Over.Nap -> NapSheet({ over = null }) { haptics.complete(); wanted(); source.nap(it) }
        Over.Night -> NightSheet(plan, { over = null }, { over = Over.NightBed }) { keep(it) }
        // The night needs the bed; what ends the alarm stays as it was.
        Over.NightBed -> BedSheet(plan, true, { over = Over.Night }) { keep(plan.copy(bed = it)) }
        null -> {}
    }
}

/** The next alarm, as big as it deserves. */
@Composable
private fun Next(next: Pair<Long, Why>?, held: Boolean, plan: WakePlan, now: Long, onOther: () -> Unit, onKeep: (WakePlan) -> Boolean) {
    val ui = LocalUi.current
    val yellow = Tok.palette("yellow")
    val zone = ZoneId.systemDefault()
    val at = next?.first?.let { Instant.ofEpochMilli(it).atZone(zone) }
    val lit by animateColorAsState(if (at != null) Tones.container(yellow) else Tok.card, Motion.slowEffect(), label = "hero")
    val ink = if (at != null) Tones.onContainer(yellow) else Tok.text
    val turn = if (reducedMotionFlag) 0f else rememberInfiniteTransition(label = "sun").animateFloat(0f, 360f, infiniteRepeatable(tween(90_000, easing = LinearEasing)), label = "turn").value
    // One that has rung already has nothing left to take back.
    val once = plan.once?.takeIf { o -> o.at == null || java.time.LocalDate.of(o.date.year, o.date.month.ordinal + 1, o.date.day).atTime(o.at!! / 60, o.at!! % 60).atZone(zone).toInstant().toEpochMilli() > now }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(lit)) {
        Box(Modifier.matchParentSize().wrapContentSize(Alignment.TopEnd, unbounded = true).offset(54.dp, (-54).dp).size(230.dp).graphicsLayer { rotationZ = turn; alpha = if (at != null) 0.22f else 0.06f }.clip(MaterialShapes.Sunny.toShape()).background(yellow))
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 18.dp)) {
            val title = when {
                at == null -> if (held) "Następnego budzika nie ma" else "Nic nie zadzwoni"
                next.second != Why.MORNING -> WakeService.napTitle(next.second)
                else -> when (ChronoUnit.DAYS.between(LocalDate.now(), at.toLocalDate()).toInt()) { 0 -> "Dziś"; 1 -> "Jutro"; else -> null }?.let { "$it, ${at.format(LONG_DAY)}" } ?: at.format(LONG_DAY).replaceFirstChar { it.uppercase() }
            }
            Text(title, style = Ty.chip, color = ink)
            if (at != null) AnimatedContent(hour(next.first), transitionSpec = { (slideInVertically(Motion.spatial()) { it / 2 } + fadeIn(tween(200, 60))) togetherWith (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(120))) using SizeTransform(clip = false) }, label = "hour") { Text(it, style = Ty.countdown.copy(fontSize = 84.sp, lineHeight = 90.sp), color = ink) }
            else Text("Wybierz dzień poniżej, żeby ustawić godzinę.", style = Ty.row, color = Tok.text2, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp, end = 60.dp))
            if (at != null) Text(listOfNotNull("za ${left(next.first - now)}", "tylko raz".takeIf { once != null && next.second == Why.MORNING && once.date == at.toLocalDate().toKotlinLocalDate() }, "wystarczy przycisk".takeIf { once?.easy == true && once.date == at.toLocalDate().toKotlinLocalDate() && plan.off != Off.BUTTON }).joinToString(" · "), style = Ty.meta, color = ink)
            // What was skipped or moved stays in sight until its day, with the way back.
            val skipped = once?.takeIf { it.at == null }
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (once != null) Pill(if (skipped != null) "Przywróć ${SHORT[java.time.LocalDate.of(once.date.year, once.date.month.ordinal + 1, once.date.day).dayOfWeek.ordinal]}" else "Jak co tydzień", glyph = "undo") { onKeep(plan.copy(once = null)) }
                Pill(if (at == null) "Obudź tylko raz" else "Raz inaczej", glyph = "edit_calendar") { onOther() }
                if (at != null && next.second == Why.MORNING && once == null) Pill("Pomiń", glyph = "alarm_off") {
                    val p = plan
                    if (onKeep(p.copy(once = Once(at.toLocalDate().toKotlinLocalDate())))) ui.undoable("Pominięta, tydzień bez zmian") { ui.data.wake.keep(p) }
                }
            }
        }
    }
}

internal fun left(ms: Long): String {
    val m = ((ms + 59_999) / 60_000).coerceAtLeast(0)
    return when { m < 60 -> "$m min"; m < 24 * 60 -> "${m / 60} godz." + if (m % 60 > 0) " ${m % 60} min" else ""; else -> (m / (24 * 60)).let { if (it == 1L) "1 dzień" else "$it dni" } + if (m / 60 % 24 > 0) " ${m / 60 % 24} godz." else "" }
}

/** What Android would hold against a loud alarm, with the way to change it. */
@Composable
private fun Trouble(plan: WakePlan) {
    val ui = LocalUi.current
    val context = LocalContext.current
    if (ui.data.demo) return
    val notes = context.getSystemService(NotificationManager::class.java)
    var mute by remember { mutableStateOf(!notes.areNotificationsEnabled()) }
    var small by remember { mutableStateOf(Build.VERSION.SDK_INT >= 34 && !notes.canUseFullScreenIntent()) }
    var sees by remember { mutableStateOf(mayLook(context)) }
    val blind = plan.off == Off.CODE && !sees
    LifecycleResumeEffect(Unit) { sees = mayLook(context); mute = !notes.areNotificationsEnabled(); small = Build.VERSION.SDK_INT >= 34 && !notes.canUseFullScreenIntent(); onPauseOrDispose { } }
    AnimatedVisibility(mute || small || blind, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
        Column {
            SectionLabel("Żeby na pewno zadzwoniła")
            Group {
                if (mute) GroupRow("Zezwól na powiadomienia", sub = "Bez nich nie pokaże się ekran budzika", glyph = "notifications_off", iconHue = Hue.of("red")) { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
                if (mute && (small || blind)) GroupDivider()
                if (blind) GroupRow("Zezwól na aparat", sub = "Bez niego kodu nie odczytam i wystarczy przycisk", glyph = "qr_code_scanner", iconHue = Hue.of("red")) { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }
                if (blind && small) GroupDivider()
                if (small) GroupRow("Zezwól na pełny ekran", sub = "Żeby budzik widać było na zablokowanym telefonie", glyph = "alarm", iconHue = Hue.of("red")) { context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))) }
            }
        }
    }
}

@Composable
private fun DayPill(short: String, name: String, at: Int, on: Boolean, today: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val yellow = Tok.palette("yellow")
    val bg by animateColorAsState(if (on) yellow else Tok.card, Motion.effect(), label = "day")
    val r by animateDpAsState(if (on) 26.dp else 16.dp, Motion.fastSpatial(), label = "dayShape")
    val ink = if (on) Tones.on(yellow) else Tok.text2
    Column(
        modifier.height(92.dp).clearAndSetSemantics { role = Role.Button; selected = on; contentDescription = if (on) "$name, ${Day.label(at)}" else "$name, nie dzwoni"; onClick { onClick(); true } }.card(bg, RoundedCornerShape(r), onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(short, style = Ty.weekday, color = ink)
        Spacer(Modifier.height(6.dp))
        if (on) Text(Day.label(at).removePrefix("0"), style = Ty.chip.copy(fontSize = with(LocalDensity.current) { (if (at < 600) 13 else 12).dp.toSp() }, letterSpacing = 0.sp), color = ink, maxLines = 1, softWrap = false) else Glyph("remove", size = 18.dp, tint = Tok.text3)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.size(5.dp).clip(CircleShape).background(if (today) ink else Color.Transparent))
    }
}

@Composable
private fun Nap(nap: Nap?, now: Long, onOther: () -> Unit, onNap: (Nap?) -> Unit) {
    AnimatedContent(nap, transitionSpec = { (fadeIn(tween(220, 70)) + slideInVertically(Motion.spatial()) { it / 5 }) togetherWith fadeOut(tween(110)) using SizeTransform(clip = false) }, label = "nap") { until ->
        if (until == null) Choices(listOf(20 to "20 min", 45 to "45 min", 90 to "1,5 godz.", 0 to "Inna"), null) { if (it == 0) onOther() else onNap(Nap(System.currentTimeMillis() + it * 60_000L)) }
        else Group { GroupRow("Do ${hour(until.at)}", sub = "Jeszcze ${left(until.at - now)}" + if (until.pair) " · we dwoje" else "", glyph = "hotel", iconHue = Hue.of("night"), chevron = false, trailing = { Pill("Odwołaj") { onNap(null) } }) }
    }
}

/** In the evening: where whole sleep cycles end for whoever goes to sleep now. */
@Composable
private fun Cycles(next: Long?, now: Long, onPick: (Long) -> Unit) {
    val haptics = rememberHaptics()
    val yellow = Tok.palette("yellow")
    val perRow = if (LocalDensity.current.fontScale >= 1.3f) 2 else 4
    Column {
        SectionLabel("Jeśli zaśniesz za 5 minut")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { cycles(kotlin.time.Instant.fromEpochMilliseconds(now / 60_000 * 60_000)).chunked(perRow).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { (n, t) ->
                val ms = t.toEpochMilliseconds()
                val on = next != null && abs(next - ms) < 2 * 60_000
                val bg by animateColorAsState(if (on) Tones.container(yellow) else Tok.card, Motion.effect(), label = "cycle")
                val r by animateDpAsState(if (on) 28.dp else 16.dp, Motion.fastSpatial(), label = "cycleShape")
                val ink = if (on) Tones.onContainer(yellow) else Tok.text
                val sleep = "${n * 3 / 2}${if (n % 2 == 0) "" else ",5"} godz."
                Column(
                    Modifier.weight(1f).height(72.dp).clearAndSetSemantics { role = Role.Button; selected = on; contentDescription = "Obudź o ${hour(ms)}, $sleep snu"; onClick { onPick(ms); true } }.card(bg, RoundedCornerShape(r)) { haptics.tick(); onPick(ms) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Text(hour(ms), style = Ty.rowStrong, color = ink, maxLines = 1, softWrap = false)
                    Text(sleep, style = Ty.footnote, color = if (on) ink else Tok.text2, maxLines = 1, softWrap = false)
                }
            }
        } } }
        Text("Koniec pełnego cyklu snu, więc wstaje się lżej.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(top = 8.dp, start = 8.dp))
    }
}

/** How the last mornings went. */
@Composable
private fun Before(past: List<Past>) {
    if (past.isEmpty()) return
    SectionLabel("Ostatnie pobudki")
    Group {
        past.take(5).forEachIndexed { i, p ->
            if (i > 0) GroupDivider()
            val day = Instant.ofEpochMilli(p.at).atZone(ZoneId.systemDefault()).toLocalDate()
            val name = when (ChronoUnit.DAYS.between(day, LocalDate.now()).toInt()) { 0 -> "Dziś"; 1 -> "Wczoraj"; else -> day.format(PAST_DAY).replaceFirstChar { it.uppercase() } }
            val up = p.up
            val how = when {
                up == null -> "Nikt nie wyłączył"
                up <= p.at -> "Łóżko było już puste"
                up - p.at < 60_000 -> "Cisza od razu"
                else -> "Cisza po ${left(up - p.at - 59_999)}"
            }
            GroupRow("$name, ${hour(p.at)}", sub = how + if (p.backs > 0) " · ${p.backs} ${Pl.plural(p.backs.toLong(), "powrót", "powroty", "powrotów")} do łóżka" else "", glyph = if (p.why == Why.MORNING) "alarm" else "hotel", iconHue = Hue.of(if (p.why == Why.MORNING) "marigold" else "night"), chevron = false)
        }
    }
}

/** Says what cannot be changed now, and when it can again. */
@Composable
private fun Lock(ring: Ring?) {
    // The words stay while the card leaves.
    var last by remember { mutableStateOf(ring) }
    if (ring != null) last = ring
    val yellow = Tok.palette("yellow")
    val watching = last?.loud == false
    Row(Modifier.padding(top = 22.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tones.container(yellow)).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(MaterialShapes.Cookie7Sided.toShape()).background(yellow), contentAlignment = Alignment.Center) { Glyph("lock", size = 24.dp, tint = Tones.on(yellow)) }
        Column(Modifier.padding(start = 16.dp)) {
            Text(if (watching) "Pilnuję do ${hour(last!!.until)}" else "Budzik dzwoni", style = Ty.navTitle, color = Tones.onContainer(yellow))
            Text("Co go wyłącza i jak dzwoni, zmienisz dopiero ${if (last?.off == Off.BED) "po ${hour(last!!.until)}" else "po wyłączeniu"}. Godziny następnych dni możesz od razu.", style = Ty.footnote, color = Tones.onContainer(yellow))
        }
    }
}

/** Pale and deaf while [until] says so; a tap tells why. */
@Composable
private fun Locked(until: String?, content: @Composable ColumnScope.() -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val pale by animateFloatAsState(if (until != null) 0.42f else 1f, Motion.slowEffect(), label = "locked")
    Box {
        Column(Modifier.graphicsLayer { alpha = pale }.then(if (until != null) Modifier.clearAndSetSemantics { } else Modifier), content = content)
        if (until != null) Box(Modifier.matchParentSize().semantics { contentDescription = "Ustawienia budzika, zablokowane $until" }.clickable(remember { MutableInteractionSource() }, null) { haptics.thud(); ui.toast("Zablokowane $until") })
    }
}

/** A few lengths of time side by side. */
@Composable
internal fun Choices(all: List<Pair<Int, String>>, chosen: Int?, onPick: (Int) -> Unit) {
    val haptics = rememberHaptics()
    // Large letters take more rows, not half a word.
    val big = LocalDensity.current.fontScale >= 1.3f
    val perRow = when { !big -> all.size; all.size == 4 -> 2; all.size > 3 -> 3; all.any { it.second.length > 9 } -> 2; else -> all.size }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { all.chunked(perRow).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        row.forEach { (v, label) ->
            val on = v == chosen
            val bg by animateColorAsState(if (on) Tok.accent else Tok.card, Motion.effect(), label = "choice")
            val r by animateDpAsState(if (on) 24.dp else 14.dp, Motion.fastSpatial(), label = "choiceShape")
            Box(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(r)).background(bg).clickable { haptics.tick(); onPick(v) }.semantics { selected = on }, contentAlignment = Alignment.Center) {
                Text(label, style = Ty.chip.copy(letterSpacing = 0.sp), color = if (on) Tok.onAccent else Tok.text, maxLines = 1, softWrap = false)
            }
        }
    } } }
}

/** Four ways to end it. One that is not set up yet opens its setup; the chosen one opens it again. */
@Composable
private fun Ends(plan: WakePlan, demo: Boolean, onPick: (Off) -> Unit, onSetup: (Off) -> Unit) {
    fun ready(o: Off) = when (o) { Off.BUTTON -> true; Off.CODE -> plan.code != null; Off.TAG -> plan.tag != null; Off.BED -> plan.bed != null }
    fun tap(o: Off) { if (o != Off.BUTTON && !demo && (!ready(o) || plan.off == o)) onSetup(o) else if (plan.off != o) onPick(o) }
    val context = LocalContext.current
    val tags = remember { demo || hasTags(context) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            listOf(Triple(Off.BUTTON, "touch_app", "Przycisk" to "Przesuwasz palcem"), Triple(Off.CODE, "qr_code_scanner", "Kod" to if (plan.code != null) "Kod zapamiętany" else "Z pasty do zębów")),
            listOfNotNull(Triple(Off.TAG, "contactless", "Tag NFC" to if (plan.tag != null) "Tag zapamiętany" else "Naklejka w łazience").takeIf { tags }, Triple(Off.BED, "bed", "Wstanie z łóżka" to (plan.bed?.name ?: "Mata z Home Assistanta"))),
        ).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { (o, glyph, words) -> End(glyph, words.first, words.second, plan.off == o, Modifier.weight(1f)) { tap(o) } } }
        }
    }
}

@Composable
private fun End(glyph: String, title: String, sub: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) Tok.accentContainer else Tok.card, Motion.effect(), label = "end")
    val r by animateDpAsState(if (on) 32.dp else 20.dp, Motion.fastSpatial(), label = "endShape")
    val ink = if (on) Tok.onAccentContainer else Tok.text
    val big = LocalDensity.current.fontScale >= 1.3f
    Column(modifier.height(if (big) 168.dp else 132.dp).semantics(mergeDescendants = true) { selected = on }.card(bg, RoundedCornerShape(r), onClick).padding(16.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.size(44.dp).clip(if (on) MaterialShapes.Cookie9Sided.toShape() else CircleShape).background(if (on) Tok.accent else Tok.control), contentAlignment = Alignment.Center) { Glyph(glyph, size = 24.dp, tint = if (on) Tok.onAccent else Tok.text) }
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(on, enter = fadeIn() + androidx.compose.animation.scaleIn(Motion.fastSpatial()), exit = fadeOut()) { Glyph("check_circle", size = 22.dp, tint = Tok.accent) }
        }
        Spacer(Modifier.weight(1f))
        Text(title, style = Ty.rowStrong, color = ink, maxLines = 1)
        Text(sub, style = Ty.footnote, color = if (on) ink else Tok.text2, maxLines = if (big) 2 else 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** A sound of the phone's own. [unset] says what plays until one is chosen. */
@Composable
internal fun SoundRow(label: String, unset: String?, get: () -> Uri?, onPick: (Uri?) -> Unit) {
    val ui = LocalUi.current
    val context = LocalContext.current
    var heard by remember { mutableIntStateOf(0) }
    val sound = remember(heard) { if (ui.data.demo) null else get() }
    val name = remember(heard) { if (sound == null && unset != null) unset else runCatching { RingtoneManager.getRingtone(context, sound ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)).getTitle(context) }.getOrNull() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) { onPick(androidx.core.content.IntentCompat.getParcelableExtra(r.data!!, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)); heard++ }
    }
    GroupRow(label, sub = name ?: "Domyślny dźwięk budzika", glyph = "music_note", iconHue = Hue.of("sky")) {
        if (!ui.data.demo) pick.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM).putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false).putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true).putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, sound ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)))
    }
}

@Composable
private fun Sounds(plan: WakePlan, onKeep: (WakePlan) -> Unit, onLamps: () -> Unit) {
    val ui = LocalUi.current
    SectionLabel("Jak dzwoni")
    FatSlider(plan.loud / 100f, "Głośność", "${plan.loud}%", Tok.accent, glyph = "volume_up") { onKeep(plan.copy(loud = (it * 20).roundToInt().coerceAtLeast(2) * 5)) }
    Spacer(Modifier.height(10.dp))
    Choices(listOf(0 to "Od razu", 30 to "Narasta 30 s", 60 to "Narasta 60 s"), plan.fadeSec) { onKeep(plan.copy(fadeSec = it)) }
    Spacer(Modifier.height(10.dp))
    Group {
        SoundRow("Dźwięk", null, { ui.app.wake.sound }) { ui.app.wake.sound = it }
        GroupDivider()
        GroupSwitch("Wibracje", plan.shake, glyph = "vibration", iconHue = Hue.of("periwinkle")) { onKeep(plan.copy(shake = it)) }
        GroupDivider()
        GroupRow("Wschód słońca", sub = if (plan.lamps.isEmpty()) "Lampy rozjaśniają się przed budzikiem" else "${plan.sunriseMin} min przed budzikiem", glyph = "wb_twilight", iconHue = Hue.of("marigold")) { if (!ui.data.demo) onLamps() }
    }
}
