package com.martin.detox

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor
import kotlin.math.roundToLong

const val MINUTE = 60_000L
const val HOUR = 60 * MINUTE
const val DAY = 24 * HOUR

/** One clean run: from quitting (or a relapse) until the next relapse, or until now when [end] is null. */
data class Attempt(val start: Long, val end: Long?) {
    fun millis(now: Long) = ((end ?: now) - start).coerceAtLeast(0)
}

fun attempts(habit: Habit, relapses: List<Relapse>): List<Attempt> {
    var start = habit.startedAt
    val out = mutableListOf<Attempt>()
    for (t in relapses.map { it.at }.filter { it > habit.startedAt }.sorted()) {
        out += Attempt(start, t)
        start = t
    }
    return out + Attempt(start, null)
}

data class Stats(
    val currentMs: Long,
    val bestMs: Long,
    val cleanMs: Long,
    val moneySaved: Double,
    val unitsAvoided: Double,
    val relapses: Int,
    val resisted: Int,
    val attempts: List<Attempt>,
) {
    val streakStart get() = attempts.last().start
}

/** Money and units count all clean time, so a relapse resets the streak but not what was already saved. */
fun stats(habit: Habit, relapses: List<Relapse>, cravings: List<Craving>, now: Long): Stats {
    val list = attempts(habit, relapses)
    val clean = list.sumOf { it.millis(now) }
    val days = clean.toDouble() / DAY
    return Stats(
        currentMs = list.last().millis(now),
        bestMs = list.maxOf { it.millis(now) },
        cleanMs = clean,
        moneySaved = days * habit.costPerDay,
        unitsAvoided = days * habit.perDay,
        relapses = list.size - 1,
        resisted = cravings.count { it.resisted },
        attempts = list,
    )
}

/** The first milestone not reached yet, with progress from the previous one (0..1), or null when all are done. */
fun nextMilestone(kind: Kind, currentMs: Long): Pair<Milestone, Float>? {
    val minutes = currentMs / MINUTE
    val next = kind.milestones.firstOrNull { it.minutes > minutes } ?: return null
    val prev = kind.milestones.lastOrNull { it.minutes <= minutes }?.minutes ?: 0
    return next to ((minutes - prev).toFloat() / (next.minutes - prev)).coerceIn(0f, 1f)
}

enum class Tier { BRONZE, SILVER, GOLD, DIAMOND }

data class Achievement(
    val id: String,
    val group: String,
    val emoji: String,
    val title: String,
    val detail: String,
    val current: Double,
    val target: Double,
    val tier: Tier,
) {
    val unlocked get() = current >= target
    val progress get() = (current / target).coerceIn(0.0, 1.0).toFloat()
}

private fun tier(i: Int, n: Int) = Tier.entries[(i * 4 / n).coerceAtMost(3)]

private val TimeGoals = listOf(
    1 * HOUR to ("🌱" to "First hour"), 6 * HOUR to ("🕕" to "Six hours"), 12 * HOUR to ("🌗" to "Half a day"),
    1 * DAY to ("☀️" to "One day"), 2 * DAY to ("✌️" to "Two days"), 3 * DAY to ("🧗" to "Over the peak"),
    4 * DAY to ("🍀" to "Four days"), 5 * DAY to ("🖐️" to "Five days"), 7 * DAY to ("📅" to "One week"),
    10 * DAY to ("🔟" to "Ten days"), 14 * DAY to ("🌓" to "Two weeks"), 21 * DAY to ("🧱" to "Three weeks"),
    30 * DAY to ("🌕" to "One month"), 45 * DAY to ("🚀" to "45 days"), 60 * DAY to ("🎖️" to "Two months"),
    90 * DAY to ("🏅" to "Quarter year"), 120 * DAY to ("🌳" to "Four months"), 150 * DAY to ("🦅" to "Five months"),
    182 * DAY to ("🌍" to "Half a year"), 270 * DAY to ("🏔️" to "Nine months"), 365 * DAY to ("🏆" to "One year"),
    548 * DAY to ("💫" to "18 months"), 730 * DAY to ("👑" to "Two years"), 1095 * DAY to ("🌟" to "Three years"),
    1826 * DAY to ("💎" to "Five years"), 3652 * DAY to ("🐉" to "Ten years"),
)

private val MoneyGoals = listOf(
    100.0 to ("🪙" to "Coffee money"), 250.0 to ("🍔" to "Burger on me"), 500.0 to ("🍕" to "Pizza night"),
    1_000.0 to ("💵" to "First thousand"), 2_500.0 to ("👟" to "New sneakers"), 5_000.0 to ("🎧" to "Headphones"),
    10_000.0 to ("💰" to "Ten grand"), 20_000.0 to ("📱" to "New phone"), 50_000.0 to ("✈️" to "Dream holiday"),
    100_000.0 to ("🏦" to "Six figures"), 250_000.0 to ("🚗" to "A car"), 500_000.0 to ("🏝️" to "Half a million"),
)

private val UnitGoals = listOf(10.0, 25.0, 50.0, 100.0, 250.0, 500.0, 1_000.0, 2_500.0, 5_000.0, 10_000.0)
private val UnitEmoji = listOf("🧹", "🗑️", "🛡️", "💯", "🧯", "🏗️", "🗻", "🌋", "🌌", "♾️")
private val ResistGoals = listOf(1.0, 5.0, 10.0, 25.0, 50.0, 100.0, 250.0)
private val ResistEmoji = listOf("💪", "🥊", "🧘", "🦁", "⚔️", "🛡️", "🗿")

fun achievements(habit: Habit, s: Stats, cravings: List<Craving>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Achievement> {
    val out = mutableListOf<Achievement>()
    val best = s.bestMs.toDouble()
    TimeGoals.forEachIndexed { i, (ms, v) ->
        out += Achievement("time$ms", "Streak", v.first, v.second, "Stay clean for ${formatDuration(ms)} in one go.", best, ms.toDouble(), tier(i, TimeGoals.size))
    }
    if (habit.costPerDay > 0) MoneyGoals.forEachIndexed { i, (kc, v) ->
        out += Achievement("money${kc.toLong()}", "Money", v.first, v.second, "Save ${formatCzk(kc)}.", s.moneySaved, kc, tier(i, MoneyGoals.size))
    }
    if (habit.perDay > 0) UnitGoals.forEachIndexed { i, n ->
        out += Achievement("units${n.toLong()}", "Avoided", UnitEmoji[i], "${formatCount(n)} ${habit.unit}", "Skip ${formatCount(n)} ${habit.unit} you would have used.", s.unitsAvoided, n, tier(i, UnitGoals.size))
    }
    ResistGoals.forEachIndexed { i, n ->
        val title = if (n == 1.0) "First craving beaten" else "${n.toInt()} cravings beaten"
        out += Achievement("resist${n.toInt()}", "Willpower", ResistEmoji[i], title, "Ride out cravings with Craving SOS.", s.resisted.toDouble(), n, tier(i, ResistGoals.size))
    }
    habit.kind.milestones.forEachIndexed { i, m ->
        out += Achievement("body${m.minutes}", "Body", "❤️", m.title, m.body, s.currentMs.toDouble() / MINUTE, m.minutes.toDouble(), tier(i, habit.kind.milestones.size))
    }
    val r = habit.kind.research
    val bestDays = best / DAY
    // Curves that level off above 5% (the classic relapse curve) simply have fewer rank badges.
    listOf(50, 75, 90, 95).filter { outlastedPercent(r, r.survival.points.last().day) >= it }.forEachIndexed { i, pct ->
        val needDay = dayReaching(r) { outlastedPercent(r, it) >= pct }
        out += Achievement("rank$pct", "Brain", listOf("📊", "🥉", "🥈", "🥇")[i], "Top ${100 - pct}%",
            "Last longer than $pct% of quit attempts in the research: about ${formatDuration((needDay * DAY).toLong())} in one go.", bestDays, needDay, tier(i, 4))
    }
    val peak = r.withdrawal.points.maxBy { it.value }.day
    out += Achievement("peak", "Brain", "⛰️", "Past the peak", "Get past the day withdrawal usually peaks (day ${formatCount(peak)}).", s.currentMs.toDouble() / DAY, peak + 1, Tier.SILVER)
    val full = r.recovery.points.first { it.value >= 100 || it == r.recovery.points.last() }.day
    val half = dayReaching(r) { r.recovery.at(it) >= 50 }
    out += Achievement("brain50", "Brain", "🧠", "${r.recovery.title}: halfway", "${r.recovery.caption}: 50%.", s.currentMs.toDouble() / DAY, half, Tier.SILVER)
    out += Achievement("brain100", "Brain", "✨", "${r.recovery.title}: reset", "${r.recovery.caption}: as far as research tracks it.", s.currentMs.toDouble() / DAY, full, Tier.DIAMOND)

    fun special(id: String, emoji: String, title: String, detail: String, done: Boolean, t: Tier) =
        Achievement(id, "Special", emoji, title, detail, if (done) 1.0 else 0.0, 1.0, t)
    val hourOf = { c: Craving -> Instant.ofEpochMilli(c.at).atZone(zone).hour }
    out += special("start", "🚪", "Day zero", "Start a tracker.", true, Tier.BRONZE)
    out += special("why", "📝", "Know your why", "Write down why you're quitting.", habit.reason.isNotBlank(), Tier.BRONZE)
    out += special("night", "🦉", "Night owl", "Beat a craving between midnight and 5 am.", cravings.any { it.resisted && hourOf(it) < 5 }, Tier.SILVER)
    out += special("max", "🌪️", "Eye of the storm", "Beat a craving of intensity 5.", cravings.any { it.resisted && it.intensity == 5 }, Tier.GOLD)
    out += special("weekend", "🎉", "Weekend warrior", "Get through a whole Saturday and Sunday clean.", coversWeekend(s.attempts, now, zone), Tier.SILVER)
    out += special("comeback", "🔁", "Comeback", "Relapse, get back up, and stay clean a week.", s.relapses > 0 && s.currentMs >= 7 * DAY, Tier.GOLD)
    out += special("record", "📈", "New record", "Beat your previous best streak.", s.attempts.size > 1 && s.currentMs > s.attempts.dropLast(1).maxOf { it.millis(now) }, Tier.GOLD)
    out += special("journal", "🔍", "Know your triggers", "Log 10 cravings with what triggered them.", cravings.count { it.trigger != null } >= 10, Tier.SILVER)
    return out
}

/** First whole day (up to ten years) where [reached] holds; curves are monotonic so a scan is enough. */
private fun dayReaching(r: Research, reached: (Double) -> Boolean): Double =
    (0..3650).firstOrNull { reached(it.toDouble()) }?.toDouble() ?: error("No day reaches the goal on ${r.survival.title}")

/** True when some attempt spans a full Saturday 00:00 to Monday 00:00. */
fun coversWeekend(attempts: List<Attempt>, now: Long, zone: ZoneId): Boolean = attempts.any { a ->
    val end = a.end ?: now
    val startDate = Instant.ofEpochMilli(a.start).atZone(zone).toLocalDate()
    var day = if (startDate.atStartOfDay(zone).toInstant().toEpochMilli() == a.start) startDate else startDate.plusDays(1)
    while (day.dayOfWeek != DayOfWeek.SATURDAY) day = day.plusDays(1)
    day.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli() <= end
}

/** Count per local day for the last [days] days, oldest first. */
fun perDay(times: List<Long>, today: LocalDate, days: Int, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
    val counts = IntArray(days)
    for (t in times) {
        val back = today.toEpochDay() - Instant.ofEpochMilli(t).atZone(zone).toLocalDate().toEpochDay()
        if (back in 0 until days) counts[(days - 1 - back).toInt()]++
    }
    return counts.toList()
}

fun perHour(times: List<Long>, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
    val counts = IntArray(24)
    for (t in times) counts[Instant.ofEpochMilli(t).atZone(zone).hour]++
    return counts.toList()
}

/** "3d 4h", "5h 12m", "42m"; years and months for long spans. */
fun formatDuration(ms: Long): String {
    val m = ms / MINUTE
    val d = m / (24 * 60)
    return when {
        d >= 365 -> "${d / 365}y" + (d % 365 / 30).let { if (it > 0) " ${it}mo" else "" }
        d >= 60 -> "${d / 30}mo" + (d % 30).let { if (it > 0) " ${it}d" else "" }
        d > 0 -> "${d}d" + (m / 60 % 24).let { if (it > 0) " ${it}h" else "" }
        m >= 60 -> "${m / 60}h" + (m % 60).let { if (it > 0) " ${it}m" else "" }
        else -> "${m}m"
    }
}

fun groupThousands(n: Long): String {
    val s = kotlin.math.abs(n).toString().reversed().chunked(3).joinToString(" ").reversed()
    return if (n < 0) "-$s" else s
}

fun formatCzk(v: Double) = groupThousands(v.roundToLong()) + " Kč"

/** Whole numbers below 100 keep one decimal so early progress is visible ("3.4 pouches"). */
fun formatCount(v: Double): String =
    if (v < 100 && v != floor(v)) String.format(java.util.Locale.US, "%.1f", v) else groupThousands(floor(v).toLong())
