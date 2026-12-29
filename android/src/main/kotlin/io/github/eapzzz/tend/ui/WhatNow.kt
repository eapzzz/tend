@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import tend.core.NextUp
import tend.core.School
import tend.core.Task

private fun minuteNow() = LocalTime.now().let { it.hour * 60 + it.minute }

/** The time at hand: [minutes] until the next thing on today's line (null = open) and the same in words. */
private class Room(val minutes: Int?, val text: String?)

private fun roomNow(ui: Ui): Room {
    val now = minuteNow()
    val line = ui.timed(Dates.today())
    line.firstOrNull { val s = Dates.minutesOf(it.value.plannedTime!!); School.isBlock(it.id) && now >= s && now < s + (it.value.durationMin ?: 0) }
        ?.let { return Room(null, "W szkole do ${Dates.hhmm(Dates.minutesOf(it.value.plannedTime!!) + (it.value.durationMin ?: 0))}") }
    val next = line.firstOrNull { Dates.minutesOf(it.value.plannedTime!!) > now } ?: return Room(null, null)
    val left = Dates.minutesOf(next.value.plannedTime!!) - now
    return Room(left, "Masz ${Pl2.left(left)}, potem ${next.value.title}")
}

/** The way into [WhatNowScreen]: a shape that never quite sits still. */
@Composable
fun WhatNowCard(modifier: Modifier = Modifier) {
    val ui = LocalUi.current
    rememberNow() // keeps the free time current
    val room = roomNow(ui)
    val turn = rememberInfiniteTransition(label = "now").animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "turn")
    Row(
        modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.tertiaryContainer).pressable(onClick = { ui.whatNow() }).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else turn.value }.clip(MaterialShapes.Cookie9Sided.toShape()).background(Tok.tertiary))
            Glyph("wand_stars", size = 28.dp, tint = Tok.tertiary.onTone)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("Co teraz?", style = Ty.navTitle, color = Tok.onTertiaryContainer)
            Text(
                room.text ?: "Podpowiem jedną rzecz na początek",
                style = Ty.meta, color = Tok.onTertiaryContainer.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Glyph("chevron_right", size = 24.dp, tint = Tok.onTertiaryContainer.copy(alpha = 0.7f))
    }
}

/** Why this one, in one line. */
private fun reason(t: Task, look: TaskLookup, today: LocalDate): String {
    val due = Dates.parse(t.deadline)
    val planned = Dates.parse(t.plannedDate)
    return when {
        due != null && due <= today.plusDays(2) -> deadlineLabel(due, today).first.replaceFirstChar { it.uppercase() }
        t.priority < 4 -> "Priorytet P${t.priority}"
        planned == today -> "Zaplanowane na dziś"
        planned != null -> "Czeka od ${Dates.short(planned, today)}"
        else -> look.project(t)?.let { "Z projektu ${it.value.name}" } ?: "Pomysł z Inboxu"
    }
}

/**
 * For the moment when everything is equally loud: one card, one reason, three answers. Starting
 * puts the task on the line now and opens Focus. A thrown card goes under the pile.
 */
@Composable
fun WhatNowScreen(onClose: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val look = remember(tasks, projects) { TaskLookup(tasks, emptyList(), projects) }
    val today = Dates.today()
    val room = remember { roomNow(ui) }
    val free = room.minutes
    val pile = remember(tasks) { NextUp.candidates(tasks.map { it.id to it.value }, today.toKotlinLocalDate(), free).mapNotNull { (id, _) -> look.byId[id] } }
    var turn by remember { mutableIntStateOf(0) }
    val throwX = remember { Animatable(0f) }
    val deal = remember { Animatable(if (reducedMotionFlag) 1f else 0f) }
    LaunchedEffect(turn) { if (!reducedMotionFlag) { deal.snapTo(0f); deal.animateTo(1f, Motion.spatial()) } }
    BackHandler(onBack = onClose)

    fun next(dir: Float) {
        if (pile.size < 2) return
        haptics.click()
        scope.launch {
            if (!reducedMotionFlag) throwX.animateTo(dir * 1.4f, tween(200))
            turn++
            throwX.snapTo(0f)
        }
    }

    Box(Modifier.fillMaxSize().background(Tok.bgTop).clickable(interactionSource = null, indication = null) {}) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("Co teraz?", style = Ty.largeTitle)
                    Text(room.text ?: "Do końca dnia nic już nie goni", style = Ty.meta, color = Tok.text2)
                }
                RoundButton("close", size = 48.dp, label = "Zamknij", onClick = onClose)
            }
            if (pile.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { EmptyState("coffee", "Nic nie czeka", "Możesz spokojnie nic nie robić.") }
                return@Column
            }
            val e = pile[turn % pile.size]
            val t = e.value
            val c = taskColor(look, t)
            val len = t.durationMin?.takeIf { it > 0 }
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                // What waits underneath peeks out, so it is clear there is a pile.
                for (k in minOf(2, pile.size - 1) downTo 1) {
                    val under = taskColor(look, pile[(turn + k) % pile.size].value)
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val lift = abs(throwX.value).coerceAtMost(1f)
                            val depth = k - lift
                            transformOrigin = TransformOrigin(0.5f, 1f); translationY = 9.dp.toPx() * depth; scaleX = 1f - 0.06f * depth; scaleY = 1f - 0.03f * depth
                        }.clip(RoundedCornerShape(40.dp)).background(Tones.container(under).copy(alpha = 0.6f)),
                    )
                }
                val shape = remember(e.id) { listOf(MaterialShapes.Cookie9Sided, MaterialShapes.Sunny, MaterialShapes.Clover8Leaf, MaterialShapes.Cookie7Sided, MaterialShapes.Pentagon)[Math.floorMod(e.id.hashCode(), 5)] }
                val spin = rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(30_000, easing = LinearEasing)), label = "deg")
                Column(
                    Modifier.fillMaxSize().graphicsLayer {
                        translationX = throwX.value * size.width; rotationZ = throwX.value * 14f
                        val d = deal.value; scaleX = 0.92f + 0.08f * d; scaleY = 0.92f + 0.08f * d; alpha = (0.3f + 0.7f * d).coerceIn(0f, 1f)
                    }.pointerInput(pile.size) {
                        detectHorizontalDragGestures(
                            onDragEnd = { if (abs(throwX.value) > 0.25f && pile.size > 1) next(if (throwX.value > 0) 1f else -1f) else scope.launch { throwX.animateTo(0f, Motion.fastSpatial()) } },
                            onDragCancel = { scope.launch { throwX.animateTo(0f, Motion.fastSpatial()) } },
                        ) { change, dx -> change.consume(); scope.launch { throwX.snapTo(throwX.value + dx / size.width) } }
                    }.clip(RoundedCornerShape(40.dp)).background(Tones.container(c)).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(Modifier.clip(CircleShape).background(Tones.onContainer(c).copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(reason(t, look, today), style = Ty.chip, color = Tones.onContainer(c))
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else spin.value + 90f * (1f - deal.value) }.clip(shape.toShape()).background(c))
                            TaskGlyph(t, look.glyph(t), 76.dp, c.onTone)
                        }
                    }
                    Text(t.title, style = Ty.editorTitle, color = Tones.onContainer(c), textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            len == null -> "Zacznij od 25 minut"
                            NextUp.fits(t, free) -> durationLabel(len) + if (free != null) ", zmieści się" else ""
                            else -> "${durationLabel(len)}, zrób kawałek"
                        },
                        style = Ty.meta, color = Tones.onContainer(c).copy(alpha = 0.8f), modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            PrimaryButton("Zaczynam", glyph = "play_arrow") {
                val now = t.copy(plannedDate = today.toString(), plannedTime = Dates.hhmm(minuteNow()), durationMin = minOf(len ?: 25, maxOf(free ?: Int.MAX_VALUE, 5)))
                ui.edit(e, now)
                onClose()
                ui.focus(e.copy(value = now))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Inne", Modifier.weight(1f), enabled = pile.size > 1, color = Tok.secondaryContainer, glyph = "shuffle") { next(-1f) }
                PrimaryButton("Już zrobione", Modifier.weight(1f), color = Tok.secondaryContainer, glyph = "check") { haptics.complete(); ui.finish(e) }
            }
        }
    }
}
