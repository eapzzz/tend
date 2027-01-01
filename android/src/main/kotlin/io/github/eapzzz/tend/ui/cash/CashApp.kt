@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.cash

import androidx.compose.material3.MaterialShapes
import io.github.eapzzz.tend.cash.Cash
import io.github.eapzzz.tend.ui.Pitch
import io.github.eapzzz.tend.ui.mini.MiniApp

/** Where to pay cash into the owner's account. */
val CashApp = MiniApp(
    id = "cash", title = "Wpłatomaty", glyph = "payments", base = Look.MINT, shape = MaterialShapes.Cookie7Sided,
    words = listOf("wplatomat", "wplata", "wplac", "gotowka", "bank", "bankomat", "mbank", "atm", "kasa", "pieniadze"),
    line = { app ->
        // A walk measured a while ago is no longer from here.
        Cash.glance(app)?.takeIf { System.currentTimeMillis() - it.at < 20 * 60_000 }
            ?.let { "Najlepszy: ${if (it.exact) "" else "ok. "}${it.minutes} min pieszo" } ?: "Gdzie wpłacić gotówkę"
    },
    shortcut = "Wpłać gotówkę",
    pitch = Pitch(
        "Gdzie najbliżej wpłacić gotówkę za darmo",
        listOf(
            "near_me" to "Najlepszy wpłatomat stąd i droga na piechotę",
            "percent" to "Opłaty w twoim banku, zanim wyjdziesz",
            "elevator" to "W galerii prowadzi pod same drzwi",
        ),
        "Działa od razu. Raz dziennie pobiera listy banków, ok. 1 MB.",
    ),
    screen = { CashScreen(it) },
)
