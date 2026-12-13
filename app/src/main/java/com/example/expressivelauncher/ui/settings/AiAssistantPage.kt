@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.expressivelauncher.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as SysSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.ai.AiEndpointConfig
import com.example.expressivelauncher.ai.AiToolSchemas
import com.example.expressivelauncher.ai.CloudAiClient
import com.example.expressivelauncher.ai.WorkerHealthInfo
import com.example.expressivelauncher.ai.MascotActivity
import com.example.expressivelauncher.ai.MascotEmotion
import com.example.expressivelauncher.ai.MascotExpression
import com.example.expressivelauncher.ai.MascotGaze
import com.example.expressivelauncher.ai.MascotGesture
import com.example.expressivelauncher.ai.TtsVoiceOption
import com.example.expressivelauncher.ai.VoiceController
import com.example.expressivelauncher.data.AiButtonPlacement
import com.example.expressivelauncher.data.AiCharacterStyle
import com.example.expressivelauncher.data.AiProvider
import com.example.expressivelauncher.data.Settings
import com.example.expressivelauncher.ui.assistant.MascotCharacter
import kotlinx.coroutines.launch

private data class ApiQuickPreset(
    val title: String,
    val provider: AiProvider,
    val baseUrl: String,
    val model: String,
)

private val API_PRESETS = listOf(
    ApiQuickPreset("Groq (бесплатно)", AiProvider.OPENAI_COMPAT, "https://api.groq.com/openai/v1", "qwen/qwen3.8-27b"),
    ApiQuickPreset("Cerebras (1M/день)", AiProvider.OPENAI_COMPAT, "https://api.cerebras.ai/v1", "llama-3.3-70b"),
    ApiQuickPreset("Gemini (бесплатно)", AiProvider.GEMINI, "https://generativelanguage.googleapis.com/v1beta", "gemini-3.5-flash-lite"),
    ApiQuickPreset("OpenRouter", AiProvider.OPENAI_COMPAT, "https://openrouter.ai/api/v1", "google/gemini-2.5-flash"),
    ApiQuickPreset("Mistral", AiProvider.OPENAI_COMPAT, "https://api.mistral.ai/v1", "mistral-small-latest"),
    ApiQuickPreset("DeepSeek", AiProvider.OPENAI_COMPAT, "https://api.deepseek.com/v1", "deepseek-chat"),
    ApiQuickPreset("OpenAI", AiProvider.OPENAI_COMPAT, "https://api.openai.com/v1", "gpt-4o-mini"),
    ApiQuickPreset("Claude", AiProvider.ANTHROPIC, "https://api.anthropic.com/v1", "claude-sonnet-4-20250514"),
    ApiQuickPreset("Ollama", AiProvider.OPENAI_COMPAT, "http://127.0.0.1:11434/v1", "qwen2.5:7b"),
)

@Composable
internal fun AiAssistantPage(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsState()
    val isRu = context.resources.configuration.locales[0].language.equals("ru", ignoreCase = true)
    fun upd(f: (Settings) -> Settings) = vm.updateSettings(f)

    // Запрашиваем доступ к микрофону, если пользователь включает голосовой вызов «Кумо»
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            upd { it.copy(aiWakeWordEnabled = true) }
        } else {
            com.example.expressivelauncher.ui.components.LauncherToast.show(context.getString(R.string.ai_mic_denied))
        }
    }

    // Загружаем доступные голоса TTS устройства
    var voiceOptions by remember { mutableStateOf<List<TtsVoiceOption>>(emptyList()) }
    LaunchedEffect(isRu) {
        VoiceController.loadAvailableVoices(context, isRu) { voiceOptions = it }
    }

    // Живое превью персонажа: можно нажать, чтобы увидеть разные эмоции (через 3.5 сек мягко возвращается в спокойную анимацию)
    var demoIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(demoIdx) {
        if (demoIdx != 0) {
            kotlinx.coroutines.delay(3500L)
            demoIdx = 0
        }
    }
    val demoEmotions = remember {
        listOf(
            Triple(MascotEmotion.NEUTRAL, MascotGesture.NONE, 0.6f),
            Triple(MascotEmotion.HAPPY, MascotGesture.BOUNCE, 0.85f),
            Triple(MascotEmotion.EXCITED, MascotGesture.CELEBRATE, 0.92f),
            Triple(MascotEmotion.CURIOUS, MascotGesture.TILT, 0.78f),
            Triple(MascotEmotion.SURPRISED, MascotGesture.WINK, 0.85f),
            Triple(MascotEmotion.EMBARRASSED, MascotGesture.TILT, 0.86f),
            Triple(MascotEmotion.IRONIC, MascotGesture.WINK, 0.75f),
            Triple(MascotEmotion.ANGRY, MascotGesture.SHAKE, 0.82f),
            Triple(MascotEmotion.SLEEPY, MascotGesture.YAWN, 0.80f),
        )
    }
    val (emo, gest, intensity) = demoEmotions[demoIdx % demoEmotions.size]

    var selectedTab by remember { mutableIntStateOf(0) }
    AiSettingsTabBar(
        selectedTab = selectedTab,
        onSelect = { selectedTab = it },
    )

    AnimatedContent(
        targetState = selectedTab,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
        label = "aiSettingsTab",
    ) { tab ->
        Column(modifier = Modifier.fillMaxWidth()) {
            if (tab == 1) {
                AiDetailsTab(settings = s, isRu = isRu)
                return@Column
            }

            SettingsSection(stringResource(R.string.preview)) {
        GroupItem(onClick = { demoIdx++ }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MascotCharacter(
                    expression = MascotExpression(emo, intensity, MascotGaze.USER, gest, seq = demoIdx),
                    activity = MascotActivity.IDLE,
                    size = 96.dp,
                    style = s.aiCharacterStyle,
                    compact = false,
                    animateIdle = true,
                    onPoke = { demoIdx++ },
                )
                Text(
                    text = stringResource(R.string.ai_preview_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    SettingsSection(stringResource(R.string.ai_title)) {
        ToggleItem(
            Icons.Rounded.AutoAwesome,
            stringResource(R.string.ai_enable),
            stringResource(R.string.ai_enable_hint),
            s.aiAssistantEnabled,
        ) { v -> upd { it.copy(aiAssistantEnabled = v) } }

        ChoiceItem(
            Icons.Rounded.Palette,
            stringResource(R.string.ai_character_style),
            null,
            listOf(
                AiCharacterStyle.CLASSIC_BLUE to stringResource(R.string.ai_style_blue),
                AiCharacterStyle.DYNAMIC to stringResource(R.string.ai_style_dynamic),
            ),
            s.aiCharacterStyle,
        ) { v -> upd { it.copy(aiCharacterStyle = v) } }

        ChoiceItem(
            Icons.Rounded.Place,
            stringResource(R.string.ai_button_placement),
            null,
            listOf(
                AiButtonPlacement.SEARCH_BAR to stringResource(R.string.ai_btn_search_bar),
                AiButtonPlacement.FLOATING_CORNER to stringResource(R.string.ai_btn_floating),
                AiButtonPlacement.PAGE_INDICATOR to stringResource(R.string.ai_btn_indicator),
                AiButtonPlacement.HIDDEN to stringResource(R.string.ai_btn_hidden),
            ),
            s.aiButtonPlacement,
        ) { v -> upd { it.copy(aiButtonPlacement = v) } }
    }

    SettingsSection(stringResource(R.string.ai_voice_section)) {
        ToggleItem(
            Icons.Rounded.Mic,
            stringResource(R.string.ai_auto_listen),
            stringResource(R.string.ai_auto_listen_hint),
            s.aiAutoListenOnOpen,
        ) { v -> upd { it.copy(aiAutoListenOnOpen = v) } }

        ToggleItem(
            Icons.Rounded.Hearing,
            stringResource(R.string.ai_wake_word),
            stringResource(R.string.ai_wake_word_hint),
            s.aiWakeWordEnabled,
        ) { v ->
            if (v && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                upd { it.copy(aiWakeWordEnabled = v) }
            }
        }

        ActionItem(
            icon = Icons.Rounded.AutoAwesome,
            title = stringResource(R.string.ai_system_assist),
            subtitle = stringResource(R.string.ai_system_assist_hint),
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(SysSettings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.onFailure {
                    runCatching {
                        context.startActivity(
                            Intent(SysSettings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            },
        )

        ToggleItem(
            Icons.Rounded.RecordVoiceOver,
            stringResource(R.string.ai_voice_speak),
            stringResource(R.string.ai_voice_speak_hint),
            s.aiVoiceAutoSpeak,
        ) { v -> upd { it.copy(aiVoiceAutoSpeak = v) } }

        val voiceChoices = remember(voiceOptions) {
            listOf("" to context.getString(R.string.ai_tts_voice_auto)) + voiceOptions.map { it.id to it.label }
        }
        ChoiceItem(
            Icons.Rounded.GraphicEq,
            stringResource(R.string.ai_tts_voice),
            null,
            voiceChoices,
            s.aiVoiceName,
        ) { v -> upd { it.copy(aiVoiceName = v) } }

        GroupItem {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val sample = stringResource(R.string.ai_tts_test_sample)
                OutlinedButton(
                    onClick = { VoiceController.previewVoice(context, sample, s.aiVoiceName) },
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.ai_tts_test),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }

    // Раздел подключения любых других ИИ по API
    SettingsSection(stringResource(R.string.ai_provider_section)) {
        ChoiceItem(
            Icons.Rounded.Hub,
            stringResource(R.string.ai_provider_label),
            null,
            listOf(
                AiProvider.CLOUDFLARE_FREE to stringResource(R.string.ai_provider_cloudflare),
                AiProvider.OPENAI_COMPAT to stringResource(R.string.ai_provider_openai),
                AiProvider.GEMINI to stringResource(R.string.ai_provider_gemini),
                AiProvider.ANTHROPIC to stringResource(R.string.ai_provider_anthropic),
            ),
            s.aiProvider,
        ) { v -> upd { it.copy(aiProvider = v) } }

        var showKey by remember { mutableStateOf(false) }
        var testing by remember { mutableStateOf(false) }
        var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

        if (s.aiProvider == AiProvider.CLOUDFLARE_FREE) {
            GroupItem {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.ai_worker_url), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.ai_worker_url_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = s.aiWorkerUrl,
                        onValueChange = { v -> upd { it.copy(aiWorkerUrl = v.trim()) } },
                        placeholder = { Text("https://expressive-ai.example.workers.dev") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            GroupItem {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.ai_presets_label), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (preset in API_PRESETS) {
                            AssistChip(
                                onClick = {
                                    testResult = null
                                    upd {
                                        it.copy(
                                            aiProvider = preset.provider,
                                            aiApiBaseUrl = preset.baseUrl,
                                            aiApiModel = preset.model,
                                        )
                                    }
                                },
                                label = { Text(preset.title) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = s.aiApiBaseUrl,
                        onValueChange = { v -> testResult = null; upd { it.copy(aiApiBaseUrl = v.trim()) } },
                        label = { Text(stringResource(R.string.ai_api_base_url)) },
                        placeholder = {
                            Text(
                                when (s.aiProvider) {
                                    AiProvider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta"
                                    AiProvider.ANTHROPIC -> "https://api.anthropic.com/v1"
                                    else -> "https://api.openai.com/v1"
                                },
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = s.aiApiModel,
                        onValueChange = { v -> testResult = null; upd { it.copy(aiApiModel = v.trim()) } },
                        label = { Text(stringResource(R.string.ai_api_model)) },
                        placeholder = {
                            Text(
                                when (s.aiProvider) {
                                    AiProvider.GEMINI -> "gemini-2.5-flash"
                                    AiProvider.ANTHROPIC -> "claude-sonnet-4-20250514"
                                    else -> "gpt-4o-mini"
                                },
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = s.aiApiKey,
                        onValueChange = { v -> testResult = null; upd { it.copy(aiApiKey = v.trim()) } },
                        label = { Text(stringResource(R.string.ai_api_key)) },
                        supportingText = { Text(stringResource(R.string.ai_api_key_hint)) },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            enabled = !testing,
                            onClick = {
                                testing = true
                                testResult = null
                                scope.launch {
                                    testResult = CloudAiClient.testConnection(AiEndpointConfig.fromSettings(s), isRu)
                                    testing = false
                                }
                            },
                        ) {
                            if (testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Text(stringResource(R.string.ai_testing_connection), modifier = Modifier.padding(start = 8.dp))
                            } else {
                                Text(stringResource(R.string.ai_test_connection))
                            }
                        }
                        testResult?.let { (ok, msg) ->
                            Icon(
                                if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                null,
                                tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }

    SettingsSection(stringResource(R.string.ai_privacy_section)) {
        ToggleItem(
            Icons.Rounded.PrivacyTip,
            stringResource(R.string.ai_share_apps),
            stringResource(R.string.ai_share_apps_hint),
            s.aiShareAppList,
        ) { v -> upd { it.copy(aiShareAppList = v) } }

        GroupItem {
            Column(Modifier.padding(12.dp)) {
                InfoCard(Icons.Rounded.Cloud, stringResource(R.string.ai_cloud_info))
            }
        }
    }
        }
    }
}

@Composable
private fun AiSettingsTabBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 8.dp)
            .clip(CircleShape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.92f))
            .border(0.75.dp, cs.outlineVariant.copy(alpha = 0.35f), CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val tabs = listOf(
            Icons.Rounded.Tune to stringResource(R.string.ai_tab_settings),
            Icons.Rounded.Info to stringResource(R.string.ai_tab_details),
        )
        tabs.forEachIndexed { index, (icon, label) ->
            val active = selectedTab == index
            val bg by animateColorAsState(
                targetValue = if (active) cs.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                animationSpec = tween(180),
                label = "aiTabBg",
            )
            val fg by animateColorAsState(
                targetValue = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant,
                animationSpec = tween(180),
                label = "aiTabFg",
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                )
            }
        }
    }
}

@Composable
private fun AiDetailsTab(
    settings: Settings,
    isRu: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var health by remember { mutableStateOf<WorkerHealthInfo?>(null) }
    var loadingHealth by remember { mutableStateOf(false) }

    fun refreshHealth() {
        loadingHealth = true
        scope.launch {
            health = CloudAiClient.fetchWorkerHealth(AiEndpointConfig.fromSettings(settings), isRu)
            loadingHealth = false
        }
    }

    LaunchedEffect(settings.aiProvider, settings.aiWorkerUrl) {
        if (settings.aiProvider == AiProvider.CLOUDFLARE_FREE) {
            refreshHealth()
        }
    }

    val h = health
    val isCustomApi = settings.aiProvider != AiProvider.CLOUDFLARE_FREE
    val isOnline = isCustomApi || h?.ok == true

    // 1. Красивая hero-карточка статуса и ключевых метрик
    SettingsSection(stringResource(R.string.ai_details_status_section)) {
        GroupItem {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MascotCharacter(
                        expression = MascotExpression(
                            if (isOnline) MascotEmotion.HAPPY else MascotEmotion.CURIOUS,
                            0.65f,
                            MascotGaze.USER,
                            MascotGesture.NONE,
                        ),
                        activity = MascotActivity.IDLE,
                        size = 46.dp,
                        style = settings.aiCharacterStyle,
                        compact = true,
                        animateIdle = true,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (isRu) "Кумо · Expressive AI" else "Kumo · Expressive AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val dotColor = when {
                                loadingHealth -> cs.outline
                                isOnline -> androidx.compose.ui.graphics.Color(0xFF34C759)
                                else -> cs.error
                            }
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Text(
                                text = when {
                                    isCustomApi ->
                                        if (isRu) "Свой API (${settings.aiProvider.name})" else "Custom API (${settings.aiProvider.name})"
                                    loadingHealth -> stringResource(R.string.ai_details_checking)
                                    h?.ok == true ->
                                        if (isRu) "Облако онлайн · ${h.latencyMs} мс" else "Cloud online · ${h.latencyMs} ms"
                                    h != null -> h.error ?: if (isRu) "Недоступно" else "Unavailable"
                                    else -> if (isRu) "Ожидание проверки" else "Ready"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                    if (!isCustomApi) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(cs.secondaryContainer.copy(alpha = 0.85f))
                                .clickable(enabled = !loadingHealth) { refreshHealth() },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (loadingHealth) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = cs.onSecondaryContainer,
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.ai_details_refresh),
                                    tint = cs.onSecondaryContainer,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }

                // 3 ровные плитки-метрики
                val toolsCnt = h?.toolsCount?.takeIf { it > 0 } ?: AiToolSchemas.validNames.size
                val poolCnt = if (isCustomApi) 1 else (h?.providers?.size?.takeIf { it > 0 } ?: 3)
                val thirdValue = when {
                    isCustomApi -> "HTTPS"
                    h != null && h.remainingNeurons >= 0 -> "${h.remainingNeurons}"
                    else -> "SSE"
                }
                val thirdLabel = when {
                    isCustomApi -> if (isRu) "Протокол" else "Protocol"
                    h != null && h.remainingNeurons >= 0 -> if (isRu) "Резерв CF" else "CF reserve"
                    else -> if (isRu) "Поток" else "Stream"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DetailMetricTile(
                        value = "$toolsCnt",
                        label = if (isRu) "Команд" else "Tools",
                        modifier = Modifier.weight(1f),
                    )
                    DetailMetricTile(
                        value = "$poolCnt",
                        label = if (isRu) "Провайдера" else "Providers",
                        modifier = Modifier.weight(1f),
                    )
                    DetailMetricTile(
                        value = thirdValue,
                        label = thirdLabel,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // 2. Используемые модели (чистая пронумерованная иерархия)
    SettingsSection(stringResource(R.string.ai_details_models_section)) {
        if (isCustomApi) {
            DetailModelCard(
                step = "★",
                provider = settings.aiProvider.name,
                role = if (isRu) "Активный API" else "Active API",
                models = listOf(settings.aiApiModel.ifBlank { if (isRu) "Модель по умолчанию" else "Default model" }),
                note = if (isRu) "Запросы идут напрямую на ваш сервер." else "Requests go directly to your endpoint.",
                highlight = true,
            )
        }
        DetailModelCard(
            step = "1",
            provider = "Groq Cloud",
            role = if (isRu) "Основной пул" else "Primary pool",
            models = listOf("Qwen 3.8 27B", "GPT-OSS 20B", "GPT-OSS 120B"),
            note = if (isRu) "Быстрый отклик и точный вызов команд лаунчера." else "Fast response and accurate tool calling.",
            highlight = !isCustomApi,
        )
        DetailModelCard(
            step = "2",
            provider = "Google Gemini",
            role = if (isRu) "Второй эшелон" else "Secondary pool",
            models = listOf("Gemini 3.5 Flash Lite", "Gemini 3.5 Flash"),
            note = if (isRu) "Подключается автоматически при пиковой нагрузке." else "Engages automatically under heavy load.",
        )
        DetailModelCard(
            step = "3",
            provider = "Cloudflare Workers AI",
            role = if (isRu) "Автономный резерв" else "Built-in fallback",
            models = listOf("Llama 4 Scout 17B", "Mistral Small 3.1"),
            note = if (isRu) "Встроенный AI Binding Cloudflare без ключей и регистрации." else "Built-in Cloudflare AI Binding with zero keys.",
        )
    }

    // 3. Безопасность и приватность (лаконично и чётко)
    SettingsSection(stringResource(R.string.ai_details_security_section)) {
        DetailBulletItem(
            icon = Icons.Rounded.Security,
            title = if (isRu) "Ноль ключей в приложении" else "Zero keys in APK",
            body = if (isRu) "Ключи облачного пула хранятся только в секретах Worker. Свой API-ключ остаётся на телефоне и не попадает в бэкапы." else "Cloud keys live only in Worker secrets. Custom keys stay on-device and never export.",
        )
        DetailBulletItem(
            icon = Icons.Rounded.PrivacyTip,
            title = if (isRu) "Белый список команд и откат" else "Strict allowlist & instant undo",
            body = if (isRu) "Строгая проверка HTTPS-ссылок и аргументов, подтверждение для звонков/SMS/удаления и отмена любого изменения в один тап." else "Validated HTTPS URLs and arguments, confirmation for calls/SMS/removals, and one-tap undo.",
        )
        DetailBulletItem(
            icon = Icons.Rounded.Mic,
            title = if (isRu) "Приватность микрофона и данных" else "Mic & data privacy",
            body = if (isRu) "Микрофон слушает только при открытом Кумо. Список приложений используется только при включённом разрешении." else "Mic listens only while Kumo is open. App list is shared only when permitted.",
        )
    }

    // 4. Возможности (компактная сетка 2×2)
    SettingsSection(stringResource(R.string.ai_details_tools_section)) {
        GroupItem {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DetailCapabilityCard(
                        icon = Icons.Rounded.Palette,
                        title = if (isRu) "Оформление" else "Appearance",
                        subtitle = if (isRu) "Темы, обои, иконки, док и режим «на свой вкус»" else "Themes, wallpapers, icons, dock & curated looks",
                        modifier = Modifier.weight(1f),
                    )
                    DetailCapabilityCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = if (isRu) "Приложения" else "Apps & folders",
                        subtitle = if (isRu) "Запуск, поиск, папки, сетка и сортировка" else "Launch, search, folders, grid & sorting",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DetailCapabilityCard(
                        icon = Icons.Rounded.Memory,
                        title = if (isRu) "Виджеты и экран" else "Widgets & screen",
                        subtitle = if (isRu) "Виджеты, шрифты, анимации, экран блокировки" else "Widgets, fonts, animations & lock screen",
                        modifier = Modifier.weight(1f),
                    )
                    DetailCapabilityCard(
                        icon = Icons.Rounded.Bolt,
                        title = if (isRu) "Устройство" else "Device",
                        subtitle = if (isRu) "Будильник, таймер, музыка, фонарик, камера" else "Alarms, timers, music, flashlight & camera",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceContainerHighest.copy(alpha = 0.72f))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.primary,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun DetailModelCard(
    step: String,
    provider: String,
    role: String,
    models: List<String>,
    note: String,
    highlight: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    GroupItem {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (highlight) cs.primary else cs.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = step,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (highlight) cs.onPrimary else cs.onSecondaryContainer,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = provider,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                    )
                    Text(
                        text = role,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (highlight) cs.primary else cs.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (m in models) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (highlight) cs.primaryContainer.copy(alpha = 0.72f)
                                    else cs.surfaceContainerHighest.copy(alpha = 0.85f),
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = m,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (highlight) cs.onPrimaryContainer else cs.onSurface,
                            )
                        }
                    }
                }
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailCapabilityCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(cs.surfaceContainerHighest.copy(alpha = 0.62f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(cs.primaryContainer.copy(alpha = 0.8f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(16.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun DetailBulletItem(
    icon: ImageVector,
    title: String,
    body: String,
) {
    val cs = MaterialTheme.colorScheme
    GroupItem {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(cs.primaryContainer.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(18.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}
