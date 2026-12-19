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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleOut
import androidx.compose.ui.graphics.graphicsLayer
import io.github.eapzzz.tend.data.Entry
import tend.core.Task
import androidx.compose.foundation.layout.statusBarsPadding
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
    PLAN("Plan", "view_agenda"),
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
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var focusing by remember { mutableStateOf<Entry<Task>?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val ui = remember { Ui(app, snackbar) }
    ui.selectTab = { tab = it; ui.stack.clear() }
    val haze = rememberHazeState()
    val top = ui.stack.lastOrNull()
    val calm = app.settings.ui.collectAsStateWithLifecycle().value.reducedMotion // LocalUi is not provided yet here
    val sheetOpen = editing != null
    // iOS card stack: the screen behind an open editor recedes and dims.
    val recede by animateFloatAsState(if (sheetOpen) 1f else 0f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow), label = "recede")

    BackHandler(top != null && !sheetOpen && focusing == null) { ui.back() }

    CompositionLocalProvider(LocalUi provides ui, androidx.compose.material3.LocalContentColor provides Tok.text) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        val s = 1f - 0.07f * recede
                        scaleX = s; scaleY = s
                        shape = RoundedCornerShape((28 * recede).dp)
                        clip = recede > 0f
                        alpha = 1f - 0.35f * recede
                    },
            ) {
                Box(Modifier.fillMaxSize().hazeSource(haze)) {
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = { if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(120)) else fadeIn(tween(200, delayMillis = 40)) togetherWith fadeOut(tween(90)) },
                        label = "tab",
                    ) { t ->
                        when (t) {
                            Tab.INBOX -> InboxScreen(onOpen = { editing = EditTarget.Existing(it) })
                            Tab.PLAN -> PlanScreen(
                                tasksState,
                                onOpen = { editing = EditTarget.Existing(it) },
                                onAdd = { d, m -> editing = EditTarget.New(d, m) },
                                onFocus = { focusing = it },
                            )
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
                            else if (forward) (slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMediumLow)) { it } ) togetherWith fadeOut(tween(200))
                            else fadeIn(tween(160)) togetherWith slideOutHorizontally(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)) { it }
                        },
                        label = "route",
                    ) { r ->
                        if (r != null) Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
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

                AnimatedVisibility(keepsCapsule(top), enter = fadeIn(), exit = fadeOut(tween(100)), modifier = Modifier.align(Alignment.BottomCenter)) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Capsule(tab, tasksState.week && tab == Tab.PLAN, haze, Modifier.weight(1f)) {
                            if (it == tab && it == Tab.PLAN) tasksState.week = !tasksState.week
                            tab = it; ui.stack.clear()
                        }
                        Spacer(Modifier.width(6.dp))
                        CaptureButton {
                            editing = when {
                                tab == Tab.INBOX -> EditTarget.New(null, null, inbox = true)
                                tab == Tab.PLAN -> EditTarget.New(tasksState.day, null)
                                else -> EditTarget.New(Dates.today(), null)
                            }
                        }
                    }
                }
            }

            // Dims the receded screen; a tap outside does nothing, like iOS.
            if (recede > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f * recede)))

            AnimatedVisibility(
                editing != null,
                enter = slideInVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { it },
                exit = slideOutVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) { it },
            ) {
                val target = remember { editing }
                val shownTarget = editing ?: target
                if (shownTarget != null) Box(
                    Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp)
                        .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)),
                ) {
                    androidx.compose.runtime.key(shownTarget) { Editor(shownTarget) { editing = null } }
                }
            }

            AnimatedVisibility(
                focusing != null,
                enter = fadeIn(tween(200)) + scaleIn(spring(0.8f, Spring.StiffnessMediumLow), initialScale = 0.9f),
                exit = fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.92f),
            ) {
                val last = remember { focusing }
                (focusing ?: last)?.let { FocusScreen(it) { focusing = null } }
            }

            // Keeps the status bar icons readable over scrolled content.
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.9f), Color.Black.copy(alpha = 0.6f)))))

            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 86.dp)) { data ->
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF2C2B2F))
                        .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                        .padding(start = 18.dp, end = 8.dp).height(52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(data.visuals.message, style = Ty.meta.copy(color = Tok.text), modifier = Modifier.weight(1f), maxLines = 2)
                    data.visuals.actionLabel?.let { label ->
                        Text(
                            label, style = Ty.chip, color = Tok.accent,
                            modifier = Modifier.clip(CircleShape).clickable { data.performAction() }.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Structured's floating tab bar: translucent glass, icons over labels, a lighter inner capsule
 * that springs to the active item, whose glyph and label take the app colour.
 */
@Composable
private fun Capsule(selected: Tab, week: Boolean, haze: HazeState, modifier: Modifier, onSelect: (Tab) -> Unit) {
    val haptics = rememberHaptics()
    BoxWithConstraints(
        modifier
            .height(64.dp)
            .hazeGlass(
                HazeInput.Sources(haze),
                GlassStyle {
                    shape(CircleShape)
                    tint(Color(0xFF2C2C2F).copy(alpha = 0.72f))
                    optics { copy(blurRadius = dev.chrisbanes.haze.glass.OpticalSizeValue.Fixed(24.dp)) }
                    backgroundColor(Color.Black)
                    fallbackColor(Color(0xF22C2C2F))
                },
            )
            .border(0.7.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f))), CircleShape)
            .padding(4.dp),
    ) {
        val itemWidth = maxWidth / Tab.entries.size
        val indicatorX by animateDpAsState(itemWidth * selected.ordinal, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "indicator")
        Box(
            Modifier.offset(x = indicatorX).width(itemWidth).fillMaxHeight().clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f)).border(0.6.dp, Color.White.copy(alpha = 0.10f), CircleShape),
        )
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
                    Glyph(if (t == Tab.PLAN && week) "grid_view" else t.glyph, size = 26.dp, tint = tint)
                    Text(t.label, style = Ty.tab, color = tint, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun CaptureButton(onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        Modifier.size(62.dp).clip(CircleShape).background(Tok.accent)
            .border(0.8.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)), CircleShape)
            .pressable { haptics.press(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Glyph("add", size = 32.dp, tint = Color.White, contentDescription = "Dodaj zadanie") }
}
