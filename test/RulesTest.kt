package io.github.xynelio.steady

import java.time.DayOfWeek
import java.time.LocalDate

fun main() {
    val uniform = DayOfWeek.values().associateWith { 2 }
    val rules = Rules(limits = uniform)
    check(rules.minutes == 5 && rules.delay == 10)
    check(runCatching { Rules(limits = uniform - DayOfWeek.MONDAY) }.isFailure)
    for (invalid in listOf(0, 1000)) {
        check(runCatching { Rules(limits = uniform + (DayOfWeek.SUNDAY to invalid)) }.isFailure)
    }
    val weekly = Rules(limits = DayOfWeek.values().associateWith { it.value })
    val monday = LocalDate.of(2026, 12, 21).toEpochDay()
    for (offset in 0L..13L) {
        check(weekly.limitFor(Day(monday + offset)) == (offset % 7).toInt() + 1)
    }
    val overnight = Sessions()
    val sunday = Day(monday - 1, opens = 6, streak = 3)
    val seventh = overnight.confirm("a", 1000, sunday, weekly)
    check(!seventh.broken && weekly.wouldBreak(seventh))
    val next = seventh.today(monday)
    check(next.opens == 0 && next.streak == 4L && !weekly.wouldBreak(next))
    check(overnight.confirm("a", 2000, next, weekly) == next)
    val mondayFirst = overnight.confirm("b", 3000, next, weekly)
    check(weekly.wouldBreak(mondayFirst) && !mondayFirst.broken)
    check(overnight.confirm("c", 4000, mondayFirst, weekly).broken)
    println("Weekday tests passed: 14 dates, bounds, Sunday to Monday, overnight resume, warning and streak")
    val sessions = Sessions()
    val start = Day(100).today(104)
    check(start.streak == 4L && start.opens == 0)
    val first = sessions.confirm("a", 1000, start, rules)
    check(first.opens == 1 && !first.wouldBreak(2))
    val second = sessions.confirm("b", 5000, first, rules)
    check(second.opens == 2 && second.streak == 4L && second.wouldBreak(2))
    check(sessions.confirm("a", 300999, second, rules) == second)
    check(sessions.remaining("a", 301000) == 0L && sessions.remaining("b", 301000) == 4000L)
    val strict = rules.copy(strict = true)
    check(!rules.blocksNewSession(second) && !strict.blocksNewSession(first))
    check(strict.blocksNewSession(second))
    check(sessions.confirm("a", 301000, second, strict) == second)
    check(sessions.remaining("a", 301000) == 0L)
    check(sessions.confirm("c", 301000, second, strict) == second)
    check(sessions.remaining("c", 301000) == 0L)
    check(sessions.confirm("b", 301000, second, strict) == second)
    check(sessions.remaining("b", 301000) == 4000L)
    val afterReset = sessions.confirm("c", 302000, second.today(105), strict)
    check(afterReset == Day(105, opens = 1, streak = 5))
    val lost = sessions.confirm("a", 301000, second, rules)
    check(lost.broken && lost.streak == 0L && lost.opens == 3)
    check(strict.blocksNewSession(lost))
    println("Strict limit tests passed: shared cap, active sessions, expiry, midnight and already over limit")
    check(lost.confirm(9).broken && lost.confirm(9).opens == 4)
    check(lost.today(105) == Day(105))
    check(lost.today(108) == Day(108, streak = 3))
    check(second.today(105) == Day(105, streak = 5))
    check(sessions.confirm("b", 302000, lost.today(105), rules) == Day(105))
    sessions.retain(setOf("a")); check(sessions.remaining("b", 302000) == 0L)
    println("Rules tests passed: shared limit, resume, expiry, streak loss, midnight, skipped days, deselection")
}
