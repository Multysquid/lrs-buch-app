package de.lrs.buchapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.lrs.buchapp.data.Overview
import de.lrs.buchapp.ui.deFormat

/** Kopfkarte mit Serie, Tagesziel und Level. */
@Composable
fun DailyCard(overview: Overview, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(if (overview.currentStreak > 0) "🔥" else "🌱", style = MaterialTheme.typography.displaySmall)
                Column(Modifier.weight(1f)) {
                    Text(
                        if (overview.currentStreak == 1) "1 Tag Serie" else "${overview.currentStreak} Tage Serie",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when {
                            overview.goalReached -> "Tagesziel geschafft! Super gemacht."
                            overview.currentStreak > 0 -> "Lies heute weiter, damit die Serie hält."
                            else -> "Schaffe dein Tagesziel, um eine Serie zu starten."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Level", style = MaterialTheme.typography.labelMedium)
                    Text("${overview.level}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("⭐ ${overview.totalStars} Sterne", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "🏎️ ${overview.turboStreak} Turbo-Tage",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Heute: ${overview.todayWords.deFormat()} von ${overview.dailyGoal.deFormat()} Wörtern",
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { overview.goalProgress },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                strokeCap = StrokeCap.Round,
                color = MaterialTheme.colorScheme.tertiary,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}
