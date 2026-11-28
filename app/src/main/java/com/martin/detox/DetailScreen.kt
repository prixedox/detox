@file:OptIn(ExperimentalMaterial3Api::class)

package com.martin.detox

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class Tab(val label: String) { BODY("Body"), BRAIN("Brain"), BADGES("Badges"), CHARTS("Charts"), LOG("Log") }

private val GroupOrder = listOf("Streak", "Body", "Brain", "Money", "Avoided", "Willpower", "Special")
private val dateTime = DateTimeFormatter.ofPattern("d. M. yyyy HH:mm")
private val DayMonth = DateTimeFormatter.ofPattern("d. M.")

private fun afterDays(days: Double) = if (days < 1.0 / 24 / 60) "At the start" else "After " + formatDuration((days * DAY).toLong())

@Composable
private fun TouchHint() {
    Text("Tip: touch or drag across a chart to read exact values.", color = Muted, style = MaterialTheme.typography.bodySmall)
}

@Composable
fun DetailScreen(dao: DetoxDao, id: Long, go: (Screen) -> Unit, back: () -> Unit) {
    val habit by remember(id) { dao.habit(id) }.collectAsState(initial = null)
    val relapses by remember(id) { dao.relapses(id) }.collectAsState(initial = emptyList())
    val cravings by remember(id) { dao.cravings(id) }.collectAsState(initial = emptyList())
    val now = rememberNow()
    val h = habit ?: return
    val st = stats(h, relapses, cravings, now)
    val ach = achievements(h, st, cravings, now)
    var tab by remember { mutableStateOf(Tab.BODY) }
    var confirmDelete by remember { mutableStateOf(false) }
    var relapseDialog by remember { mutableStateOf(false) }
    var badge by remember { mutableStateOf<Achievement?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = { Text(h.name, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { go(Screen.Edit(h.id)) }) { Icon(Icons.Default.Edit, "Edit") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(top = pad.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = pad.calculateBottomPadding() + 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Hero(h, st) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).height(54.dp).clip(MaterialTheme.shapes.small).background(h.kind.brush()).clickable { go(Screen.Sos(h.id)) },
                        contentAlignment = Alignment.Center,
                    ) { Text("🆘  Craving SOS", color = Color.White, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { relapseDialog = true }, Modifier.height(54.dp)) { Text("I slipped", color = Muted) }
                }
            }
            item { StatGrid(h, st) }
            item {
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(CardBg).padding(4.dp)) {
                    Tab.entries.forEach { t ->
                        Box(
                            Modifier.weight(1f).clip(CircleShape).then(if (t == tab) Modifier.background(h.kind.brush()) else Modifier)
                                .clickable { tab = t }.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(t.label, color = if (t == tab) Color.White else Muted, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
            when (tab) {
                Tab.BODY -> bodyTab(h, st)
                Tab.BRAIN -> brainTab(h, st, cravings)
                Tab.BADGES -> badgesTab(ach) { badge = it }
                Tab.CHARTS -> chartsTab(h, st, cravings, now)
                Tab.LOG -> logTab(relapses, cravings, onDeleteRelapse = { scope.launch { dao.deleteRelapse(it) } }, onDeleteCraving = { scope.launch { dao.deleteCraving(it) } })
            }
        }
    }

    Celebration(h.id, ach)
    badge?.let { BadgeDialog(it) { badge = null } }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete ${h.name}?") },
        text = { Text("Deletes the tracker with all its history and achievements. This can't be undone.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; scope.launch { dao.deleteHabit(h); back() } }) { Text("Delete", color = Bad) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
    if (relapseDialog) RelapseDialog(onDismiss = { relapseDialog = false }) { note ->
        relapseDialog = false
        scope.launch { dao.insertRelapse(Relapse(habitId = h.id, at = System.currentTimeMillis(), note = note)) }
    }
}

@Composable
fun RelapseDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("It happens. Start again?") },
        text = {
            Column {
                Text("Your streak restarts from now. Money saved, unlocked achievements and your best streak stay.", color = Muted)
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text("What happened? (optional)") })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(note.trim()) }) { Text("Restart streak") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Hero(h: Habit, st: Stats) {
    val next = nextMilestone(h.kind, st.currentMs)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
            Ring(next?.second ?: 1f, Brush.sweepGradient(listOf(h.kind.start(), h.kind.end(), h.kind.start())), Modifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(h.kind.emoji, fontSize = 30.sp)
                Text("${st.currentMs / DAY}", color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Black, lineHeight = 64.sp)
                Text(if (st.currentMs / DAY == 1L) "day" else "days", color = Muted)
                Text(clock(st.currentMs), color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 22.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Text(
            if (next != null) "Next: ${next.first.title} in ${formatDuration(next.first.minutes * MINUTE - st.currentMs + MINUTE - 1)}" else "Every body milestone reached 🎉",
            color = Muted, modifier = Modifier.padding(top = 8.dp), textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatGrid(h: Habit, st: Stats) {
    val tiles = buildList {
        add(Triple("💰", formatCzk(st.moneySaved), "saved"))
        add(Triple("🚫", formatCount(st.unitsAvoided), "${h.unit} skipped"))
        add(Triple("🏅", formatDuration(st.bestMs), "best streak"))
        add(Triple("💪", "${st.resisted}", "cravings beaten"))
        h.kind.lifeMinutesPerUnit?.let { add(Triple("❤️", formatDuration((st.unitsAvoided * it * MINUTE).toLong()), "of life regained")) }
        if (h.kind.research.dopaminePct != null) add(Triple("⚡", formatCount(st.unitsAvoided), "dopamine hits dodged"))
        if (h.unit == h.kind.unit) {
            h.kind.research.extras.forEach { add(Triple(it.emoji, formatCount(st.unitsAvoided * it.perUnit), it.label)) }
            if (h.kind == Kind.SOCIAL) add(Triple("⏱️", formatDuration((st.unitsAvoided * HOUR).toLong()), "of your time back"))
        }
        add(Triple("🔁", "${st.relapses}", if (st.relapses == 1) "restart" else "restarts"))
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (emoji, value, label) ->
                    Panel(Modifier.weight(1f)) {
                        Column(Modifier.padding(14.dp)) {
                            Text(emoji, fontSize = 20.sp)
                            Text(value, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                            Text(label, color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.bodyTab(h: Habit, st: Stats) {
    val minutes = st.currentMs / MINUTE
    val nextIndex = h.kind.milestones.indexOfFirst { it.minutes > minutes }
    items(h.kind.milestones.size) { i ->
        val m = h.kind.milestones[i]
        val done = m.minutes <= minutes
        val current = i == nextIndex
        Row(Modifier.height(IntrinsicSize.Min)) {
            Column(Modifier.width(36.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(24.dp).clip(CircleShape)
                        .then(if (done) Modifier.background(h.kind.brush()) else Modifier.border(2.dp, if (current) h.kind.start() else CardBorder, CircleShape)),
                    contentAlignment = Alignment.Center,
                ) { if (done) Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                if (i < h.kind.milestones.lastIndex) Box(Modifier.width(2.dp).weight(1f).background(if (done) h.kind.start().copy(alpha = 0.6f) else CardBorder))
            }
            Column(Modifier.weight(1f).padding(start = 8.dp, bottom = 18.dp).alpha(if (done || current) 1f else 0.55f)) {
                Text("After ${formatDuration(m.minutes * MINUTE)}", color = if (done) h.kind.start() else Muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(m.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(m.body, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
                if (current) {
                    val prev = h.kind.milestones.getOrNull(i - 1)?.minutes ?: 0
                    GradientBar((minutes - prev).toFloat() / (m.minutes - prev), h.kind.brush(), Modifier.padding(top = 8.dp))
                    Text("${formatDuration(m.minutes * MINUTE - st.currentMs + MINUTE - 1)} to go", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    item { Text(disclaimer(h.kind), color = Muted, style = MaterialTheme.typography.bodySmall) }
}

private val Pct = listOf(0.0 to "0%", 0.5 to "50%", 1.0 to "100%")
private val DayTicks = listOf(1.0 to "1d", 7.0 to "1w", 30.0 to "1mo", 90.0 to "3mo", 365.0 to "1y")

/** On a linear axis the short ticks would pile up at the left edge, so they are dropped. */
private fun dayTicks(maxX: Double, logX: Boolean) = DayTicks.filter { it.first <= maxX && (logX || it.first >= maxX / 8) }

private fun LazyListScope.brainTab(h: Habit, st: Stats, cravings: List<Craving>) {
    val r = h.kind.research
    val day = st.currentMs.toDouble() / DAY
    val accent = h.kind.start()
    item { TouchHint() }
    item {
        val outlasted = outlastedPercent(r, day)
        ChartPanel(r.survival.title, r.survival.caption) {
            Text(
                if (outlasted >= 1) "Top ${(100 - outlasted).roundToInt().coerceAtLeast(1)}%" else "Just starting",
                color = Color.White, fontWeight = FontWeight.Black, fontSize = 40.sp,
            )
            Text("You've lasted longer than ${outlasted.roundToInt()}% of quit attempts in the research.", color = Color.White)
            Text(
                "Of attempts at your stage, about ${weekRiskPercent(r, day).roundToInt()}% slip in the next 7 days. That risk keeps falling the longer you go.",
                color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            LineChart(
                listOf(Series(sampled(r.survival, 365.0, logX = true), accent, { "${(it * 100).roundToInt()}% of attempts still going: top ${(it * 100).roundToInt()}%" }, fill = true)),
                365.0, 1.0, DayTicks, ::afterDays, logX = true, marker = day, yTicks = Pct,
            )
            Source(r.survival.source)
        }
    }
    item {
        val rec = r.recovery
        val now = rec.at(day)
        val end = rec.points.last()
        ChartPanel(rec.title, rec.caption) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${now.roundToInt()}%", color = Color.White, fontWeight = FontWeight.Black, fontSize = 40.sp)
                Text(
                    if (day >= end.day) "  as far as studies follow it" else "  ${end.value.roundToInt()}% in about ${formatDuration(((end.day - day) * DAY).toLong())}",
                    color = Muted, modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            GradientBar((now / 100).toFloat(), h.kind.brush(), Modifier.padding(vertical = 10.dp))
            val maxX = end.day * 1.25
            val log = maxX > 120
            LineChart(
                listOf(Series(sampled(rec, maxX, log), accent, { "${it.roundToInt()}% recovered" }, fill = true)),
                maxX, 100.0, dayTicks(maxX, log), ::afterDays, logX = log, marker = day, yTicks = listOf(0.0 to "0%", 50.0 to "50%", 100.0 to "100%"),
            )
            Source(rec.source)
        }
    }
    item {
        val wd = r.withdrawal
        val peak = wd.points.maxBy { it.value }.day
        val maxX = wd.points.last().day
        val log = maxX > 60
        val start = st.streakStart
        val logged = cravings.filter { it.at >= start }.map { Point((it.at - start).toDouble() / DAY, it.intensity / 5.0) }
        ChartPanel(wd.title, wd.caption + if (logged.isNotEmpty()) ". Dots: your logged cravings." else ".") {
            Text(
                when {
                    day < peak -> "Peak expected around day ${formatCount(peak)}. It gets easier after that."
                    wd.at(day) > 0.2 -> "Past the peak. Expect about ${(wd.at(day) * 100).roundToInt()}% of the worst now, and less each day."
                    else -> "The chemical part is basically over. What's left is habit, and habits fade with every skipped cue."
                },
                color = Color.White, modifier = Modifier.padding(bottom = 12.dp),
            )
            LineChart(
                listOf(
                    Series(sampled(wd, maxX, log), accent, { "${(it * 100).roundToInt()}% of peak intensity" }, fill = true),
                    Series(logged, Color.White, { "Your craving: ${(it * 5).roundToInt()}/5" }, dots = true),
                ),
                maxX, 1.0, dayTicks(maxX, log), ::afterDays, logX = log, marker = day, yTicks = listOf(0.0 to "none", 1.0 to "peak"),
            )
            Source(wd.source)
        }
    }
    val peakPct = r.dopaminePct
    item {
        ChartPanel("Dopamine", null) {
            if (peakPct != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(formatCount(st.unitsAvoided), color = Color.White, fontWeight = FontWeight.Black, fontSize = 40.sp)
                    Text("  hits dodged", color = Muted, modifier = Modifier.padding(bottom = 8.dp))
                }
                if (h.perDay > 0) Text("≈ ${formatCount(h.perDay)} artificial spikes a day you no longer put your brain through.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Text(r.dopamineNote, color = Color.White, modifier = Modifier.padding(vertical = 10.dp))
            if (peakPct != null && h.perDay > 0) {
                val (using, clean) = rollercoaster(h.perDay, peakPct)
                Text("A day while using vs. a clean day", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                LineChart(
                    listOf(Series(using, Bad, { "Using: ${it.roundToInt()}%" }), Series(clean, Good, { "Clean: ${it.roundToInt()}%" })), 24.0, peakPct + 20.0,
                    listOf(0.0 to "0:00", 6.0 to "6:00", 12.0 to "12:00", 18.0 to "18:00", 24.0 to "24:00"),
                    { t -> "%d:%02d".format(t.toInt() % 24, (t * 60).roundToInt() % 60) },
                    baseline = 100.0, yTicks = listOf(100.0 to "100%", peakPct.toDouble() to "$peakPct%"),
                )
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Legend(Bad, "using: spikes, then dips below normal"); Spacer(Modifier.width(12.dp)); Legend(Good, "clean")
                }
                Source("Illustration, not measured: spikes and dips follow how tolerance works, sized from the peak below. Dashed line = your natural baseline.")
            }
        }
    }
    item {
        val mine = when (h.kind) {
            Kind.POUCHES, Kind.CIGARETTES, Kind.VAPE -> "Nicotine"
            Kind.ALCOHOL -> "Alcohol"
            Kind.SUGAR -> "Tasty food"
            else -> null
        }
        val scale = (DopamineScale + if (h.kind == Kind.ALCOHOL) listOf("Alcohol" to 200) else emptyList()).sortedBy { it.second }
        ChartPanel("How big is the hit?", "Peak dopamine in the reward centre, % of normal") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                scale.forEach { (name, pct) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = if (name == mine) Color.White else Muted, fontWeight = if (name == mine) FontWeight.Bold else null, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.width(104.dp))
                        GradientBar(pct / 1000f, if (name == mine) h.kind.brush() else Brush.horizontalGradient(listOf(Muted, Muted)), Modifier.weight(1f))
                        Text("  $pct%", color = if (name == mine) Color.White else Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Source("Rounded figures from rat brain studies (Di Chiara & Imperato 1988 and later work), widely used to compare rewards. Real values vary with dose and person.")
        }
    }
    item { Text("Research curves are averages from studies, not predictions for you. Not medical advice.", color = Muted, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun Source(text: String) {
    Text(text, color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun Legend(color: Color, label: String) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
    Text("  $label", color = Muted, style = MaterialTheme.typography.labelSmall)
}

private fun LazyListScope.badgesTab(ach: List<Achievement>, open: (Achievement) -> Unit) {
    item {
        val n = ach.count { it.unlocked }
        Column {
            Text("$n of ${ach.size} unlocked", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            GradientBar(n.toFloat() / ach.size, Brush.horizontalGradient(listOf(Tier.GOLD.color(), Tier.DIAMOND.color())), Modifier.padding(top = 8.dp))
        }
    }
    GroupOrder.forEach { group ->
        val list = ach.filter { it.group == group }
        if (list.isEmpty()) return@forEach
        item { Text("$group  ${list.count { it.unlocked }}/${list.size}", color = Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
        items(list.chunked(3)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { a -> Badge(a, Modifier.weight(1f)) { open(a) } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Badge(a: Achievement, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            if (a.unlocked) {
                Box(
                    Modifier.size(68.dp).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(a.tier.color().copy(alpha = 0.35f), CardBg)))
                        .border(3.dp, Brush.linearGradient(listOf(a.tier.color(), Color.White, a.tier.color())), CircleShape),
                )
            } else {
                Box(Modifier.size(64.dp).clip(CircleShape).background(CardBg))
                Ring(a.progress, Brush.linearGradient(listOf(Muted, Muted)), Modifier.size(68.dp), stroke = 3f)
            }
            Text(a.emoji, fontSize = 28.sp, modifier = Modifier.alpha(if (a.unlocked) 1f else 0.3f))
        }
        Text(
            a.title, color = if (a.unlocked) Color.White else Muted, style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun BadgeDialog(a: Achievement, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text(a.emoji, fontSize = 48.sp, modifier = Modifier.alpha(if (a.unlocked) 1f else 0.4f)) },
        title = { Text(a.title, textAlign = TextAlign.Center) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(a.tier.name.lowercase().replaceFirstChar { it.uppercase() }, color = a.tier.color(), fontWeight = FontWeight.Bold)
                Text(a.detail, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                if (!a.unlocked) {
                    GradientBar(a.progress, Brush.horizontalGradient(listOf(a.tier.color(), Color.White)), Modifier.padding(top = 14.dp))
                    Text("${(a.progress * 100).toInt()} %", color = Muted, modifier = Modifier.padding(top = 4.dp))
                } else Text("Unlocked ✓", color = Good, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Nice") } },
    )
}

private fun LazyListScope.chartsTab(h: Habit, st: Stats, cravings: List<Craving>, now: Long) {
    val brush = Brush.verticalGradient(listOf(h.kind.start(), h.kind.end()))
    item { TouchHint() }
    item {
        ChartPanel("Streaks", "Days of each attempt; the green one is running now.") {
            if (st.attempts.size < 2) Text("One unbroken streak so far: ${formatDuration(st.currentMs)}. Keep it that way.", color = Color.White)
            else BarChart(
                st.attempts.map { it.millis(now).toFloat() / DAY }, brush, Triple("1st", "", "now"),
                { i -> (if (i == st.attempts.lastIndex) "Now: " else "Attempt ${i + 1}: ") + formatDuration(st.attempts[i].millis(now)) },
                highlightLast = true,
            )
        }
    }
    item {
        val today = LocalDate.now()
        ChartPanel("Cravings, last 30 days", "${cravings.count { it.at > now - 30 * DAY }} logged, ${cravings.count { it.resisted && it.at > now - 30 * DAY }} beaten") {
            val counts = perDay(cravings.map { it.at }, today, 30)
            BarChart(counts.map { it.toFloat() }, brush, Triple(today.minusDays(29).format(DayMonth), "", "today"),
                { i -> "${today.minusDays(29L - i).format(DayMonth)}: ${counts[i]} " + if (counts[i] == 1) "craving" else "cravings" })
        }
    }
    item {
        ChartPanel("When cravings hit", "By hour of the day. Plan something for the peak hours.") {
            val counts = perHour(cravings.map { it.at })
            BarChart(counts.map { it.toFloat() }, brush, Triple("0:00", "12:00", "23:00"),
                { i -> "$i:00–${i + 1}:00: ${counts[i]} " + if (counts[i] == 1) "craving" else "cravings" })
        }
    }
    val triggers = cravings.mapNotNull { it.trigger }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6)
    if (triggers.isNotEmpty()) item {
        ChartPanel("Top triggers", null) {
            val max = triggers.first().value.toFloat()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                triggers.forEach { (name, n) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = Color.White, modifier = Modifier.width(96.dp))
                        GradientBar(n / max, h.kind.brush(), Modifier.weight(1f))
                        Text("  $n", color = Muted)
                    }
                }
            }
        }
    }
    if (h.costPerDay > 0 || h.perDay > 0) item {
        ChartPanel("If you keep going", "What staying clean adds up to.") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("1 month" to 30, "6 months" to 182, "1 year" to 365, "5 years" to 1826, "10 years" to 3652).forEach { (label, days) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = Muted, modifier = Modifier.weight(1f))
                        if (h.perDay > 0) Text("${formatCount(h.perDay * days)} ${h.unit}   ", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                        if (h.costPerDay > 0) Text(formatCzk(h.costPerDay * days), color = Good, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartPanel(title: String, subtitle: String?, content: @Composable () -> Unit) {
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            subtitle?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

private fun LazyListScope.logTab(relapses: List<Relapse>, cravings: List<Craving>, onDeleteRelapse: (Relapse) -> Unit, onDeleteCraving: (Craving) -> Unit) {
    val entries = (relapses.map { it.at to it } + cravings.map { it.at to it }).sortedByDescending { it.first }
    if (entries.isEmpty()) item { Text("Nothing logged yet. Cravings you ride out with Craving SOS and slips show up here.", color = Muted) }
    items(entries, key = { (_, e) -> if (e is Relapse) "r${e.id}" else "c${(e as Craving).id}" }) { (at, e) ->
        var confirm by remember { mutableStateOf(false) }
        val zoned = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
        Panel(Modifier.fillMaxWidth().clickable { confirm = true }) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (e is Relapse) "🔁" else if ((e as Craving).resisted) "💪" else "😮‍💨", fontSize = 22.sp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    val title = when (e) {
                        is Relapse -> "Slipped, streak restarted"
                        is Craving -> (if (e.resisted) "Craving beaten" else "Craving, gave in") + " · intensity ${e.intensity}"
                        else -> error("Unexpected log entry $e")
                    }
                    Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
                    val extra = when (e) { is Relapse -> e.note; is Craving -> e.trigger ?: ""; else -> "" }
                    Text(zoned.format(dateTime) + if (extra.isNotBlank()) " · $extra" else "", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (confirm) AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete this entry?") },
            text = { Text(if (e is Relapse) "Removing a slip joins the streaks before and after it." else "Removes the craving from charts and counts.") },
            confirmButton = { TextButton(onClick = { confirm = false; if (e is Relapse) onDeleteRelapse(e) else onDeleteCraving(e as Craving) }) { Text("Delete", color = Bad) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

private fun seenPrefs(context: Context) = context.getSharedPreferences("seen-achievements", Context.MODE_PRIVATE)

/** Pops up achievements unlocked since the user last saw this tracker, with confetti. */
@Composable
private fun Celebration(habitId: Long, ach: List<Achievement>) {
    val context = LocalContext.current
    val key = "habit$habitId"
    val unlocked = ach.filter { it.unlocked }
    val seen = remember(habitId) { mutableStateOf(seenPrefs(context).getStringSet(key, emptySet())!!) }
    val fresh = unlocked.filter { it.id !in seen.value }
    if (fresh.isEmpty()) return
    val dismiss = {
        val ids = unlocked.map { it.id }.toSet()
        seenPrefs(context).edit().putStringSet(key, ids).apply()
        seen.value = ids
    }
    AlertDialog(
        onDismissRequest = dismiss,
        icon = { Box(Modifier.size(140.dp, 70.dp), contentAlignment = Alignment.Center) { Confetti(Modifier.matchParentSize()); Text("🎉", fontSize = 44.sp) } },
        title = { Text(if (fresh.size == 1) "Achievement unlocked!" else "${fresh.size} achievements unlocked!", textAlign = TextAlign.Center) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fresh.sortedByDescending { it.tier }.take(6).forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.emoji, fontSize = 24.sp)
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(a.title, fontWeight = FontWeight.Bold)
                            Text(a.group, color = a.tier.color(), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (fresh.size > 6) Text("and ${fresh.size - 6} more in Badges", color = Muted)
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Awesome") } },
    )
}

@Composable
private fun Confetti(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "confetti").animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val pieces = remember {
        val r = Random(7)
        val colors = listOf(Color(0xFF34D399), Color(0xFFFACC15), Color(0xFFF472B6), Color(0xFF60A5FA), Color(0xFFFB923C))
        List(36) { Triple(r.nextFloat(), r.nextFloat(), colors[it % colors.size]) }
    }
    Canvas(modifier) {
        pieces.forEach { (x, phase, color) ->
            val y = ((t + phase) % 1f) * size.height
            drawCircle(color, 3.dp.toPx(), Offset(x * size.width, y))
        }
    }
}
