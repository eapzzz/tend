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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import io.github.eapzzz.tend.Tend
import tend.core.QuickAdd
import tend.core.TokenKind

enum class Tab(val label: String, val icon: ImageVector) {
    TASKS("Zadania", Icons.Rounded.TaskAlt),
    RHYTHMS("Rytmy", Icons.Rounded.Autorenew),
    WISH("Zakupy", Icons.Rounded.ShoppingBag),
    GAMES("Gry", Icons.Rounded.SportsEsports),
}

@Composable
fun Shell(app: Tend) {
    var tab by rememberSaveable { mutableStateOf(Tab.TASKS) }
    var taskView by rememberSaveable { mutableStateOf(TaskView.TODAY) }
    var capturing by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val ui = remember { Ui(app, snackbar) { settings = true } }
    val haze = rememberHazeState()

    BackHandler(capturing || settings) { if (capturing) capturing = false else settings = false }

    CompositionLocalProvider(LocalUi provides ui) {
        // Surface sets the default content colour for everything below it.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().hazeSource(haze)) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { (fadeIn(tween(220, delayMillis = 60)) + scaleIn(tween(260), initialScale = 0.985f)) togetherWith fadeOut(tween(90)) },
                    label = "tab",
                ) { t ->
                    when (t) {
                        Tab.TASKS -> TasksScreen(taskView) { taskView = it }
                        Tab.RHYTHMS -> RhythmsScreen()
                        Tab.WISH -> WishScreen()
                        Tab.GAMES -> GamesScreen()
                    }
                }
            }

            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Capsule(tab, haze, Modifier.weight(1f)) { tab = it }
                Spacer(Modifier.width(12.dp))
                CaptureButton { capturing = true }
            }

            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp),
            ) { Snackbar(it, shape = MaterialTheme.shapes.medium, containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface, actionColor = MaterialTheme.colorScheme.primary) }

            AnimatedVisibility(capturing, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
                CaptureOverlay(defaultToday = tab == Tab.TASKS && taskView == TaskView.TODAY) { capturing = false }
            }
            AnimatedVisibility(
                settings,
                enter = slideInVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { it / 6 } + fadeIn(),
                exit = slideOutVertically { it / 6 } + fadeOut(tween(120)),
            ) { SettingsScreen { settings = false } }
        } }
    }
}

/**
 * The detached "Liquid Glass, but Material 3" capsule: blurred, tinted content behind it,
 * a soft highlight edge, and a pill indicator that springs between tabs.
 */
@Composable
private fun Capsule(selected: Tab, haze: HazeState, modifier: Modifier, onSelect: (Tab) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier
            .height(68.dp)
            .hazeGlass(
                HazeInput.Sources(haze),
                GlassStyle {
                    shape(CircleShape)
                    tint(scheme.surfaceContainerHigh.copy(alpha = 0.45f))
                    backgroundColor(scheme.background)
                    fallbackColor(scheme.surfaceContainerHigh.copy(alpha = 0.94f))
                },
            )
            .padding(6.dp),
    ) {
        val itemWidth = maxWidth / Tab.entries.size
        val indicatorX by animateDpAsState(
            itemWidth * selected.ordinal,
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "indicator",
        )
        Box(Modifier.offset(x = indicatorX).width(itemWidth).fillMaxHeight().clip(CircleShape).background(scheme.secondaryContainer))
        Row(Modifier.fillMaxSize()) {
            Tab.entries.forEach { t ->
                val active = t == selected
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable {
                        if (!active) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(t)
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val tint = if (active) scheme.onSecondaryContainer else scheme.onSurfaceVariant
                    Icon(t.icon, null, Modifier.size(22.dp), tint = tint)
                    Text(t.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CaptureButton(onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.ContextClick); onClick() },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
        modifier = Modifier.size(68.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, "Dodaj zadanie", Modifier.size(30.dp)) }
    }
}

/** Title + Enter saves locally and keeps the keyboard up for the next thought. */
@Composable
private fun CaptureOverlay(defaultToday: Boolean, onClose: () -> Unit) {
    val ui = LocalUi.current
    val haptic = LocalHapticFeedback.current
    val focus = remember { FocusRequester() }
    var text by rememberSaveable { mutableStateOf("") }
    var saved by remember { mutableIntStateOf(0) }
    val today = Dates.today()
    val parsed = remember(text) { QuickAdd.parse(text, today) }

    fun submit() {
        if (text.isBlank()) return
        val p = parsed
        ui.launch { ui.repo.capture(p, if (defaultToday) today else null) }
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        saved++
        text = ""
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
        AnimatedVisibility(
            visible = true,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) { it / 2 },
        ) {
            Surface(
                Modifier.fillMaxWidth().imePadding().padding(8.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
            ) {
                Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp)) {
                    TextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("Co masz w głowie?") },
                        textStyle = MaterialTheme.typography.titleMedium,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
                        val chips = parsed.tokens.map { tokenChip(it.kind, it.label, today) } +
                            listOfNotNull(if (defaultToday && parsed.plannedDate == null && text.isNotBlank()) Icons.Rounded.CalendarToday to "dziś" else null)
                        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(chips) { (icon, label) ->
                                Row(
                                    Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) { MetaLabel(icon, label, MaterialTheme.colorScheme.onSecondaryContainer) }
                            }
                            if (chips.isEmpty()) item {
                                Text(
                                    if (saved > 0) "Zapisano: $saved" else "jutro 17:00 · do pt · #projekt · @tag · p1",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                            }
                        }
                        FilledIconButton(onClick = ::submit, enabled = text.isNotBlank()) { Icon(Icons.AutoMirrored.Rounded.Send, "Zapisz") }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

private fun tokenChip(kind: TokenKind, label: String, today: java.time.LocalDate): Pair<ImageVector, String> = when (kind) {
    TokenKind.DATE -> Icons.Rounded.CalendarToday to (Dates.parse(label)?.let { Dates.short(it, today) } ?: label)
    TokenKind.DEADLINE -> Icons.Rounded.Flag to ("do " + (Dates.parse(label.removePrefix("do "))?.let { Dates.short(it, today) } ?: label))
    TokenKind.TIME -> Icons.Rounded.Schedule to label
    TokenKind.PRIORITY -> Icons.Rounded.PriorityHigh to label
    TokenKind.PROJECT -> Icons.Rounded.Tag to label.removePrefix("#")
    TokenKind.TAG -> Icons.Rounded.LocalOffer to label.removePrefix("@")
}
