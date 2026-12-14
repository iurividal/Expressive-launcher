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
import com.example.expressivelauncher.data.UnlockRippleOrigin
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
    var rippleOrigin by mutableStateOf(UnlockRippleOrigin.BOTTOM)
    var rippleSpeed by mutableFloatStateOf(1.25f)
    var rippleIntensity by mutableFloatStateOf(0.70f)

    fun arm(
        animStyle: HomeOpenAnim = style,
        origin: UnlockRippleOrigin = rippleOrigin,
        speed: Float = rippleSpeed,
        intensity: Float = rippleIntensity,
    ) {
        style = animStyle
        rippleOrigin = origin
        rippleSpeed = speed.coerceIn(0.5f, 2.0f)
        rippleIntensity = intensity.coerceIn(0.2f, 1.5f)
        time = 0f
    }

    fun durationMs(): Int = when (style) {
        HomeOpenAnim.OFF -> 1
        HomeOpenAnim.PIXEL -> (1000f / rippleSpeed.coerceIn(0.5f, 2.0f)).toInt().coerceIn(420, 2200)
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
                // Значки всплывают синхронно с проходом световой искристой волны, завершая посадку
                // чуть раньше её затухания на краю экрана, чтобы рабочий стол сразу был отзывчивым
                val dist = when (rippleOrigin) {
                    UnlockRippleOrigin.BOTTOM -> hypot(nx * 0.38f, (1.05f - ny).coerceAtLeast(0f)).coerceIn(0f, 2.2f)
                    UnlockRippleOrigin.FINGERPRINT -> hypot(nx * 0.55f, (0.72f - ny)).coerceIn(0f, 2.0f)
                    UnlockRippleOrigin.CENTER -> hypot(nx * 0.72f, ny * 0.85f).coerceIn(0f, 1.8f)
                }
                val delayFrac = (0.04f + dist * 0.065f).coerceAtMost(0.22f)
                val p = ((t - delayFrac) / (0.56f - delayFrac)).coerceIn(0f, 1f)
                val ease = 1f - (1f - p).pow(3.5f)
                val rem = 1f - ease
                val s = baseScale * (0.87f + 0.13f * ease)
                scope.scaleX = s
                scope.scaleY = s
                scope.translationX = when (rippleOrigin) {
                    UnlockRippleOrigin.CENTER -> nx * 12f * dp * rem
                    else -> nx * 7f * dp * rem
                }
                scope.translationY = when (rippleOrigin) {
                    UnlockRippleOrigin.CENTER -> ny * 18f * dp * rem
                    else -> 42f * dp * rem
                }
                scope.alpha = (p / 0.38f).coerceIn(0f, 1f)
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
            val p = ((t - 0.04f) / 0.50f).coerceIn(0f, 1f)
            val deckEase = 1f - (1f - p).pow(3.4f)
            val deckRem = 1f - deckEase
            val s = 0.92f + 0.08f * deckEase
            scaleX = s; scaleY = s
            translationY = 36f * density * deckRem
            alpha = (p / 0.36f).coerceIn(0f, 1f)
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
uniform float dp;
uniform float mode;
uniform float intensity;

float hash21(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float2 hash22(float2 p) {
    float3 p3 = fract(float3(p.xyx) * float3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float valueNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float starLayer(float2 coord, float cellPx, float minRad, float maxRad, float densityCut, float t, float twinkleSpeed, float seed) {
    float2 g = coord / max(cellPx, 2.0);
    float2 id = floor(g);
    float2 f = fract(g);
    float2 h = hash22(id + seed);
    float rnd = hash21(id * 1.37 + seed * 3.1);
    float exists = step(densityCut, rnd);
    float2 center = 0.18 + 0.64 * h;
    float d = length(f - center);
    float rad = mix(minRad, maxRad, hash21(id + seed * 7.3));
    float core = smoothstep(rad, rad * 0.10, d);
    float phase = rnd * 47.0 + h.x * 19.0;
    float s = 0.5 + 0.5 * sin(t * twinkleSpeed + phase);
    float tw = 0.30 + 0.70 * (s * s);
    return core * exists * tw;
}

half4 main(float2 fragCoord) {
    float t = clamp(progress, 0.0, 1.0);
    if (t <= 0.0005 || t >= 0.9995) return half4(0.0);

    float w = max(resolution.x, 1.0);
    float h = max(resolution.y, 1.0);
    float unitDp = max(dp, 1.0);

    float2 dVec = fragCoord - origin;
    // Для волны снизу-вверх делаем широкий мягкий купол, как в Pixel Ripple Animation
    float2 shaped = (mode < 0.5) ? float2(dVec.x * 0.74, dVec.y) : dVec;

    // Расстояние до самой дальней точки экрана с учётом формы волны
    float farX = max(origin.x, w - origin.x) * ((mode < 0.5) ? 0.74 : 1.0);
    float farY = max(origin.y, h - origin.y);
    float maxR = length(float2(farX, farY)) * 1.28;

    // Органическая турбулентность фронта волны (мягкие живые переливы)
    float2 uvNorm = fragCoord / w;
    float nLow = valueNoise(uvNorm * 2.6 - float2(0.0, t * 1.2));
    float nMid = valueNoise(uvNorm * 6.0 - float2(t * 0.35, t * 2.2));
    float warp = (nLow - 0.5) * w * 0.11 + (nMid - 0.5) * w * 0.04;

    float invT = 1.0 - t;
    // Плавный размеренный ход волны, как в Pixel Ripple (в середине экрана на ~40% времени, без рывка вверх)
    float ease = 1.0 - invT * sqrt(max(invT, 0.0001));
    float radius = ease * maxR;
    float dist = length(shaped) + warp;

    // ВАЖНО: в AGSL/SkSL нельзя вызывать pow(x, 2.0) для x <= 0 (даёт NaN на Mali/Adreno)!
    // Используем только безопасное умножение x * x.
    float bandWidth = mix(w * 0.22, w * 0.40, ease);
    float delta = dist - radius;
    float fNorm = max(delta, 0.0) / max(bandWidth * 0.50, 1.0);
    float tNorm = min(delta, 0.0) / max(bandWidth * 1.12, 1.0);
    float frontFalloff = exp(-(fNorm * fNorm) * 2.1);
    float trailFalloff = exp(-(tNorm * tNorm) * 1.65);
    float waveBand = (delta >= 0.0) ? frontFalloff : trailFalloff;

    // Мягкий стартовый импульс в точке источника в первые 30% волны
    float bloomProg = smoothstep(0.0, 0.30, t);
    float bloomT = 1.0 - bloomProg;
    float bloomR = mix(w * 0.18, w * 0.48, bloomProg);
    float bNorm = length(dVec) / max(bloomR, 1.0);
    float originBloom = exp(-(bNorm * bNorm) * 1.75) * bloomT * smoothstep(0.0, 0.05, t);

    float fadeIn = smoothstep(0.0, 0.06, t);
    float fadeOut = 1.0 - smoothstep(0.72, 1.0, t);
    float env = fadeIn * fadeOut;

    // Три слоя нежных круглых звёздных искорок (никаких квадратных пикселей!)
    float2 driftDir = (length(dVec) > 1.0) ? normalize(dVec) : float2(0.0, -1.0);
    float2 drift1 = fragCoord - driftDir * (t * 16.0 * unitDp);
    float2 drift2 = fragCoord - driftDir * (t * 28.0 * unitDp);

    // Мелкая звёздная пыль (~1.1–1.8 dp)
    float sMicro = starLayer(fragCoord, 3.8 * unitDp, 0.16, 0.28, 0.58, t, 14.0, 11.3);
    // Основные выразительные искорки (~1.5–2.5 dp)
    float sFine = starLayer(drift1, 6.8 * unitDp, 0.13, 0.24, 0.44, t, 18.0, 41.7);
    // Яркие звёздные блики (~2–3 dp)
    float sBright = starLayer(drift2, 12.5 * unitDp, 0.10, 0.19, 0.56, t, 23.0, 89.1);

    float power = clamp(intensity, 0.15, 1.6);
    float cloud = 0.50 + 0.50 * nMid;
    float sparkleMask = clamp(waveBand * 1.20 + originBloom * 0.65, 0.0, 1.0);
    float sparkles = (sMicro * 0.48 + sFine * 0.85 + sBright * 1.20) * cloud * sparkleMask * env * power;

    // Бархатное свечение волны + мягкий гребень, управляемые интенсивностью
    float mist = (waveBand * (0.30 + 0.06 * nLow) + originBloom * 0.44) * env * power;
    float crest = (waveBand * waveBand * waveBand) * 0.12 * env * power;

    float totalAlpha = clamp(mist + crest + sparkles * 0.82, 0.0, 0.90);
    float3 sparkleCol = mix(tint.rgb, float3(1.0), 0.84);
    float3 glowCol = mix(tint.rgb, float3(1.0), clamp(crest * 2.2 + originBloom * 0.42, 0.0, 0.62));
    float spWeight = clamp(sparkles * 1.30 / max(totalAlpha, 0.001), 0.0, 1.0);
    float3 col = mix(glowCol, sparkleCol, spWeight);
    return half4(col * totalAlpha, totalAlpha);
}
"""

private fun rippleOriginOffset(origin: UnlockRippleOrigin, width: Float, height: Float): Offset = when (origin) {
    UnlockRippleOrigin.BOTTOM -> Offset(width * 0.5f, height * 1.02f)
    UnlockRippleOrigin.FINGERPRINT -> Offset(width * 0.5f, height * 0.78f)
    UnlockRippleOrigin.CENTER -> Offset(width * 0.5f, height * 0.50f)
}

/**
 * Световая искристая волна разблокировки в стиле Google Pixel (Ripple Animation):
 * мягкая полупрозрачная волна с тонким мерцающим шлейфом звёздных искорок.
 */
@Composable
fun PixelUnlockOverlay(wave: WakeWave, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val tint = androidx.compose.ui.graphics.lerp(
        cs.primary,
        androidx.compose.ui.graphics.Color.White,
        0.56f,
    )
    val originKind = wave.rippleOrigin
    val shader = if (android.os.Build.VERSION.SDK_INT >= 33) {
        remember { runCatching { android.graphics.RuntimeShader(PIXEL_UNLOCK_AGSL) }.onFailure { android.util.Log.e("PixelUnlock", "AGSL compile failed", it) }.getOrNull() }
    } else null
    val paint = remember { android.graphics.Paint() }
    val t = wave.time
    if (wave.style != HomeOpenAnim.PIXEL || t >= 1f || t <= 0f) return
    if (android.os.Build.VERSION.SDK_INT >= 33 && shader != null) {
        androidx.compose.foundation.Canvas(modifier) {
            val p = wave.time
            if (p <= 0f || p >= 1f || size.width < 1f || size.height < 1f) return@Canvas
            val pt = rippleOriginOffset(originKind, size.width, size.height)
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("origin", pt.x, pt.y)
            shader.setFloatUniform("progress", p)
            shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, 1f)
            shader.setFloatUniform("dp", density.coerceAtLeast(1f))
            shader.setFloatUniform("intensity", wave.rippleIntensity.coerceIn(0.2f, 1.5f))
            shader.setFloatUniform(
                "mode",
                when (originKind) {
                    UnlockRippleOrigin.BOTTOM -> 0f
                    UnlockRippleOrigin.FINGERPRINT -> 1f
                    UnlockRippleOrigin.CENTER -> 2f
                },
            )
            paint.shader = shader
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
            }
        }
        return
    }
    // Запасной вариант для Android < 13: мягкая световая волна и круглые звёздные искорки без AGSL
    val starSeeds = remember {
        FloatArray(120 * 3) { i ->
            val v = kotlin.math.sin((i + 1) * 12.9898f) * 43758.5453f
            v - kotlin.math.floor(v)
        }
    }
    androidx.compose.foundation.Canvas(modifier) {
        val p = wave.time
        if (p <= 0f || p >= 1f || size.width < 1f || size.height < 1f) return@Canvas
        val origin = rippleOriginOffset(originKind, size.width, size.height)
        val farX = kotlin.math.max(origin.x, size.width - origin.x)
        val farY = kotlin.math.max(origin.y, size.height - origin.y)
        val maxR = hypot(farX, farY) * 1.22f
        val ease = 1f - (1f - p).pow(1.5f)
        val radius = (ease * maxR).coerceAtLeast(1f)
        val power = wave.rippleIntensity.coerceIn(0.2f, 1.5f)
        val env = ((p / 0.06f).coerceIn(0f, 1f)) * (1f - ((p - 0.58f) / 0.42f).coerceIn(0f, 1f)) * power
        if (env <= 0.005f) return@Canvas
        val innerStop = ((radius - size.width * 0.42f) / radius).coerceIn(0f, 0.72f)
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                0f to androidx.compose.ui.graphics.Color.Transparent,
                innerStop to androidx.compose.ui.graphics.Color.Transparent,
                ((innerStop + 0.92f) * 0.5f) to tint.copy(alpha = 0.24f * env),
                0.92f to androidx.compose.ui.graphics.Color.White.copy(alpha = 0.28f * env),
                1.0f to androidx.compose.ui.graphics.Color.Transparent,
                center = origin,
                radius = radius,
            ),
            radius = radius,
            center = origin,
        )
        val band = size.width * 0.34f
        for (i in 0 until 120) {
            val sx = starSeeds[i * 3] * size.width
            val sy = starSeeds[i * 3 + 1] * size.height
            val phase = starSeeds[i * 3 + 2]
            val d = hypot(sx - origin.x, sy - origin.y)
            val delta = kotlin.math.abs(d - radius)
            if (delta > band) continue
            val m = (1f - delta / band).pow(1.6f)
            val tw = 0.4f + 0.6f * kotlin.math.sin(p * 16f + phase * 40f).coerceIn(-1f, 1f).let { it * 0.5f + 0.5f }
            val a = (m * tw * env * 0.75f).coerceIn(0f, 1f)
            if (a > 0.02f) {
                drawCircle(
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = a),
                    radius = (0.9f + phase * 1.1f) * density,
                    center = Offset(sx, sy),
                )
            }
        }
    }
}
