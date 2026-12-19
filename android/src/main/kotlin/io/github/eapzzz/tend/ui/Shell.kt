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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
    var searching by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val ui = remember { Ui(app, snackbar) }
    ui.selectTab = { tab = it; ui.stack.clear() }
    val haze = rememberHazeState()
    val top = ui.stack.lastOrNull()
    val calm = app.settings.ui.collectAsStateWithLifecycle().value.reducedMotion // LocalUi is not provided yet here
    val sheetOpen = editing != null
    // The editor grows out of the tapped pill (or the +) and shrinks back into it on close.
    val opening = remember { Animatable(0f) }
    val shellScope = rememberCoroutineScope()
    fun openEditor(t: EditTarget) {
        editing = t
        shellScope.launch { opening.snapTo(0f); opening.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 320f)) }
    }
    fun closeEditor() {
        shellScope.launch { opening.animateTo(0f, spring(dampingRatio = 1f, stiffness = 420f)); editing = null }
    }
    // iOS card stack: the screen behind an open editor recedes and dims.
    val recede = opening.value

    BackHandler(top != null && !sheetOpen && focusing == null && !searching) { ui.back() }
    // Alerts and the Live Update need this from Android 13 on; Android itself stops asking after two refusals.
    val askNotifications = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) { askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS) }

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
                            Tab.INBOX -> InboxScreen(onOpen = { openEditor(EditTarget.Existing(it)) }, onSearch = { searching = true })
                            Tab.PLAN -> PlanScreen(
                                tasksState,
                                onOpen = { openEditor(EditTarget.Existing(it)) },
                                onAdd = { d, m -> openEditor(EditTarget.New(d, m)) },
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
                        CaptureButton(tasksState.dragging != null, tasksState.overTrash) {
                            openEditor(when {
                                tab == Tab.INBOX -> EditTarget.New(null, null, inbox = true)
                                tab == Tab.PLAN -> EditTarget.New(tasksState.day, null)
                                else -> EditTarget.New(Dates.today(), null)
                            })
                        }
                    }
                }
            }

            // Dims the receded screen; a tap outside does nothing, like iOS.
            if (recede > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f * recede)))

            editing?.let { t ->
                var box by remember { mutableStateOf(Rect.Zero) }
                val (originKey, veilColor) = when (t) {
                    is EditTarget.Existing -> t.entry.id to (t.entry.value.color?.let { Tok.palette(it) } ?: Tok.accent)
                    is EditTarget.New -> "+" to Tok.accent
                }
                Box(
                    Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp)
                        .onGloballyPositioned { box = it.boundsInRoot() }
                        .graphicsLayer {
                            val p = opening.value
                            val full = Rect(0f, 0f, size.width, size.height)
                            val from = Origins.rects[originKey]?.translate(-box.left, -box.top)
                                ?: Rect(0f, size.height, size.width, size.height * 2) // nothing to grow from: rise from below
                            val r = lerp(from, full, p)
                            val top = androidx.compose.ui.util.lerp(if (from.height < size.height) from.width / 2 else 26.dp.toPx(), 26.dp.toPx(), p)
                            val bottom = androidx.compose.ui.util.lerp(from.width / 2, 0f, p)
                            clip = true
                            shape = object : Shape {
                                override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(
                                    RoundRect(r, CornerRadius(top), CornerRadius(top), CornerRadius(bottom), CornerRadius(bottom)),
                                )
                            }
                        },
                ) {
                    androidx.compose.runtime.key(t) { Editor(t) { closeEditor() } }
                    // The pill's colour covers the sheet at first, so it reads as the pill itself growing.
                    val veil = (1f - opening.value * 2.2f).coerceIn(0f, 1f)
                    if (veil > 0f) Box(Modifier.fillMaxSize().background(veilColor.copy(alpha = veil)))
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

            AnimatedVisibility(searching, enter = fadeIn(tween(160)) + slideInVertically(spring(0.9f, Spring.StiffnessMediumLow)) { it / 12 }, exit = fadeOut(tween(140))) {
                SearchScreen(
                    onClose = { searching = false },
                    onTask = { searching = false; openEditor(EditTarget.Existing(it)) },
                    onRoute = { searching = false; ui.open(it) },
                )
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
private fun CaptureButton(trash: Boolean, hot: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    // While a task is dragged the + becomes the place to drop it to delete it.
    val bg by animateColorAsState(if (trash) Tok.danger else Tok.accent, spring(0.8f, Spring.StiffnessMedium), label = "trash")
    val grow by animateFloatAsState(if (hot) 1.22f else if (trash) 1.08f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "grow")
    Box(
        Modifier.size(62.dp)
            .onGloballyPositioned { Origins.rects["+"] = it.boundsInRoot() }
            .graphicsLayer { scaleX = grow; scaleY = grow }
            .clip(CircleShape).background(bg)
            .border(0.8.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)), CircleShape)
            .pressable { haptics.press(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(trash, transitionSpec = { (scaleIn(initialScale = 0.4f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.4f) + fadeOut()) }, label = "glyph") { t ->
            Glyph(if (t) "delete" else "add", size = 30.dp, tint = Color.White, contentDescription = if (t) "Upuść, aby usunąć" else "Dodaj zadanie")
        }
    }
}
