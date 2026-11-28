package com.martin.detox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class LogicTest {
    private val utc = ZoneOffset.UTC
    private fun at(date: String, hour: Int = 0) = LocalDate.parse(date).atTime(hour, 0).toInstant(utc).toEpochMilli()
    private val habit = Habit(1, Kind.POUCHES, "Pouches", at("2026-11-02"), perDay = 10.0, unit = "pouches", costPerDay = 75.0, reason = "")

    @Test fun relapseRestartsStreakButKeepsSavings() {
        val now = at("2026-11-22")
        val s = stats(habit, listOf(Relapse(1, 1, at("2026-11-12"), "")), emptyList(), now)
        assertEquals(10 * DAY, s.currentMs)
        assertEquals(10 * DAY, s.bestMs)
        assertEquals(20 * DAY, s.cleanMs)
        assertEquals(1500.0, s.moneySaved, 1e-9)
        assertEquals(200.0, s.unitsAvoided, 1e-9)
        assertEquals(1, s.relapses)
    }

    @Test fun relapseBeforeQuitDateIsIgnored() {
        val s = stats(habit, listOf(Relapse(1, 1, at("2026-10-01"), "")), emptyList(), at("2026-11-03"))
        assertEquals(0, s.relapses)
        assertEquals(DAY, s.currentMs)
    }

    @Test fun nextMilestoneProgressBetweenSteps() {
        // Pouch milestones at 8 h and 1 day: 16 h is halfway.
        val (m, p) = nextMilestone(Kind.POUCHES, 16 * HOUR)!!
        assertEquals("First full day", m.title)
        assertEquals(0.5f, p, 1e-6f)
        assertEquals(null, nextMilestone(Kind.POUCHES, 400 * DAY))
    }

    @Test fun achievementsUnlockByBestStreakAndMoney() {
        val now = at("2026-11-22")
        val s = stats(habit, listOf(Relapse(1, 1, at("2026-11-12"), "")), emptyList(), now)
        val a = achievements(habit, s, emptyList(), now, utc).associateBy { it.id }
        assertTrue(a.getValue("time${7 * DAY}").unlocked)
        assertFalse(a.getValue("time${14 * DAY}").unlocked)
        assertTrue(a.getValue("money1000").unlocked)
        assertFalse(a.getValue("money2500").unlocked)
        assertEquals(a.size, a.values.map { it.id }.toSet().size)
        assertTrue("lots of achievements: ${a.size}", a.size >= 60)
    }

    @Test fun weekendNeedsWholeSaturdayAndSunday() {
        // 2026-11-07 is a Saturday.
        val fri = Attempt(at("2026-11-06", 20), null)
        assertFalse(coversWeekend(listOf(fri), at("2026-11-08", 23), utc))
        assertTrue(coversWeekend(listOf(fri), at("2026-11-09"), utc))
        assertFalse(coversWeekend(listOf(Attempt(at("2026-11-07", 1), null)), at("2026-11-09", 12), utc))
        assertTrue(coversWeekend(listOf(Attempt(at("2026-11-07"), null)), at("2026-11-09"), utc))
    }

    @Test fun countsPerDayAndHour() {
        val today = LocalDate.parse("2026-11-22")
        val times = listOf(at("2026-11-22", 9), at("2026-11-22", 21), at("2026-11-20", 9), at("2026-10-01"))
        assertEquals(listOf(1, 0, 2), perDay(times, today, 3, utc))
        assertEquals(2, perHour(times, utc)[9])
    }

    @Test fun formatting() {
        assertEquals("42m", formatDuration(42 * MINUTE))
        assertEquals("5h 12m", formatDuration(5 * HOUR + 12 * MINUTE))
        assertEquals("3d 4h", formatDuration(3 * DAY + 4 * HOUR))
        assertEquals("2mo 5d", formatDuration(65 * DAY))
        assertEquals("1y 1mo", formatDuration(400 * DAY))
        assertEquals("12 500 Kč", formatCzk(12_499.6))
        assertEquals("3.4", formatCount(3.4))
        assertEquals("1 234", formatCount(1234.7))
    }

    @Test fun curveInterpolatesAndHoldsEnds() {
        val c = Curve("t", "c", "s", listOf(Point(0.0, 0.0), Point(10.0, 100.0)))
        assertEquals(50.0, c.at(5.0), 1e-9)
        assertEquals(0.0, c.at(-1.0), 1e-9)
        assertEquals(100.0, c.at(99.0), 1e-9)
    }

    @Test fun whereYouStand() {
        val r = Kind.POUCHES.research
        // Survival 0.25 at 30 days and 0.12 at 90: a month in, you beat 75% of attempts.
        assertEquals(75.0, outlastedPercent(r, 30.0), 1e-9)
        assertTrue(weekRiskPercent(r, 1.0) > weekRiskPercent(r, 60.0))
    }

    @Test fun everyKindHasConsistentResearchAndBrainBadges() {
        Kind.entries.forEach { k ->
            val r = k.research
            listOf(r.withdrawal, r.recovery, r.survival).forEach { c ->
                assertEquals("$k ${c.title} sorted", c.points.sortedBy { it.day }, c.points)
            }
            val h = habit.copy(kind = k)
            val ids = achievements(h, stats(h, emptyList(), emptyList(), at("2027-11-02")), emptyList(), at("2027-11-02"), utc).map { it.id }
            assertTrue("$k brain badges", "rank50" in ids && "brain100" in ids)
        }
        assertTrue("rank95" in achievements(habit, stats(habit, emptyList(), emptyList(), at("2026-11-03")), emptyList(), at("2026-11-03"), utc).map { it.id })
    }

    @Test fun rollercoasterSpikesAndSags() {
        val (using, clean) = rollercoaster(10.0, 225)
        assertEquals(289, using.size)
        assertTrue(using.maxOf { it.value } <= 225.0 && using.maxOf { it.value } > 200)
        assertTrue(using.minOf { it.value } < 100 && clean.minOf { it.value } >= 100)
    }
}
