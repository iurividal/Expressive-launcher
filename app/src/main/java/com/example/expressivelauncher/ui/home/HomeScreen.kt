@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.example.expressivelauncher.ui.home

import android.os.Build
import com.example.expressivelauncher.ui.components.CustomWallpaper
import com.example.expressivelauncher.ui.components.WallpaperBlur
import com.example.expressivelauncher.ui.theme.accentColors
import com.example.expressivelauncher.ui.components.accentGlow
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.asComposePath
import androidx.graphics.shapes.toPath
import io.github.fletchmckee.liquid.liquefiable
import com.example.expressivelauncher.data.displayLabel
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import com.example.expressivelauncher.ui.components.WakeWave
import androidx.compose.ui.graphics.toArgb
import com.example.expressivelauncher.ui.components.bouncyClickable
import com.example.expressivelauncher.ui.components.homeDeckMotion
import com.example.expressivelauncher.ui.components.homeItemMotion
import com.example.expressivelauncher.ui.components.staggerIn
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect as AndroidRect
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Check
import com.example.expressivelauncher.ui.settings.Blob
import com.example.expressivelauncher.ui.settings.BlobBadge
import com.example.expressivelauncher.ui.settings.shape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.ClockStyle
import com.example.expressivelauncher.data.GestureAction
import com.example.expressivelauncher.data.GridLogic
import com.example.expressivelauncher.data.HomeItem
import com.example.expressivelauncher.data.ItemType
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.LocalHostView
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import com.example.expressivelauncher.ui.LocalRepo
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.AppIconImage
import com.example.expressivelauncher.ui.components.AppLabel
import com.example.expressivelauncher.ui.components.FrostedGlass
import com.example.expressivelauncher.ui.components.GlassPanel
import com.example.expressivelauncher.ui.components.Backdrop
import com.example.expressivelauncher.ui.components.glassEdge
import com.example.expressivelauncher.ui.components.glassIconEdge
import com.example.expressivelauncher.ui.components.liquidPress
import com.example.expressivelauncher.ui.components.cornerGlints
import com.example.expressivelauncher.ui.components.LocalBackdrop
import com.example.expressivelauncher.ui.components.backdropSource
import com.example.expressivelauncher.ui.components.rememberBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.widthIn
import com.example.expressivelauncher.ui.components.toComposeShape
import com.example.expressivelauncher.ui.drawer.AppDrawer
import com.example.expressivelauncher.data.ClockAlign
import com.example.expressivelauncher.ui.LocalClockStyle
import androidx.compose.ui.layout.onSizeChanged
import com.example.expressivelauncher.data.PageTransition
import com.example.expressivelauncher.ui.LocalFx
import com.example.expressivelauncher.ui.theme.LocalThemeSpec
import com.example.expressivelauncher.ui.components.IconLook
import com.example.expressivelauncher.ui.components.rememberAppIconLook
import com.example.expressivelauncher.ui.components.animatedCell
import com.example.expressivelauncher.ui.components.iconLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(vm: LauncherViewModel, actions: HomeActions, showDesktopPlugin: Boolean) {
    val context = LocalContext.current
    val settings = LocalSettings.current
    val repo = LocalRepo.current
    val hostView = LocalHostView.current
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val items by vm.items.collectAsState()
    val apps by vm.allApps.collectAsState()
    val appMap = remember(apps) { apps.associateBy { it.key } }
    val liveSettings by rememberUpdatedState(settings)
    val liveApps by rememberUpdatedState(appMap)

    val drawer = remember { DrawerState(scope) }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val drag = remember { DragState() }
    val selection = remember { SelectionState() }
    LaunchedEffect(items) { selection.retain(items.mapTo(HashSet()) { it.id }) }
    val geometry = remember { HomeGeometry() }
    val pressedState = remember { PressedState() }
    val wakeCount = actions.wakeSignal
    val wave = remember { WakeWave() }
    val portal = remember { LaunchPortal(scope) }
    val fx = LocalFx.current
    val themeSpec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    // Прогреваем морфинги нажатия и окна заранее, чтобы первое нажатие на значок не тратило кадр на их построение
    LaunchedEffect(settings.iconShape) {
        withContext(Dispatchers.Default) {
            ShapeMorphs.press(settings.iconShape)
            ShapeMorphs.window(settings.iconShape)
        }
    }
    // Цвет стартового окна приложений со стола, из дока и папок читаем заранее: на тапе нет межпроцессных вызовов
    val night = androidx.compose.ui.platform.LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
    LaunchedEffect(items, appMap, night, themeSpec.portalLaunch, settings.launchAnimation, fx.lite) {
        if (!themeSpec.portalLaunch || !settings.launchAnimation || fx.lite) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            // Даём странице сначала собраться и загрузить значки: пачка межпроцессных вызовов
            // в это же время заметно отодвигала первый кадр
            delay(1200)
            val appsToWarm = items.asSequence().flatMap { sequenceOf(it.appKey) + it.children.asSequence() }
                .filterNotNull().distinct().mapNotNull(appMap::get).take(12)
            for (app in appsToWarm) {
                repo.warmSplashColor(app)
                kotlinx.coroutines.yield()
            }
        }
    }
    // Когда значок возвращается из приложения, анимация открытия не нужна: стол должен стоять ровно, значок садится на своё место.
    // Взводим прямо в композиции: иначе один кадр значки успели бы показаться на месте и дёрнулись
    val runWave = remember(wakeCount) {
        val style = settings.homeOpenAnim
        val on = style != com.example.expressivelauncher.data.HomeOpenAnim.OFF && !fx.lite && !portal.active
        if (on) wave.arm(style, settings.unlockRippleOrigin, settings.unlockRippleSpeed, settings.unlockRippleIntensity)
        on
    }
    LaunchedEffect(wakeCount) {
        if (!runWave) return@LaunchedEffect
        if (wave.style == com.example.expressivelauncher.data.HomeOpenAnim.PIXEL) {
            // Даём системному переходу экрана блокировки освободить окно, чтобы волна стартовала уже на виду
            androidx.compose.runtime.withFrameNanos { }
            delay(50)
        }
        val dur = (wave.durationMs() / fx.speed).toInt().coerceAtLeast(120)
        androidx.compose.animation.core.animate(0f, 1f, animationSpec = androidx.compose.animation.core.tween(dur, easing = androidx.compose.animation.core.LinearEasing)) { v, _ -> wave.time = v }
    }
    val colorScheme = MaterialTheme.colorScheme

    var menu by remember { mutableStateOf<MenuTarget?>(null) }
    var drawerMenu by remember { mutableStateOf<DrawerMenuTarget?>(null) }
    // Приложения, отмеченные в шторке, чтобы вынести их на стол разом
    var drawerPicked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var showHomeMenu by remember { mutableStateOf<Offset?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }
    var showWidgets by remember { mutableStateOf(false) }
    var showWallpaperSheet by remember { mutableStateOf(false) }
    /** Виджет, вокруг которого показана рамка изменения размера. */
    var resizeId by remember { mutableStateOf<String?>(null) }
    var searchRequest by remember { mutableIntStateOf(0) }
    val aiBadgeBoundsRef = remember {
        object {
            var rect = androidx.compose.ui.geometry.Rect.Zero
        }
    }
    var aiOverlayMounted by remember { mutableStateOf(false) }
    val aiHost = remember {
        object : com.example.expressivelauncher.ai.AiHostBridge {
            var pageProvider: () -> Int = { 0 }
            var drawerOpener: () -> Unit = {}
            var widgetsOpener: () -> Unit = {}
            var wallpaperOpener: () -> Unit = {}
            var appLauncher: (AppInfo) -> Unit = {}
            var pageNavigator: (Int) -> Unit = {}
            override val currentPage: Int get() = pageProvider()
            override fun openDrawer() = drawerOpener()
            override fun openWidgetPicker() = widgetsOpener()
            override fun openWallpaperSheet() = wallpaperOpener()
            override fun launchApp(app: AppInfo) = appLauncher(app)
            override fun navigateToPage(page: Int) = pageNavigator(page)
        }
    }
    val ai = remember(vm, actions) {
        com.example.expressivelauncher.ai.AssistantController(context, scope, vm, actions, aiHost)
    }
    val wakeDetector = remember(context, ai) {
        com.example.expressivelauncher.ai.WakeWordDetector(context) { trailingCmd ->
            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
            ai.openAssistant(
                autoListen = trailingCmd.isEmpty(),
                initialCommand = trailingCmd.ifEmpty { null },
            )
        }
    }
    fun openKumo() {
        wakeDetector.stop()
        ai.openAssistant()
    }
    DisposableEffect(ai, wakeDetector) {
        onDispose {
            wakeDetector.stop()
            ai.release()
        }
    }
    LaunchedEffect(settings.aiAssistantEnabled) {
        if (!settings.aiAssistantEnabled) {
            ai.closeAssistant()
            geometry.controls.remove("ai_badge")
        }
    }
    LaunchedEffect(actions.assistSignal) {
        if (actions.assistSignal > 0 && liveSettings.aiAssistantEnabled) {
            openFolderId = null
            showHomeMenu = null
            if (drawer.isOpen) drawer.animateTo(0f, spatial)
            wakeDetector.stop()
            ai.openAssistant(autoListen = true)
        }
    }

    // Стол размывается под папкой, листами, нижним меню стола и ассистентом Kumo.
    // Компактное меню рабочего стола (Lawnchair) фон и обои за собой не размывает — размывается только сама панель
    val accentBlurAll = themeSpec.accentChrome && settings.blurEverywhere
    val isCompactHomeMenu = showHomeMenu != null && !themeSpec.glass &&
        settings.homeMenuStyle == com.example.expressivelauncher.data.HomeMenuStyle.LAWNCHAIR
    val overlayTarget = when {
        openFolderId != null -> 1f
        ai.open -> if (ai.chatExpanded) 0.72f else 0.08f
        themeSpec.accentChrome && (showWidgets || showWallpaperSheet) -> 1f
        accentBlurAll && ((showHomeMenu != null && !isCompactHomeMenu) || AppCustomize.app != null) -> 1f
        else -> 0f
    }
    val overlayBlur by animateFloatAsState(overlayTarget, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "overlayBlur")
    val blurOn = settings.blurBackground && settings.blurStrength > 0f
    // Liquid Glass: стол под папкой и меню не размывается — стекло само преломляет то, что под ним, и значки
    // должны быть видны. Полноэкранное размытие с анимируемым радиусом давало пики по 15–50 мс на кадр
    val inWindowBlur = blurOn && fx.blur && android.os.Build.VERSION.SDK_INT >= 31 && !themeSpec.glass
    val homeBackdrop = rememberBackdrop()
    val canRefractHome = themeSpec.glass && Build.VERSION.SDK_INT >= 33 &&
        (WallpaperBlur.clear != null || (CustomWallpaper.active && CustomWallpaper.image != null))
    val liveCanRefractHome by rememberUpdatedState(canRefractHome)
    val drawerBackdrop = rememberBackdrop()

    val pageCount = remember(items) { GridLogic.pageCount(items) }
    // Временная страница на время перетаскивания: состояние читается внутри лямбды,
    // иначе начало переноса перекомпоновывало бы весь экран
    val pagerState = rememberPagerState { pageCount + if (drag.item != null) 1 else 0 }
    val pinnedWidgetId by vm.pinnedWidgetId.collectAsState()
    val pinnedWidget = pinnedWidgetId?.let { id -> items.firstOrNull { it.widgetId == id } }
    LaunchedEffect(pinnedWidget) {
        pinnedWidget?.let {
            pagerState.scrollToPage(it.page)
            vm.acknowledgePinnedWidget(it.widgetId)
        }
    }
    var pagingActive by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress || abs(pagerState.currentPageOffsetFraction) > 0.008f }
            .distinctUntilChanged()
            .collectLatest { scrolling ->
                if (scrolling) {
                    pagingActive = true
                } else {
                    delay(700)
                    pagingActive = false
                }
            }
    }
    val editingLayout = editMode && !settings.lockLayout
    // Вне режима редактирования бесконечная анимация не запрашивает кадры.
    val jiggleAngle = if (editingLayout) {
        rememberInfiniteTransition(label = "jiggle").animateFloat(
            initialValue = -1.55f,
            targetValue = 1.55f,
            animationSpec = infiniteRepeatable(tween(135, easing = androidx.compose.animation.core.LinearEasing), RepeatMode.Reverse),
            label = "jiggleDeg",
        )
    } else null

    fun openDrawer(search: Boolean = false) {
        if (search) searchRequest++
        drawer.animateTo(1f, spatial)
    }
    // Пружины перехода следуют настройкам; уже идущая анимация подхватит новые на следующем развороте
    portal.animStyle = settings.launchAnimStyle
    portal.cornerPreset = settings.launchCornerPreset
    portal.specs = launchSpecs(
        expressive = settings.motion == com.example.expressivelauncher.data.MotionStyle.EXPRESSIVE,
        fx = fx,
        closeScale = settings.closeAnimScale,
        slow = settings.debugSlowLaunch,
        style = settings.launchAnimStyle,
    )
    // Выход из композиции (смена конфигурации, уничтожение активности): ни одного скрытого значка не остаётся
    DisposableEffect(portal) { onDispose { portal.reset() } }
    // Где сейчас значок источника. Читается на каждом кадре: окно сворачивается в актуальное место значка,
    // даже если сменилась страница или экран повернули. null — значка не видно, окно уйдёт в центр и растворится
    portal.locate = { source, from ->
        // Куда нарисован элемент с учётом страницы, дока и уменьшения стола под окном
        fun placed(item: HomeItem, r: androidx.compose.ui.geometry.Rect): androidx.compose.ui.geometry.Rect? {
            if (drawer.progress > 0.5f) return null
            val s = geometry.settings
            if (item.inDock) return r.takeIf { s.showDock }
            val shift = item.page - (pagerState.currentPage + pagerState.currentPageOffsetFraction)
            if (abs(shift) >= 1f) return null
            // Сетка под окном чуть уменьшена (launchRecede): окно садится туда, где значок нарисован сейчас
            val k = 1f - RECEDE_SCALE * portal.desktopProgress()
            val c = geometry.grid.center
            val moved = r.translate(shift * geometry.grid.width, 0f)
            return androidx.compose.ui.geometry.Rect(
                c.x + (moved.left - c.x) * k, c.y + (moved.top - c.y) * k,
                c.x + (moved.right - c.x) * k, c.y + (moved.bottom - c.y) * k,
            )
        }

        fun visible(item: HomeItem): androidx.compose.ui.geometry.Rect? {
            val s = geometry.settings
            return placed(item, homeLaunchBounds(item, geometry, density, s))
        }

        when (source) {
            is LaunchSource.Home -> geometry.items.firstOrNull { it.id == source.itemId }?.let(::visible)?.let { LaunchAnchor(it) }
            // Из папки окно возвращается в её значок и растворяется в миниатюре
            is LaunchSource.Folder -> geometry.items.firstOrNull { it.id == source.folderId }?.let(::visible)
                ?.let { LaunchAnchor(androidx.compose.ui.geometry.Rect(it.center, it.width * 0.2f), fade = true) }
            // Из миниатюры большой папки окно растёт и возвращается в саму миниатюру
            is LaunchSource.FolderApp -> geometry.items.firstOrNull { it.id == source.folderId }?.let { folder ->
                val index = folder.children.indexOf(source.appKey)
                if (index < 0) null else placed(folder, folderMiniRect(geometry, folder, index, density))
            }?.let { LaunchAnchor(it) }
            LaunchSource.Free -> if (drawer.progress > 0.01f) LaunchAnchor(from, visibility = ((drawer.progress - 0.5f) * 2f).coerceIn(0f, 1f)) else null
        }
    }

    fun launch(app: AppInfo, bounds: androidx.compose.ui.geometry.Rect?, source: LaunchSource = LaunchSource.Free) {
        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
        val view = hostView
        val w = view?.width ?: 0
        val h = view?.height ?: 0
        val sizePx = with(density) { 56.dp.toPx() }
        // Растянутое приложение (2×1 и т. п.) запускается из всей своей плитки, а не из квадратного значка:
        // иначе при закрытии карточка на секунду сжималась в значок 1×1
        val homeItem = (source as? LaunchSource.Home)?.let { s -> geometry.items.firstOrNull { it.id == s.itemId } }
        val tileApp = homeItem?.type == ItemType.APP && (homeItem.w > 1 || homeItem.h > 1)
        val validBounds = bounds?.takeIf { r ->
            r.left.isFinite() && r.top.isFinite() && r.right.isFinite() && r.bottom.isFinite() &&
                r.width >= 4f && r.height >= 4f &&
                (w <= 0 || (r.right > 0f && r.left < w)) &&
                (h <= 0 || (r.bottom > 0f && r.top < h))
        }
        val fallback = validBounds ?: androidx.compose.ui.geometry.Rect(
            androidx.compose.ui.geometry.Offset(w / 2f, h * 0.8f), sizePx / 2f,
        )
        val from = if (tileApp && homeItem != null) homeLaunchBounds(homeItem, geometry, density, settings) else fallback
        val rect = AndroidRect(from.left.toInt(), from.top.toInt(), from.right.toInt(), from.bottom.toInt())
        val tileCorner = with(density) { (themeSpec.uniformCorner ?: 26.dp).toPx() }
        fun start(usePortal: Boolean): Boolean {
            val launched = repo.launch(app, view, rect, portal = usePortal)
            if (!launched) {
                com.example.expressivelauncher.ui.components.LauncherToast.show(
                    context.getString(R.string.app_launch_failed, app.label),
                )
            }
            return launched
        }
        // Тема Lite и выключенная анимация: окно раскрывает система, просто и без своих слоёв поверх стола
        if (!settings.launchAnimation || !themeSpec.portalLaunch) {
            start(usePortal = false)
            return
        }
        val look = iconLook(
            repo.cachedIcon(app), settings, colorScheme, glass = themeSpec.glass,
            appStyle = com.example.expressivelauncher.data.AppStyles.of(app.key),
        )
        portal.open(
            appKey = app.key,
            source = source,
            from = from,
            look = look,
            shape = com.example.expressivelauncher.data.AppStyles.of(app.key)?.shape ?: settings.iconShape,
            endColor = repo.cachedSplashColor(app)?.let { Color(it) }
                ?: null.also { scope.launch(Dispatchers.IO) { repo.warmSplashColor(app) } },
            pauses = { actions.pauseCount },
            // Вызывается, когда карточка-портал почти заполнила экран; окно приложения проявится поверх неё
            launch = { start(usePortal = true) },
            tile = tileApp,
            iconPx = if (tileApp && homeItem != null) iconPxFor(homeItem, geometry, density, settings) else from.width,
            tileCornerPx = tileCorner,
            tileColor = look?.tileBackground,
        )
    }
    // Сворачивание окна, скрытие портала и кнопка «Домой» привязаны к жизненному циклу синхронно через хуки:
    // без запаздывающих LaunchedEffect, которые могли сработать уже после быстрого повторного открытия приложения или шторки!
    val liveSpatial by rememberUpdatedState(spatial)
    val pendingHomeClose = remember { booleanArrayOf(false) }
    DisposableEffect(actions, portal) {
        actions.resumeHook = {
            val fromHome = pendingHomeClose[0]
            pendingHomeClose[0] = false
            portal.onResumed(actions.pauseCount, keepFree = !fromHome)
            drawer.settleIfInterrupted(liveSpatial)
        }
        actions.hiddenHook = {
            portal.onHidden()
            drawer.settleIfInterrupted(liveSpatial)
        }
        actions.homePressHook = { fromForeground ->
            val launching = portal.active
            ai.closeAssistant()
            menu = null; drawerMenu = null; showHomeMenu = null; showWidgets = false; openFolderId = null
            showPlusMenu = false; editMode = false; resizeId = null
            drawerPicked = emptySet()
            selection.clear()
            if (fromForeground) {
                pendingHomeClose[0] = false
                portal.close(keepFree = false)
                if (drawer.progress > 0f || drawer.isDragging || drawer.isTargetOpen) {
                    drawer.animateTo(0f, liveSpatial)
                }
                if (!launching && pagerState.currentPage != 0) {
                    scope.launch { runCatching { pagerState.animateScrollToPage(0) } }
                }
            } else {
                // Возврат из приложения жестом «Домой»: onNewIntent приходит ДО onResume, пока окно ещё скрыто.
                // Не запускаем portal.close() впустую за кадром — пусть полная анимация закрытия начнётся
                // ровно на первом видимом кадре в resumeHook! А шторку тихо закрываем сразу.
                pendingHomeClose[0] = true
                if (drawer.progress > 0f || drawer.isDragging || drawer.isTargetOpen) {
                    drawer.snapClosed()
                }
            }
        }
        onDispose {
            actions.resumeHook = null
            actions.hiddenHook = null
            actions.homePressHook = null
        }
    }
    androidx.compose.runtime.SideEffect {
        aiHost.pageProvider = { pagerState.currentPage }
        aiHost.drawerOpener = { openDrawer(false) }
        aiHost.widgetsOpener = { showWidgets = true }
        aiHost.wallpaperOpener = { showWallpaperSheet = true }
        aiHost.appLauncher = { app -> launch(app, null) }
        aiHost.pageNavigator = { p ->
            scope.launch {
                val clamped = p.coerceIn(0, (pagerState.pageCount - 1).coerceAtLeast(0))
                pagerState.animateScrollToPage(clamped)
            }
        }
    }

    // Соседи расступаются, если палец задержался над занятой клеткой: при быстром проносе над сеткой значки стоят на месте
    val draggedItem = drag.item
    // Палец перешёл на другую клетку или на кнопку сверху
    LaunchedEffect(draggedItem?.id) {
        val dragged = draggedItem ?: return@LaunchedEffect
        snapshotFlow {
            when (val t = geometry.dropTarget(drag.pointer, dragged)) {
                is DropTarget.Action -> t.action
                is DropTarget.Cell -> listOf(t.page, t.x, t.y, t.merge)
                null -> null
            }
        }.distinctUntilChanged().drop(1).collect { key ->
            if (key != null) haptics.play(if (key is DragAction) HapticKind.CLICK else HapticKind.TICK, HapticGroup.DRAG)
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { pagerState.currentPage }.drop(1).collect { haptics.play(HapticKind.TICK, HapticGroup.PAGES) }
    }
    LaunchedEffect(Unit) {
        // С запасом от краёв: пружина у края не должна щёлкать несколько раз
        var open = false
        snapshotFlow { drawer.progress }.collect { p ->
            if (open != (p > 0.5f) && (p > 0.9f || p < 0.1f)) {
                open = p > 0.5f
                haptics.play(if (open) HapticKind.CLICK else HapticKind.TICK, HapticGroup.DRAWER)
            }
        }
    }
    LaunchedEffect(Unit) {
        // Значок сел на своё место после закрытия приложения
        snapshotFlow { portal.active }.drop(1).collect { if (!it) haptics.play(HapticKind.TICK, HapticGroup.TOUCH) }
    }
    LaunchedEffect(draggedItem?.id) {
        if (draggedItem == null) {
            // Раскладка обновится на следующем кадре: снимаем предпросмотр, когда значки уже на новых местах
            delay(160)
            drag.preview = emptyMap()
            return@LaunchedEffect
        }
        if (drag.multi) {
            // У группы соседи не расступаются заранее: все выбранные значки летят вместе
            drag.preview = emptyMap()
            return@LaunchedEffect
        }
        snapshotFlow {
            (geometry.dropTarget(drag.pointer, draggedItem) as? DropTarget.Cell)?.let { drag.effective(it, geometry.items) }
                ?.let { Triple(it.page, it.x, it.y) to it.merge }
        }.distinctUntilChanged().collectLatest { key ->
            if (key == null) {
                delay(90)
                drag.preview = emptyMap()
                return@collectLatest
            }
            val (cell, merge) = key
            val current = geometry.items
            val occupant = GridLogic.itemAt(current, cell.first, cell.second, cell.third, draggedItem.id)
            if (merge && draggedItem.type == ItemType.APP && (occupant?.type == ItemType.APP || occupant?.type == ItemType.FOLDER)) {
                // Палец прямо на значке: сразу даём спокойно создать папку (сосед возвращается на место и ждёт).
                // Если же удерживать поверх значка дольше 750 мс не отпуская — сосед плавно уступит место (как в iOS)!
                drag.preview = emptyMap()
                delay(750)
            } else {
                // Палец между значками или на краю ячейки: выдерживаем 210 мс, чтобы пронос сквозь край к центру
                // значка не сдвигал его раньше времени и не мешал созданию папки
                delay(210)
            }
            val s = geometry.settings
            val dock = cell.first == HomeItem.DOCK
            val next = GridLogic.reflow(
                current, draggedItem.id, cell.first, cell.second, cell.third,
                if (dock) 1 else draggedItem.w, if (dock) 1 else draggedItem.h,
                if (dock) s.dockCount else s.columns, if (dock) 1 else s.rows,
            ).orEmpty()
            if (next.isNotEmpty() && next != drag.preview) haptics.play(HapticKind.TICK, HapticGroup.DRAG)
            drag.preview = next
        }
    }
    LaunchedEffect(drag.landing) {
        if (drag.landing != null) { delay(400); drag.landing = null }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val screenSize = androidx.compose.ui.geometry.Size(with(density) { maxWidth.toPx() }, screenHeightPx)
        val liveHeight by rememberUpdatedState(screenHeightPx)
        val fxState by rememberUpdatedState(fx)
        val topInsetPx = WindowInsets.systemBars.getTop(density).toFloat()
        val zoneH = with(density) { 60.dp.toPx() }
        val zoneW = with(density) { maxWidth.toPx() } / 3f
        geometry.items = items
        geometry.settings = settings
        geometry.page = pagerState.currentPage
        // Список зон не пересоздаётся на каждую композицию: он меняется только с размером экрана или вырезом
        geometry.zones = remember(maxWidth, zoneW, topInsetPx) {
            DRAG_ACTIONS.mapIndexed { i, a ->
                a to androidx.compose.ui.geometry.Rect(i * zoneW, topInsetPx, (i + 1) * zoneW, topInsetPx + zoneH)
            }
        }

        val overlayBlurRadius = with(density) { (30.dp * settings.blurStrength).toPx() }
        val overlayBlurEffects = if (inWindowBlur) {
            remember(overlayBlurRadius) { arrayOfNulls<androidx.compose.ui.graphics.RenderEffect>(OVERLAY_BLUR_LEVELS + 1) }
        } else null
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = settings.wallpaperDim))
                .graphicsLayer {
                    val progress = drawer.progress.coerceIn(0f, 1f)
                    scaleX = 1f - 0.06f * progress
                    scaleY = scaleX
                    alpha = (1f - progress * 1.25f).coerceIn(0f, 1f)
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                }
                // Отдельно отслеживаем только нажатие: значок вдавливается, пока палец на нём и не сдвинулся
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (ai.open || drawer.progress > 0.02f || menu != null || openFolderId != null || showHomeMenu != null || showPlusMenu || showWidgets || showWallpaperSheet || AppCustomize.app != null) {
                            return@awaitEachGesture
                        }
                        val hit = geometry.hitTest(down.position)?.takeIf { it.type != ItemType.WIDGET } ?: return@awaitEachGesture
                        pressedState.id = hit.id
                        try {
                            while (true) {
                                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                            }
                        } finally {
                            pressedState.id = null
                        }
                    }
                }
                // Обработчик живёт долго: без ключей он запускал бы приложения с настройками и цветами первого кадра
                .pointerInput(settings, fx, colorScheme, themeSpec) {
                    var lastEmptyTap = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (ai.open || drawer.progress > 0.02f || menu != null || openFolderId != null || showHomeMenu != null || showPlusMenu || showWidgets || showWallpaperSheet || AppCustomize.app != null) {
                            return@awaitEachGesture
                        }
                        val framed = resizeId?.let { id -> geometry.items.firstOrNull { it.id == id } }
                        if (framed != null) {
                            // Ручки лежат на краях рамки: касание рядом с ней достаётся им, мимо — закрывает рамку
                            val zone = geometry.itemBounds(framed).inflate(36.dp.toPx())
                            if (!zone.contains(down.position)) resizeId = null
                            return@awaitEachGesture
                        } else if (resizeId != null) {
                            resizeId = null
                            return@awaitEachGesture
                        }
                        val onControl = geometry.isOnControl(down.position)
                        val target = if (onControl) null else geometry.hitTest(down.position)
                        val slop = viewConfiguration.touchSlop

                        // Фаза 1: ждём долгое нажатие, отпускание или сдвиг
                        var outcome = 0 // 0 — долгое нажатие, 1 — тап, 2 — сдвиг
                        var moved = Offset.Zero
                        var released = false
                        var p1Time = down.uptimeMillis
                        var p1Pos = down.position
                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val c = ev.changes.firstOrNull { it.id == down.id }
                                if (c == null || ev.changes.size > 1) { outcome = 2; break }
                                moved = c.position - down.position
                                released = !c.pressed
                                p1Time = c.uptimeMillis
                                p1Pos = c.position
                                if (moved.getDistance() > slop) { outcome = 2; break }
                                if (released) { outcome = 1; break }
                            }
                            true
                        }

                        if (outcome == 1) {
                            // Касание во время активного сдвига страниц ничего не запускает; кнопки обрабатывают нажатие сами
                            if (onControl || (pagerState.isScrollInProgress && abs(pagerState.currentPageOffsetFraction) > 0.08f)) return@awaitEachGesture
                            // В режиме выбора касание только отмечает значки, а не запускает приложение
                            if (selection.active) {
                                if (target == null) selection.clear()
                                else if (target.type == ItemType.APP || target.type == ItemType.FOLDER) {
                                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                    selection.toggle(target.id)
                                }
                                return@awaitEachGesture
                            }
                            // В режиме редактирования («тряска») тап по пустому месту завершает редактирование
                            if (editMode && target == null) {
                                editMode = false
                                showPlusMenu = false
                                return@awaitEachGesture
                            }
                            if (editMode && target != null) {
                                return@awaitEachGesture
                            }
                            val now = System.currentTimeMillis()
                            when {
                                target == null -> {
                                    if (now - lastEmptyTap < 320) {
                                        lastEmptyTap = 0
                                        actions.perform(liveSettings.doubleTap, { openDrawer() }, { openDrawer(true) }, ::openKumo)
                                    } else lastEmptyTap = now
                                }
                                target.type == ItemType.APP -> launch(
                                    liveApps[target.appKey] ?: return@awaitEachGesture,
                                    homeLaunchBounds(target, geometry, density, liveSettings),
                                    LaunchSource.Home(target.id),
                                )
                                target.type == ItemType.FOLDER -> {
                                    // Большая папка: миниатюра запускает приложение сразу, пустое место — открывает папку
                                    val spot = folderAppAt(geometry, target, down.position, density)
                                    val mini = spot?.first?.let { liveApps[it] }
                                    if (spot != null && mini != null) {
                                        launch(mini, spot.second, LaunchSource.FolderApp(target.id, mini.key))
                                    } else {
                                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                        openFolderId = target.id
                                    }
                                }
                                target.type == ItemType.CLOCK -> { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); actions.openClock() }
                                else -> Unit
                            }
                            return@awaitEachGesture
                        }

                        if (outcome == 2) {
                            // Вертикальный свайп обрабатываем сами; горизонтальный отдаём пейджеру
                            val vertical = abs(moved.y) > abs(moved.x) * 1.3f &&
                                !onControl && target?.type != ItemType.WIDGET && !pagerState.isScrollInProgress &&
                                portal.phase != LaunchPhase.Opening
                            if (!vertical || liveHeight <= 1f) return@awaitEachGesture
                            val up = moved.y < 0
                            val action = if (up) liveSettings.swipeUp else liveSettings.swipeDown
                            if (action == GestureAction.NONE) return@awaitEachGesture
                            val follow = up && action == GestureAction.DRAWER
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            tracker.addPosition(p1Time, p1Pos)
                            var lastY = down.position.y + moved.y
                            var totalY = moved.y
                            var velocity = 0f
                            var settled = false
                            try {
                                if (follow) drawer.dragBy(-moved.y / (liveHeight * 0.8f))
                                // Палец мог уже оторваться в первой фазе (события пришли пачкой) — тогда ждать больше нечего
                                if (!released) {
                                    while (true) {
                                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        tracker.addPosition(c.uptimeMillis, c.position)
                                        // смещение до точки отрыва тоже считаем: при редких событиях это большая часть жеста
                                        val dy = c.position.y - lastY
                                        lastY = c.position.y
                                        totalY += dy
                                        if (follow) drawer.dragBy(-dy / (liveHeight * 0.8f))
                                        if (!c.pressed) break
                                        c.consume()
                                    }
                                    velocity = -tracker.calculateVelocity().y / liveHeight
                                } else if (follow) {
                                    velocity = if (up) 3f else -3f
                                }
                                if (follow) {
                                    settled = true
                                    drawer.settle(velocity, liveSpatial, openThreshold = 0.3f)
                                } else if (abs(totalY) > slop * 4 && (totalY < 0) == up) {
                                    actions.perform(action, { openDrawer() }, { openDrawer(true) }, ::openKumo)
                                }
                            } finally {
                                // Если жест прервался (запуск приложения, потеря фокуса, смена темы), доводим шторку до края
                                if (follow && !settled) {
                                    drawer.settle(velocity, liveSpatial, openThreshold = 0.3f)
                                }
                            }
                            return@awaitEachGesture
                        }

                        // Долгое нажатие
                        if (onControl) return@awaitEachGesture
                        val selecting = selection.active
                        if (selecting) {
                            if (target == null) {
                                selection.clear()
                                return@awaitEachGesture
                            }
                            if (target.type != ItemType.APP && target.type != ItemType.FOLDER) return@awaitEachGesture
                            if (!selection.contains(target.id)) selection.add(target.id)
                            if (liveSettings.lockLayout) return@awaitEachGesture
                            haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                        } else {
                            haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                            if (target == null) {
                                // В Liquid Glass зажатие пустого места включает режим редактирования iOS 26 («+» и «Готово»);
                                // если раскладка заблокирована — сразу раскрываем меню «+», чтобы настройки всегда были под рукой.
                                if (themeSpec.glass) {
                                    scope.launch {
                                        if (liveCanRefractHome) runCatching { homeBackdrop.captureFresh() }
                                        editMode = true
                                        showPlusMenu = liveSettings.lockLayout
                                    }
                                } else {
                                    showHomeMenu = down.position
                                }
                                return@awaitEachGesture
                            }
                            val bounds = geometry.itemBounds(target)
                            menu = MenuTarget(target, bounds)
                            // Рамку изменения размера получают виджеты и большие папки: размер тянется за края
                            val resizable = target.type == ItemType.WIDGET || (target.type == ItemType.FOLDER && target.largeFolder)
                            if (resizable && !liveSettings.lockLayout) resizeId = target.id
                            if (liveSettings.lockLayout) return@awaitEachGesture
                        }
                        val dragTarget = target ?: return@awaitEachGesture
                        var dragging = false
                        var edgeJob: kotlinx.coroutines.Job? = null
                        // Жест может оборваться: значок не должен остаться поднятым
                        try {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                c.consume()
                                if (!c.pressed) {
                                    if (dragging) {
                                        val raw = geometry.dropTarget(c.position, dragTarget)
                                        // Группу не сливаем с папкой: несколько значков должны просто лечь рядом
                                        val t = if (drag.multi && raw is DropTarget.Cell) raw.copy(merge = false) else raw
                                        haptics.play(HapticKind.DROP, HapticGroup.DRAG)
                                        val group = drag.all
                                        val ids = drag.ids
                                        val groupIds = listOf(dragTarget.id) + drag.extra.map { it.id }
                                        // Значок долетает из точки отпускания, даже если вернулся на старое место
                                        if (!drag.multi && !(t is DropTarget.Action && t.action == DragAction.REMOVE)) {
                                            drag.landing = Landing(dragTarget.id, c.position)
                                        }
                                        when (t) {
                                            is DropTarget.Cell ->
                                                if (drag.multi) vm.dropMany(groupIds, t.page, t.x, t.y)
                                                else vm.drop(dragTarget.id, t.page, t.x, t.y, drag.effective(t, geometry.items).merge)
                                            is DropTarget.Action -> when (t.action) {
                                                DragAction.REMOVE ->
                                                    if (drag.multi) vm.removeItems(ids) else vm.removeItem(dragTarget.id)
                                                DragAction.APP_INFO ->
                                                    liveApps[dragTarget.appKey]?.let { repo.openAppInfo(it, null) }
                                                DragAction.UNINSTALL ->
                                                    if (drag.multi) group.forEach { g ->
                                                        liveApps[g.appKey]?.takeIf { !it.isSystem }?.let { repo.uninstall(it) }
                                                    } else liveApps[dragTarget.appKey]?.takeIf { !it.isSystem }?.let { repo.uninstall(it) }
                                            }
                                            null -> Unit
                                        }
                                        if (selecting) selection.clear()
                                    }
                                    break
                                }
                                if (!dragging && (c.position - down.position).getDistance() > slop * 1.5f) {
                                    dragging = true
                                    menu = null
                                    drag.item = dragTarget
                                    drag.extra = if (selecting) geometry.items.filter {
                                        it.id != dragTarget.id && selection.contains(it.id) &&
                                            (it.type == ItemType.APP || it.type == ItemType.FOLDER)
                                    } else emptyList()
                                    drag.preview = emptyMap()
                                    haptics.play(HapticKind.CLICK, HapticGroup.DRAG)
                                }
                                if (dragging) {
                                    drag.pointer = c.position
                                    // Второй палец во время переноса добавляет ещё один значок к группе
                                    val iconGroup = dragTarget.type == ItemType.APP || dragTarget.type == ItemType.FOLDER
                                    for (ch in ev.changes) {
                                        if (ch.id == down.id || !ch.pressed || ch.previousPressed) continue
                                        val add = geometry.hitTest(ch.position)
                                        if (iconGroup && add != null && (add.type == ItemType.APP || add.type == ItemType.FOLDER) &&
                                            add.id != dragTarget.id && !drag.contains(add.id)
                                        ) {
                                            drag.extra = drag.extra + add
                                            if (selecting) selection.add(add.id)
                                            haptics.play(HapticKind.CLICK, HapticGroup.DRAG)
                                        }
                                    }
                                    val g = geometry.grid
                                    val edge = when {
                                        !g.contains(c.position) -> 0
                                        c.position.x < g.left + 36.dp.toPx() -> -1
                                        c.position.x > g.right - 36.dp.toPx() -> 1
                                        else -> 0
                                    }
                                    if (edge == 0) { edgeJob?.cancel(); edgeJob = null }
                                    else if (edgeJob == null) {
                                        edgeJob = scope.launch {
                                            delay(550)
                                            while (true) {
                                                val next = pagerState.currentPage + edge
                                                if (next in 0 until pagerState.pageCount) pagerState.animateScrollToPage(next)
                                                delay(750)
                                            }
                                        }
                                    }
                                }
                            }
                        } finally {
                            edgeJob?.cancel()
                            drag.item = null
                            drag.extra = emptyList()
                        }
                    }
                },
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    // Размываем только содержимое стола: меню и перетаскиваемый значок лежат выше и остаются чёткими
                    .then(
                        if (overlayBlurEffects == null) Modifier else Modifier.graphicsLayer {
                            val level = (overlayBlur * OVERLAY_BLUR_LEVELS).roundToInt().coerceIn(0, OVERLAY_BLUR_LEVELS)
                            renderEffect = if (level == 0) null else overlayBlurEffects[level] ?: run {
                                val radius = overlayBlurRadius * level / OVERLAY_BLUR_LEVELS
                                androidx.compose.ui.graphics.BlurEffect(radius, radius, androidx.compose.ui.graphics.TileMode.Decal)
                                    .also { overlayBlurEffects[level] = it }
                            }
                        }
                    )
                    // Стеклянные панели поверх стола (выбор, зоны переноса, меню) размывают именно это содержимое
                    .backdropSource(homeBackdrop)
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = settings.gridPadding.dp)
                        .onGloballyPositioned { geometry.grid = it.boundsInRoot() }
                        // Слой внутри измеренной области: геометрия касаний и цели закрытия не зависят от анимации
                        .launchRecede(portal),
                ) {
                    val cellW = maxWidth / settings.columns
                    val cellH = maxHeight / settings.rows
                    val byPage = remember(items) { items.filter { !it.inDock }.groupBy { it.page } }
                    val transition = if (fx.lite) PageTransition.SLIDE else settings.pageTransition
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        key = { it },
                        userScrollEnabled = !drag.active,
                        // Соседняя страница остаётся в композиции: при перелистывании её виджеты и значки уже готовы
                        beyondViewportPageCount = if (fx.lite) 0 else 1,
                    ) { page ->
                        val widgetsVisible = remember(page, pagerState, drawer) {
                            derivedStateOf {
                                drawer.progress < 0.8f &&
                                    (pagerState.isScrollInProgress || pagerState.settledPage == page)
                            }
                        }
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                // Во время листания RenderThread сдвигает готовый слой с тенями, масками и текстом.
                                val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                                val amount = abs(offset).coerceIn(0f, 1f)
                                if (amount == 0f) return@graphicsLayer
                                applyPageTransition(transition, offset.coerceIn(-1f, 1f), amount)
                                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                            },
                        ) {
                            for (item in byPage[page].orEmpty()) {
                                key(item.id) {
                                    HomeCell(
                                        item = item, appMap = appMap, vm = vm,
                                        cellW = cellW, cellH = cellH,
                                        hidden = { drag.contains(item.id) },
                                        selection = selection,
                                        pressedState = pressedState,
                                        wave = wave,
                                        wakeCount = wakeCount,
                                        drag = drag,
                                        geometry = geometry,
                                        portal = portal,
                                        editMode = editingLayout,
                                        jiggleAngle = { jiggleAngle?.value ?: 0f },
                                        widgetsVisible = widgetsVisible,
                                        onQuickResize = { resizeId = item.id },
                                    )
                                }
                            }
                        }
                    }
                }
                // Размещение кнопки вызова Кумо по выбору пользователя:
                // SEARCH_BAR (в строке поиска — по умолчанию), FLOATING_CORNER (поверх стола справа над доком — НЕ сдвигает сетку!),
                // PAGE_INDICATOR (рядом с точками страниц, НЕ сдвигая сами точки от центра!) или HIDDEN.
                val aiPlacement = settings.aiButtonPlacement
                val drawerClosed by remember(drawer) { derivedStateOf { drawer.progress == 0f } }
                val aiIdleOk = showDesktopPlugin && drawerClosed && !portal.active && openFolderId == null && !showWidgets && !showWallpaperSheet
                val canShowInSearchBar = settings.aiAssistantEnabled && aiPlacement == com.example.expressivelauncher.data.AiButtonPlacement.SEARCH_BAR && settings.showSearchPill
                val showIndicatorDots = settings.showPageIndicator && (!themeSpec.glass || (!settings.showSearchPill && pagingActive)) && pageCount > 1
                val showAiBesideIndicator = settings.aiAssistantEnabled &&
                    aiPlacement == com.example.expressivelauncher.data.AiButtonPlacement.PAGE_INDICATOR &&
                    (!themeSpec.glass || !settings.showSearchPill)
                if (showIndicatorDots || showAiBesideIndicator) {
                    Box(Modifier.fillMaxWidth().launchRecede(portal, scaleBy = 0f)) {
                        PageIndicator(
                            current = pagerState.currentPage,
                            count = pageCount,
                            showDots = showIndicatorDots,
                            trailing = if (showAiBesideIndicator) {
                                {
                                    com.example.expressivelauncher.ui.assistant.AssistantDockBadge(
                                        controller = ai,
                                        animateIdle = aiIdleOk,
                                        badgeStyle = com.example.expressivelauncher.ui.assistant.AiBadgeStyle.INDICATOR,
                                        onPositioned = {
                                            aiBadgeBoundsRef.rect = it
                                            geometry.controls["ai_badge"] = it
                                        },
                                        onClick = ::openKumo,
                                    )
                                }
                            } else null,
                        )
                    }
                }
                Box(Modifier.homeDeckMotion(wave).launchDim(portal, blur = inWindowBlur)) {
                    BottomDeck(
                        items = items,
                        appMap = appMap,
                        vm = vm,
                        geometry = geometry,
                        drag = drag,
                        selection = selection,
                        portal = portal,
                        pressedState = pressedState,
                        wave = wave,
                        editMode = editingLayout,
                        jiggleAngle = { jiggleAngle?.value ?: 0f },
                        showDotsInPill = themeSpec.glass && settings.showPageIndicator && (pagingActive || editMode) && pageCount > 1,
                        currentPage = pagerState.currentPage,
                        pageCount = pageCount,
                        onSearch = { openDrawer(search = true) },
                        onLongSearch = {
                            openDrawer(search = !themeSpec.glass)
                        },
                        onApps = { openDrawer() },
                        onLaunchApp = { app, rect -> launch(app, rect) },
                        searchBarAiBadge = if (canShowInSearchBar && !themeSpec.glass) {
                            {
                                com.example.expressivelauncher.ui.assistant.AssistantDockBadge(
                                    controller = ai,
                                    animateIdle = aiIdleOk,
                                    badgeStyle = com.example.expressivelauncher.ui.assistant.AiBadgeStyle.SEARCH_BAR,
                                    onPositioned = {
                                        aiBadgeBoundsRef.rect = it
                                        geometry.controls["ai_badge"] = it
                                    },
                                    onClick = ::openKumo,
                                )
                            }
                        } else null,
                        liquidAiBadge = if (themeSpec.glass && settings.showSearchPill && settings.aiAssistantEnabled &&
                            (aiPlacement == com.example.expressivelauncher.data.AiButtonPlacement.SEARCH_BAR || aiPlacement == com.example.expressivelauncher.data.AiButtonPlacement.PAGE_INDICATOR)
                        ) {
                            {
                                com.example.expressivelauncher.ui.assistant.AssistantDockBadge(
                                    controller = ai,
                                    animateIdle = aiIdleOk,
                                    badgeStyle = com.example.expressivelauncher.ui.assistant.AiBadgeStyle.INDICATOR,
                                    onPositioned = {
                                        aiBadgeBoundsRef.rect = it
                                        geometry.controls["ai_badge"] = it
                                    },
                                    onClick = ::openKumo,
                                )
                            }
                        } else null,
                    )
                }
                Spacer(Modifier.height(6.dp))
            }

            CompositionLocalProvider(LocalBackdrop provides homeBackdrop) {
            if (drag.active) DragLayer(drag, geometry, items, appMap)

            // ---------- Меню элемента ----------
            val m = menu
            val captureForMenu = canRefractHome || (themeSpec.accentChrome && settings.blurEverywhere && blurOn)
            if (m != null && captureForMenu) {
                DisposableEffect(homeBackdrop) {
                    homeBackdrop.attach()
                    onDispose { homeBackdrop.detach() }
                }
            }
            LaunchedEffect(m, captureForMenu) {
                if (m != null && captureForMenu) homeBackdrop.captureFresh()
            }
            if (m != null) {
                val openedAt = remember(m) { android.os.SystemClock.uptimeMillis() }
                Box(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitEachGesture {
                            val d = awaitFirstDown(requireUnconsumed = false)
                            // Второй палец или ладонь сразу после долгого нажатия не закрывают меню
                            if (d.uptimeMillis - openedAt < MENU_GUARD_MS) return@awaitEachGesture
                            menu = null
                            resizeId = null
                        }
                    },
                )
            }
            // Рамка изменения размера виджета: в Liquid Glass — ТОЛЬКО белая угловая дуга справа снизу;
            // в Expressive и Lite — классическая рамка с 4 ручками по сторонам
            val resizing = resizeId?.let { id -> items.firstOrNull { it.id == id } }
            if (resizing != null && !drag.active && resizing.page == pagerState.currentPage) {
                if (themeSpec.glass) {
                    LiquidCornerResizeOverlay(
                        item = resizing,
                        geometry = geometry,
                        columns = settings.columns,
                        rows = settings.rows,
                        onStart = { menu = null },
                        onBounds = { x, y, w, h ->
                            val ok = vm.setItemBounds(resizing.id, x, y, w, h)
                            if (ok) haptics.play(HapticKind.TICK, HapticGroup.DRAG)
                            ok
                        },
                    )
                } else {
                    WidgetResizeFrame(
                        item = resizing,
                        geometry = geometry,
                        columns = settings.columns,
                        rows = settings.rows,
                        onStart = { menu = null },
                        onBounds = { x, y, w, h ->
                            val ok = vm.setItemBounds(resizing.id, x, y, w, h)
                            if (ok) haptics.play(HapticKind.TICK, HapticGroup.DRAG)
                            ok
                        },
                    )
                }
            }
            LaunchedEffect(drag.active) { if (drag.active) resizeId = null }
            AnimatedAnchoredMenu(menu, { it.anchor }, screenSize) { t ->
                ItemMenu(
                    item = t.item,
                    app = t.item.appKey?.let(appMap::get),
                    vm = vm,
                    onDismiss = { menu = null },
                    onOpenFolder = { openFolderId = it },
                    onLaunchShortcut = { s -> repo.startShortcut(s, null) },
                    onChangeIcon = actions::pickAppIcon,
                    onSelect = { selection.add(t.item.id) },
                    onResize = if (!settings.lockLayout && !t.item.inDock && t.item.type == ItemType.APP) {
                        { resizeId = t.item.id }
                    } else null,
                    onEditHome = if (!settings.lockLayout) {
                        {
                            menu = null
                            scope.launch {
                                if (canRefractHome) runCatching { homeBackdrop.captureFresh() }
                                editMode = true
                                showPlusMenu = false
                            }
                        }
                    } else null,
                    onConfigureWidget = actions::reconfigureWidget,
                )
            }

            // ---------- Настройка значка приложения ----------
            val styled = AppCustomize.app
            // Из меню приложений: шторка уходит, панель настройки открывается над столом
            val closeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            LaunchedEffect(styled) { if (styled != null && drawer.progress > 0f) drawer.animateTo(0f, closeSpec) }
            AnimatedVisibility(
                visible = styled != null,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                val last = remember { arrayOfNulls<AppInfo>(1) }
                (styled ?: last[0])?.let { a ->
                    last[0] = a
                    AppStyleSheet(a, vm, onChangeIcon = actions::pickAppIcon, onDismiss = { AppCustomize.app = null })
                }
            }

            // ---------- Своё меню обоев ----------
            AnimatedVisibility(
                visible = showWallpaperSheet,
                enter = if (themeSpec.glass) {
                    fadeIn(tween(200)) +
                        scaleIn(androidx.compose.animation.core.spring(0.80f, 350f), initialScale = 0.93f) +
                        slideInVertically(androidx.compose.animation.core.spring(0.80f, 350f)) { it / 10 }
                } else fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = if (themeSpec.glass) {
                    fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.95f)
                } else fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                WallpaperSheet(vm, onDismiss = { showWallpaperSheet = false }, onSystemPicker = { showWallpaperSheet = false; actions.pickWallpaper() })
            }

            // ---------- Меню пустого места ----------
            var lastHomeMenuAnchor by remember { mutableStateOf(Offset.Zero) }
            showHomeMenu?.let { lastHomeMenuAnchor = it }
            val captureForHomeMenu = showHomeMenu != null && themeSpec.accentChrome && settings.blurEverywhere && blurOn
            if (captureForHomeMenu) {
                DisposableEffect(homeBackdrop) {
                    homeBackdrop.attach()
                    onDispose { homeBackdrop.detach() }
                }
            }
            LaunchedEffect(captureForHomeMenu, showHomeMenu) {
                if (captureForHomeMenu) homeBackdrop.captureFresh()
            }
            AnimatedVisibility(
                visible = showHomeMenu != null,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                HomeMenu(
                    vm = vm,
                    anchor = lastHomeMenuAnchor,
                    onDismiss = { showHomeMenu = null },
                    onWidgets = { showHomeMenu = null; showWidgets = true },
                    onWallpaper = { showHomeMenu = null; showWallpaperSheet = true },
                    onApps = { showHomeMenu = null; openDrawer() },
                    onSettings = { showHomeMenu = null; actions.openSettings() },
                )
            }
            }
        }

        // Удерживаем снимок живым всё время editMode (перенос значка не сбрасывает фон «+» и «Готово»)
        // и размещаем оверлей ВНЕ .pointerInput стола, чтобы касания по «+» и «Готово» никогда не перехватывались сеткой
        if (editMode && canRefractHome) {
            DisposableEffect(homeBackdrop) {
                homeBackdrop.attach()
                onDispose { homeBackdrop.detach() }
            }
        }
        LaunchedEffect(editMode, canRefractHome, pagerState.currentPage, items, drag.active) {
            if (editMode && canRefractHome && !drag.active) runCatching { homeBackdrop.captureFresh() }
        }
        CompositionLocalProvider(LocalBackdrop provides homeBackdrop) {
            AnimatedVisibility(
                visible = editMode && !drag.active,
                enter = fadeIn(tween(190)) + slideInVertically(androidx.compose.animation.core.spring(0.76f, 380f)) { -it / 3 },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 },
            ) {
                HomeEditOverlay(
                    plusOpen = showPlusMenu,
                    onTogglePlus = { showPlusMenu = !showPlusMenu },
                    onDismissPlus = { showPlusMenu = false },
                    onDone = { editMode = false; showPlusMenu = false; resizeId = null },
                    onAddWidget = { showPlusMenu = false; editMode = false; showWidgets = true },
                    onCustomize = { showPlusMenu = false; editMode = false; actions.openSettings() },
                    onWallpaper = { showPlusMenu = false; editMode = false; showWallpaperSheet = true },
                    geometry = geometry,
                )
            }
        }

        // ---------- Выбор нескольких значков ----------
        // Выделение читается внутри панели, а не в теле стола: отметка значка перекомпоновывает только её,
        // а сами клетки обновляются своими derivedStateOf
        SelectionBarHost(
            selection = selection,
            drag = drag,
            canShow = menu == null && showHomeMenu == null && openFolderId == null,
            backdrop = homeBackdrop,
            onRemove = { ids -> vm.removeItems(ids); selection.clear() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(top = 8.dp),
        )

        // ---------- Назад ----------
        // Обработчик всегда включён: на самом столе «Назад» ничего не закрывает. Без этого система
        // завершала активность, и лаунчер на мгновение закрывался (или падал, если он не был домашним)
        BackHandler {
            when {
                portal.phase == LaunchPhase.Opening || portal.phase == LaunchPhase.Open -> portal.close(keepFree = true)
                AppCustomize.app != null -> AppCustomize.app = null
                showWallpaperSheet -> showWallpaperSheet = false
                showPlusMenu -> showPlusMenu = false
                editMode -> { editMode = false; resizeId = null }
                menu != null -> menu = null
                drawerMenu != null -> drawerMenu = null
                drawerPicked.isNotEmpty() -> drawerPicked = emptySet()
                showHomeMenu != null -> showHomeMenu = null
                showWidgets -> showWidgets = false
                openFolderId != null -> openFolderId = null
                drawer.progress > 0f -> drawer.animateTo(0f, spatial)
                selection.active -> selection.clear()
                pagerState.currentPage != 0 -> scope.launch { pagerState.animateScrollToPage(0) }
                // Уже на первом экране: остаёмся на столе
                else -> Unit
            }
        }

        // ---------- Шторка ----------
        // Меню держим в композиции: его первое построение на старте жеста давало заметный рывок.
        // Закрытое меню не рисуется (прозрачно и за пределами экрана) и не получает касаний.
        val appsLoaded by repo.loaded.collectAsState()
        if (appsLoaded || apps.isNotEmpty()) {
            AppDrawer(
                vm = vm,
                drawer = drawer,
                screenHeightPx = screenHeightPx,
                searchRequest = searchRequest,
                actions = actions,
                onLaunch = ::launch,
                onMenu = { app, rect -> drawerMenu = DrawerMenuTarget(app, rect) },
                picked = drawerPicked,
                onPick = { app ->
                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                    drawerPicked = if (app.key in drawerPicked) drawerPicked - app.key else drawerPicked + app.key
                },
                onClearPicked = { drawerPicked = emptySet() },
                menuOpen = drawerMenu != null,
                drawerBackdrop = drawerBackdrop,
                onAddPicked = {
                    // Порядок — как в шторке, а не в порядке нажатий
                    val chosen = apps.filter { it.key in drawerPicked }.sortedBy { it.sortKey }
                    val page = vm.addApps(chosen)
                    drawerPicked = emptySet()
                    haptics.play(HapticKind.DROP, HapticGroup.DRAG)
                    drawer.animateTo(0f, spatial)
                    if (page != null) scope.launch { pagerState.animateScrollToPage(page) }
                },
            )
        }
        // Шторку закрыли: отметки не должны дожидаться следующего открытия
        LaunchedEffect(Unit) {
            snapshotFlow { drawer.progress <= 0.001f }.distinctUntilChanged().collect { closed ->
                if (closed) {
                    drawerPicked = emptySet()
                    searchRequest = 0
                }
            }
        }
        val glassTheme = themeSpec.glass
        LaunchedEffect(glassTheme) {
            // Обои размывает сама система, если устройство умеет. Включаем одним вызовом: это межпроцессная операция, а плавность обеспечивает система.
            // Liquid Glass: под папкой обои не размываются (стекло папки преломляет чёткий стол), под выбором виджетов — да
            snapshotFlow {
                val s = liveSettings
                val under = if (glassTheme) drawer.progress else maxOf(drawer.progress, overlayBlur)
                // Expressive: «Размытие везде» размывает фон под нижним меню стола и настройкой значка;
                // для компактного меню стола и меню приложений размытие рисуется только на самой панели
                val compactHome = showHomeMenu != null && !glassTheme &&
                    s.homeMenuStyle == com.example.expressivelauncher.data.HomeMenuStyle.LAWNCHAIR
                val menus = themeSpec.accentChrome && s.blurEverywhere &&
                    ((showHomeMenu != null && !compactHome) || AppCustomize.app != null)
                val sheets = !glassTheme && (showWidgets || (themeSpec.accentChrome && showWallpaperSheet))
                if (!s.blurBackground || s.blurStrength <= 0f) 0
                else if (under > 0.06f || sheets || menus) (40f * s.blurStrength).roundToInt() else 0
            }.distinctUntilChanged().collect { step ->
                actions.setBlur(step)
            }
        }

        drawerMenu?.let { dm ->
            val openedAt = remember(dm) { android.os.SystemClock.uptimeMillis() }
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitEachGesture {
                        val d = awaitFirstDown(requireUnconsumed = false)
                        if (d.uptimeMillis - openedAt >= MENU_GUARD_MS) drawerMenu = null
                    }
                },
            )
        }
        AnimatedAnchoredMenu(drawerMenu, { it.anchor }, screenSize) { dm ->
            // Меню значка в шторке лежит над размытым списком: снимок чёткого списка давал резкие сдвинутые значки
            // внутри стекла. Здесь стекло матовое — на размытой копии обоев, как остальные панели шторки
            CompositionLocalProvider(LocalBackdrop provides null) {
            DrawerAppMenu(
                app = dm.app,
                alreadyOnHome = vm.isOnHome(dm.app.key),
                vm = vm,
                onDismiss = { drawerMenu = null },
                onAdded = { drawerMenu = null; drawer.animateTo(0f, spatial) },
                onShortcut = { s -> repo.startShortcut(s, null) },
                onChangeIcon = actions::pickAppIcon,
                onSelect = { drawerPicked = drawerPicked + dm.app.key },
            )
            }
        }

        // ---------- Папка ----------
        val folder = items.firstOrNull { it.id == openFolderId && it.type == ItemType.FOLDER }
        // Папка распалась, когда из неё вынули предпоследнее приложение: пустое окно и размытие оставаться не должны
        LaunchedEffect(folder == null, openFolderId) { if (folder == null) openFolderId = null }
        // Закрывающаяся папка: пока её форма втягивается в плитку, окно остаётся в композиции
        var closingFolder by remember { mutableStateOf<HomeItem?>(null) }
        if (folder != null) closingFolder = null
        val shownFolder = folder ?: closingFolder
        if (shownFolder != null) {
            val open = folder != null
            CompositionLocalProvider(LocalBackdrop provides homeBackdrop) {
                // Папка «вытекает» из плитки: её точный прямоугольник — начало формы
                FolderOverlay(
                    folder = shownFolder, appMap = appMap, vm = vm,
                    source = folderTile(geometry, shownFolder, density),
                    open = open,
                    onClosed = { closingFolder = null },
                    onDismiss = { if (open) { closingFolder = shownFolder; openFolderId = null } },
                    onLaunch = { app, rect ->
                        closingFolder = shownFolder
                        openFolderId = null
                        launch(app, rect, LaunchSource.Folder(shownFolder.id))
                    },
                    onAppInfo = { repo.openAppInfo(it, null) },
                    onDropOutside = { app, point ->
                        if (open && geometry.cellW > 0 && geometry.cellH > 0) {
                            val x = ((point.x - geometry.grid.left) / geometry.cellW).toInt().coerceIn(0, settings.columns - 1)
                            val y = ((point.y - geometry.grid.top) / geometry.cellH).toInt().coerceIn(0, settings.rows - 1)
                            vm.removeFromFolder(shownFolder.id, app.key, Triple(geometry.page, x, y))
                            closingFolder = shownFolder
                            openFolderId = null
                        }
                    },
                )
            }
        }

        // ---------- Выбор виджета ----------
        AnimatedVisibility(
            visible = showWidgets,
            enter = if (themeSpec.glass) {
                fadeIn(tween(200)) +
                    slideInVertically(androidx.compose.animation.core.spring(0.80f, 340f)) { it / 3 } +
                    scaleIn(androidx.compose.animation.core.spring(0.80f, 340f), initialScale = 0.94f)
            } else fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 4 },
            exit = if (themeSpec.glass) {
                fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 4 }
            } else fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 4 },
        ) {
            WidgetPicker(
                vm = vm,
                onDismiss = { showWidgets = false },
                onPick = { info ->
                    showWidgets = false
                    val cellWDp = with(density) { (geometry.cellW).toDp().value }.coerceAtLeast(40f)
                    val cellHDp = with(density) { (geometry.cellH).toDp().value }.coerceAtLeast(40f)
                    val w = (if (Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0) info.targetCellWidth
                        else ceil(info.minWidth / density.density / cellWDp).toInt()).coerceIn(1, settings.columns)
                    val h = (if (Build.VERSION.SDK_INT >= 31 && info.targetCellHeight > 0) info.targetCellHeight
                        else ceil(info.minHeight / density.density / cellHDp).toInt()).coerceIn(1, settings.rows)
                    actions.addWidget(info, w, h, pagerState.currentPage)
                },
            )
        }

        // Обои плывут вслед за страницами; цвет значков строки состояния зависит от того, что под ней
        LaunchedEffect(Unit) {
            snapshotFlow { (pagerState.currentPage + pagerState.currentPageOffsetFraction) to pagerState.pageCount }
                // Межпроцессный вызов на каждый кадр нельзя делать в главном потоке; пропущенные значения не важны.
                // В режиме энергосбережения обои не гоняем: сдвигаем их один раз, когда страница встала
                .conflate()
                .collect { (position, pages) -> withContext(Dispatchers.Default) { actions.setWallpaperScroll(position, pages) } }
        }
        // Стекло сдвигает свой кусок размытых обоев так же, как система сдвигает сами обои (параллакс без пересчёта размытия)
        LaunchedEffect(Unit) {
            snapshotFlow {
                val steps = (pagerState.pageCount - 1).coerceAtLeast(1)
                // Свои обои можно не листать: тогда они стоят по центру
                if (!com.example.expressivelauncher.ui.components.CustomWallpaper.parallaxOn) 0.5f
                else ((pagerState.currentPage + pagerState.currentPageOffsetFraction) / steps).coerceIn(0f, 1f)
            }.collect { com.example.expressivelauncher.ui.components.WallpaperBlur.parallax = it }
        }
        val drawerVisible by remember { derivedStateOf { drawer.progress > 0.5f } }
        val overSurface = drawerVisible || showWallpaperSheet
        LaunchedEffect(overSurface) { actions.setOverSurface(overSurface) }

        val desktopUnobstructed by remember {
            derivedStateOf {
                !ai.open && drawer.progress == 0f && !portal.active && !showWidgets && !showWallpaperSheet &&
                    !editMode && openFolderId == null && showHomeMenu == null && menu == null &&
                    AppCustomize.app == null && !drag.active
            }
        }
        // Голосовой вызов «Кумо»: работает ТОЛЬКО пока пользователь на рабочем столе (ON_RESUME..ON_PAUSE),
        // при уходе в приложение или блокировке экрана микрофон полностью освобождается (0% расхода батареи).
        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        var homeResumed by remember { mutableStateOf(true) }
        DisposableEffect(lifecycleOwner) {
            val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
                when (ev) {
                    androidx.lifecycle.Lifecycle.Event.ON_RESUME -> homeResumed = true
                    androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                        homeResumed = false
                        wakeDetector.stop()
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(obs)
            onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
        }
        val wakeActive = homeResumed && showDesktopPlugin && desktopUnobstructed &&
            settings.aiAssistantEnabled && settings.aiWakeWordEnabled && !ai.open
        LaunchedEffect(wakeActive) {
            if (wakeActive) wakeDetector.start() else wakeDetector.stop()
        }
        LaunchedEffect(settings.aiButtonPlacement) {
            if (settings.aiButtonPlacement == com.example.expressivelauncher.data.AiButtonPlacement.HIDDEN) {
                aiBadgeBoundsRef.rect = androidx.compose.ui.geometry.Rect.Zero
                geometry.controls.remove("ai_badge")
            }
        }
        DesktopPluginView(
            visible = showDesktopPlugin && desktopUnobstructed,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 96.dp, end = 12.dp),
        )
        // Плавающая кнопка Кумо «Справа над доком» — лежит ПОВЕРХ сетки (в overlay),
        // поэтому НИКОГДА не сдвигает рабочий стол вверх ни в Liquid Glass, ни в Lite, ни в Expressive!
        val showAiFloatingOverlay = settings.aiAssistantEnabled && desktopUnobstructed && (
            settings.aiButtonPlacement == com.example.expressivelauncher.data.AiButtonPlacement.FLOATING_CORNER ||
                (settings.aiButtonPlacement == com.example.expressivelauncher.data.AiButtonPlacement.SEARCH_BAR && !settings.showSearchPill)
            )
        if (showAiFloatingOverlay) {
            val dockBottomDistDp = with(density) {
                val top = geometry.dock.top
                if (top > screenHeightPx * 0.4f) {
                    (screenHeightPx - top).coerceAtLeast(0f).toDp() + 10.dp
                } else {
                    124.dp
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = dockBottomDistDp)
                    .launchRecede(portal, scaleBy = 0f),
            ) {
                com.example.expressivelauncher.ui.assistant.AssistantDockBadge(
                    controller = ai,
                    animateIdle = showDesktopPlugin,
                    badgeStyle = com.example.expressivelauncher.ui.assistant.AiBadgeStyle.FLOATING,
                    onPositioned = {
                        aiBadgeBoundsRef.rect = it
                        geometry.controls["ai_badge"] = it
                    },
                    onClick = ::openKumo,
                )
            }
        }
        // Делаем снимок стола один раз при открытии Кумо — панель «Слушаю» и карточки ИИ получают красивое мягкое размытие во всех темах!
        val captureForAi = ai.open && (canRefractHome || (settings.blurBackground && LocalFx.current.blur))
        if (captureForAi) {
            DisposableEffect(homeBackdrop) {
                homeBackdrop.attach()
                onDispose { homeBackdrop.detach() }
            }
        }
        LaunchedEffect(ai.open, captureForAi, settings.style, settings.themeMode, settings.iconShape, settings.seedColor) {
            if (ai.open && captureForAi) {
                kotlinx.coroutines.delay(40L)
                homeBackdrop.captureFresh()
            }
        }
        LaunchedEffect(ai.open) {
            if (ai.open) aiOverlayMounted = true
        }
        if (settings.aiAssistantEnabled && (ai.open || aiOverlayMounted)) {
            CompositionLocalProvider(LocalBackdrop provides homeBackdrop) {
                com.example.expressivelauncher.ui.assistant.AssistantOverlay(
                    controller = ai,
                    badgeBoundsProvider = { aiBadgeBoundsRef.rect },
                    dockTopPx = geometry.dock.top,
                    onFullyClosed = { aiOverlayMounted = false },
                )
            }
        }
        com.example.expressivelauncher.ui.components.PixelUnlockOverlay(
            wave = wave,
            modifier = Modifier.fillMaxSize(),
        )
        LaunchPortalHost(portal)
    }
}

// ---------- Клетки ----------

@Composable
private fun HomeCell(
    item: HomeItem,
    appMap: Map<String, AppInfo>,
    vm: LauncherViewModel,
    cellW: androidx.compose.ui.unit.Dp,
    cellH: androidx.compose.ui.unit.Dp,
    hidden: () -> Boolean,
    selection: SelectionState,
    pressedState: PressedState,
    wave: WakeWave,
    wakeCount: Int,
    drag: DragState,
    geometry: HomeGeometry,
    portal: LaunchPortal,
    widgetsVisible: androidx.compose.runtime.State<Boolean>,
    editMode: Boolean = false,
    jiggleAngle: () -> Float = { 0f },
    onQuickResize: () -> Unit = {},
) {
    val settings = LocalSettings.current
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    // Каждое состояние читается только своей клеткой: нажатие, выделение и перетаскивание соседа
    // не перекомпоновывают страницу целиком
    val selected by remember(item) { derivedStateOf { selection.contains(item.id) } }
    val pressed by remember(item) { derivedStateOf { pressedState.id == item.id } }
    val landing by remember(item.id) { derivedStateOf { drag.landing?.takeIf { it.id == item.id } } }
    // Позиция меняется, когда соседи расступаются: клетка перерисовывается, только если сдвинулась она сама
    val slot by remember(item) { derivedStateOf { drag.preview[item.id] ?: (item.x to item.y) } }
    val (x, y) = slot
    val target = with(density) { Offset((cellW * x).toPx(), (cellH * y).toPx()) }
    val morph by animateFloatAsState(if (pressed) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "pressMorph")
    // Изменение размера виджета/плитки не перескакивает по клеткам, а мягко «вытекает» пружиной:
    // ширина и высота анимируются вместе, содержимое переливается в новый размер
    val resizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val animatedW by animateFloatAsState(item.w.toFloat(), resizeSpec, label = "cellWidth")
    val animatedH by animateFloatAsState(item.h.toFloat(), resizeSpec, label = "cellHeight")
    val boxW = cellW * animatedW
    val boxH = cellH * animatedH
    val colors = MaterialTheme.colorScheme
    val parity = if ((item.x + item.y) % 2 == 0) 1f else -1f
    Box(
        Modifier
            .animatedCell(target, landing?.let { l ->
                {
                    with(density) {
                        Offset(
                            l.point.x - geometry.grid.left - (cellW * item.w).toPx() / 2f,
                            l.point.y - geometry.grid.top - (cellH * item.h).toPx() / 2f,
                        )
                    }
                }
            }, landing)
            .size(boxW, boxH)
            .graphicsLayer {
                if (editMode && !drag.active) {
                    val scaleDown = if (item.type == ItemType.WIDGET) 0.35f else 1f
                    rotationZ = jiggleAngle() * parity * scaleDown
                }
            }
            .then(
                if (selected) Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.primary.copy(alpha = 0.16f))
                    .border(2.dp, colors.primary.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                else Modifier
            )
            .homeItemMotion(
                pressed = pressed,
                hidden = hidden,
                wave = wave,
                order = item.x + item.y,
                row = item.y,
                nx = (((item.x + item.w * 0.5f) / settings.columns.coerceAtLeast(1)) - 0.5f) * 2f,
                ny = (((item.y + item.h * 0.5f) / settings.rows.coerceAtLeast(1)) - 0.5f) * 2f,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (item.type) {
            ItemType.APP -> appMap[item.appKey]?.let { app ->
                val stretched = item.w > 1 || item.h > 1
                val appStyle = com.example.expressivelauncher.data.AppStyles.of(app.key)
                val tw = if (stretched) (appStyle?.tileWidthScale ?: 1f) else 1f
                val th = if (stretched) (appStyle?.tileHeightScale ?: 1f) else 1f
                val width = boxW * tw
                val height = boxH * th
                val look = rememberAppIconLook(app)
                val volume = if (stretched) {
                    val shape = RoundedCornerShape(LocalThemeSpec.current.uniformCorner ?: 26.dp)
                    Modifier.size(width, height).padding(4.dp)
                        .background(look?.tileBackground ?: colors.surfaceContainerHigh, shape)
                        // Как у значков и виджетов: блики только на углах, без светящейся рамки по всему периметру
                        .glassIconEdge(shape)
                } else Modifier
                Box(volume, contentAlignment = Alignment.Center) {
                    AppCell(
                        app, width, settings.showHomeLabels && !stretched,
                        { morph }, { portal.iconAlpha(item.id) }, iconSize = homeAppIconSize(width, height, cellW, cellH, settings.iconScale, settings.showHomeLabels, stretched),
                        look = look, onTile = stretched,
                    ) { geometry.contentHeights[item.id] = it }
                }
            }
            ItemType.FOLDER -> FolderCell(
                item, appMap, cellW, cellH,
                tileWidth = boxW, tileHeight = boxH,
                concealed = { key -> portal.concealsFolderApp(item.id, key) },
            )
            ItemType.WIDGET -> HomeWidget(item, vm.widgets, widgetsVisible, Modifier.fillMaxSize().padding(4.dp))
            ItemType.CLOCK -> ClockCard(settings.clockStyle, wakeCount)
        }
        if (editMode && item.type != ItemType.CLOCK) {
            EditMinusBadge(
                onClick = {
                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                    vm.removeItem(item.id)
                },
                modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp, top = 2.dp),
            )
            if (item.type == ItemType.WIDGET || (item.type == ItemType.FOLDER && item.largeFolder) || (item.type == ItemType.APP && (item.w > 1 || item.h > 1))) {
                EditCornerArcHandle(
                    item = item,
                    geometry = geometry,
                    columns = settings.columns,
                    rows = settings.rows,
                    onBounds = { nx, ny, nw, nh ->
                        val ok = vm.setItemBounds(item.id, nx, ny, nw, nh)
                        if (ok) haptics.play(HapticKind.TICK, HapticGroup.DRAG)
                        ok
                    },
                    onTapFallback = {
                        haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                        onQuickResize()
                    },
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }
        if (selected) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape).background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

fun homeIconSize(cellW: androidx.compose.ui.unit.Dp, cellH: androidx.compose.ui.unit.Dp, scale: Float, labels: Boolean) =
    (min(cellW.value * 0.74f, cellH.value * if (labels) 0.62f else 0.78f) * scale).dp

private fun homeAppIconSize(
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    cellW: androidx.compose.ui.unit.Dp,
    cellH: androidx.compose.ui.unit.Dp,
    scale: Float,
    labels: Boolean,
    stretched: Boolean,
) = if (stretched) {
    minOf(homeIconSize(width, height, scale, false), homeIconSize(cellW, cellH, scale, false) * 1.35f)
} else homeIconSize(cellW, cellH, scale, labels)

/** Размер значка в пикселях, как он нарисован: нужен, чтобы анимация запуска стартовала ровно из него. */
private fun iconPxFor(item: HomeItem, geometry: HomeGeometry, density: androidx.compose.ui.unit.Density, s: com.example.expressivelauncher.data.Settings): Float = with(density) {
    if (item.inDock) dockIconSize(s, if (geometry.dock.width > 0f) geometry.dock.width.toDp() else null).toPx()
    else if (item.type == com.example.expressivelauncher.data.ItemType.FOLDER) {
        val tile = folderTile(geometry, item, this)
        min(tile.width, tile.height)
    } else homeAppIconSize(
        (geometry.cellW * item.w).toDp(), (geometry.cellH * item.h).toDp(),
        geometry.cellW.toDp(), geometry.cellH.toDp(), s.iconScale, s.showHomeLabels, item.w > 1 || item.h > 1,
    ).toPx()
}

/**
 * Откуда растёт окно приложения: у растянутого значка — вся его плитка (2×1 и т. п.), у остальных — сам значок.
 * Плитка чуть меньше ячейки: тот же отступ 4 dp, что у её подложки на столе.
 */
private fun homeLaunchBounds(
    item: HomeItem,
    geometry: HomeGeometry,
    density: androidx.compose.ui.unit.Density,
    s: com.example.expressivelauncher.data.Settings,
): androidx.compose.ui.geometry.Rect {
    val stretched = item.type == com.example.expressivelauncher.data.ItemType.APP && (item.w > 1 || item.h > 1)
    if (stretched) {
        val cell = geometry.itemBounds(item)
        val appStyle = item.appKey?.let { com.example.expressivelauncher.data.AppStyles.of(it) }
        val tw = appStyle?.tileWidthScale ?: 1f
        val th = appStyle?.tileHeightScale ?: 1f
        val pad = with(density) { 4.dp.toPx() }
        val hw = (cell.width * tw / 2f - pad).coerceAtLeast(1f)
        val hh = (cell.height * th / 2f - pad).coerceAtLeast(1f)
        return androidx.compose.ui.geometry.Rect(cell.center.x - hw, cell.center.y - hh, cell.center.x + hw, cell.center.y + hh)
    }
    return geometry.iconBounds(item, iconPxFor(item, geometry, density, s), labelPx(density, s))
}

private fun labelPx(density: androidx.compose.ui.unit.Density, s: com.example.expressivelauncher.data.Settings): Float = with(density) {
    if (s.showHomeLabels) 4.dp.toPx() + (16.sp * s.labelScale).toPx() else 0f
}

private const val DOCK_ICON_DP = 56

/**
 * Значок дока: растёт вместе с «Размером значков», но не шире своей ячейки — иначе крупные значки
 * наезжали друг на друга и вылезали за подложку дока.
 */
private fun dockIconSize(s: com.example.expressivelauncher.data.Settings, dockWidth: androidx.compose.ui.unit.Dp?): androidx.compose.ui.unit.Dp {
    val wanted = DOCK_ICON_DP * s.iconScale
    val slot = dockWidth?.let { it.value / s.dockCount.coerceAtLeast(1) - 8f } ?: wanted
    return min(wanted, slot).coerceAtLeast(24f).dp
}

/** Поля над и под значком внутри дока. */
private const val DOCK_ICON_PAD_DP = 6f

/** Зоны действий при перетаскивании: слева направо, как они лежат на экране. */
private val DRAG_ACTIONS = listOf(DragAction.REMOVE, DragAction.APP_INFO, DragAction.UNINSTALL)

/** Сколько уровней размытия стола под меню приложений кэшируется (Liquid Glass). */
private const val OVERLAY_BLUR_LEVELS = 16

/** Как уходит страница при перелистывании; [offset] положителен у страницы слева от текущей. */
private fun androidx.compose.ui.graphics.GraphicsLayerScope.applyPageTransition(transition: PageTransition, offset: Float, amount: Float) {
    when (transition) {
        PageTransition.SLIDE -> Unit
        PageTransition.DEPTH -> {
            val scale = 1f - 0.1f * amount
            scaleX = scale
            scaleY = scale
            alpha = 1f - 0.4f * amount
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            rotationY = offset * 12f
            cameraDistance = 24f * density
        }
        PageTransition.CUBE -> {
            transformOrigin = TransformOrigin(if (offset > 0f) 1f else 0f, 0.5f)
            rotationY = -offset * 55f
            cameraDistance = 16f * density
        }
        PageTransition.FADE -> {
            // Страница стоит на месте и растворяется, пока следующая проявляется поверх
            translationX = offset * size.width
            alpha = 1f - amount
            val scale = 1f - 0.06f * amount
            scaleX = scale
            scaleY = scale
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
        }
    }
}

@Composable
private fun AppCell(
    app: AppInfo, cellW: androidx.compose.ui.unit.Dp, labels: Boolean,
    morph: () -> Float, iconAlpha: () -> Float, iconSize: androidx.compose.ui.unit.Dp,
    look: IconLook?, onTile: Boolean, onHeight: (Int) -> Unit,
) {
    val s = LocalSettings.current
    Column(
        Modifier.onSizeChanged { onHeight(it.height) },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        // Пока окно приложения выросло из значка, скрыт только он сам: подпись остаётся на месте
        AppIconImage(
            app, iconSize, Modifier.graphicsLayer { alpha = iconAlpha() },
            morph = morph, look = look, onTile = onTile,
        )
        if (labels) {
            Spacer(Modifier.height(4.dp))
            // Подпись можно скрыть у одного приложения: место под ней остаётся, сетка не прыгает
            val hidden = com.example.expressivelauncher.data.AppStyles.of(app.key)?.hideLabel == true
            AppLabel(app.displayLabel, Modifier.width(cellW).graphicsLayer { alpha = if (hidden) 0f else 1f }, onWallpaper = true, lines = s.labelLines)
        }
    }
}

/**
 * Плитка папки на столе в стиле темы: стекло (Liquid Glass), насыщенная панель акцента (Expressive)
 * или сплошная поверхность (Lite). У большой папки плитка занимает всю её сетку, как виджет, и
 * показывает приложения крупными плитками: по плитке приложение запускается сразу, без открытия папки.
 * Если приложений больше, чем плиток, последняя — «ещё» с четырьмя миниатюрами и открывает папку.
 */
@Composable
internal fun FolderCell(
    item: HomeItem,
    appMap: Map<String, AppInfo>,
    cellW: androidx.compose.ui.unit.Dp,
    cellH: androidx.compose.ui.unit.Dp,
    concealed: (String) -> Boolean = { false },
    showLabel: Boolean = true,
    side: androidx.compose.ui.unit.Dp? = null,
    /** Размер плитки при анимации изменения размера: ширина и высота «вытекают» в новый размер. */
    tileWidth: androidx.compose.ui.unit.Dp? = null,
    tileHeight: androidx.compose.ui.unit.Dp? = null,
) {
    val s = LocalSettings.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val large = item.largeFolder
    val showLabelNow = showLabel && s.showHomeLabels && item.folderLabel
    val shape = when {
        spec.lite -> androidx.compose.foundation.shape.RoundedCornerShape(spec.uniformCorner ?: 16.dp)
        large -> androidx.compose.foundation.shape.RoundedCornerShape(30.dp)
        else -> androidx.compose.foundation.shape.RoundedCornerShape(percent = 26)
    }
    val panel = when {
        spec.accentChrome -> accentColors().panel
        spec.lite -> cs.surfaceContainerHigh
        else -> cs.secondaryContainer.copy(alpha = 0.95f)
    }
    // Плитка «ещё» внутри большой папки: светлее панели, чтобы читалась как отдельная плитка
    val overflowBg = if (spec.lite) cs.surfaceContainerHighest else Color.White.copy(alpha = 0.18f)
    val label = item.title.ifBlank { stringResource(R.string.folder_default_name) }
    if (large) {
        // Большая папка: плитка во всю площадь ячеек, подпись — отдельной строкой внизу
        val textHeight = if (showLabelNow) with(density) { (16.sp * s.labelScale).toDp() } else 0.dp
        val fullW = tileWidth ?: (cellW * item.w)
        val fullH = tileHeight ?: (cellH * item.h)
        Box(Modifier.size(fullW, fullH)) {
            FolderTile(
                item, appMap, shape, panel, overflowBg, spec.glass, concealed,
                Modifier.fillMaxSize().padding(
                    start = FOLDER_INSET_DP.dp, top = FOLDER_INSET_DP.dp, end = FOLDER_INSET_DP.dp,
                    bottom = FOLDER_INSET_DP.dp + if (showLabelNow) 4.dp + textHeight else 0.dp,
                ),
            )
            if (showLabelNow) {
                AppLabel(
                    label,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = FOLDER_INSET_DP.dp).width(fullW),
                    onWallpaper = true,
                )
            }
        }
    } else {
        // В доке плитка совпадает с местом значка: размер приходит снаружи
        val tile = side ?: homeIconSize(cellW, cellH, s.iconScale, s.showHomeLabels)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            FolderTile(item, appMap, shape, panel, overflowBg, spec.glass, concealed, Modifier.size(tile))
            if (showLabelNow) {
                Spacer(Modifier.height(4.dp))
                AppLabel(label, Modifier.width(cellW), onWallpaper = true)
            }
        }
    }
}

/** Плитка папки: содержимое считается теми же функциями [folderContents], что и касания. */
@Composable
private fun FolderTile(
    item: HomeItem,
    appMap: Map<String, AppInfo>,
    shape: androidx.compose.ui.graphics.Shape,
    panel: Color,
    overflowBg: Color,
    glass: Boolean,
    concealed: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val s = LocalSettings.current
    val accentBlur = spec.accentChrome && s.blurEverywhere && com.example.expressivelauncher.ui.components.glassEnabled()
    Box(modifier) {
        if (glass) {
            com.example.expressivelauncher.ui.components.LiquidSurface(
                shape, Modifier.matchParentSize(), shadow = false, blockTouches = false,
            ) { }
        } else if (accentBlur) {
            // Expressive с включённой настройкой «Размытие везде»: матовое стекло под плиткой папки
            com.example.expressivelauncher.ui.components.LiquidSurface(
                shape, Modifier.matchParentSize(), color = panel, alpha = 0.66f,
                shadow = false, frosted = true, blockTouches = false,
            ) { }
        } else {
            // M3 Expressive (без «Размытие везде») и Lite: чистая тональная поверхность папки
            Box(Modifier.matchParentSize().clip(shape).background(panel))
        }
        BoxWithConstraints(Modifier.matchParentSize()) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()
            if (widthPx <= 0f || heightPx <= 0f) return@BoxWithConstraints
            val size = androidx.compose.ui.geometry.Size(widthPx, heightPx)
            if (item.largeFolder) {
                // Крупные плитки приложений; последняя клетка — «ещё», если всё не помещается
                val contents = folderContents(item)
                val grid = contents.grid
                val side = with(density) { grid.iconSide(size).toDp() }
                for (i in 0 until grid.count) {
                    val rect = grid.rect(size, i)
                    val at = Modifier
                        .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                        .size(side)
                    // Плитка «ещё» идёт сразу за приложениями: в сетке 3×3 из шести приложений
                    // она стоит в последней строке, а не в углу через пустые клетки
                    if (contents.overflow && i == contents.big) {
                        FolderOverflowCell(item.children.drop(contents.big), appMap, at, overflowBg, concealed)
                    } else {
                        val app = item.children.getOrNull(i)?.let(appMap::get) ?: continue
                        Box(at) {
                            AppIconImage(
                                app, side,
                                Modifier.graphicsLayer { alpha = if (concealed(app.key)) 0f else 1f },
                                showBadge = false,
                            )
                        }
                    }
                }
            } else {
                // Обычная папка: до четырёх миниатюр, как раньше
                val mini = min(widthPx, heightPx) * 0.34f
                val gap = min(widthPx, heightPx) * 0.06f
                val block = mini * 2 + gap
                val left = (widthPx - block) / 2f
                val top = (heightPx - block) / 2f
                val miniDp = with(density) { mini.toDp() }
                val shown = min(item.children.size, 4)
                for (i in 0 until shown) {
                    val app = appMap[item.children[i]] ?: continue
                    val col = i % 2
                    val row = i / 2
                    Box(
                        Modifier
                            .offset {
                                IntOffset(
                                    (left + col * (mini + gap)).roundToInt(),
                                    (top + row * (mini + gap)).roundToInt(),
                                )
                            }
                            .size(miniDp),
                    ) {
                        AppIconImage(
                            app, miniDp, Modifier.graphicsLayer { alpha = if (concealed(app.key)) 0f else 1f },
                            showBadge = false,
                        )
                    }
                }
            }
        }
    }
}

/** Плитка «ещё»: до четырёх оставшихся значков в плитке размером с крупный значок. */
@Composable
private fun FolderOverflowCell(
    keys: List<String>,
    appMap: Map<String, AppInfo>,
    modifier: Modifier,
    background: Color,
    concealed: (String) -> Boolean,
) {
    val cells = keys.take(FOLDER_OVERFLOW_MINI)
    Box(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(percent = 30)).background(background)) {
        BoxWithConstraints(Modifier.matchParentSize()) {
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()
            if (width <= 0f || height <= 0f || cells.isEmpty()) return@BoxWithConstraints
            val density = LocalDensity.current
            val cols = if (cells.size == 1) 1 else 2
            val rows = if (cells.size <= 2) 1 else 2
            val side = min(width, height)
            val mini = side * 0.38f
            val gap = side * 0.055f
            val blockW = mini * cols + gap * (cols - 1)
            val blockH = mini * rows + gap * (rows - 1)
            val left = (width - blockW) / 2f
            val top = (height - blockH) / 2f
            val miniDp = with(density) { mini.toDp() }
            for (i in cells.indices) {
                val app = appMap[cells[i]] ?: continue
                val col = i % cols
                val row = i / cols
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                (left + col * (mini + gap)).roundToInt(),
                                (top + row * (mini + gap)).roundToInt(),
                            )
                        }
                        .size(miniDp),
                ) {
                    AppIconImage(
                        app, miniDp, Modifier.graphicsLayer { alpha = if (concealed(app.key)) 0f else 1f },
                        showBadge = false,
                    )
                }
            }
        }
    }
}

// ---------- Док, индикатор, поиск ----------

/** Нижняя карточка: значки дока и строка поиска живут в одной тональной поверхности. */
@Composable
private fun BottomDeck(
    items: List<HomeItem>,
    appMap: Map<String, AppInfo>,
    vm: LauncherViewModel,
    geometry: HomeGeometry,
    drag: DragState,
    selection: SelectionState,
    portal: LaunchPortal,
    pressedState: PressedState,
    wave: WakeWave,
    editMode: Boolean,
    jiggleAngle: () -> Float,
    showDotsInPill: Boolean,
    currentPage: Int,
    pageCount: Int,
    onSearch: () -> Unit,
    onLongSearch: () -> Unit,
    onApps: () -> Unit,
    onLaunchApp: (AppInfo, androidx.compose.ui.geometry.Rect?) -> Unit,
    searchBarAiBadge: (@Composable () -> Unit)? = null,
    liquidAiBadge: (@Composable () -> Unit)? = null,
) {
    val s = LocalSettings.current
    val fx = LocalFx.current
    val haptics = LocalHaptics.current
    if (!s.showDock && !s.showSearchPill) return
    val dockItems = remember(items) { items.filter { it.inDock } }
    val shape = RoundedCornerShape(s.dockRadius.dp)
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    // Expressive: при «Размытии везде» док полупрозрачный матовый с красивым блюром обоев под ним;
    // без него — плотная насыщенная панель тёмного тона акцента
    val glass = s.dockBackground && s.blurBackground && fx.blur && s.blurStrength > 0f && (!spec.accentChrome || s.blurEverywhere)
    val dockAlpha = when {
        spec.accentChrome && glass -> (s.dockOpacity * 0.62f).coerceIn(0.38f, 0.66f)
        spec.accentChrome -> maxOf(s.dockOpacity, 0.95f)
        else -> s.dockOpacity
    }
    val tint = (if (spec.accentChrome) accentColors().panel else MaterialTheme.colorScheme.surfaceContainerHigh)
        .copy(alpha = dockAlpha)

    // Свой размер значка (настройка приложения) увеличивает его слоем: док выше на самый крупный из них
    val styleScale = dockItems.maxOfOrNull { it.appKey?.let { k -> com.example.expressivelauncher.data.AppStyles.of(k)?.scale } ?: 1f }
        ?.coerceAtLeast(1f) ?: 1f
    val dockRow: @Composable (Modifier) -> Unit = { rowModifier ->
                BoxWithConstraints(rowModifier) {
                    val slotW = maxWidth / s.dockCount
                    val dockIcon = dockIconSize(s, maxWidth)
                    // Ряд дока не ниже значка с полями: при крупных значках док растёт, а не обрезает их
                    val rowH = maxOf(s.dockHeight.toFloat(), dockIcon.value * styleScale + 2 * DOCK_ICON_PAD_DP).dp
                    Box(Modifier.fillMaxWidth().height(rowH).onGloballyPositioned { geometry.dock = it.boundsInRoot() }) {
                    val density = LocalDensity.current
                    for (item in dockItems) {
                        key(item.id) {
                            // Состояния читаются только своей ячейкой дока: нажатие одной не перекомпоновывает остальные
                            val pressed by remember(item.id) { derivedStateOf { pressedState.id == item.id } }
                            val selected by remember(item.id) { derivedStateOf { selection.contains(item.id) } }
                            val landing by remember(item.id) { derivedStateOf { drag.landing?.takeIf { it.id == item.id } } }
                            val slot by remember(item) { derivedStateOf { drag.preview[item.id]?.first ?: item.x } }
                            val morph by animateFloatAsState(if (pressed) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "pressMorph")
                            val parity = if (item.x % 2 == 0) 1f else -1f
                            Box(
                                Modifier
                                    .animatedCell(with(density) { Offset((slotW * slot).toPx(), 0f) }, landing?.let { l ->
                                        {
                                            with(density) {
                                                Offset(l.point.x - geometry.dock.left - slotW.toPx() / 2f, l.point.y - geometry.dock.center.y)
                                            }
                                        }
                                    }, landing)
                                    .size(slotW, rowH)
                                    .graphicsLayer {
                                        if (editMode && !drag.active) rotationZ = jiggleAngle() * parity
                                    }
                                    .then(
                                        if (selected) Modifier
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                                        else Modifier
                                    )
                                    .homeItemMotion(pressed, { drag.contains(item.id) }, wave, order = s.rows + item.x, iconAlpha = { portal.iconAlpha(item.id) }),
                                contentAlignment = Alignment.Center,
                            ) {
                                when (item.type) {
                                    ItemType.APP -> appMap[item.appKey]?.let { AppIconImage(it, dockIcon, morph = { morph }) }
                                    ItemType.FOLDER -> FolderCell(
                                        item, appMap, dockIcon, dockIcon,
                                        showLabel = false, side = dockIcon,
                                    )
                                    else -> Unit
                                }
                                if (editMode) {
                                    EditMinusBadge(
                                        onClick = {
                                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                            vm.removeItem(item.id)
                                        },
                                        modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 4.dp),
                                    )
                                }
                                if (selected) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp)
                                            .clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                    }
                }
    }
    val searchBar: @Composable (Modifier) -> Unit = { barModifier ->
            if (s.showSearchPill) {
                AnimatedContent(
                    targetState = showDotsInPill,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "searchOrDots",
                ) { dots ->
                    if (dots) {
                        Box(barModifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
                            PageIndicator(currentPage, pageCount)
                        }
                    } else {
                        PixelSearchBar(
                            appMap, onSearch, onApps, onLaunchApp,
                            barModifier.onGloballyPositioned { geometry.controls["search"] = it.boundsInRoot() },
                            onLongSearch = onLongSearch,
                            trailingAi = searchBarAiBadge,
                        )
                    }
                }
            } else {
                geometry.controls.remove("search")
            }
    }
    val content: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            if (s.showDock) dockRow(Modifier.fillMaxWidth())
            searchBar(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp, top = if (s.showDock) 0.dp else 8.dp))
        }
    }

    // Liquid Glass (iOS 26): компактная стеклянная капсула «Поиск» (с жидким нажатием и без сплошной обводки) парит над настоящим стеклянным доком
    if (spec.glass) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (s.showSearchPill) {
                // Капсула «Поиск» ВСЕГДА ровно по центру экрана: кнопка ИИ справа не сдвигает её влево!
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                if (liquidAiBadge != null) Spacer(Modifier.width(32.dp))
                val pillShape = CircleShape
                val lightWall = com.example.expressivelauncher.ui.lightGlassSurface()
                com.example.expressivelauncher.ui.components.LiquidSurface(
                    shape = pillShape,
                    color = Color.White,
                    frosted = false,
                    tintAlphaOverride = if (lightWall) 0.64f else 0.54f,
                    clearTint = if (lightWall) Color.White else Color.Black,
                    shadow = false,
                    blockTouches = false,
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .liquidPress()
                        .onGloballyPositioned { geometry.controls["search"] = it.boundsInRoot() }
                        .clip(pillShape)
                        .bouncyClickable(
                            {
                                if (!showDotsInPill) {
                                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                    onSearch()
                                }
                            },
                            {
                                haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                                onLongSearch()
                            },
                        ),
                ) {
                    val pillInk = if (lightWall) Color(0xFF1C1C1E) else Color.White
                    val pillShadow = if (lightWall) null else {
                        androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.28f), Offset(0f, 1f), 2.5f)
                    }
                    AnimatedContent(
                        targetState = showDotsInPill,
                        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.85f)) },
                        label = "liquidSearchOrDots",
                    ) { dots ->
                        if (dots) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                repeat(pageCount) { i ->
                                    val sel = i == currentPage
                                    Box(
                                        Modifier
                                            .size(if (sel) 7.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(pillInk.copy(alpha = if (sel) 0.96f else 0.38f)),
                                    )
                                }
                            }
                        } else {
                            Row(
                                Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Search, null, tint = pillInk.copy(alpha = 0.92f), modifier = Modifier.size(15.dp))
                                Text(
                                    stringResource(R.string.liquid_search_pill),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                        letterSpacing = 0.sp,
                                        shadow = pillShadow,
                                    ),
                                    color = pillInk.copy(alpha = 0.95f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                liquidAiBadge?.invoke()
                }
            } else {
                geometry.controls.remove("search")
            }
            if (s.showDock) {
                val dockShape = RoundedCornerShape(s.dockRadius.coerceAtLeast(32).dp)
                val dockMod = Modifier
                    .padding(horizontal = 14.dp, vertical = 2.dp)
                    .fillMaxWidth()
                if (s.dockBackground) {
                    com.example.expressivelauncher.ui.components.LiquidSurface(
                        shape = dockShape,
                        color = Color.White,
                        tintAlphaOverride = (s.glassOpacity * 0.42f).coerceIn(0.10f, 0.36f),
                        frosted = false,
                        shadow = true,
                        blockTouches = false,
                        modifier = dockMod,
                    ) {
                        dockRow(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp))
                    }
                } else {
                    dockRow(dockMod)
                }
            }
        }
        return
    }

    val deckModifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth()
        .then(if (s.dockBackground) Modifier.accentGlow(shape, 0.45f) else Modifier)
    if (glass) {
        FrostedGlass(shape, tint, (28f * s.blurStrength).dp, deckModifier) { content() }
    } else {
        Column(
            deckModifier
                .clip(shape)
                .then(if (s.dockBackground) Modifier.background(tint) else Modifier)
                // Liquid Glass без размытия (Android ниже 12): полупрозрачная подложка с краем стекла
                .then(if (s.dockBackground) Modifier.glassEdge(shape) else Modifier),
        ) { content() }
    }
}

@Composable
private fun PageIndicator(
    current: Int,
    count: Int,
    showDots: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val s = LocalSettings.current
    val fx = LocalFx.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val glass = s.blurBackground && fx.blur && s.blurStrength > 0f && !spec.accentChrome
    val tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
    // Expressive: точки прямо на обоях, тоном акцента, контрастным к обоям (тёмный тон на светлых, светлый на тёмных)
    val lightWall = com.example.expressivelauncher.ui.LocalWallpaperLight.current
    val cs = MaterialTheme.colorScheme
    val accentOn = com.example.expressivelauncher.ui.theme.accentInk(lightWall)
    val dots: @Composable () -> Unit = {
        repeat(count) { i ->
            val selected = i == current
            val w by animateFloatAsState(
                if (selected) 24f else 8f,
                MaterialTheme.motionScheme.defaultSpatialSpec(), label = "dot",
            )
            val dot by animateColorAsState(
                when {
                    spec.accentChrome -> if (selected) accentOn else accentOn.copy(alpha = 0.45f)
                    selected -> cs.primary
                    else -> cs.onSurfaceVariant.copy(alpha = 0.5f)
                },
                MaterialTheme.motionScheme.fastEffectsSpec(), label = "dotColor",
            )
            Box(Modifier.padding(horizontal = 3.dp).size(w.dp, 8.dp).clip(CircleShape).background(dot))
        }
    }
    // Точки страниц ВСЕГДА ровно по центру экрана: когда справа стоит маскот без круглой подложки (32–34dp),
    // добавляем невидимый баланс слева такой же ширины, чтобы точки не смещались ни на пиксель!
    Row(
        Modifier.fillMaxWidth().padding(vertical = 0.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showDots && trailing != null) {
            Spacer(Modifier.width(if (spec.glass) 32.dp else 34.dp))
        }
        if (showDots) {
            if (glass) {
                FrostedGlass(
                    CircleShape, tint, (18f * s.blurStrength).dp,
                    Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) { dots() }
                }
            } else {
                // Lite: просто точки на обоях, без подложки — как на стоковом Pixel
                val lite = spec.lite || spec.accentChrome
                Row(
                    (if (lite) Modifier else Modifier.clip(CircleShape).background(tint)).padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { dots() }
            }
        }
        trailing?.invoke()
    }
}

/**
 * Панель выбранных значков. Читает [SelectionState] и [DragState] сама: изменение выделения не заставляет
 * перекомпоновываться весь рабочий стол, только эту панель.
 */
@Composable
private fun SelectionBarHost(
    selection: SelectionState,
    drag: DragState,
    canShow: Boolean,
    backdrop: Backdrop?,
    onRemove: (Set<String>) -> Unit,
    modifier: Modifier,
) {
    if (!canShow || drag.active || !selection.active) return
    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        SelectionBar(
            count = selection.ids.size,
            onClear = { selection.clear() },
            onRemove = { onRemove(selection.ids) },
            modifier = modifier,
        )
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onClear: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    GlassPanel(
        shape = RoundedCornerShape(32.dp),
        color = cs.surfaceContainerHigh,
        glassAlpha = 0.7f,
        elevation = 6.dp,
        // Панель перехватывает касания: тап по ней не должен запускать значок под ней
        modifier = modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
        },
    ) {
        Row(
            Modifier.padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(Modifier.padding(end = 4.dp).widthIn(max = 220.dp)) {
                Text(stringResource(R.string.selection_count, count), style = MaterialTheme.typography.titleSmall)
                // Без подсказки перенос группы не найти: он начинается с долгого нажатия на любой выбранный значок
                Text(
                    stringResource(R.string.selection_drag_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRemove, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Delete, stringResource(R.string.selection_remove), tint = cs.error)
            }
            IconButton(onClick = onClear, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Close, stringResource(R.string.selection_clear))
            }
        }
    }
}

// ---------- Слой перетаскивания ----------

@Composable
private fun DragLayer(drag: DragState, geometry: HomeGeometry, items: List<HomeItem>, appMap: Map<String, AppInfo>) {
    val item = drag.item ?: return
    val group = drag.all
    val density = LocalDensity.current
    val s = LocalSettings.current
    // Цель под пальцем зависит от его координаты, но палец движется внутри клетки десятки раз в секунду.
    // derivedStateOf пересчитывает её на каждое движение, а композиция повторяется только при смене клетки.
    val target by remember(item.id, items) {
        derivedStateOf {
            val raw = geometry.dropTarget(drag.pointer, item)
            when {
                drag.multi && raw is DropTarget.Cell -> raw.copy(merge = false)
                raw is DropTarget.Cell -> drag.effective(raw, items)
                else -> raw
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val allApps = group.all { it.type == ItemType.APP }
    val stretched = item.type == ItemType.APP && (item.w > 1 || item.h > 1)
    val tileLook = if (stretched) appMap[item.appKey]?.let { rememberAppIconLook(it) } else null

    // Панель действий сверху
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.systemBars).height(60.dp).padding(horizontal = 8.dp, vertical = 4.dp).staggerIn(0),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        geometry.zones.forEach { (action, _) ->
            val systemApp = action == DragAction.UNINSTALL && group.any { appMap[it.appKey]?.isSystem == true }
            if ((action != DragAction.REMOVE && !allApps) || systemApp) {
                Spacer(Modifier.weight(1f))
                return@forEach
            }
            val hot = (target as? DropTarget.Action)?.action == action
            val (icon, label) = when (action) {
                DragAction.REMOVE -> Icons.Rounded.Close to R.string.drag_remove
                DragAction.APP_INFO -> Icons.Rounded.Info to R.string.drag_info
                DragAction.UNINSTALL -> Icons.Rounded.Delete to R.string.menu_uninstall
            }
            // Стекло тонируется основным цветом, когда палец над зоной: размытие под ней остаётся
            val zoneColor by animateColorAsState(if (hot) colors.primary else colors.surfaceContainerHigh, motion.fastEffectsSpec(), label = "zone")
            val zoneAlpha by animateFloatAsState(if (hot) 0.95f else 0.68f, motion.fastEffectsSpec(), label = "zoneAlpha")
            val zoneScale by animateFloatAsState(if (hot) 1.06f else 1f, motion.fastSpatialSpec(), label = "zoneScale")
            GlassPanel(
                shape = CircleShape,
                color = zoneColor,
                glassAlpha = zoneAlpha,
                solidAlpha = if (hot) 1f else 0.94f,
                contentColor = if (hot) colors.onPrimary else colors.onSurface,
                modifier = Modifier.weight(1f).fillMaxSize().graphicsLayer { scaleX = zoneScale; scaleY = zoneScale },
            ) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, Modifier.size(20.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }

    // Подсветка ячейки. Локальная переменная нужна ещё и для smart cast: target — делегированное свойство.
    val cellTarget = target as? DropTarget.Cell
    if (cellTarget != null) {
        val occupied = GridLogic.itemAt(items, cellTarget.page, cellTarget.x, cellTarget.y, item.id)
        val folderHint = cellTarget.merge && occupied != null && item.type == ItemType.APP && (occupied.type == ItemType.APP || occupied.type == ItemType.FOLDER)
        // Подсветка плавно перетекает между ячейками, а над значком округляется: сюда ляжет папка
        val cellOffset by animateIntOffsetAsState(IntOffset(cellTarget.rect.left.roundToInt(), cellTarget.rect.top.roundToInt()), motion.fastSpatialSpec(), label = "cell")
        val corner by animateDpAsState(if (folderHint) 56.dp else 24.dp, motion.fastSpatialSpec(), label = "cellCorner")
        val cellShape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
        Box(
            Modifier
                .offset { cellOffset }
                .size(with(density) { cellTarget.rect.width.toDp() }, with(density) { cellTarget.rect.height.toDp() })
                .padding(4.dp)
                .clip(cellShape)
                .background(colors.primary.copy(alpha = if (folderHint) 0.34f else 0.18f))
                .border(2.dp, colors.primary.copy(alpha = 0.7f), cellShape),
        )
    }

    // Призрак под пальцем
    val ghostSize = if (item.type == ItemType.WIDGET || item.type == ItemType.CLOCK) null else 64.dp
    val ghostPx = with(density) { (ghostSize ?: 0.dp).toPx() }
    // Растянутый значок тащат его настоящей плиткой, а не квадратом 1×1
    val draggedStyle = if (stretched) item.appKey?.let { com.example.expressivelauncher.data.AppStyles.of(it) } else null
    val ghostTileW = if (stretched) with(density) { (geometry.cellW * item.w * (draggedStyle?.tileWidthScale ?: 1f) * 0.92f).toDp() } else null
    val ghostTileH = if (stretched) with(density) { (geometry.cellH * item.h * (draggedStyle?.tileHeightScale ?: 1f) * 0.92f).toDp() } else null
    val ghostTileWpx = with(density) { (ghostTileW ?: 0.dp).toPx() }
    val ghostTileHpx = with(density) { (ghostTileH ?: 0.dp).toPx() }
    // Призрак приподнимается и наклоняется в сторону движения. Позиция и наклон читаются в фазах размещения
    // и отрисовки, поэтому движение пальца не вызывает рекомпозиций — только перерисовку одного слоя.
    val lift = remember { androidx.compose.animation.core.Animatable(1f) }
    val liftSpec = motion.defaultSpatialSpec<Float>()
    LaunchedEffect(Unit) { lift.animateTo(1.14f, liftSpec) }
    // Сглаженный курсор для наклона: цель обновляется подпиской, поэтому движение пальца
    // не вызывает рекомпозиций, а наклон считается по отставанию сглаженной точки от настоящей
    val laggedX = remember { androidx.compose.animation.core.Animatable(drag.pointer.x) }
    LaunchedEffect(drag.item?.id) {
        if (drag.item == null) {
            laggedX.snapTo(drag.pointer.x)
            return@LaunchedEffect
        }
        snapshotFlow { drag.pointer.x }.collectLatest { x ->
            laggedX.animateTo(x, androidx.compose.animation.core.spring(stiffness = 1500f, dampingRatio = 1f, visibilityThreshold = 0.5f))
        }
    }
    Box(
        Modifier
            .offset {
                val p = drag.pointer
                when {
                    ghostTileW != null -> IntOffset(
                        (p.x - ghostTileWpx / 2f).roundToInt(),
                        (p.y - ghostTileHpx / 2f).roundToInt(),
                    )
                    ghostSize != null -> IntOffset((p.x - ghostPx / 2).roundToInt(), (p.y - ghostPx * 0.8f).roundToInt())
                    else -> IntOffset(
                        (p.x - geometry.cellW * item.w / 2).roundToInt(),
                        (p.y - geometry.cellH * item.h / 2).roundToInt(),
                    )
                }
            }
            .graphicsLayer {
                scaleX = lift.value
                scaleY = lift.value
                val p = drag.pointer
                rotationZ = ((p.x - laggedX.value) * 0.05f).coerceIn(-14f, 14f)
                shadowElevation = 24f
                shape = CircleShape
                alpha = 0.95f
            },
    ) {
        when (item.type) {
            ItemType.APP -> appMap[item.appKey]?.let { app ->
                if (stretched && ghostTileW != null && ghostTileH != null) {
                    val shape = RoundedCornerShape(LocalThemeSpec.current.uniformCorner ?: 26.dp)
                    val iconSize = homeAppIconSize(
                        ghostTileW, ghostTileH, with(density) { geometry.cellW.toDp() }, with(density) { geometry.cellH.toDp() },
                        s.iconScale, false, true,
                    )
                    Box(
                        Modifier.size(ghostTileW, ghostTileH)
                            .background(tileLook?.tileBackground ?: colors.surfaceContainerHigh, shape)
                            .glassIconEdge(shape),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIconImage(app, iconSize, look = tileLook, onTile = true)
                    }
                } else {
                    AppIconImage(app, ghostSize!! * s.iconScale)
                }
            }
            ItemType.FOLDER -> FolderCell(
                item, appMap, ghostSize!! * s.iconScale, ghostSize * s.iconScale,
                showLabel = false, side = ghostSize * s.iconScale,
            )
            ItemType.WIDGET, ItemType.CLOCK -> Box(
                Modifier
                    .size(with(density) { (geometry.cellW * item.w).toDp() }, with(density) { (geometry.cellH * item.h).toDp() })
                    .padding(4.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(colors.primaryContainer.copy(alpha = 0.85f)),
            )
        }
        if (drag.multi) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    group.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onPrimary,
                )
            }
        }
    }
}

/** Портал рисуется только пока активен: в обычное время на столе нет лишнего слоя. */
@Composable
private fun LaunchPortalHost(portal: LaunchPortal) {
    if (portal.active) LaunchPortalOverlay(portal)
}

/** Круглый значок «−» в левом верхнем углу приложения или виджета в режиме редактирования. */
@Composable
private fun EditMinusBadge(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val bg = when {
        spec.glass -> cs.surfaceContainerHighest.copy(alpha = 0.96f)
        spec.accentChrome -> cs.errorContainer
        else -> cs.surfaceContainerHighest
    }
    val fg = when {
        spec.glass -> cs.onSurface
        spec.accentChrome -> cs.onErrorContainer
        else -> cs.onSurface
    }
    val borderColor = when {
        spec.glass -> cs.outlineVariant
        spec.accentChrome -> cs.error.copy(alpha = 0.25f)
        else -> cs.outlineVariant
    }
    Box(
        modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(bg)
            .border(0.75.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Remove, null, tint = fg, modifier = Modifier.size(16.dp))
    }
}

/**
 * Белая изогнутая угловая ручка в правом нижнем углу виджета / большой папки в режиме редактирования Liquid Glass:
 * можно СРАЗУ тянуть пальцем за неё, меняя размер виджета по сетке в реальном времени!
 */
@Composable
private fun EditCornerArcHandle(
    item: HomeItem,
    geometry: HomeGeometry,
    columns: Int,
    rows: Int,
    onBounds: (x: Int, y: Int, w: Int, h: Int) -> Boolean,
    onTapFallback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(item)
    val commit by rememberUpdatedState(onBounds)
    var dragging by remember { mutableStateOf(false) }
    val arcScale by animateFloatAsState(if (dragging) 1.24f else 1f, androidx.compose.animation.core.spring(0.65f, 450f), label = "cornerArc")
    val controlKey = "corner_resize_${item.id}"

    androidx.compose.runtime.DisposableEffect(controlKey) {
        onDispose { geometry.controls.remove(controlKey) }
    }

    Box(
        modifier
            .size(38.dp)
            .onGloballyPositioned { geometry.controls[controlKey] = it.boundsInRoot().inflate(10f) }
            .pointerInput(item.id, columns, rows) {
                var accX = 0f
                var accY = 0f
                var startW = 1
                var startH = 1
                detectDragGestures(
                    onDragStart = {
                        dragging = true
                        accX = 0f
                        accY = 0f
                        startW = current.w
                        startH = current.h
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, delta ->
                    change.consume()
                    accX += delta.x
                    accY += delta.y
                    val cw = geometry.cellW.coerceAtLeast(1f)
                    val ch = geometry.cellH.coerceAtLeast(1f)
                    val it0 = current
                    val nw = (startW + (accX / cw).roundToInt()).coerceIn(1, (columns - it0.x).coerceAtLeast(1))
                    val nh = (startH + (accY / ch).roundToInt()).coerceIn(1, (rows - it0.y).coerceAtLeast(1))
                    if (nw != it0.w || nh != it0.h) {
                        commit(it0.x, it0.y, nw, nh)
                    }
                }
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTapFallback),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Canvas(
            Modifier
                .size(26.dp)
                .graphicsLayer { scaleX = arcScale; scaleY = arcScale },
        ) {
            val stroke = 4.6.dp.toPx()
            val inset = 4.dp.toPx()
            drawArc(
                color = Color.White.copy(alpha = if (dragging) 1f else 0.92f),
                startAngle = 8f,
                sweepAngle = 74f,
                useCenter = false,
                topLeft = Offset(-inset, -inset),
                size = androidx.compose.ui.geometry.Size(size.width, size.height),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Угловая белая дуга изменения размера при отдельном удержании виджета в теме Liquid Glass
 * (вместо цветной рамки с 4 кружками по бокам): появляется ТОЛЬКО аккуратная белая дуга в правом нижнем углу,
 * за которую можно сразу тянуть и менять размер виджета!
 */
@Composable
private fun LiquidCornerResizeOverlay(
    item: HomeItem,
    geometry: HomeGeometry,
    columns: Int,
    rows: Int,
    onStart: () -> Unit,
    onBounds: (x: Int, y: Int, w: Int, h: Int) -> Boolean,
) {
    val density = LocalDensity.current
    val current by rememberUpdatedState(item)
    val commit by rememberUpdatedState(onBounds)
    val cellW = geometry.cellW
    val cellH = geometry.cellH
    if (cellW <= 0f || cellH <= 0f) return

    val r = androidx.compose.ui.geometry.Rect(
        geometry.grid.left + item.x * cellW,
        geometry.grid.top + item.y * cellH,
        geometry.grid.left + (item.x + item.w) * cellW,
        geometry.grid.top + (item.y + item.h) * cellH,
    )
    var dragging by remember(item.id) { mutableStateOf(false) }
    val appear = remember { androidx.compose.animation.core.Animatable(0.55f) }
    LaunchedEffect(item.id) { appear.animateTo(1f, androidx.compose.animation.core.spring(0.68f, 460f)) }
    val dragScale by animateFloatAsState(if (dragging) 1.24f else 1f, androidx.compose.animation.core.spring(0.65f, 450f), label = "liqResize")

    val handleSize = 54.dp
    val handlePx = with(density) { handleSize.toPx() }
    val cx = r.right - handlePx * 0.62f
    val cy = r.bottom - handlePx * 0.62f

    Box(
        Modifier
            .offset { IntOffset(cx.roundToInt(), cy.roundToInt()) }
            .size(handleSize)
            .systemGestureExclusion()
            .pointerInput(item.id, cellW, cellH, columns, rows) {
                var accX = 0f
                var accY = 0f
                var startW = 1
                var startH = 1
                detectDragGestures(
                    onDragStart = {
                        onStart()
                        dragging = true
                        accX = 0f
                        accY = 0f
                        startW = current.w
                        startH = current.h
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, delta ->
                    change.consume()
                    accX += delta.x
                    accY += delta.y
                    val it0 = current
                    val nw = (startW + (accX / cellW).roundToInt()).coerceIn(1, (columns - it0.x).coerceAtLeast(1))
                    val nh = (startH + (accY / cellH).roundToInt()).coerceIn(1, (rows - it0.y).coerceAtLeast(1))
                    if (nw != it0.w || nh != it0.h) {
                        commit(it0.x, it0.y, nw, nh)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .size(30.dp)
                .graphicsLayer {
                    val s = appear.value * dragScale
                    scaleX = s
                    scaleY = s
                    alpha = ((appear.value - 0.55f) / 0.45f).coerceIn(0f, 1f)
                },
        ) {
            val stroke = 5.2.dp.toPx()
            val inset = 4.dp.toPx()
            // Мягкая тень под белой дугой, чтобы дуга была отлично видна и на светлых обоях
            drawArc(
                color = Color.Black.copy(alpha = 0.28f),
                startAngle = 8f,
                sweepAngle = 74f,
                useCenter = false,
                topLeft = Offset(-inset, -inset + 1.5.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(size.width, size.height),
                style = Stroke(width = stroke + 2.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = Color.White.copy(alpha = if (dragging) 1f else 0.95f),
                startAngle = 8f,
                sweepAngle = 74f,
                useCenter = false,
                topLeft = Offset(-inset, -inset),
                size = androidx.compose.ui.geometry.Size(size.width, size.height),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Верхняя панель режима редактирования рабочего стола (скриншоты 5 и 6):
 * слева стеклянная капсула «+» (открывает выпадающее Liquid Glass меню), справа — «Готово».
 * Обе капсулы и меню преломляют И обои, И приложения под собой (через homeBackdrop),
 * а цвет текста адаптируется к светлым и тёмным обоям/теме.
 */
@Composable
private fun HomeEditOverlay(
    plusOpen: Boolean,
    onTogglePlus: () -> Unit,
    onDismissPlus: () -> Unit,
    onDone: () -> Unit,
    onAddWidget: () -> Unit,
    onCustomize: () -> Unit,
    onWallpaper: () -> Unit,
    geometry: HomeGeometry,
) {
    val haptics = LocalHaptics.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val s = LocalSettings.current
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            geometry.controls.remove("edit_plus")
            geometry.controls.remove("edit_done")
        }
    }

    // ---------- Material 3 Expressive и Material You Lite: родной стиль темы без белого Liquid Glass и без Cookie на кнопках ----------
    if (!spec.glass) {
        val isExpr = spec.accentChrome
        val menuShape = if (isExpr) MaterialTheme.shapes.extraLarge else RoundedCornerShape(16.dp)
        val menuBg = if (isExpr) cs.surfaceContainerLow else cs.surfaceContainerHigh
        val menuFg = cs.onSurface

        Box(Modifier.fillMaxSize()) {
            if (plusOpen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismissPlus() },
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onTogglePlus()
                        },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = cs.surfaceContainerHigh,
                            contentColor = cs.onSurface,
                        ),
                        modifier = Modifier
                            .size(44.dp)
                            .onGloballyPositioned { geometry.controls["edit_plus"] = it.boundsInRoot() },
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(22.dp))
                    }

                    androidx.compose.material3.Button(
                        onClick = {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onDone()
                        },
                        shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                        modifier = Modifier.onGloballyPositioned { geometry.controls["edit_done"] = it.boundsInRoot() },
                    ) {
                        Text(stringResource(R.string.home_edit_done))
                    }
                }

                AnimatedVisibility(
                    visible = plusOpen,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        scaleIn(
                            MaterialTheme.motionScheme.defaultSpatialSpec(),
                            initialScale = 0.78f,
                            transformOrigin = TransformOrigin(0.08f, 0f),
                        ),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.86f, transformOrigin = TransformOrigin(0.08f, 0f)),
                ) {
                    Surface(
                        shape = menuShape,
                        color = menuBg,
                        contentColor = menuFg,
                        shadowElevation = if (isExpr) 4.dp else 1.dp,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .width(244.dp)
                            .then(if (!isExpr) Modifier.border(1.dp, cs.outlineVariant, menuShape) else Modifier),
                    ) {
                        Column(Modifier.padding(vertical = 6.dp, horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(
                                Triple(Icons.Rounded.Widgets, stringResource(R.string.home_edit_add_widget), onAddWidget),
                                Triple(Icons.Rounded.Tune, stringResource(R.string.home_edit_customize), onCustomize),
                                Triple(Icons.Rounded.Wallpaper, stringResource(R.string.home_edit_wallpaper), onWallpaper),
                            ).forEachIndexed { idx, (ic, label, act) ->
                                val itemShape = RoundedCornerShape(
                                    topStart = if (idx == 0) (if (isExpr) 20.dp else 12.dp) else 8.dp,
                                    topEnd = if (idx == 0) (if (isExpr) 20.dp else 12.dp) else 8.dp,
                                    bottomStart = if (idx == 2) (if (isExpr) 20.dp else 12.dp) else 8.dp,
                                    bottomEnd = if (idx == 2) (if (isExpr) 20.dp else 12.dp) else 8.dp,
                                )
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(itemShape)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = androidx.compose.material3.ripple(),
                                        ) {
                                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                            act()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(ic, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
                                    Text(
                                        label,
                                        color = menuFg,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // ---------- Liquid Glass (iOS 26) ----------
    val lightPill = com.example.expressivelauncher.ui.lightGlassSurface()
    val pillInk = if (lightPill) Color(0xFF1C1C1E) else Color.White
    val pillTint = if (lightPill) Color.White else Color(0xFF1C1E26)
    val pillAlpha = 0.52f
    val menuInk = if (dark) Color.White else Color(0xFF1C1C1E)
    val menuBg = if (dark) Color(0xFF1E1F26) else Color(0xFFF6F7FB)
    Box(Modifier.fillMaxSize()) {
        if (plusOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismissPlus() },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 18.dp, vertical = 6.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val pillShape = CircleShape
                com.example.expressivelauncher.ui.components.LiquidSurface(
                    shape = pillShape,
                    color = pillTint,
                    alpha = pillAlpha,
                    frosted = true,
                    tintAlphaOverride = pillAlpha,
                    shadow = true,
                    blockTouches = false,
                    modifier = Modifier
                        .height(36.dp)
                        .width(52.dp)
                        .liquidPress()
                        .onGloballyPositioned { geometry.controls["edit_plus"] = it.boundsInRoot() }
                        .clip(pillShape)
                        .clickable {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onTogglePlus()
                        },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, null, tint = pillInk, modifier = Modifier.size(20.dp))
                    }
                }

                com.example.expressivelauncher.ui.components.LiquidSurface(
                    shape = pillShape,
                    color = pillTint,
                    alpha = pillAlpha,
                    frosted = true,
                    tintAlphaOverride = pillAlpha,
                    shadow = true,
                    blockTouches = false,
                    modifier = Modifier
                        .height(36.dp)
                        .liquidPress()
                        .onGloballyPositioned { geometry.controls["edit_done"] = it.boundsInRoot() }
                        .clip(pillShape)
                        .clickable {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onDone()
                        },
                ) {
                    Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.home_edit_done),
                            color = pillInk,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Выпадающее Liquid Glass меню под кнопкой «+» (и размытие, и преломление Liquid Glass, сочный пружинный вход!)
            AnimatedVisibility(
                visible = plusOpen,
                enter = fadeIn(tween(160)) +
                    scaleIn(
                        androidx.compose.animation.core.spring(dampingRatio = 0.90f, stiffness = 390f),
                        initialScale = 0.78f,
                        transformOrigin = TransformOrigin(0.08f, 0f),
                    ),
                exit = fadeOut(tween(140)) +
                    scaleOut(tween(160), targetScale = 0.76f, transformOrigin = TransformOrigin(0.08f, 0f)),
            ) {
                val menuShape = RoundedCornerShape(28.dp)
                com.example.expressivelauncher.ui.components.LiquidSurface(
                    shape = menuShape,
                    color = menuBg,
                    alpha = 0.66f,
                    frosted = true,
                    tintAlphaOverride = 0.64f,
                    shadow = true,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .width(236.dp)
                        .liquidPress(draggablePanel = true),
                ) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        PlusMenuItem(Icons.Rounded.Widgets, stringResource(R.string.home_edit_add_widget), menuInk, divider = false, onClick = onAddWidget)
                        PlusMenuItem(Icons.Rounded.Settings, stringResource(R.string.home_edit_customize), menuInk, divider = true, onClick = onCustomize)
                        PlusMenuItem(Icons.Rounded.Wallpaper, stringResource(R.string.home_edit_wallpaper), menuInk, divider = true, onClick = onWallpaper)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlusMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    ink: Color,
    divider: Boolean,
    onClick: () -> Unit,
) {
    val haptics = LocalHaptics.current
    Column(Modifier.fillMaxWidth().liquidPress(subtle = true)) {
        if (divider) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(0.6.dp).background(ink.copy(alpha = 0.10f)))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable {
                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                    onClick()
                }
                .padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(20.dp))
            Text(
                text,
                color = ink,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            )
        }
    }
}

private enum class Edge { LEFT, TOP, RIGHT, BOTTOM }

/**
 * Рамка изменения размера виджета в духе One UI: четыре ручки по серединам сторон.
 * Рамка идёт за пальцем плавно, а виджет перескакивает по клеткам сетки; соседи расступаются.
 */
@Composable
private fun WidgetResizeFrame(
    item: HomeItem,
    geometry: HomeGeometry,
    columns: Int,
    rows: Int,
    onStart: () -> Unit,
    onBounds: (x: Int, y: Int, w: Int, h: Int) -> Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val current by rememberUpdatedState(item)
    val commit by rememberUpdatedState(onBounds)
    val cellW = geometry.cellW
    val cellH = geometry.cellH
    if (cellW <= 0f || cellH <= 0f) return
    fun rectOf(i: HomeItem) = androidx.compose.ui.geometry.Rect(
        geometry.grid.left + i.x * cellW, geometry.grid.top + i.y * cellH,
        geometry.grid.left + (i.x + i.w) * cellW, geometry.grid.top + (i.y + i.h) * cellH,
    )
    var live by remember(item.id) { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val snapped = rectOf(item)
    // Когда палец отпущен, рамка мягко садится на клетки
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.geometry.Rect>()
    val shown by androidx.compose.animation.core.animateValueAsState(
        live ?: snapped, androidx.compose.ui.geometry.Rect.VectorConverter, spec, label = "resizeFrame",
    )
    val r = if (live != null) live!! else shown
    val pad = with(density) { 4.dp.toPx() }
    val appear = remember { androidx.compose.animation.core.Animatable(0.85f) }
    LaunchedEffect(item.id) { appear.animateTo(1f, androidx.compose.animation.core.spring(0.55f, 600f)) }

    Box(
        Modifier
            .offset { IntOffset((r.left + pad).roundToInt(), (r.top + pad).roundToInt()) }
            .size(with(density) { (r.width - 2 * pad).coerceAtLeast(1f).toDp() }, with(density) { (r.height - 2 * pad).coerceAtLeast(1f).toDp() })
            .graphicsLayer { scaleX = appear.value; scaleY = appear.value; alpha = ((appear.value - 0.85f) / 0.15f).coerceIn(0f, 1f) }
            .border(3.dp, colors.primary, RoundedCornerShape(24.dp)),
    )

    val handle = 30.dp
    val handlePx = with(density) { handle.toPx() }
    for (edge in Edge.entries) {
        val cx = when (edge) { Edge.LEFT -> r.left + pad; Edge.RIGHT -> r.right - pad; else -> r.center.x }
        val cy = when (edge) { Edge.TOP -> r.top + pad; Edge.BOTTOM -> r.bottom - pad; else -> r.center.y }
        Box(
            Modifier
                .offset { IntOffset((cx - handlePx).roundToInt(), (cy - handlePx).roundToInt()) }
                // Зона касания вдвое больше видимой ручки: попасть пальцем легко
                .size(handle * 2)
                // У края экрана ручку не должен перехватывать системный жест «Назад»
                .systemGestureExclusion()
                .pointerInput(item.id, edge, cellW, cellH, columns, rows) {
                    var pending: HomeItem? = null
                    detectDragGestures(
                        onDragStart = {
                            onStart()
                            pending = null
                            live = rectOf(current)
                        },
                        onDragEnd = {
                            pending?.let { commit(it.x, it.y, it.w, it.h) }
                            live = null
                        },
                        onDragCancel = { live = null },
                    ) { change, delta ->
                        change.consume()
                        val l = live ?: return@detectDragGestures
                        val minW = cellW * 0.8f
                        val minH = cellH * 0.8f
                        val next = when (edge) {
                            Edge.LEFT -> l.copy(left = (l.left + delta.x).coerceIn(geometry.grid.left, l.right - minW))
                            Edge.RIGHT -> l.copy(right = (l.right + delta.x).coerceIn(l.left + minW, geometry.grid.right))
                            Edge.TOP -> l.copy(top = (l.top + delta.y).coerceIn(geometry.grid.top, l.bottom - minH))
                            Edge.BOTTOM -> l.copy(bottom = (l.bottom + delta.y).coerceIn(l.top + minH, geometry.grid.bottom))
                        }
                        live = next
                        val it0 = current
                        var x = it0.x; var y = it0.y; var w = it0.w; var h = it0.h
                        when (edge) {
                            Edge.LEFT -> { val nx = ((next.left - geometry.grid.left) / cellW).roundToInt().coerceIn(0, it0.x + it0.w - 1); w = it0.x + it0.w - nx; x = nx }
                            Edge.RIGHT -> w = ((next.right - geometry.grid.left) / cellW).roundToInt().coerceIn(it0.x + 1, columns) - it0.x
                            Edge.TOP -> { val ny = ((next.top - geometry.grid.top) / cellH).roundToInt().coerceIn(0, it0.y + it0.h - 1); h = it0.y + it0.h - ny; y = ny }
                            Edge.BOTTOM -> h = ((next.bottom - geometry.grid.top) / cellH).roundToInt().coerceIn(it0.y + 1, rows) - it0.y
                        }
                        pending = it0.copy(x = x, y = y, w = w, h = h)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val active = live != null
            val size by animateDpAsState(if (active) 22.dp else 18.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "handle")
            Box(
                Modifier
                    .graphicsLayer { scaleX = appear.value; scaleY = appear.value }
                    .size(size)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .border(3.dp, colors.onPrimary, CircleShape),
            )
        }
    }
}
