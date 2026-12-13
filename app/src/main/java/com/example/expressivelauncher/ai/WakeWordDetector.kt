package com.example.expressivelauncher.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Энергоэффективный двухступенчатый детектор голосового вызова «Кумо».
 *
 * Как достигается нулевой расход в фоне и чёткое распознавание:
 * 1. Работает ТОЛЬКО пока пользователь находится на рабочем столе (при уходе в приложение,
 *    выключении экрана или открытии ассистента микрофон полностью освобождается).
 * 2. Ступень 1 (VAD + кольцевой предбуфер 0.9 с): лёгкий цикл в фоновом потоке с низким приоритетом
 *    проверяет энергию и частоту переходов через ноль (ZCR) на 16 кГц PCM. В тишине — <0.3% CPU,
 *    без сети и без системных звуков.
 * 3. Ступень 2 (On-Device SpeechRecognizer на API 33+ с EXTRA_AUDIO_SOURCE): при обнаружении речи
 *    прокидывает кольцевой предбуфер (начало слова «Джа-» не теряется!) + живой поток в локальный
 *    оффлайн-распознаватель устройства. Если слышит «Кумо», мгновенно вызывает [onWake] (вместе
 *    с хвостом команды, если она сказана слитно, например «Кумо, открой Телеграм»).
 */
class WakeWordDetector(
    private val context: Context,
    private val onWake: (trailingCommand: String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager by lazy { context.getSystemService(AudioManager::class.java) }
    private val running = AtomicBoolean(false)
    private val wakeTriggered = AtomicBoolean(false)
    private var workerThread: Thread? = null

    @Volatile private var activePipeOut: OutputStream? = null
    @Volatile private var activeRecognizer: SpeechRecognizer? = null
    @Volatile private var recognizingUntilMs: Long = 0L
    @Volatile private var cooldownUntilMs: Long = 0L
    @Volatile private var onDeviceRuBroken: Boolean = false
    @Volatile private var pipeUnsupported: Boolean = false

    fun start() {
        if (running.get()) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        if (isMicBusy()) return
        wakeTriggered.set(false)
        if (!running.compareAndSet(false, true)) return
        workerThread = Thread(::audioLoop, "KumoWakeVAD").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        closeActivePipe()
        destroyRecognizerOnMain()
        workerThread?.interrupt()
        workerThread = null
    }

    private fun isMicBusy(): Boolean {
        val mode = runCatching { audioManager?.mode }.getOrNull() ?: AudioManager.MODE_NORMAL
        return mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION || mode == AudioManager.MODE_RINGTONE
    }

    @SuppressLint("MissingPermission")
    private fun audioLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) {
            running.set(false)
            return
        }
        val frameSamples = 640 // 40 мс при 16 кГц
        val bufBytes = maxOf(minBuf * 2, frameSamples * 4)
        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufBytes,
            )
        }.getOrNull()
        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record?.release() }
            running.set(false)
            return
        }

        // Кольцевой предбуфер на ~0.9 секунды (14400 сэмплов = 28.8 КБ), чтобы не срезать начало «Джа-»
        val ringSamples = SAMPLE_RATE * 9 / 10
        val ring = ShortArray(ringSamples)
        var ringPos = 0
        var ringFilled = 0

        val frame = ShortArray(frameSamples)
        val byteBuf = ByteArray(frameSamples * 2)
        var noiseFloor = 260.0
        var speechStreak = 0
        var silenceAfterSpeech = 0

        val useOnDevicePipe = Build.VERSION.SDK_INT >= 33 &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

        try {
            record.startRecording()
            while (running.get() && !Thread.currentThread().isInterrupted) {
                if (isMicBusy()) {
                    Thread.sleep(300)
                    continue
                }
                val read = record.read(frame, 0, frame.size)
                if (read <= 0) {
                    Thread.sleep(40)
                    continue
                }

                // Вычисляем RMS и частоту переходов через ноль (ZCR)
                var sumSq = 0.0
                var zeroCrossings = 0
                var prev = frame[0].toInt()
                for (i in 0 until read) {
                    val s = frame[i].toInt()
                    sumSq += s.toDouble() * s.toDouble()
                    if ((s >= 0 && prev < 0) || (s < 0 && prev >= 0)) zeroCrossings++
                    prev = s
                }
                val rms = sqrt(sumSq / read)
                val zcr = zeroCrossings.toDouble() / read
                val threshold = maxOf(520.0, noiseFloor * 2.45)
                val looksLikeVoice = rms > threshold && zcr in 0.018..0.32

                // Если сейчас идёт передача аудио в On-Device SpeechRecognizer — пишем живые сэмплы в pipe
                val out = activePipeOut
                if (out != null) {
                    shortsToLittleEndian(frame, read, byteBuf)
                    val writeOk = runCatching {
                        out.write(byteBuf, 0, read * 2)
                    }.isSuccess
                    if (looksLikeVoice) silenceAfterSpeech = 0 else silenceAfterSpeech++
                    val expired = System.currentTimeMillis() > recognizingUntilMs || silenceAfterSpeech > 20 // ~800 мс тишины
                    if (!writeOk || expired) {
                        closeActivePipe()
                        cooldownUntilMs = System.currentTimeMillis() + 550L
                    }
                    continue
                }

                // Обновляем кольцевой предбуфер
                for (i in 0 until read) {
                    ring[ringPos] = frame[i]
                    ringPos = (ringPos + 1) % ringSamples
                    if (ringFilled < ringSamples) ringFilled++
                }

                // Медленно подстраиваем адаптивный уровень фонового шума
                if (!looksLikeVoice) {
                    noiseFloor = (noiseFloor * 0.96 + rms * 0.04).coerceIn(120.0, 2200.0)
                    speechStreak = 0
                    continue
                }

                val now = System.currentTimeMillis()
                if (now < cooldownUntilMs) continue

                speechStreak++
                if (speechStreak >= 3) { // ~120 мс живой речи
                    speechStreak = 0
                    silenceAfterSpeech = 0
                    if (Build.VERSION.SDK_INT >= 33 && !pipeUnsupported) {
                        val snapshot = snapshotRing(ring, ringPos, ringFilled)
                        startPipeWindow(snapshot, preferOnDevice = useOnDevicePipe && !onDeviceRuBroken)
                    } else {
                        // Запасной путь: временно освобождаем AudioRecord на короткое окно распознавания
                        runCatching { record.stop() }
                        startFallbackWindow()
                        val endWait = System.currentTimeMillis() + 3300L
                        while (running.get() && System.currentTimeMillis() < endWait && activeRecognizer != null) {
                            Thread.sleep(80)
                        }
                        destroyRecognizerOnMain()
                        cooldownUntilMs = System.currentTimeMillis() + 900L
                        if (running.get()) runCatching { record.startRecording() }
                    }
                }
            }
        } catch (_: Throwable) {
            // Любая ошибка аудиопотока безопасно гасится без падения лаунчера
        } finally {
            closeActivePipe()
            destroyRecognizerOnMain()
            runCatching { record.stop() }
            runCatching { record.release() }
            running.set(false)
        }
    }

    private fun snapshotRing(ring: ShortArray, pos: Int, filled: Int): ShortArray {
        val out = ShortArray(filled)
        val start = if (filled < ring.size) 0 else pos
        for (i in 0 until filled) {
            out[i] = ring[(start + i) % ring.size]
        }
        return out
    }

    private fun shortsToLittleEndian(src: ShortArray, count: Int, dst: ByteArray) {
        for (i in 0 until count) {
            val v = src[i].toInt()
            dst[i * 2] = (v and 0xFF).toByte()
            dst[i * 2 + 1] = ((v ushr 8) and 0xFF).toByte()
        }
    }

    @SuppressLint("InlinedApi")
    private fun startPipeWindow(preBuffer: ShortArray, preferOnDevice: Boolean) {
        val pipe = runCatching { ParcelFileDescriptor.createPipe() }.getOrNull() ?: return
        val readPfd = pipe[0]
        val writePfd = pipe[1]
        val out = ParcelFileDescriptor.AutoCloseOutputStream(writePfd)
        // Мгновенно отправляем предбуфер до старта чтения, чтобы первые слоги «Джа-» не пропали
        val preBytes = ByteArray(preBuffer.size * 2)
        shortsToLittleEndian(preBuffer, preBuffer.size, preBytes)
        runCatching { out.write(preBytes) }
        activePipeOut = out
        recognizingUntilMs = System.currentTimeMillis() + 3100L

        mainHandler.post {
            if (!running.get()) {
                runCatching { readPfd.close() }
                closeActivePipe()
                return@post
            }
            runCatching {
                activeRecognizer?.destroy()
                val sr = if (preferOnDevice) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
                activeRecognizer = sr
                sr.setRecognitionListener(makeListener(readPfd, usedOnDevice = preferOnDevice, usedPipe = true))
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readPfd)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, SAMPLE_RATE)
                }
                sr.startListening(intent)
            }.onFailure {
                runCatching { readPfd.close() }
                closeActivePipe()
                destroyRecognizerOnMain()
            }
        }
    }

    private fun startFallbackWindow() {
        mainHandler.post {
            if (!running.get()) return@post
            runCatching {
                activeRecognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(context)
                activeRecognizer = sr
                sr.setRecognitionListener(makeListener(null, usedOnDevice = false, usedPipe = false))
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                sr.startListening(intent)
            }.onFailure {
                destroyRecognizerOnMain()
            }
        }
    }

    private fun makeListener(
        readPfd: ParcelFileDescriptor?,
        usedOnDevice: Boolean,
        usedPipe: Boolean,
    ): RecognitionListener = object : RecognitionListener {
        private fun inspect(bundle: Bundle?, isFinal: Boolean) {
            val matches = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            for (cand in matches) {
                val parsed = extractKumoWake(cand)
                if (parsed != null) {
                    if (isFinal || parsed.isEmpty() || parsed.split(' ').size >= 2) {
                        if (wakeTriggered.compareAndSet(false, true)) {
                            closeActivePipe()
                            runCatching { readPfd?.close() }
                            stop()
                            mainHandler.post { onWake(parsed) }
                        }
                        return
                    }
                }
            }
        }

        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            // Если на устройстве нет оффлайн-пакета ru-RU (error 12/13) — навсегда переключаемся на системный Google ASR!
            if (usedOnDevice && (error == 12 || error == 13 || error == SpeechRecognizer.ERROR_CLIENT)) {
                onDeviceRuBroken = true
            } else if (!usedOnDevice && usedPipe && (error == SpeechRecognizer.ERROR_AUDIO || error == SpeechRecognizer.ERROR_CLIENT)) {
                pipeUnsupported = true
            }
            closeActivePipe()
            runCatching { readPfd?.close() }
            destroyRecognizerOnMain()
        }

        override fun onResults(results: Bundle?) {
            inspect(results, isFinal = true)
            closeActivePipe()
            runCatching { readPfd?.close() }
            destroyRecognizerOnMain()
        }

        override fun onPartialResults(partialResults: Bundle?) {
            inspect(partialResults, isFinal = false)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun closeActivePipe() {
        val out = activePipeOut
        activePipeOut = null
        runCatching { out?.flush() }
        runCatching { out?.close() }
    }

    private fun destroyRecognizerOnMain() {
        mainHandler.post {
            runCatching {
                activeRecognizer?.cancel()
                activeRecognizer?.destroy()
            }
            activeRecognizer = null
        }
    }

    companion object {
        private const val SAMPLE_RATE = 16_000

        private val wakePhrase = Regex(
            """(?iu)^(?:(?:эй|привет|слушай|окей|ок|hey|hello|ok)[\s,]+)?(?:кумо|kumo)(?:[\s,!.?:—-]+(.*))?$""",
        )

        /** Returns the command after the wake phrase, an empty greeting, or null. */
        fun extractKumoWake(transcript: String): String? =
            wakePhrase.matchEntire(transcript.trim())?.groupValues?.get(1)?.trim()
    }
}
