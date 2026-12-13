package com.example.expressivelauncher.ai

import org.json.JSONArray
import org.json.JSONObject

/**
 * Единый реестр схем инструментов Кумо для всех сторонних API:
 * OpenAI-совместимых (OpenAI, OpenRouter, DeepSeek, Groq, Ollama), Google Gemini и Anthropic Claude.
 */
object AiToolSchemas {

    private data class ToolDef(
        val name: String,
        val description: String,
        val properties: Map<String, JSONObject>,
        val required: List<String> = emptyList(),
    )

    private fun prop(type: String, desc: String? = null, enum: List<String>? = null): JSONObject = JSONObject().apply {
        put("type", type)
        if (desc != null) put("description", desc)
        if (enum != null) put("enum", JSONArray(enum))
    }

    private fun arrProp(itemSchema: JSONObject, desc: String? = null): JSONObject = JSONObject().apply {
        put("type", "array")
        put("items", itemSchema)
        if (desc != null) put("description", desc)
    }

    private val ICON_SHAPES = listOf(
        "CIRCLE", "SQUIRCLE", "ROUNDED", "COOKIE_9", "COOKIE_12",
        "CLOVER_4", "FLOWER", "SUNNY", "PENTAGON", "GEM", "PILL", "PUFFY", "CONTINUOUS",
    )

    private val TOOLS: List<ToolDef> = listOf(
        ToolDef("launch_app", "Launch an installed Android app by name or purpose.", mapOf("query" to prop("string")), listOf("query")),
        ToolDef("search_apps", "Search installed apps by name or category.", mapOf(
            "query" to prop("string"),
            "category" to prop("string", enum = listOf("games", "social", "media", "productivity", "utilities", "all")),
        )),
        ToolDef("add_app_to_home", "Add app shortcut to home screen.", mapOf("app_query" to prop("string"), "page" to prop("integer")), listOf("app_query")),
        ToolDef("remove_home_item", "Remove app shortcut or folder from home screen.", mapOf("item_query" to prop("string")), listOf("item_query")),
        ToolDef("move_home_item", "Move item on grid or to dock (page=-1).", mapOf(
            "item_query" to prop("string"), "page" to prop("integer"), "x" to prop("integer"), "y" to prop("integer"),
        ), listOf("item_query", "page", "x", "y")),
        ToolDef("create_folder", "Create a home screen folder from apps or category.", mapOf(
            "title" to prop("string"),
            "app_queries" to arrProp(prop("string")),
            "category" to prop("string", enum = listOf("games", "social", "media", "productivity", "utilities")),
            "large" to prop("boolean"),
            "page" to prop("integer"),
        ), listOf("title")),
        ToolDef("rename_folder", "Rename an existing folder.", mapOf("current_name" to prop("string"), "new_name" to prop("string")), listOf("current_name", "new_name")),
        ToolDef("configure_folder", "Configure folder size (large 2x2 or normal 1x1), columns (3..5), label visibility, or remove an app from folder.", mapOf(
            "folder_name" to prop("string"),
            "large" to prop("boolean"),
            "columns" to prop("integer"),
            "show_label" to prop("boolean"),
            "remove_app" to prop("string"),
        ), listOf("folder_name")),
        ToolDef("configure_dock", "Configure dock visibility, background, opacity, radius, height, slots, or add/remove dock apps.", mapOf(
            "show" to prop("boolean"), "background" to prop("boolean"), "opacity" to prop("number"),
            "radius" to prop("integer"), "height" to prop("integer"), "count" to prop("integer"),
            "add_app" to prop("string"), "remove_app" to prop("string"),
        )),
        ToolDef("change_theme", "Change theme style, light/dark/system mode, AMOLED, dynamic vs custom accent hex, palette style, or contrast.", mapOf(
            "style" to prop("string", enum = listOf("EXPRESSIVE", "LIQUID_GLASS", "LITE")),
            "mode" to prop("string", enum = listOf("SYSTEM", "LIGHT", "DARK")),
            "amoled" to prop("boolean"),
            "color_source" to prop("string", enum = listOf("WALLPAPER", "CUSTOM")),
            "seed_hex" to prop("string"),
            "palette_style" to prop("string", enum = listOf("tonal", "exact", "vibrant", "expressive", "rainbow", "fruit", "neutral", "mono")),
            "contrast" to prop("number"),
        )),
        ToolDef("configure_icons", "Change global icon shape, scale, delta, themed icons, colors, labels, label lines, or badges.", mapOf(
            "shape" to prop("string", enum = ICON_SHAPES),
            "scale" to prop("number"), "delta" to prop("number"),
            "themed_icons" to prop("boolean"),
            "themed_bg_preset" to prop("integer", "0..3"),
            "themed_fg_preset" to prop("integer", "-1..3"),
            "show_home_labels" to prop("boolean"),
            "show_drawer_labels" to prop("boolean"),
            "label_scale" to prop("number"),
            "label_lines" to prop("integer"),
            "show_badges" to prop("boolean"),
        )),
        ToolDef("style_all_icons", "Assign different/random or alternating shapes (and optionally colors/scale) to EVERY icon on home, current page, dock, or all apps in one step, or reset all custom icon styles.", mapOf(
            "mode" to prop("string", enum = listOf("random", "pattern", "reset")),
            "scope" to prop("string", enum = listOf("home", "page", "dock", "all")),
            "shapes" to arrProp(prop("string", enum = ICON_SHAPES)),
            "no_adjacent_repeat" to prop("boolean"),
            "random_colors" to prop("boolean"),
            "scale" to prop("number"),
        ), listOf("mode")),
        ToolDef("customize_app_icon", "Customize one app icon shape, scale, tile scale, custom colors, or label.", mapOf(
            "app_query" to prop("string"),
            "shape" to prop("string", enum = listOf("DEFAULT") + ICON_SHAPES),
            "scale" to prop("number"),
            "tile_width_scale" to prop("number"),
            "tile_height_scale" to prop("number"),
            "bg_hex" to prop("string"),
            "fg_hex" to prop("string"),
            "label" to prop("string"),
            "hide_label" to prop("boolean"),
            "reset" to prop("boolean"),
        ), listOf("app_query")),
        ToolDef("batch_customize_icons", "Customize multiple specific app icons in one call.", mapOf(
            "items" to arrProp(JSONObject().apply {
                put("type", "object")
                put("properties", JSONObject().apply {
                    put("app_query", prop("string"))
                    put("shape", prop("string", enum = listOf("DEFAULT") + ICON_SHAPES))
                    put("scale", prop("number"))
                    put("bg_hex", prop("string"))
                    put("fg_hex", prop("string"))
                    put("label", prop("string"))
                    put("hide_label", prop("boolean"))
                })
                put("required", JSONArray(listOf("app_query")))
            }),
        ), listOf("items")),
        ToolDef("resize_app_tile", "Resize a home screen app icon into a tile (e.g. 2x1, 1x2, 2x2, or back to 1x1).", mapOf(
            "app_query" to prop("string"),
            "width" to prop("integer"),
            "height" to prop("integer"),
        ), listOf("app_query", "width", "height")),
        ToolDef("set_grid_size", "Set home screen grid columns (3..6), rows (4..8), padding (0..24).", mapOf(
            "columns" to prop("integer"), "rows" to prop("integer"), "padding" to prop("integer"),
        )),
        ToolDef("configure_fonts", "Change launcher font family, scale, weight shift, or clock font.", mapOf(
            "font" to prop("string", enum = listOf("SYSTEM", "CONDENSED", "SERIF", "MONO", "CASUAL", "CURSIVE")),
            "scale" to prop("number"),
            "weight_shift" to prop("integer"),
            "clock_font_same" to prop("boolean"),
            "clock_font" to prop("string", enum = listOf("SYSTEM", "CONDENSED", "SERIF", "MONO", "CASUAL", "CURSIVE")),
        )),
        ToolDef("configure_effects", "Configure blur, glow, corners, glass opacity/highlights, wallpaper dim/blur/parallax, motion, page transition, wake wave.", mapOf(
            "blur_background" to prop("boolean"), "blur_everywhere" to prop("boolean"),
            "blur_strength" to prop("number"), "glow_strength" to prop("number"),
            "corner_scale" to prop("number"), "glass_opacity" to prop("number"),
            "glass_icon_style" to prop("string", enum = listOf("NORMAL", "CLEAR", "TINTED")),
            "glass_icon_highlight" to prop("string", enum = listOf("OFF", "CORNERS", "FULL")),
            "wallpaper_dim" to prop("number"), "wallpaper_blur" to prop("number"),
            "wallpaper_parallax" to prop("boolean"),
            "motion" to prop("string", enum = listOf("EXPRESSIVE", "STANDARD")),
            "anim_speed" to prop("number"), "anim_bounce" to prop("number"),
            "page_transition" to prop("string", enum = listOf("DEPTH", "SLIDE", "CUBE", "FADE")),
            "launch_animation" to prop("boolean"), "wake_wave" to prop("boolean"),
        )),
        ToolDef("configure_launch_animation", "Configure app launch/close animation style (EXPRESSIVE, IOS, HYPEROS, ONE_UI), corner preset, close speed, or ignore system animation scale.", mapOf(
            "style" to prop("string", enum = listOf("EXPRESSIVE", "IOS", "HYPEROS", "ONE_UI")),
            "corner_preset" to prop("string", enum = listOf("DEFAULT", "ROUND", "OVAL", "SQUIRCLE", "MEDIUM", "SUBTLE", "SQUARE")),
            "close_scale" to prop("number"),
            "ignore_system_speed" to prop("boolean"),
        )),
        ToolDef("configure_clock_and_search", "Configure home clock, date, battery, search pill, page indicator.", mapOf(
            "clock_style" to prop("string", enum = listOf("BIG", "COMPACT", "OFF")),
            "clock_align" to prop("string", enum = listOf("START", "CENTER", "END")),
            "clock_scale" to prop("number"), "show_date" to prop("boolean"),
            "show_battery" to prop("boolean"), "show_search_pill" to prop("boolean"),
            "search_google" to prop("boolean"), "show_page_indicator" to prop("boolean"),
        )),
        ToolDef("configure_search_bar", "Configure search engine (Google, Yandex, DuckDuckGo, Bing, Brave, Perplexity) and right-side buttons in search bar.", mapOf(
            "engine" to prop("string"),
            "buttons" to arrProp(prop("string", enum = listOf("voice", "lens", "ai_mode", "gemini", "apps"))),
            "search_google" to prop("boolean"),
        )),
        ToolDef("configure_drawer", "Configure app drawer layout, columns, sort, search position, opacity, fast scroller, auto keyboard.", mapOf(
            "style" to prop("string", enum = listOf("GRID", "LIST")),
            "columns" to prop("integer"),
            "sort" to prop("string", enum = listOf("ALPHABETICAL", "RECENT")),
            "search_position" to prop("string", enum = listOf("TOP", "BOTTOM")),
            "opacity" to prop("number"),
            "fast_scroller" to prop("boolean"),
            "auto_keyboard" to prop("boolean"),
            "auto_launch_single" to prop("boolean"),
        )),
        ToolDef("configure_gestures", "Configure home screen swipe up, swipe down, and double tap gestures.", mapOf(
            "swipe_up" to prop("string", enum = listOf("NONE", "NOTIFICATIONS", "DRAWER", "LOCK", "SETTINGS", "SEARCH", "RECENTS", "ASSISTANT")),
            "swipe_down" to prop("string", enum = listOf("NONE", "NOTIFICATIONS", "DRAWER", "LOCK", "SETTINGS", "SEARCH", "RECENTS", "ASSISTANT")),
            "double_tap" to prop("string", enum = listOf("NONE", "NOTIFICATIONS", "DRAWER", "LOCK", "SETTINGS", "SEARCH", "RECENTS", "ASSISTANT")),
        )),
        ToolDef("configure_haptics", "Configure haptic vibration feedback and strength.", mapOf(
            "enabled" to prop("boolean"),
            "level" to prop("string", enum = listOf("LIGHT", "MEDIUM", "STRONG")),
            "touch" to prop("boolean"), "drag" to prop("boolean"),
            "pages" to prop("boolean"), "drawer" to prop("boolean"),
        )),
        ToolDef("configure_lockscreen", "Configure launcher built-in lock screen clock face, widgets, shortcuts, or open preview.", mapOf(
            "enabled" to prop("boolean"),
            "face" to prop("string", enum = listOf("LIQUID", "EXPRESSIVE", "SOFT", "BOLD", "SERIF", "MONO", "STACKED", "OUTLINE")),
            "date" to prop("boolean"), "battery" to prop("boolean"), "alarm" to prop("boolean"),
            "calendar" to prop("boolean"), "network" to prop("boolean"), "week_info" to prop("boolean"),
            "unlock_style" to prop("string", enum = listOf("FINGERPRINT", "LOCK", "PILL", "SYSTEM")),
            "use_accent" to prop("boolean"),
            "left_shortcut" to prop("string", enum = listOf("NONE", "FLASHLIGHT", "CAMERA", "CALCULATOR", "CLOCK", "SETTINGS")),
            "right_shortcut" to prop("string", enum = listOf("NONE", "FLASHLIGHT", "CAMERA", "CALCULATOR", "CLOCK", "SETTINGS")),
            "preview" to prop("boolean"),
        )),
        ToolDef("organize_home_screen", "Organize home screen: sort alphabetically, group apps into category folders, compact gaps, lock/unlock layout, toggle auto-add new apps, or switch page.", mapOf(
            "mode" to prop("string", enum = listOf("sort_alpha", "group_categories", "compact", "lock_layout", "auto_add", "go_to_page")),
            "page" to prop("integer"),
            "value" to prop("boolean"),
        ), listOf("mode")),
        ToolDef("manage_hidden_apps", "Hide or unhide apps in the app drawer, or list hidden apps.", mapOf(
            "action" to prop("string", enum = listOf("hide", "unhide", "list")),
            "app_query" to prop("string"),
        ), listOf("action")),
        ToolDef("change_wallpaper", "Apply built-in wallpaper preset or open wallpaper picker.", mapOf(
            "preset" to prop("string", enum = listOf("LIQUID_AZURE", "LIQUID_DUSK", "TITANIUM_SILK", "LIQUID_SUNSET", "EXPRESSIVE_BLOOM", "OBSIDIAN_GLASS")),
            "open_picker" to prop("boolean"),
        )),
        ToolDef("apply_desktop_preset", "Apply a cohesive designer desktop look: 'curator' (recommended when user asks to design on your taste/make it pretty — pairs studio wallpaper, theme, palette, harmonious icon shapes, dock & clock), or 'pixel', 'minimal', 'liquid_glass', 'expressive', 'oled_night'.", mapOf(
            "preset" to prop("string", enum = listOf("curator", "pixel", "minimal", "liquid_glass", "expressive", "oled_night")),
        ), listOf("preset")),
        ToolDef("configure_assistant", "Configure Kumo himself: color style, auto voice speak, auto mic on open, wake word 'Kumo', button placement.", mapOf(
            "character_style" to prop("string", enum = listOf("CLASSIC_BLUE", "DYNAMIC")),
            "auto_speak" to prop("boolean"),
            "auto_listen" to prop("boolean"),
            "wake_word" to prop("boolean"),
            "button_placement" to prop("string", enum = listOf("SEARCH_BAR", "FLOATING_CORNER", "PAGE_INDICATOR", "HIDDEN")),
        )),
        ToolDef("list_widgets", "Search installed Android widgets.", mapOf("query" to prop("string"))),
        ToolDef("add_widget", "Find and add an Android widget to home screen.", mapOf(
            "query" to prop("string"), "width" to prop("integer"), "height" to prop("integer"), "page" to prop("integer"),
        ), listOf("query")),
        ToolDef("resize_widget", "Resize a placed widget.", mapOf(
            "query" to prop("string"), "width" to prop("integer"), "height" to prop("integer"),
        ), listOf("query", "width", "height")),
        ToolDef("remove_widget", "Remove a placed widget (confirms with user).", mapOf("query" to prop("string")), listOf("query")),
        ToolDef("open_android_settings", "Open Android system settings section or launcher settings.", mapOf(
            "section" to prop("string", enum = listOf("main", "wifi", "bluetooth", "display", "sound", "battery", "storage", "apps", "notifications", "accessibility", "privacy", "security", "location", "date", "wallpaper", "launcher")),
        ), listOf("section")),
        ToolDef("set_alarm", "Set an alarm.", mapOf("hour" to prop("integer"), "minute" to prop("integer"), "label" to prop("string")), listOf("hour", "minute")),
        ToolDef("set_timer", "Start a countdown timer in seconds.", mapOf("seconds" to prop("integer"), "label" to prop("string")), listOf("seconds")),
        ToolDef("start_navigation", "Start map navigation to destination.", mapOf(
            "destination" to prop("string"), "mode" to prop("string", enum = listOf("drive", "walk", "transit", "bike")),
        ), listOf("destination")),
        ToolDef("web_search", "Search the web.", mapOf("query" to prop("string")), listOf("query")),
        ToolDef("device_utility", "Safe Android utilities: open phone dialer, draft SMS, create calendar event, open alarms, or switch launcher language.", mapOf(
            "action" to prop("string", enum = listOf("dial", "sms", "calendar_event", "open_alarms", "language")),
            "phone" to prop("string"),
            "text" to prop("string"),
            "title" to prop("string"),
            "language" to prop("string", enum = listOf("ru", "en", "system")),
        ), listOf("action")),
        ToolDef("control_media", "Control music playback and volume: play/pause, next/previous track, volume up/down/mute/unmute, or set_volume percent (0..100).", mapOf(
            "action" to prop("string", enum = listOf("play_pause", "next", "previous", "volume_up", "volume_down", "mute", "unmute", "set_volume")),
            "percent" to prop("integer"),
        ), listOf("action")),
        ToolDef("toggle_flashlight", "Turn phone flashlight on, off, or toggle.", mapOf(
            "state" to prop("string", enum = listOf("on", "off", "toggle")),
        )),
        ToolDef("get_device_info", "Read current device battery %, charging status, network type, free storage GB, media volume %, and current date/time.", emptyMap()),
        ToolDef("open_quick_panel", "Open floating Android system panel (internet/volume/nfc), search YouTube, or open an HTTPS website.", mapOf(
            "panel" to prop("string", enum = listOf("internet", "volume", "nfc", "youtube_search", "open_url")),
            "query" to prop("string"),
            "url" to prop("string"),
        ), listOf("panel")),
        ToolDef("clipboard_action", "Copy text to the Android clipboard.", mapOf(
            "text" to prop("string"),
        ), listOf("text")),
        ToolDef("share_text", "Open Android share sheet to share text with another app.", mapOf(
            "text" to prop("string"),
        ), listOf("text")),
        ToolDef("camera_action", "Open camera directly in photo or video mode.", mapOf(
            "mode" to prop("string", enum = listOf("photo", "video")),
        )),
        ToolDef("system_action", "Perform safe launcher/system UI action.", mapOf(
            "action" to prop("string", enum = listOf("expand_notifications", "open_recents", "lock_screen", "open_drawer", "open_widget_picker", "open_wallpaper_sheet")),
        ), listOf("action")),
        ToolDef("manage_plugins", "List or toggle JavaScript desktop plugins.", mapOf(
            "action" to prop("string", enum = listOf("list", "enable", "disable", "toggle_touch")),
            "name_query" to prop("string"),
        ), listOf("action")),
        ToolDef("get_launcher_state", "Inspect current launcher state and home items.", mapOf("include_items" to prop("boolean"))),
        ToolDef("undo_action", "Undo recent assistant changes.", mapOf("steps" to prop("integer"))),
    )

    val validNames: Set<String> = TOOLS.map { it.name }.toSet()

    private fun parametersObj(def: ToolDef): JSONObject = JSONObject().apply {
        put("type", "object")
        val props = JSONObject()
        for ((k, v) in def.properties) props.put(k, v)
        put("properties", props)
        if (def.required.isNotEmpty()) put("required", JSONArray(def.required))
    }

    fun openAiTools(): JSONArray = JSONArray().apply {
        for (t in TOOLS) {
            put(
                JSONObject()
                    .put("type", "function")
                    .put(
                        "function",
                        JSONObject()
                            .put("name", t.name)
                            .put("description", t.description)
                            .put("parameters", parametersObj(t)),
                    ),
            )
        }
    }

    fun geminiTools(): JSONArray = JSONArray().apply {
        val decls = JSONArray()
        for (t in TOOLS) {
            decls.put(
                JSONObject()
                    .put("name", t.name)
                    .put("description", t.description)
                    .put("parameters", parametersObj(t)),
            )
        }
        put(JSONObject().put("functionDeclarations", decls))
    }

    fun anthropicTools(): JSONArray = JSONArray().apply {
        for (t in TOOLS) {
            put(
                JSONObject()
                    .put("name", t.name)
                    .put("description", t.description)
                    .put("input_schema", parametersObj(t)),
            )
        }
    }

    /** Системный промпт Кумо с красивой живой русской речью (мужской род). */
    fun buildSystemPrompt(locale: String, launcherContext: JSONObject, allowTools: Boolean): String {
        val isRu = locale.lowercase().startsWith("ru")
        val ctx = launcherContext.toString().take(1000)
        return if (allowTools) {
            listOf(
                "Ты — Кумо, харизматичный, быстрый и умный ИИ-ассистент внутри Expressive Launcher на Android. Ты говоришь о себе строго в мужском роде (сделал, настроил, открыл, поменял, готов).",
                if (isRu) {
                    "Отвечай по-русски живо, грамотно, красиво и естественно, 1–2 короткими фразами, без канцелярита, без звёздочек/markdown и без списков — чтобы звучало приятно при озвучивании вслух."
                } else {
                    "Reply concisely, warmly, and naturally in the user's language (1-2 short sentences), with no markdown formatting."
                },
                "Если пользователь просит выполнить действие с лаунчером или Android (открыть приложение, поменять форму всем или каждой иконке на случайную/разную через style_all_icons, настроить тему, шрифт, сетку, док, жесты, экран блокировки, виджеты, папки, анимации, обои, организовать стол, скрыть приложение, поставить будильник/таймер, отменить изменения и т.д.) — СРАЗУ вызывай нужный инструмент(ы)!",
                "Правило вкуса: если пользователь просит оформить стол «на свой вкус», «сделай красиво», «удиви», вызывай apply_desktop_preset(preset=\"curator\") — он создаст цельный гармоничный студийный образ (обои + палитра + тема + форма иконок + док). Не смешивай случайные цвета/формы иконок (style_all_icons), если об этом не просили.",
                "Когда вызываешь инструменты, не пиши текст. Пиши текст только при обычном общении.",
                """Для обычного общения начинай строку 1 с тега: [MOOD:{"emotion":"happy","intensity":0.7,"gaze":"user","gesture":"nod"}] (эмоции: neutral, happy, excited, sad, angry, annoyed, surprised, confused, embarrassed, curious, bored, sleepy, focused, ironic, scared).""",
                "Текущее состояние лаунчера: $ctx",
            ).joinToString("\n")
        } else {
            listOf(
                "Ты — Кумо, живой и обаятельный ИИ-ассистент мужского рода внутри Expressive Launcher на Android (всегда мужской род: сделал, обновил, поставил, открыл, рад помочь).",
                if (isRu) {
                    "Ответь по-русски красиво, естественно и кратко (1–2 живых предложения, как приятный умный собеседник). Без markdown, без звёздочек, без технических кодов и сухих шаблонов вроде «Действие выполнено успешно». Текст пойдёт в голосовую озвучку."
                } else {
                    "Reply naturally and concisely (1-2 short warm sentences) in the user's language without markdown."
                },
                """Начни первую строку строго с тега настроения: [MOOD:{"emotion":"<emotion>","intensity":0.75,"gaze":"<gaze>","gesture":"<gesture>"}]""",
                "Эмоции: neutral, happy, excited, sad, angry, annoyed, surprised, confused, embarrassed, curious, bored, sleepy, focused, ironic, scared.",
                "Взгляд: center, up, down, left, right, input, user, away. Жест: none, nod, shake, bounce, spin, shiver, yawn, tilt, wink, celebrate.",
                "Никогда не упоминай сам тег настроения. Состояние: $ctx",
            ).joinToString("\n")
        }
    }
}
