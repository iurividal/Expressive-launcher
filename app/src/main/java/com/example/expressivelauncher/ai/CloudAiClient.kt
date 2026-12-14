package com.example.expressivelauncher.ai

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings as AndroidSettings
import com.example.expressivelauncher.BuildConfig
import com.example.expressivelauncher.data.AiProvider
import com.example.expressivelauncher.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.UUID

sealed interface CloudAiEvent {
    data class Emotion(val expression: MascotExpression) : CloudAiEvent
    data class Delta(val text: String) : CloudAiEvent
    data class ToolCall(val call: AiToolCall) : CloudAiEvent
    data class Done(
        val emotion: MascotExpression,
        val toolCalls: List<AiToolCall>,
        val model: String,
        val remainingNeurons: Int,
    ) : CloudAiEvent
    data class Error(val code: String, val message: String) : CloudAiEvent
}

data class AiEndpointConfig(
    val provider: AiProvider = AiProvider.CLOUDFLARE_FREE,
    val workerUrl: String = "",
    val apiBaseUrl: String = "",
    val apiKey: String = "",
    val apiModel: String = "",
) {
    companion object {
        fun fromSettings(s: Settings) = AiEndpointConfig(
            provider = s.aiProvider,
            workerUrl = s.aiWorkerUrl,
            apiBaseUrl = s.aiApiBaseUrl,
            apiKey = s.aiApiKey,
            apiModel = s.aiApiModel,
        )
    }
}

data class WorkerHealthInfo(
    val ok: Boolean,
    val latencyMs: Long,
    val providers: List<String> = emptyList(),
    val models: List<String> = emptyList(),
    val toolsCount: Int = 0,
    val remainingNeurons: Int = -1,
    val dailyCapNeurons: Int = 9200,
    val error: String? = null,
)

/**
 * Потоковый HTTP/SSE-клиент Кумо.
 * Поддерживает:
 * - Встроенный бесплатный Cloudflare Workers AI (без ключей и регистрации);
 * - Любой OpenAI-совместимый API (OpenAI, OpenRouter, DeepSeek, Groq, Mistral, Ollama, LM Studio);
 * - Google Gemini API;
 * - Anthropic Claude API.
 * Все провайдеры поддерживают Function Calling (50+ инструментов лаунчера), потоковый вывод и эмоции персонажа.
 */
object CloudAiClient {
    /**
     * Адрес Cloudflare Worker подставляется из локального (не входящего в git) `local.properties`
     * (`ai.worker.url=...`) или переменной окружения `EXPRESSIVE_AI_WORKER_URL`, чтобы в исходном коде
     * не хранились личные поддомены и адреса.
     */
    val DEFAULT_WORKER_URL: String
        get() = BuildConfig.AI_WORKER_URL.trim()

    @Volatile
    private var lastPrewarmMs: Long = 0L

    @Volatile
    private var cachedDeviceId: String = ""

    /**
     * Формирует стабильный анонимный SHA-256 идентификатор устройства (без персональных данных и без разрешений),
     * чтобы переключение VPN / смена IP не сбрасывали дневной лимит бесплатного пула.
     */
    @SuppressLint("HardwareIds")
    fun initDeviceId(context: Context) {
        if (cachedDeviceId.isNotEmpty()) return
        val appCtx = context.applicationContext
        val rawId = runCatching {
            AndroidSettings.Secure.getString(appCtx.contentResolver, AndroidSettings.Secure.ANDROID_ID)
        }.getOrNull()?.trim().orEmpty()
        val seed = if (rawId.length >= 8 && rawId != "9774d56d682e549c") {
            "el_aid_v1:$rawId"
        } else {
            val prefs = appCtx.getSharedPreferences("kumo_client_id", Context.MODE_PRIVATE)
            val saved = prefs.getString("anon_id", null)
            if (!saved.isNullOrBlank()) {
                saved
            } else {
                val created = "el_rnd_v1:${UUID.randomUUID()}"
                prefs.edit().putString("anon_id", created).apply()
                created
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        cachedDeviceId = digest.take(16).joinToString("") { "%02x".format(it) }
    }

    /** Фоновый прогрев DNS + TLS 1.3 при открытии Кумо — ускоряет первый ответ на 150–400 мс. */
    suspend fun prewarmConnection(config: AiEndpointConfig) = withContext(Dispatchers.IO) {
        if (config.provider != AiProvider.CLOUDFLARE_FREE) return@withContext
        val now = System.currentTimeMillis()
        if (now - lastPrewarmMs < 45_000L) return@withContext
        lastPrewarmMs = now
        val cleanBase = config.workerUrl.trim().trimEnd('/').ifEmpty { DEFAULT_WORKER_URL.trimEnd('/') }
        if (!cleanBase.startsWith("https://")) return@withContext
        runCatching {
            val conn = (URL("$cleanBase/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 4_000
                setRequestProperty("Connection", "keep-alive")
            }
            try {
                conn.responseCode
                conn.inputStream?.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        }
    }

    /** Живая проверка статуса встроенного Cloudflare Worker для вкладки «Подробнее». */
    suspend fun fetchWorkerHealth(config: AiEndpointConfig, isRu: Boolean): WorkerHealthInfo = withContext(Dispatchers.IO) {
        val cleanBase = config.workerUrl.trim().trimEnd('/').ifEmpty { DEFAULT_WORKER_URL.trimEnd('/') }
        if (cleanBase.isEmpty()) {
            return@withContext WorkerHealthInfo(
                ok = false,
                latencyMs = 0L,
                error = if (isRu) "URL Worker не настроен" else "Worker URL is not configured",
            )
        }
        val t0 = System.currentTimeMillis()
        runCatching {
            val conn = (URL("$cleanBase/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Connection", "keep-alive")
            }
            try {
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val ms = System.currentTimeMillis() - t0
                if (code !in 200..299) {
                    return@withContext WorkerHealthInfo(
                        ok = false,
                        latencyMs = ms,
                        error = if (isRu) "Сервер вернул код $code" else "Server returned HTTP $code",
                    )
                }
                val j = JSONObject(body)
                val providers = ArrayList<String>()
                j.optJSONArray("providers")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(providers::add)
                }
                val models = ArrayList<String>()
                j.optJSONArray("models")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(models::add)
                }
                if (models.isEmpty()) {
                    j.optString("tool_model").takeIf { it.isNotBlank() }?.let(models::add)
                }
                WorkerHealthInfo(
                    ok = j.optBoolean("ok", true),
                    latencyMs = ms,
                    providers = providers,
                    models = models,
                    toolsCount = j.optInt("tools", AiToolSchemas.validNames.size),
                    remainingNeurons = j.optInt("remaining_neurons", -1),
                    dailyCapNeurons = j.optInt("daily_cap_neurons", 9200),
                )
            } finally {
                conn.disconnect()
            }
        }.getOrElse { e ->
            WorkerHealthInfo(
                ok = false,
                latencyMs = System.currentTimeMillis() - t0,
                error = sanitizeErrorMessage(
                    if (isRu) "Нет ответа от сервера (${e.javaClass.simpleName})"
                    else "Server unreachable (${e.javaClass.simpleName})",
                ),
            )
        }
    }

    fun streamChat(
        config: AiEndpointConfig,
        messages: List<JSONObject>,
        launcherContext: JSONObject,
        locale: String,
        allowTools: Boolean = true,
        isRu: Boolean = true,
    ): Flow<CloudAiEvent> = flow {
        try {
            when (config.provider) {
                AiProvider.CLOUDFLARE_FREE -> streamCloudflareWorker(config, messages, launcherContext, locale, allowTools, isRu)
                AiProvider.OPENAI_COMPAT -> streamOpenAiCompat(config, messages, launcherContext, locale, allowTools, isRu)
                AiProvider.GEMINI -> streamGemini(config, messages, launcherContext, locale, allowTools, isRu)
                AiProvider.ANTHROPIC -> streamAnthropic(config, messages, launcherContext, locale, allowTools, isRu)
            }
        } catch (e: UnknownHostException) {
            emit(CloudAiEvent.Error("no_internet", if (isRu) "Нет подключения к интернету." else "No internet connection."))
        } catch (e: ConnectException) {
            emit(CloudAiEvent.Error("connect_failed", if (isRu) "Не удалось подключиться к серверу ИИ." else "Could not connect to AI server."))
        } catch (e: SocketTimeoutException) {
            emit(CloudAiEvent.Error("timeout", if (isRu) "ИИ слишком долго отвечает. Попробуйте ещё раз." else "AI response timed out."))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(
                CloudAiEvent.Error(
                    "network_error",
                    if (isRu) "Сетевая ошибка: ${e.localizedMessage ?: "неизвестно"}" else "Network error: ${e.localizedMessage ?: "unknown"}",
                ),
            )
        }
    }.flowOn(Dispatchers.IO)

    /** Проверка подключения для экрана настроек (возвращает пару ok + человекочитаемый статус). */
    suspend fun testConnection(config: AiEndpointConfig, isRu: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        var reply = ""
        var errMsg: String? = null
        var modelName = config.apiModel
        val testMsgs = listOf(JSONObject().put("role", "user").put("content", if (isRu) "Ответь одним словом: готов" else "Reply with one word: ready"))
        streamChat(config, testMsgs, JSONObject(), if (isRu) "ru" else "en", allowTools = false, isRu = isRu).collect { ev ->
            when (ev) {
                is CloudAiEvent.Delta -> reply += ev.text
                is CloudAiEvent.Done -> if (ev.model.isNotBlank()) modelName = ev.model
                is CloudAiEvent.Error -> errMsg = ev.message
                else -> Unit
            }
        }
        val ms = System.currentTimeMillis() - t0
        if (errMsg != null) {
            false to errMsg!!
        } else {
            val info = if (modelName.isNotBlank()) "$modelName · ${ms} мс" else "${ms} мс"
            true to (if (isRu) "Подключено ($info)" else "Connected ($info)")
        }
    }

    // ---------- 1. Встроенный бесплатный Cloudflare Worker ----------

    private suspend fun FlowCollector<CloudAiEvent>.streamCloudflareWorker(
        config: AiEndpointConfig,
        messages: List<JSONObject>,
        launcherContext: JSONObject,
        locale: String,
        allowTools: Boolean,
        isRu: Boolean,
    ) {
        val cleanBase = config.workerUrl.trim().trimEnd('/').ifEmpty { DEFAULT_WORKER_URL.trimEnd('/') }
        if (cleanBase.isEmpty()) {
            emit(
                CloudAiEvent.Error(
                    "missing_worker_url",
                    if (isRu) "Укажите URL своего Cloudflare Worker или выберите другого ИИ-провайдера в Настройках → Kumo."
                    else "Set your Cloudflare Worker URL or choose another AI provider in Settings → Kumo.",
                ),
            )
            return
        }
        if (!cleanBase.startsWith("https://") && !cleanBase.startsWith("http://localhost") && !cleanBase.startsWith("http://127.0.0.1")) {
            emit(CloudAiEvent.Error("invalid_url", if (isRu) "Укажите корректный HTTPS-адрес Worker" else "Please provide a valid HTTPS Worker URL"))
            return
        }
        val payload = JSONObject().apply {
            put("locale", locale)
            put("allowTools", allowTools)
            put("launcherContext", launcherContext)
            put("messages", JSONArray(messages))
        }
        val conn = openPost("$cleanBase/v1/chat", payload.toString()) {
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("X-App-Client", "expressive-launcher")
            setRequestProperty("X-App-Version", BuildConfig.VERSION_NAME)
            if (cachedDeviceId.isNotEmpty()) {
                setRequestProperty("X-Device-Id", cachedDeviceId)
            }
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                emit(httpError(conn, code, isRu))
                return
            }
            var currentEvent = ""
            var gotDone = false
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("event:") -> currentEvent = line.substring(6).trim()
                        line.startsWith("data:") -> {
                            val dataStr = line.substring(5).trim()
                            if (dataStr.isEmpty()) continue
                            val obj = runCatching { JSONObject(dataStr) }.getOrNull() ?: continue
                            when (currentEvent) {
                                "emotion" -> emit(CloudAiEvent.Emotion(parseExpression(obj)))
                                "delta" -> obj.optString("text", "").takeIf { it.isNotEmpty() }?.let { emit(CloudAiEvent.Delta(it)) }
                                "tool_call" -> parseToolCall(obj)?.let { emit(CloudAiEvent.ToolCall(it)) }
                                "done" -> {
                                    gotDone = true
                                    val expr = obj.optJSONObject("emotion")?.let(::parseExpression) ?: MascotExpression()
                                    val list = ArrayList<AiToolCall>()
                                    obj.optJSONArray("tool_calls")?.let { arr ->
                                        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let(::parseToolCall)?.let(list::add)
                                    }
                                    emit(CloudAiEvent.Done(expr, list, obj.optString("model", ""), obj.optInt("remaining_neurons", -1)))
                                }
                                "error" -> {
                                    emit(CloudAiEvent.Error(obj.optString("code", "stream_error"), obj.optString("message", if (isRu) "Сбой потока ответа" else "Stream error")))
                                    gotDone = true
                                }
                            }
                        }
                        line.isEmpty() -> currentEvent = ""
                    }
                }
            }
            if (!gotDone) emit(CloudAiEvent.Done(MascotExpression(), emptyList(), "", -1))
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    // ---------- 2. OpenAI-совместимый API (OpenAI, OpenRouter, DeepSeek, Groq, Mistral, Ollama) ----------

    private suspend fun FlowCollector<CloudAiEvent>.streamOpenAiCompat(
        config: AiEndpointConfig,
        messages: List<JSONObject>,
        launcherContext: JSONObject,
        locale: String,
        allowTools: Boolean,
        isRu: Boolean,
    ) {
        val base = config.apiBaseUrl.trim().trimEnd('/').ifEmpty { "https://api.openai.com/v1" }
        val model = config.apiModel.trim().ifEmpty { "gpt-4o-mini" }
        val key = config.apiKey.trim()
        val isLocal = isLocalEndpoint(base)
        if (!base.startsWith("https://") && !isLocal) {
            emit(CloudAiEvent.Error("invalid_url", if (isRu) "Для удалённого API требуется защищённый HTTPS-адрес" else "Remote API requires a secure HTTPS URL"))
            return
        }
        if (key.isEmpty() && !isLocal) {
            emit(CloudAiEvent.Error("missing_key", if (isRu) "Укажите API-ключ в настройках Kumo" else "Please set your API key in Kumo settings"))
            return
        }
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"

        val apiMsgs = JSONArray()
        apiMsgs.put(JSONObject().put("role", "system").put("content", AiToolSchemas.buildSystemPrompt(locale, launcherContext, allowTools)))
        for (m in messages) {
            val role = m.optString("role")
            when {
                role == "tool" -> apiMsgs.put(
                    JSONObject()
                        .put("role", "tool")
                        .put("tool_call_id", m.optString("tool_call_id", "call_0"))
                        .put("content", m.optString("content", "{}")),
                )
                role == "assistant" && m.has("tool_calls") -> {
                    val tcArr = m.optJSONArray("tool_calls") ?: JSONArray()
                    val norm = JSONArray()
                    for (i in 0 until tcArr.length()) {
                        val tc = tcArr.optJSONObject(i) ?: continue
                        norm.put(
                            JSONObject()
                                .put("id", tc.optString("id", "call_$i"))
                                .put("type", "function")
                                .put(
                                    "function",
                                    JSONObject()
                                        .put("name", tc.optString("name"))
                                        .put("arguments", tc.optString("arguments", "{}")),
                                ),
                        )
                    }
                    apiMsgs.put(JSONObject().put("role", "assistant").put("content", m.optString("content", "")).put("tool_calls", norm))
                }
                else -> apiMsgs.put(JSONObject().put("role", role).put("content", m.optString("content", "")))
            }
        }

        val body = JSONObject().apply {
            put("model", model)
            put("messages", apiMsgs)
            put("stream", true)
            put("temperature", if (allowTools) 0.15 else 0.6)
            put("max_tokens", 420)
            if (allowTools) put("tools", AiToolSchemas.openAiTools())
        }

        val conn = openPost(endpoint, body.toString()) {
            if (key.isNotEmpty()) setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("HTTP-Referer", "https://github.com/kotlalipopus/expressive-launcher")
            setRequestProperty("X-Title", "Expressive Launcher")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                emit(httpError(conn, code, isRu))
                return
            }
            val moodParser = ClientMoodParser()
            var emittedEmotion = false
            // Накапливаем потоковые tool_calls по индексу
            val tcId = HashMap<Int, String>()
            val tcName = HashMap<Int, String>()
            val tcArgs = HashMap<Int, StringBuilder>()
            val rawTextAll = StringBuilder()

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val dataStr = trimmed.substring(5).trim()
                    if (dataStr.isEmpty() || dataStr == "[DONE]") continue
                    val chunk = runCatching { JSONObject(dataStr) }.getOrNull() ?: continue
                    val delta = chunk.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta") ?: continue

                    val content = delta.optString("content", "")
                    if (content.isNotEmpty()) {
                        rawTextAll.append(content)
                        val (emo, text) = moodParser.push(content)
                        if (emo != null && !emittedEmotion) {
                            emittedEmotion = true
                            emit(CloudAiEvent.Emotion(emo))
                        }
                        if (text.isNotEmpty()) emit(CloudAiEvent.Delta(text))
                    }

                    val tcs = delta.optJSONArray("tool_calls")
                    if (tcs != null) {
                        for (i in 0 until tcs.length()) {
                            val item = tcs.optJSONObject(i) ?: continue
                            val idx = item.optInt("index", i)
                            item.optString("id", "").takeIf { it.isNotEmpty() }?.let { tcId[idx] = it }
                            item.optJSONObject("function")?.let { fn ->
                                fn.optString("name", "").takeIf { it.isNotEmpty() }?.let { tcName[idx] = (tcName[idx] ?: "") + it }
                                fn.optString("arguments", "").takeIf { it.isNotEmpty() }?.let {
                                    tcArgs.getOrPut(idx) { StringBuilder() }.append(it)
                                }
                            }
                        }
                    }
                }
            }

            val tail = moodParser.flush()
            if (tail.isNotEmpty()) emit(CloudAiEvent.Delta(tail))

            val calls = tcName.keys.sorted().mapNotNull { idx ->
                val name = tcName[idx]?.trim().orEmpty()
                if (name !in AiToolSchemas.validNames) return@mapNotNull null
                val argsObj = runCatching { JSONObject(tcArgs[idx]?.toString().orEmpty().ifBlank { "{}" }) }.getOrDefault(JSONObject())
                AiToolCall(tcId[idx] ?: "call_$idx", name, argsObj)
            }.toMutableList()
            if (calls.isEmpty() && allowTools && rawTextAll.isNotEmpty()) {
                calls += parseInlineBracketTools(rawTextAll.toString())
            }
            for (c in calls) emit(CloudAiEvent.ToolCall(c))
            val finalEmo = moodParser.emotion ?: if (calls.isNotEmpty()) {
                MascotExpression(MascotEmotion.FOCUSED, 0.72f, MascotGaze.UP, MascotGesture.NOD)
            } else MascotExpression()
            if (!emittedEmotion) emit(CloudAiEvent.Emotion(finalEmo))
            emit(CloudAiEvent.Done(finalEmo, calls, model, -1))
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    // ---------- 3. Google Gemini API ----------

    private suspend fun FlowCollector<CloudAiEvent>.streamGemini(
        config: AiEndpointConfig,
        messages: List<JSONObject>,
        launcherContext: JSONObject,
        locale: String,
        allowTools: Boolean,
        isRu: Boolean,
    ) {
        val key = config.apiKey.trim()
        if (key.isEmpty()) {
            emit(CloudAiEvent.Error("missing_key", if (isRu) "Укажите Gemini API-ключ в настройках" else "Please set your Gemini API key"))
            return
        }
        val base = config.apiBaseUrl.trim().trimEnd('/').ifEmpty { "https://generativelanguage.googleapis.com/v1beta" }
        val model = config.apiModel.trim().ifEmpty { "gemini-2.5-flash" }.removePrefix("models/")
        val endpoint = "$base/models/$model:streamGenerateContent?alt=sse&key=$key"

        val contents = JSONArray()
        for (m in messages) {
            val role = m.optString("role")
            when {
                role == "user" -> contents.put(
                    JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", m.optString("content", "")))),
                )
                role == "assistant" && m.has("tool_calls") -> {
                    val parts = JSONArray()
                    val tcs = m.optJSONArray("tool_calls") ?: JSONArray()
                    for (i in 0 until tcs.length()) {
                        val tc = tcs.optJSONObject(i) ?: continue
                        val args = runCatching { JSONObject(tc.optString("arguments", "{}")) }.getOrDefault(JSONObject())
                        parts.put(JSONObject().put("functionCall", JSONObject().put("name", tc.optString("name")).put("args", args)))
                    }
                    contents.put(JSONObject().put("role", "model").put("parts", parts))
                }
                role == "assistant" -> contents.put(
                    JSONObject().put("role", "model").put("parts", JSONArray().put(JSONObject().put("text", m.optString("content", "")))),
                )
                role == "tool" -> {
                    val respObj = runCatching { JSONObject(m.optString("content", "{}")) }.getOrDefault(JSONObject().put("result", m.optString("content")))
                    val fnResp = JSONObject().put("name", m.optString("name", "tool")).put("response", respObj)
                    contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("functionResponse", fnResp))))
                }
            }
        }

        val body = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", AiToolSchemas.buildSystemPrompt(locale, launcherContext, allowTools)))),
            )
            put("contents", contents)
            put("generationConfig", JSONObject().put("temperature", if (allowTools) 0.15 else 0.6).put("maxOutputTokens", 420))
            if (allowTools) put("tools", AiToolSchemas.geminiTools())
        }

        val conn = openPost(endpoint, body.toString()) {
            setRequestProperty("Accept", "text/event-stream")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                emit(httpError(conn, code, isRu))
                return
            }
            val moodParser = ClientMoodParser()
            var emittedEmotion = false
            val calls = ArrayList<AiToolCall>()
            var callSeq = 0
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val dataStr = trimmed.substring(5).trim()
                    if (dataStr.isEmpty() || dataStr == "[DONE]") continue
                    val chunk = runCatching { JSONObject(dataStr) }.getOrNull() ?: continue
                    val parts = chunk.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                    for (i in 0 until parts.length()) {
                        val part = parts.optJSONObject(i) ?: continue
                        val textChunk = part.optString("text", "")
                        if (textChunk.isNotEmpty()) {
                            val (emo, text) = moodParser.push(textChunk)
                            if (emo != null && !emittedEmotion) {
                                emittedEmotion = true
                                emit(CloudAiEvent.Emotion(emo))
                            }
                            if (text.isNotEmpty()) emit(CloudAiEvent.Delta(text))
                        }
                        part.optJSONObject("functionCall")?.let { fc ->
                            val name = fc.optString("name").trim()
                            if (name in AiToolSchemas.validNames) {
                                val args = fc.optJSONObject("args") ?: JSONObject()
                                val tc = AiToolCall("gem_${callSeq++}", name, args)
                                calls += tc
                                emit(CloudAiEvent.ToolCall(tc))
                            }
                        }
                    }
                }
            }
            val tail = moodParser.flush()
            if (tail.isNotEmpty()) emit(CloudAiEvent.Delta(tail))
            val finalEmo = moodParser.emotion ?: if (calls.isNotEmpty()) {
                MascotExpression(MascotEmotion.FOCUSED, 0.72f, MascotGaze.UP, MascotGesture.NOD)
            } else MascotExpression()
            if (!emittedEmotion) emit(CloudAiEvent.Emotion(finalEmo))
            emit(CloudAiEvent.Done(finalEmo, calls, model, -1))
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    // ---------- 4. Anthropic Claude API ----------

    private suspend fun FlowCollector<CloudAiEvent>.streamAnthropic(
        config: AiEndpointConfig,
        messages: List<JSONObject>,
        launcherContext: JSONObject,
        locale: String,
        allowTools: Boolean,
        isRu: Boolean,
    ) {
        val key = config.apiKey.trim()
        if (key.isEmpty()) {
            emit(CloudAiEvent.Error("missing_key", if (isRu) "Укажите Anthropic API-ключ в настройках" else "Please set your Anthropic API key"))
            return
        }
        val base = config.apiBaseUrl.trim().trimEnd('/').ifEmpty { "https://api.anthropic.com/v1" }
        val model = config.apiModel.trim().ifEmpty { "claude-sonnet-4-20250514" }
        val endpoint = if (base.endsWith("/messages")) base else "$base/messages"

        val apiMsgs = JSONArray()
        for (m in messages) {
            val role = m.optString("role")
            when {
                role == "user" -> apiMsgs.put(JSONObject().put("role", "user").put("content", m.optString("content", "")))
                role == "assistant" && m.has("tool_calls") -> {
                    val contentArr = JSONArray()
                    val t = m.optString("content", "")
                    if (t.isNotBlank()) contentArr.put(JSONObject().put("type", "text").put("text", t))
                    val tcs = m.optJSONArray("tool_calls") ?: JSONArray()
                    for (i in 0 until tcs.length()) {
                        val tc = tcs.optJSONObject(i) ?: continue
                        val input = runCatching { JSONObject(tc.optString("arguments", "{}")) }.getOrDefault(JSONObject())
                        contentArr.put(
                            JSONObject()
                                .put("type", "tool_use")
                                .put("id", tc.optString("id", "toolu_$i"))
                                .put("name", tc.optString("name"))
                                .put("input", input),
                        )
                    }
                    apiMsgs.put(JSONObject().put("role", "assistant").put("content", contentArr))
                }
                role == "assistant" -> apiMsgs.put(JSONObject().put("role", "assistant").put("content", m.optString("content", "")))
                role == "tool" -> {
                    val block = JSONObject()
                        .put("type", "tool_result")
                        .put("tool_use_id", m.optString("tool_call_id", "toolu_0"))
                        .put("content", m.optString("content", "{}"))
                    // Объединяем последовательные tool_result в одно сообщение user, как требует Anthropic API
                    val last = if (apiMsgs.length() > 0) apiMsgs.optJSONObject(apiMsgs.length() - 1) else null
                    val lastContent = last?.optJSONArray("content")
                    if (last != null && last.optString("role") == "user" && lastContent != null) {
                        lastContent.put(block)
                    } else {
                        apiMsgs.put(JSONObject().put("role", "user").put("content", JSONArray().put(block)))
                    }
                }
            }
        }

        val body = JSONObject().apply {
            put("model", model)
            put("max_tokens", 420)
            put("stream", true)
            put("system", AiToolSchemas.buildSystemPrompt(locale, launcherContext, allowTools))
            put("messages", apiMsgs)
            if (allowTools) put("tools", AiToolSchemas.anthropicTools())
        }

        val conn = openPost(endpoint, body.toString()) {
            setRequestProperty("x-api-key", key)
            setRequestProperty("anthropic-version", "2023-06-01")
            setRequestProperty("Accept", "text/event-stream")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                emit(httpError(conn, code, isRu))
                return
            }
            val moodParser = ClientMoodParser()
            var emittedEmotion = false
            val calls = ArrayList<AiToolCall>()
            var activeToolId: String? = null
            var activeToolName: String? = null
            val activeToolJson = StringBuilder()

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val dataStr = trimmed.substring(5).trim()
                    if (dataStr.isEmpty()) continue
                    val ev = runCatching { JSONObject(dataStr) }.getOrNull() ?: continue
                    when (ev.optString("type")) {
                        "content_block_start" -> {
                            val cb = ev.optJSONObject("content_block")
                            if (cb?.optString("type") == "tool_use") {
                                activeToolId = cb.optString("id", "toolu_${calls.size}")
                                activeToolName = cb.optString("name")
                                activeToolJson.clear()
                            }
                        }
                        "content_block_delta" -> {
                            val d = ev.optJSONObject("delta") ?: continue
                            when (d.optString("type")) {
                                "text_delta" -> {
                                    val txt = d.optString("text", "")
                                    if (txt.isNotEmpty()) {
                                        val (emo, clean) = moodParser.push(txt)
                                        if (emo != null && !emittedEmotion) {
                                            emittedEmotion = true
                                            emit(CloudAiEvent.Emotion(emo))
                                        }
                                        if (clean.isNotEmpty()) emit(CloudAiEvent.Delta(clean))
                                    }
                                }
                                "input_json_delta" -> activeToolJson.append(d.optString("partial_json", ""))
                            }
                        }
                        "content_block_stop" -> {
                            val name = activeToolName
                            if (name != null && name in AiToolSchemas.validNames) {
                                val args = runCatching { JSONObject(activeToolJson.toString().ifBlank { "{}" }) }.getOrDefault(JSONObject())
                                val tc = AiToolCall(activeToolId ?: "toolu_${calls.size}", name, args)
                                calls += tc
                                emit(CloudAiEvent.ToolCall(tc))
                            }
                            activeToolId = null
                            activeToolName = null
                            activeToolJson.clear()
                        }
                    }
                }
            }
            val tail = moodParser.flush()
            if (tail.isNotEmpty()) emit(CloudAiEvent.Delta(tail))
            val finalEmo = moodParser.emotion ?: if (calls.isNotEmpty()) {
                MascotExpression(MascotEmotion.FOCUSED, 0.72f, MascotGaze.UP, MascotGesture.NOD)
            } else MascotExpression()
            if (!emittedEmotion) emit(CloudAiEvent.Emotion(finalEmo))
            emit(CloudAiEvent.Done(finalEmo, calls, model, -1))
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    // ---------- Помощники HTTP и парсинга ----------

    private fun isLocalEndpoint(url: String): Boolean {
        val low = url.lowercase()
        return low.startsWith("http://127.") ||
            low.startsWith("http://localhost") ||
            low.startsWith("http://10.") ||
            low.startsWith("http://192.168.") ||
            Regex("^http://172\\.(1[6-9]|2\\d|3[0-1])\\.").containsMatchIn(low)
    }

    /** Маскирует потенциально попавшие в текст ошибки токены/ключи API перед показом пользователю. */
    private fun sanitizeErrorMessage(msg: String): String {
        return msg
            .replace(Regex("""(gsk_|sk-|AIza|mstrl_|AQ\.[A-Za-z0-9._-]+|Bearer\s+)[A-Za-z0-9._-]{8,}"""), "[REDACTED]")
            .take(180)
    }

    private fun openPost(url: String, jsonBody: String, headers: HttpURLConnection.() -> Unit): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 24_000
            doOutput = true
            doInput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Connection", "keep-alive")
            headers()
            outputStream.use { os ->
                os.write(jsonBody.toByteArray(Charsets.UTF_8))
                os.flush()
            }
        }
    }

    private fun httpError(conn: HttpURLConnection, code: Int, isRu: Boolean): CloudAiEvent.Error {
        val errBody = runCatching {
            (conn.errorStream ?: conn.inputStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull().orEmpty()
        val errJson = runCatching { JSONObject(errBody) }.getOrNull()
        val apiMsg = (errJson?.optJSONObject("error")?.optString("message")
            ?: errJson?.optString("message")?.takeIf { it.isNotBlank() })?.let(::sanitizeErrorMessage)
        val errCode = errJson?.optString("error").orEmpty().ifEmpty { "http_$code" }
        val localized = if (isRu) {
            errJson?.optString("message_ru").orEmpty().ifEmpty {
                when (code) {
                    401, 403 -> "Неверный API-ключ или нет доступа ($code)."
                    404 -> "Модель или адрес API не найдены (404)."
                    429 -> "Превышен лимит запросов (429). Попробуйте чуть позже."
                    503 -> "Сервис ИИ временно недоступен."
                    else -> apiMsg?.take(140) ?: "Ошибка API (код $code)."
                }
            }
        } else {
            errJson?.optString("message_en").orEmpty().ifEmpty {
                apiMsg?.take(140) ?: "AI server error (HTTP $code)."
            }
        }
        return CloudAiEvent.Error(errCode, sanitizeErrorMessage(localized))
    }

    private fun parseExpression(o: JSONObject): MascotExpression = MascotExpression(
        emotion = MascotEmotion.fromWire(o.optString("emotion")),
        intensity = o.optDouble("intensity", 0.65).toFloat().coerceIn(0.15f, 1f),
        gaze = MascotGaze.fromWire(o.optString("gaze")),
        gesture = MascotGesture.fromWire(o.optString("gesture")),
    )

    private fun parseToolCall(o: JSONObject): AiToolCall? {
        val name = o.optString("name").trim()
        if (name.isEmpty()) return null
        val id = o.optString("id").ifEmpty { "call_${System.nanoTime()}" }
        val args = o.optJSONObject("arguments") ?: runCatching { JSONObject(o.optString("arguments", "{}")) }.getOrDefault(JSONObject())
        return AiToolCall(id = id, name = name, arguments = args)
    }

    private fun parseInlineBracketTools(text: String): List<AiToolCall> {
        if (!text.contains("(")) return emptyList()
        val out = ArrayList<AiToolCall>()
        val rx = Regex("""([a-z_]+)\(([^)]*)\)""")
        var idx = 0
        for (m in rx.findAll(text)) {
            val name = m.groupValues[1]
            if (name !in AiToolSchemas.validNames) continue
            val args = JSONObject()
            val argRx = Regex("""([a-z_]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|(-?\d+(?:\.\d+)?)|(true|false))""", RegexOption.IGNORE_CASE)
            for (am in argRx.findAll(m.groupValues[2])) {
                val k = am.groupValues[1]
                when {
                    am.groupValues[2].isNotEmpty() -> args.put(k, am.groupValues[2])
                    am.groupValues[3].isNotEmpty() -> args.put(k, am.groupValues[3])
                    am.groupValues[4].isNotEmpty() -> {
                        val s = am.groupValues[4]
                        if (s.contains('.')) args.put(k, s.toDouble()) else args.put(k, s.toInt())
                    }
                    am.groupValues[5].isNotEmpty() -> args.put(k, am.groupValues[5].equals("true", ignoreCase = true))
                }
            }
            out += AiToolCall("call_inline_${idx++}", name, args)
        }
        return out
    }

    /** Клиентский потоковый парсер тега `[MOOD:{...}]` для сторонних API. */
    private class ClientMoodParser {
        private var resolved = false
        private val buf = StringBuilder()
        var emotion: MascotExpression? = null
            private set

        fun push(chunk: String): Pair<MascotExpression?, String> {
            if (resolved) return null to chunk
            buf.append(chunk)
            val trimmed = buf.toString().trimStart()
            if (trimmed.isEmpty()) return null to ""
            if (!"[MOOD:".startsWith(trimmed.take(6)) && !trimmed.startsWith("[MOOD:")) {
                resolved = true
                val out = buf.toString()
                buf.clear()
                return null to out
            }
            val closeIdx = trimmed.indexOf("}]")
            if (closeIdx != -1) {
                val jsonStr = trimmed.substring(6, closeIdx + 1)
                val parsed = runCatching { JSONObject(jsonStr) }.getOrNull()?.let(::parseExpression)
                emotion = parsed
                resolved = true
                val rest = trimmed.substring(closeIdx + 2).trimStart('\n', '\r', ' ')
                buf.clear()
                return parsed to rest
            }
            if (buf.length > 220) {
                resolved = true
                val out = buf.toString()
                buf.clear()
                return null to out
            }
            return null to ""
        }

        fun flush(): String {
            if (resolved || buf.isEmpty()) return ""
            resolved = true
            val out = buf.toString()
            buf.clear()
            return out
        }
    }
}
