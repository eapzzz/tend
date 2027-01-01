@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.school.LibrusError
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Group
import io.github.eapzzz.tend.ui.GroupDivider
import io.github.eapzzz.tend.ui.GroupRow
import io.github.eapzzz.tend.ui.GroupSwitch
import io.github.eapzzz.tend.ui.Hue
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.SectionTitle
import io.github.eapzzz.tend.ui.SoftField
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.bottomClearance
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import tend.core.school.Diary
import tend.core.school.Marks
import tend.core.school.NewsKind

@Composable
fun SignIn(nav: MiniNav) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var seen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun go() {
        if (busy || login.isBlank() || password.isEmpty()) return
        busy = true; error = null
        ui.launch {
            try { ui.data.school.signIn(login.trim(), password); haptics.complete() } catch (e: LibrusError) { error = if (e.kind == "credentials") "Librus nie przyjął loginu lub hasła. To ma być konto Synergia, nie konto LIBRUS z adresem e-mail." else trouble(e.kind); haptics.thud() } finally { busy = false }
        }
    }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        SchoolHeader(nav, "Szkoła", "Oceny, lekcje i wiadomości z Librusa", first = true)
        Box(Modifier.fillMaxWidth().padding(vertical = 22.dp), contentAlignment = Alignment.Center) { Emblem(busy) }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftField(login, { login = it; error = null }, "Login Synergia, np. 1234567u", fills = ContentType.Username, keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Next))
            SoftField(
                password, { password = it; error = null }, "Hasło", fills = ContentType.Password, onDone = ::go, keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                visual = if (seen) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = { Glyph(if (seen) "visibility_off" else "visibility", Modifier.clip(CircleShape).clickable { seen = !seen }.padding(2.dp), size = 24.dp, tint = Tok.text2, contentDescription = if (seen) "Ukryj hasło" else "Pokaż hasło") },
            )
            AnimatedVisibility(error != null, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
                val last = remember { mutableStateOf("") }; error?.let { last.value = it }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Tok.dangerContainer).padding(14.dp)) { Glyph("error", size = 22.dp, tint = Tok.danger); Text(last.value, style = Ty.meta, color = Tok.text, modifier = Modifier.padding(start = 12.dp)) }
            }
            PrimaryButton(if (busy) "Loguję…" else "Zaloguj", enabled = !busy && login.isNotBlank() && password.isNotEmpty(), glyph = "login") { go() }
        }
        Column(Modifier.padding(horizontal = 26.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Fact("lock", "Hasło zostaje na tym telefonie, zaszyfrowane. Tend rozmawia prosto z Librusem, bez żadnego serwera po drodze.")
            Fact("info", "To nieoficjalny sposób. Librus go nie wspiera, może go kiedyś zepsuć, a jego regulamin może tego nie dopuszczać.")
        }
    }
}

@Composable
private fun Fact(glyph: String, text: String) = Row { Glyph(glyph, size = 20.dp, tint = Tok.text3); Text(text, style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(start = 12.dp)) }

/** A slow morph while waiting for the owner, Material's loading shape while waiting for Librus. */
@Composable
private fun Emblem(busy: Boolean) {
    val loop = rememberInfiniteTransition(label = "emblem")
    val p by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(3600), RepeatMode.Reverse), label = "morph")
    val turn by loop.animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "turn")
    val morph = remember { Morph(MaterialShapes.Cookie12Sided, MaterialShapes.Clover8Leaf) }
    val tint = Tok.accentContainer
    Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
        AnimatedContent(busy, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, contentAlignment = Alignment.Center, label = "busy") { b ->
            if (b) LoadingIndicator(Modifier.size(148.dp), color = Tok.accent)
            else Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else turn }.drawBehind { val path = morph.toPath(if (reducedMotionFlag) 0f else p); path.transform(Matrix().apply { scale(size.width, size.height) }); drawPath(path, tint) })
                Glyph("school", size = 68.dp, tint = Tok.onAccentContainer)
            }
        }
    }
}

// ---------------------------------------------------------------- settings

private val tellable = listOf(
    Triple("Oceny", "workspace_premium", setOf(NewsKind.MARK, NewsKind.PROPOSAL)), Triple("Odwołane lekcje i zastępstwa", "swap_horiz", setOf(NewsKind.LESSON)),
    Triple("Sprawdziany, zadania i terminarz", "quiz", setOf(NewsKind.TEST, NewsKind.HOMEWORK, NewsKind.AGENDA)), Triple("Wiadomości i ogłoszenia", "mail", setOf(NewsKind.LETTER, NewsKind.NOTICE)),
    Triple("Uwagi i pochwały", "sticky_note_2", setOf(NewsKind.REMARK)), Triple("Nieobecności", "event_busy", setOf(NewsKind.ABSENCE)),
)

@Composable
fun SchoolOptions(d: Diary, st: SchoolState) {
    val ui = LocalUi.current
    val source = ui.data.school
    val prefs by source.prefs.collectAsStateWithLifecycle()
    val account by source.account.collectAsStateWithLifecycle()
    val shared by ui.repo.prefs.collectAsStateWithLifecycle()
    var sure by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { LevelHeader("Ustawienia szkoły", st) }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("Powiadom mnie o")
                Group {
                    tellable.forEachIndexed { i, (label, glyph, kinds) ->
                        if (i > 0) GroupDivider()
                        GroupSwitch(label, kinds.none { it in prefs.quiet }, glyph = glyph) { on -> source.update { it.copy(quiet = if (on) it.quiet - kinds else it.quiet + kinds) } }
                    }
                }
                Text("Tend zagląda do Librusa co 10 minut w czasie lekcji, co 20 po południu i w wieczór przed szkołą, co godzinę w dni wolne i co 3 godziny w nocy. Otwarcie Szkoły sprawdza od razu.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp))
                SectionTitle("W planie dnia")
                Group {
                    GroupSwitch("Szkoła w Planie", shared.school, sub = "Blok od pierwszej do ostatniej lekcji, z zastępstwami i odwołanymi", glyph = "view_agenda") { on -> ui.launch { ui.repo.savePrefs(shared.copy(school = on)) } }
                    GroupDivider()
                    GroupSwitch("Bez WF-u", prefs.withoutPe, sub = "WF nie wydłuża dnia w szkole", glyph = "sports_gymnastics") { on -> source.update { it.copy(withoutPe = on) } }
                }
                SectionTitle("Progi ocen") { if (prefs.thresholds != Marks.THRESHOLDS) Text("Przywróć", style = Ty.chip, color = Tok.accent, modifier = Modifier.clip(CircleShape).clickable { source.update { it.copy(thresholds = Marks.THRESHOLDS) } }.padding(horizontal = 10.dp, vertical = 4.dp)) }
                Group {
                    prefs.thresholds.forEachIndexed { i, t ->
                        if (i > 0) GroupDivider()
                        fun step(by: Double) { val next = Math.round((t + by) * 100) / 100.0; val lo = prefs.thresholds.getOrNull(i - 1) ?: 1.0; val hi = prefs.thresholds.getOrNull(i + 1) ?: 6.0; if (next > lo && next < hi) source.update { p -> p.copy(thresholds = p.thresholds.toMutableList().also { it[i] = next }) } }
                        GroupRow("Na ${i + 2}", sub = gradeWord(i + 2), trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) { RoundButton("remove", 38.dp, label = "Niżej") { step(-0.05) }; RollingAverage(t, Ty.rowStrong, Tok.text, Modifier.padding(horizontal = 12.dp)); RoundButton("add", 38.dp, label = "Wyżej") { step(0.05) } }
                        })
                    }
                }
                Text("Każda szkoła ma swoje, zwykle w statucie. Od nich zależy prognoza i cele.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp))
                SectionTitle("Konto")
                Group {
                    GroupRow(d.me.displayName.ifBlank { "Konto Librus" }, sub = listOfNotNull(account?.takeIf { it != "demo" }, d.schoolClass?.displayName, d.school?.name).joinToString(" · "), glyph = "person", iconHue = Hue.of("deepblue"))
                    GroupDivider()
                    GroupRow(if (sure) "Na pewno? Stuknij jeszcze raz" else "Wyloguj", sub = "Usuwa z telefonu hasło i wszystko, co przyszło z Librusa", glyph = "logout", iconHue = Hue.of("red"), chevron = false) { if (sure) { st.levels.clear(); ui.launch { source.signOut() } } else sure = true }
                }
                Text("Połączenie: librus-synergia, Michał Zaniewicz, licencja MIT. Nieoficjalne, bez związku z firmą Librus.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp))
            }
        }
        bottomClearance()
    }
}
