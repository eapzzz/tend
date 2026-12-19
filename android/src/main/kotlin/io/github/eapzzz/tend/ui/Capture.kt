package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.datetime.toKotlinLocalDate
import tend.core.QuickAdd
import tend.core.Token
import tend.core.TokenKind

private fun tokenColor(kind: TokenKind, projectHue: Hue?): Color = when (kind) {
    TokenKind.DATE -> Ink.marigold
    TokenKind.TIME -> Hue.of("sky").color
    TokenKind.DEADLINE -> Hue.of("coral").color
    TokenKind.PRIORITY -> Hue.of("peach").color
    TokenKind.PROJECT -> projectHue?.color ?: Hue.of("lilac").color
    TokenKind.TAG -> Hue.of("teal").color
    TokenKind.DURATION -> Ink.marigold
}

/** Colours recognised words in place, the way Todoist does, so you see what was understood. */
private class Highlight(val tokens: List<Token>, val projectHue: Hue?) : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(
        buildAnnotatedString {
            append(text)
            tokens.filter { it.end <= text.length }.forEach {
                val c = tokenColor(it.kind, projectHue)
                addStyle(SpanStyle(color = c, background = c.copy(alpha = 0.16f), fontWeight = FontWeight.SemiBold), it.start, it.end)
            }
        },
        OffsetMapping.Identity,
    )
}

private fun dateWord(d: LocalDate, today: LocalDate) = when (d) {
    today -> "dziś"
    today.plusDays(1) -> "jutro"
    today.plusDays(2) -> "pojutrze"
    else -> "%d.%02d".format(d.dayOfMonth, d.monthValue)
}

/**
 * Quick capture: type, Enter saves locally, keyboard stays up for the next thought.
 * Buttons write the same words you could type, so the text stays the single source of truth.
 */
@Composable
fun CaptureOverlay(shownDay: LocalDate?, onClose: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val prefs by ui.app.settings.ui.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    var value by remember { mutableStateOf(TextFieldValue("")) }
    var saved by remember { mutableIntStateOf(0) }
    var lastSaved by remember { mutableStateOf<String?>(null) }
    var toInbox by remember { mutableStateOf(shownDay == null || !prefs.captureToShownDay) }
    var projectId by remember { mutableStateOf<String?>(null) }
    var duration by remember { mutableStateOf<Int?>(null) }
    var sheet by remember { mutableStateOf<String?>(null) }
    val today = Dates.today()
    val parsed = remember(value.text) { QuickAdd.parse(value.text, today.toKotlinLocalDate()) }
    val typedProject = parsed.project?.let { name -> projects.firstOrNull { it.value.name.equals(name, true) } }
    val chosenProject = projectId?.let { id -> projects.firstOrNull { it.id == id } }
    val project = typedProject ?: chosenProject
    val projectHue = project?.let { hueOf(it) }
    val defaultDay = if (toInbox) null else shownDay

    fun setText(t: String) { value = TextFieldValue(t, TextRange(t.length)) }

    fun replace(kind: TokenKind, word: String?) {
        val tok = parsed.tokens.firstOrNull { it.kind == kind }
        val base = if (tok != null) value.text.removeRange(tok.start, tok.end).replace(Regex("\\s{2,}"), " ").trimEnd() else value.text.trimEnd()
        setText(if (word == null) "$base " else "$base $word ".trimStart())
    }

    fun submit() {
        if (parsed.title.isBlank()) return
        val p = parsed
        val proj = if (typedProject == null) projectId else null
        val len = duration
        ui.launch {
            val id = ui.repo.capture(p, defaultDay, proj)
            if (len != null && p.plannedTime != null) ui.repo.tasks.value.firstOrNull { it.id == id }?.let { ui.repo.saveTask(id, it.value.copy(durationMin = len)) }
        }
        haptics.confirm()
        saved++
        lastSaved = p.title
        duration = null
        setText("")
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(Color(0xB30B0812))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding().padding(10.dp)
                .clip(MaterialTheme.shapes.extraLarge).background(Ink.surface1).padding(top = 14.dp, bottom = 12.dp),
        ) {
            // Where it lands
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                val planned = parsed.plannedDate?.let { Dates.parse(it) }
                val landing = when {
                    planned != null -> "☀️" to Dates.short(planned, today).replaceFirstChar { it.uppercase() }
                    defaultDay != null -> "☀️" to Dates.short(defaultDay, today).replaceFirstChar { it.uppercase() }
                    project != null -> (project.value.emoji ?: "🗂️") to project.value.name
                    else -> "📥" to "Inbox"
                }
                Pill(landing.second, emoji = landing.first, hue = if (planned != null || defaultDay != null) Hue.of("marigold") else projectHue) {
                    if (shownDay != null && planned == null) { haptics.tick(); toInbox = !toInbox }
                }
                if (project != null && (planned != null || defaultDay != null)) {
                    Spacer(Modifier.width(6.dp))
                    Pill(project.value.name, emoji = project.value.emoji, hue = projectHue)
                }
                Spacer(Modifier.weight(1f))
                AnimatedContent(
                    saved,
                    transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
                    label = "saved",
                ) { n -> if (n > 0) Text("✓ $n zapisane", style = MaterialTheme.typography.labelLarge, color = Hue.of("mint").color) }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                if (value.text.isEmpty()) Text(
                    if (saved > 0) "Coś jeszcze?" else "Co masz w głowie?",
                    style = MaterialTheme.typography.headlineSmall, color = Ink.faint,
                )
                BasicTextField(
                    value, { value = it },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(color = Ink.text),
                    cursorBrush = SolidColor(Ink.marigold),
                    visualTransformation = Highlight(parsed.tokens, projectHue),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (value.text.isEmpty() && saved == 0) Text(
                "Spróbuj: „dentysta jutro o 17 #zdrowie p2”",
                style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.padding(horizontal = 18.dp),
            ) else if (value.text.isEmpty() && lastSaved != null) Text(
                "Zapisano „$lastSaved”",
                style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.padding(horizontal = 18.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.padding(start = 10.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data class Action(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: String, val hue: Hue, val active: Boolean, val onClick: () -> Unit)
                    val actions = listOf(
                        Action(Icons.Rounded.CalendarMonth, parsed.plannedDate?.let { Dates.parse(it) }?.let { Dates.short(it, today) } ?: "Data", Hue.of("marigold"), parsed.plannedDate != null) { sheet = "date" },
                        Action(Icons.Rounded.Schedule, parsed.plannedTime?.let { t -> (duration ?: parsed.durationMin)?.let { "$t, ${durationLabel(it)}" } ?: t } ?: "Godzina", Hue.of("sky"), parsed.plannedTime != null) { sheet = "time" },
                        Action(Icons.Rounded.Flag, parsed.deadline?.let { Dates.parse(it) }?.let { "do ${Dates.short(it, today)}" } ?: "Termin", Hue.of("coral"), parsed.deadline != null) { sheet = "deadline" },
                        Action(Icons.Rounded.Folder, project?.value?.name ?: "Projekt", projectHue ?: Hue.of("lilac"), project != null) { sheet = "project" },
                        Action(Icons.Rounded.Bolt, if (parsed.priority < 4) "p${parsed.priority}" else "Priorytet", Hue.of("peach"), parsed.priority < 4) {
                            haptics.tick(); replace(TokenKind.PRIORITY, if (parsed.priority == 1) null else "p${if (parsed.priority == 4) 1 else parsed.priority - 1}")
                        },
                        Action(Icons.Rounded.LocalOffer, "Tag", Hue.of("teal"), parsed.tags.isNotEmpty()) { setText(value.text.trimEnd() + " @") },
                    )
                    items(actions) { a ->
                        Row(
                            Modifier.clip(CircleShape).background(if (a.active) a.hue.color.copy(alpha = 0.22f) else Ink.surface2)
                                .pressable { haptics.tick(); a.onClick() }.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(a.icon, null, Modifier.size(17.dp), tint = if (a.active) a.hue.color else Ink.muted)
                            Spacer(Modifier.width(6.dp))
                            Text(a.label, style = MaterialTheme.typography.labelLarge, color = if (a.active) a.hue.color else Ink.muted)
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                val enabled = parsed.title.isNotBlank()
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(if (enabled) Ink.marigold else Ink.surface3).pressable(enabled = enabled) { submit() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.AutoMirrored.Rounded.Send, "Zapisz", tint = if (enabled) Ink.onMarigold else Ink.faint) }
            }
        }
    }

    when (sheet) {
        "date" -> DateSheet("Kiedy?", parsed.plannedDate?.let { Dates.parse(it) }, onDismiss = { sheet = null }) { d ->
            replace(TokenKind.DATE, d?.let { dateWord(it, today) })
        }
        "deadline" -> DateSheet("Termin", parsed.deadline?.let { Dates.parse(it) }, accent = Hue.of("coral").color, onDismiss = { sheet = null }) { d ->
            replace(TokenKind.DEADLINE, d?.let { "do " + "%d.%02d".format(it.dayOfMonth, it.monthValue) })
        }
        "time" -> TimeSheet(parsed.plannedTime, duration, onDismiss = { sheet = null }) { t, len ->
            duration = len
            replace(TokenKind.TIME, t)
        }
        "project" -> ProjectPickerSheet(project?.id, onDismiss = { sheet = null }) { id ->
            if (typedProject != null) replace(TokenKind.PROJECT, null)
            projectId = id
        }
    }
    LaunchedEffect(sheet) { if (sheet == null) runCatching { focus.requestFocus() } }
}
