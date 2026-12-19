package io.github.xynelio.steady

import java.time.DayOfWeek
import java.time.LocalDate

fun showXiaomiHelp(systemSecurity: Boolean, connected: Boolean, configured: Boolean, hasEnabled: Boolean) =
    systemSecurity && !connected && (!hasEnabled || configured)

data class Rules(val delay: Int = 10, val minutes: Int = 5,
                 val limits: Map<DayOfWeek, Int> = DayOfWeek.values().associateWith { 10 },
                 val strict: Boolean = false) {
    init {
        require(delay in 1..300 && minutes in 1..180)
        require(DayOfWeek.values().all { limits[it] in 1..999 })
    }
    fun limitFor(day: Day) = limits.getValue(LocalDate.ofEpochDay(day.date).dayOfWeek)
    fun blocksNewSession(day: Day) = strict && day.opens >= limitFor(day)
    fun wouldBreak(day: Day) = day.wouldBreak(limitFor(day))
}

data class Day(val date: Long, val opens: Int = 0, val streak: Long = 0, val broken: Boolean = false) {
    fun today(now: Long): Day {
        if (now <= date) return this
        return Day(now, streak = if (broken) now - date - 1 else streak + now - date)
    }

    fun wouldBreak(limit: Int) = !broken && opens >= limit
    fun confirm(limit: Int): Day {
        val lost = broken || wouldBreak(limit)
        return copy(opens = opens + 1, streak = if (lost) 0 else streak, broken = lost)
    }
}

class Sessions {
    private val ends = mutableMapOf<String, Long>()
    fun remaining(app: String, now: Long) = ((ends[app] ?: 0L) - now).coerceAtLeast(0)
    fun confirm(app: String, now: Long, day: Day, rules: Rules): Day {
        if (remaining(app, now) > 0 || rules.blocksNewSession(day)) return day
        ends[app] = now + rules.minutes * 60_000L
        return day.confirm(rules.limitFor(day))
    }
    fun retain(apps: Set<String>) { ends.keys.retainAll(apps) }
}
