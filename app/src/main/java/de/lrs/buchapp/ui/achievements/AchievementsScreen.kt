package de.lrs.buchapp.ui.achievements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.lrs.buchapp.data.Achievement
import de.lrs.buchapp.ui.AppViewModel
import de.lrs.buchapp.ui.components.DailyCard
import de.lrs.buchapp.ui.deFormat

private val goalOptions = listOf(100, 200, 300, 500, 1000, 2000)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsScreen(vm: AppViewModel) {
    val overview by vm.overview.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text("Erfolge") }) }) { padding ->
        val o = overview ?: return@Scaffold
        val unlocked = o.achievements.count { it.unlocked }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { DailyCard(o) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Level ${o.level}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${o.xpInLevel.deFormat()} / ${o.xpForNextLevel.deFormat()} XP bis Level ${o.level + 1} · 1 Wort = 1 XP",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { o.xpInLevel / o.xpForNextLevel.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                        Spacer(Modifier.height(12.dp))
                        Row {
                            Text("🔥 Aktuelle Serie: ${o.currentStreak}", Modifier.weight(1f))
                            Text("🏅 Längste Serie: ${o.longestStreak}")
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("So sammelst du Sterne", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("⚡ Lies Wörter schneller als gestern. Schaffst du 10, 25, 50, 100 oder 200 am Stück, gibt es Sterne.")
                        Text("📖 Alle 100 Wörter am Tag gibt es einen Stern.")
                        Text("🏎️ Mit ${de.lrs.buchapp.data.Rewards.TURBO_DAY_FAST_WORDS} schnellen Wörtern an einem Tag wird er zum Turbo-Tag.")
                        Spacer(Modifier.height(12.dp))
                        Row {
                            Text("⭐ Heute: ${o.todayStars}", Modifier.weight(1f))
                            Text("⚡ Beste Combo: ${o.bestCombo}")
                        }
                        Row {
                            Text("🏎️ Turbo-Serie: ${o.turboStreak}", Modifier.weight(1f))
                            Text("🏅 Längste: ${o.longestTurboStreak}")
                        }
                        Text(
                            "Schnelle Wörter heute: ${o.todayFastWords} von ${de.lrs.buchapp.data.Rewards.TURBO_DAY_FAST_WORDS}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Tagesziel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Ein Tag zählt für deine Serie, wenn du so viele Wörter liest.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            goalOptions.take(3).forEach { g -> GoalChip(g, o.dailyGoal, vm) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            goalOptions.drop(3).forEach { g -> GoalChip(g, o.dailyGoal, vm) }
                        }
                    }
                }
            }
            item {
                Text(
                    "Abzeichen ($unlocked von ${o.achievements.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(o.achievements, key = { it.id }) { AchievementRow(it) }
        }
    }
}

@Composable
private fun GoalChip(goal: Int, current: Int, vm: AppViewModel) {
    FilterChip(
        selected = goal == current,
        onClick = { vm.setDailyGoal(goal) },
        label = { Text("${goal.deFormat()} Wörter") },
    )
}

@Composable
private fun AchievementRow(a: Achievement) {
    Card(
        Modifier.fillMaxWidth(),
        colors = if (a.unlocked) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        else CardDefaults.cardColors(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(a.emoji, fontSize = 36.sp, modifier = Modifier.alpha(if (a.unlocked) 1f else 0.35f))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(a.description, style = MaterialTheme.typography.bodyMedium)
                if (!a.unlocked) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { a.progress },
                        modifier = Modifier.fillMaxWidth(),
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
            if (a.unlocked) Text("✓", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
