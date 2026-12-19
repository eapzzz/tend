package io.github.eapzzz.tend.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Więcej: the parts of Tend that are not daily planning. */
@Composable
fun MoreScreen() {
    val ui = LocalUi.current
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") { TabHeader("Więcej", null) }
        item(key = "rows") {
            Group(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                GroupRow("Zakupy", glyph = "shopping_bag", iconHue = Hue.of("coral"), sub = "Lista życzeń i saldo") { ui.open(Route.Wishes) }
                GroupDivider()
                GroupRow("Gry", glyph = "sports_esports", iconHue = Hue.of("deepblue"), sub = "Co grasz i co czeka") { ui.open(Route.Games) }
                GroupDivider()
                GroupRow("Wgląd", glyph = "insights", iconHue = Hue.of("leaf"), sub = "Jak ci idzie, bez liczników") { ui.open(Route.Stats) }
                GroupDivider()
                GroupRow("Projekty", glyph = "folder", iconHue = Hue.of("yellow"), sub = "Długie plany i obszary życia") { ui.open(Route.Projects) }
            }
            Spacer(Modifier.height(CapsuleClearance))
        }
    }
}
