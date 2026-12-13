@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.expressivelauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.expressivelauncher.data.HomeOpenAnim
import kotlin.math.hypot
import kotlin.math.pow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Промежуточная фигура между двумя формами Material; [progress] от 0 до 1. */
class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress.coerceIn(0f, 1f)).asComposePath()
        path.transform(Matrix().apply { scale(size.width, size.height) })
        return Outline.Generic(path)
    }
}

/**
 * Анимация появления значков и виджетов при разблокировке / возвращении на рабочий стол.
 * Один общий таймер на все элементы вместо анимации в каждой ячейке: значение читается только
 * в graphicsLayer, поэтому не вызывает рекомпозиций.
 */
@Stable
class WakeWave {
    /** 0..1 — ход всей анимации; 1 — анимация закончилась. */
    var time by mutableFloatStateOf(1f)
    var style by mutableStateOf(HomeOpenAnim.PIXEL)

    fun arm(animStyle: HomeOpenAnim = style) {
        style = animStyle
        time = 0f
    }

    fun durationMs(): Int = when (style) {
        HomeOpenAnim.OFF -> 1
        HomeOpenAnim.PIXEL -> 680
        HomeOpenAnim.WAVE -> TOTAL_MS
        HomeOpenAnim.ZOOM_IN -> 460
        HomeOpenAnim.CASCADE -> 580
        HomeOpenAnim.FADE -> 340
    }

    /** Прогресс элемента с порядковым номером [order]; ближе к концу немного перелетает за единицу (для WAVE). */
    fun value(order: Int): Float {
        if (time >= 1f || style == HomeOpenAnim.OFF) return 1f
        val start = order.coerceAtMost(MAX_ORDER) * WAVE_STEP_MS
        val p = ((time * TOTAL_MS - start) / ITEM_MS).coerceIn(0f, 1f)
        val q = p - 1f
        return 1f + 2.4f * q * q * q + 1.4f * q * q
    }

    /**
     * Вычисляет параметры кадра для элемента с нормализованной позицией относительно центра ([nx], [ny] в -1..1),
     * порядковым номером [order] и строкой [row].
     */
    internal fun applyTo(
        scope: androidx.compose.ui.graphics.GraphicsLayerScope,
        order: Int,
        row: Int,
        nx: Float,
        ny: Float,
        baseScale: Float,
        concealed: Boolean,
    ) {
        if (concealed) {
            scope.alpha = 0f
            return
        }
        val t = time
        if (t >= 1f || style == HomeOpenAnim.OFF) {
            scope.scaleX = baseScale
            scope.scaleY = baseScale
            scope.translationX = 0f
            scope.translationY = 0f
            scope.alpha = 1f
            return
        }
        val dp = scope.density
        when (style) {
            HomeOpenAnim.PIXEL -> {
                // Как на Google Pixel: вслед за световой волной от сканера отпечатка снизу-вверх
                // элементы мягко «всплывают» и чуть увеличиваются в свои места с EmphasizedDecelerate
                val distFromFp = hypot(nx * 0.55f, (0.85f - ny).coerceAtLeast(0f)).coerceIn(0f, 2.0f)
                val delayFrac = (0.12f + distFromFp * 0.11f).coerceAtMost(0.36f)
                val p = ((t - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
                val ease = 1f - (1f - p).pow(3.5f)
                val rem = 1f - ease
                val s = baseScale * (0.86f + 0.14f * ease)
                scope.scaleX = s
                scope.scaleY = s
                scope.translationX = nx * 8f * dp * rem
                scope.translationY = 48f * dp * rem
                scope.alpha = (p / 0.42f).coerceIn(0f, 1f)
            }
            HomeOpenAnim.WAVE -> {
                val enter = value(order)
                val s = baseScale * (0.84f + 0.16f * enter)
                scope.scaleX = s
                scope.scaleY = s
                scope.translationX = 0f
                scope.translationY = (1f - enter) * 26f * dp
                scope.alpha = 1f
            }
            HomeOpenAnim.ZOOM_IN -> {
                val dist = hypot(nx, ny).coerceIn(0f, 1.5f)
                val delayFrac = ((1.4f - dist).coerceAtLeast(0f) * 0.06f).coerceAtMost(0.10f)
                val p = ((t - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
                val ease = 1f - (1f - p).pow(3.2f)
                val rem = 1f - ease
                val s = baseScale * (0.80f + 0.20f * ease)
                scope.scaleX = s
                scope.scaleY = s
                scope.translationX = -nx * 16f * dp * rem
                scope.translationY = -ny * 18f * dp * rem
                scope.alpha = (p / 0.48f).coerceIn(0f, 1f)
            }
            HomeOpenAnim.CASCADE -> {
                val delayFrac = (row.coerceIn(0, 8) * 0.055f).coerceAtMost(0.38f)
                val p = ((t - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
                val q = p - 1f
                val overshoot = 1f + 1.9f * q * q * q + 0.9f * q * q
                val s = baseScale * (0.90f + 0.10f * overshoot)
                scope.scaleX = s
                scope.scaleY = s
                scope.translationX = 0f
                scope.translationY = (1f - overshoot) * 52f * dp
                scope.alpha = (p / 0.35f).coerceIn(0f, 1f)
            }
            HomeOpenAnim.FADE -> {
                val ease = 1f - (1f - t).pow(2.6f)
                val rem = 1f - ease
                val s = baseScale * (0.96f + 0.04f * ease)
                scope.scaleX = s
                scope.scaleY = s
                scope.translationX = 0f
                scope.translationY = 12f * dp * rem
                scope.alpha = ease
            }
            HomeOpenAnim.OFF -> {
                scope.scaleX = baseScale
                scope.scaleY = baseScale
                scope.translationX = 0f
                scope.translationY = 0f
                scope.alpha = 1f
            }
        }
    }

    companion object {
        const val TOTAL_MS = MAX_ORDER * WAVE_STEP_MS + ITEM_MS
    }
}

/**
 * Движение значка на рабочем столе: вдавливание при нажатии, анимация открытия главного экрана
 * и «приземление» после перетаскивания. Значения читаются в graphicsLayer, поэтому не вызывают рекомпозиций.
 * [hidden] — лямбда, а не готовое значение: начало перетаскивания не должно перекомпоновывать все ячейки.
 */
@Composable
fun Modifier.homeItemMotion(
    pressed: Boolean,
    hidden: () -> Boolean,
    wave: WakeWave,
    order: Int,
    iconAlpha: () -> Float = { 1f },
    row: Int = order / 2,
    nx: Float = 0f,
    ny: Float = 0f,
): Modifier {
    val press by animateFloatAsState(if (pressed) 0.86f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val land = remember { Animatable(1f) }
    // Приземление ловим подпиской на скрытость: чтение состояния в эффекте не тянет за собой композицию
    LaunchedEffect(Unit) {
        var wasHidden = hidden()
        snapshotFlow { hidden() }.collectLatest { h ->
            if (h) {
                // Значок ушёл под палец: масштаб возвращаем сразу, иначе отменённая на полпути
                // анимация приземления оставила бы соседа раздутым
                if (land.value != 1f) land.snapTo(1f)
                wasHidden = true
                return@collectLatest
            }
            if (wasHidden) {
                land.snapTo(1.18f)
                land.animateTo(1f, spatial)
            }
            wasHidden = false
        }
    }
    return graphicsLayer {
        wave.applyTo(
            scope = this,
            order = order,
            row = row,
            nx = nx,
            ny = ny,
            baseScale = press * land.value,
            concealed = hidden(),
        )
        alpha *= iconAlpha()
    }
}

/** Движение панели дока при разблокировке / открытии рабочего стола. */
fun Modifier.homeDeckMotion(wave: WakeWave): Modifier = graphicsLayer {
    val t = wave.time
    val style = wave.style
    if (t >= 1f || style == HomeOpenAnim.OFF) {
        scaleX = 1f; scaleY = 1f; translationY = 0f; alpha = 1f
        return@graphicsLayer
    }
    val ease = 1f - (1f - t).pow(3.4f)
    val rem = 1f - ease
    when (style) {
        HomeOpenAnim.PIXEL -> {
            val p = ((t - 0.10f) / 0.90f).coerceIn(0f, 1f)
            val deckEase = 1f - (1f - p).pow(3.4f)
            val deckRem = 1f - deckEase
            val s = 0.92f + 0.08f * deckEase
            scaleX = s; scaleY = s
            translationY = 38f * density * deckRem
            alpha = (p / 0.40f).coerceIn(0f, 1f)
        }
        HomeOpenAnim.CASCADE, HomeOpenAnim.WAVE -> {
            val s = 0.94f + 0.06f * ease
            scaleX = s; scaleY = s
            translationY = 36f * density * rem
            alpha = (t / 0.5f).coerceIn(0f, 1f)
        }
        HomeOpenAnim.ZOOM_IN -> {
            val s = 0.88f + 0.12f * ease
            scaleX = s; scaleY = s
            translationY = 22f * density * rem
            alpha = (t / 0.5f).coerceIn(0f, 1f)
        }
        HomeOpenAnim.FADE -> {
            scaleX = 1f; scaleY = 1f
            translationY = 10f * density * rem
            alpha = ease
        }
        HomeOpenAnim.OFF -> Unit
    }
}

/**
 * Положение ячейки внутри контейнера. Значение меняется анимацией и читается на этапе размещения, без рекомпозиции:
 * так соседи расступаются перед перетаскиваемым значком. [landingFrom] — точка, из которой элемент долетает до места после отпускания.
 */
@Composable
fun Modifier.animatedCell(target: Offset, landingFrom: (() -> Offset)?, landingKey: Any?): Modifier {
    val pos = remember { Animatable(target, Offset.VectorConverter) }
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Offset>()
    val handled = remember { arrayOfNulls<Any>(1) }
    LaunchedEffect(target, landingKey) {
        if (landingKey != null && handled[0] !== landingKey && landingFrom != null) {
            handled[0] = landingKey
            pos.snapTo(landingFrom())
        }
        if (pos.value != target) pos.animateTo(target, spec)
    }
    return offset { IntOffset(pos.value.x.roundToInt(), pos.value.y.roundToInt()) }
}

/** Появление с задержкой по порядку. Только для обычных колонок: в ленивых списках повторялось бы при прокрутке. */
@Composable
fun Modifier.staggerIn(order: Int, stepMs: Long = 45L): Modifier {
    val progress = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        delay(order.coerceAtMost(MAX_ORDER) * stepMs)
        progress.animateTo(1f, spec)
    }
    return graphicsLayer {
        val v = progress.value
        val scale = 0.92f + 0.08f * v
        scaleX = scale
        scaleY = scale
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * 24.dp.toPx()
    }
}

private const val MAX_ORDER = 12
private const val WAVE_STEP_MS = 22
private const val ITEM_MS = 420

private const val PIXEL_UNLOCK_AGSL = """
uniform float2 resolution;
uniform float2 origin;
uniform float progress;
uniform float4 tint;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float softNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

half4 main(float2 fragCoord) {
    float t = clamp(progress, 0.0, 1.0);
    if (t <= 0.001 || t >= 0.999) return half4(0.0);

    float maxR = length(resolution) * 1.18;
    float ease = 1.0 - pow(1.0 - t, 2.75);
    float radius = ease * maxR;
    float dist = length(fragCoord - origin);

    float ringWidth = max(resolution.x * 0.24, 180.0);
    float edgeDelta = (dist - radius) / ringWidth;
    float ring = exp(-edgeDelta * edgeDelta * 2.2);

    float innerFill = smoothstep(radius + ringWidth * 0.45, radius - ringWidth * 0.85, dist);
    float fadeOut = 1.0 - smoothstep(0.18, 0.88, t);
    float fadeIn = smoothstep(0.0, 0.08, t);
    float env = fadeIn * fadeOut;

    float2 spGrid = fragCoord / max(resolution.x * 0.0095, 6.0);
    float2 drift = float2(0.0, t * 4.5);
    float n1 = hash21(floor(spGrid + drift));
    float n2 = softNoise(spGrid * 0.35 - float2(0.0, t * 3.0));
    float sparkleMask = smoothstep(0.935, 0.995, n1) * (0.45 + 0.55 * n2);
    float sparkleZone = max(ring * 1.15, innerFill * 0.42);
    float sparkles = sparkleMask * sparkleZone * (1.0 - smoothstep(0.32, 0.92, t)) * fadeIn;

    float glowAlpha = (ring * 0.30 + innerFill * 0.16) * env;
    float totalAlpha = clamp(glowAlpha + sparkles * 0.72, 0.0, 0.78);
    float3 col = mix(tint.rgb, float3(1.0), clamp(ring * 0.55 + sparkles * 0.85, 0.0, 1.0));
    return half4(col * totalAlpha, totalAlpha);
}
"""

/**
 * Световая волна разблокировки Google Pixel (AuthRipple + мягкое мерцание искорок),
 * расходящаяся от области сканера отпечатка снизу по всему рабочему столу.
 */
@Composable
fun PixelUnlockOverlay(wave: WakeWave, modifier: Modifier = Modifier) {
    val t = wave.time
    if (wave.style != HomeOpenAnim.PIXEL || t >= 1f || t <= 0f) return
    val tint = androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.Color.White,
        MaterialTheme.colorScheme.primary,
        0.30f,
    )
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        val shader = remember { runCatching { android.graphics.RuntimeShader(PIXEL_UNLOCK_AGSL) }.getOrNull() }
        val paint = remember { android.graphics.Paint() }
        if (shader != null) {
            androidx.compose.foundation.Canvas(modifier) {
                val p = wave.time
                if (p <= 0f || p >= 1f) return@Canvas
                shader.setFloatUniform("resolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                shader.setFloatUniform("origin", size.width * 0.5f, size.height * 0.78f)
                shader.setFloatUniform("progress", p)
                shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, 1f)
                paint.shader = shader
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
                }
            }
            return
        }
    }
    // Запасной вариант для Android < 13: мягкая радиальная световая волна без AGSL
    androidx.compose.foundation.Canvas(modifier) {
        val p = wave.time
        if (p <= 0f || p >= 1f) return@Canvas
        val origin = Offset(size.width * 0.5f, size.height * 0.78f)
        val maxR = hypot(size.width, size.height) * 1.15f
        val ease = 1f - (1f - p).pow(2.75f)
        val radius = (ease * maxR).coerceAtLeast(1f)
        val env = ((p / 0.08f).coerceIn(0f, 1f)) * (1f - ((p - 0.18f) / 0.70f).coerceIn(0f, 1f))
        if (env <= 0.005f) return@Canvas
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                0.0f to tint.copy(alpha = 0.16f * env),
                0.70f to tint.copy(alpha = 0.22f * env),
                0.90f to androidx.compose.ui.graphics.Color.White.copy(alpha = 0.34f * env),
                1.0f to androidx.compose.ui.graphics.Color.Transparent,
                center = origin,
                radius = radius,
            ),
            radius = radius,
            center = origin,
        )
    }
}
