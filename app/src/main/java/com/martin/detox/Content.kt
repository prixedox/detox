package com.martin.detox

/** One step of the body's recovery, [minutes] after the last use. */
data class Milestone(val minutes: Long, val title: String, val body: String)

private const val H = 60L
private const val D = 24 * H
private const val W = 7 * D
private const val M = 30 * D
private const val Y = 365 * D

/**
 * What the tracker is about. Colors are ARGB so this file stays free of Compose.
 * [lifeMinutesPerUnit] is only set where a solid study gives a number (cigarettes: Shaw et al., BMJ 2000).
 */
enum class Kind(
    val label: String,
    val emoji: String,
    val unit: String,
    val perDayHint: Double,
    val colors: Pair<Long, Long>,
    val milestones: List<Milestone>,
    val lifeMinutesPerUnit: Double? = null,
) {
    POUCHES("Nicotine pouches", "🫙", "pouches", 10.0, 0xFF14B8A6 to 0xFF0EA5E9, listOf(
        Milestone(20, "Heart calms down", "Nicotine narrows blood vessels. Twenty minutes after the last pouch, heart rate and blood pressure start to fall back."),
        Milestone(8 * H, "Nicotine halved", "Nicotine has a half-life of about two hours. After eight hours most of it is gone from your blood."),
        Milestone(1 * D, "First full day", "Blood nicotine is close to zero. Irritability and restlessness are normal now: that is the brain asking for its dose."),
        Milestone(3 * D, "Nicotine-free body", "Nicotine and most of its by-products are out of your body. Withdrawal usually peaks around day 3 and gets easier from here."),
        Milestone(1 * W, "Gums start healing", "The spot where the pouch sat stops being irritated every day. Redness and soreness begin to fade."),
        Milestone(2 * W, "Better sleep", "Nicotine disturbs deep sleep. Two weeks in, most people fall asleep faster and wake up less."),
        Milestone(4 * W, "Mouth recovered", "Gum and mucosa changes caused by pouches usually heal within a few weeks of stopping. Withdrawal is mostly over."),
        Milestone(6 * W, "Brain rebalancing", "Nicotine makes the brain grow extra nicotine receptors. Brain scans show them returning towards normal levels after 6 to 12 weeks."),
        Milestone(3 * M, "Receptors back to normal", "Receptor levels look like a non-user's. Cravings are rare and short, and mood is often better than while using."),
        Milestone(6 * M, "Steady energy", "No more dips between pouches. Energy and focus no longer depend on the next dose."),
        Milestone(1 * Y, "One year free", "Lower resting heart rate and blood pressure than while using, and a whole year of money kept."),
    )),
    CIGARETTES("Cigarettes", "🚬", "cigarettes", 15.0, 0xFFF97316 to 0xFFEF4444, listOf(
        Milestone(20, "Pulse drops", "Twenty minutes after the last cigarette, heart rate and blood pressure drop."),
        Milestone(8 * H, "Oxygen rises", "Nicotine and carbon monoxide in the blood are more than halved. Oxygen levels return to normal."),
        Milestone(12 * H, "Carbon monoxide normal", "The carbon monoxide from smoke has left your blood, so it carries oxygen properly again."),
        Milestone(2 * D, "Taste and smell return", "Damaged nerve endings start to regrow. Food tastes and smells better."),
        Milestone(3 * D, "Breathing easier", "Nicotine is out of your body. Airways relax and breathing gets easier; withdrawal usually peaks now."),
        Milestone(2 * W, "Circulation improves", "Between 2 and 12 weeks circulation improves, so walking and exercise get easier."),
        Milestone(4 * W, "Five times more likely", "The NHS says people who stay smoke-free for 28 days are five times more likely to quit for good."),
        Milestone(3 * M, "Lungs up to 10% better", "Within 3 to 9 months lung function can improve by up to 10%."),
        Milestone(9 * M, "Less coughing", "Cilia in the lungs regrow and clear mucus again. Coughing, wheezing and shortness of breath decrease."),
        Milestone(1 * Y, "Heart risk halved", "The extra risk of a heart attack is about half that of a smoker."),
        Milestone(5 * Y, "Stroke risk falls", "Stroke risk can fall to that of a non-smoker. Risk of mouth, throat and bladder cancer is halved."),
        Milestone(10 * Y, "Lung cancer risk halved", "The risk of dying from lung cancer is about half that of someone who still smokes."),
        Milestone(15 * Y, "Like a non-smoker", "The risk of heart disease is close to that of someone who never smoked."),
    ), lifeMinutesPerUnit = 11.0),
    VAPE("Vape", "💨", "puff sessions", 20.0, 0xFF8B5CF6 to 0xFFEC4899, listOf(
        Milestone(20, "Heart calms down", "Heart rate and blood pressure, raised by nicotine, start to come down."),
        Milestone(8 * H, "Nicotine halved", "Most of the nicotine has already left your blood."),
        Milestone(1 * D, "First full day", "Nicotine is almost gone. The urge to reach for the vape is strongest in these first days."),
        Milestone(3 * D, "Nicotine-free body", "Nicotine and its by-products are out. Withdrawal usually peaks around now."),
        Milestone(1 * W, "Throat recovers", "No more hot aerosol: throat and mouth irritation ease and the vaper's cough settles."),
        Milestone(2 * W, "Circulation and sleep", "Circulation improves and sleep gets deeper without nicotine at night."),
        Milestone(4 * W, "Withdrawal over", "For most people the physical withdrawal is over. Cravings are rarer and shorter."),
        Milestone(6 * W, "Brain rebalancing", "Extra nicotine receptors in the brain start returning to normal (6 to 12 weeks)."),
        Milestone(3 * M, "Calmer mind", "Studies find people who quit nicotine report less anxiety and stress than while using."),
        Milestone(6 * M, "Airways settled", "Airway irritation and inflammation from aerosol have had time to settle. Stamina is up."),
        Milestone(1 * Y, "One year free", "A full year without nicotine dependence, and a lot of money kept."),
    )),
    ALCOHOL("Alcohol", "🍺", "drinks", 3.0, 0xFFE11D48 to 0xFF9333EA, listOf(
        Milestone(12 * H, "Alcohol cleared", "For most people the body has cleared the alcohol. Blood sugar starts to even out."),
        Milestone(1 * D, "First full day", "Heavier drinkers may feel shaky, anxious or sweaty now. These are withdrawal signs; see the note below."),
        Milestone(3 * D, "Withdrawal fading", "Withdrawal symptoms usually peak within 72 hours and then fade."),
        Milestone(1 * W, "Better sleep", "Alcohol blocks REM sleep. A week off, sleep is deeper and you wake up more rested."),
        Milestone(2 * W, "Stomach calms", "The stomach lining recovers, so reflux and heartburn ease. You've skipped a lot of empty calories."),
        Milestone(4 * W, "Liver and blood pressure", "In a study of a month off alcohol, liver fat, insulin resistance (about 25% lower) and blood pressure all improved. Skin looks more hydrated."),
        Milestone(3 * M, "New blood", "Red blood cells live about 120 days. You now run mostly on cells made without alcohol: more energy, better focus."),
        Milestone(6 * M, "Liver recovered", "Fatty liver from drinking can largely reverse within months of stopping."),
        Milestone(1 * Y, "One year sober", "Lower risk of liver disease, high blood pressure and several cancers, and steadier mood."),
    )),
    SUGAR("Sugar", "🍬", "sweets", 3.0, 0xFFF472B6 to 0xFFFB923C, listOf(
        Milestone(1 * D, "Smoother blood sugar", "Fewer spikes and crashes; energy swings get smaller."),
        Milestone(3 * D, "Peak cravings", "Cravings and irritability are often strongest around day 3. Push through: it's downhill from here."),
        Milestone(1 * W, "Stable energy", "Energy stays steadier through the day, without the after-lunch crash."),
        Milestone(2 * W, "Taste resets", "Taste buds adapt within weeks: fruit tastes sweeter and very sweet food starts to feel too much."),
        Milestone(4 * W, "Cravings shrink", "Cravings are much weaker. Many people notice less bloating and clearer skin."),
        Milestone(3 * M, "New taste normal", "Studies on low-sugar diets show sweetness preference shifts after about 3 months. Triglycerides and liver fat can improve."),
        Milestone(6 * M, "Healthier teeth", "Half a year with far less sugar for mouth bacteria to feed on: fewer cavities."),
        Milestone(1 * Y, "One year", "Lower risk factors for type 2 diabetes and heart disease, and a year of better habits."),
    )),
    CAFFEINE("Caffeine", "☕", "coffees", 3.0, 0xFFD97706 to 0xFF78350F, listOf(
        Milestone(12 * H, "Caffeine mostly gone", "Caffeine's half-life is about 5 hours. Withdrawal (headache, tiredness) often starts 12 to 24 hours after the last cup."),
        Milestone(2 * D, "Withdrawal peak", "Symptoms usually peak between 20 and 51 hours. Water, a walk and sleep help."),
        Milestone(1 * W, "Headaches gone", "Withdrawal lasts 2 to 9 days for most people. The worst is behind you."),
        Milestone(10 * D, "Natural energy", "Adenosine receptors have readjusted, so you feel awake without a dose."),
        Milestone(2 * W, "Deeper sleep", "Falling asleep is easier and deep sleep is longer."),
        Milestone(4 * W, "Calmer", "Fewer jitters and less anxiety; resting heart rate and blood pressure can be slightly lower. Less tooth staining."),
        Milestone(3 * M, "New baseline", "Your energy no longer depends on a cup. Caffeine works strongly again if you ever need it."),
    )),
    CANNABIS("Cannabis", "🌿", "joints", 2.0, 0xFF22C55E to 0xFF15803D, listOf(
        Milestone(1 * D, "First day", "Irritability, restlessness and trouble sleeping can start. These are normal withdrawal signs."),
        Milestone(3 * D, "Withdrawal peak", "Withdrawal usually peaks between day 2 and day 6."),
        Milestone(1 * W, "Vivid dreams", "REM sleep comes back strongly, so dreams get vivid. It's a sign of recovery."),
        Milestone(2 * W, "Sleep settles", "Most withdrawal symptoms have faded and sleep is normalising."),
        Milestone(4 * W, "Brain receptors restored", "Brain scans show cannabinoid receptors return to normal levels after about 4 weeks. Memory and focus sharpen."),
        Milestone(3 * M, "Clear head", "Motivation and short-term memory keep improving. If you smoked it, coughing has eased."),
        Milestone(1 * Y, "One year", "A year of clearer thinking and kept money."),
    )),
    SOCIAL("Social media", "📱", "hours", 2.0, 0xFF3B82F6 to 0xFF6366F1, listOf(
        Milestone(1 * D, "Awareness", "You notice how often your hand reaches for the phone. That is the habit loop, now visible."),
        Milestone(3 * D, "Hardest days", "The urge to check is strongest in the first days."),
        Milestone(1 * W, "Time back", "Hours a day come back. Evenings without scrolling usually mean better sleep."),
        Milestone(3 * W, "Better mood", "In a study, cutting social media to 30 minutes a day for 3 weeks reduced loneliness and depression."),
        Milestone(66 * D, "Habit rewired", "A study found new habits take 66 days on average to become automatic."),
        Milestone(3 * M, "New normal", "Attention span and focus have had time to recover."),
    )),
    OTHER("Other", "✨", "times", 1.0, 0xFF64748B to 0xFF0EA5E9, listOf(
        Milestone(1 * D, "First day", "The first day is done. Every hour now makes the next one easier."),
        Milestone(3 * D, "Hardest part", "The first 3 days are usually the hardest."),
        Milestone(1 * W, "One week", "A full week. The habit is losing its grip."),
        Milestone(3 * W, "Three weeks", "Routines are forming around the new you."),
        Milestone(30 * D, "One month", "A month without it. Cravings are rarer and weaker."),
        Milestone(66 * D, "Habit rewired", "A study found new habits take 66 days on average to become automatic."),
        Milestone(3 * M, "Three months", "This is who you are now."),
        Milestone(1 * Y, "One year", "A full year. Huge."),
    )),
}

/** Shown for every kind; alcohol gets the extra safety note because its withdrawal can be dangerous. */
fun disclaimer(kind: Kind) = "General information from public health sources, not medical advice. Everyone's body is different." +
    if (kind == Kind.ALCOHOL) " If you drank heavily every day, talk to a doctor before stopping: alcohol withdrawal can be dangerous." else ""

val Triggers = listOf("Stress", "Boredom", "Friends", "After food", "Alcohol", "Coffee", "Work", "Tired", "Morning", "Evening")

val Tips = listOf(
    "A craving peaks and fades within minutes. You only have to outlast this one.",
    "Drink a glass of cold water, slowly.",
    "Go for a 5-minute walk. Movement cuts cravings.",
    "Text someone. Don't sit alone with it.",
    "Chew gum or eat something crunchy.",
    "Do 10 push-ups. Right now.",
    "Brush your teeth.",
    "Say it out loud: \"This is a craving. It will pass.\"",
    "Change rooms. Cravings stick to places.",
    "Think about tomorrow morning: proud, or regretful?",
)
