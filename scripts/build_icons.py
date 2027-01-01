#!/usr/bin/env python3
"""Build Tend's icon catalogue and the subset Material Symbols font.

Usage: python3 scripts/build_icons.py ROUNDED_TTF CODEPOINTS

ROUNDED_TTF and CODEPOINTS are the variable "Material Symbols Rounded" font and its
codepoints file from github.com/google/material-design-icons (variablefont/). They are
not committed; only the generated outputs are:

- core/src/commonMain/kotlin/tend/core/IconData.kt   (catalogue + UI glyphs)
- android/src/main/res/font/symbols.ttf               (FILL 0-1 and wght 300-700 kept variable, subset)
"""
import sys
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = Path(__file__).resolve().parent.parent
TSV = ROOT / "scripts/icons/icons.tsv"
KOTLIN = ROOT / "core/src/commonMain/kotlin/tend/core/IconData.kt"
FONT_OUT = ROOT / "android/src/main/res/font/symbols.ttf"
CATEGORIES = ["DOM", "JEDZENIE", "SPORT", "SZKOLA", "PRACA", "TRANSPORT", "ZDROWIE", "LUDZIE", "ROZRYWKA", "NATURA", "ZAKUPY", "INNE"]

# Interface glyphs: drawn by the app, never offered in the icon picker.
UI = [
    "add", "inbox", "calendar_today", "calendar_view_week", "calendar_view_month", "autorenew", "more_horiz",
    "settings", "close", "check", "check_circle", "chevron_right", "chevron_left", "expand_more", "expand_less",
    "arrow_back", "palette", "schedule", "notifications", "sync", "cloud_done", "cloud_off", "info", "download",
    "upload", "text_fields", "insights", "search", "undo", "more_vert", "drag_indicator", "radio_button_unchecked",
    "vibration", "animation", "contrast", "lock", "lock_open", "account_tree", "list", "tune", "bolt", "light_mode", "dark_mode",
    "shopping_bag", "sports_esports", "folder", "history", "repeat", "notes", "label", "link", "visibility_off",
    "notifications_off", "group", "timer", "snooze", "check_box", "check_box_outline_blank", "delete", "calendar_month",
    "flag", "remove", "today", "adjust", "event_note", "person", "bedtime", "sticky_note_2", "grid_view",
    "self_improvement", "local_fire_department", "hourglass_top", "arrow_forward_ios", "event_upcoming", "edit_note", "content_copy", "keyboard_arrow_down", "view_agenda",
    "alarm", "alarm_off", "bed", "touch_app", "qr_code_scanner", "nfc", "flashlight_on", "wb_twilight", "clear_night", "routine", "push_pin", "acute", "more_time", "update", "event_busy",
    "warning", "arrow_forward", "arrow_downward", "arrow_upward", "done_all", "play_arrow", "pause", "stop",
    "skip_next", "replay", "low_priority", "move_down", "keyboard_arrow_up", "home", "auto_awesome", "swipe",
    "keyboard_double_arrow_right", "pending", "sunny", "wb_sunny", "fiber_manual_record", "event_available",
    "playlist_add_check", "electric_bolt", "hotel", "coffee", "nightlight", "event_repeat",
    "wallpaper", "radio_button_checked", "add_circle", "dark_mode", "brightness_6", "notifications_active",
    "check_circle", "snooze", "timelapse", "fast_forward", "do_not_disturb_on", "tune", "info",
    "add_task", "casino", "shuffle", "priority_high", "vertical_align_bottom", "checklist", "meeting_room",
    "task_alt", "keyboard_return", "stylus_note", "wand_stars", "lightbulb_2",
    "my_location", "near_me", "navigation", "local_atm", "share", "contactless", "location_on", "location_off",
    "wifi_off", "report", "open_in_new", "alt_route", "verified", "refresh", "percent", "dialpad",
    "escalator", "elevator", "stairs", "turn_left", "turn_right", "door_open", "layers", "view_in_ar", "wc", "accessible", "trip_origin", "explore",
    # The browser companion.
    "keyboard", "keyboard_command_key", "select_all", "close_fullscreen", "open_in_full", "left_panel_close", "left_panel_open",
    "login", "colorize", "star", "image", "search_off", "calendar_view_day", "redo", "archive", "unarchive", "bar_chart",
    "trophy", "videogame_asset", "shopping_cart_checkout", "trending_up", "savings", "sync_problem", "install_desktop", "mouse",
    # Szkoła.
    "mail", "send", "campaign", "workspace_premium", "how_to_reg", "swap_horiz", "edit_square", "attach_file", "logout", "visibility",
    "trending_down", "sentiment_satisfied", "thumb_up", "thumb_down", "sports_gymnastics", "music_note", "computer", "groups",
    "health_and_safety", "calendar_clock", "celebration", "edit_calendar", "sort", "error",
    # Moduły and copies.
    "extension", "settings_backup_restore", "cloud_sync",
    # Dom.
    "light_off", "tv", "theaters", "settings_remote", "volume_up", "volume_down", "volume_off", "power_settings_new", "skip_previous", "keyboard_arrow_left", "keyboard_arrow_right",
    "fast_rewind", "blinds", "outlet", "mode_fan", "sensors", "speaker", "widgets", "table_lamp", "light",
]


def fold(s: str) -> str:
    return s.lower().translate(str.maketrans("ąćęłńóśźż", "acelnoszz"))


def main(font_path: str, codepoints_path: str) -> None:
    codepoints = {}
    for line in Path(codepoints_path).read_text().splitlines():
        name, hexcode = line.split()
        codepoints[name] = int(hexcode, 16)

    rows, errors, seen = [], [], set()
    for n, line in enumerate(TSV.read_text().splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        name, category, keywords = line.split("\t")
        words = [w.strip() for w in keywords.split(",") if w.strip()]
        if name not in codepoints:
            errors.append(f"line {n}: {name} is not in Material Symbols")
        if category not in CATEGORIES:
            errors.append(f"line {n}: unknown category {category}")
        if name in seen:
            errors.append(f"line {n}: duplicate {name}")
        bad = [w for w in words if fold(w) != w or " " in w]
        if bad:
            errors.append(f"line {n}: keywords must be folded single words: {bad}")
        seen.add(name)
        rows.append((name, category, words))
    for name in UI:
        if name not in codepoints:
            errors.append(f"UI glyph {name} is not in Material Symbols")
    if errors:
        sys.exit("\n".join(errors))

    def kt_str(s: str) -> str:
        return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'

    lines = [
        "// Generated by scripts/build_icons.py from scripts/icons/icons.tsv. Do not edit.",
        "package tend.core",
        "",
        "internal val iconRows: List<IconDef> = listOf(",
    ]
    for name, category, words in rows:
        kws = ", ".join(kt_str(w) for w in words)
        lines.append(f"    IconDef({kt_str(name)}, 0x{codepoints[name]:x}, IconCategory.{category}, listOf({kws})),")
    lines += [")", "", "internal val uiGlyphs: Map<String, Int> = mapOf("]
    lines += [f"    {kt_str(n)} to 0x{codepoints[n]:x}," for n in UI]
    lines += [")", ""]
    KOTLIN.write_text("\n".join(lines))

    font = TTFont(font_path)
    options = subset.Options()
    options.layout_features = []  # glyphs are drawn by codepoint, so no ligatures
    options.name_IDs = ["*"]
    options.notdef_outline = True
    sub = subset.Subsetter(options)
    sub.populate(unicodes={codepoints[n] for n, _, _ in rows} | {codepoints[n] for n in UI})
    sub.subset(font)
    # FILL and weight stay variable so the app can fill selected icons, as Material does.
    static = instancer.instantiateVariableFont(font, {"FILL": (0, 1), "GRAD": 0, "opsz": 24, "wght": (300, 700)})
    FONT_OUT.parent.mkdir(parents=True, exist_ok=True)
    static.save(FONT_OUT)
    print(f"{len(rows)} catalogue icons, {len(UI)} UI glyphs, {FONT_OUT.stat().st_size // 1024} KB font")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
