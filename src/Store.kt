package io.github.xynelio.steady

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("steady", Context.MODE_PRIVATE)
    val hasEnabled get() = prefs.getBoolean("hasEnabled", false)
    fun markEnabled() {
        if (!hasEnabled) prefs.edit().putBoolean("hasEnabled", true).apply()
    }
    val apps: Set<String> get() = prefs.getStringSet("apps", emptySet()).orEmpty()
    val rules: Rules get() {
        val previous = prefs.getInt("limit", 10)
        return Rules(prefs.getInt("delay", 10), prefs.getInt("minutes", 5),
            DayOfWeek.values().associateWith { prefs.getInt("limit.${it.name}", previous) },
            strict = prefs.getBoolean("strict", false))
    }

    fun day(): Day {
        val now = LocalDate.now().toEpochDay()
        return Day(prefs.getLong("day", now), prefs.getInt("opens", 0),
            prefs.getLong("streak", 0), prefs.getBoolean("broken", false)).today(now)
    }

    fun record(day: Day) {
        prefs.edit().putLong("day", day.date).putInt("opens", day.opens)
            .putLong("streak", day.streak).putBoolean("broken", day.broken).apply()
    }

    fun save(rules: Rules, selected: Set<String>) {
        if (!prefs.contains("day") && selected.isNotEmpty()) record(day())
        prefs.edit().putInt("delay", rules.delay).putInt("minutes", rules.minutes)
            .also { edit -> rules.limits.forEach { (day, limit) -> edit.putInt("limit.${day.name}", limit) } }
            .putBoolean("strict", rules.strict)
            .putStringSet("apps", selected.toSet()).apply()
        sessions.retain(selected)
    }

    companion object { val sessions = Sessions() }
}
