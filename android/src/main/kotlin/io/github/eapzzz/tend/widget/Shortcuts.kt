package io.github.eapzzz.tend.widget

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import io.github.eapzzz.tend.CaptureActivity
import io.github.eapzzz.tend.MainActivity
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.notify.Badges
import io.github.eapzzz.tend.ui.mini.MiniApps

/** Long press on the app icon: add, pick something to do, see the day, and mini-apps that ask for a place there. */
object Shortcuts {
    fun publish(context: Context) {
        fun one(id: String, label: String, glyph: String, intent: Intent) = ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label).setIntent(intent)
            .setIcon(IconCompat.createWithAdaptiveBitmap(Badges.symbol(context, glyph, 216, 0xFF1D2B4A.toInt(), 0xFFDAE2FF.toInt(), square = true)))
            .build()
        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(
                context,
                listOf(
                    one("add", "Dodaj zadanie", "add", CaptureActivity.intent(context)),
                    one("now", "Co teraz?", "wand_stars", MainActivity.intent(context, MainActivity.WHAT_NOW)),
                    one("plan", "Plan dnia", "view_agenda", MainActivity.intent(context, MainActivity.PLAN)),
                ) + MiniApps.all.filter { (context as Tend).settings.ui.value.shows(it.id) }.mapNotNull { m -> m.shortcut?.let { one("mini-${m.id}", it, m.glyph, MainActivity.intent(context, "mini/${m.id}")) } },
            )
        }
    }
}
