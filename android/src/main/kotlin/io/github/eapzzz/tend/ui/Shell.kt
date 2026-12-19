package io.github.eapzzz.tend.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.Tend

/** The five places of the capsule, as Structured lays them out (owner, C27). */
enum class Tab(val label: String, val glyph: String) {
    INBOX("Inbox", "inbox"),
    PLAN("Plan", "calendar_today"),
    RHYTHMS("Rytmy", "autorenew"),
    MORE("Więcej", "more_horiz"),
    SETTINGS("Ustawienia", "settings");

    companion object {
        /** Start tab as stored, including names from 0.2's four tabs. */
        fun fromStored(name: String?): Tab = when (name) {
            "TASKS" -> PLAN
            "WISH", "GAMES" -> MORE
            else -> entries.firstOrNull { it.name == name } ?: PLAN
        }
    }
}

/** Więcej's screens keep the capsule, like tabs; detail screens use the whole height. */
private fun keepsCapsule(r: Route?) = r == null || r is Route.Project || r == Route.Wishes || r == Route.Games || r == Route.Stats || r == Route.Projects

@Composable
fun Shell(app: Tend) {
    var tab by rememberSaveable { mutableStateOf(Tab.fromStored(app.settings.ui.value.startTab)) }
    val tasksState = remember { TasksState() }
    var capturing by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val ui = remember { Ui(app, snackbar) }
    ui.selectTab = { tab = it; ui.stack.clear() }
    val haze = rememberHazeState()
    val top = ui.stack.lastOrNull()
    val calm = app.settings.ui.collectAsStateWithLifecycle().value.reducedMotion // LocalUi is not provided yet here

    BackHandler(capturing || top != null) { if (capturing) capturing = false else ui.back() }

    CompositionLocalProvider(LocalUi provides ui) {
        Surface(Modifier.fillMaxSize(), color = Ink.night, contentColor = Ink.text) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().hazeSource(haze)) {
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = { if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(120)) else (fadeIn(tween(220, delayMillis = 60)) + scaleIn(tween(260), initialScale = 0.985f)) togetherWith fadeOut(tween(90)) },
                        label = "tab",
                    ) { t ->
                        when (t) {
                            Tab.INBOX -> TasksScreen(tasksState, TaskView.INBOX)
                            Tab.PLAN -> TasksScreen(tasksState, TaskView.PLAN)
                            Tab.RHYTHMS -> RhythmsScreen()
                            Tab.MORE -> MoreScreen()
                            Tab.SETTINGS -> SettingsScreen()
                        }
                    }
                    AnimatedContent(
                        targetState = top,
                        transitionSpec = {
                            val forward = (targetState != null && initialState == null) || ui.stack.size > 1 && targetState != null
                            if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                            else if (forward) (slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(tween(180))) togetherWith fadeOut(tween(120))
                            else fadeIn(tween(160)) togetherWith (slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180)))
                        },
                        label = "route",
                    ) { r ->
                        if (r != null) Box(Modifier.fillMaxSize().background(Ink.night)) {
                            when (r) {
                                Route.Stats -> StatsScreen()
                                Route.Wishes -> WishScreen()
                                Route.Games -> GamesScreen()
                                Route.Projects -> TasksScreen(tasksState, TaskView.PROJECTS)
                                is Route.Project -> ProjectScreen(r.id)
                                is Route.Rhythm -> RhythmScreen(r.id)
                                is Route.Game -> GameScreen(r.id)
                            }
                        }
                    }
                }

                // Keeps the status bar icons readable over scrolled content.
                Box(
                    Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(Brush.verticalGradient(listOf(Tok.bgTop, Tok.bgTop.copy(alpha = 0.85f)))),
                )

                AnimatedVisibility(keepsCapsule(top), enter = fadeIn(), exit = fadeOut(tween(100)), modifier = Modifier.align(Alignment.BottomCenter)) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Capsule(tab, haze, Modifier.weight(1f)) { tab = it; ui.stack.clear() }
                        Spacer(Modifier.width(12.dp))
                        CaptureButton { capturing = true }
                    }
                }

                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp)) { data ->
                    Row(
                        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ink.surface3)
                            .padding(start = 18.dp, end = 8.dp).height(54.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(data.visuals.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 2)
                        data.visuals.actionLabel?.let { label ->
                            Text(
                                label, style = MaterialTheme.typography.labelLarge, color = Ink.marigold,
                                modifier = Modifier.clip(CircleShape).clickable { data.performAction() }.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                AnimatedVisibility(capturing, enter = fadeIn(tween(140)), exit = fadeOut(tween(140))) {
                    val shownDay = if (tab == Tab.PLAN && top == null) tasksState.day else null
                    CaptureOverlay(shownDay) { capturing = false }
                }
            }
        }
    }
}

/**
 * Structured's floating tab capsule: translucent glass over the content, icons over labels, and
 * a darker inner capsule that springs to the active item, whose glyph and label take the accent.
 */
@Composable
private fun Capsule(selected: Tab, haze: HazeState, modifier: Modifier, onSelect: (Tab) -> Unit) {
    val haptics = rememberHaptics()
    BoxWithConstraints(
        modifier
            .height(62.dp)
            .hazeGlass(
                HazeInput.Sources(haze),
                GlassStyle {
                    shape(CircleShape)
                    tint(Tok.control.copy(alpha = 0.70f))
                    optics { copy(blurRadius = dev.chrisbanes.haze.glass.OpticalSizeValue.Fixed(28.dp)) }
                    backgroundColor(Tok.sheet)
                    fallbackColor(Tok.control.copy(alpha = 0.96f))
                },
            )
            .border(0.6.dp, Color.White.copy(alpha = 0.07f), CircleShape)
            .padding(4.dp),
    ) {
        val itemWidth = maxWidth / Tab.entries.size
        val indicatorX by animateDpAsState(itemWidth * selected.ordinal, Motion.indicator(), label = "indicator")
        Box(Modifier.offset(x = indicatorX).width(itemWidth).fillMaxHeight().clip(CircleShape).background(Color.Black.copy(alpha = 0.32f)))
        Row(Modifier.fillMaxSize()) {
            Tab.entries.forEach { t ->
                val active = t == selected
                val tint by animateColorAsState(if (active) Tok.accent else Tok.text, label = "tab")
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .clickable(onClickLabel = t.label) { if (!active) haptics.tick(); onSelect(t) }
                        .semantics { this.selected = active },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Glyph(t.glyph, size = 22.dp, tint = tint)
                    Text(t.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = (-0.2).sp), color = tint, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun CaptureButton(onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        Modifier.size(62.dp).clip(CircleShape).background(Tok.accent).pressable { haptics.press(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Glyph("add", size = 30.dp, tint = Tok.onAccent, contentDescription = "Dodaj zadanie") }
}
