@file:OptIn(ExperimentalLayoutApi::class)

package com.martin.detox

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SOS_SECONDS = 180

/** Box breathing (4 s in, hold, out, hold) for three minutes, the time a craving usually takes to fade. */
@Composable
fun SosScreen(dao: DetoxDao, id: Long, back: () -> Unit) {
    val habit by remember(id) { dao.habit(id) }.collectAsState(initial = null)
    val h = habit ?: return
    var intensity by remember { mutableIntStateOf(3) }
    var trigger by remember { mutableStateOf<String?>(null) }
    var left by remember { mutableIntStateOf(SOS_SECONDS) }
    var relapseDialog by remember { mutableStateOf(false) }
    val tip = remember { Tips.random() }
    val scale = remember { Animatable(0.55f) }
    var phase by remember { mutableStateOf("Breathe in") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { while (left > 0) { delay(1000); left-- } }
    LaunchedEffect(Unit) {
        while (true) {
            phase = "Breathe in"; scale.animateTo(1f, tween(4000, easing = LinearEasing))
            phase = "Hold"; delay(4000)
            phase = "Breathe out"; scale.animateTo(0.55f, tween(4000, easing = LinearEasing))
            phase = "Hold"; delay(4000)
        }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(h.kind.end().copy(alpha = 0.35f), Bg, Bg)))) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Craving SOS", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = back) { Icon(Icons.Default.Close, "Close", tint = Color.White) }
            }
            Box(Modifier.padding(top = 12.dp).size(240.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().scale(scale.value).clip(CircleShape).background(Brush.radialGradient(listOf(h.kind.start().copy(alpha = 0.9f), h.kind.end().copy(alpha = 0.25f)))))
                Box(Modifier.fillMaxSize().border(2.dp, Color.White.copy(alpha = 0.15f), CircleShape))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(phase, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
                    Text(if (left > 0) "%d:%02d".format(left / 60, left % 60) else "Done", color = Color.White.copy(alpha = 0.8f), fontSize = 18.sp)
                }
            }
            Text(
                if (left > 0) "Cravings peak and fade within minutes. Breathe with the circle." else "You outlasted it. 🎉",
                color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp),
            )
            if (h.reason.isNotBlank()) Panel(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Remember why", color = Muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("“${h.reason}”", color = Color.White, fontStyle = FontStyle.Italic, style = MaterialTheme.typography.titleMedium)
                }
            }
            Panel(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text("💡  $tip", color = Color.White, modifier = Modifier.padding(16.dp))
            }
            Text("How strong is it?", color = Muted, modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { n ->
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(MaterialTheme.shapes.small)
                            .then(if (n == intensity) Modifier.background(h.kind.brush()) else Modifier.background(CardBg))
                            .clickable { intensity = n },
                        contentAlignment = Alignment.Center,
                    ) { Text("$n", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
            Text("What triggered it?", color = Muted, modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Triggers.forEach { t ->
                    FilterChip(selected = trigger == t, onClick = { trigger = if (trigger == t) null else t }, label = { Text(t) })
                }
            }
            Button(
                onClick = {
                    scope.launch {
                        dao.insertCraving(Craving(habitId = h.id, at = System.currentTimeMillis(), intensity = intensity, trigger = trigger, resisted = true))
                        back()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Good, contentColor = Color(0xFF052E1F)),
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(56.dp),
            ) { Text("💪  Craving passed", fontWeight = FontWeight.Bold) }
            TextButton(onClick = { relapseDialog = true }, Modifier.padding(vertical = 8.dp)) { Text("I gave in", color = Muted) }
        }
    }
    if (relapseDialog) RelapseDialog(onDismiss = { relapseDialog = false }) { note ->
        relapseDialog = false
        scope.launch {
            dao.insertCraving(Craving(habitId = h.id, at = System.currentTimeMillis(), intensity = intensity, trigger = trigger, resisted = false))
            dao.insertRelapse(Relapse(habitId = h.id, at = System.currentTimeMillis(), note = note))
            back()
        }
    }
}
