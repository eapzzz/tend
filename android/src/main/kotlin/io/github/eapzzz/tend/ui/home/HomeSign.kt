package io.github.eapzzz.tend.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.home.Doorstep
import io.github.eapzzz.tend.home.HomeError
import io.github.eapzzz.tend.home.Nearby
import io.github.eapzzz.tend.home.nearby
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Group
import io.github.eapzzz.tend.ui.GroupDivider
import io.github.eapzzz.tend.ui.GroupRow
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.SoftField
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.mini.Emblem
import io.github.eapzzz.tend.ui.mini.Fact
import io.github.eapzzz.tend.ui.mini.MiniHeader
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.mini.Oops
import io.github.eapzzz.tend.ui.rememberHaptics
import tend.core.home.Address

/** From Android 17 on, an app has to ask before it talks to anything in the local network. */
private fun mayLookAround(c: Context) = Build.VERSION.SDK_INT < 37 || c.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED

@Composable
fun HomeSignIn(nav: MiniNav, onIn: () -> Unit) {
    val ui = LocalUi.current
    val source = ui.data.home
    val context = LocalContext.current
    val haptics = rememberHaptics()
    // Signing in again: the address is known, so there is nothing to look for.
    val known = remember { source.house.value?.ways?.firstOrNull() }
    var address by remember { mutableStateOf(known.orEmpty()) }
    var chosen by remember { mutableStateOf<Nearby?>(null) }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var at by remember { mutableStateOf<Doorstep?>(null) }
    var seen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var may by remember { mutableStateOf(mayLookAround(context)) }
    var then by remember { mutableStateOf<(() -> Unit)?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        may = it
        if (it) then?.invoke() else if (then != null) { haptics.thud(); error = "Android nie wpuszcza mnie do domowej sieci. Zezwól na urządzenia w pobliżu: ustawienia Androida, Aplikacje, Tend, Uprawnienia." }
        then = null
    }
    val around = remember { mutableStateListOf<Nearby>() }
    LaunchedEffect(may) { if (may && known == null) nearby(context).collect { n -> if (around.none { it.ways.first() == n.ways.first() }) around.add(n) } }

    val keys = LocalSoftwareKeyboardController.current
    fun go() {
        if (busy) return
        busy = true; error = null
        ui.launch {
            try {
                val step = at
                if (step != null) source.code(step, code.trim()) else {
                    val ways = chosen?.ways ?: Address.tries(address).ifEmpty { throw HomeError(if (address.trim().startsWith("http://", true)) "open" else "address") }
                    at = source.signIn(ways, name.trim(), password)
                }
                if (at == null || step != null) { haptics.complete(); password = ""; onIn() } else haptics.tick()
            } catch (e: HomeError) {
                error = words(e); haptics.thud()
                // A login that has run out of time starts from the password again.
                if (e.kind == "expired") { at = null; code = "" }
            } finally { busy = false }
        }
    }
    fun enter() {
        // What comes of it is written where the keyboard is now.
        keys?.hide()
        val near = (chosen?.ways ?: Address.tries(address)).any { Address.near(Address.host(it)) }
        if (near && !may) { then = ::go; ask.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) } else go()
    }
    val ready = if (at != null) code.isNotBlank() else address.isNotBlank() && name.isNotBlank() && password.isNotEmpty()

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        MiniHeader(nav, "Dom", "Światła, sceny i telewizor pod kciukiem", first = true)
        Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) { Emblem(busy, "home") }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AnimatedVisibility(at == null, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnimatedVisibility(known == null && (around.isNotEmpty() || !may), enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
                        Group {
                            if (!may) GroupRow("Poszukaj w domowym Wi-Fi", sub = "Android zapyta o zgodę na sieć lokalną", glyph = "wifi") { ask.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }
                            around.forEachIndexed { i, n ->
                                if (i > 0) GroupDivider()
                                GroupRow(n.name, sub = n.ways.first().substringAfter("://"), glyph = "home", chevron = false, trailing = { if (chosen == n) Glyph("check_circle", size = 24.dp, tint = Tok.accent) }) { haptics.tick(); chosen = n; address = n.ways.first().substringAfter("://"); error = null }
                            }
                        }
                    }
                    SoftField(address, { address = it; chosen = null; error = null }, "Adres, np. 192.168.1.10", keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, imeAction = ImeAction.Next))
                    SoftField(name, { name = it; error = null }, "Nazwa użytkownika", fills = ContentType.Username, keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Next))
                    SoftField(
                        password, { password = it; error = null }, "Hasło", fills = ContentType.Password, onDone = ::enter, keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        visual = if (seen) VisualTransformation.None else PasswordVisualTransformation(),
                        trailing = { Glyph(if (seen) "visibility_off" else "visibility", Modifier.clip(CircleShape).clickable { seen = !seen }.padding(2.dp), size = 24.dp, tint = Tok.text2, contentDescription = if (seen) "Ukryj hasło" else "Pokaż hasło") },
                    )
                }
            }
            AnimatedVisibility(at != null, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                SoftField(code, { code = it; error = null }, "Kod z aplikacji uwierzytelniającej", Modifier.focusRequester(focus), fills = ContentType.SmsOtpCode, onDone = ::enter, keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
            }
            Oops(error)
            PrimaryButton(if (busy) "Łączę…" else if (at != null) "Potwierdź" else "Połącz", enabled = !busy && ready, glyph = "login") { enter() }
        }
        Column(Modifier.padding(horizontal = 26.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Fact("lock", "Hasło idzie tylko do twojego Home Assistanta i nigdzie nie jest zapisywane. Telefon dostaje klucz, który wyłączysz w Home Assistant, w profilu, w zakładce Bezpieczeństwo.")
            Fact("info", "Bez Home Assistanta tu nic nie zadziała. To on zna twoje lampy, rolety i telewizor.")
        }
        Spacer(Modifier.height(12.dp))
    }
}
