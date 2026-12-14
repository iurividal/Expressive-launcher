package com.example.expressivelauncher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Настройки в SharedPreferences; чтение один раз, дальше — StateFlow. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    /** На слабых устройствах по умолчанию облегчённая тема: без размытия и пружин. */
    private val defaultStyle = if (
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice == true
    ) LauncherStyle.LITE else LauncherStyle.EXPRESSIVE
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Settings> = _state.asStateFlow()

    fun update(transform: (Settings) -> Settings) {
        val new = transform(_state.value)
        if (new == _state.value) return
        _state.value = new
        save(new)
    }

    /** Все настройки в JSON с типами значений — для резервной копии. */
    fun exportJson(): org.json.JSONObject {
        val o = org.json.JSONObject()
        for ((k, v) in prefs.all) {
            if (k == "aiApiKey") continue // Никогда не выгружаем приватный API-ключ в файл резервной копии
            val typed = when (v) {
                is Boolean -> org.json.JSONObject().put("b", v)
                is Int -> org.json.JSONObject().put("i", v)
                is Long -> org.json.JSONObject().put("l", v)
                is Float -> org.json.JSONObject().put("f", v.toDouble())
                is String -> org.json.JSONObject().put("s", v)
                is Set<*> -> org.json.JSONObject().put("ss", org.json.JSONArray(v.map { it.toString() }))
                else -> null
            } ?: continue
            o.put(k, typed)
        }
        return o
    }

    /** Восстанавливает настройки из [exportJson]; незнакомые и битые значения пропускаются. */
    fun importJson(o: org.json.JSONObject): Boolean = runCatching {
        val e = prefs.edit()
        for (k in o.keys()) {
            val t = o.optJSONObject(k) ?: continue
            when {
                t.has("b") -> e.putBoolean(k, t.getBoolean("b"))
                t.has("i") -> e.putInt(k, t.getInt("i"))
                t.has("l") -> e.putLong(k, t.getLong("l"))
                t.has("f") -> e.putFloat(k, t.getDouble("f").toFloat())
                t.has("s") -> e.putString(k, t.getString("s"))
                t.has("ss") -> { val a = t.getJSONArray("ss"); e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            }
        }
        e.commit()
        _state.value = load()
    }.isSuccess

    private inline fun <reified E : Enum<E>> enumOf(key: String, default: E): E =
        prefs.getString(key, null)?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default

    private fun load(): Settings {
        val d = Settings()
        // Семантика themedIconFgColors изменилась: раньше это был тон рисунка, теперь — цвет фона.
        // Сохранённый старый выбор один раз сбрасываем на «Авто», чтобы значки не стали невидимыми.
        val fgMigrated = prefs.getBoolean("themedIconFgMigrated", false)
        return Settings(
            style = enumOf("style", defaultStyle),
            glassFluidity = prefs.getFloat(
                "glassFluidityV2",
                prefs.getFloat("glassFluidity", 1f).takeUnless { it == 1f } ?: d.glassFluidity,
            ).coerceIn(0.3f, 3f),
            glassOpacity = prefs.getFloat("glassOpacity", d.glassOpacity),
            // Раньше был переключатель «стеклянные значки»: включённый становится прозрачным стилем
            glassIconStyle = enumOf("glassIconStyle", if (prefs.getBoolean("glassIcons", false)) GlassIconStyle.CLEAR else d.glassIconStyle),
            glassIconHighlight = enumOf("glassIconHighlight", d.glassIconHighlight),
            glassHighlightStrength = prefs.getFloat("glassHighlightStrength", d.glassHighlightStrength),
            glassIconShape = enumOf("glassIconShape", d.glassIconShape),
            liteIconShape = enumOf("liteIconShape", d.liteIconShape),
            customWallpaper = prefs.getBoolean("customWallpaper", d.customWallpaper),
            wallpaperBlur = prefs.getFloat("wallpaperBlur", d.wallpaperBlur),
            wallpaperParallax = prefs.getBoolean("wallpaperParallax", d.wallpaperParallax),
            onboardingVersion = prefs.getInt("onboardingVersion", d.onboardingVersion),
            onboardingStep = prefs.getInt("onboardingStep", d.onboardingStep),
            themeMode = enumOf("themeMode", d.themeMode),
            colorSource = enumOf("colorSource", d.colorSource),
            contrast = prefs.getFloat("contrast", d.contrast),
            seedColor = prefs.getInt("seedColor", d.seedColor),
            amoled = prefs.getBoolean("amoled", d.amoled),
            paletteStyle = prefs.getInt("paletteStyle", d.paletteStyle),
            cornerScale = prefs.getFloat("cornerScale", d.cornerScale),
            motion = enumOf("motion", d.motion),
            font = enumOf("font", d.font),
            fontScale = prefs.getFloat("fontScale", d.fontScale),
            fontWeightShift = prefs.getInt("fontWeightShift", d.fontWeightShift),
            clockFontSame = prefs.getBoolean("clockFontSame", d.clockFontSame),
            clockFont = enumOf("clockFont", d.clockFont),
            customFontName = prefs.getString("customFontName", d.customFontName) ?: "",
            customFontRev = prefs.getInt("customFontRev", d.customFontRev),
            dockHeight = prefs.getInt("dockHeight", d.dockHeight),
            gridPadding = prefs.getInt("gridPadding", d.gridPadding),
            labelLines = prefs.getInt("labelLines", d.labelLines),
            clockAlign = enumOf("clockAlign", d.clockAlign),
            clockScale = prefs.getFloat("clockScale", d.clockScale),
            showDate = prefs.getBoolean("showDate", d.showDate),
            showBattery = prefs.getBoolean("showBattery", d.showBattery),
            iconShape = enumOf("iconShape", d.iconShape),
            iconScale = prefs.getFloat("iconScale", d.iconScale),
            // «Тематические значки» и «Окрашивать все значки» — теперь одна настройка
            themedIcons = prefs.getBoolean("themedIcons", d.themedIcons) || prefs.getBoolean("duotoneIcons", false),
            themedIconColors = prefs.getInt("themedIconColors", d.themedIconColors),
            themedIconFgColors = if (fgMigrated) prefs.getInt("themedIconFgColors", d.themedIconFgColors) else d.themedIconFgColors,
            iconTheme = prefs.getString("iconTheme", d.iconTheme) ?: "",
            iconThemeMask = prefs.getBoolean("iconThemeMask", d.iconThemeMask),
            launchAnimation = prefs.getBoolean("launchAnimation", d.launchAnimation),
            launchAnimStyle = enumOf("launchAnimStyle", d.launchAnimStyle),
            launchCornerPreset = enumOf("launchCornerPreset", d.launchCornerPreset),
            ignoreSystemAnimSpeed = prefs.getBoolean("ignoreSystemAnimSpeed", d.ignoreSystemAnimSpeed),
            animSpeed = prefs.getFloat("animSpeed", d.animSpeed),
            animBounce = prefs.getFloat("animBounce", d.animBounce),
            pageTransition = enumOf("pageTransition", d.pageTransition),
            wakeWave = prefs.getBoolean("wakeWave", d.wakeWave),
            homeOpenAnim = if (prefs.contains("homeOpenAnim")) {
                enumOf("homeOpenAnim", d.homeOpenAnim)
            } else {
                if (prefs.getBoolean("wakeWave", d.wakeWave)) HomeOpenAnim.PIXEL else HomeOpenAnim.OFF
            },
            unlockRippleOrigin = enumOf("unlockRippleOrigin", d.unlockRippleOrigin),
            unlockRippleSpeed = prefs.getFloat("unlockRippleSpeed", d.unlockRippleSpeed).coerceIn(0.5f, 2.0f),
            unlockRippleIntensity = prefs.getFloat("unlockRippleIntensity", d.unlockRippleIntensity).coerceIn(0.2f, 1.5f),
            homeMenuStyle = enumOf("homeMenuStyle", d.homeMenuStyle),
            showWorkTabs = prefs.getBoolean("showWorkTabs", d.showWorkTabs),
            liteOnPowerSave = prefs.getBoolean("liteOnPowerSave", d.liteOnPowerSave),
            blurStrength = prefs.getFloat("blurStrength", d.blurStrength),
            language = enumOf("language", d.language),
            showHomeLabels = prefs.getBoolean("showHomeLabels", d.showHomeLabels),
            labelScale = prefs.getFloat("labelScale", d.labelScale),
            showBadges = prefs.getBoolean("showBadges", d.showBadges),
            columns = prefs.getInt("columns", d.columns),
            rows = prefs.getInt("rows", d.rows),
            dockCount = prefs.getInt("dockCount", d.dockCount),
            showDock = prefs.getBoolean("showDock", d.showDock),
            dockBackground = prefs.getBoolean("dockBackground", d.dockBackground),
            dockOpacity = prefs.getFloat("dockOpacity", d.dockOpacity),
            dockRadius = prefs.getInt("dockRadius", d.dockRadius),
            clockStyle = enumOf("clockStyle", d.clockStyle),
            showSearchPill = prefs.getBoolean("showSearchPill", d.showSearchPill),
            searchGoogle = prefs.getBoolean("searchGoogle", d.searchGoogle),
            searchButtons = prefs.getString("searchButtons", null)?.let { v -> v.split('|').filter { it.isNotEmpty() } } ?: d.searchButtons,
            lockLayout = prefs.getBoolean("lockLayout", d.lockLayout),
            autoAddNewApps = prefs.getBoolean("autoAddNewApps", d.autoAddNewApps),
            wallpaperDim = prefs.getFloat("wallpaperDim", d.wallpaperDim),
            showPageIndicator = prefs.getBoolean("showPageIndicator", d.showPageIndicator),
            drawerStyle = enumOf("drawerStyle", d.drawerStyle),
            drawerColumns = prefs.getInt("drawerColumns", d.drawerColumns),
            drawerSort = enumOf("drawerSort", d.drawerSort),
            drawerLabels = prefs.getBoolean("drawerLabels", d.drawerLabels),
            fastScroller = prefs.getBoolean("fastScroller", d.fastScroller),
            searchPosition = enumOf("searchPosition", d.searchPosition),
            drawerOpacity = prefs.getFloat("drawerOpacity", d.drawerOpacity),
            blurBackground = prefs.getBoolean("blurBackground", d.blurBackground),
            blurEverywhere = prefs.getBoolean("blurEverywhere", d.blurEverywhere),
            glowStrength = prefs.getFloat("glowStrength", d.glowStrength),
            autoKeyboard = prefs.getBoolean("autoKeyboard", d.autoKeyboard),
            autoLaunchSingle = prefs.getBoolean("autoLaunchSingle", d.autoLaunchSingle),
            hiddenApps = prefs.getStringSet("hiddenApps", emptySet())?.toSet() ?: emptySet(),
            lockScreen = LockScreenOptions(
                enabled = prefs.getBoolean("lockEnabled", false),
                face = enumOf("lockFace", d.lockScreen.face),
                width = prefs.getFloat("lockWidth", 1f).coerceIn(0.6f, 1.2f),
                height = prefs.getFloat("lockHeight", d.lockScreen.height).coerceIn(0.7f, LOCK_CLOCK_GLASS_MAX_HEIGHT),
                depth = prefs.getFloat("lockDepth", d.lockScreen.depth).coerceIn(0.5f, 1.9f),
                roundness = prefs.getFloat("lockRoundness", d.lockScreen.roundness).coerceIn(0f, 1f),
                date = prefs.getBoolean("lockDate", true),
                battery = prefs.getBoolean("lockBattery", true),
                alarm = prefs.getBoolean("lockAlarm", false),
                calendar = prefs.getBoolean("lockCalendar", false),
                network = prefs.getBoolean("lockNetwork", false),
                weekInfo = prefs.getBoolean("lockWeekInfo", false),
                unlockStyle = enumOf("lockUnlockStyle", d.lockScreen.unlockStyle),
                unlockShape = prefs.getBoolean("lockUnlockShape", d.lockScreen.unlockShape),
                fingerprintSize = prefs.getFloat("lockFpSize", d.lockScreen.fingerprintSize).coerceIn(0.6f, 1.6f),
                fingerprintOffsetY = prefs.getFloat("lockFpOffsetY", d.lockScreen.fingerprintOffsetY).coerceIn(-36f, 240f),
                notificationsPosition = prefs.getFloat("lockNotifPos", d.lockScreen.notificationsPosition).coerceIn(0f, 1f),
                useAccent = prefs.getBoolean("lockAccent", false),
                clockColor = prefs.getInt("lockClockColor", 0),
                clockOpacity = prefs.getFloat("lockClockOpacity", d.lockScreen.clockOpacity).coerceIn(0f, 1f),
                clockBlur = prefs.getFloat("lockClockBlur", d.lockScreen.clockBlur).coerceIn(0f, 1f),
                leftShortcut = enumOf("lockLeftShortcut", d.lockScreen.leftShortcut),
                rightShortcut = enumOf("lockRightShortcut", d.lockScreen.rightShortcut),
            ),
            swipeUp = enumOf("swipeUp", d.swipeUp),
            swipeDown = enumOf("swipeDown", d.swipeDown),
            doubleTap = enumOf("doubleTap", d.doubleTap),
            haptics = prefs.getBoolean("haptics", d.haptics),
            hapticLevel = enumOf("hapticLevel", d.hapticLevel),
            hapticTouch = prefs.getBoolean("hapticTouch", d.hapticTouch),
            hapticDrag = prefs.getBoolean("hapticDrag", d.hapticDrag),
            hapticPages = prefs.getBoolean("hapticPages", d.hapticPages),
            hapticDrawer = prefs.getBoolean("hapticDrawer", d.hapticDrawer),
            closeAnimScale = prefs.getFloat("closeAnimScale", d.closeAnimScale),
            debugSlowLaunch = prefs.getBoolean("debugSlowLaunch", d.debugSlowLaunch),
            searchEngine = prefs.getInt("searchEngine", d.searchEngine),
            aiAssistantEnabled = prefs.getBoolean("aiAssistantEnabled", d.aiAssistantEnabled),
            aiCharacterStyle = enumOf("aiCharacterStyle", d.aiCharacterStyle),
            aiVoiceAutoSpeak = prefs.getBoolean("aiVoiceAutoSpeak", d.aiVoiceAutoSpeak),
            aiAutoListenOnOpen = prefs.getBoolean("aiAutoListenOnOpen", d.aiAutoListenOnOpen),
            aiWakeWordEnabled = if (prefs.getBoolean("aiWakeWordOptInMigrated", false)) {
                prefs.getBoolean("aiWakeWordEnabled", false)
            } else false,
            aiButtonPlacement = enumOf("aiButtonPlacement", d.aiButtonPlacement),
            aiVoiceName = prefs.getString("aiVoiceName", d.aiVoiceName) ?: "",
            aiShareAppList = prefs.getBoolean("aiShareAppList", d.aiShareAppList),
            aiProvider = enumOf("aiProvider", d.aiProvider),
            aiWorkerUrl = prefs.getString("aiWorkerUrl", d.aiWorkerUrl) ?: "",
            aiApiBaseUrl = prefs.getString("aiApiBaseUrl", d.aiApiBaseUrl) ?: "",
            aiApiKey = prefs.getString("aiApiKey", d.aiApiKey) ?: "",
            aiApiModel = prefs.getString("aiApiModel", d.aiApiModel) ?: "",
        )
    }

    private fun save(s: Settings) {
        prefs.edit()
            .putString("style", s.style.name)
            .putFloat("glassFluidityV2", s.glassFluidity)
            .putFloat("glassOpacity", s.glassOpacity)
            .putString("glassIconStyle", s.glassIconStyle.name)
            .putString("glassIconHighlight", s.glassIconHighlight.name)
            .putFloat("glassHighlightStrength", s.glassHighlightStrength)
            .putString("glassIconShape", s.glassIconShape.name)
            .putString("liteIconShape", s.liteIconShape.name)
            .putBoolean("customWallpaper", s.customWallpaper)
            .putFloat("wallpaperBlur", s.wallpaperBlur)
            .putBoolean("wallpaperParallax", s.wallpaperParallax)
            .remove("glassIcons")
            .putInt("onboardingVersion", s.onboardingVersion)
            .putInt("onboardingStep", s.onboardingStep)
            .putString("themeMode", s.themeMode.name)
            .putString("colorSource", s.colorSource.name)
            .putFloat("contrast", s.contrast)
            .putInt("seedColor", s.seedColor)
            .putBoolean("amoled", s.amoled)
            .putInt("paletteStyle", s.paletteStyle)
            .putFloat("cornerScale", s.cornerScale)
            .putString("motion", s.motion.name)
            .putString("font", s.font.name)
            .putFloat("fontScale", s.fontScale)
            .putInt("fontWeightShift", s.fontWeightShift)
            .putBoolean("clockFontSame", s.clockFontSame)
            .putString("clockFont", s.clockFont.name)
            .putString("customFontName", s.customFontName)
            .putInt("customFontRev", s.customFontRev)
            .putInt("dockHeight", s.dockHeight)
            .putInt("gridPadding", s.gridPadding)
            .putInt("labelLines", s.labelLines)
            .putString("clockAlign", s.clockAlign.name)
            .putFloat("clockScale", s.clockScale)
            .putBoolean("showDate", s.showDate)
            .putBoolean("showBattery", s.showBattery)
            .putString("iconShape", s.iconShape.name)
            .putFloat("iconScale", s.iconScale)
            .putBoolean("themedIcons", s.themedIcons)
            .putInt("themedIconColors", s.themedIconColors)
            .putInt("themedIconFgColors", s.themedIconFgColors)
            .putBoolean("themedIconFgMigrated", true)
            .putString("iconTheme", s.iconTheme)
            .putBoolean("iconThemeMask", s.iconThemeMask)
            .putBoolean("launchAnimation", s.launchAnimation)
            .putString("launchAnimStyle", s.launchAnimStyle.name)
            .putString("launchCornerPreset", s.launchCornerPreset.name)
            .putBoolean("ignoreSystemAnimSpeed", s.ignoreSystemAnimSpeed)
            .putFloat("animSpeed", s.animSpeed)
            .putFloat("animBounce", s.animBounce)
            .putString("pageTransition", s.pageTransition.name)
            .putBoolean("wakeWave", s.homeOpenAnim != HomeOpenAnim.OFF)
            .putString("homeOpenAnim", s.homeOpenAnim.name)
            .putString("unlockRippleOrigin", s.unlockRippleOrigin.name)
            .putFloat("unlockRippleSpeed", s.unlockRippleSpeed)
            .putFloat("unlockRippleIntensity", s.unlockRippleIntensity)
            .putString("homeMenuStyle", s.homeMenuStyle.name)
            .putBoolean("showWorkTabs", s.showWorkTabs)
            .putBoolean("liteOnPowerSave", s.liteOnPowerSave)
            .putFloat("blurStrength", s.blurStrength)
            .putString("language", s.language.name)
            .putBoolean("duotoneIcons", false)
            .putBoolean("showHomeLabels", s.showHomeLabels)
            .putFloat("labelScale", s.labelScale)
            .putBoolean("showBadges", s.showBadges)
            .putInt("columns", s.columns)
            .putInt("rows", s.rows)
            .putInt("dockCount", s.dockCount)
            .putBoolean("showDock", s.showDock)
            .putBoolean("dockBackground", s.dockBackground)
            .putFloat("dockOpacity", s.dockOpacity)
            .putInt("dockRadius", s.dockRadius)
            .putString("clockStyle", s.clockStyle.name)
            .putBoolean("showSearchPill", s.showSearchPill)
            .putBoolean("searchGoogle", s.searchGoogle)
            .putString("searchButtons", s.searchButtons.joinToString("|"))
            .putBoolean("lockLayout", s.lockLayout)
            .putBoolean("autoAddNewApps", s.autoAddNewApps)
            .putFloat("wallpaperDim", s.wallpaperDim)
            .putBoolean("showPageIndicator", s.showPageIndicator)
            .putString("drawerStyle", s.drawerStyle.name)
            .putInt("drawerColumns", s.drawerColumns)
            .putString("drawerSort", s.drawerSort.name)
            .putBoolean("drawerLabels", s.drawerLabels)
            .putBoolean("fastScroller", s.fastScroller)
            .putString("searchPosition", s.searchPosition.name)
            .putFloat("drawerOpacity", s.drawerOpacity)
            .putBoolean("blurBackground", s.blurBackground)
            .putBoolean("blurEverywhere", s.blurEverywhere)
            .putFloat("glowStrength", s.glowStrength)
            .putBoolean("autoKeyboard", s.autoKeyboard)
            .putBoolean("autoLaunchSingle", s.autoLaunchSingle)
            .putStringSet("hiddenApps", s.hiddenApps)
            .putBoolean("lockEnabled", s.lockScreen.enabled)
            .putString("lockFace", s.lockScreen.face.name)
            .putFloat("lockWidth", s.lockScreen.width)
            .putFloat("lockHeight", s.lockScreen.height)
            .putFloat("lockDepth", s.lockScreen.depth)
            .putFloat("lockRoundness", s.lockScreen.roundness)
            .putBoolean("lockDate", s.lockScreen.date)
            .putBoolean("lockBattery", s.lockScreen.battery)
            .putBoolean("lockAlarm", s.lockScreen.alarm)
            .putBoolean("lockCalendar", s.lockScreen.calendar)
            .putBoolean("lockNetwork", s.lockScreen.network)
            .putBoolean("lockWeekInfo", s.lockScreen.weekInfo)
            .putString("lockUnlockStyle", s.lockScreen.unlockStyle.name)
            .putBoolean("lockUnlockShape", s.lockScreen.unlockShape)
            .putFloat("lockFpSize", s.lockScreen.fingerprintSize)
            .putFloat("lockFpOffsetY", s.lockScreen.fingerprintOffsetY)
            .putFloat("lockNotifPos", s.lockScreen.notificationsPosition)
            .putBoolean("lockAccent", s.lockScreen.useAccent)
            .putInt("lockClockColor", s.lockScreen.clockColor)
            .putFloat("lockClockOpacity", s.lockScreen.clockOpacity)
            .putFloat("lockClockBlur", s.lockScreen.clockBlur)
            .putString("lockLeftShortcut", s.lockScreen.leftShortcut.name)
            .putString("lockRightShortcut", s.lockScreen.rightShortcut.name)
            .putString("swipeUp", s.swipeUp.name)
            .putString("swipeDown", s.swipeDown.name)
            .putString("doubleTap", s.doubleTap.name)
            .putBoolean("haptics", s.haptics)
            .putString("hapticLevel", s.hapticLevel.name)
            .putBoolean("hapticTouch", s.hapticTouch)
            .putBoolean("hapticDrag", s.hapticDrag)
            .putBoolean("hapticPages", s.hapticPages)
            .putBoolean("hapticDrawer", s.hapticDrawer)
            .putFloat("closeAnimScale", s.closeAnimScale)
            .putBoolean("debugSlowLaunch", s.debugSlowLaunch)
            .putInt("searchEngine", s.searchEngine)
            .putBoolean("aiAssistantEnabled", s.aiAssistantEnabled)
            .putString("aiCharacterStyle", s.aiCharacterStyle.name)
            .putBoolean("aiVoiceAutoSpeak", s.aiVoiceAutoSpeak)
            .putBoolean("aiAutoListenOnOpen", s.aiAutoListenOnOpen)
            .putBoolean("aiWakeWordEnabled", s.aiWakeWordEnabled)
            .putBoolean("aiWakeWordOptInMigrated", true)
            .putString("aiButtonPlacement", s.aiButtonPlacement.name)
            .putString("aiVoiceName", s.aiVoiceName)
            .putBoolean("aiShareAppList", s.aiShareAppList)
            .putString("aiProvider", s.aiProvider.name)
            .putString("aiWorkerUrl", s.aiWorkerUrl)
            .putString("aiApiBaseUrl", s.aiApiBaseUrl)
            .putString("aiApiKey", s.aiApiKey)
            .putString("aiApiModel", s.aiApiModel)
            .apply()
    }
}
