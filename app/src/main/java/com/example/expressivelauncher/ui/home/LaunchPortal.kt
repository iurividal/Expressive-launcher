package com.example.expressivelauncher.ui.home

import android.graphics.Matrix as AndroidMatrix
import android.graphics.Path as AndroidPath
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath
import com.example.expressivelauncher.data.IconShape
import com.example.expressivelauncher.data.LaunchAnimStyle
import com.example.expressivelauncher.data.LaunchCornerPreset
import com.example.expressivelauncher.ui.Fx
import com.example.expressivelauncher.ui.LocalHostView
import com.example.expressivelauncher.ui.components.IconLook
import com.example.expressivelauncher.ui.theme.tunedDamping
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Фигура значка как многоугольник в квадрате 0..1: с неё начинается морфинг при запуске. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun IconShape.polygon(): RoundedPolygon = when (this) {
    IconShape.CIRCLE -> MaterialShapes.Circle
    IconShape.SQUIRCLE -> unitRect(0.68f)
    IconShape.ROUNDED -> unitRect(0.44f)
    IconShape.COOKIE_9 -> MaterialShapes.Cookie9Sided
    IconShape.COOKIE_12 -> MaterialShapes.Cookie12Sided
    IconShape.CLOVER_4 -> MaterialShapes.Clover4Leaf
    IconShape.FLOWER -> MaterialShapes.Flower
    IconShape.SUNNY -> MaterialShapes.Sunny
    IconShape.PENTAGON -> MaterialShapes.Pentagon
    IconShape.GEM -> MaterialShapes.Gem
    IconShape.PILL -> MaterialShapes.Pill
    IconShape.PUFFY -> MaterialShapes.Puffy
    IconShape.CONTINUOUS -> ContinuousSquircle
}

/**
 * Маска значков iOS: скруглённый квадрат с непрерывной кривизной (сглаживание углов), а не дуги окружности.
 * Радиус ≈ 22 % стороны, как у значков iPhone.
 */
val ContinuousSquircle: RoundedPolygon by lazy {
    RoundedPolygon.rectangle(width = 2f, height = 2f, rounding = CornerRounding(0.47f, smoothing = 0.62f)).normalized()
}

private fun unitRect(rounding: Float) = RoundedPolygon.rectangle(width = 2f, height = 2f, rounding = CornerRounding(rounding)).normalized()

/** Морфинги считаются один раз на фигуру: построение Morph заметно дороже одного кадра анимации. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object ShapeMorphs {
    private val polygons = ConcurrentHashMap<IconShape, RoundedPolygon>()
    private val windows = ConcurrentHashMap<IconShape, Morph>()
    private val presses = ConcurrentHashMap<IconShape, Morph>()

    /** Скругление окна в момент окончания морфинга, в долях стороны. */
    const val WINDOW_CORNER = 0.28f
    private val windowPolygon by lazy { unitRect(WINDOW_CORNER * 2f) }
    private val squircle by lazy { unitRect(0.68f) }

    fun polygon(shape: IconShape): RoundedPolygon = polygons.getOrPut(shape) { shape.polygon() }
    fun window(shape: IconShape): Morph = windows.getOrPut(shape) { Morph(polygon(shape), windowPolygon) }

    /** Значок под пальцем: любая фигура мягко перетекает в круг, а круг — в скруглённый квадрат. */
    fun press(shape: IconShape): Morph = presses.getOrPut(shape) {
        Morph(polygon(shape), if (shape == IconShape.CIRCLE) squircle else MaterialShapes.Circle)
    }
}

// ---------- Машина состояний запуска ----------

/** Фаза перехода. Единственный источник правды: других флагов «открыто/закрывается» нет. */
enum class LaunchPhase { Idle, Opening, Open, Closing }

private const val LAUNCH_AT = 0.94f

/** Откуда запустили приложение: туда же окно и вернётся. */
sealed interface LaunchSource {
    /** Значок на столе или в доке: он скрыт, пока окно на экране. */
    data class Home(val itemId: String) : LaunchSource
    /** Приложение из папки: окно возвращается в значок папки и растворяется в нём. */
    data class Folder(val folderId: String) : LaunchSource
    /** Приложение из миниатюры большой папки: окно растёт из его значка и возвращается в него. */
    data class FolderApp(val folderId: String, val appKey: String) : LaunchSource
    /** Меню приложений, поиск: значок есть только пока открыто меню. */
    data object Free : LaunchSource
}

/**
 * Куда сейчас смотрит значок: [rect] в координатах окна; [fade] — окно растворяется в конце пути;
 * [visibility] — насколько виден сам значок (меню приложений закрывается — значок в нём гаснет вместе с ним).
 */
class LaunchAnchor(val rect: Rect, val fade: Boolean = false, val visibility: Float = 1f)

/** Пружины перехода. [slow] — во сколько раз медленнее обычного (отладочный режим ×5). */
class LaunchSpecs(
    val open: AnimationSpec<Float>,
    val close: AnimationSpec<Float>,
    val away: AnimationSpec<Float>,
    val slow: Float,
)

/** Куда летит окно при сворачивании. */
internal enum class AnchorMode {
    /** Следит за значком на столе: страница, док, поворот экрана. */
    LIVE,
    /** Точка, из которой запустили (папка, меню приложений). */
    FIXED,
    /** Значка не видно: окно уходит в центр и растворяется. */
    CENTER,
}

/**
 * Один переход «значок ⇄ окно». Сам объект служит токеном: корутина, которая закончилась позже,
 * чем переход сменился, видит, что она уже не текущая, и ничего не трогает.
 */
@Stable
class LaunchFlight internal constructor(
    val appKey: String,
    val source: LaunchSource,
    val look: IconLook?,
    internal val iconPolygon: RoundedPolygon,
    internal val morph: Morph,
    internal val from: Rect,
    internal var pauseMark: Int,
    internal var launch: () -> Boolean,
    /** Фон стартового окна приложения: к нему приходит карточка, чтобы окно проявилось без вспышки. */
    internal val endColor: Color?,
    /** Источник — растянутая плитка приложения (2×1 и т. п.), а не квадратный значок. */
    internal val tile: Boolean = false,
    /** Размер самого значка внутри плитки: карточка возвращается к нему, а не растягивает рисунок. */
    internal val iconPx: Float = 0f,
    /** Скругление плитки: с него начинается форма карточки. */
    internal val tileCornerPx: Float = 0f,
    /** Цвет плитки: им залита карточка, пока она не превратилась в окно приложения. */
    internal val tileColor: Color? = null,
) {
    internal val anim = Animatable(0f, visibilityThreshold = 0.0005f).apply {
        // Жёсткий предохранитель от «разлёта» пружины при быстрых многократных тапах/разворотах
        updateBounds(lowerBound = -0.06f, upperBound = 1.06f)
    }
    val progress: Float get() = anim.value
    var phase by mutableStateOf(LaunchPhase.Opening)
        internal set
    internal var mode = if (source is LaunchSource.Home || source is LaunchSource.FolderApp) AnchorMode.LIVE else AnchorMode.FIXED
    internal var fade = false
    internal var lastAnchor = from
    internal var lastVisibility = 1f
    internal var job: Job? = null
    internal var animToken: Int = 0
    /** Приложение ещё предстоит запустить на этом открытии: запуск ждёт, пока карточка почти заполнит экран. */
    internal var needsLaunch = true
    internal var openedAtMs: Long = android.os.SystemClock.uptimeMillis()
}

/**
 * Анимация запуска в окне самого лаунчера. Чужое окно сторонний лаунчер двигать не может (RemoteAnimation есть
 * только у системного), а свою анимацию для окна другой задачи Android 13+ игнорирует. Поэтому морфинг значка в окно
 * рисуем сами, а приложение запускаем, когда карточка почти заполнила экран ([LAUNCH_AT]): система лишь проявляет
 * его окно поверх карточки. При возвращении система убирает окно приложения, а под ним карточка сворачивается
 * в значок на его нынешнем месте. Открыть и сразу закрыть — значит не запустить приложение вовсе.
 *
 * Все параметры кадра — функции одного [LaunchFlight.progress], которым управляет пружина. Прерывание в любую
 * сторону продолжает пружину с текущего значения и текущей скорости, поэтому картинка всегда непрерывна.
 * [current] — открывается, открыто или закрывается; [leaving] — прошлые приложения, которые
 * досворачиваются в свои значки, пока открывается новое.
 */
@Stable
class LaunchPortal(private val scope: CoroutineScope) {
    var current by mutableStateOf<LaunchFlight?>(null)
        private set
    /** Прошлые окна, которые досворачиваются в свои значки. Обычно одно; при очень быстром переключении больше. */
    val leaving: List<LaunchFlight> get() = away
    private val away = mutableStateListOf<LaunchFlight>()

    val phase: LaunchPhase get() = current?.phase ?: LaunchPhase.Idle
    val active: Boolean get() = current != null || away.isNotEmpty()

    /**
     * Лаунчер остановлен: карточку не рисуем (иначе она попадёт в снимок обзора и шторки),
     * но переход сохраняем — по возвращении на стол он свернётся в значок.
     */
    var hidden by mutableStateOf(false)
        private set

    /** Актуальная позиция значка источника; null — значок не виден. Стол обновляет её на каждой композиции. */
    var locate: (LaunchSource, Rect) -> LaunchAnchor? = { _, _ -> null }
    var specs: LaunchSpecs = defaultSpecs()
    var animStyle: LaunchAnimStyle = LaunchAnimStyle.EXPRESSIVE
    var cornerPreset: LaunchCornerPreset = LaunchCornerPreset.DEFAULT

    /** The real icon takes over as the returning window reaches its cell. */
    fun iconAlpha(itemId: String): Float {
        val flight = current?.takeIf { it.hides(itemId) } ?: away.firstOrNull { it.hides(itemId) } ?: return 1f
        return if (flight.phase == LaunchPhase.Closing && !flight.fade)
            1f - smooth(0f, 0.12f, flight.progress) else 0f
    }

    /** Миниатюра большой папки скрыта, пока из неё выросло окно или оно возвращается в неё. */
    fun concealsFolderApp(folderId: String, appKey: String): Boolean =
        current.hidesFolderApp(folderId, appKey) || away.any { it.hidesFolderApp(folderId, appKey) }

    private fun LaunchFlight?.hides(itemId: String): Boolean {
        val s = this?.source
        return s is LaunchSource.Home && s.itemId == itemId
    }

    private fun LaunchFlight?.hidesFolderApp(folderId: String, appKey: String): Boolean {
        val s = this?.source
        return s is LaunchSource.FolderApp && s.folderId == folderId && s.appKey == appKey
    }

    /** Насколько стол ушёл под окно: 0 — стол как обычно, 1 — окно на весь экран. */
    fun desktopProgress(): Float {
        var d = current?.progress ?: 0f
        for (f in away) d = max(d, f.progress)
        return d.coerceIn(0f, 1f)
    }

    /**
     * Тап по значку. Повторный тап по тому же значку во время открытия ничего не делает, во время закрытия
     * разворачивает пружину обратно. Тап по другому значку отправляет текущее окно в свой значок и открывает новое.
     * [pauses] — сколько раз лаунчер уходил в паузу: так видно, показалось ли приложение.
     */
    fun open(
        appKey: String,
        source: LaunchSource,
        from: Rect,
        look: IconLook?,
        shape: IconShape,
        endColor: Color?,
        pauses: () -> Int,
        launch: () -> Boolean,
        /** Растянутая плитка приложения: карточка растёт из всей плитки, а не из квадратного значка. */
        tile: Boolean = false,
        iconPx: Float = 0f,
        tileCornerPx: Float = 0f,
        tileColor: Color? = null,
    ) {
        // Пользователь явно нажал на значок — окно лаунчера на экране, сбрасываем возможный зависший флаг hidden
        hidden = false
        val safeFrom = if (
            from.left.isFinite() && from.top.isFinite() && from.right.isFinite() && from.bottom.isFinite() &&
            from.width >= 4f && from.height >= 4f
        ) from else Rect(0f, 0f, 128f, 128f)
        val cur = current
        if (cur != null && cur.appKey == appKey && cur.source == source) {
            // Повторный тап во время активного раскрытия ничего не делает; но если карточка зависла в Open
            // после неудачного/прозрачного запуска — разрешаем повторное открытие
            val staleOpen = cur.phase == LaunchPhase.Open &&
                (pauses() > cur.pauseMark || android.os.SystemClock.uptimeMillis() - cur.openedAtMs > 500L)
            if (cur.phase != LaunchPhase.Closing && !staleOpen) return
            cur.launch = launch
            cur.openedAtMs = android.os.SystemClock.uptimeMillis()
            runOpen(cur, pauses)
            return
        }
        // Нажали значок приложения, которое ещё досворачивается: разворачиваем его же пружину, а не начинаем заново
        val back = away.firstOrNull { it.appKey == appKey && it.source == source }
        if (back != null) {
            away.remove(back)
            if (cur != null) sendAway(cur)
            back.launch = launch
            back.openedAtMs = android.os.SystemClock.uptimeMillis()
            current = back
            runOpen(back, pauses)
            return
        }
        if (cur != null) sendAway(cur)
        val f = LaunchFlight(
            appKey, source, look, ShapeMorphs.polygon(shape), ShapeMorphs.window(shape), safeFrom, pauses(), launch, endColor,
            tile = tile, iconPx = iconPx, tileCornerPx = tileCornerPx, tileColor = tileColor,
        )
        current = f
        runOpen(f, pauses)
    }

    /** «Домой» или «Назад» из приложения. [keepFree] — меню приложений останется открытым, окно можно вернуть в него. */
    fun close(keepFree: Boolean = true) {
        lastLaunchKey = ""
        lastLaunchAtMs = 0L
        val f = current ?: return
        f.needsLaunch = false
        if (f.phase == LaunchPhase.Closing) {
            // Если меню приложений закрывается жестом «Домой» уже во время возврата, перенаправляем окно в центр
            if (!keepFree && f.source is LaunchSource.Free && f.mode != AnchorMode.CENTER) {
                f.mode = AnchorMode.CENTER
                f.fade = true
            }
            return
        }
        startClosing(f, specs.close, keepFree)
    }

    /**
     * Лаунчер скрыт целиком (onStop). Карточку запущенного приложения сохраняем (но не рисуем,
     * чтобы не попала в снимок обзора), а незапущенные или уже сворачивающиеся — сразу убираем,
     * чтобы при быстром возвращении не всплыл чужой или зависший перелёт.
     */
    fun onHidden() {
        hidden = true
        away.toList().forEach(::finish)
        val f = current ?: return
        if (f.phase == LaunchPhase.Closing || f.needsLaunch) {
            finish(f)
            return
        }
        if (f.phase == LaunchPhase.Opening) {
            // Приложение уже запущено: фиксируем карточку в Open (1f), чтобы onResumed всегда сворачивал её чисто сверху
            val token = ++f.animToken
            f.job?.cancel()
            f.job = null
            f.phase = LaunchPhase.Open
            scope.launch {
                if (current === f && f.animToken == token && f.phase == LaunchPhase.Open) {
                    runCatching { f.anim.snapTo(1f) }
                }
            }
        }
    }

    /**
     * Лаунчер снова на переднем плане. Если показалось приложение — окно втягивается в свой значок тем же
     * движением, что и раскрывалось. [keepFree] == false, если возврат был жестом «Домой» и шторка уже закрыта.
     */
    fun onResumed(pauses: Int, keepFree: Boolean = true) {
        hidden = false
        lastLaunchKey = ""
        lastLaunchAtMs = 0L
        val f = current ?: return
        if (pauses > f.pauseMark || f.phase == LaunchPhase.Open) close(keepFree = keepFree)
    }

    /** Мгновенно убирает всё: значки видимы, стол в исходном состоянии. */
    fun reset() {
        current?.let(::finish)
        away.toList().forEach(::finish)
    }

    private var lastLaunchKey: String = ""
    private var lastLaunchAtMs: Long = 0L

    private fun tryLaunch(f: LaunchFlight): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        if (f.appKey == lastLaunchKey && now - lastLaunchAtMs < 180L) return true
        lastLaunchKey = f.appKey
        lastLaunchAtMs = now
        return f.launch()
    }

    private fun runOpen(f: LaunchFlight, pauses: () -> Int) {
        f.phase = LaunchPhase.Opening
        // Каждое открытие запускает приложение заново: после «Домой» оно в фоне, его нужно вернуть
        f.needsLaunch = true
        f.pauseMark = pauses()
        val onFrame: () -> Unit = {
            if (f.needsLaunch && f.anim.value >= LAUNCH_AT &&
                current === f && f.phase == LaunchPhase.Opening && !hidden && pauses() == f.pauseMark
            ) {
                f.needsLaunch = false
                // Не запустилось — карточка сворачивается обратно. Через диспетчер: не перезапускаем пружину из её же кадра
                if (!tryLaunch(f)) scope.launch { if (current === f) close() }
            }
        }
        animate(f, 1f, specs.open, onFrame) {
            if (current !== f || f.phase != LaunchPhase.Opening) return@animate
            // Страховка: если пружина завершилась на редком кадре, минуя onFrame >= LAUNCH_AT, всё равно запускаем приложение
            if (f.needsLaunch && !hidden && pauses() == f.pauseMark) {
                f.needsLaunch = false
                if (!tryLaunch(f)) {
                    close()
                    return@animate
                }
            }
            f.phase = LaunchPhase.Open
            // Приложение могло ничего не показать (активность-заглушка): не оставляем пустую карточку
            delay((TRAMPOLINE_TIMEOUT_MS * specs.slow).toLong())
            if (current === f && f.phase == LaunchPhase.Open && pauses() == f.pauseMark) close()
        }
    }

    private fun startClosing(f: LaunchFlight, spec: AnimationSpec<Float>, keepFree: Boolean) {
        // Цель меняем, только когда окно почти на весь экран: на середине пути смена цели дала бы скачок
        if (f.anim.value >= RETARGET_FROM || !f.needsLaunch && f.phase == LaunchPhase.Open) {
            val anchor = locate(f.source, f.from)?.takeIf { keepFree || f.source !is LaunchSource.Free }
            if (anchor == null) {
                f.mode = AnchorMode.CENTER
                f.fade = true
            } else {
                f.mode = AnchorMode.LIVE
                f.fade = anchor.fade
                f.lastAnchor = anchor.rect
            }
        }
        f.phase = LaunchPhase.Closing
        animate(f, 0f, spec) { finish(f) }
    }

    /** Окно A досворачивается быстрой пружиной, пока открывается B; держим не больше 2 уходящих окон. */
    private fun sendAway(f: LaunchFlight) {
        if (current === f) current = null
        f.needsLaunch = false
        while (away.size >= 2) {
            finish(away.first())
        }
        if (f !in away) away.add(f)
        startClosing(f, specs.away, keepFree = true)
    }

    private fun finish(f: LaunchFlight) {
        f.animToken++
        f.needsLaunch = false
        f.job?.cancel()
        f.job = null
        f.phase = LaunchPhase.Idle
        if (current === f) current = null
        away.remove(f)
    }

    /**
     * Единственное место, где запускается пружина. Скорость берём до отмены прошлой анимации
     * и ограничиваем, чтобы при быстрых многократных тапах пружина не «разгонялась» до безумия.
     */
    private fun animate(
        f: LaunchFlight,
        target: Float,
        spec: AnimationSpec<Float>,
        onFrame: (() -> Unit)? = null,
        then: suspend () -> Unit,
    ) {
        val rawVel = f.anim.velocity
        val velocity = if (rawVel.isFinite()) rawVel.coerceIn(-3.5f, 3.5f) else 0f
        val token = ++f.animToken
        f.job?.cancel()
        f.job = scope.launch {
            try {
                f.anim.animateTo(target, spec, initialVelocity = velocity) {
                    if (f.animToken == token) onFrame?.invoke()
                }
                if (f.animToken == token) then()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (f.animToken == token) finish(f)
            }
        }
    }

    /** Где сейчас значок, к которому привязано окно. Вызывается при отрисовке. */
    internal fun anchorOf(f: LaunchFlight, size: Size): Rect = when (f.mode) {
        AnchorMode.CENTER -> Rect(Offset(size.width / 2f, size.height / 2f), f.from.width / 2f)
        AnchorMode.FIXED -> f.from
        AnchorMode.LIVE -> locate(f.source, f.from)?.let {
            f.lastAnchor = it.rect
            f.lastVisibility = it.visibility.coerceIn(0f, 1f)
            it.rect
        } ?: f.lastAnchor
    }

    private companion object {
        const val TRAMPOLINE_TIMEOUT_MS = 2500L
        const val RETARGET_FROM = 0.9f
    }
}

/** Во сколько раз медленнее отладочный режим. */
const val DEBUG_SLOW_FACTOR = 5f

/**
 * Пружины перехода. Жёсткость делится на квадрат замедления: время пружины обратно пропорционально корню из жёсткости.
 * Открытие ≈ 350–400 мс с лёгким перелётом, закрытие ≈ 450–550 мс: окно мягко втягивается в значок,
 * а не схлопывается рывком.
 */
fun launchSpecs(
    expressive: Boolean,
    fx: Fx,
    closeScale: Float,
    slow: Boolean,
    style: LaunchAnimStyle = LaunchAnimStyle.EXPRESSIVE,
): LaunchSpecs {
    val k = if (slow) DEBUG_SLOW_FACTOR else 1f
    val speed2 = fx.speed * fx.speed / (k * k)
    val openDamp = when (style) {
        // Expressive: упругий пружинный отскок Material 3
        LaunchAnimStyle.EXPRESSIVE -> if (expressive) tunedDamping(0.72f, fx.bounce) else 1f
        // iOS: шелковистое критическое затухание без лишней тряски
        LaunchAnimStyle.IOS -> if (expressive) tunedDamping(0.90f, fx.bounce) else 1f
        // HyperOS: энергичный хлёсткий старт и упругая посадка
        LaunchAnimStyle.HYPEROS -> if (expressive) tunedDamping(0.68f, fx.bounce) else 1f
        // One UI: максимально спокойная, тягучая и солидная кривая без отскока
        LaunchAnimStyle.ONE_UI -> if (expressive) tunedDamping(0.96f, fx.bounce) else 1f
    }
    val openStiff = when (style) {
        LaunchAnimStyle.EXPRESSIVE -> 250f
        LaunchAnimStyle.IOS -> 285f
        LaunchAnimStyle.HYPEROS -> 320f
        LaunchAnimStyle.ONE_UI -> 225f
    }
    val closeDamp = when (style) {
        LaunchAnimStyle.EXPRESSIVE -> if (expressive) tunedDamping(0.78f, fx.bounce) else 1f
        LaunchAnimStyle.IOS -> if (expressive) tunedDamping(0.94f, fx.bounce) else 1f
        LaunchAnimStyle.HYPEROS -> if (expressive) tunedDamping(0.76f, fx.bounce) else 1f
        LaunchAnimStyle.ONE_UI -> if (expressive) tunedDamping(0.98f, fx.bounce) else 1f
    }
    val closeStiff = when (style) {
        LaunchAnimStyle.EXPRESSIVE -> 175f
        LaunchAnimStyle.IOS -> 195f
        LaunchAnimStyle.HYPEROS -> 210f
        LaunchAnimStyle.ONE_UI -> 160f
    }
    return LaunchSpecs(
        open = spring(dampingRatio = openDamp, stiffness = openStiff * speed2, visibilityThreshold = 0.0005f),
        close = spring(
            dampingRatio = closeDamp,
            stiffness = closeStiff * speed2 / (closeScale * closeScale),
            visibilityThreshold = 0.0005f,
        ),
        // Прошлое окно уходит быстро и без отскока: внимание уже на новом приложении
        away = spring(dampingRatio = 1f, stiffness = 900f * speed2, visibilityThreshold = 0.0005f),
        slow = k / fx.speed,
    )
}

private fun defaultSpecs() = launchSpecs(expressive = true, fx = Fx(), closeScale = 1f, slow = false)

// ---------- Стол под окном ----------

/** Насколько уменьшается сетка, когда окно на весь экран. */
const val RECEDE_SCALE = 0.08f

/** Сетка уходит под окно: растворяется и чуть уменьшается. Только свойства слоя, без relayout. */
fun Modifier.launchRecede(portal: LaunchPortal, scaleBy: Float = RECEDE_SCALE): Modifier = graphicsLayer {
    val d = portal.desktopProgress()
    val s = 1f - scaleBy * d
    scaleX = s
    scaleY = s
    alpha = 1f - d
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

/** Док затемняется и размывается, обои вокруг остаются видны. [blur] — размытие внутри окна доступно. */
fun Modifier.launchDim(portal: LaunchPortal, blur: Boolean): Modifier = this
    .graphicsLayer {
        val d = portal.desktopProgress()
        alpha = 1f - 0.4f * d
        val radius = if (blur) 10.dp.toPx() * d else 0f
        renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Decal) else null
        // Отдельный слой нужен только во время перехода: затемнение ложится лишь на нарисованные пиксели дока
        compositingStrategy = if (d > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        val d = portal.desktopProgress()
        if (d > 0f) drawRect(Color.Black, alpha = 0.35f * d, blendMode = BlendMode.SrcAtop)
    }

// ---------- Отрисовка ----------

private fun smooth(from: Float, to: Float, x: Float): Float {
    val k = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return k * k * (3f - 2f * k)
}

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Часть пути, на которой фигура значка становится скруглённым прямоугольником окна. */
private const val MORPH_END = 0.25f
/** Насколько значок вырастает сам, прежде чем начать превращаться в окно. */
private const val GROW = 0.14f
/** Сжатие значка на перелёте пружины в конце закрытия (прогресс меньше нуля): отскок. */
private const val DIP = 2.5f

@Composable
fun LaunchPortalOverlay(portal: LaunchPortal) {
    val surface = MaterialTheme.colorScheme.surface
    val fallback = MaterialTheme.colorScheme.primaryContainer
    val density = LocalDensity.current
    val host = LocalHostView.current
    val iconTargetPx = with(density) { 112.dp.toPx() }
    // Итоговая карточка повторяет скругление дисплея; если система его не сообщает — как у iPhone
    val cornerPx = remember(host, density) {
        val display = if (android.os.Build.VERSION.SDK_INT >= 31) {
            host?.rootWindowInsets?.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat()
        } else null
        val min = with(density) { 16.dp.toPx() }
        display?.takeIf { it >= min } ?: with(density) { 44.dp.toPx() }
    }
    val tools = remember { PortalTools() }

    // Без pointerInput: касания проходят на стол, и значок можно нажать снова в любой момент
    Canvas(Modifier.fillMaxSize()) {
        // Лаунчер остановлен: карточку не рисуем, она осталась бы в снимке обзора. Переход при этом цел
        if (portal.hidden) return@Canvas
        // Стол почти не темнеет: обои остаются видны, стол уходит в глубину (масштаб и прозрачность задаёт HomeScreen)
        drawRect(Color.Black, alpha = 0.12f * portal.desktopProgress())
        // Уходящее окно садится в стол, который гаснет под новым окном: гаснет вместе с ним, без вспышки значка
        val dim = 1f - (portal.current?.progress ?: 0f).coerceIn(0f, 1f)
        for (f in portal.leaving) drawFlight(portal, f, tools, surface, fallback, iconTargetPx, cornerPx, dim)
        portal.current?.let { drawFlight(portal, it, tools, surface, fallback, iconTargetPx, cornerPx, 1f) }
    }
}

private class PortalTools {
    val path = AndroidPath()
    val iconPath = AndroidPath()
    val tmp = AndroidPath()
    val matrix = AndroidMatrix()
    val composePath = path.asComposePath()
    val composeIconPath = iconPath.asComposePath()
}

private fun buildIos26DropletPath(
    path: AndroidPath,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    anchorCx: Float,
    anchorCy: Float,
    screenW: Float,
    screenH: Float,
    suction: Float,
    cornerR: Float,
    customCornerRatio: Float,
) {
    path.rewind()
    val curW = right - left
    val curH = bottom - top
    if (curW <= 1f || curH <= 1f) return

    val s = suction.coerceIn(0f, 1f)
    val minSide = min(curW, curH)
    val k = 0.56f

    val curCx = (left + right) * 0.5f
    val halfScreenW = (screenW * 0.5f).coerceAtLeast(1f)
    val halfScreenH = (screenH * 0.5f).coerceAtLeast(1f)
    val normX = ((anchorCx - halfScreenW) / halfScreenW).coerceIn(-1f, 1f)
    val normY = ((anchorCy - halfScreenH) / halfScreenH).coerceIn(-1f, 1f)
    val iconAtTop = anchorCy < screenH * 0.45f
    val yWeight = (abs(normY) * 1.15f).coerceIn(0.38f, 1f)

    val farW = curW * (1f + 0.018f * s)
    val nearW = max(minSide * 0.54f, curW * (1f - 0.30f * s))

    val farShiftX = -normX * curW * 0.088f * s * yWeight
    val nearShiftX = normX * curW * 0.032f * s * yWeight

    val topW = if (iconAtTop) nearW else farW
    val botW = if (iconAtTop) farW else nearW
    val topCx = curCx + if (iconAtTop) nearShiftX else farShiftX
    val botCx = curCx + if (iconAtTop) farShiftX else nearShiftX

    val tlX = topCx - topW * 0.5f
    val trX = topCx + topW * 0.5f
    val blX = botCx - botW * 0.5f
    val brX = botCx + botW * 0.5f

    val maxRTop = min(topW * 0.46f, curH * 0.44f)
    val maxRBot = min(botW * 0.46f, curH * 0.44f)
    val baseR = if (customCornerRatio >= 0f) {
        cornerR.coerceIn(2f, minSide * 0.48f)
    } else {
        cornerR.coerceIn(2f, minSide * 0.46f)
    }
    val nearBoost = 1f + 0.14f * s
    val farBoost = 1f + 0.05f * s
    val rTop = (baseR * if (iconAtTop) nearBoost else farBoost).coerceIn(2f, maxRTop.coerceAtLeast(2f))
    val rBot = (baseR * if (iconAtTop) farBoost else nearBoost).coerceIn(2f, maxRBot.coerceAtLeast(2f))

    val topStartX = tlX + rTop
    val topEndX = trX - rTop
    val botStartX = blX + rBot
    val botEndX = brX - rBot
    val rightTopY = top + rTop
    val rightBotY = bottom - rBot
    val leftTopY = top + rTop
    val leftBotY = bottom - rBot

    val rCtrl1X = lerpF(trX, brX, if (iconAtTop) 0.12f else 0.10f)
    val rCtrl1Y = lerpF(rightTopY, rightBotY, 0.36f)
    val rCtrl2X = lerpF(trX, brX, if (iconAtTop) 0.90f else 0.88f)
    val rCtrl2Y = lerpF(rightTopY, rightBotY, 0.72f)

    val lCtrl1X = lerpF(blX, tlX, if (iconAtTop) 0.10f else 0.12f)
    val lCtrl1Y = lerpF(leftBotY, leftTopY, 0.28f)
    val lCtrl2X = lerpF(blX, tlX, if (iconAtTop) 0.88f else 0.90f)
    val lCtrl2Y = lerpF(leftBotY, leftTopY, 0.64f)

    path.moveTo(topStartX, top)
    if (topEndX > topStartX + 0.5f) path.lineTo(topEndX, top)
    path.cubicTo(trX - rTop * (1f - k), top, trX, top + rTop * (1f - k), trX, rightTopY)
    if (rightBotY > rightTopY + 0.5f) path.cubicTo(rCtrl1X, rCtrl1Y, rCtrl2X, rCtrl2Y, brX, rightBotY)
    path.cubicTo(brX, bottom - rBot * (1f - k), brX - rBot * (1f - k), bottom, botEndX, bottom)
    if (botEndX > botStartX + 0.5f) path.lineTo(botStartX, bottom)
    path.cubicTo(blX + rBot * (1f - k), bottom, blX, bottom - rBot * (1f - k), blX, leftBotY)
    if (leftBotY > leftTopY + 0.5f) path.cubicTo(lCtrl1X, lCtrl1Y, lCtrl2X, lCtrl2Y, tlX, leftTopY)
    path.cubicTo(tlX, top + rTop * (1f - k), tlX + rTop * (1f - k), top, topStartX, top)
    path.close()
}

private fun DrawScope.drawFlight(
    portal: LaunchPortal,
    f: LaunchFlight,
    t: PortalTools,
    surface: Color,
    fallback: Color,
    iconTargetPx: Float,
    cornerPx: Float,
    dim: Float,
) {
    val p = f.progress.coerceIn(0f, 1f)
    val anchor = portal.anchorOf(f, size)
    val look = f.look
    val accent = f.tileColor ?: look?.accent?.takeIf { it != 0 }?.let { Color(it) } ?: fallback
    // Значок, куда летит окно, исчез вместе с меню приложений: окно гаснет вместе с ним, а не висит на столе
    val visibility = if (f.mode == AnchorMode.LIVE) f.lastVisibility else 1f
    val arrival = if (f.phase == LaunchPhase.Closing && !f.fade && f.source is LaunchSource.Home)
        smooth(0f, 0.12f, p) else 1f
    val alpha = (if (f.fade) smooth(0f, 0.35f, p) else arrival) * dim * visibility
    if (alpha <= 0f) return

    val style = portal.animStyle
    val isClosing = f.phase == LaunchPhase.Closing
    val pc = p.coerceIn(0f, 1f)

    val grow = if (isClosing) 1f else when (style) {
        LaunchAnimStyle.EXPRESSIVE -> 1f + 0.18f * smooth(0f, 0.24f, p)
        LaunchAnimStyle.IOS -> 1f + 0.06f * smooth(0f, 0.24f, p)
        LaunchAnimStyle.HYPEROS -> 1f + 0.14f * smooth(0f, 0.20f, p)
        LaunchAnimStyle.ONE_UI -> 1f + 0.04f * smooth(0f, 0.28f, p)
    }
    val halfW = anchor.width / 2f * grow
    val halfH = anchor.height / 2f * grow
    val cx = anchor.center.x
    val cy = anchor.center.y

    // 2. Раздельные кривые tX / tY на открытие и закрытие под каждый стиль (iOS, HyperOS, One UI, Expressive)
    val tX: Float
    val tY: Float
    when (style) {
        LaunchAnimStyle.IOS -> {
            if (isClosing) {
                tX = pc.pow(0.96f)
                tY = pc.pow(1.03f)
            } else {
                val inv = 1f - pc
                tX = 1f - inv.pow(1.64f)
                tY = 1f - inv.pow(1.48f)
            }
        }
        LaunchAnimStyle.HYPEROS -> {
            // HyperOS: карточка летит компактным квадратом по дуге, затем стремительно раскрывается по высоте
            if (isClosing) {
                tX = pc.pow(0.82f)
                tY = pc.pow(1.42f)
            } else {
                val inv = 1f - pc
                tX = 1f - inv.pow(1.45f)
                tY = pc.pow(1.55f)
            }
        }
        LaunchAnimStyle.ONE_UI -> {
            // One UI: синхронное мягкое «пузырьковое» раскрытие без рывков
            if (isClosing) {
                tX = pc.pow(1.05f)
                tY = pc.pow(1.05f)
            } else {
                val inv = 1f - pc
                val ease = 1f - inv.pow(2.15f)
                tX = ease
                tY = ease
            }
        }
        LaunchAnimStyle.EXPRESSIVE -> {
            // Expressive: задержка старта для заметного подпрыгивания значка + выразительный морфинг
            val baseM = ((p - 0.08f) / (LAUNCH_AT - 0.08f)).coerceIn(0f, 1f).pow(1.30f)
            tX = baseM
            tY = baseM.pow(1.48f)
        }
    }

    val arcBell = sin((pc * PI).toFloat()).coerceIn(0f, 1f)
    val normIconX = ((cx - size.width * 0.5f) / (size.width * 0.5f).coerceAtLeast(1f)).coerceIn(-1f, 1f)
    val normIconY = ((cy - size.height * 0.5f) / (size.height * 0.5f).coerceAtLeast(1f)).coerceIn(-1f, 1f)
    val arcOffsetX = when (style) {
        LaunchAnimStyle.IOS -> normIconX * size.width * 0.016f * arcBell
        // HyperOS: хорошо читаемая дуга полёта к центру экрана
        LaunchAnimStyle.HYPEROS -> -normIconX * size.width * 0.085f * arcBell
        else -> 0f
    }
    val arcOffsetY = when (style) {
        LaunchAnimStyle.IOS -> normIconY * size.height * 0.012f * arcBell
        LaunchAnimStyle.HYPEROS -> -size.height * 0.045f * arcBell
        LaunchAnimStyle.ONE_UI -> -size.height * 0.025f * arcBell
        else -> 0f
    }

    val left = lerpF(cx - halfW, 0f, tX) + arcOffsetX
    val top = lerpF(cy - halfH, 0f, tY) + arcOffsetY
    val right = lerpF(cx + halfW, size.width, tX) + arcOffsetX
    val bottom = lerpF(cy + halfH, size.height, tY) + arcOffsetY
    val w = right - left
    val h = bottom - top
    if (!w.isFinite() || !h.isFinite() || !left.isFinite() || !top.isFinite() || w <= 0f || h <= 0f) return

    val m = (tX * 0.45f + tY * 0.55f).coerceIn(0f, 1f)
    val tSquare = min(tX, tY).coerceIn(0f, 1f)
    val customRatio = portal.cornerPreset.ratio
    val iosSuction = if (style == LaunchAnimStyle.IOS && !f.tile) {
        (sin((tSquare * PI).toFloat()).coerceIn(0f, 1f) * if (isClosing) 0.98f else 0.86f).coerceIn(0f, 1f)
    } else 0f
    val iconAtTop = cy < size.height * 0.45f
    val tiltDeg = when (style) {
        LaunchAnimStyle.IOS -> -normIconX * 2.1f * iosSuction * (if (iconAtTop) -1f else 1f)
        // HyperOS: заметный динамический наклон карточки на дуге
        LaunchAnimStyle.HYPEROS -> normIconX * 8.5f * arcBell
        else -> 0f
    }

    // Свободная форма значка (из набора) не получает подложку чужой фигуры: контейнер проявляется чуть позже.
    // У растянутой плитки контейнер — это её фон, он нужен с первого кадра.
    val clip = look?.clip != false
    val oneUiCloseFade = if (style == LaunchAnimStyle.ONE_UI && isClosing) smooth(0f, 0.18f, pc) else 1f
    val containerAlpha = (if (clip || f.tile) 1f else smooth(0f, 0.2f, m)) * alpha * oneUiCloseFade
    // Содержимое значка перетекает в «содержимое приложения»: цвет значка → поверхность, на которую ляжет окно
    val container = lerp(accent, f.endColor ?: surface, smooth(0.2f, 0.8f, m))
    if (containerAlpha > 0f) {
        t.path.rewind()
        val minSide = min(w, h)
        val base = minSide * ShapeMorphs.WINDOW_CORNER
        val useIosDroplet = style == LaunchAnimStyle.IOS && !f.tile && iosSuction > 0.025f && tSquare > 0.02f
        if (useIosDroplet) {
            val r = if (customRatio >= 0f) {
                val customR = minSide * customRatio
                lerpF(lerpF(base, customR, smooth(0f, 0.16f, tSquare)), cornerPx, smooth(0.84f, 1f, tSquare))
            } else {
                lerpF(base, cornerPx, smooth(0f, 1f, tSquare)) + minSide * 0.11f * iosSuction
            }
            buildIos26DropletPath(
                path = t.path,
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                anchorCx = cx,
                anchorCy = cy,
                screenW = size.width,
                screenH = size.height,
                suction = iosSuction,
                cornerR = r,
                customCornerRatio = customRatio,
            )
        } else if (customRatio >= 0f) {
            val customR = minSide * customRatio
            val startR = if (f.tile) f.tileCornerPx else base
            val inMid = lerpF(startR, customR, smooth(0f, 0.18f, tSquare))
            val r = lerpF(inMid, cornerPx, smooth(0.82f, 1f, tSquare)).coerceIn(0f, minSide * 0.5f)
            t.path.addRoundRect(left, top, right, bottom, r, r, AndroidPath.Direction.CW)
        } else if (f.tile) {
            val rx = if (tSquare < MORPH_END) {
                lerpF(f.tileCornerPx, base, smooth(0f, 1f, tSquare / MORPH_END))
            } else {
                lerpF(base, cornerPx, smooth(0f, 1f, (tSquare - MORPH_END) / (1f - MORPH_END)))
            }
            t.path.addRoundRect(left, top, right, bottom, rx, rx, AndroidPath.Direction.CW)
        } else if (style == LaunchAnimStyle.ONE_UI) {
            // One UI: ярко выраженная кругло-овальная капсула, которая держится до 65% пути
            val midOval = minSide * 0.49f
            val r = if (tSquare < 0.22f) {
                lerpF(base, midOval, smooth(0f, 0.22f, tSquare))
            } else if (tSquare < 0.65f) {
                midOval
            } else {
                val tail = ((tSquare - 0.65f) / 0.35f).coerceIn(0f, 1f).pow(1.6f)
                lerpF(midOval, cornerPx, tail)
            }.coerceIn(0f, minSide * 0.5f)
            t.path.addRoundRect(left, top, right, bottom, r, r, AndroidPath.Direction.CW)
        } else if (tSquare < (if (style == LaunchAnimStyle.EXPRESSIVE) 0.34f else MORPH_END)) {
            val morphLim = if (style == LaunchAnimStyle.EXPRESSIVE) 0.34f else MORPH_END
            f.morph.toPath(smooth(0f, 1f, tSquare / morphLim), t.path)
            t.matrix.reset()
            t.matrix.setScale(w, h)
            t.matrix.postTranslate(left, top)
            t.path.transform(t.matrix)
        } else {
            val morphLim = if (style == LaunchAnimStyle.EXPRESSIVE) 0.34f else MORPH_END
            val k = smooth(0f, 1f, (tSquare - morphLim) / (1f - morphLim))
            val rx = lerpF(w * ShapeMorphs.WINDOW_CORNER, cornerPx, k).coerceIn(0f, minSide * 0.5f)
            val ry = lerpF(h * ShapeMorphs.WINDOW_CORNER, cornerPx, k).coerceIn(0f, minSide * 0.5f)
            t.path.addRoundRect(left, top, right, bottom, rx, ry, AndroidPath.Direction.CW)
        }
        withTransform({
            if (abs(tiltDeg) > 0.05f) {
                rotate(degrees = tiltDeg, pivot = Offset((left + right) * 0.5f, (top + bottom) * 0.5f))
            }
        }) {
            drawPath(t.composePath, container, alpha = containerAlpha)

        }
    }

    // 3. Значок внутри растёт вместе с окном и держится, пока не появится окно приложения, — как заставка
    // запуска Android: раньше он гас на середине пути, и карточка была пустым серым прямоугольником.
    // Одна формула для открытия и закрытия: при сворачивании значок проявляется раньше, чем карточка сядет
    val iconAlpha = (1f - smooth(0.5f, 0.97f, m)) * alpha
    val image = look?.image ?: return
    if (iconAlpha <= 0f) return
    // У растянутой плитки рисунок на ней лежит без собственной плашки: карточка возвращается
    // к широкой плите с квадратным значком по центру, а не сжимается в значок 1×1
    val restIcon = (if (f.iconPx > 0f) f.iconPx else anchor.width) * grow
    val iconSize = min(min(w, h), lerpF(restIcon, iconTargetPx, smooth(0f, 1f, m)))
    if (!iconSize.isFinite() || iconSize < 1f) return
    val topLeft = Offset((left + right) / 2f - iconSize / 2f, (top + bottom) / 2f - iconSize / 2f)
    val insetPx = iconSize * look.inset
    val dstSide = (iconSize - 2f * insetPx).toInt().coerceAtLeast(1)
    val draw: () -> Unit = {
        if (clip && !f.tile) drawRect(look.background, topLeft, Size(iconSize, iconSize), alpha = iconAlpha)
        drawImage(
            image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            // Значок в стеклянной подложке: рисунок меньше плашки, как на столе
            dstOffset = IntOffset((topLeft.x + insetPx).toInt(), (topLeft.y + insetPx).toInt()),
            dstSize = IntSize(dstSide, dstSide),
            alpha = iconAlpha,
            colorFilter = look.filter,
            filterQuality = FilterQuality.Medium,
        )
    }
    if (clip) {
        t.iconPath.rewind()
        t.tmp.rewind()
        f.iconPolygon.toPath(t.tmp)
        t.matrix.reset()
        t.matrix.setScale(iconSize, iconSize)
        t.matrix.postTranslate(topLeft.x, topLeft.y)
        t.tmp.transform(t.matrix, t.iconPath)
        clipPath(t.composeIconPath) { draw() }
    } else {
        draw()
    }
}
