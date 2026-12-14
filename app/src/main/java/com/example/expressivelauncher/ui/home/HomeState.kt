package com.example.expressivelauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.GestureAction
import com.example.expressivelauncher.data.HomeItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Прогресс шторки приложений: 0 — закрыта, 1 — открыта. Чтение в graphicsLayer не вызывает рекомпозиций. */
@Stable
class DrawerState(private val scope: CoroutineScope) {
    private val anim = Animatable(0f).apply { updateBounds(0f, 1f) }
    var progress by mutableFloatStateOf(0f)
        private set
    var targetProgress by mutableFloatStateOf(0f)
        private set
    var isDragging by mutableStateOf(false)
        private set
    var isAnimating by mutableStateOf(false)
        private set
    private var job: Job? = null

    val isOpen: Boolean get() = progress > 0.5f
    val isTargetOpen: Boolean get() = targetProgress > 0.5f

    fun dragBy(delta: Float) {
        if (!delta.isFinite()) return
        job?.cancel()
        job = null
        isAnimating = false
        isDragging = true
        val next = (progress + delta).coerceIn(0f, 1f)
        progress = next
        targetProgress = next
    }

    /**
     * [velocity] в долях шторки в секунду; положительная — вверх (открытие).
     * Если жест медленный, шторка открывается при прогрессе не меньше [openThreshold].
     */
    fun settle(velocity: Float, spec: AnimationSpec<Float>, openThreshold: Float = 0.5f) {
        val v = if (velocity.isFinite()) velocity.coerceIn(-4.5f, 4.5f) else 0f
        isDragging = false
        val open = when {
            abs(v) > 1.5f -> v > 0f
            else -> progress >= openThreshold
        }
        animateTo(if (open) 1f else 0f, spec, v)
    }

    /** Доводит шторку до края, если жест прервался из-за запуска приложения или смены фокуса. */
    fun settleIfInterrupted(spec: AnimationSpec<Float>) {
        if (isDragging || (!isAnimating && progress > 0.001f && progress < 0.999f)) {
            settle(0f, spec, openThreshold = 0.5f)
        }
    }

    fun snapClosed() {
        job?.cancel()
        job = null
        isDragging = false
        isAnimating = false
        progress = 0f
        targetProgress = 0f
        scope.launch { runCatching { anim.snapTo(0f) } }
    }

    fun animateTo(target: Float, spec: AnimationSpec<Float>, velocity: Float = 0f) {
        val clampedTarget = if (target.isFinite()) target.coerceIn(0f, 1f) else 0f
        val safeVelocity = if (velocity.isFinite()) velocity.coerceIn(-4.5f, 4.5f) else 0f
        val start = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        isDragging = false
        targetProgress = clampedTarget
        job?.cancel()
        if (abs(start - clampedTarget) < 0.0005f && abs(safeVelocity) < 0.05f) {
            progress = clampedTarget
            isAnimating = false
            job = null
            return
        }
        isAnimating = true
        job = scope.launch {
            try {
                anim.snapTo(start)
                anim.animateTo(clampedTarget, spec, initialVelocity = safeVelocity) {
                    progress = value.coerceIn(0f, 1f)
                }
                progress = clampedTarget
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                progress = clampedTarget
            } finally {
                isAnimating = false
            }
        }
    }
}

/** Что сейчас перетаскивается. Позиция пальца хранится отдельно, чтобы двигать призрак без рекомпозиции. */
@Stable
class DragState {
    var item by mutableStateOf<HomeItem?>(null)
    /** Остальные элементы группы, если значков несколько: основной [item] летит под пальцем, они — вместе с ним. */
    var extra by mutableStateOf<List<HomeItem>>(emptyList())
    var pointer by mutableStateOf(Offset.Zero)
    /** Где соседи стоят сейчас, пока палец держит значок над занятой клеткой: id → (x, y). */
    var preview by mutableStateOf<Map<String, Pair<Int, Int>>>(emptyMap())
    /** Отпущенный элемент: долетает до клетки из точки, где его отпустили. */
    var landing by mutableStateOf<Landing?>(null)
    val active: Boolean get() = item != null
    val multi: Boolean get() = extra.isNotEmpty()
    val all: List<HomeItem> get() = listOfNotNull(item) + extra
    val ids: Set<String> get() = all.mapTo(HashSet()) { it.id }

    fun contains(id: String): Boolean = item?.id == id || extra.any { it.id == id }

    /** Сосед, который уже отъехал, папку создать не может: под пальцем теперь пустая клетка. */
    fun effective(t: DropTarget.Cell, items: List<HomeItem>): DropTarget.Cell {
        if (!t.merge) return t
        val occupant = com.example.expressivelauncher.data.GridLogic.itemAt(items, t.page, t.x, t.y, item?.id)
        return if (occupant == null || occupant.id in preview) t.copy(merge = false) else t
    }
}

/** Значок, который сейчас вдавлен пальцем. Клетки читают его через derivedStateOf, поэтому нажатие не перекомпоновывает страницы. */
@Stable
class PressedState {
    var id by mutableStateOf<String?>(null)
}

/** Выбранные значки для переноса сразу нескольких приложений. */
@Stable
class SelectionState {
    var ids by mutableStateOf<Set<String>>(emptySet())
        private set
    val active: Boolean get() = ids.isNotEmpty()

    fun toggle(id: String) {
        ids = if (id in ids) ids - id else ids + id
    }

    fun add(id: String) {
        ids = ids + id
    }

    fun retain(alive: Set<String>) {
        if (ids.any { it !in alive }) ids = ids.filterTo(HashSet()) { it in alive }
    }

    fun contains(id: String): Boolean = id in ids

    fun clear() {
        ids = emptySet()
    }
}

class Landing(val id: String, val point: Offset)

/** Контекстное меню у элемента на рабочем столе. */
data class MenuTarget(val item: HomeItem, val anchor: Rect)

/** Меню приложения из шторки. */
data class DrawerMenuTarget(val app: AppInfo, val anchor: Rect)

/** Платформенные действия, которые UI не может выполнить сам. */
interface HomeActions {
    /** Растёт при каждом нажатии «Домой»: сигнал вернуться на главную страницу. */
    val homePressSignal: Int
    /** Растёт при вызове системного жеста ассистента (ACTION_ASSIST: кнопка питания / свайп из угла). */
    val assistSignal: Int
    /** «Домой» нажали, уже находясь на столе, а не вернувшись из приложения. */
    val homeFromForeground: Boolean
    /** Растёт при каждом возвращении на рабочий стол: запускает волну значков. */
    val wakeSignal: Int
    /** Растёт, когда лаунчер снова на переднем плане после паузы: приложение закрыли. */
    val resumeSignal: Int
    /**
     * Вызывается в onResume до первого кадра после возвращения. Стол регистрирует здесь сворачивание окна:
     * иначе между появлением лаунчера и стартом пружины проходит кадр, на котором стол уже уехал, а карточки нет.
     */
    var resumeHook: (() -> Unit)?
    /** Вызывается синхронно в onStop: иначе LaunchedEffect(hiddenSignal) успевал сработать уже ПОСЛЕ onResume и вешал portal.hidden = true. */
    var hiddenHook: (() -> Unit)?
    /** Вызывается синхронно в onNewIntent(HOME): иначе запоздалый LaunchedEffect(homePress) мог закрыть только что открытую шторку или новый запуск. */
    var homePressHook: ((fromForeground: Boolean) -> Unit)?
    /** Растёт после закрытия системного диалога выбора лаунчера: экраны перечитывают, стали ли мы основными. */
    val defaultHomeSignal: Int
    val isPaused: Boolean
    /** Сколько раз лаунчер уходил в паузу: по нему видно, показалось ли запущенное приложение. */
    val pauseCount: Int
    /** Растёт, когда лаунчер скрылся целиком (onStop): карточка запуска не должна остаться в снимке экрана. */
    val hiddenSignal: Int
    /** Система разрешает размывать то, что под окном (обои). В режиме энергосбережения Android это отключает. */
    val crossWindowBlur: Boolean
    fun setLanguage(language: com.example.expressivelauncher.data.AppLanguage)
    fun setWallpaperScroll(position: Float, pages: Int)
    /** Под строкой состояния сейчас не обои, а поверхность приложения. */
    fun setOverSurface(over: Boolean)
    fun pickIconTheme()
    fun pickAppIcon(app: AppInfo)
    fun openSettings()
    fun addWidget(info: android.appwidget.AppWidgetProviderInfo, spanX: Int, spanY: Int, page: Int)
    fun reconfigureWidget(widgetId: Int)
    fun pickWallpaper()
    fun expandNotifications()
    fun openRecents()
    fun lockScreen()
    fun openClock()
    fun openUrl(url: String)
    fun setBlur(radiusDp: Int)
    fun requestBadgeAccess()
    fun openDefaultLauncherSettings()
    fun openAccessibilitySettings()
    fun previewLockScreen()
    fun exportLayout()
    fun importLayout()
    fun pickFont()
    fun perform(action: GestureAction, openDrawer: () -> Unit, openSearch: () -> Unit, openAssistant: () -> Unit = {}) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.NOTIFICATIONS -> expandNotifications()
            GestureAction.RECENTS -> openRecents()
            GestureAction.DRAWER -> openDrawer()
            GestureAction.LOCK -> lockScreen()
            GestureAction.SETTINGS -> openSettings()
            GestureAction.SEARCH -> openSearch()
            GestureAction.ASSISTANT -> openAssistant()
        }
    }
}
