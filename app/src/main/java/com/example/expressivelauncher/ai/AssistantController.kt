package com.example.expressivelauncher.ai

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.ui.home.HomeActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ChatRole { USER, ASSISTANT }

@Immutable
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val text: String,
    val cards: List<AiActionCard> = emptyList(),
    val confirmations: List<PendingConfirmation> = emptyList(),
    val emotion: MascotEmotion? = null,
    val streaming: Boolean = false,
    val isError: Boolean = false,
)

/**
 * Центральный контроллер состояния Kumo:
 * управляет диалогом, многошаговым выполнением AI Tools, эмоциями персонажа,
 * потоковым ответом Cloudflare Workers AI, голосовым вводом, TTS и отменой действий.
 */
@Stable
internal class AssistantController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val vm: LauncherViewModel,
    private val actions: HomeActions,
    private val host: AiHostBridge,
) {
    val undoManager = AiUndoManager()
    val executor = AiToolExecutor(context, vm, actions, host, undoManager)

    var open by mutableStateOf(false)
        private set
    var chatExpanded by mutableStateOf(false)
    var inputText by mutableStateOf("")
    var activity by mutableStateOf(MascotActivity.IDLE)
        private set
    var expression by mutableStateOf(MascotExpression())
        private set
    var voiceLevel by mutableFloatStateOf(0f)
        private set
    var isSpeaking by mutableStateOf(false)
        private set
    var ttsMuted by mutableStateOf(false)
    var messages by mutableStateOf<List<ChatMessage>>(emptyList())
        private set
    /** Сигнал для оверлея: нужно ли сразу запустить микрофон при открытии. */
    var autoListenRequestSeq by mutableIntStateOf(0)
        private set
    /** Микрофон уже запрошен при открытии (до фактического старта binder ASR), чтобы сразу показать «Слушаю...» без мигания «Ask AI...». */
    var listeningPending by mutableStateOf(false)
        private set
    /** Пользователь нажал на текстовое поле — не мешаем печатать автозапуском микрофона. */
    var userTypingFocused by mutableStateOf(false)
    /** Пользователь вручную поставил микрофон на паузу в текущем сеансе. */
    private var micManuallyPaused = false

    private var expressionSeq by mutableIntStateOf(0)
    private var pokeIndex = 0
    private var activeJob: Job? = null
    private var emotionDecayJob: Job? = null
    private var resumeListenJob: Job? = null
    private val apiHistory = ArrayList<JSONObject>()

    init {
        CloudAiClient.initDeviceId(context)
    }

    val voice = VoiceController(
        context = context,
        onPartialText = { partial -> inputText = partial },
        onFinalText = { finalText ->
            inputText = ""
            handleVoiceTranscript(finalText)
        },
        onVoiceLevel = { lvl -> voiceLevel = lvl },
        onListeningChanged = { listening ->
            listeningPending = false
            activity = if (listening) MascotActivity.LISTENING else if (activeJob?.isActive == true) MascotActivity.THINKING else MascotActivity.IDLE
            if (listening && expression.emotion == MascotEmotion.NEUTRAL) {
                setExpression(MascotEmotion.CURIOUS, 0.58f, MascotGaze.USER, MascotGesture.NONE, decayAfterMs = 2800L)
            }
        },
        onSpeakingChanged = { speaking ->
            isSpeaking = speaking
            if (speaking) {
                resumeListenJob?.cancel()
                activity = MascotActivity.SPEAKING
            } else {
                if (activity == MascotActivity.SPEAKING) {
                    activity = MascotActivity.IDLE
                }
                scheduleEmotionDecay(3400L)
                // После того как Кумо договорил — один раз мягко включаем микрофон для продолжения диалога
                schedulePostSpeakListen(420L)
            }
        },
        onVoiceError = { err ->
            setExpression(MascotEmotion.CONFUSED, 0.65f, MascotGaze.USER, MascotGesture.SHAKE)
            activity = MascotActivity.ERROR
            appendSystemError(err)
            scheduleIdleReset(2200L)
        },
    )

    private fun handleVoiceTranscript(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        val kumoTail = WakeWordDetector.extractKumoWake(text)
        if (kumoTail != null) {
            if (kumoTail.isEmpty()) {
                // Пользователь просто позвал «Кумо!» — живо откликаемся
                setExpression(MascotEmotion.HAPPY, 0.85f, MascotGaze.USER, MascotGesture.BOUNCE, decayAfterMs = 2400L)
                return
            }
            send(kumoTail, fromVoice = true)
            return
        }
        send(text, fromVoice = true)
    }

    private val isRu: Boolean
        get() = context.resources.configuration.locales[0].language.equals("ru", ignoreCase = true)

    fun openAssistant(
        autoListen: Boolean = vm.settings.value.aiAutoListenOnOpen,
        initialCommand: String? = null,
    ) {
        open = true
        micManuallyPaused = false
        userTypingFocused = false
        resumeListenJob?.cancel()
        // Заранее прогреваем TLS-соединение в фоне, чтобы первый ответ пришёл на 150–400 мс быстрее
        scope.launch {
            CloudAiClient.prewarmConnection(AiEndpointConfig.fromSettings(vm.settings.value))
        }
        // Без конкурирующего прыжка BOUNCE во время вылета — анимация появления идёт единой плавной дугой
        setExpression(MascotEmotion.NEUTRAL, 0.60f, MascotGaze.USER, MascotGesture.NONE, decayAfterMs = 0L)
        val cmd = initialCommand?.trim().orEmpty()
        if (cmd.isNotEmpty()) {
            listeningPending = false
            send(cmd, fromVoice = true)
        } else if (autoListen) {
            val hasMicPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.RECORD_AUDIO,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            listeningPending = hasMicPerm
            autoListenRequestSeq++
        } else {
            listeningPending = false
        }
    }

    fun clearListeningPending() {
        listeningPending = false
    }

    fun startVoiceListening() {
        listeningPending = false
        micManuallyPaused = false
        resumeListenJob?.cancel()
        if (!voice.isListening) {
            val tag = if (isRu) "ru-RU" else "en-US"
            voice.startListening(tag)
        }
    }

    fun stopVoiceListening(manualPause: Boolean = false) {
        listeningPending = false
        resumeListenJob?.cancel()
        if (manualPause) micManuallyPaused = true
        if (voice.isListening) voice.stopListening()
    }

    fun closeAssistant() {
        cancelGeneration()
        resumeListenJob?.cancel()
        emotionDecayJob?.cancel()
        listeningPending = false
        micManuallyPaused = false
        userTypingFocused = false
        voice.stopListening()
        voice.stopSpeaking()
        open = false
        chatExpanded = false
        activity = MascotActivity.IDLE
    }

    fun clearConversation() {
        cancelGeneration()
        voice.stopSpeaking()
        messages = emptyList()
        apiHistory.clear()
        setExpression(MascotEmotion.NEUTRAL, 0.5f, MascotGaze.USER, MascotGesture.NOD)
    }

    fun cancelGeneration() {
        activeJob?.cancel()
        activeJob = null
        if (activity == MascotActivity.THINKING) activity = MascotActivity.IDLE
        messages = messages.map { if (it.streaming) it.copy(streaming = false) else it }
    }

    fun toggleVoice() {
        if (voice.isListening || listeningPending) {
            stopVoiceListening(manualPause = true)
        } else {
            userTypingFocused = false
            startVoiceListening()
        }
    }

    fun toggleSpeakLast() {
        if (isSpeaking) {
            voice.stopSpeaking()
            return
        }
        val lastText = messages.lastOrNull { it.role == ChatRole.ASSISTANT && it.text.isNotBlank() }?.text ?: return
        voice.speak(lastText, vm.settings.value.aiVoiceName)
    }

    fun pokeMascot() {
        val reactions = listOf(
            Triple(MascotEmotion.HAPPY, MascotGesture.BOUNCE, 0.85f),
            Triple(MascotEmotion.SURPRISED, MascotGesture.WINK, 0.80f),
            Triple(MascotEmotion.EMBARRASSED, MascotGesture.TILT, 0.82f),
            Triple(MascotEmotion.EXCITED, MascotGesture.SPIN, 0.90f),
            Triple(MascotEmotion.IRONIC, MascotGesture.WINK, 0.75f),
        )
        val (emo, gest, intensity) = reactions[pokeIndex++ % reactions.size]
        setExpression(emo, intensity, MascotGaze.USER, gest)
    }

    fun send(rawText: String = inputText, fromVoice: Boolean = false) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        inputText = ""
        resumeListenJob?.cancel()
        cancelGeneration()
        voice.stopSpeaking()

        val userMsg = ChatMessage(role = ChatRole.USER, text = text)
        val assistantMsgId = UUID.randomUUID().toString()
        val assistantPlaceholder = ChatMessage(id = assistantMsgId, role = ChatRole.ASSISTANT, text = "", streaming = true)
        messages = messages + userMsg + assistantPlaceholder
        apiHistory += JSONObject().put("role", "user").put("content", text)
        trimApiHistory()

        activity = MascotActivity.THINKING
        setExpression(MascotEmotion.FOCUSED, 0.70f, MascotGaze.UP, MascotGesture.NONE)

        activeJob = scope.launch {
            runAgentLoop(assistantMsgId, shouldSpeak = fromVoice && vm.settings.value.aiVoiceAutoSpeak && !ttsMuted)
        }
    }

    fun confirmPending(messageId: String, pending: PendingConfirmation) {
        scope.launch {
            val res = executor.execute(pending.toolCall, confirmed = true)
            messages = messages.map { m ->
                if (m.id != messageId) m
                else m.copy(
                    confirmations = m.confirmations.filterNot { it.id == pending.id },
                    cards = if (res.card != null) m.cards + res.card else m.cards,
                )
            }
            if (res.ok) {
                activity = MascotActivity.SUCCESS
                setExpression(MascotEmotion.HAPPY, 0.85f, MascotGaze.USER, MascotGesture.CELEBRATE)
                scheduleIdleReset(1800L)
            } else {
                activity = MascotActivity.ERROR
                setExpression(MascotEmotion.SAD, 0.7f, MascotGaze.USER, MascotGesture.SHAKE)
                scheduleIdleReset(2000L)
            }
        }
    }

    fun rejectPending(messageId: String, pending: PendingConfirmation) {
        messages = messages.map { m ->
            if (m.id != messageId) m
            else m.copy(confirmations = m.confirmations.filterNot { it.id == pending.id })
        }
        setExpression(MascotEmotion.NEUTRAL, 0.55f, MascotGaze.USER, MascotGesture.NOD)
    }

    fun undoCard(messageId: String, card: AiActionCard) {
        val snapId = card.snapshotId ?: return
        val restored = undoManager.undoById(context, vm, snapId) ?: return
        messages = messages.map { m ->
            if (m.id != messageId) m
            else m.copy(
                cards = m.cards.map { c ->
                    if (c.id == card.id) c.copy(undone = true, subtitle = if (isRu) "Отменено" else "Undone") else c
                },
            )
        }
        setExpression(MascotEmotion.SURPRISED, 0.65f, MascotGaze.USER, MascotGesture.NOD)
        com.example.expressivelauncher.ui.components.LauncherToast.show(
            if (isRu) "Отменено: $restored" else "Undone: $restored",
        )
    }

    private suspend fun runAgentLoop(assistantMsgId: String, shouldSpeak: Boolean) {
        val endpointConfig = AiEndpointConfig.fromSettings(vm.settings.value)
        val locale = if (isRu) "ru" else "en"
        val collectedCards = ArrayList<AiActionCard>()
        val collectedConfirmations = ArrayList<PendingConfirmation>()
        var shouldCloseAfter = false
        var anyToolSucceeded = false
        var anyToolFailed = false
        var finalVisibleText = ""

        val maxRounds = 3
        var allowToolsThisRound = true
        for (round in 0 until maxRounds) {
            val roundText = StringBuilder()
            val roundToolCalls = ArrayList<AiToolCall>()
            var roundError: String? = null
            var roundEmotion: MascotExpression? = null

            CloudAiClient.streamChat(
                config = endpointConfig,
                messages = apiHistory.toList(),
                launcherContext = executor.buildCompactContext(),
                locale = locale,
                allowTools = allowToolsThisRound && round < maxRounds - 1,
                isRu = isRu,
            ).collect { ev ->
                when (ev) {
                    is CloudAiEvent.Emotion -> {
                        roundEmotion = ev.expression
                        setExpression(ev.expression.emotion, ev.expression.intensity, ev.expression.gaze, ev.expression.gesture)
                    }
                    is CloudAiEvent.Delta -> {
                        roundText.append(ev.text)
                        val combined = roundText.toString().trimStart()
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(
                                text = combined,
                                emotion = roundEmotion?.emotion ?: it.emotion,
                                streaming = true,
                            )
                        }
                    }
                    is CloudAiEvent.ToolCall -> {
                        roundToolCalls += ev.call
                    }
                    is CloudAiEvent.Done -> {
                        if (roundEmotion == null) {
                            roundEmotion = ev.emotion
                            setExpression(ev.emotion.emotion, ev.emotion.intensity, ev.emotion.gaze, ev.emotion.gesture)
                        }
                        if (roundToolCalls.isEmpty() && ev.toolCalls.isNotEmpty()) {
                            roundToolCalls += ev.toolCalls
                        }
                    }
                    is CloudAiEvent.Error -> {
                        roundError = ev.message
                    }
                }
            }

            if (roundError != null) {
                activity = MascotActivity.ERROR
                setExpression(MascotEmotion.SURPRISED, 0.78f, MascotGaze.USER, MascotGesture.SHAKE)
                updateAssistantMessage(assistantMsgId) {
                    it.copy(text = roundError!!, streaming = false, isError = true, cards = collectedCards.toList())
                }
                scheduleIdleReset(2600L)
                return
            }

            val textSoFar = roundText.toString().trim()
            if (roundToolCalls.isEmpty()) {
                finalVisibleText = textSoFar
                if (textSoFar.isNotEmpty()) {
                    apiHistory += JSONObject().put("role", "assistant").put("content", textSoFar)
                }
                break
            }

            // Записываем вызов инструментов в историю диалога
            val tcJsonArray = JSONArray()
            for (tc in roundToolCalls) {
                tcJsonArray.put(
                    JSONObject()
                        .put("id", tc.id)
                        .put("name", tc.name)
                        .put("arguments", tc.arguments.toString()),
                )
            }
            apiHistory += JSONObject()
                .put("role", "assistant")
                .put("content", textSoFar)
                .put("tool_calls", tcJsonArray)

            // Выполняем запрошенные инструменты локально (с защитным лимитом не более 8 за один ход)
            for (tc in roundToolCalls.take(8)) {
                val res = executor.execute(tc, confirmed = false)
                if (res.card != null) collectedCards += res.card
                if (res.confirmation != null) collectedConfirmations += res.confirmation
                if (res.ok) anyToolSucceeded = true else if (res.confirmation == null) anyToolFailed = true
                if (res.closeAssistantAfter) shouldCloseAfter = true
                apiHistory += JSONObject()
                    .put("role", "tool")
                    .put("tool_call_id", tc.id)
                    .put("name", tc.name)
                    .put("content", res.modelResult.toString())
            }
            trimApiHistory()

            updateAssistantMessage(assistantMsgId) {
                it.copy(
                    text = textSoFar,
                    cards = collectedCards.toList(),
                    confirmations = collectedConfirmations.toList(),
                    streaming = true,
                )
            }

            // Если инструмент запускает внешнее приложение или системный экран — не тратим лишний сетевой запрос
            if (shouldCloseAfter) {
                finalVisibleText = textSoFar.ifEmpty {
                    collectedCards.lastOrNull()?.title.orEmpty()
                }
                break
            }

            // Если запрос требовал подтверждения пользователем — ждём нажатия кнопки
            if (collectedConfirmations.isNotEmpty()) {
                finalVisibleText = textSoFar.ifEmpty {
                    if (isRu) "Подтвердите действие ниже." else "Please confirm the action below."
                }
                break
            }

            // Если в этом раунде были только изменяющие действия (а не поиск/чтение состояния),
            // сразу завершаем без второго лишнего сетевого запроса к ИИ — вдвое быстрее и экономит ~50% токенов!
            val readOnlyTools = setOf("search_apps", "list_widgets", "get_launcher_state", "get_device_info")
            val needsFollowupRead = roundToolCalls.any { tc ->
                tc.name in readOnlyTools ||
                    (tc.name == "manage_plugins" && tc.arguments.optString("action").equals("list", ignoreCase = true))
            }
            if (!needsFollowupRead && collectedCards.isNotEmpty()) {
                finalVisibleText = textSoFar.ifEmpty {
                    collectedCards.joinToString(" · ") { it.title }
                }
                break
            }
            if (!needsFollowupRead) {
                allowToolsThisRound = false
            }
        }

        // Финализируем сообщение и эмоциональное состояние персонажа
        val finalText = finalVisibleText.ifBlank {
            when {
                collectedCards.isNotEmpty() -> collectedCards.joinToString(" · ") { it.title }
                else -> if (isRu) "Готово!" else "Done!"
            }
        }
        updateAssistantMessage(assistantMsgId) {
            it.copy(
                text = finalText,
                cards = collectedCards.toList(),
                confirmations = collectedConfirmations.toList(),
                streaming = false,
            )
        }

        when {
            anyToolFailed && !anyToolSucceeded -> {
                activity = MascotActivity.ERROR
                setExpression(MascotEmotion.SAD, 0.72f, MascotGaze.USER, MascotGesture.SHAKE)
                scheduleIdleReset(2200L)
            }
            anyToolSucceeded -> {
                activity = MascotActivity.SUCCESS
                if (expression.emotion == MascotEmotion.FOCUSED || expression.emotion == MascotEmotion.NEUTRAL) {
                    setExpression(MascotEmotion.HAPPY, 0.84f, MascotGaze.USER, MascotGesture.CELEBRATE)
                }
                scheduleIdleReset(1800L)
            }
            else -> {
                activity = MascotActivity.IDLE
            }
        }

        if (shouldSpeak && finalText.isNotBlank() && !shouldCloseAfter) {
            voice.speak(finalText, vm.settings.value.aiVoiceName)
        } else if (!shouldCloseAfter) {
            scheduleEmotionDecay(3800L)
        }

        if (shouldCloseAfter) {
            delay(520L)
            closeAssistant()
        }
    }

    private fun appendSystemError(err: String) {
        messages = messages + ChatMessage(role = ChatRole.ASSISTANT, text = err, isError = true)
    }

    private fun updateAssistantMessage(id: String, transform: (ChatMessage) -> ChatMessage) {
        messages = messages.map { if (it.id == id) transform(it) else it }
    }

    private fun setExpression(
        emotion: MascotEmotion,
        intensity: Float,
        gaze: MascotGaze,
        gesture: MascotGesture,
        decayAfterMs: Long = 3800L,
    ) {
        expressionSeq++
        expression = MascotExpression(emotion, intensity, gaze, gesture, expressionSeq)
        if (emotion != MascotEmotion.NEUTRAL && decayAfterMs > 0L) {
            scheduleEmotionDecay(decayAfterMs)
        } else if (emotion == MascotEmotion.NEUTRAL) {
            emotionDecayJob?.cancel()
        }
    }

    /** Плавно возвращает персонаж в живую нейтральную анимацию, чтобы он никогда не замирал в застывшей позе. */
    private fun scheduleEmotionDecay(delayMs: Long) {
        emotionDecayJob?.cancel()
        emotionDecayJob = scope.launch {
            delay(delayMs)
            while (activity == MascotActivity.THINKING || isSpeaking) {
                delay(600L)
            }
            if (expression.emotion != MascotEmotion.NEUTRAL || expression.gesture != MascotGesture.NONE) {
                expressionSeq++
                expression = MascotExpression(MascotEmotion.NEUTRAL, 0.55f, MascotGaze.USER, MascotGesture.NONE, expressionSeq)
            }
        }
    }

    private fun scheduleIdleReset(delayMs: Long) {
        scope.launch {
            delay(delayMs)
            if (activity == MascotActivity.SUCCESS || activity == MascotActivity.ERROR) {
                activity = MascotActivity.IDLE
            }
            scheduleEmotionDecay(1800L)
        }
    }

    /** Однократно включает микрофон после завершения озвучки TTS (без бесконечных перезапусков). */
    private fun schedulePostSpeakListen(delayMs: Long) {
        resumeListenJob?.cancel()
        if (!open || userTypingFocused || micManuallyPaused || !vm.settings.value.aiAutoListenOnOpen) return
        resumeListenJob = scope.launch {
            delay(delayMs)
            if (!open || userTypingFocused || micManuallyPaused || isSpeaking || activeJob?.isActive == true || voice.isListening) {
                return@launch
            }
            val hasMicPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.RECORD_AUDIO,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasMicPerm) {
                startVoiceListening()
            }
        }
    }

    private fun trimApiHistory() {
        while (apiHistory.size > 8) apiHistory.removeAt(0)
    }

    fun release() {
        cancelGeneration()
        resumeListenJob?.cancel()
        emotionDecayJob?.cancel()
        voice.release()
    }
}
