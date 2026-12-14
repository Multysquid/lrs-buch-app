package de.lrs.buchapp.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.util.Log
import android.util.LruCache
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

sealed interface VoiceState {
    /** Natürliche Stimme noch nicht geladen, es wird die Systemstimme verwendet. */
    data object NotInstalled : VoiceState
    data class Downloading(val progress: Float) : VoiceState
    data object Installing : VoiceState
    data object Ready : VoiceState
    data class Failed(val message: String) : VoiceState
}

/**
 * Liest einzelne Wörter vor.
 *
 * Bevorzugt die Piper-Stimme „Thorsten“ (Hugging Face: rhasspy/piper-voices, de_DE-thorsten-medium),
 * die über sherpa-onnx komplett offline auf dem Gerät läuft. Solange sie nicht geladen ist,
 * wird die deutsche Android-Systemstimme benutzt.
 */
class WordSpeaker(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ttsDir = File(context.filesDir, "tts")
    private val modelDir = File(ttsDir, MODEL_NAME)
    private val lock = Mutex()
    private val cache = LruCache<String, FloatArray>(64)

    private val _state = MutableStateFlow<VoiceState>(if (isModelInstalled()) VoiceState.Ready else VoiceState.NotInstalled)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    private var offline: OfflineTts? = null
    private var sampleRate = 22_050
    private var track: AudioTrack? = null
    private var speakJob: Job? = null

    private var systemTts: TextToSpeech? = null
    private var systemReady = false

    private fun isModelInstalled() = File(modelDir, MODEL_NAME.removePrefix("vits-piper-") + ".onnx").exists() &&
        File(modelDir, "tokens.txt").exists()

    private fun ensureSystemTts() {
        if (systemTts != null) return
        systemTts = TextToSpeech(context) { status ->
            systemReady = status == TextToSpeech.SUCCESS
            if (systemReady) {
                systemTts?.language = Locale.GERMAN
                systemTts?.setSpeechRate(0.85f)
            }
        }
    }

    /** Für schnelle erste Wiedergabe schon beim Öffnen des Lesemodus aufrufen. */
    fun warmUp() {
        ensureSystemTts()
        if (_state.value == VoiceState.Ready) scope.launch { lock.withLock { loadOffline() } }
    }

    fun speak(rawWord: String) {
        val word = rawWord.trim()
        if (word.isEmpty()) return
        speakJob?.cancel()
        speakJob = scope.launch {
            val samples = if (_state.value == VoiceState.Ready) {
                runCatching { lock.withLock { synthesize(word) } }
                    .onFailure { Log.w(TAG, "Piper-Stimme fehlgeschlagen", it) }
                    .getOrNull()
            } else null
            if (samples != null) play(samples) else speakWithSystem(word)
        }
    }

    private fun speakWithSystem(word: String) {
        ensureSystemTts()
        if (systemReady) systemTts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "wort")
    }

    private fun loadOffline(): OfflineTts? {
        offline?.let { return it }
        if (!isModelInstalled()) return null
        val modelFile = File(modelDir, MODEL_NAME.removePrefix("vits-piper-") + ".onnx")
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = modelFile.absolutePath,
                    tokens = File(modelDir, "tokens.txt").absolutePath,
                    dataDir = File(modelDir, "espeak-ng-data").absolutePath,
                ),
                numThreads = 2,
            ),
        )
        return try {
            OfflineTts(config = config).also {
                offline = it
                sampleRate = it.sampleRate()
            }
        } catch (t: Throwable) {
            // z. B. fehlende native Bibliothek auf x86-Emulatoren
            Log.w(TAG, "Offline-Stimme konnte nicht geladen werden", t)
            _state.value = VoiceState.Failed("Die natürliche Stimme läuft auf diesem Gerät nicht. Es wird die Systemstimme verwendet.")
            null
        }
    }

    private fun synthesize(word: String): FloatArray? {
        cache.get(word)?.let { return it }
        val tts = loadOffline() ?: return null
        // Etwas langsamer sprechen, damit Kinder das Wort gut verstehen.
        val audio = tts.generate(text = word, sid = 0, speed = 0.9f)
        cache.put(word, audio.samples)
        return audio.samples
    }

    private fun play(samples: FloatArray) {
        track?.run { runCatching { stop() }; release() }
        val bytes = samples.size * 4
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bytes)
            .build()
        t.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
        t.play()
        track = t
    }

    /** Lädt die natürliche Stimme (ca. 67 MB) herunter und entpackt sie. */
    fun downloadVoice() {
        val current = _state.value
        if (current is VoiceState.Downloading || current == VoiceState.Installing || current == VoiceState.Ready) return
        scope.launch(Dispatchers.IO) {
            val tmp = File(context.cacheDir, "stimme.tar.bz2")
            try {
                _state.value = VoiceState.Downloading(0f)
                download(MODEL_URL, tmp)
                _state.value = VoiceState.Installing
                ttsDir.deleteRecursively()
                extract(tmp, ttsDir)
                _state.value = if (isModelInstalled()) VoiceState.Ready
                else VoiceState.Failed("Die Stimme war unvollständig. Bitte erneut versuchen.")
                if (_state.value == VoiceState.Ready) lock.withLock { loadOffline() }
            } catch (e: Exception) {
                Log.w(TAG, "Download fehlgeschlagen", e)
                ttsDir.deleteRecursively()
                _state.value = VoiceState.Failed("Download fehlgeschlagen. Bitte Internetverbindung prüfen.")
            } finally {
                tmp.delete()
            }
        }
    }

    private fun download(url: String, target: File) {
        var conn = URL(url).openConnection() as HttpURLConnection
        var redirects = 0
        while (conn.responseCode in 300..399 && redirects < 5) {
            val next = conn.getHeaderField("Location")
            conn.disconnect()
            conn = URL(URL(url), next).openConnection() as HttpURLConnection
            redirects++
        }
        if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: APPROX_SIZE
        conn.inputStream.use { input ->
            target.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                var lastReported = 0f
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    val p = (done.toFloat() / total).coerceIn(0f, 1f)
                    if (p - lastReported >= 0.01f) {
                        lastReported = p
                        _state.value = VoiceState.Downloading(p)
                    }
                }
            }
        }
        conn.disconnect()
    }

    private fun extract(archive: File, destRoot: File) {
        val root = destRoot.canonicalFile
        TarArchiveInputStream(BZip2CompressorInputStream(BufferedInputStream(archive.inputStream()))).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                val out = File(root, entry.name).canonicalFile
                // Schutz gegen Pfade außerhalb des Zielordners
                if (!out.path.startsWith(root.path + File.separator)) continue
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { tar.copyTo(it) }
                }
            }
        }
    }

    fun stop() {
        speakJob?.cancel()
        track?.run { runCatching { stop() } }
        systemTts?.stop()
    }

    companion object {
        private const val TAG = "WordSpeaker"
        const val MODEL_NAME = "vits-piper-de_DE-thorsten-medium"
        private const val MODEL_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/$MODEL_NAME.tar.bz2"
        private const val APPROX_SIZE = 67_214_254L
        const val APPROX_MB = 67
    }
}
