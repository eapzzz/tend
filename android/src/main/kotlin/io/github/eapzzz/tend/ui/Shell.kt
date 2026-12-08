package io.github.eapzzz.tend.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.Tend

enum class Tab(val label: String, val icon: ImageVector) {
    TASKS("Zadania", Icons.Rounded.TaskAlt),
    RHYTHMS("Rytmy", Icons.Rounded.Autorenew),
    WISH("Zakupy", Icons.Rounded.ShoppingBag),
    GAMES("Gry", Icons.Rounded.SportsEsports),
}

@Composable
fun Shell(app: Tend) {
    var tab by rememberSaveable { mutableStateOf(runCatching { Tab.valueOf(app.settings.ui.value.startTab) }.getOrDefault(Tab.TASKS)) }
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
                            Tab.TASKS -> TasksScreen(tasksState)
                            Tab.RHYTHMS -> RhythmsScreen()
                            Tab.WISH -> WishScreen()
                            Tab.GAMES -> GamesScreen()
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
                                Route.Settings -> SettingsScreen()
                                Route.Stats -> StatsScreen()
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
                        .background(Brush.verticalGradient(listOf(Ink.night, Ink.night.copy(alpha = 0.85f)))),
                )

                AnimatedVisibility(top == null || top is Route.Project, enter = fadeIn(), exit = fadeOut(tween(100)), modifier = Modifier.align(Alignment.BottomCenter)) {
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
                    val shownDay = if (tab == Tab.TASKS && tasksState.view == TaskView.PLAN && top == null) tasksState.day else null
                    CaptureOverlay(shownDay) { capturing = false }
                }
            }
        }
    }
}

/**
 * The detached "Liquid Glass, but Material 3" capsule: blurred, tinted content behind it,
 * a hairline highlight, and a pill indicator that springs between tabs.
 */
@Composable
private fun Capsule(selected: Tab, haze: HazeState, modifier: Modifier, onSelect: (Tab) -> Unit) {
    val haptics = rememberHaptics()
    BoxWithConstraints(
        modifier
            .height(66.dp)
            .hazeGlass(
                HazeInput.Sources(haze),
                GlassStyle {
                    shape(CircleShape)
                    tint(Ink.surface2.copy(alpha = 0.72f))
                    optics { copy(blurRadius = dev.chrisbanes.haze.glass.OpticalSizeValue.Fixed(28.dp)) }
                    backgroundColor(Ink.night)
                    fallbackColor(Ink.surface2.copy(alpha = 0.96f))
                },
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .padding(6.dp),
    ) {
        val itemWidth = maxWidth / Tab.entries.size
        val indicatorX by animateDpAsState(itemWidth * selected.ordinal, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "indicator")
        Box(Modifier.offset(x = indicatorX).width(itemWidth).fillMaxHeight().clip(CircleShape).background(Ink.text.copy(alpha = 0.1f)))
        Row(Modifier.fillMaxSize()) {
            Tab.entries.forEach { t ->
                val active = t == selected
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { if (!active) haptics.tick(); onSelect(t) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val tint = if (active) Ink.marigold else Ink.muted
                    Icon(t.icon, null, Modifier.size(22.dp), tint = tint)
                    Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (active) Ink.text else Ink.muted, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CaptureButton(onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        Modifier.size(66.dp).clip(RoundedCornerShape(24.dp)).background(Ink.marigold).pressable { haptics.press(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.Add, "Dodaj zadanie", Modifier.size(32.dp), tint = Ink.onMarigold) }
}
