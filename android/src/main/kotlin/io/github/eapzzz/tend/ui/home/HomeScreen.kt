@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.home

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.home.HomeError
import io.github.eapzzz.tend.home.Line
import io.github.eapzzz.tend.ui.EmptyState
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pitch
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.mini.MiniApp
import io.github.eapzzz.tend.ui.mini.MiniHeader
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.mini.StatusShade
import io.github.eapzzz.tend.ui.reducedMotion
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import tend.core.home.Room
import tend.core.home.suggest

val HomeApp = MiniApp(
    id = "home", title = "Dom", glyph = "home", base = Color(0xFFD9822B), shape = MaterialShapes.Cookie6Sided,
    words = listOf("dom", "swiatlo", "swiatla", "lampa", "lampka", "telewizor", "tv", "pilot", "rolety", "sceny", "ogrzewanie", "home assistant", "smart home"),
    line = { app -> if (app.home.house.value == null) "Połącz z Home Assistantem" else "Światła, sceny, telewizor" },
    shortcut = "Dom",
    pitch = Pitch(
        "Światła, sceny i telewizor pod kciukiem",
        listOf(
            "lightbulb" to "Kafelek, który jest też suwakiem: stuknij albo przeciągnij",
            "auto_awesome" to "Sceny i skrypty jednym dotknięciem",
            "settings_remote" to "Pilot do telewizora",
            "grid_view" to "Ten sam panel po przytrzymaniu „Więcej”, z szybkich ustawień i z widżetu",
        ),
        "Potrzebny Home Assistant. Hasło nie jest zapisywane, telefon dostaje własny klucz.",
    ),
    screen = { HomeScreen(it) },
)

@Composable
fun HomeScreen(nav: MiniNav) {
    val ui = LocalUi.current
    val source = ui.data.home
    val house by source.house.collectAsStateWithLifecycle()
    val line by source.line.collectAsStateWithLifecycle()
    /** The house forgot this phone; what is at hand waits until the owner signs in again. */
    var again by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
        AnimatedContent(
            house != null && !again,
            transitionSpec = { (fadeIn(tween(260, 90)) + scaleIn(tween(300, 90), initialScale = 0.96f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 1.03f)) }, label = "door",
        ) { inside -> if (inside) Inside(nav) { again = true } else HomeSignIn(nav) { again = false } }
    }
    // Back from a login without one.
    androidx.activity.compose.BackHandler(again) { again = false }
    LaunchedEffect(line) { if (line == Line.LIVE) again = false }
}

@Composable
private fun Inside(nav: MiniNav, onAgain: () -> Unit) {
    val h = hand()
    var sheet by remember { mutableStateOf<At?>(null) }
    var setup by rememberSaveable { mutableStateOf(false) }
    var fresh by rememberSaveable { mutableStateOf(true) }
    val stage = remember { SeekableTransitionState(false) }
    val transition = rememberTransition(stage, "setup")
    val scope = rememberCoroutineScope()
    val calm = reducedMotion()
    LaunchedEffect(setup) { if (stage.targetState != setup || stage.currentState != setup) stage.animateTo(setup) }
    PredictiveBackHandler(setup) { held ->
        try { held.collect { stage.seekTo(it.progress * 0.35f, false) }; setup = false } catch (e: CancellationException) { scope.launch { stage.animateTo(true) }; throw e }
    }
    transition.AnimatedContent(
        Modifier.fillMaxSize(),
        transitionSpec = {
            if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
            else if (targetState) (slideInVertically(Motion.spatial()) { it / 7 } + fadeIn(tween(200, 70))) togetherWith fadeOut(tween(140))
            else fadeIn(tween(200, 60)) togetherWith (slideOutVertically(Motion.spatial()) { it / 7 } + fadeOut(tween(130)))
        },
    ) { s -> Box(Modifier.fillMaxSize().background(Tok.bgTop)) { if (s) HomeSetup(h, { setup = false }) { sheet = At.Edit(it.id) } else Main(nav, h, fresh, { setup = true; fresh = false }, onAgain) { sheet = it } } }
    sheet?.let { at -> HomeSheet(at) { sheet = null } }
}

@Composable
private fun Main(nav: MiniNav, h: Hand, fresh: Boolean, onSetup: () -> Unit, onAgain: () -> Unit, onOpen: (At) -> Unit) {
    val scroll = rememberScrollState()
    val scrolled by remember { derivedStateOf { scroll.value > 40 } }
    var failed by remember { mutableStateOf<String?>(null) }
    // Nobody has chosen anything yet: the most useful things come by themselves.
    LaunchedEffect(h.picks.isEmpty(), h.line) {
        if (h.picks.isNotEmpty() || h.line != Line.LIVE) return@LaunchedEffect
        failed = null
        try { suggest(h.source.search(), Room.of(h.source.things.value)).let { if (it.isNotEmpty()) h.source.keep(it) else failed = "Home Assistant nie pokazuje niczego, czym da się sterować." } } catch (e: HomeError) { failed = words(e) }
    }
    val house by h.source.house.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        MiniHeader(nav, "Dom", null, first = true) { RoundButton("tune", 44.dp, label = "Co pod ręką", onClick = onSetup) }
        Told(h, Modifier.padding(start = 22.dp, end = 22.dp, bottom = 18.dp))
        AnimatedVisibility(h.line == Line.LOCKED) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Tok.card).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Glyph("lock", size = 24.dp, tint = Tok.danger); Text("${house?.name ?: "Home Assistant"} nie wpuszcza już tego telefonu. Ktoś mógł usunąć jego klucz. Zaloguj się, a wszystko zostanie tak, jak było.", style = Ty.meta, modifier = Modifier.padding(start = 14.dp)) }
                PrimaryButton("Zaloguj się ponownie", Modifier.padding(top = 14.dp), glyph = "login", onClick = onAgain)
            }
        }
        if (h.picks.isEmpty()) {
            if (failed != null) EmptyState("home", "Pusto", failed!!, action = { PrimaryButton("Wybierz samodzielnie", onClick = onSetup) })
            else if (h.line != Line.LOCKED) Column(Modifier.fillMaxWidth().padding(top = 72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                LoadingIndicator(Modifier.size(96.dp), color = Tok.accent)
                Text("Rozglądam się po domu", style = Ty.navTitle, modifier = Modifier.padding(top = 20.dp))
            }
        } else {
            AtHand(h, fresh, Modifier.padding(horizontal = 16.dp), onOpen = { onOpen(At.Of(it.id)) }, onRemote = { onOpen(At.Remote(it.id)) })
            Text("Stuknij, żeby przełączyć. Przeciągnij w bok, żeby ustawić ile. Przytrzymaj po resztę.", style = Ty.footnote, color = Tok.text3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 14.dp))
        }
        Spacer(Modifier.height(32.dp).navigationBarsPadding())
    }
    StatusShade(scrolled)
}
