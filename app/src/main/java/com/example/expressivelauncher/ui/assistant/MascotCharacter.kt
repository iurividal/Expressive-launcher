@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.example.expressivelauncher.ui.assistant

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.example.expressivelauncher.ai.EmotionPose
import com.example.expressivelauncher.ai.MascotActivity
import com.example.expressivelauncher.ai.MascotEmotion
import com.example.expressivelauncher.ai.MascotExpression
import com.example.expressivelauncher.ai.MascotGaze
import com.example.expressivelauncher.ai.MascotGesture
import com.example.expressivelauncher.ai.poseFor
import com.example.expressivelauncher.data.AiCharacterStyle
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import com.example.expressivelauncher.ui.theme.accentColors
import com.materialkolor.hct.Hct
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Единая 11-лучевая процедурная база персонажа из Untitle3d.figcraft (Star 1–3.svg).
 * Все эмоциональные формы имеют одинаковое число вершин (11), поэтому переход между ЛЮБЫМИ
 * эмоциями абсолютно непрерывный (spikiness ∈ [-1..+1]) без единого скачка геометрии!
 */
private object MascotShapes {
    private fun rotatedTop(poly: RoundedPolygon): RoundedPolygon {
        val m = android.graphics.Matrix().apply { postRotate(-90f) }
        return poly.transformed { x, y ->
            val pts = floatArrayOf(x, y)
            m.mapPoints(pts)
            androidx.collection.FloatFloatPair(pts[0], pts[1])
        }.normalized()
    }

    // Базовый корпус Star 1 из Untitle3d.figcraft (Node 26): count=11, inner_ratio=0.855, corner=0.057, пик на 12 часах
    val star11: RoundedPolygon = rotatedTop(
        RoundedPolygon.star(
            numVerticesPerRadius = 11,
            radius = 1f,
            innerRadius = 0.855f,
            rounding = CornerRounding(0.057f),
            innerRounding = CornerRounding(0.057f),
        ),
    )

    // Внешний мягкий слой Star 3 (Node 30): cornerRadius=24px на 278px (0.17)
    val star11Soft: RoundedPolygon = rotatedTop(
        RoundedPolygon.star(
            numVerticesPerRadius = 11,
            radius = 1f,
            innerRadius = 0.855f,
            rounding = CornerRounding(0.17f),
            innerRounding = CornerRounding(0.14f),
        ),
    )

    // Более острая игровая 11-лучевая звезда (spikiness = +1: злость / восторг)
    val spiky11: RoundedPolygon = rotatedTop(
        RoundedPolygon.star(
            numVerticesPerRadius = 11,
            radius = 1f,
            innerRadius = 0.74f,
            rounding = CornerRounding(0.045f),
            innerRounding = CornerRounding(0.045f),
        ),
    )

    // Мягкий пухлый 11-лучевой силуэт (spikiness = -1: удивление / смущение / сонливость / размышление)
    val puffy11: RoundedPolygon = rotatedTop(
        RoundedPolygon.star(
            numVerticesPerRadius = 11,
            radius = 1f,
            innerRadius = 0.93f,
            rounding = CornerRounding(0.22f),
            innerRounding = CornerRounding(0.18f),
        ),
    )

    val morphSpiky = Morph(star11, spiky11)
    val morphPuffy = Morph(star11, puffy11)
}

private data class MascotPalette(
    val top: Color,
    val bottom: Color,
    val echoTop: Color,
    val echoBottom: Color,
    val eye: Color,
    val blush: Color,
    val sparkle: Color,
    val badgeBg: Color,
)

@Composable
private fun rememberMascotPalette(
    style: AiCharacterStyle,
    compact: Boolean,
    hueShiftDeg: Float,
    activity: MascotActivity,
): MascotPalette {
    val cs = MaterialTheme.colorScheme
    val ac = accentColors()
    return remember(style, compact, hueShiftDeg, activity, cs.primary, ac.panel, ac.field) {
        val primaryHct = Hct.fromInt(cs.primary.toArgb())
        val baseHue = (primaryHct.hue + hueShiftDeg + 360.0) % 360.0
        val baseChroma = primaryHct.chroma.coerceIn(22.0, 56.0)
        val darkHalo = Color(Hct.from(primaryHct.hue, primaryHct.chroma.coerceAtMost(40.0), 18.0).toInt())

        if (compact) {
            if (style == AiCharacterStyle.CLASSIC_BLUE) {
                MascotPalette(
                    top = Color(0xFF4264F0),
                    bottom = Color(0xFFA7D4FF),
                    echoTop = Color(0xFF3A5FF2),
                    echoBottom = Color(0xFF8CC7FF),
                    eye = Color(0xFFF2F5FA),
                    blush = Color(0xFFFF8AA1),
                    sparkle = Color.White,
                    badgeBg = ac.panel.copy(alpha = 0.94f),
                )
            } else {
                val top = Color(Hct.from(primaryHct.hue, (baseChroma * 0.65).coerceAtMost(36.0), 46.0).toInt())
                val bottom = Color(Hct.from(primaryHct.hue, (baseChroma * 0.45).coerceAtMost(28.0), 86.0).toInt())
                val eye = Color(Hct.from(primaryHct.hue, (baseChroma * 0.28).coerceAtMost(18.0), 97.0).toInt())
                MascotPalette(
                    top = top,
                    bottom = bottom,
                    echoTop = top,
                    echoBottom = bottom,
                    eye = eye,
                    blush = Color(0xFFFF8AA1),
                    sparkle = Color.White,
                    badgeBg = ac.panel.copy(alpha = 0.94f),
                )
            }
        } else if (style == AiCharacterStyle.CLASSIC_BLUE) {
            val topHct = Hct.fromInt(0xFF4264F0.toInt())
            val botHct = Hct.fromInt(0xFFA7D4FF.toInt())
            val shift = when (activity) {
                MascotActivity.ERROR -> -24.0
                MascotActivity.SUCCESS -> 14.0
                else -> hueShiftDeg * 0.42
            }
            val top = Color(Hct.from((topHct.hue + shift + 360.0) % 360.0, topHct.chroma, topHct.tone).toInt())
            val bottom = Color(Hct.from((botHct.hue + shift + 360.0) % 360.0, botHct.chroma, botHct.tone).toInt())
            MascotPalette(
                top = top,
                bottom = bottom,
                echoTop = Color(0xFF3A5FF2),
                echoBottom = Color(0xFF8CC7FF),
                eye = Color(0xFFD9D9D9),
                blush = Color(0xFFFF7A9E),
                sparkle = Color(0xFFFFF4C2),
                badgeBg = darkHalo,
            )
        } else {
            val shift = when (activity) {
                MascotActivity.ERROR -> -26.0
                MascotActivity.SUCCESS -> 16.0
                else -> hueShiftDeg * 0.45
            }
            val h = (baseHue + shift + 360.0) % 360.0
            val vividChroma = baseChroma.coerceIn(36.0, 68.0)
            val top = Color(Hct.from(h, vividChroma, 48.0).toInt())
            val bottom = Color(Hct.from((h + 10.0) % 360.0, (vividChroma * 0.82).coerceAtLeast(24.0), 82.0).toInt())
            val eye = Color(Hct.from(h, 16.0, 96.0).toInt())
            MascotPalette(
                top = top,
                bottom = bottom,
                echoTop = top,
                echoBottom = bottom,
                eye = eye,
                blush = Color(0xFFFF7A9E),
                sparkle = Color(Hct.from((h + 40.0) % 360.0, 48.0, 92.0).toInt()),
                badgeBg = darkHalo,
            )
        }
    }
}

/**
 * Сверхлёгкая отрисовка компактного значка Кумо для рабочего стола:
 * без Animatable, без LaunchedEffect и без перерисовок на каждом кадре.
 */
@Composable
private fun CompactMascotCharacter(
    size: Dp,
    style: AiCharacterStyle,
    drawBadgeCircle: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMascotPalette(style, compact = true, hueShiftDeg = 0f, activity = MascotActivity.IDLE)
    val pathCache = remember {
        object {
            var mainPath: Path? = null
            var lastRadius = -1f
            var lastCx = -1f
            var lastCy = -1f
            val androidPath = android.graphics.Path()
            val matrix = Matrix()
        }
    }
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val minDim = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f

        if (drawBadgeCircle) {
            drawCircle(
                color = palette.badgeBg,
                radius = minDim * 0.50f,
                center = Offset(cx, cy),
            )
        }

        val baseRadius = minDim * (if (drawBadgeCircle) 0.40f else 0.46f)
        if (pathCache.mainPath == null ||
            kotlin.math.abs(baseRadius - pathCache.lastRadius) > 0.25f ||
            cx != pathCache.lastCx ||
            cy != pathCache.lastCy
        ) {
            pathCache.lastRadius = baseRadius
            pathCache.lastCx = cx
            pathCache.lastCy = cy
            pathCache.matrix.reset()
            pathCache.matrix.translate(cx - baseRadius, cy - baseRadius)
            pathCache.matrix.scale(baseRadius * 2f, baseRadius * 2f)
            pathCache.androidPath.reset()
            MascotShapes.star11.toPath(pathCache.androidPath)
            pathCache.mainPath = android.graphics.Path(pathCache.androidPath).asComposePath().apply {
                transform(pathCache.matrix)
            }
        }
        val mainPath = pathCache.mainPath ?: return@Canvas
        val bodyBrush = Brush.verticalGradient(
            colors = listOf(palette.top, palette.bottom),
            startY = cy - baseRadius * 1.19f,
            endY = cy + baseRadius,
        )
        drawPath(path = mainPath, brush = bodyBrush)

        val baseEyeW = baseRadius * 0.204f
        val baseEyeH = baseEyeW * 2.105f
        val eyeCorner = CornerRadius(baseEyeW * 0.5f, baseEyeW * 0.5f)
        val leftCenter = Offset(cx - baseRadius * 0.428f, cy - baseRadius * 0.296f)
        val rightCenter = Offset(cx + baseRadius * 0.012f, cy - baseRadius * 0.234f)
        rotate(degrees = 8f, pivot = leftCenter) {
            drawRoundRect(
                color = palette.eye,
                topLeft = Offset(leftCenter.x - baseEyeW / 2f, leftCenter.y - baseEyeH / 2f),
                size = Size(baseEyeW, baseEyeH),
                cornerRadius = eyeCorner,
            )
        }
        rotate(degrees = 8f, pivot = rightCenter) {
            drawRoundRect(
                color = palette.eye,
                topLeft = Offset(rightCenter.x - baseEyeW / 2f, rightCenter.y - baseEyeH / 2f),
                size = Size(baseEyeW, baseEyeH),
                cornerRadius = eyeCorner,
            )
        }
    }
}

/**
 * Живой процедурный персонаж Кумо — плавный на 120 Гц, без рывков и застревающих жестов.
 */
@Composable
fun MascotCharacter(
    expression: MascotExpression,
    activity: MascotActivity,
    modifier: Modifier = Modifier,
    size: Dp = 106.dp,
    style: AiCharacterStyle = AiCharacterStyle.CLASSIC_BLUE,
    compact: Boolean = false,
    drawBadgeCircle: Boolean = compact,
    animateIdle: Boolean = true,
    voiceLevel: Float = 0f,
    voiceLevelProvider: (() -> Float)? = null,
    isTyping: Boolean = false,
    typingCursorBias: Float = 0f,
    lookTargetOffset: Offset = Offset.Zero,
    onPoke: (() -> Unit)? = null,
) {
    // Быстрый путь для компактного бейджа на рабочем столе: 0 аниматоров, 0 корутин, 0 фоновых перерисовок!
    if (compact) {
        CompactMascotCharacter(
            size = size,
            style = style,
            drawBadgeCircle = drawBadgeCircle,
            modifier = modifier,
        )
        return
    }

    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    // В компактной кнопке персонаж ВСЕГДА держит ровную аккуратную позу — никаких искривлений!
    val effectiveEmotion = if (compact) {
        MascotEmotion.NEUTRAL
    } else {
        when (activity) {
            MascotActivity.THINKING -> if (expression.emotion == MascotEmotion.NEUTRAL) MascotEmotion.FOCUSED else expression.emotion
            MascotActivity.SUCCESS -> if (expression.emotion == MascotEmotion.NEUTRAL) MascotEmotion.HAPPY else expression.emotion
            MascotActivity.ERROR -> if (expression.emotion == MascotEmotion.NEUTRAL) MascotEmotion.SURPRISED else expression.emotion
            else -> expression.emotion
        }
    }
    val pose = remember(effectiveEmotion, expression.intensity, compact) {
        if (compact) EmotionPose() else poseFor(effectiveEmotion, expression.intensity)
    }
    val palette = rememberMascotPalette(style, compact, pose.hueShiftDeg, activity)

    // --- Локальная жизнь (моргание, взгляд, зевота, жесты) ---
    val blinkAnim = remember { Animatable(0f) }
    val yawnAnim = remember { Animatable(0f) }
    var idleGazeX by remember { mutableFloatStateOf(0f) }
    var idleGazeY by remember { mutableFloatStateOf(0f) }
    val pokeSquish = remember { Animatable(0f) }
    val gestureOffset = remember { Animatable(0f) }
    val gestureRotate = remember { Animatable(0f) }
    val winkAnim = remember { Animatable(0f) }

    // Естественное моргание (в компактной кнопке редкое, без лишних кадров)
    LaunchedEffect(animateIdle, compact, activity) {
        if (!animateIdle) {
            blinkAnim.snapTo(0f)
            return@LaunchedEffect
        }
        val rng = Random(System.nanoTime())
        while (true) {
            val waitMs = if (compact) rng.nextLong(6000L, 11000L) else rng.nextLong(3000L, 5800L)
            delay(waitMs)
            blinkAnim.animateTo(1f, tween(80, easing = FastOutSlowInEasing))
            blinkAnim.animateTo(0f, tween(115, easing = FastOutSlowInEasing))
            if (!compact && rng.nextFloat() < 0.20f) {
                delay(110)
                blinkAnim.animateTo(1f, tween(70))
                blinkAnim.animateTo(0f, tween(105))
            }
        }
    }

    // Осмотр и зевота в открытом состоянии при ожидании / прослушивании (чтобы маскот всегда жил)
    LaunchedEffect(animateIdle, compact, activity, isTyping) {
        val canLookAround = animateIdle && !compact && !isTyping &&
            (activity == MascotActivity.IDLE || activity == MascotActivity.LISTENING)
        if (!canLookAround) {
            idleGazeX = 0f
            idleGazeY = 0f
            if (yawnAnim.value > 0f) yawnAnim.animateTo(0f, tween(180))
            return@LaunchedEffect
        }
        val rng = Random(System.nanoTime() xor 0x5A3CL)
        var idleTicks = 0
        while (true) {
            delay(rng.nextLong(3400L, 5800L))
            idleTicks++
            if (activity == MascotActivity.IDLE && idleTicks >= 4 && rng.nextFloat() < 0.30f) {
                try {
                    yawnAnim.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
                    delay(440)
                    yawnAnim.animateTo(0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow))
                } finally {
                    withContext(NonCancellable) { yawnAnim.snapTo(0f) }
                }
                idleTicks = 0
            } else {
                val range = if (activity == MascotActivity.LISTENING) 0.55f else 1.0f
                idleGazeX = (rng.nextFloat() - 0.5f) * range
                idleGazeY = (rng.nextFloat() - 0.55f) * 0.45f * range
                delay(rng.nextLong(1000L, 1700L))
                idleGazeX = 0f
                idleGazeY = 0f
            }
        }
    }

    // Жесты от ИИ — с гарантированным возвратом в 0 при прерывании (никаких «залипших» наклонов!)
    LaunchedEffect(expression.seq, expression.gesture, activity, compact) {
        if (compact) {
            gestureOffset.snapTo(0f)
            gestureRotate.snapTo(0f)
            winkAnim.snapTo(0f)
            return@LaunchedEffect
        }
        val g = when {
            activity == MascotActivity.SUCCESS && expression.gesture == MascotGesture.NONE -> MascotGesture.CELEBRATE
            activity == MascotActivity.ERROR && expression.gesture == MascotGesture.NONE -> MascotGesture.SHAKE
            else -> expression.gesture
        }
        try {
            when (g) {
                MascotGesture.NOD -> {
                    gestureOffset.animateTo(7f, tween(105, easing = FastOutSlowInEasing))
                    gestureOffset.animateTo(-3f, tween(105, easing = FastOutSlowInEasing))
                    gestureOffset.animateTo(0f, spring(0.82f, 380f))
                }
                MascotGesture.SHAKE -> {
                    repeat(2) {
                        gestureRotate.animateTo(-9f, tween(75, easing = FastOutSlowInEasing))
                        gestureRotate.animateTo(9f, tween(75, easing = FastOutSlowInEasing))
                    }
                    gestureRotate.animateTo(0f, spring(0.82f, 380f))
                }
                MascotGesture.BOUNCE, MascotGesture.CELEBRATE -> {
                    gestureOffset.animateTo(-12f, spring(0.70f, 440f))
                    gestureOffset.animateTo(0f, spring(0.68f, 320f))
                    if (g == MascotGesture.CELEBRATE) {
                        gestureRotate.animateTo(-9f, tween(110, easing = FastOutSlowInEasing))
                        gestureRotate.animateTo(8f, tween(110, easing = FastOutSlowInEasing))
                        gestureRotate.animateTo(0f, spring(0.76f, 340f))
                    }
                }
                MascotGesture.SPIN -> {
                    gestureRotate.snapTo(0f)
                    gestureRotate.animateTo(360f, tween(520, easing = FastOutSlowInEasing))
                    gestureRotate.snapTo(0f)
                }
                MascotGesture.SHIVER -> {
                    repeat(4) {
                        gestureRotate.animateTo(if (it % 2 == 0) -5f else 5f, tween(55))
                    }
                    gestureRotate.animateTo(0f, tween(90))
                }
                MascotGesture.YAWN -> {
                    yawnAnim.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
                    delay(380)
                    yawnAnim.animateTo(0f, spring(0.82f, 280f))
                }
                MascotGesture.TILT -> {
                    gestureRotate.animateTo(-11f, spring(0.78f, 340f))
                    delay(520)
                    gestureRotate.animateTo(0f, spring(0.82f, 320f))
                }
                MascotGesture.WINK -> {
                    winkAnim.animateTo(1f, tween(85, easing = FastOutSlowInEasing))
                    delay(220)
                    winkAnim.animateTo(0f, tween(120, easing = FastOutSlowInEasing))
                }
                MascotGesture.NONE -> {
                    if (gestureOffset.value != 0f) gestureOffset.animateTo(0f, spring(0.85f, 380f))
                    if (gestureRotate.value != 0f) gestureRotate.animateTo(0f, spring(0.85f, 380f))
                    if (winkAnim.value != 0f) winkAnim.animateTo(0f, tween(120))
                }
            }
        } finally {
            withContext(NonCancellable) {
                gestureOffset.snapTo(0f)
                gestureRotate.snapTo(0f)
                winkAnim.snapTo(0f)
            }
        }
    }

    // Непрерывная фаза жизни — читается ТОЛЬКО внутри Canvas (0 рекомпозиций в секунду!)
    val phaseState = if (!compact) {
        val inf = rememberInfiniteTransition(label = "mascotLife")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
            label = "lifePhase",
        )
    } else null

    val lifeAmpState = animateFloatAsState(
        targetValue = if (!compact && animateIdle) 1f else 0f,
        animationSpec = tween(320),
        label = "lifeAmp",
    )
    val thinkAmpState = animateFloatAsState(
        targetValue = if (!compact && activity == MascotActivity.THINKING) 1f else 0f,
        animationSpec = tween(260),
        label = "thinkAmp",
    )
    val speakAmpState = animateFloatAsState(
        targetValue = if (!compact && activity == MascotActivity.SPEAKING) 1f else 0f,
        animationSpec = tween(220),
        label = "speakAmp",
    )

    // Единый непрерывный параметр формы spikiness ∈ [-1..+1]: 0 = Star 1, +1 = spiky11, -1 = puffy11
    val baseSpikiness = when {
        compact -> 0f
        pose.morphShape == 1 -> pose.morphWeight.coerceIn(0f, 1f)
        pose.morphShape == 2 -> -pose.morphWeight.coerceIn(0f, 1f)
        pose.morphShape == 3 -> -pose.morphWeight.coerceIn(0f, 0.55f)
        else -> 0f
    }
    val springSpec = remember { spring<Float>(dampingRatio = 0.78f, stiffness = 310f) }
    val smoothVoiceState = animateFloatAsState(voiceLevel.coerceIn(0f, 1f), spring(0.84f, 150f), label = "voice")
    val animSpikinessState = animateFloatAsState(baseSpikiness, spring(0.80f, 260f), label = "spiky")
    val animScaleXState = animateFloatAsState(pose.scaleX, springSpec, label = "sx")
    val animScaleYState = animateFloatAsState(pose.scaleY, springSpec, label = "sy")
    val animTiltState = animateFloatAsState(pose.bodyTiltDeg, springSpec, label = "tilt")
    val animLeftEyeSXState = animateFloatAsState(pose.leftEyeScaleX, springSpec, label = "lex")
    val animLeftEyeSYState = animateFloatAsState(pose.leftEyeScaleY, springSpec, label = "ley")
    val animRightEyeSXState = animateFloatAsState(pose.rightEyeScaleX, springSpec, label = "rex")
    val animRightEyeSYState = animateFloatAsState(pose.rightEyeScaleY, springSpec, label = "rey")
    val animLeftTiltState = animateFloatAsState(pose.leftEyeTiltDeg, springSpec, label = "ltilt")
    val animRightTiltState = animateFloatAsState(pose.rightEyeTiltDeg, springSpec, label = "rtilt")
    val animLeftUpperLidState = animateFloatAsState(pose.leftUpperLid, springSpec, label = "lul")
    val animRightUpperLidState = animateFloatAsState(pose.rightUpperLid, springSpec, label = "rul")
    val animLidAngleState = animateFloatAsState(pose.upperLidAngleDeg, springSpec, label = "la")
    val animLowerSmileState = animateFloatAsState(pose.lowerSmileLid, springSpec, label = "lsl")
    val animBlushState = animateFloatAsState(pose.blushAlpha, tween(260), label = "blush")
    val animSparkleState = animateFloatAsState(
        if (!compact && activity == MascotActivity.SUCCESS) 0.85f else if (compact) 0f else pose.sparkleAlpha,
        tween(240),
        label = "sparkle",
    )

    val targetGaze = when {
        compact -> Offset.Zero
        activity == MascotActivity.THINKING -> Offset(0f, -0.45f)
        isTyping -> Offset((typingCursorBias - 0.5f) * 0.65f, 0.52f)
        lookTargetOffset != Offset.Zero -> Offset(lookTargetOffset.x.coerceIn(-1f, 1f), lookTargetOffset.y.coerceIn(-1f, 1f))
        else -> when (expression.gaze) {
            MascotGaze.UP -> Offset(0f, -0.52f)
            MascotGaze.DOWN, MascotGaze.INPUT -> Offset(0f, 0.50f)
            MascotGaze.LEFT -> Offset(-0.56f, 0f)
            MascotGaze.RIGHT -> Offset(0.56f, 0f)
            MascotGaze.AWAY -> Offset(0.58f, -0.22f)
            MascotGaze.CENTER, MascotGaze.USER -> Offset(idleGazeX, idleGazeY)
        }
    }
    val animGazeXState = animateFloatAsState(targetGaze.x, spring(0.82f, 320f), label = "gx")
    val animGazeYState = animateFloatAsState(targetGaze.y, spring(0.82f, 320f), label = "gy")

    // Кэшированные пути (перестраиваются только при смене spikiness/размера — 0 лишних toPath() в покое!)
    val pathCache = remember {
        object {
            val androidPath = android.graphics.Path()
            val matrix = Matrix()
            var mainPath: Path? = null
            var softPath: Path? = null
            var lastSpiky = Float.NaN
            var lastRadius = Float.NaN
            var lastCx = Float.NaN
            var lastCy = Float.NaN
            val eyePath = Path()
            val sparklePath = Path()
        }
    }

    val tapMod = if (onPoke != null) {
        Modifier.pointerInput(Unit) {
            detectTapGestures {
                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                scope.launch {
                    try {
                        pokeSquish.animateTo(1f, tween(80, easing = FastOutSlowInEasing))
                        pokeSquish.animateTo(0f, spring(0.58f, 380f))
                    } finally {
                        withContext(NonCancellable) { pokeSquish.snapTo(0f) }
                    }
                }
                onPoke()
            }
        }
    } else Modifier

    Canvas(modifier = modifier.size(size).then(tapMod)) {
        val w = this.size.width
        val h = this.size.height
        val minDim = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f

        if (compact && drawBadgeCircle) {
            drawCircle(
                color = palette.badgeBg,
                radius = minDim * 0.50f,
                center = Offset(cx, cy),
            )
        }

        val phase = phaseState?.value ?: 0f
        val lifeAmp = lifeAmpState.value
        val thinkAmp = thinkAmpState.value
        val speakAmp = speakAmpState.value
        val smoothVoice = voiceLevelProvider?.invoke()?.coerceIn(0f, 1f) ?: smoothVoiceState.value
        val animSpikiness = animSpikinessState.value
        val animScaleX = animScaleXState.value
        val animScaleY = animScaleYState.value
        val animTilt = animTiltState.value
        val animLeftEyeSX = animLeftEyeSXState.value
        val animLeftEyeSY = animLeftEyeSYState.value
        val animRightEyeSX = animRightEyeSXState.value
        val animRightEyeSY = animRightEyeSYState.value
        val animLeftTilt = animLeftTiltState.value
        val animRightTilt = animRightTiltState.value
        val animLeftUpperLid = animLeftUpperLidState.value
        val animRightUpperLid = animRightUpperLidState.value
        val animLidAngle = animLidAngleState.value
        val animLowerSmile = animLowerSmileState.value
        val animBlush = animBlushState.value
        val animSparkle = animSparkleState.value
        val animGazeX = animGazeXState.value + sin(phase * 1.5f) * 0.45f * thinkAmp
        val animGazeY = animGazeYState.value

        val breath = sin(phase) * pose.breathAmp * lifeAmp
        val speakPulse = sin(phase * 4f) * 0.036f * speakAmp
        val listenBoost = if (!compact && activity == MascotActivity.LISTENING) smoothVoice * 0.13f else 0f
        val yawn = if (compact) 0f else yawnAnim.value
        val squish = if (compact) 0f else pokeSquish.value

        val sx = if (compact) 1f else (animScaleX + breath + speakPulse + listenBoost + squish * 0.12f - yawn * 0.05f).coerceIn(0.80f, 1.28f)
        val sy = if (compact) 1f else (animScaleY - breath * 0.65f + speakPulse * 0.75f + listenBoost - squish * 0.12f + yawn * 0.09f).coerceIn(0.80f, 1.28f)
        val tremorX = if (!compact && pose.tremor > 0.01f) sin(phase * 16f) * minDim * 0.012f * pose.tremor else 0f
        val thinkRot = sin(phase * 1.2f) * 10f * thinkAmp
        val speakTilt = sin(phase * 2.2f) * 3.8f * speakAmp
        val totalRot = if (compact) 0f else animTilt + gestureRotate.value + thinkRot + speakTilt
        val dy = if (compact) 0f else gestureOffset.value * (minDim / 106f) + sin(phase - 0.8f) * minDim * 0.014f * lifeAmp

        val effectiveSpikiness = (animSpikiness + sin(phase * 2f) * 0.32f * thinkAmp).coerceIn(-1f, 1f)
        val baseRadius = if (compact) minDim * (if (drawBadgeCircle) 0.40f else 0.46f) else minDim * 0.444f

        fun rebuildBodyPathsIfNeeded() {
            val dirty = pathCache.mainPath == null ||
                kotlin.math.abs(effectiveSpikiness - pathCache.lastSpiky) > 0.006f ||
                kotlin.math.abs(baseRadius - pathCache.lastRadius) > 0.25f ||
                cx != pathCache.lastCx ||
                cy != pathCache.lastCy
            if (!dirty) return
            pathCache.lastSpiky = effectiveSpikiness
            pathCache.lastRadius = baseRadius
            pathCache.lastCx = cx
            pathCache.lastCy = cy
            pathCache.matrix.reset()
            pathCache.matrix.translate(cx - baseRadius, cy - baseRadius)
            pathCache.matrix.scale(baseRadius * 2f, baseRadius * 2f)

            pathCache.androidPath.reset()
            when {
                compact || kotlin.math.abs(effectiveSpikiness) <= 0.01f -> MascotShapes.star11.toPath(pathCache.androidPath)
                effectiveSpikiness > 0f -> MascotShapes.morphSpiky.toPath(effectiveSpikiness, pathCache.androidPath)
                else -> MascotShapes.morphPuffy.toPath(-effectiveSpikiness, pathCache.androidPath)
            }
            pathCache.mainPath = android.graphics.Path(pathCache.androidPath).asComposePath().apply { transform(pathCache.matrix) }

            if (!compact) {
                pathCache.androidPath.reset()
                when {
                    kotlin.math.abs(effectiveSpikiness) <= 0.01f -> MascotShapes.star11Soft.toPath(pathCache.androidPath)
                    effectiveSpikiness > 0f -> MascotShapes.morphSpiky.toPath(effectiveSpikiness, pathCache.androidPath)
                    else -> MascotShapes.morphPuffy.toPath(-effectiveSpikiness, pathCache.androidPath)
                }
                pathCache.softPath = android.graphics.Path(pathCache.androidPath).asComposePath().apply { transform(pathCache.matrix) }
            }
        }
        rebuildBodyPathsIfNeeded()
        val mainPath = pathCache.mainPath ?: return@Canvas
        val softPath = pathCache.softPath ?: mainPath

        // Node 23 (Rectangle 29) из Untitle3d.figcraft: мягкое тёмное свечение под маскотом
        if (!compact) {
            val haloR = minDim * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to palette.badgeBg.copy(alpha = 0.72f),
                    0.46f to palette.badgeBg.copy(alpha = 0.32f),
                    1.0f to Color.Transparent,
                    center = Offset(cx, cy + dy),
                    radius = haloR,
                ),
                radius = haloR,
                center = Offset(cx, cy + dy),
            )
        }

        translate(left = tremorX, top = dy) {
            rotate(degrees = totalRot, pivot = Offset(cx, cy)) {
                scale(scaleX = sx, scaleY = sy, pivot = Offset(cx, cy)) {
                    if (!compact) {
                        val echo3Scale = 1.128f + smoothVoice * 0.22f + speakPulse * 0.6f
                        val echo2Scale = 1.042f + smoothVoice * 0.12f + speakPulse * 0.35f
                        val echoBrush = Brush.linearGradient(
                            colors = listOf(palette.echoTop, palette.echoBottom),
                            start = Offset(cx - baseRadius * 0.8f, cy - baseRadius * 1.54f),
                            end = Offset(cx, cy + baseRadius),
                        )
                        scale(scale = 1.06f, pivot = Offset(cx, cy)) {
                            drawPath(path = softPath, color = Color.Black.copy(alpha = 0.16f))
                        }
                        rotate(degrees = -totalRot * 0.20f + sin(phase) * 2.0f * lifeAmp, pivot = Offset(cx, cy)) {
                            scale(scale = echo3Scale, pivot = Offset(cx, cy)) {
                                drawPath(
                                    path = softPath,
                                    brush = echoBrush,
                                    alpha = (0.14f + smoothVoice * 0.10f).coerceAtMost(0.28f),
                                )
                            }
                        }
                        rotate(degrees = -totalRot * 0.10f - sin(phase) * 1.4f * lifeAmp, pivot = Offset(cx, cy)) {
                            scale(scale = echo2Scale, pivot = Offset(cx, cy)) {
                                drawPath(
                                    path = mainPath,
                                    brush = echoBrush,
                                    alpha = (0.24f + smoothVoice * 0.11f).coerceAtMost(0.40f),
                                )
                            }
                        }
                    }

                    // Основной корпус Star 1
                    val bodyBrush = Brush.verticalGradient(
                        colors = listOf(palette.top, palette.bottom),
                        startY = cy - baseRadius * 1.19f,
                        endY = cy + baseRadius,
                    )
                    drawPath(path = mainPath, brush = bodyBrush)

                    if (!compact && animBlush > 0.02f) {
                        val blushRx = baseRadius * 0.13f
                        val blushRy = baseRadius * 0.07f
                        val gx = animGazeX * baseRadius * 0.14f
                        val gy = animGazeY * baseRadius * 0.12f
                        drawOval(
                            color = palette.blush.copy(alpha = animBlush * 0.42f),
                            topLeft = Offset(cx - baseRadius * 0.50f - blushRx + gx, cy + baseRadius * 0.03f - blushRy + gy),
                            size = Size(blushRx * 2f, blushRy * 2f),
                        )
                        drawOval(
                            color = palette.blush.copy(alpha = animBlush * 0.42f),
                            topLeft = Offset(cx + baseRadius * 0.14f - blushRx + gx, cy + baseRadius * 0.09f - blushRy + gy),
                            size = Size(blushRx * 2f, blushRy * 2f),
                        )
                    }

                    // Глаза 1:1 по Untitle3d.figcraft (Nodes 31 & 32): +8°, верхняя левая четверть
                    val gazeShiftX = if (compact) 0f else animGazeX * baseRadius * 0.17f
                    val gazeShiftY = if (compact) 0f else animGazeY * baseRadius * 0.15f
                    val leftEyeCenter = Offset(
                        cx - baseRadius * 0.428f + gazeShiftX,
                        cy - baseRadius * 0.296f + gazeShiftY,
                    )
                    val rightEyeCenter = Offset(
                        cx + baseRadius * 0.012f + gazeShiftX,
                        cy - baseRadius * 0.234f + gazeShiftY,
                    )
                    val baseEyeW = baseRadius * 0.204f
                    val baseEyeH = baseEyeW * 2.105f

                    val blink = blinkAnim.value.coerceAtLeast(yawn * 0.80f)
                    val leftClosed = blink.coerceAtLeast(0f)
                    val rightClosed = if (compact) blink else maxOf(blink, winkAnim.value)

                    drawExpressiveEye(
                        center = leftEyeCenter,
                        baseW = baseEyeW * (if (compact) 1f else animLeftEyeSX),
                        baseH = baseEyeH * (if (compact) 1f else animLeftEyeSY),
                        tiltDeg = if (compact) 8f else animLeftTilt,
                        blink = leftClosed,
                        upperLid = if (compact) 0f else animLeftUpperLid,
                        upperLidAngleDeg = animLidAngle,
                        lowerSmileLid = if (compact) 0f else animLowerSmile,
                        eyeColor = palette.eye,
                        lidBrush = bodyBrush,
                        compact = compact,
                    )
                    drawExpressiveEye(
                        center = rightEyeCenter,
                        baseW = baseEyeW * (if (compact) 1f else animRightEyeSX),
                        baseH = baseEyeH * (if (compact) 1f else animRightEyeSY),
                        tiltDeg = if (compact) 8f else animRightTilt,
                        blink = rightClosed,
                        upperLid = if (compact) 0f else animRightUpperLid,
                        upperLidAngleDeg = -animLidAngle,
                        lowerSmileLid = if (compact) 0f else animLowerSmile,
                        eyeColor = palette.eye,
                        lidBrush = bodyBrush,
                        compact = compact,
                    )
                }
            }

            if (!compact && animSparkle > 0.05f) {
                val sparkR = baseRadius * 1.18f
                val angles = floatArrayOf(-0.65f, -2.45f, 0.42f)
                for (i in angles.indices) {
                    val a = angles[i] + sin(phase + i * 1.7f) * 0.12f
                    val pulse = 0.55f + 0.45f * sin(phase * 2.5f + i * 2.1f)
                    val sxPos = cx + cos(a) * sparkR
                    val syPos = cy + sin(a) * sparkR
                    val starSize = minDim * (0.042f + 0.018f * pulse)
                    drawFourPointSparkle(
                        center = Offset(sxPos, syPos),
                        radius = starSize,
                        color = palette.sparkle.copy(alpha = animSparkle * 0.85f * pulse),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawExpressiveEye(
    center: Offset,
    baseW: Float,
    baseH: Float,
    tiltDeg: Float,
    blink: Float,
    upperLid: Float,
    upperLidAngleDeg: Float,
    lowerSmileLid: Float,
    eyeColor: Color,
    lidBrush: Brush,
    compact: Boolean,
) {
    val openness = (1f - blink * 0.88f).coerceIn(0.12f, 1f)
    val ew = baseW * (1f + blink * 0.12f)
    val eh = (baseH * openness).coerceAtLeast(ew * 0.28f)
    val topLeft = Offset(center.x - ew / 2f, center.y - eh / 2f)
    val corner = CornerRadius(ew / 2f, ew / 2f)

    rotate(degrees = tiltDeg, pivot = center) {
        if (compact || (upperLid <= 0.02f && lowerSmileLid <= 0.02f)) {
            drawRoundRect(
                color = eyeColor,
                topLeft = topLeft,
                size = Size(ew, eh),
                cornerRadius = corner,
            )
        } else {
            val eyePath = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = Rect(topLeft, Size(ew, eh)),
                        cornerRadius = corner,
                    ),
                )
            }
            drawPath(eyePath, color = eyeColor)
            clipPath(eyePath) {
                if (upperLid > 0.02f) {
                    val lidH = eh * upperLid.coerceIn(0f, 0.85f)
                    rotate(degrees = upperLidAngleDeg, pivot = Offset(center.x, topLeft.y + lidH)) {
                        drawRect(
                            brush = lidBrush,
                            topLeft = Offset(topLeft.x - ew, topLeft.y - eh),
                            size = Size(ew * 3f, eh + lidH),
                        )
                    }
                }
                if (lowerSmileLid > 0.02f) {
                    val lift = eh * lowerSmileLid.coerceIn(0f, 0.72f)
                    drawOval(
                        brush = lidBrush,
                        topLeft = Offset(topLeft.x - ew * 0.35f, topLeft.y + eh - lift),
                        size = Size(ew * 1.7f, eh * 1.15f),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawFourPointSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}
