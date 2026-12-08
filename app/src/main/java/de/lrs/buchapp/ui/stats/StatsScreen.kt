package de.lrs.buchapp.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.lrs.buchapp.data.Overview
import de.lrs.buchapp.ui.AppViewModel
import de.lrs.buchapp.ui.components.BarChart
import de.lrs.buchapp.ui.components.ChartPoint
import de.lrs.buchapp.ui.components.LineChart
import de.lrs.buchapp.ui.deFormat
import de.lrs.buchapp.ui.formatDuration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFmt = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMANY)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(vm: AppViewModel) {
    val overview by vm.overview.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text("Statistik") }) }) { padding ->
        val o = overview ?: return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Wörter gesamt", o.totalWords.deFormat(), Modifier.weight(1f))
                    StatTile("Lesezeit", formatDuration(o.totalMillis), Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Ø Tempo", "${Math.round(o.averageWpm)} Wörter/Min.", Modifier.weight(1f))
                    StatTile("Bestes Tempo", "${Math.round(o.bestSessionWpm)} Wörter/Min.", Modifier.weight(1f))
                }
            }
            trendText(o)?.let { text -> item { Card(Modifier.fillMaxWidth()) { Text(text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge) } } }
            item {
                Section("Lesetempo im Verlauf (Wörter pro Minute)") {
                    val days = o.days.filter { it.words >= 10 }.takeLast(30)
                    LineChart(
                        points = days.map {
                            ChartPoint(it.date.format(dayFmt), it.wpm.toFloat(), "${it.date.format(dayFmt)}: ${Math.round(it.wpm)} Wörter/Min.")
                        },
                        emptyText = "Lies ein paar Tage, dann siehst du hier, wie sich dein Tempo entwickelt.",
                    )
                }
            }
            item {
                Section("Wörter pro Tag (letzte 14 Tage)") {
                    val today = LocalDate.now()
                    val byDate = o.days.associateBy { it.date }
                    val points = (13 downTo 0).map { back ->
                        val d = today.minusDays(back.toLong())
                        val w = byDate[d]?.words ?: 0
                        ChartPoint(d.format(dayFmt), w.toFloat(), "${d.format(dayFmt)}: ${w.deFormat()} Wörter")
                    }
                    BarChart(points, goal = o.dailyGoal.toFloat(), emptyText = "Noch keine Lesetage in den letzten zwei Wochen.")
                    Text(
                        "Gestrichelte Linie = Tagesziel (${o.dailyGoal.deFormat()} Wörter)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Section("Letzte Lesetage") {
                    if (o.days.isEmpty()) Text("Noch keine Daten.")
                    o.days.takeLast(10).reversed().forEachIndexed { i, d ->
                        if (i > 0) HorizontalDivider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Text(d.date.format(dayFmt), Modifier.weight(1f))
                            Text("${d.words.deFormat()} Wörter", Modifier.weight(1f))
                            Text("${Math.round(d.wpm)} W/Min.", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/** Vergleicht die ersten mit den letzten drei Lesetagen. */
private fun trendText(o: Overview): String? {
    val days = o.days.filter { it.words >= 10 }
    if (days.size < 4) return null
    fun avg(list: List<de.lrs.buchapp.data.DayStat>): Double {
        val ms = list.sumOf { it.activeMillis }
        return if (ms == 0L) 0.0 else list.sumOf { it.words } / (ms / 60_000.0)
    }
    val n = minOf(3, days.size / 2)
    val first = avg(days.take(n))
    val last = avg(days.takeLast(n))
    if (first <= 0) return null
    val change = Math.round((last - first) / first * 100)
    return when {
        change > 0 -> "📈 Du liest jetzt $change % schneller als am Anfang (${Math.round(first)} → ${Math.round(last)} Wörter/Min.)."
        change < 0 -> "Dein Tempo ist zuletzt etwas ruhiger (${Math.round(first)} → ${Math.round(last)} Wörter/Min.). Genaues Lesen zählt auch!"
        else -> "Dein Tempo ist stabil bei etwa ${Math.round(last)} Wörtern pro Minute."
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
