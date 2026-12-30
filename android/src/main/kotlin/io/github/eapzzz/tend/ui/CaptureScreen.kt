package io.github.eapzzz.tend.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.Tend
import kotlinx.coroutines.launch
import tend.core.Task

/** The quick add panel alone over another app; "Więcej" turns it into the full editor. */
@Composable
fun CaptureScreen(app: Tend, start: Task, onDone: () -> Unit) {
    // A thought caught over another app is always the owner's own, also during a demo.
    val ui = remember { Ui(app, app.own, null) }
    val device by app.settings.ui.collectAsStateWithLifecycle()
    reducedMotionFlag = device.reducedMotion
    val scope = rememberCoroutineScope()
    val shown = remember { Animatable(0f) }
    var full by remember { mutableStateOf<Task?>(null) }
    LaunchedEffect(full) { shown.snapTo(0f); shown.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 420f)) }
    fun leave() { scope.launch { shown.animateTo(0f, spring(dampingRatio = 1f, stiffness = 700f)); onDone() } }

    CompositionLocalProvider(LocalUi provides ui, androidx.compose.material3.LocalContentColor provides Tok.text) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f * if (full == null) shown.value.coerceIn(0f, 1f) else 1f))) {
            val grow = Modifier.growFrom({ null }, { shown.value }, Color.Transparent)
            val t = full
            if (t == null) QuickAddPanel(start, grow, onMore = { full = it }, onClose = { leave() })
            else Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 6.dp).then(grow)) { Editor(EditTarget.New(t)) { leave() } }
        }
    }
}
