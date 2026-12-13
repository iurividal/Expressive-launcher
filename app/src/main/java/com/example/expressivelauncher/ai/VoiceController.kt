package com.example.expressivelauncher.ai

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

data class TtsVoiceOption(
    val id: String,
    val label: String,
    val quality: Int,
)

/**
 * Управление голосовым вводом (SpeechRecognizer с реальным уровнем громкости RMS
 * и мгновенной авто-отправкой после паузы в речи) и выразительным озвучиванием ответов
 * (TextToSpeech с автовыбором лучшего нейросетевого мужского HD-голоса) для Кумо.
 */
class VoiceController(
    private val context: Context,
    private val onPartialText: (String) -> Unit,
    private val onFinalText: (String) -> Unit,
    private val onVoiceLevel: (Float) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onVoiceError: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var listening = false
    private var lastAppliedVoiceId: String? = null

    // Быстрый коммит фразы, как только пользователь перестал говорить (без циклических перезапусков и системных звуков)
    private var sessionToken = 0
    private var activeLocaleTag = "ru-RU"
    private var lastPartialText = ""
    private var sessionCommitted = false
    private var silenceStopRunnable: Runnable? = null
    private var forceCommitRunnable: Runnable? = null

    val isListening: Boolean get() = listening

    private fun cancelCommitTimers() {
        silenceStopRunnable?.let(mainHandler::removeCallbacks)
        forceCommitRunnable?.let(mainHandler::removeCallbacks)
        silenceStopRunnable = null
        forceCommitRunnable = null
    }

    private fun commitIfPending(token: Int, textOverride: String? = null) {
        if (token != sessionToken || sessionCommitted) return
        val text = (textOverride ?: lastPartialText).trim()
        sessionCommitted = true
        cancelCommitTimers()
        listening = false
        onVoiceLevel(0f)
        onListeningChanged(false)
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
        if (text.isNotEmpty()) {
            onFinalText(text)
        }
    }

    private fun scheduleSilenceCommit(token: Int, stopDelayMs: Long) {
        cancelCommitTimers()
        val stopRun = Runnable {
            if (token != sessionToken || sessionCommitted) return@Runnable
            // Просим распознаватель завершить фразу; если он задержится — отправим накопленный текст сами
            runCatching { recognizer?.stopListening() }
            val forceRun = Runnable {
                commitIfPending(token)
            }
            forceCommitRunnable = forceRun
            mainHandler.postDelayed(forceRun, 420L)
        }
        silenceStopRunnable = stopRun
        mainHandler.postDelayed(stopRun, stopDelayMs)
    }

    private fun ensureTts(onReady: (() -> Unit)? = null) {
        if (tts != null) {
            if (ttsReady) onReady?.invoke()
            return
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post { onSpeakingChanged(true) }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post { onSpeakingChanged(false) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post { onSpeakingChanged(false) }
                    }
                })
                mainHandler.post { onReady?.invoke() }
            }
        }
    }

    fun startListening(localeTag: String) {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            val isRu = localeTag.startsWith("ru", ignoreCase = true)
            onVoiceError(if (isRu) "Голосовой ввод недоступен на этом устройстве" else "Speech recognition is unavailable")
            return
        }
        mainHandler.post {
            activeLocaleTag = localeTag
            startRecognizerInternal(localeTag)
        }
    }

    private fun startRecognizerInternal(localeTag: String) {
        runCatching {
            cancelCommitTimers()
            val token = ++sessionToken
            lastPartialText = ""
            sessionCommitted = false

            recognizer?.cancel()
            recognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (token != sessionToken) return
                    listening = true
                    onListeningChanged(true)
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    if (token != sessionToken) return
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onVoiceLevel(norm)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    if (token != sessionToken || sessionCommitted) return
                    onVoiceLevel(0f)
                    if (lastPartialText.isNotEmpty()) {
                        cancelCommitTimers()
                        val forceRun = Runnable { commitIfPending(token) }
                        forceCommitRunnable = forceRun
                        mainHandler.postDelayed(forceRun, 450L)
                    }
                }

                override fun onError(error: Int) {
                    if (token != sessionToken || sessionCommitted) return
                    // Если пользователь уже сказал фразу, но ASR отдал таймаут/NO_MATCH — всё равно отправляем!
                    if (lastPartialText.isNotEmpty() && (
                            error == SpeechRecognizer.ERROR_NO_MATCH ||
                                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                                error == SpeechRecognizer.ERROR_CLIENT
                            )
                    ) {
                        commitIfPending(token)
                        return
                    }
                    // Тихо завершаем прослушивание без повторных перезапусков (чтобы не было повторных звуков микрофона)
                    cancelCommitTimers()
                    listening = false
                    onVoiceLevel(0f)
                    onListeningChanged(false)
                    runCatching {
                        recognizer?.cancel()
                        recognizer?.destroy()
                    }
                    recognizer = null
                    if (error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    ) return
                    val isRu = localeTag.startsWith("ru", ignoreCase = true)
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> if (isRu) "Ошибка микрофона" else "Microphone error"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            if (isRu) "Нет сети для распознавания речи" else "Network error during voice input"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            if (isRu) "Нет разрешения на микрофон" else "Microphone permission required"
                        else -> if (isRu) "Ошибка голосового ввода" else "Voice input error"
                    }
                    onVoiceError(msg)
                }

                override fun onResults(results: Bundle?) {
                    if (token != sessionToken || sessionCommitted) return
                    val finalText = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    commitIfPending(token, finalText.ifEmpty { lastPartialText })
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (token != sessionToken || sessionCommitted) return
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        lastPartialText = text
                        onPartialText(text)
                        // Как только пользователь начал говорить и замолчал на 1.15 сек — сразу отправляем!
                        scheduleSilenceCommit(token, stopDelayMs = 1150L)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                // Даём пользователю спокойно подумать перед началом речи, а после слов отправляем через 1.15 с
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 10000)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3500)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000)
            }
            listening = true
            onListeningChanged(true)
            sr.startListening(intent)
        }.onFailure {
            listening = false
            onListeningChanged(false)
            val isRu = localeTag.startsWith("ru", ignoreCase = true)
            onVoiceError(if (isRu) "Не удалось запустить распознавание речи" else "Could not start voice input")
        }
    }

    fun stopListening() {
        mainHandler.post {
            sessionToken++
            sessionCommitted = true
            lastPartialText = ""
            cancelCommitTimers()
            if (!listening && recognizer == null) return@post
            listening = false
            onVoiceLevel(0f)
            onListeningChanged(false)
            runCatching {
                recognizer?.cancel()
                recognizer?.destroy()
            }
            recognizer = null
        }
    }

    fun speak(text: String, preferredVoiceId: String = "") {
        val clean = cleanForSpeech(text)
        if (clean.isEmpty()) return
        ensureTts {
            val engine = tts ?: return@ensureTts
            val hasCyrillic = clean.any { it in '\u0400'..'\u04FF' }
            val locale = if (hasCyrillic) Locale.forLanguageTag("ru-RU") else Locale.US
            runCatching {
                val chosen = applyBestVoice(engine, locale, preferredVoiceId)
                // Нейросетевые HD-голоса (-network) звучат максимально красиво на чистых 1.0 / 1.0 без искажений!
                val isHd = chosen?.isNetworkConnectionRequired == true || (chosen?.quality ?: 0) >= Voice.QUALITY_HIGH
                engine.setSpeechRate(if (isHd) 1.02f else 1.04f)
                engine.setPitch(if (isHd) 1.0f else 0.96f)
                engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "kumo_${System.nanoTime()}")
            }
        }
    }

    private fun applyBestVoice(engine: TextToSpeech, locale: Locale, preferredVoiceId: String): Voice? {
        val online = isOnline(context)
        val cacheKey = "${locale.language}|$preferredVoiceId|$online"
        if (lastAppliedVoiceId == cacheKey) return runCatching { engine.voice }.getOrNull()
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val chosen = pickVoice(voices, locale, preferredVoiceId, online = online)
        if (chosen != null) {
            engine.voice = chosen
        } else {
            engine.language = locale
        }
        lastAppliedVoiceId = cacheKey
        return chosen
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        mainHandler.post { onSpeakingChanged(false) }
    }

    fun release() {
        mainHandler.post {
            cancelCommitTimers()
            sessionToken++
            runCatching { recognizer?.destroy() }
            recognizer = null
            runCatching { tts?.stop(); tts?.shutdown() }
            tts = null
            ttsReady = false
            lastAppliedVoiceId = null
        }
    }

    companion object {
        // Экранируем \} и \] явно — Android ICU Regex падает с PatternSyntaxException на неэкранированной '}'!
        private val MOOD_TAG_RX = Regex("""\[MOOD:\{[^}]*\}\]""")
        private val URL_RX = Regex("""https?://\S+""")
        private val MD_RX = Regex("""[*_`#~^|]+""")
        private val DOT_SEP_RX = Regex("""\s*·\s*""")
        private val MULTI_SPACE_RX = Regex("""\s+""")

        /** Очищает текст от markdown, тегов, эмодзи и технических символов для естественной речи. */
        fun cleanForSpeech(raw: String): String {
            return raw
                .replace(MOOD_TAG_RX, "")
                .replace(URL_RX, "")
                .replace(MD_RX, "")
                .replace("×", " на ")
                .replace(DOT_SEP_RX, ", ")
                .replace(MULTI_SPACE_RX, " ")
                .trim()
        }

        private fun isOnline(context: Context): Boolean = runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }.getOrDefault(true)

        /**
         * Выбирает самый естественный мужской голос (для Кумо — ОН).
         * В Google TTS на Pixel 9 реальные русские мужские голоса:
         * - `ru-ru-x-rud-network` / `ru-ru-x-rud-local` (Мужской 1 — бархатный, глубокий HD)
         * - `ru-ru-x-ruf-network` / `ru-ru-x-ruf-local` (Мужской 2 — живой, естественный HD)
         * Женские: `rue`, `ruc`, `rur`.
         * При наличии интернета «Авто» всегда выбирает нейросетевой HD-голос (`-network`),
         * а без интернета — локальный мужской голос.
         */
        fun pickVoice(
            voices: Collection<Voice>,
            locale: Locale,
            preferredId: String,
            online: Boolean = true,
        ): Voice? {
            if (preferredId.isNotBlank()) {
                voices.firstOrNull { it.name == preferredId }?.let { return it }
            }
            val langVoices = voices.filter { v ->
                v.locale?.language.equals(locale.language, ignoreCase = true) &&
                    !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) &&
                    (online || !v.isNetworkConnectionRequired)
            }
            if (langVoices.isEmpty()) return null
            return langVoices.maxByOrNull { scoreMaleVoice(it, locale.language.equals("ru", ignoreCase = true), online) }
        }

        private fun scoreMaleVoice(v: Voice, isRu: Boolean, online: Boolean): Int {
            val n = v.name.lowercase()
            var score = v.quality
            // Нейросетевые HD-голоса (-network) звучат в разы красивее локальных — даём им главный приоритет, если есть сеть
            val isNetworkHd = v.isNetworkConnectionRequired || n.contains("-network")
            if (online && isNetworkHd) score += 420
            else if (!online && isNetworkHd) score -= 900

            if (isRu) {
                when {
                    // В Google TTS оба голоса rud и ruf — мужские (очень красивые HD!)
                    n.contains("-rud-") -> score += 720
                    n.contains("-ruf-") -> score += 680
                    n.contains("male") || n.contains("pavel") || n.contains("dmitr") ||
                        n.contains("yuri") || n.contains("maxim") || n.contains("artem") || n.contains("ivan") -> score += 560
                    // Женские голоса Google TTS: rue, ruc, dfc, rur
                    n.contains("-rue-") || n.contains("-ruc-") || n.contains("-dfc-") || n.contains("-rur-") || n.contains("female") -> score -= 350
                    // Базовый ru-RU-language обычно женский старый движок
                    n == "ru-ru-language" -> score -= 300
                }
            } else {
                when {
                    n.contains("-tpd-") || n.contains("-iol-") || n.contains("-iom-") || n.contains("male") -> score += 550
                    n.contains("female") -> score -= 250
                }
            }
            return score
        }

        /** Загружает список доступных русских голосов устройства для выбора в настройках. */
        fun loadAvailableVoices(context: Context, isRu: Boolean, onLoaded: (List<TtsVoiceOption>) -> Unit) {
            var holder: TextToSpeech? = null
            holder = TextToSpeech(context.applicationContext) { status ->
                val list = if (status == TextToSpeech.SUCCESS) {
                    val targetLang = if (isRu) "ru" else "en"
                    runCatching { holder?.voices }.getOrNull().orEmpty()
                        .filter {
                            it.locale?.language.equals(targetLang, ignoreCase = true) &&
                                !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                        }
                        .sortedByDescending { scoreMaleVoice(it, isRu, online = true) }
                        .take(12)
                        .map { v -> TtsVoiceOption(v.name, friendlyVoiceLabel(v, isRu), v.quality) }
                } else emptyList()
                runCatching { holder?.shutdown() }
                Handler(Looper.getMainLooper()).post { onLoaded(list) }
            }
        }

        private fun friendlyVoiceLabel(v: Voice, isRu: Boolean): String {
            val n = v.name.lowercase()
            val net = if (v.isNetworkConnectionRequired || n.contains("-network")) {
                if (isRu) "HD сеть" else "HD online"
            } else {
                if (isRu) "Оффлайн" else "Offline"
            }
            val tag = when {
                n.contains("-rud-") -> if (isRu) "Мужской 1 (Кумо)" else "Male 1"
                n.contains("-ruf-") -> if (isRu) "Мужской 2" else "Male 2"
                n.contains("-rue-") -> if (isRu) "Женский 1" else "Female 1"
                n.contains("-ruc-") -> if (isRu) "Женский 2" else "Female 2"
                n.contains("-dfc-") -> if (isRu) "Женский 3" else "Female 3"
                n.contains("-rur-") -> if (isRu) "Женский 4" else "Female 4"
                n == "ru-ru-language" -> if (isRu) "Стандартный" else "Default"
                else -> n.removeSuffix("-network").removeSuffix("-local").substringAfterLast('#').substringAfterLast('-').uppercase()
            }
            return "$tag · $net"
        }

        /** Пробное воспроизведение выбранного голоса прямо из экрана настроек. */
        fun previewVoice(context: Context, sampleText: String, voiceId: String) {
            var holder: TextToSpeech? = null
            holder = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching {
                        val engine = holder ?: return@runCatching
                        val hasCyr = sampleText.any { it in '\u0400'..'\u04FF' }
                        val locale = if (hasCyr) Locale.forLanguageTag("ru-RU") else Locale.US
                        val online = isOnline(context)
                        val chosen = pickVoice(runCatching { engine.voices }.getOrNull().orEmpty(), locale, voiceId, online = online)
                        if (chosen != null) engine.voice = chosen else engine.language = locale
                        val isHd = chosen?.isNetworkConnectionRequired == true || (chosen?.quality ?: 0) >= Voice.QUALITY_HIGH
                        engine.setSpeechRate(if (isHd) 1.02f else 1.04f)
                        engine.setPitch(if (isHd) 1.0f else 0.96f)
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}
                            override fun onDone(utteranceId: String?) { runCatching { engine.shutdown() } }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) { runCatching { engine.shutdown() } }
                        })
                        engine.speak(cleanForSpeech(sampleText), TextToSpeech.QUEUE_FLUSH, null, "preview_${System.nanoTime()}")
                    }.onFailure {
                        runCatching { holder?.shutdown() }
                    }
                } else {
                    runCatching { holder?.shutdown() }
                }
            }
        }
    }
}
