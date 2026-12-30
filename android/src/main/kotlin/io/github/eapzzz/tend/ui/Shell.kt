@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.eapzzz.tend.MainActivity
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.data.Entry
import io.github.eapzzz.tend.data.Shown
import io.github.eapzzz.tend.ui.mini.MiniApps
import io.github.eapzzz.tend.ui.mini.MiniHost
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import tend.core.Game
import tend.core.Project
import tend.core.Rhythm
import tend.core.School
import tend.core.Task

/** The dock's four places; Ustawienia lives in Więcej. */
enum class Tab(val label: String, val glyph: String) {
    TASKS("Zadania", "task_alt"),
    PLAN("Plan", "view_agenda"),
    RHYTHMS("Rytmy", "autorenew"),
    MORE("Więcej", "grid_view");

    companion object {
        /** Start tab as stored, including names from older versions. */
        fun fromStored(name: String?): Tab = when (name) {
            "INBOX" -> TASKS
            "WISH", "GAMES", "SETTINGS" -> MORE
            else -> entries.firstOrNull { it.name == name } ?: PLAN
        }
    }
}

/** What the tabs are showing and what is being dragged; hoisted so the + knows where it adds. */
class TasksState {
    var hub by mutableStateOf(HubView.TODAY)
    var day by mutableStateOf(Dates.today())
    /** Plan shows the week grid instead of the day sheet. */
    var week by mutableStateOf(false)

    /** The task in the air; the + turns into a trash meanwhile. */
    var dragging by mutableStateOf<Entry<Task>?>(null)
    /** It was lifted from "Bez godziny" and looks for an hour, not the other way round. */
    var fromStack by mutableStateOf(false)
    var overTrash by mutableStateOf(false)
    var overStack by mutableStateOf(false)
    /** The finger in root coordinates, and how far the list scrolled under it. */
    var finger by mutableStateOf(Offset.Zero)
    var scrolled by mutableFloatStateOf(0f)
    /** Rows of the visible lines by "date|row", for reading an hour off a height. */
    val line = HashMap<String, Span>()
}

/** Screen rectangles (root coordinates) of pills, cards and the + button, for drag and open animations. */
object Origins {
    val rects = HashMap<String, Rect>()
}

/**
 * Material's container transform: the content starts in [origin]'s rectangle and grows into its
 * own; without an origin it rises from below. [veil] covers it at first, so it reads as the
 * tapped thing itself growing.
 */
internal fun Modifier.growFrom(origin: () -> Rect?, progress: () -> Float, veil: Color, endCorner: Dp = 32.dp): Modifier = composed {
    var box by remember { mutableStateOf(Rect.Zero) }
    fun start(size: Size) = origin()?.translate(-box.left, -box.top) ?: Rect(0f, size.height, size.width, size.height * 2)
    onGloballyPositioned { box = it.boundsInRoot() }
        .graphicsLayer {
            val p = progress()
            val from = start(size)
            val r = lerp(from, size.toRect(), p)
            val top = androidx.compose.ui.util.lerp(minOf(from.width, from.height) / 2, endCorner.toPx(), p)
            val bottom = androidx.compose.ui.util.lerp(minOf(from.width, from.height) / 2, 0f, p)
            clip = true
            shape = object : Shape {
                override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(
                    RoundRect(r, CornerRadius(top), CornerRadius(top), CornerRadius(bottom), CornerRadius(bottom)),
                )
            }
        }
        .drawWithContent {
            // The content travels and scales with its container instead of being uncovered.
            val r = lerp(start(size), size.toRect(), progress())
            withTransform({ translate(r.left, r.top); scale(r.width / size.width, r.width / size.width, Offset.Zero) }) { this@drawWithContent.drawContent() }
            val a = (1f - progress() * 2.4f).coerceIn(0f, 1f)
            if (a > 0f) drawRect(veil, alpha = a)
        }
}

/** Więcej's screens keep the dock, like tabs; detail screens use the whole height. */
private fun keepsDock(r: Route?) = r == null || r is Route.Project || r == Route.Wishes || r == Route.Games || r == Route.Stats || r == Route.Projects

@Composable
fun Shell(app: Tend, data: Shown, asked: MutableStateFlow<String?>) {
    var tab by rememberSaveable { mutableStateOf(Tab.fromStored(app.settings.ui.value.startTab)) }
    val tasksState = remember { TasksState() }
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var focusing by remember { mutableStateOf<Entry<Task>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<Task?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var school by remember { mutableStateOf<LocalDate?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val ui = remember { Ui(app, data, snackbar) }
    ui.selectTab = { tab = it; ui.stack.clear() }
    // A mini-app lies over everything else; what it was opened from waits below untouched.
    val mini = ui.stack.lastOrNull() as? Route.Mini
    val top = ui.stack.lastOrNull { it !is Route.Mini }
    // Więcej's screens are their tiles grown up, see Growth; whatever opens from inside a screen slides in over it.
    val base = ui.stack.firstOrNull { it !is Route.Mini }?.takeIf { it.seed != null }
    val over = top.takeIf { it != base }
    var covered by remember { mutableStateOf(false) }
    val calm = app.settings.ui.collectAsStateWithLifecycle().value.reducedMotion // LocalUi is not provided yet here
    reducedMotionFlag = calm
    // The editor grows out of the tapped pill (or the +) and shrinks back into it: Material's container transform.
    val opening = remember { Animatable(0f) }
    val shellScope = rememberCoroutineScope()
    fun openEditor(t: EditTarget) {
        editing = t
        shellScope.launch { opening.snapTo(0f); opening.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 340f)) }
    }
    fun closeEditor() {
        shellScope.launch { opening.animateTo(0f, spring(dampingRatio = 1f, stiffness = 520f)); editing = null }
    }
    // Quick add grows out of the + the same way, over the current screen.
    val popping = remember { Animatable(0f) }
    fun closeAdd() {
        shellScope.launch { popping.animateTo(0f, spring(dampingRatio = 1f, stiffness = 700f)); adding = null }
    }
    ui.add = { d ->
        adding = d
        shellScope.launch { popping.snapTo(0f); popping.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 480f)) }
    }
    ui.openTask = { e -> if (School.isBlock(e.id)) school = Dates.parse(e.value.plannedDate) else openEditor(EditTarget.Existing(ui.repo.occurrence(e))) }
    ui.focus = { focusing = it }
    ui.whatNow = { choosing = true }
    // The app often lies open or in the background overnight; whoever looked at today wakes up on the new one.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val was = Dates.turnPage()
                if (tasksState.day == was) tasksState.day = Dates.today()
                delay(Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay()).toMillis() + 500)
            }
        }
    }
    val recede = opening.value
    val show by asked.collectAsStateWithLifecycle()
    LaunchedEffect(show) {
        val what = show ?: return@LaunchedEffect
        asked.value = null
        // Whatever was open belongs to another errand.
        editing = null; adding = null; focusing = null; searching = false; choosing = false; school = null
        when (what) {
            MainActivity.PLAN -> { ui.selectTab(Tab.PLAN); tasksState.day = Dates.today(); tasksState.week = false }
            MainActivity.TASKS -> { ui.selectTab(Tab.TASKS); tasksState.hub = HubView.TODAY }
            MainActivity.WHAT_NOW -> choosing = true
            else -> if (!ui.openLink(what)) ui.repo.planNow(Dates.today().minusDays(1), Dates.today().plusDays(1)).first.firstOrNull { it.id == what }?.let(ui.openTask)
        }
    }

    BackHandler(ui.stack.isNotEmpty() && editing == null && focusing == null && !searching && adding == null && !choosing) { ui.back() }
    // Alerts and the Live Update need this from Android 13 on; Android itself stops asking after two refusals.
    val askNotifications = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) { askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    LaunchedEffect(Unit) { if (data.demo) ui.undoable("Tryb demo, dane są zmyślone", "Wyłącz") { ui.showDemo(false) } }

    CompositionLocalProvider(LocalUi provides ui, androidx.compose.material3.LocalContentColor provides Tok.text) {
        Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    // The screen behind the editor sinks back a touch.
                    val s = 1f - 0.04f * recede
                    scaleX = s; scaleY = s
                    alpha = if (covered) 0f else 1f
                }.then(if (covered) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                // Gone before the next screen comes into view, so two texts never lie on each other.
                val under by animateFloatAsState(if (over == null) 1f else 0f, if (over == null) tween(210, 90) else tween(90), label = "under")
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = under }) {
                    // Fade through between tabs, as Material navigates between peers.
                    AnimatedContent(
                        targetState = tab,
                        modifier = Modifier.graphicsLayer { val g = Seeds.away.values.maxByOrNull { it.progress }; alpha = if (g == null) 1f else if (g.resting) 0f else 1f - 0.5f * g.progress },
                        transitionSpec = {
                            if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                            else (fadeIn(tween(210, delayMillis = 90)) + scaleIn(tween(210, delayMillis = 90), initialScale = 0.94f)) togetherWith fadeOut(tween(90))
                        },
                        label = "tab",
                    ) { t ->
                        when (t) {
                            Tab.TASKS -> TasksHub(tasksState, onSearch = { searching = true })
                            Tab.PLAN -> PlanScreen(tasksState)
                            Tab.RHYTHMS -> RhythmsScreen()
                            Tab.MORE -> MoreScreen(onSearch = { searching = true })
                        }
                    }
                    GrownRoute(base, home = tab == Tab.MORE, back = over == null, onBack = { ui.back() }) { Screen(it) }
                }
                // Shared axis between a screen and what it opens.
                AnimatedContent(
                    targetState = over,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val forward = targetState != null && (initialState == null || ui.stack.size > 1)
                        val side = if (forward) 1 else -1
                        if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(120)) using null
                        else (slideInHorizontally(Motion.spatial()) { side * it / 8 } + fadeIn(tween(210, 90))) togetherWith (slideOutHorizontally(Motion.spatial()) { -side * it / 8 } + fadeOut(tween(90))) using null
                    },
                    label = "route",
                ) { r -> Box(Modifier.fillMaxSize().then(if (r == null) Modifier else Modifier.background(Tok.bgTop))) { if (r != null) Screen(r) } }

                AnimatedVisibility(
                    keepsDock(top), Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(Motion.spatial()) { it } + fadeIn(), exit = slideOutVertically(Motion.spatial()) { it } + fadeOut(tween(100)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Dock(tab, tasksState.week && tab == Tab.PLAN) {
                            if (it == tab && it == Tab.PLAN) tasksState.week = !tasksState.week
                            tab = it; ui.stack.clear()
                        }
                        Spacer(Modifier.weight(1f))
                        CaptureButton(tasksState.dragging != null, tasksState.overTrash) {
                            ui.add(when {
                                top is Route.Project -> draft(projectId = top.id)
                                top == null && tab == Tab.TASKS -> tasksState.hub.draft()
                                top == null && tab == Tab.PLAN && app.settings.ui.value.captureToShownDay -> draft(day = tasksState.day)
                                else -> draft()
                            })
                        }
                    }
                }
            }

            // Keeps the status bar readable over scrolled content; everything that opens above covers it.
            // A project's header has its own colour up there.
            if (top !is Route.Project) Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Brush.verticalGradient(listOf(Tok.bgTop, Tok.bgTop.copy(alpha = 0.7f)))))

            mini?.let { m ->
                val app = MiniApps.of(m.id) ?: return@let
                key(m.id) { MiniHost(app, m.path, onCover = { covered = it }) { covered = false; ui.stack.remove(ui.stack.lastOrNull { it is Route.Mini && it.id == m.id }) } }
            }
            LaunchedEffect(mini == null) { if (mini == null) covered = false }

            val shade = maxOf(recede, popping.value).coerceIn(0f, 1f)
            if (shade > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * shade)))

            editing?.let { t ->
                val (originKey, veil) = when (t) {
                    is EditTarget.Existing -> t.entry.id to (t.entry.value.color?.let { Tok.palette(it) } ?: Tok.accent)
                    is EditTarget.New -> "+" to Tok.accent
                }
                Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 6.dp).growFrom({ Origins.rects[originKey] }, { opening.value }, veil)) {
                    key(t) { Editor(t) { closeEditor() } }
                }
            }

            adding?.let { d ->
                key(d) {
                    QuickAddPanel(
                        d, Modifier.growFrom({ Origins.rects["+"] }, { popping.value }, Tok.accent),
                        onMore = { closeAdd(); openEditor(EditTarget.New(it)) }, onClose = { closeAdd() },
                    )
                }
            }

            AnimatedVisibility(
                choosing,
                enter = fadeIn(tween(180)) + slideInVertically(Motion.spatial()) { it / 6 } + scaleIn(Motion.spatial(), initialScale = 0.94f),
                exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 6 },
            ) { WhatNowScreen { choosing = false } }

            AnimatedVisibility(
                focusing != null,
                enter = fadeIn(tween(200)) + scaleIn(Motion.spatial(), initialScale = 0.9f),
                exit = fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.92f),
            ) {
                val last = remember { focusing }
                (focusing ?: last)?.let { FocusScreen(it) { focusing = null } }
            }

            AnimatedVisibility(searching, enter = fadeIn(tween(160)) + slideInVertically(Motion.spatial()) { it / 10 }, exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 10 }) {
                SearchScreen(
                    onClose = { searching = false },
                    onTask = { searching = false; ui.openTask(it) },
                    onRoute = { searching = false; ui.open(it) },
                )
            }

            school?.let { d -> SchoolSheet(d) { school = null } }

            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (mini != null) 10.dp else if (choosing) 146.dp else 96.dp)) { data ->
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(androidx.compose.material3.MaterialTheme.colorScheme.inverseSurface)
                        .padding(start = 18.dp, end = 6.dp).height(52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(data.visuals.message, style = Ty.meta, color = androidx.compose.material3.MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.weight(1f), maxLines = 2)
                    data.visuals.actionLabel?.let { label ->
                        Text(
                            label, style = Ty.chip, color = androidx.compose.material3.MaterialTheme.colorScheme.inversePrimary,
                            modifier = Modifier.clip(CircleShape).clickable { data.performAction() }.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Screen(r: Route) = when (r) {
    Route.Stats -> StatsScreen()
    Route.Wishes -> WishScreen()
    Route.Games -> GamesScreen()
    Route.Projects -> ProjectsScreen()
    Route.Settings -> SettingsScreen()
    is Route.Project -> ProjectScreen(r.id)
    is Route.Rhythm -> RhythmScreen(r.id)
    is Route.Game -> GameScreen(r.id)
    is Route.Mini -> Unit
}

/** [route] growing out of its tile; stays until it has shrunk back after it left the stack. */
@Composable
private fun GrownRoute(route: Route?, home: Boolean, back: Boolean, onBack: () -> Unit, screen: @Composable (Route) -> Unit) {
    var last by remember { mutableStateOf(route) }
    LaunchedEffect(route) { if (route != null) last = route }
    val r = route ?: last ?: return
    key(r) {
        val growth = remember { Growth(r.seed!!) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(route != null) { if (route != null) growth.grow() else { growth.shrink(home); growth.gone(); last = null } }
        DisposableEffect(Unit) { onDispose { growth.gone() } }
        PredictiveBackHandler(route != null && back) { held ->
            try { held.collect { growth.loosen(); growth.lean(it.progress) }; onBack() } catch (e: CancellationException) { scope.launch { growth.grow() }; throw e }
        }
        Grow(growth) { screen(r) }
    }
}

/**
 * The dock: a floating toolbar in the primary container colour. The open place is a pill in the
 * primary colour with a filled icon and its name, which slides out with a little bounce.
 */
@Composable
private fun Dock(selected: Tab, week: Boolean, onSelect: (Tab) -> Unit) {
    val haptics = rememberHaptics()
    Row(
        Modifier.height(68.dp).clip(CircleShape).background(Tok.accentContainer).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Tab.entries.forEach { t ->
            val active = t == selected
            val bg by animateColorAsState(if (active) Tok.accent else Tok.accent.copy(alpha = 0f), Motion.effect(), label = "pill")
            val tint by animateColorAsState(if (active) Tok.onAccent else Tok.onAccentContainer, Motion.effect(), label = "tint")
            val fill by animateFloatAsState(if (active) 1f else 0f, Motion.effect(), label = "fill")
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val squash by animateFloatAsState(if (pressed) 0.9f else 1f, Motion.fastSpatial(), label = "squash")
            Row(
                Modifier.fillMaxHeight().graphicsLayer { scaleX = squash; scaleY = squash }.clip(CircleShape).background(bg)
                    .clickable(source, ripple(color = Tok.onAccentContainer), onClickLabel = t.label) { if (!active) haptics.tick(); onSelect(t) }
                    .semantics { this.selected = active }
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(if (t == Tab.PLAN && week) "calendar_view_week" else t.glyph, size = 26.dp, tint = tint, fill = fill, weight = if (active) 600 else 500)
                AnimatedVisibility(
                    active,
                    enter = expandHorizontally(Motion.indicator(), expandFrom = Alignment.Start) + fadeIn(tween(160, 60)) + slideInHorizontally(Motion.indicator()) { -it / 3 },
                    exit = shrinkHorizontally(Motion.spatial(), shrinkTowards = Alignment.Start) + fadeOut(tween(90)),
                ) {
                    Text(t.label, style = Ty.tab, color = tint, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 8.dp, end = 4.dp))
                }
            }
        }
    }
}

/**
 * The + as an expressive FAB: a rounded square in the primary colour. While a task is dragged
 * it becomes the trash, and when the task hovers over it, it blooms into a cookie shape.
 */
@Composable
private fun CaptureButton(trash: Boolean, hot: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(if (trash) Tok.dangerContainer else Tok.accent, Motion.effect(), label = "bg")
    val fg by animateColorAsState(if (trash) androidx.compose.material3.MaterialTheme.colorScheme.onErrorContainer else Tok.onAccent, Motion.effect(), label = "fg")
    val bloom by animateFloatAsState(if (hot) 1f else 0f, Motion.fastSpatial(), label = "bloom")
    val grow by animateFloatAsState(if (hot) 1.18f else if (pressed) 0.92f else 1f, Motion.fastSpatial(), label = "grow")
    val morph = remember { Morph(MaterialShapes.Square, MaterialShapes.Cookie9Sided) }
    Box(
        Modifier.size(68.dp)
            .onGloballyPositioned { Origins.rects["+"] = it.boundsInRoot() }
            .graphicsLayer { scaleX = grow; scaleY = grow; rotationZ = 30f * bloom }
            .drawBehind {
                val path = morph.toPath(bloom)
                val m = Matrix(); m.scale(size.width, size.height)
                path.transform(m)
                drawPath(path, bg)
            }
            .clip(RoundedCornerShape(22.dp))
            .clickable(source, ripple(color = fg)) { haptics.press(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(trash, transitionSpec = { (scaleIn(Motion.fastSpatial(), initialScale = 0.3f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.3f) + fadeOut()) }, label = "glyph") { t ->
            Glyph(if (t) "delete" else "add", Modifier.graphicsLayer { rotationZ = -30f * bloom }, size = 30.dp, tint = fg, weight = 600, contentDescription = if (t) "Upuść, aby usunąć" else "Dodaj zadanie")
        }
    }
}
