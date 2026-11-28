package com.martin.detox

import kotlin.math.exp

/** A curve value [value] at [day]s since the last use. */
data class Point(val day: Double, val value: Double)

data class Curve(val title: String, val caption: String, val source: String, val points: List<Point>)

/** Something each skipped unit would have put into the body, e.g. 6 mg nicotine per pouch. */
data class Extra(val emoji: String, val perUnit: Double, val label: String)

class Research(
    /** Approximate peak dopamine in the reward centre, % of baseline (rat microdialysis); null where no comparable number exists. */
    val dopaminePct: Int?,
    val dopamineNote: String,
    /** Expected withdrawal intensity, 0..1. */
    val withdrawal: Curve,
    /** How far the brain has readjusted, 0..100 %. */
    val recovery: Curve,
    /** Share of quit attempts still going, 0..1. */
    val survival: Curve,
    /** Only shown when the tracker uses the kind's default unit, since the amounts assume it. */
    val extras: List<Extra> = emptyList(),
)

private fun pts(vararg p: Pair<Number, Number>) = p.map { Point(it.first.toDouble(), it.second.toDouble()) }

private val NicotineSurvival = Curve(
    "Where you stand", "Share of unaided quit attempts still going",
    "Hughes, Keely & Naud 2004 (Addiction): most relapses happen in the first 8 days, and only about 3–5% of people quitting without help are still off at 6–12 months. Curve shape approximated from that review.",
    pts(0 to 1, 1 to 0.75, 3 to 0.55, 8 to 0.4, 30 to 0.25, 90 to 0.12, 180 to 0.06, 365 to 0.04),
)

private fun classicSurvival(note: String) = Curve(
    "Where you stand", "Share of quit attempts still going",
    "Hunt, Barnett & Branch 1971: smokers, drinkers and heroin users after treatment followed almost the same curve: about two thirds relapse within 3 months, then relapse slows sharply.$note",
    pts(0 to 1, 1 to 0.92, 7 to 0.72, 14 to 0.6, 30 to 0.5, 90 to 0.35, 180 to 0.3, 365 to 0.25),
)

private val NicotineWithdrawal = Curve(
    "Withdrawal curve", "Typical intensity of nicotine withdrawal",
    "Hughes 2007 (Nicotine Tob Res): symptoms start within a day, peak in the first week and return to baseline within 2–4 weeks.",
    pts(0 to 0.15, 1 to 0.8, 3 to 1, 7 to 0.75, 14 to 0.45, 28 to 0.15, 42 to 0.05),
)

private val NicotineRecovery = Curve(
    "Nicotine receptors", "Extra receptors grown by nicotine, back to normal",
    "Cosgrove et al. 2009 (Arch Gen Psychiatry), brain scans of quitters: receptor levels stay raised for about a month and match non-smokers by 6–12 weeks.",
    pts(0 to 0, 7 to 10, 28 to 55, 42 to 80, 84 to 100),
)

private const val NicotineDopamine = 225
private const val NicotineNote = "Nicotine roughly doubles dopamine in the reward centre within seconds. Between doses the level dips below normal, which is the craving you feel."

val Kind.research: Research
    get() = when (this) {
        Kind.POUCHES -> Research(NicotineDopamine, NicotineNote, NicotineWithdrawal, NicotineRecovery, NicotineSurvival,
            listOf(Extra("🧪", 6.0, "mg nicotine skipped (6 mg/pouch)")))
        Kind.CIGARETTES -> Research(NicotineDopamine, NicotineNote, NicotineWithdrawal, NicotineRecovery, NicotineSurvival,
            listOf(Extra("🫁", 0.01, "g tar not inhaled"), Extra("🧪", 1.0, "mg nicotine not absorbed")))
        Kind.VAPE -> Research(NicotineDopamine, NicotineNote, NicotineWithdrawal, NicotineRecovery, NicotineSurvival)
        Kind.ALCOHOL -> Research(
            200, "Alcohol raises dopamine and boosts the brain's calming GABA signal. Heavy drinking leaves fewer dopamine receptors, so normal life feels flat for a while.",
            Curve("Withdrawal curve", "Typical intensity of alcohol withdrawal",
                "Acute withdrawal starts 6–24 hours after the last drink, peaks at 24–72 hours and fades within about a week. Milder sleep and mood symptoms can linger for months.",
                pts(0 to 0, 0.25 to 0.4, 1 to 0.9, 2.5 to 1, 5 to 0.4, 7 to 0.2, 30 to 0.12, 180 to 0.04)),
            Curve("Brain recovery", "Brain volume and reward system, rebounding",
                "Bühler & Mann 2011 (Alcohol Clin Exp Res): brain volume recovers fastest in the first weeks of abstinence and keeps improving for months. Dopamine receptors recover more slowly and partly (Volkow et al.).",
                pts(0 to 0, 14 to 40, 30 to 55, 90 to 70, 180 to 80, 365 to 92)),
            classicSurvival(""),
            listOf(Extra("🍺", 20.0, "g alcohol skipped (½ l beer each)"), Extra("🔥", 210.0, "kcal skipped")),
        )
        Kind.SUGAR -> Research(
            150, "Sweet food raises dopamine about as much as other tasty food. Lots of sugar every day dulls the response, so you need more for the same kick.",
            Curve("Withdrawal curve", "Typical intensity of sugar cravings",
                "There are few controlled studies of sugar withdrawal. This curve follows what people commonly report: worst around day 2–4, much weaker after 2–4 weeks.",
                pts(0 to 0.3, 1 to 0.6, 3 to 1, 7 to 0.6, 14 to 0.3, 28 to 0.1)),
            Curve("Taste reset", "Sweetness perception readjusting",
                "Wise et al. 2016 (Am J Clin Nutr): on a low-sugar diet, sweet food tasted more intense, with the effect clear after about 3 months.",
                pts(0 to 0, 14 to 20, 30 to 40, 60 to 70, 90 to 100)),
            classicSurvival(" There is no relapse study for sugar, so this is the classic addiction curve."),
            listOf(Extra("🍬", 20.0, "g sugar skipped (20 g each)"), Extra("🔥", 80.0, "kcal skipped")),
        )
        Kind.CAFFEINE -> Research(
            null, "Caffeine barely raises dopamine in the reward centre. It works by blocking adenosine, the tiredness signal. Your brain grows more adenosine receptors, so without coffee you feel extra tired.",
            Curve("Withdrawal curve", "Typical intensity of caffeine withdrawal",
                "Juliano & Griffiths 2004 (Psychopharmacology): withdrawal starts 12–24 hours after the last dose, peaks at 20–51 hours and lasts 2–9 days.",
                pts(0 to 0, 0.5 to 0.4, 1.5 to 1, 4 to 0.5, 9 to 0.05)),
            Curve("Adenosine receptors", "Tiredness receptors back to normal",
                "Extra adenosine receptors fade as withdrawal ends, within about 1–2 weeks (Juliano & Griffiths 2004).",
                pts(0 to 0, 3 to 40, 7 to 80, 12 to 100)),
            classicSurvival(" There is no relapse study for caffeine, so this is the classic addiction curve."),
            listOf(Extra("☕", 90.0, "mg caffeine skipped (90 mg/cup)")),
        )
        Kind.CANNABIS -> Research(
            null, "THC raises dopamine only modestly in human scans. The bigger change is in cannabinoid receptors, which heavy use turns down.",
            Curve("Withdrawal curve", "Typical intensity of cannabis withdrawal",
                "Budney et al. 2003: symptoms begin in 1–2 days, peak between day 2 and 6 and mostly resolve within 2 weeks.",
                pts(0 to 0.1, 1 to 0.5, 3 to 1, 6 to 0.85, 14 to 0.3, 28 to 0.1)),
            Curve("Cannabinoid receptors", "CB1 receptors back to normal",
                "Hirvonen et al. 2012 and D'Souza et al. 2016: receptors start recovering within 2 days and are back to normal after about 4 weeks.",
                pts(0 to 0, 2 to 40, 14 to 75, 28 to 100)),
            classicSurvival(""),
        )
        Kind.SOCIAL -> Research(
            null, "Feeds reward you unpredictably, like a slot machine: many small dopamine bumps instead of one big hit. That is why the urge to check is so sticky.",
            Curve("Withdrawal curve", "Typical urge to check",
                "No lab curve exists for this. It follows the common pattern of habit withdrawal: strongest in the first days, fading over weeks.",
                pts(0 to 0.4, 1 to 0.7, 3 to 1, 7 to 0.7, 21 to 0.35, 66 to 0.1)),
            HabitCurve,
            classicSurvival(" There is no relapse study for social media, so this is the classic addiction curve."),
        )
        Kind.OTHER -> Research(
            null, "Most habits run on the same loop: cue, craving, reward. Each time you skip the reward, the loop gets weaker.",
            Curve("Withdrawal curve", "Typical urge over time",
                "A general pattern for breaking habits: strongest in the first days, fading over weeks.",
                pts(0 to 0.4, 1 to 0.7, 3 to 1, 7 to 0.7, 21 to 0.35, 66 to 0.1)),
            HabitCurve,
            classicSurvival(""),
        )
    }

private val HabitCurve = Curve(
    "New habit", "Life without it becoming automatic",
    "Lally et al. 2010 (Eur J Soc Psychol): new habits took a median of 66 days to become automatic (range 18–254 days).",
    pts(0 to 0, 7 to 20, 21 to 45, 42 to 70, 66 to 95, 120 to 100),
)

/** Approximate peak dopamine, % of baseline, from rat microdialysis (Di Chiara & Imperato 1988 and follow-ups). Popular rounded figures. */
val DopamineScale = listOf("Tasty food" to 150, "Sex" to 200, "Nicotine" to 225, "Cocaine" to 350, "Amphetamine" to 1000)

/** Linear interpolation between points sorted by day, held flat before the first and after the last point. */
fun List<Point>.valueAt(day: Double): Double {
    if (day <= first().day) return first().value
    if (day >= last().day) return last().value
    val i = indexOfFirst { it.day > day }
    val a = this[i - 1]
    val b = this[i]
    return a.value + (b.value - a.value) * (day - a.day) / (b.day - a.day)
}

fun Curve.at(day: Double) = points.valueAt(day)

/** Share of quit attempts that ended before reaching [day]: "you've lasted longer than X%". */
fun outlastedPercent(r: Research, day: Double) = (1 - r.survival.at(day)) * 100

/** Of attempts still going at [day], the share that slip within the next week. */
fun weekRiskPercent(r: Research, day: Double) = (1 - r.survival.at(day + 7) / r.survival.at(day)) * 100

/**
 * Illustrative dopamine level over one day, % of baseline, every 5 minutes so no spike is missed.
 * Using: [perDay] doses spread over waking hours (7:00–23:00), each spiking to [peakPct] and decaying, with the level
 * sagging below baseline in between (tolerance). Clean: baseline with small bumps at meals. Not measured data.
 */
fun rollercoaster(perDay: Double, peakPct: Int): Pair<List<Point>, List<Point>> {
    val doses = perDay.toInt().coerceIn(1, 40)
    val times = List(doses) { 7.0 + 16.0 * (it + 0.5) / doses }
    val meals = listOf(8.0, 12.5, 19.0)
    fun bump(t: Double, at: Double, height: Double, decayH: Double) = if (t < at) 0.0 else height * exp(-(t - at) / decayH)
    val using = mutableListOf<Point>()
    val clean = mutableListOf<Point>()
    for (q in 0..288) {
        val t = q / 12.0
        using += Point(t, 80 + times.sumOf { bump(t, it, (peakPct - 80).toDouble(), 0.6) }.coerceAtMost((peakPct - 80).toDouble()))
        clean += Point(t, 100 + meals.sumOf { bump(t, it, 25.0, 0.8) })
    }
    return using to clean
}
