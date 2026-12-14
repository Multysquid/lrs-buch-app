package de.lrs.buchapp.ui.reader

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.lrs.buchapp.data.ReaderSettings
import de.lrs.buchapp.tts.VoiceState
import de.lrs.buchapp.tts.WordSpeaker
import de.lrs.buchapp.ui.deFormat
import de.lrs.buchapp.ui.theme.LrsTheme
import kotlinx.coroutines.delay

@Composable
fun ReaderScreen(bookId: Long, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm: ReaderViewModel = viewModel(key = "reader-$bookId") { ReaderViewModel(app, bookId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.flushSession() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.resumeTiming() }

    LrsTheme(dark = settings.darkReader) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                state.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                state.error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text(state.error!!) }
                else -> {
                    val voice by vm.speaker.state.collectAsStateWithLifecycle()
                    ReaderContent(state, settings, voice, vm, onBack)
                }
            }
        }
    }
}

@Composable
private fun ReaderContent(
    state: ReaderState,
    settings: ReaderSettings,
    voice: VoiceState,
    vm: ReaderViewModel,
    onBack: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(state.celebration) {
        if (state.celebration != null) {
            delay(3_500)
            vm.dismissCelebration()
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Kopfzeile
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück zur Bibliothek") }
            Text(
                state.book?.title.orEmpty(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
            )
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Einstellungen") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Schrift größer") }, onClick = { vm.changeFontSize(6) })
                    DropdownMenuItem(text = { Text("Schrift kleiner") }, onClick = { vm.changeFontSize(-6) })
                    DropdownMenuItem(
                        text = { Text(if (settings.showContext) "Satzanzeige ausblenden" else "Satzanzeige einblenden") },
                        onClick = { vm.toggleContext(); menuOpen = false },
                    )
                    DropdownMenuItem(
                        text = { Text(if (settings.darkReader) "Heller Modus" else "Dunkler Modus") },
                        onClick = { vm.toggleDark(); menuOpen = false },
                    )
                    DropdownMenuItem(
                        text = { Text(if (settings.autoRead) "Automatisch vorlesen: an" else "Automatisch vorlesen: aus") },
                        onClick = { vm.toggleAutoRead(); menuOpen = false },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                when (voice) {
                                    VoiceState.Ready -> "Natürliche Stimme ist geladen ✓"
                                    is VoiceState.Downloading -> "Stimme wird geladen …"
                                    VoiceState.Installing -> "Stimme wird eingerichtet …"
                                    else -> "Natürliche Stimme laden (ca. ${WordSpeaker.APPROX_MB} MB)"
                                },
                            )
                        },
                        enabled = voice is VoiceState.NotInstalled || voice is VoiceState.Failed,
                        onClick = { vm.downloadVoice(); menuOpen = false },
                    )
                    DropdownMenuItem(text = { Text("Buch von vorne beginnen") }, onClick = { vm.restart(); menuOpen = false })
                }
            }
        }

        VoiceStatusLine(voice)
        RewardBar(state)

        // Tippfläche: der gesamte mittlere Bereich zeigt beim Tippen das nächste Wort.
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "Nächstes Wort",
                ) { vm.next() },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 24.dp)) {
                if (state.finished) {
                    Text("🎉", fontSize = 64.sp)
                    Text("Buch beendet!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onBack) { Text("Zur Bibliothek") }
                } else {
                    FittedWord(state.currentWord, settings.fontSizeSp)
                    if (settings.showContext) {
                        Spacer(Modifier.height(32.dp))
                        SentenceLine(state.sentenceSoFar)
                    }
                    if (state.index == 0 && state.sessionWords == 0) {
                        Spacer(Modifier.height(32.dp))
                        Text(
                            "Tippe irgendwo auf den Bildschirm für das nächste Wort.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            CelebrationBanner(state.celebration, Modifier.align(Alignment.TopCenter).padding(16.dp))
        }

        // Fußzeile mit Fortschritt und Live-Statistik
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth(),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { vm.previous() }, enabled = state.index > 0) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Zurück")
                }
                Spacer(Modifier.width(12.dp))
                FilledIconButton(
                    onClick = { vm.speakCurrent() },
                    enabled = !state.finished,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Wort vorlesen", modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        "Wort ${(state.index + 1).deFormat()} / ${state.words.size.deFormat()} · ${Math.round(state.progress * 100)} %",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        buildString {
                            append("Heute ${state.todayWords.deFormat()} Wörter")
                            if (state.sessionWpm > 0) append(" · ${Math.round(state.sessionWpm)} Wörter/Min.")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Zeigt ein Wort so groß wie eingestellt, verkleinert es aber, wenn es nicht in eine Zeile passt. */
@Composable
private fun FittedWord(word: String, fontSizeSp: Int) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val maxPx = constraints.maxWidth
        val baseStyle = TextStyle(fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        val size = remember(word, fontSizeSp, maxPx) {
            var s = fontSizeSp.toFloat()
            while (s > 16f) {
                val w = measurer.measure(word, baseStyle.copy(fontSize = s.sp), maxLines = 1, softWrap = false).size.width
                if (w <= maxPx) break
                s -= 2f
            }
            s
        }
        Text(
            word,
            style = baseStyle.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SentenceLine(words: List<String>) {
    if (words.isEmpty()) return
    val highlight = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        buildAnnotatedString {
            words.forEachIndexed { i, w ->
                if (i > 0) append(" ")
                if (i == words.lastIndex) {
                    withStyle(SpanStyle(color = highlight, fontWeight = FontWeight.Bold)) { append(w) }
                } else {
                    withStyle(SpanStyle(color = dim)) { append(w) }
                }
            }
        },
        style = MaterialTheme.typography.titleMedium.copy(lineHeight = 28.sp),
        textAlign = TextAlign.Center,
        color = Color.Unspecified,
    )
}

/** Kurzer Jubel-Hinweis oben im Lesebereich (Tagesziel erreicht, Buch beendet). */
@Composable
private fun CelebrationBanner(text: String?, modifier: Modifier) {
    // Letzten Text merken, damit er beim Ausblenden sichtbar bleibt.
    var shown by remember { mutableStateOf("") }
    if (text != null) shown = text
    AnimatedVisibility(
        visible = text != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Text(
            shown,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(16.dp))
                .padding(horizontal = 20.dp, vertical = 12.dp),
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun VoiceStatusLine(voice: VoiceState) {
    val text = when (voice) {
        is VoiceState.Downloading -> "Natürliche Stimme wird geladen: ${Math.round(voice.progress * 100)} %"
        VoiceState.Installing -> "Natürliche Stimme wird eingerichtet …"
        is VoiceState.Failed -> voice.message
        else -> return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when (voice) {
            is VoiceState.Downloading -> LinearProgressIndicator(
                progress = { voice.progress },
                modifier = Modifier.fillMaxWidth(),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            VoiceState.Installing -> LinearProgressIndicator(Modifier.fillMaxWidth())
            else -> Unit
        }
    }
}

/** Combo-Zähler, Sterne von heute und das Tempo, das geschlagen werden soll. */
@Composable
private fun RewardBar(state: ReaderState) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Pill(
            if (state.combo > 0) "⚡ Combo ${state.combo}" else "⚡ Combo 0",
            highlighted = state.combo >= 10,
        )
        Pill("⭐ ${state.todayStars} heute", highlighted = false)
        Spacer(Modifier.weight(1f))
        Text(
            state.baselineWpm?.let { "Gestern: ${Math.round(it)} W/Min." } ?: "Starttempo: 30 W/Min.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Pill(text: String, highlighted: Boolean) {
    Text(
        text,
        modifier = Modifier
            .background(
                if (highlighted) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(50),
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = if (highlighted) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
