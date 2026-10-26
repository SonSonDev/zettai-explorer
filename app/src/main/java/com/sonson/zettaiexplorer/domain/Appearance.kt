package com.sonson.zettaiexplorer.domain

/** The interface themes the app ships. [Ma] is the minimalist paper-and-ink one; [Sober] is the first, plainer one; [Ink] is midnight ink on paper, the colours of the launcher icon. */
enum class ThemeChoice { Ma, Sober, Ink }

/** The typeface of the interface: the phone's own, or a Latin subset of Zen Kaku Gothic New bundled with the app. */
enum class FontChoice { ZenKaku, System }

/** What the user picked in the appearance dialog. Dark or light follows the phone. */
data class Appearance(val theme: ThemeChoice = ThemeChoice.Ma, val font: FontChoice = FontChoice.ZenKaku)

/** The choice stored under [name], or [default] when nothing is stored or the name is unknown (an older or newer app wrote it). */
inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
