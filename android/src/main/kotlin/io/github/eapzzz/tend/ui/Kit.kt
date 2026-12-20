@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition.PRIMITIVE_CLICK
import android.os.VibrationEffect.Composition.PRIMITIVE_LOW_TICK
import android.os.VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
import android.os.VibrationEffect.Composition.PRIMITIVE_THUD
import android.os.VibrationEffect.Composition.PRIMITIVE_TICK
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- feedback

/**
 * Haptics from the rebuild design's table (§7), built from VibrationEffect primitives where the
 * device supports them and falling back to the view's haptic constants. Respects the user's setting.
 */
class Haptics(private val enabled: Boolean, private val h: androidx.compose.ui.hapticfeedback.HapticFeedback, private val vibrator: Vibrator?) {
    /** Time wheel, chips, every 5-minute snap. */
    fun tick() = play(HapticFeedbackType.SegmentTick, PRIMITIVE_TICK to 0.5f)
    /** Hour lines while dragging. */
    fun strongTick() = play(HapticFeedbackType.SegmentFrequentTick, PRIMITIVE_TICK to 1f)
    /** Magnet to a neighbour, buttons, crossing a swipe threshold. */
    fun click() = play(HapticFeedbackType.ContextClick, PRIMITIVE_CLICK to 0.8f)
    /** Drop, sheet detent. */
    fun lowTick() = play(HapticFeedbackType.SegmentTick, PRIMITIVE_LOW_TICK to 1f)
    /** Completing a task: a quick rise, then a click. */
    fun complete() = play(HapticFeedbackType.Confirm, PRIMITIVE_QUICK_RISE to 0.6f, PRIMITIVE_CLICK to 1f)
    /** Delete, discard. */
    fun thud() = play(HapticFeedbackType.Reject, PRIMITIVE_THUD to 1f)
    fun gestureStart() { if (enabled) h.performHapticFeedback(HapticFeedbackType.LongPress) }
    fun threshold() = click()

    // Names used by screens written before the design system.
    fun confirm() = complete()
    fun press() = click()
    fun long() = gestureStart()

    private fun play(fallback: HapticFeedbackType, vararg primitives: Pair<Int, Float>) {
        if (!enabled) return
        val v = vibrator
        if (v != null && v.areAllPrimitivesSupported(*primitives.map { it.first }.toIntArray())) {
            val c = VibrationEffect.startComposition()
            primitives.forEach { (p, scale) -> c.addPrimitive(p, scale) }
            v.vibrate(c.compose())
        } else h.performHapticFeedback(fallback)
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val prefs by LocalUi.current.app.settings.ui.collectAsStateWithLifecycle()
    val h = LocalHapticFeedback.current
    val context = LocalContext.current
    return remember(prefs.haptics, h) {
        Haptics(prefs.haptics, h, context.getSystemService(VibratorManager::class.java)?.defaultVibrator?.takeIf { it.hasVibrator() })
    }
}

/** The app's calm-motion setting, or the system's "remove animations". */
@Composable
fun reducedMotion(): Boolean {
    val app = LocalUi.current.app.settings.ui.collectAsStateWithLifecycle().value.reducedMotion
    val context = LocalContext.current
    val system = remember { AndroidSettings.Global.getFloat(context.contentResolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    return app || system
}

/** Press feedback: a small springy squash, like a physical button. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressable(onLongClick: (() -> Unit)? = null, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val still = reducedMotion()
    val scale by animateFloatAsState(if (pressed && !still) 0.96f else 1f, Motion.press(), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(interactionSource = source, indication = null, enabled = enabled, onLongClick = onLongClick, onClick = onClick)
}

// ---------------------------------------------------------------- atoms

/**
 * A tonal tile with the item's symbol. Without an emoji it shows the first letter of [name],
 * or a soft clover: something that reads as intended, never a stray dot.
 */
@Composable
fun EmojiTile(emoji: String?, hue: Hue, size: Dp = 40.dp, modifier: Modifier = Modifier, name: String? = null) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.34f)).background(Tones.container(hue.color)),
        contentAlignment = Alignment.Center,
    ) {
        val letter = name?.trim()?.firstOrNull { it.isLetterOrDigit() }?.uppercase()
        when {
            emoji != null -> Text(emoji, fontSize = (size.value * 0.5f).sp, lineHeight = (size.value * 0.6f).sp)
            letter != null -> Text(letter, style = Ty.number.copy(fontSize = (size.value * 0.46f).sp, lineHeight = (size.value * 0.5f).sp), color = Tones.onContainer(hue.color))
            else -> Box(Modifier.size(size * 0.46f).clip(MaterialShapes.Clover4Leaf.toShape()).background(hue.color))
        }
    }
}

@Composable
fun Pill(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    hue: Hue? = null,
    icon: ImageVector? = null,
    emoji: String? = null,
    glyph: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val bg by animateColorAsState(
        when {
            selected && hue != null && hue != Hue.neutral -> hue.color
            selected -> Tok.accent
            hue != null && hue != Hue.neutral -> Tones.container(hue.color)
            else -> Tok.control
        },
        Motion.effect(), label = "pill",
    )
    val fg = when {
        selected && hue != null && hue != Hue.neutral -> hue.color.onTone
        selected -> Tok.onAccent
        hue != null && hue != Hue.neutral -> Tones.onContainer(hue.color)
        else -> Tok.text
    }
    val r by animateDpAsState(if (selected) 20.dp else 10.dp, Motion.fastSpatial(), label = "pillShape")
    Row(
        modifier.clip(RoundedCornerShape(r)).background(bg)
            .then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier)
            .heightIn(min = 38.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (emoji != null) Text(emoji, fontSize = 14.sp)
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = fg)
        if (glyph != null) {
            val fill by androidx.compose.animation.core.animateFloatAsState(if (selected) 1f else 0f, Motion.effect(), label = "fill")
            Glyph(glyph, size = 18.dp, tint = fg, fill = fill)
        }
        Text(label, style = Ty.chip, color = fg, maxLines = 1)
    }
}

/** Small inline metadata: icon + text in a muted or hue colour. */
@Composable
fun Meta(text: String, icon: ImageVector? = null, color: Color = Ink.muted, emoji: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (emoji != null) { Text(emoji, fontSize = 11.sp); Spacer(Modifier.width(3.dp)) }
        if (icon != null) { Icon(icon, null, Modifier.size(14.dp), tint = color); Spacer(Modifier.width(4.dp)) }
        Text(text, style = Ty.footnote, color = color, maxLines = 1)
    }
}

/** Section heading inside screens and sheets: Material's list subheader in the app colour. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 8.dp, top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Ty.section, color = Tok.accent, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** True inside sheets, whose background is a step lighter; groups step up with it. */
val LocalOnSheet = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * Material Expressive's segmented list: rows on rounded surfaces, split by 2 dp of the
 * background instead of hairlines, so each row reads as its own piece of one group.
 */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val onSheet = LocalOnSheet.current
    val bg = if (onSheet) MaterialTheme.colorScheme.surfaceContainerHigh else Tok.card
    androidx.compose.runtime.CompositionLocalProvider(LocalGap provides if (onSheet) Tok.sheet else Tok.bgTop) {
        Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(bg), content = content)
    }
}

private val LocalGap = androidx.compose.runtime.compositionLocalOf { Color.Transparent }

@Composable
fun GroupDivider() = Box(Modifier.fillMaxWidth().height(2.dp).background(LocalGap.current))

@Composable
fun GroupRow(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconHue: Hue = Hue.neutral,
    emoji: String? = null,
    glyph: String? = null,
    value: String? = null,
    valueColor: Color = Ink.muted,
    sub: String? = null,
    chevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    // Last on purpose: `GroupRow(...) { ... }` must mean a click, never a composable run on every frame.
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null || emoji != null || glyph != null) {
            val neutral = iconHue == Hue.neutral
            val tile = if (neutral) Tok.secondaryContainer else Tones.container(iconHue.color)
            val ink = if (neutral) Tok.onSecondaryContainer else Tones.onContainer(iconHue.color)
            Box(Modifier.size(40.dp).clip(CircleShape).background(tile), contentAlignment = Alignment.Center) {
                when {
                    emoji != null -> Text(emoji, fontSize = 18.sp)
                    glyph != null -> Glyph(glyph, size = 22.dp, tint = ink)
                    else -> Icon(icon!!, null, Modifier.size(22.dp), tint = ink)
                }
            }
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = Ty.rowStrong)
            if (sub != null) Text(sub, style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(top = 2.dp))
        }
        if (value != null) Text(value, style = Ty.row, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
        trailing?.invoke()
        if (chevron && onClick != null && trailing == null) Glyph("chevron_right", Modifier.padding(start = 4.dp), size = 22.dp, tint = Tok.text3)
    }
}

@Composable
fun GroupSwitch(label: String, checked: Boolean, sub: String? = null, icon: ImageVector? = null, iconHue: Hue = Hue.neutral, glyph: String? = null, onChange: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    GroupRow(label, icon = icon, glyph = glyph, iconHue = iconHue, sub = sub, chevron = false, onClick = { haptics.tick(); onChange(!checked) }, trailing = {
        Spacer(Modifier.width(12.dp))
        TendSwitch(checked) { onChange(it) }
    })
}

/** An empty screen: a slowly turning Material shape with the symbol, then one way forward. */
@Composable
fun EmptyState(emoji: String, title: String, body: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    val turn = androidx.compose.animation.core.rememberInfiniteTransition(label = "empty")
        .animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(tween(30_000, easing = androidx.compose.animation.core.LinearEasing)), label = "turn")
    Column(
        modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else turn.value }.clip(MaterialShapes.Cookie12Sided.toShape()).background(Tok.secondaryContainer))
            // A symbol name draws the Material symbol; anything else is an emoji.
            if (emoji.all { it.isLowerCase() || it == '_' }) Glyph(emoji, size = 52.dp, tint = Tok.onSecondaryContainer)
            else Text(emoji, fontSize = 44.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = Ty.navTitle, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = Ty.meta, color = Tok.text2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        action()
    }
}

/** Set once per frame by the theme; lets drawing code skip decorative motion. */
var reducedMotionFlag = false

/** Primary action button: a filled capsule whose corners tighten under the finger. */
@Composable
fun BigButton(label: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, color: Color = Tok.accent, onColor: Color = Tok.onAccent, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val r by animateDpAsState(if (pressed) 14.dp else 28.dp, Motion.fastSpatial(), label = "corner")
    Row(
        modifier.clip(RoundedCornerShape(r)).background(if (enabled) color else Tok.control)
            .clickable(source, androidx.compose.material3.ripple(color = onColor), enabled = enabled) { haptics.press(); onClick() }
            .heightIn(min = 56.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp), tint = if (enabled) onColor else Tok.text3); Spacer(Modifier.width(8.dp)) }
        Text(label, style = Ty.button, color = if (enabled) onColor else Tok.text3)
    }
}

@Composable
fun RoundIcon(icon: ImageVector, contentDescription: String, modifier: Modifier = Modifier, tint: Color = Tok.text, bg: Color = Tok.control, size: Dp = 44.dp, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val r by animateDpAsState(if (pressed) size * 0.3f else size / 2, Motion.fastSpatial(), label = "corner")
    Box(modifier.size(size).clip(RoundedCornerShape(r)).background(bg).clickable(source, androidx.compose.material3.ripple()) { haptics.tick(); onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, Modifier.size(size * 0.5f), tint = tint)
    }
}

/** Material's filled text field, without the underline: a rounded tonal surface. */
@Composable
fun SoftField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    singleLine: Boolean = true,
    accent: Color = Tok.accent,
    icon: ImageVector? = null,
    visual: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val ring by animateColorAsState(if (focused) accent else Color.Transparent, Motion.effect(), label = "ring")
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Tok.control).border(2.dp, ring, RoundedCornerShape(18.dp))
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(22.dp), tint = if (focused) accent else Tok.text2); Spacer(Modifier.width(12.dp)) }
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = Ty.row, color = Tok.text3, maxLines = if (singleLine) 1 else 3)
            BasicTextField(
                value, onChange, singleLine = singleLine,
                textStyle = Ty.row.copy(color = Tok.text), cursorBrush = SolidColor(accent),
                keyboardOptions = keyboard, visualTransformation = visual,
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            )
        }
        trailing?.invoke()
    }
}

// ---------------------------------------------------------------- sheets

/** Every form in Tend opens in Material's bottom sheet: drag handle, 32 dp corners. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TendSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier, skipPartial: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartial),
        containerColor = Tok.sheet,
        contentColor = Tok.text,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle(color = Tok.text3.copy(alpha = 0.6f)) },
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalOnSheet provides true) {
            Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), content = content)
        }
    }
}

// ---------------------------------------------------------------- pickers

@Composable
fun HuePicker(selected: String?, onPick: (String) -> Unit) {
    val haptics = rememberHaptics()
    // All eight colours fit one row, as in Structured's picker.
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Hue.all.forEach { h ->
            val on = h.name == selected
            val p by animateFloatAsState(if (on) 1f else 0f, Motion.fastSpatial(), label = "ring")
            Box(
                Modifier.size(38.dp).graphicsLayer { rotationZ = 45f * p }
                    .clip(if (on) MaterialShapes.Cookie6Sided.toShape() else CircleShape).background(h.color)
                    .pressable { haptics.tick(); onPick(h.name) },
                contentAlignment = Alignment.Center,
            ) { if (on) Icon(Icons.Rounded.Check, h.label, Modifier.size(18.dp).graphicsLayer { rotationZ = -45f * p }, tint = h.color.onTone) }
        }
    }
}

private val emojiGroups = listOf(
    "Dom" to "🏠 🧹 🧺 🧽 🛏️ 🪴 🍳 🛒 🧾 🔧 💡 🗑️ 🚿 🧴 🪥 🐈",
    "Ciało" to "🦷 💊 🏃 🧘 💪 🚴 🏊 😴 🥗 💧 💈 💅 🩺 🧠 🫁 🚶",
    "Praca i nauka" to "💼 💻 📄 📊 📚 ✏️ 🎓 📞 ✉️ 📅 🗂️ 🧮 🔬 🧑‍💻 📝 🗣️",
    "Ludzie" to "❤️ 👪 🎁 🎂 🥂 ☕ 🍕 🤝 💬 👋 🫶 🎉 🍻 👶 🐶 🌹",
    "Pieniądze" to "💰 💳 🏦 📈 🧾 🪙 💸 🛍️ 📦 🏷️ 🔖 🧧 🪪 📮 🧳 🎫",
    "Hobby" to "🎮 🎸 🎧 📷 🎨 🎬 📖 🧩 ♟️ 🎲 🛹 🎤 🧶 🏕️ 🎣 🚗",
    "Rzeczy" to "📱 🖥️ ⌨️ 🖱️ 🎮 🕹️ 👟 👕 🧥 ⌚ 🎒 🪑 🛋️ 🚲 📺 🔊",
    "Inne" to "⭐ 🔥 ✨ 🌱 🌙 ☀️ 🌈 ⚡ 🍀 🧭 🚀 🎯 🔔 📌 🧿 🫧",
).map { (name, s) -> name to s.split(' ') }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmojiPicker(selected: String?, hue: Hue, onPick: (String?) -> Unit) {
    val haptics = rememberHaptics()
    var group by remember { mutableIntStateOf(0) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(emojiGroups.size) { i -> Pill(emojiGroups[i].first, selected = i == group) { haptics.tick(); group = i } }
    }
    Spacer(Modifier.height(10.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = 8) {
        emojiGroups[group].second.forEach { e ->
            val on = e == selected
            Box(
                Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Tones.container(hue.color) else Tok.control)
                    .pressable { haptics.tick(); onPick(if (on) null else e) },
                contentAlignment = Alignment.Center,
            ) { Text(e, fontSize = 22.sp) }
        }
    }
}

private val monthsNom = listOf("styczeń", "luty", "marzec", "kwiecień", "maj", "czerwiec", "lipiec", "sierpień", "wrzesień", "październik", "listopad", "grudzień")
private val weekLetters = listOf("pn", "wt", "śr", "cz", "pt", "sb", "nd")

/**
 * Date chooser used for plans and deadlines: quick choices first (that is what you pick 90% of
 * the time), then a swipeable month with dots on days that already have something.
 */
@Composable
fun DateSheet(
    title: String,
    initial: LocalDate?,
    busy: Map<LocalDate, Int> = emptyMap(),
    allowNone: Boolean = true,
    accent: Color = Ink.marigold,
    onDismiss: () -> Unit,
    onPick: (LocalDate?) -> Unit,
) {
    val haptics = rememberHaptics()
    val today = Dates.today()
    TendSheet(onDismiss) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.dp))
        val saturday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
        val monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        val quick = listOfNotNull(
            Triple("☀️", "Dziś", today),
            Triple("🌅", "Jutro", today.plusDays(1)),
            Triple("🛋️", if (today.dayOfWeek >= DayOfWeek.SATURDAY) "Ten weekend" else "Weekend", saturday),
            Triple("📅", "Przyszły tydzień", monday),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quick.forEach { (e, label, d) ->
                val on = d == initial
                Column(
                    Modifier.weight(1f).clip(MaterialTheme.shapes.medium).background(if (on) accent.copy(alpha = 0.22f) else Ink.surface2)
                        .pressable { haptics.confirm(); onPick(d); onDismiss() }.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(e, fontSize = 22.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
                    Text(Dates.dayShort(d), style = MaterialTheme.typography.labelSmall, color = Ink.muted)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        MonthCalendar(initial ?: today, initial, busy, accent) { haptics.confirm(); onPick(it); onDismiss() }
        if (allowNone && initial != null) {
            Spacer(Modifier.height(12.dp))
            Pill("Bez daty", icon = Icons.Rounded.Check.takeIf { false }, onClick = { haptics.tick(); onPick(null); onDismiss() })
        }
    }
}

@Composable
fun MonthCalendar(start: LocalDate, selected: LocalDate?, busy: Map<LocalDate, Int>, accent: Color, onPick: (LocalDate) -> Unit) {
    val origin = remember { YearMonth.from(start) }
    val pager = rememberPagerState(initialPage = 120) { 240 }
    val scope = rememberCoroutineScope()
    val month = origin.plusMonths((pager.currentPage - 120).toLong())
    val today = Dates.today()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${monthsNom[month.monthValue - 1].replaceFirstChar { it.uppercase() }} ${month.year}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 4.dp))
        IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) { Icon(Icons.Rounded.ChevronLeft, "Poprzedni miesiąc", tint = Ink.muted) }
        IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) { Icon(Icons.Rounded.ChevronRight, "Następny miesiąc", tint = Ink.muted) }
    }
    Row(Modifier.padding(vertical = 6.dp)) {
        weekLetters.forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Ink.faint, textAlign = TextAlign.Center) }
    }
    HorizontalPager(pager, verticalAlignment = Alignment.Top) { page ->
        val ym = origin.plusMonths((page - 120).toLong())
        val first = ym.atDay(1)
        val offset = first.dayOfWeek.value - 1
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (week in 0 until 6) {
                if (week * 7 - offset >= ym.lengthOfMonth()) break
                Row {
                    for (dow in 0 until 7) {
                        val dayNum = week * 7 + dow - offset + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                            if (dayNum in 1..ym.lengthOfMonth()) {
                                val d = ym.atDay(dayNum)
                                val on = d == selected
                                val past = d.isBefore(today)
                                Box(
                                    Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape)
                                        .background(if (on) accent else Color.Transparent)
                                        .then(if (d == today && !on) Modifier.border(1.5.dp, accent.copy(alpha = 0.7f), CircleShape) else Modifier)
                                        .clickable { onPick(d) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "$dayNum",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = when { on -> Ink.night; past -> Ink.faint; else -> Ink.text },
                                    )
                                    val n = busy[d] ?: 0
                                    if (n > 0 && !on) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        repeat(minOf(n, 3)) { Box(Modifier.size(3.5.dp).clip(CircleShape).background(Ink.muted)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** iOS-like snapping wheel. */
@Composable
fun Wheel(values: List<String>, initial: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    val itemH = 44.dp
    val haptics = rememberHaptics()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val px = with(LocalDensity.current) { itemH.toPx() }
    val center by remember { androidx.compose.runtime.derivedStateOf { state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > px / 2) 1 else 0 } }
    LaunchedEffect(Unit) {
        snapshotFlow { center }.distinctUntilChanged().collect { haptics.tick(); onChange(it.coerceIn(values.indices)) }
    }
    Box(modifier.height(itemH * 5)) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(itemH).clip(MaterialTheme.shapes.small).background(Ink.surface3))
        LazyColumn(state = state, flingBehavior = rememberSnapFlingBehavior(state), contentPadding = PaddingValues(vertical = itemH * 2)) {
            items(values.size) { i ->
                val dist = abs(i - center)
                Box(Modifier.fillMaxWidth().height(itemH), contentAlignment = Alignment.Center) {
                    Text(
                        values[i],
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (dist == 0) Ink.text else Ink.muted.copy(alpha = if (dist == 1) 0.7f else 0.35f),
                    )
                }
            }
        }
    }
}

private val hours = (0..23).map { "%02d".format(it) }
private val minutes = (0..55 step 5).map { "%02d".format(it) }

/** Time + optional length (for the day timeline). */
@Composable
fun TimeSheet(initial: String?, duration: Int?, onDismiss: () -> Unit, onPick: (time: String?, durationMin: Int?) -> Unit) {
    val haptics = rememberHaptics()
    val (ih, im) = (initial ?: "09:00").split(":").map { it.toInt() }
    var h by remember { mutableIntStateOf(ih) }
    var m by remember { mutableIntStateOf((im / 5) * 5) }
    var len by remember { mutableStateOf(duration) }
    TendSheet(onDismiss) {
        Text("Godzina", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("🌄" to "08:00", "☕" to "10:00", "🥪" to "13:00", "🏡" to "17:00", "🍽️" to "19:00", "🌙" to "21:00")) { (e, t) ->
                Pill(t, emoji = e, selected = "%02d:%02d".format(h, m) == t) {
                    haptics.confirm(); onPick(t, len); onDismiss()
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Wheel(hours, ih, Modifier.weight(1f)) { h = it }
            Text(":", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 6.dp))
            Wheel(minutes, im / 5, Modifier.weight(1f)) { m = it * 5 }
        }
        SectionTitle("Ile to potrwa")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(null to "—", 15 to "15 min", 30 to "30 min", 60 to "1 godz.", 90 to "1,5 godz.", 120 to "2 godz.", 180 to "3 godz.")) { (v, l) ->
                Pill(l, selected = len == v) { haptics.tick(); len = v }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (initial != null) BigButton("Usuń godzinę", Modifier.weight(1f), color = Ink.surface2, onColor = Ink.text) { onPick(null, null); onDismiss() }
            BigButton("Ustaw ${"%02d:%02d".format(h, m)}", Modifier.weight(1f)) { onPick("%02d:%02d".format(h, m), len); onDismiss() }
        }
    }
}

// ---------------------------------------------------------------- data viz & delight

@Composable
fun ProgressRing(progress: Float, color: Color, modifier: Modifier = Modifier, stroke: Dp = 6.dp, track: Color = Ink.surface3, content: @Composable BoxScope.() -> Unit = {}) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val s = stroke.toPx()
            val inset = s / 2
            val size = androidx.compose.ui.geometry.Size(size.width - s, size.height - s)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), size, style = Stroke(s))
            drawArc(color, -90f, 360f * p, false, Offset(inset, inset), size, style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

/** A tiny burst of dots when something gets done. Calm: short, no sound, can be turned off. */
@Composable
fun Burst(trigger: Int, color: Color, modifier: Modifier = Modifier) {
    if (trigger == 0) return
    val prefs by LocalUi.current.app.settings.ui.collectAsStateWithLifecycle()
    if (!prefs.celebrate || prefs.reducedMotion) return
    val t = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) { t.snapTo(0f); t.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
    Canvas(modifier) {
        val v = t.value
        if (v >= 1f) return@Canvas
        val c = center
        val r = size.minDimension * (0.35f + 0.6f * v)
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0 + 22.5).toFloat()
            drawCircle(color.copy(alpha = 1f - v), radius = (1f - v) * size.minDimension * 0.07f + 1f, center = Offset(c.x + cos(a) * r, c.y + sin(a) * r))
        }
    }
}

@Composable
fun Appear(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.7f), initialScale = 0.9f), exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.9f)) { content() }
}
