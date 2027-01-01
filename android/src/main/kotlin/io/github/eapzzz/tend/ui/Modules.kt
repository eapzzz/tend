@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.mini.MiniApps

/** How a module introduces itself: one line, what is inside (glyph to words) and what it cannot do without. */
class Pitch(val line: String, val inside: List<Pair<String, String>>, val needs: String)

/** A part of Tend with a tile of its own that the owner can put away; see [io.github.eapzzz.tend.data.Prefs.hidden]. */
class Module(val id: String, val title: String, val glyph: String, val shape: RoundedPolygon, val route: Route, val pitch: Pitch, private val colour: () -> Color) {
    val hue get() = colour()
}

object Modules {
    val builtIn = listOf(
        Module(
            "wishes", "Zakupy", "shopping_bag", MaterialShapes.Cookie9Sided, Route.Wishes,
            Pitch(
                "Lista życzeń, która wie, na co cię stać",
                listOf("link" to "Wklejasz link, a nazwa, cena i zdjęcie dochodzą same", "priority_high" to "Najważniejsze na górze, kupione w historii", "savings" to "Przy każdej rzeczy widać, ile jeszcze brakuje"),
                "Działa od razu. Porównanie z saldem wymaga serwera Tend.",
            ),
        ) { Hue.of("coral").color },
        Module(
            "games", "Gry", "sports_esports", MaterialShapes.Clover4Leaf, Route.Games,
            Pitch(
                "Co grasz, co czeka i na czym stanęło",
                listOf("image" to "Okładki i tytuły prosto ze Steama", "stylus_note" to "Notatka, w którym miejscu przerwana", "casino" to "Losowanie, gdy nie wiesz, co włączyć"),
                "Działa od razu, bez konta Steam.",
            ),
        ) { Tones.fill(Color(0xFF7A4FC9), Tok.accent) },
        Module(
            "stats", "Wgląd", "insights", MaterialShapes.Sunny, Route.Stats,
            Pitch(
                "Jak ci idzie, bez oceniania",
                listOf("bar_chart" to "Ile zrobione w kolejnych tygodniach", "schedule" to "W które dni kończysz najwięcej", "folder" to "Co się dzieje w projektach"),
                "Liczy się na telefonie, z twoich zadań.",
            ),
        ) { Hue.of("leaf").color },
    )
    val all: List<Module> = builtIn + MiniApps.all.map { Module(it.id, it.title, it.glyph, it.shape, Route.Mini(it.id), it.pitch) { it.hue } }
}

/** Moduły: the shelf. What is on has its colour and shape; what is not waits grey and round. */
@Composable
fun ModulesScreen() {
    val ui = LocalUi.current
    val settings = ui.app.settings
    val prefs by settings.ui.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    fun put(id: String, on: Boolean) = settings.update { it.copy(hidden = if (on) it.hidden - id else it.hidden + id) }
    Column(Modifier.fillMaxSize().background(Tok.bgTop).verticalScroll(rememberScrollState())) {
        TabHeader("Moduły", "Włącz to, z czego korzystasz. Reszta znika z ekranu i nic nie robi w tle.")
        Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Modules.all.forEach { m ->
                ModuleCard(
                    m, on = prefs.shows(m.id), open = open == m.id,
                    onToggle = { open = if (open == m.id) null else m.id },
                    onAdd = { put(m.id, true) },
                    onHide = { put(m.id, false); open = null; ui.undoable("${m.title}: schowane. Dane zostają.") { put(m.id, true) } },
                )
            }
        }
        Spacer(Modifier.height(32.dp).navigationBarsPadding())
    }
}

@Composable
private fun ModuleCard(m: Module, on: Boolean, open: Boolean, onToggle: () -> Unit, onAdd: () -> Unit, onHide: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    // Springs past the end: the shape overshoots a little as it blooms. Colour follows without bouncing.
    val bloom by animateFloatAsState(if (on) 1f else 0f, if (reducedMotionFlag) tween(0) else Motion.slowSpatial(), label = "bloom")
    val warm by animateFloatAsState(if (on) 1f else 0f, Motion.slowEffect(), label = "warm")
    var burst by remember { mutableIntStateOf(0) }
    val card = lerp(Tok.card, Tones.container(m.hue), warm)
    val ink = lerp(Tok.text, Tones.onContainer(m.hue), warm)
    val soft = lerp(Tok.text2, Tones.onContainer(m.hue).copy(alpha = 0.75f), warm)
    val seed = remember(m, Tok.accent) {
        val own = Tones.onContainer(m.hue)
        Seed(m.title, m.pitch.line, m.glyph, m.shape, m.hue, m.hue.onTone, Tones.container(m.hue), own, own.copy(alpha = 0.75f))
    }
    val morph = remember(m) { Morph(MaterialShapes.Circle, m.shape) }
    val control = Tok.control
    val hue = m.hue
    // Follows the card down as it opens, so the description is never left below the edge.
    val view = remember { BringIntoViewRequester() }
    var height by remember { mutableIntStateOf(0) }
    LaunchedEffect(height) { if (open) view.bringIntoView() }
    Column(
        Modifier.fillMaxWidth().bringIntoViewRequester(view).onSizeChanged { height = it.height }.grows(m.route, seed, Seeds.front).clip(RoundedCornerShape(seed.corner)).drawBehind { drawRect(card) }
            .clickable(onClickLabel = if (open) "Zwiń opis" else "Pokaż opis", role = Role.Button) { haptics.tick(); onToggle() }
            .semantics { stateDescription = if (on) "Włączony" else "Niewłączony" },
    ) {
        Row(Modifier.padding(start = 16.dp, end = 14.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.seed { seed.icon = it }.size(60.dp), contentAlignment = Alignment.Center) {
                Burst(burst, hue, Modifier.size(104.dp))
                Box(
                    Modifier.fillMaxSize().graphicsLayer { rotationZ = -70f * (1f - bloom); val s = lerp(0.88f, 1f, bloom); scaleX = s; scaleY = s }.drawBehind {
                        val path = morph.toPath(bloom.coerceIn(0f, 1f)); path.transform(Matrix().apply { scale(size.width, size.height) })
                        drawPath(path, lerp(control, hue, warm))
                    },
                )
                Glyph(m.glyph, size = 30.dp, tint = lerp(Tok.text2, hue.onTone, warm))
            }
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 10.dp)) {
                Text(m.title, style = Ty.navTitle, color = ink, maxLines = 1, modifier = Modifier.semantics { heading() }.seed { seed.title = it })
                Text(m.pitch.line, style = Ty.footnote, color = soft, modifier = Modifier.padding(top = 2.dp).seed { seed.sub = it })
            }
            GetButton(on, hue) {
                if (on) ui.open(m.route) else { haptics.press(); burst++; onAdd() }
            }
        }
        AnimatedVisibility(open, enter = expandVertically(Motion.spatial(), expandFrom = Alignment.Top) + fadeIn(tween(180, 60)), exit = shrinkVertically(Motion.spatial(), shrinkTowards = Alignment.Top) + fadeOut(tween(90))) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
                m.pitch.inside.forEach { (glyph, words) ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(glyph, size = 22.dp, tint = lerp(Tok.text2, hue, warm))
                        Text(words, style = Ty.meta, color = ink, modifier = Modifier.padding(start = 14.dp))
                    }
                }
                Row(Modifier.padding(top = 8.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.pitch.needs, style = Ty.footnote, color = soft, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
                    if (on) {
                        Spacer(Modifier.width(12.dp))
                        Text("Schowaj", style = Ty.chip, color = ink, modifier = Modifier.clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button) { haptics.tick(); onHide() }.padding(horizontal = 14.dp, vertical = 13.dp))
                    }
                }
            }
        }
    }
}

/** As in every app store: first it gets the thing, then it opens it. */
@Composable
private fun GetButton(on: Boolean, hue: Color, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val round by animateFloatAsState(if (pressed) 12f else 22f, Motion.fastSpatial(), label = "corner")
    val warm by animateFloatAsState(if (on) 1f else 0f, Motion.slowEffect(), label = "warm")
    Box(
        Modifier.clip(RoundedCornerShape(round.dp)).background(lerp(Tok.accent, hue, warm))
            .clickable(source, ripple(), role = Role.Button, onClick = onClick).heightIn(min = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            on, transitionSpec = { fadeIn(tween(160, 80)) togetherWith fadeOut(tween(80)) using SizeTransform(clip = false) { _, _ -> Motion.fastSpatial() } },
            contentAlignment = Alignment.Center, label = "get",
        ) { has -> Text(if (has) "Otwórz" else "Dodaj", style = Ty.chip, color = lerp(Tok.onAccent, hue.onTone, warm), modifier = Modifier.padding(horizontal = 18.dp)) }
    }
}
