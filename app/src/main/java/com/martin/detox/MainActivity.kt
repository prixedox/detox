package com.martin.detox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Light status and nav icons: the app is always dark.
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val dao = AppDb.get(this).dao()
        setContent { AppTheme { Surface(Modifier.fillMaxSize().imePadding(), color = Bg) { App(dao) } } }
    }
}

sealed interface Screen {
    data object Home : Screen
    data class Detail(val id: Long) : Screen
    data class Edit(val id: Long?) : Screen
    data class Sos(val id: Long) : Screen
}

@Composable
fun App(dao: DetoxDao) {
    var stack by remember { mutableStateOf(listOf<Screen>(Screen.Home)) }
    val go: (Screen) -> Unit = { stack = stack + it }
    val back: () -> Unit = { stack = stack.dropLast(1) }
    val replace: (Screen) -> Unit = { stack = stack.dropLast(1) + it }
    BackHandler(enabled = stack.size > 1) { back() }

    when (val s = stack.last()) {
        Screen.Home -> HomeScreen(dao, go)
        is Screen.Detail -> DetailScreen(dao, s.id, go, back)
        is Screen.Edit -> EditScreen(dao, s.id, back, onCreated = { replace(Screen.Detail(it)) })
        is Screen.Sos -> SosScreen(dao, s.id, back)
    }
}

/** Current time, ticking every [periodMs], so counters run live. */
@Composable
fun rememberNow(periodMs: Long = 1000): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(periodMs - System.currentTimeMillis() % periodMs)
            value = System.currentTimeMillis()
        }
    }
    return now
}

fun clock(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600 % 24, s / 60 % 60, s % 60)
}

@Composable
private fun HomeScreen(dao: DetoxDao, go: (Screen) -> Unit) {
    val habits by remember { dao.habits() }.collectAsState(initial = null)
    val relapses by remember { dao.allRelapses() }.collectAsState(initial = emptyList())
    val cravings by remember { dao.allCravings() }.collectAsState(initial = emptyList())
    val now = rememberNow()
    val list = habits ?: return
    val rows = list.map { h ->
        val c = cravings.filter { it.habitId == h.id }
        val st = stats(h, relapses.filter { it.habitId == h.id }, c, now)
        Triple(h, st, achievements(h, st, c, now))
    }

    Scaffold(
        containerColor = Bg,
        floatingActionButton = {
            if (list.isNotEmpty()) ExtendedFloatingActionButton(
                onClick = { go(Screen.Edit(null)) }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("New detox") },
                containerColor = Good, contentColor = Color(0xFF052E1F),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 12.dp, bottom = pad.calculateBottomPadding() + 90.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("Detox", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = Color.White)
                Text("Every minute counts.", color = Muted)
            }
            if (rows.isEmpty()) {
                item { EmptyState { go(Screen.Edit(null)) } }
                return@LazyColumn
            }
            item { Summary(rows) }
            items(rows, key = { it.first.id }) { (h, st, ach) -> HabitCard(h, st, ach) { go(Screen.Detail(h.id)) } }
        }
    }
}

@Composable
private fun EmptyState(start: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🌱", fontSize = 80.sp)
        Spacer(Modifier.height(16.dp))
        Text("Start your first detox", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
        Text(
            "Track time clean, money saved, what's healing in your body, and unlock achievements on the way.",
            color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp),
        )
        Button(onClick = start, colors = ButtonDefaults.buttonColors(containerColor = Good, contentColor = Color(0xFF052E1F)), modifier = Modifier.height(52.dp)) {
            Text("Start now", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Summary(rows: List<Triple<Habit, Stats, List<Achievement>>>) {
    val saved = rows.sumOf { it.second.moneySaved }
    val unlocked = rows.sumOf { r -> r.third.count { it.unlocked } }
    val total = rows.sumOf { it.third.size }
    val cleanMs = rows.sumOf { it.second.cleanMs }
    Box(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Color(0xFF064E3B), Color(0xFF0E7490), Color(0xFF312E81)))).padding(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Big("💰", formatCzk(saved), "saved")
            Big("⏳", formatDuration(cleanMs), "clean in total")
            Big("🏆", "$unlocked/$total", "achievements")
        }
    }
}

@Composable
private fun Big(emoji: String, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 22.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
        Text(label, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun HabitCard(h: Habit, st: Stats, ach: List<Achievement>, open: () -> Unit) {
    val next = nextMilestone(h.kind, st.currentMs)
    Panel(Modifier.fillMaxWidth().border(1.dp, CardBorder, MaterialTheme.shapes.medium).clickable(onClick = open)) {
        Column {
            Box(Modifier.fillMaxWidth().height(4.dp).background(h.kind.brush()))
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(h.kind.brush()), contentAlignment = Alignment.Center) {
                        Text(h.kind.emoji, fontSize = 24.sp)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(h.name, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("${ach.count { it.unlocked }} of ${ach.size} achievements", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (h.costPerDay > 0) Text(formatCzk(st.moneySaved), color = Good, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.Bottom) {
                    Text("${st.currentMs / DAY}", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black, lineHeight = 44.sp)
                    Text(" days  ", color = Muted, modifier = Modifier.padding(bottom = 6.dp))
                    Text(clock(st.currentMs), color = Color.White.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace, fontSize = 20.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
                if (next != null) {
                    val (m, p) = next
                    Text(
                        "Next: ${m.title} in ${formatDuration(m.minutes * MINUTE - st.currentMs + MINUTE - 1)}",
                        color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
                    )
                    GradientBar(p, h.kind.brush())
                } else {
                    Text("Every body milestone reached 🎉", color = Good, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
fun GradientBar(progress: Float, brush: Brush, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(brush))
    }
}
