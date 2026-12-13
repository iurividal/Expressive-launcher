@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.example.expressivelauncher.ui.home

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings as AndroidSettings
import android.text.TextPaint
import android.text.format.DateFormat
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.ui.geometry.Rect
import com.example.expressivelauncher.data.LOCK_CLOCK_DEFAULT_MAX_HEIGHT
import com.example.expressivelauncher.data.LOCK_CLOCK_GLASS_MAX_HEIGHT
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toBitmap
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.LockClockFace
import com.example.expressivelauncher.data.LockCollectionEntry
import com.example.expressivelauncher.data.LockCollectionsStore
import com.example.expressivelauncher.data.LockNotificationItem
import com.example.expressivelauncher.data.LockNotifications
import com.example.expressivelauncher.data.LockScreenOptions
import com.example.expressivelauncher.data.LockShortcut
import com.example.expressivelauncher.data.LockUnlockStyle
import com.example.expressivelauncher.ui.LocalFx
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.BuiltinWallpaper
import com.example.expressivelauncher.ui.components.CustomWallpaper
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import com.example.expressivelauncher.ui.components.BoxBlur
import com.example.expressivelauncher.ui.components.LauncherToast
import com.example.expressivelauncher.ui.components.LiquidSurface
import com.example.expressivelauncher.ui.components.LocalBackdrop
import com.example.expressivelauncher.ui.components.LocalWallLiquid
import com.example.expressivelauncher.ui.components.LockWallpaper
import com.example.expressivelauncher.ui.components.Specular
import com.example.expressivelauncher.ui.components.cornerGlints
import com.example.expressivelauncher.ui.components.liquidPress
import com.example.expressivelauncher.ui.theme.LocalThemeSpec
import com.materialkolor.hct.Hct
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.rememberLiquidState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class LockStage { VIEW, COLLECTIONS, CUSTOMIZE }
private enum class EditingShortcutSlot { LEFT, RIGHT }

private val notifAppCache = LruCache<String, Pair<String, ImageBitmap?>>(64)

/**
 * Чёткая копия обоев высокого разрешения для настоящего преломления Liquid Glass (часы и карточки уведомлений)
 * + оценка яркости обоев для адаптивного цвета текста на стеклянных уведомлениях.
 */
private data class LockWallSample(
    val sharp: Bitmap,
    val blurred: Bitmap?,
    val blurredImage: ImageBitmap?,
    val isLight: Boolean,
    val topIsLight: Boolean,
    val widgetsOnLight: Boolean,
)

// Only retain the last prepared wallpaper. A new photo, crop source or blur invalidates it.
private class PreparedLockWallpaper(source: Bitmap, val blur: Float, val sample: LockWallSample) {
    private val sourceRef = java.lang.ref.WeakReference(source)
    private val generation = source.generationId

    fun matches(bitmap: Bitmap, strength: Float) =
        sourceRef.get() === bitmap && generation == bitmap.generationId && blur == strength
}

private var lastLockWallpaper: PreparedLockWallpaper? = null

@Composable
private fun rememberLockSample(image: ImageBitmap?, strength: Float): LockWallSample? {
    val bitmap = image?.asAndroidBitmap() ?: return null
    return androidx.compose.runtime.key(bitmap, strength) {
        val cached = lastLockWallpaper?.takeIf { it.matches(bitmap, strength) }?.sample
        val sample by produceState(cached) {
            if (value != null) return@produceState
            val prepared = withContext(Dispatchers.Default) { prepareSharpLockWall(bitmap, strength) }
                ?: return@produceState
            if (prepared.sharp.allocationByteCount <= 6 * 1024 * 1024) {
                lastLockWallpaper = PreparedLockWallpaper(bitmap, strength, prepared)
            }
            value = prepared
        }
        sample
    }
}

private val LocalLockBlurredWall = androidx.compose.runtime.compositionLocalOf<Bitmap?> { null }

/** Быстрое 3-проходное box-размытие (близкое к гауссову) для кремового M3 Expressive блюра на экране блокировки. */
private fun blurLockBitmap(src: Bitmap, strength: Float): Bitmap {
    val maxW = 260
    val scale = (maxW.toFloat() / src.width.coerceAtLeast(1)).coerceAtMost(1f)
    val w = (src.width * scale).roundToInt().coerceAtLeast(32)
    val h = (src.height * scale).roundToInt().coerceAtLeast(32)
    val raw = Bitmap.createScaledBitmap(src, w, h, true)
    val bmp = if (raw !== src && raw.config == Bitmap.Config.ARGB_8888 && raw.isMutable) raw
    else raw.copy(Bitmap.Config.ARGB_8888, true)
    val r = (10f * strength).roundToInt().coerceIn(2, 26)
    BoxBlur.blur(bmp, r)
    return bmp
}

/**
 * Тональная поверхность Material 3 Expressive для элементов экрана блокировки:
 * строго использует роли `MaterialTheme.colorScheme` без глянцевых белых обводок и цветного свечения.
 * При включённом фоновом размытии аккуратно подкладывает размытый фон обоев под тональный слой.
 */
@Composable
private fun Modifier.m3LockSurface(
    shape: androidx.compose.ui.graphics.Shape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    blurAlpha: Float = 0.72f,
): Modifier {
    val fx = LocalFx.current
    val theme = LocalThemeSpec.current
    val blurredWall = LocalLockBlurredWall.current
    val useBlur = theme.accentChrome && !fx.lite && blurredWall != null
    val windowSize = LocalWindowInfo.current.containerSize
    val pos = remember { mutableStateOf(Offset.Zero) }
    if (!useBlur) {
        return this
            .clip(shape)
            .background(containerColor, shape)
    }
    return this
        .onGloballyPositioned { pos.value = it.positionInWindow() }
        .clip(shape)
        .drawWithCache {
            val wall = blurredWall
            val shader = if (windowSize.width > 0 && windowSize.height > 0) {
                BitmapShader(wall, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    if (Build.VERSION.SDK_INT >= 33) setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
                }
            } else null
            val wallPaint = shader?.let { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = it } }
            val wm = Matrix()
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = containerColor.copy(alpha = blurAlpha).toArgb() }
            var lastX = Float.NaN
            var lastY = Float.NaN
            onDrawBehind {
                drawIntoCanvas { cv ->
                    val c = cv.nativeCanvas
                    if (shader != null && wallPaint != null) {
                        val o = pos.value
                        if (o.x != lastX || o.y != lastY) {
                            lastX = o.x
                            lastY = o.y
                            setCropWallMatrix(wm, wall.width, wall.height, windowSize.width, windowSize.height)
                            wm.postTranslate(-o.x, -o.y)
                            shader.setLocalMatrix(wm)
                        }
                        c.drawRect(0f, 0f, size.width, size.height, wallPaint)
                    }
                    c.drawRect(0f, 0f, size.width, size.height, fillPaint)
                }
            }
        }
}

private fun prepareSharpLockWall(src: Bitmap, blurStrength: Float): LockWallSample? = runCatching {
    val maxW = 720
    val scale = (maxW.toFloat() / src.width.coerceAtLeast(1)).coerceAtMost(1f)
    val w = (src.width * scale).roundToInt().coerceAtLeast(64)
    val h = (src.height * scale).roundToInt().coerceAtLeast(64)
    val scaled = if (w == src.width && h == src.height && src.config != Bitmap.Config.HARDWARE) {
        src
    } else {
        val raw = Bitmap.createScaledBitmap(src, w, h, true)
        if (raw.config == Bitmap.Config.HARDWARE) raw.copy(Bitmap.Config.ARGB_8888, false) else raw
    }
    fun avgLum(yStart: Int, yEnd: Int): Float {
        var sum = 0f
        var cnt = 0
        val stepX = (w / 12).coerceAtLeast(1)
        val stepY = ((yEnd - yStart) / 10).coerceAtLeast(1)
        var yy = yStart
        while (yy < yEnd) {
            var xx = 0
            while (xx < w) {
                val c = scaled.getPixel(xx, yy)
                sum += (0.2126f * ((c shr 16) and 0xFF) + 0.7152f * ((c shr 8) and 0xFF) + 0.0722f * (c and 0xFF)) / 255f
                cnt++
                xx += stepX
            }
            yy += stepY
        }
        return if (cnt > 0) sum / cnt else 0f
    }
    val topLight = avgLum((h * 0.08f).toInt(), (h * 0.44f).toInt()) > 0.60f
    val widgetsOnLight = avgLum((h * 0.47f).toInt(), (h * 0.69f).toInt()) > 0.56f
    val bottomLight = avgLum((h * 0.45f).toInt(), h) > 0.66f
    val blurred = if (blurStrength > 0f) blurLockBitmap(scaled, blurStrength) else null
    LockWallSample(scaled, blurred, blurred?.asImageBitmap(), isLight = bottomLight, topIsLight = topLight, widgetsOnLight = widgetsOnLight)
}.getOrNull()

/**
 * Настраивает матрицу [BitmapShader] в экранные координаты (0..dstW, 0..dstH) в точном соответствии
 * с `ContentScale.Crop` — преломлённые обои внутри стекла совпадают с фоном пиксель-в-пиксель.
 */
private fun setCropWallMatrix(matrix: Matrix, srcW: Int, srcH: Int, dstW: Int, dstH: Int) {
    val sw = srcW.coerceAtLeast(1).toFloat()
    val sh = srcH.coerceAtLeast(1).toFloat()
    val dw = dstW.coerceAtLeast(1).toFloat()
    val dh = dstH.coerceAtLeast(1).toFloat()
    val scale = maxOf(dw / sw, dh / sh)
    val dx = (dw - sw * scale) * 0.5f
    val dy = (dh - sh * scale) * 0.5f
    matrix.setScale(scale, scale)
    matrix.postTranslate(dx, dy)
}

/**
 * Быстрый однопроходный GPU AGSL-шейдер настоящего Liquid Glass для карточек уведомлений (120 FPS!):
 * - Позиция карточки передаётся через лёгкий uniform `cardOrigin` (ноль перевязок `setInputShader` на кадр!);
 * - Мощное линзовое увеличение центра (`zoom = 0.88`), выраженное преломление у кромки (`bendPx = 22dp`)
 *   и радужная дисперсия R/G/B (`chroma = 0.42`) — выглядит в точности как Liquid Glass дока!
 */
private const val NOTIF_LIQUID_AGSL = """
uniform shader wall;
uniform float2 size;
uniform float2 cardOrigin;
uniform float radius;
uniform float band;
uniform float bendPx;
uniform float dp;
uniform float4 tint;
uniform float useWall;

half4 main(float2 fc) {
    float2 hb = size * 0.5;
    float2 p = fc - hb;
    float r = min(radius, min(hb.x, hb.y));
    float2 q = abs(p) - hb + r;
    float2 qm = max(q, 0.0);
    float d = min(max(q.x, q.y), 0.0) + length(qm) - r;
    if (d > 0.5) return half4(0.0);

    float2 sg = float2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
    float2 n;
    if (qm.x + qm.y > 0.0) n = normalize(qm) * sg;
    else n = q.x > q.y ? float2(sg.x, 0.0) : float2(0.0, sg.y);

    float t = clamp(1.0 + d / band, 0.0, 1.0);
    float bendAmt = 1.0 - sqrt(max(1.0 - t * t, 0.0));
    float facing = dot(n, float2(-0.7071, -0.7071));

    half3 rgb;
    if (useWall > 0.5) {
        // Мягкое преломление обоев через края карточки.
        float2 base = cardOrigin + fc;
        float2 off = n * (bendAmt * bendPx);
        half3 center = wall.eval(base + off).rgb;
        half3 sideA = wall.eval(base + off + float2(2.0 * dp, 0.0)).rgb;
        half3 sideB = wall.eval(base + off - float2(2.0 * dp, 0.0)).rgb;
        rgb = mix(center * 0.50 + (sideA + sideB) * 0.25, half3(tint.rgb), half(tint.a));
    } else {
        rgb = half3(tint.rgb);
    }

    float rim = clamp(1.0 + d / (1.6 * dp), 0.0, 1.0);
    float corner = pow(max(facing, 0.0), 4.5) + 0.68 * pow(max(-facing, 0.0), 4.5);
    float topSheen = clamp(0.5 - p.y / max(size.y, 1.0), 0.0, 1.0);
    float glow = rim * (0.09 + 0.43 * corner) + bendAmt * 0.13 * pow(max(facing, 0.0), 2.5) +
        bendAmt * 0.04 * pow(max(-facing, 0.0), 2.5) + 0.02 * topSheen * topSheen;

    rgb = clamp(rgb + half3(glow), 0.0, 1.0);
    float aa = clamp(0.5 - d, 0.0, 1.0);
    float outA = useWall > 0.5 ? aa : clamp(tint.a + glow, 0.0, 1.0) * aa;
    return half4(rgb * half(outA), half(outA));
}
"""

/**
 * Определяет 24-часовой формат с учётом системной настройки TIME_12_24 и системной локали
 * (чтобы при переключении языка лаунчера на английский часы не сбрасывались в 12ч, пока статус-бар в 24ч).
 */
private fun isSystem24Hour(context: Context): Boolean {
    val pref = runCatching {
        AndroidSettings.System.getString(context.contentResolver, AndroidSettings.System.TIME_12_24)
    }.getOrNull()
    if (pref == "24") return true
    if (pref == "12") return false
    if (DateFormat.is24HourFormat(context)) return true
    val sysLocale = android.content.res.Resources.getSystem().configuration.locales[0]
    return DateFormat.getBestDateTimePattern(sysLocale, "jm").contains('H')
}

/** Формат часов для экрана блокировки: в 2-строчных стилях всегда 2 цифры часов (14/39 или 02/39, никогда одинокая «2»). */
private val LockClockFace.usesPixelGlyphs: Boolean
    get() = this == LockClockFace.EXPRESSIVE || this == LockClockFace.BOLD || this == LockClockFace.SERIF

private fun lockClockTimePattern(is24: Boolean, face: LockClockFace): String {
    val twoDigit = face.usesPixelGlyphs || face == LockClockFace.STACKED
    return when {
        is24 -> "HH:mm"
        twoDigit -> "hh:mm"
        else -> "h:mm"
    }
}

private fun computeLockClockHeightDp(
    options: LockScreenOptions,
    compact: Boolean,
    maxWidthDp: Float,
    maxHeightDp: Float,
): Float {
    val isPixelFace = options.face.usesPixelGlyphs
    val twoLine = (options.face == LockClockFace.STACKED || isPixelFace) && maxHeightDp >= 240f
    val tall = options.face == LockClockFace.LIQUID
    val heightLimit = if (tall) LOCK_CLOCK_GLASS_MAX_HEIGHT else LOCK_CLOCK_DEFAULT_MAX_HEIGHT
    val hScale = options.height.coerceIn(0.70f, heightLimit)
    val maxAllowedH = when {
        isPixelFace && options.face == LockClockFace.SERIF -> maxHeightDp * (if (compact) 0.48f else 0.47f)
        isPixelFace && options.face == LockClockFace.BOLD -> maxHeightDp * (if (compact) 0.38f else 0.36f)
        isPixelFace -> maxHeightDp * (if (compact) 0.42f else 0.40f)
        options.face == LockClockFace.LIQUID -> maxHeightDp * (if (compact) 0.38f else 0.69f)
        else -> maxHeightDp * (if (compact) 0.38f else 0.49f)
    }
    val requestedHeight = when {
        isPixelFace && options.face == LockClockFace.SERIF ->
            minOf(maxWidthDp * 0.56f, if (compact) 98f else 190f) * hScale.coerceAtMost(1.55f) * 2.05f
        isPixelFace && options.face == LockClockFace.BOLD ->
            minOf(maxWidthDp * 0.46f, if (compact) 84f else 150f) * hScale.coerceAtMost(1.55f) * 1.88f
        isPixelFace ->
            minOf(maxWidthDp * 0.50f, if (compact) 90f else 164f) * hScale.coerceAtMost(1.55f) * 1.92f
        twoLine -> minOf(maxWidthDp * 0.40f, if (compact) 76f else 128f) * hScale.coerceAtMost(1.55f) * 1.82f
        tall -> LockClockSize(maxWidthDp, maxHeightDp).heightFor(hScale)
        else -> ((if (compact) 74f else 118f) * hScale).coerceAtLeast(64f)
    }
    return minOf(requestedHeight, maxAllowedH)
}

private fun computeCompressedClockHeightDp(
    options: LockScreenOptions,
    compact: Boolean,
    fullHeightDp: Float,
): Float {
    val target = when {
        compact -> 68f
        options.face == LockClockFace.STACKED -> 114f
        options.face.usesPixelGlyphs -> 112f
        options.face == LockClockFace.LIQUID -> 104f
        else -> 102f
    }
    return minOf(fullHeightDp, target)
}

@Composable
internal fun LauncherLockScreen(
    options: LockScreenOptions,
    modifier: Modifier = Modifier,
    onUnlock: (() -> Unit)? = null,
    authenticating: Boolean = false,
    onUpdateOptions: (((LockScreenOptions) -> LockScreenOptions) -> Unit)? = null,
    onEditingChange: (Boolean) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val theme = LocalThemeSpec.current
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val screen = LocalWindowInfo.current.containerSize
    val scope = rememberCoroutineScope()
    val notifications by LockNotifications.items.collectAsState()

    val fallbackPreset = if (theme.glass) BuiltinWallpaper.LIQUID_AZURE else BuiltinWallpaper.EXPRESSIVE_BLOOM
    val hasUserPhoto = LockWallpaper.hasFile(context) || CustomWallpaper.hasFile(context)
    val initialStore = remember {
        LockCollectionsStore.load(context, options, if (hasUserPhoto) null else fallbackPreset.name)
    }
    var collections by remember { mutableStateOf(initialStore.first) }
    var activeCollectionId by remember { mutableStateOf(initialStore.second) }

    var stage by remember { mutableStateOf(LockStage.VIEW) }
    var editingCollectionId by remember { mutableStateOf<String?>(null) }
    var draftOptions by remember { mutableStateOf(options) }
    var draftPreset by remember { mutableStateOf<BuiltinWallpaper?>(null) }
    var draftWallOverride by remember { mutableStateOf<ImageBitmap?>(null) }
    var editorBackStage by remember { mutableStateOf(LockStage.VIEW) }

    LaunchedEffect(Unit) {
        com.example.expressivelauncher.data.BadgeListenerService.ensureBound(context)
        // Сохраняем копию пользовательского фото в личный файл коллекции до любых правок пресетов
        val src = LockWallpaper.file(context).takeIf { it.exists() && it.length() > 0L }
            ?: CustomWallpaper.file(context).takeIf { it.exists() && it.length() > 0L }
        if (src != null) {
            val snapshotted = withContext(Dispatchers.IO) {
                LockCollectionsStore.ensurePhotoSnapshotted(context, collections, activeCollectionId, src)
            }
            if (snapshotted != collections) collections = snapshotted
        }
    }

    LaunchedEffect(stage) {
        onEditingChange(stage != LockStage.VIEW)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onEditingChange(false) }
    }

    if (onUnlock != null && stage != LockStage.VIEW) {
        BackHandler {
            stage = if (stage == LockStage.CUSTOMIZE) editorBackStage else LockStage.VIEW
        }
    }

    LaunchedEffect(LockWallpaper.version, screen) { LockWallpaper.load(context, screen) }
    LaunchedEffect(CustomWallpaper.version, screen) {
        if (CustomWallpaper.hasFile(context)) CustomWallpaper.load(context, screen)
    }
    val activeWall = LockWallpaper.image ?: CustomWallpaper.image ?: produceState<ImageBitmap?>(null, fallbackPreset) {
        value = withContext(Dispatchers.Default) { fallbackPreset.render(540, 1200).asImageBitmap() }
    }.value

    var lightTop by remember { mutableStateOf(false) }
    var lightBottom by remember { mutableStateOf(false) }
    val lightSurface = colors.surface.luminance() >= 0.5f
    LaunchedEffect(stage, lightTop, lightBottom, lightSurface, onUnlock != null) {
        if (onUnlock == null) return@LaunchedEffect
        val window = context.findActivity()?.window ?: return@LaunchedEffect
        val collectionsOpen = stage == LockStage.COLLECTIONS
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = if (collectionsOpen) lightSurface else lightTop
            isAppearanceLightNavigationBars = if (collectionsOpen) lightSurface else lightBottom
        }
    }
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            if (theme.glass) {
                val ease = CubicBezierEasing(0.18f, 0.86f, 0.28f, 1f)
                (fadeIn(tween(110)) + scaleIn(tween(185, easing = ease), initialScale = 0.965f)) togetherWith
                    (fadeOut(tween(105)) + scaleOut(tween(150, easing = ease), targetScale = 0.975f))
            } else {
                (fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.95f)) togetherWith
                    (fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.97f))
            }
        },
        label = "lockStage",
        modifier = modifier,
    ) { currentStage ->
        when (currentStage) {
            LockStage.VIEW -> LockScreenViewStage(
                onWallLight = { top, bottom ->
                    lightTop = top
                    lightBottom = bottom
                },
                options = options,
                wallImage = activeWall,
                notifications = notifications,
                accent = colors.primary,
                onUnlock = onUnlock,
                authenticating = authenticating,
                onLongPress = if (onUnlock != null && onUpdateOptions != null) {
                    {
                        haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                        stage = LockStage.COLLECTIONS
                    }
                } else null,
                onEditClock = if (onUnlock != null && onUpdateOptions != null) {
                    {
                        haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                        editingCollectionId = activeCollectionId
                        draftOptions = options
                        draftWallOverride = null
                        // Всегда начинаем редактирование с текущих реальных обоев (включая фото пользователя), не перетирая их пресетом
                        draftPreset = null
                        editorBackStage = LockStage.VIEW
                        stage = LockStage.CUSTOMIZE
                    }
                } else null,
            )
            LockStage.COLLECTIONS -> LockCollectionsStage(
                collections = collections,
                activeId = activeCollectionId,
                fallbackWall = activeWall,
                accent = colors.primary,
                onSelect = { entry ->
                    activeCollectionId = entry.id
                    onUpdateOptions?.invoke { cur -> entry.options.copy(enabled = cur.enabled) }
                    scope.launch {
                        // Защищаем все незафиксированные фото-коллекции перед перезаписью глобального LockWallpaper
                        val src = LockWallpaper.file(context).takeIf { it.exists() && it.length() > 0L }
                            ?: CustomWallpaper.file(context).takeIf { it.exists() && it.length() > 0L }
                        val safeList = withContext(Dispatchers.IO) {
                            LockCollectionsStore.ensurePhotoSnapshotted(context, collections, entry.id, src)
                        }
                        collections = safeList
                        LockCollectionsStore.save(context, safeList, entry.id)
                        val resolved = safeList.firstOrNull { it.id == entry.id } ?: entry
                        val photo = LockCollectionsStore.photoFile(context, resolved.photoFile)
                        val preset = resolved.presetName?.let { n -> BuiltinWallpaper.entries.firstOrNull { it.name == n } }
                        val saved = when {
                            photo != null -> LockWallpaper.saveFile(context, photo)
                            preset != null -> {
                                val bmp = withContext(Dispatchers.Default) { preset.render(1080, 2400) }
                                LockWallpaper.saveBitmap(context, bmp)
                            }
                            else -> false
                        }
                        if (saved) {
                            LockWallpaper.load(context, screen)
                            LockWallpaper.applyToSystemLock(context)
                        }
                        stage = LockStage.VIEW
                    }
                },
                onCustomize = { entry ->
                    editingCollectionId = entry.id
                    draftOptions = if (entry.id == activeCollectionId) options else entry.options
                    draftPreset = if (entry.id == activeCollectionId) null
                    else entry.presetName?.let { n -> BuiltinWallpaper.entries.firstOrNull { it.name == n } }
                    val photo = LockCollectionsStore.photoFile(context, entry.photoFile)
                    draftWallOverride = if (photo != null) {
                        CustomWallpaper.decode(photo, androidx.compose.ui.unit.IntSize(540, 1200))?.asImageBitmap()
                    } else null
                    editorBackStage = LockStage.COLLECTIONS
                    stage = LockStage.CUSTOMIZE
                },
                onDelete = { entry ->
                    if (collections.size > 1) {
                        LockCollectionsStore.deletePhoto(context, entry.photoFile)
                        val updated = collections.filterNot { it.id == entry.id }
                        val nextActive = if (activeCollectionId == entry.id) updated.first().id else activeCollectionId
                        collections = updated
                        activeCollectionId = nextActive
                        LockCollectionsStore.save(context, updated, nextActive)
                    }
                },
                onPlus = {
                    editingCollectionId = null
                    draftOptions = options.copy(
                        face = when {
                            theme.accentChrome -> LockClockFace.EXPRESSIVE
                            theme.glass -> LockClockFace.LIQUID
                            else -> options.face
                        },
                    )
                    draftWallOverride = null
                    val usedPresets = collections.mapNotNull { it.presetName }.toSet()
                    draftPreset = BuiltinWallpaper.entries.firstOrNull { it.name !in usedPresets }
                        ?: BuiltinWallpaper.entries[collections.size % BuiltinWallpaper.entries.size]
                    editorBackStage = LockStage.COLLECTIONS
                    stage = LockStage.CUSTOMIZE
                },
            )
            LockStage.CUSTOMIZE -> LockCustomizeStage(
                initial = draftOptions,
                initialPreset = draftPreset,
                currentWall = draftWallOverride ?: activeWall,
                accent = colors.primary,
                onCancel = { stage = editorBackStage },
                onDone = { updated, chosenPreset, pickedUri ->
                    onUpdateOptions?.invoke { cur -> updated.copy(enabled = cur.enabled) }
                    val appliedMsg = context.getString(R.string.wallpaper_applied)
                    scope.launch {
                        // Защищаем существующие фото-коллекции ДО записи нового LockWallpaper
                        val existingSrc = LockWallpaper.file(context).takeIf { it.exists() && it.length() > 0L }
                            ?: CustomWallpaper.file(context).takeIf { it.exists() && it.length() > 0L }
                        val protectedList = withContext(Dispatchers.IO) {
                            LockCollectionsStore.ensurePhotoSnapshotted(context, collections, activeCollectionId, existingSrc)
                        }
                        val savedPhotoName = if (pickedUri != null) {
                            withContext(Dispatchers.IO) { LockCollectionsStore.savePhotoForCollection(context, pickedUri) }
                        } else null
                        val savedWallpaper = when {
                            savedPhotoName != null -> {
                                val f = LockCollectionsStore.photoFile(context, savedPhotoName)
                                (f != null && LockWallpaper.saveFile(context, f)) ||
                                    (pickedUri != null && LockWallpaper.save(context, pickedUri))
                            }
                            pickedUri != null -> LockWallpaper.save(context, pickedUri)
                            chosenPreset != null -> {
                                val bmp = withContext(Dispatchers.Default) { chosenPreset.render(1080, 2400) }
                                LockWallpaper.saveBitmap(context, bmp)
                            }
                            else -> {
                                // Возврат на ранее выбранную коллекцию при редактировании неактивной коллекции
                                val targetItem = editingCollectionId?.let { id -> protectedList.firstOrNull { it.id == id } }
                                val targetPhoto = LockCollectionsStore.photoFile(context, targetItem?.photoFile)
                                if (editingCollectionId != null && editingCollectionId != activeCollectionId && targetPhoto != null) {
                                    LockWallpaper.saveFile(context, targetPhoto)
                                } else false
                            }
                        }
                        if (savedWallpaper) {
                            // Сразу декодируем новые обои ДО возврата на экран просмотра, чтобы смена была мгновенной
                            LockWallpaper.load(context, screen)
                            LockWallpaper.applyToSystemLock(context)
                            LauncherToast.show(appliedMsg)
                        }
                        // Обновляем существующую коллекцию или добавляем новую (по кнопке «+»)
                        val editId = editingCollectionId
                        if (editId == null) {
                            val newId = java.util.UUID.randomUUID().toString()
                            val newEntry = LockCollectionEntry(
                                id = newId,
                                title = "",
                                options = updated,
                                presetName = if (savedPhotoName == null) chosenPreset?.name else null,
                                photoFile = savedPhotoName,
                            )
                            val nextList = protectedList + newEntry
                            collections = nextList
                            activeCollectionId = newId
                            LockCollectionsStore.save(context, nextList, newId)
                        } else {
                            val nextList = protectedList.map { item ->
                                if (item.id != editId) item
                                else item.copy(
                                    options = updated,
                                    presetName = when {
                                        savedPhotoName != null -> null
                                        chosenPreset != null -> chosenPreset.name
                                        else -> item.presetName
                                    },
                                    // Сохраняем ссылку на фото пользователя, если пользователь выбрал пресет поверх —
                                    // удалять старый файл не будем (или оставляем его только если не выбран пресет)
                                    photoFile = when {
                                        savedPhotoName != null -> savedPhotoName
                                        chosenPreset != null -> null
                                        else -> item.photoFile
                                    },
                                )
                            }
                            collections = nextList
                            activeCollectionId = editId
                            LockCollectionsStore.save(context, nextList, editId)
                        }
                        stage = LockStage.VIEW
                    }
                },
            )
        }
    }
}

/**
 * Экран блокировки Apple HIG iOS 26:
 * - Крупные, взрослые типографические часы с GPU AGSL-преломлением Liquid Glass;
 * - Крупные дата, виджеты (Батарея, Будильник, Календарь, Сеть, Неделя) и угловые кнопки (62dp);
 * - Светлые стеклянные уведомления с шелковисто-плавной непрерывной анимацией разворачивания (без скачков!);
 * - Белое Liquid Glass меню «Убрать» / «Очистить» по удержанию (без чёрной простыни!);
 * - Кнопка отпечатка передаёт разблокировку Android, который размещает индикатор над датчиком.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun LockScreenViewStage(
    onWallLight: (Boolean, Boolean) -> Unit,
    options: LockScreenOptions,
    wallImage: ImageBitmap?,
    notifications: List<LockNotificationItem>,
    accent: Color,
    onUnlock: (() -> Unit)?,
    authenticating: Boolean,
    onLongPress: (() -> Unit)?,
    onEditClock: (() -> Unit)?,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    val unlock by rememberUpdatedState(onUnlock)
    val lockLiquid = rememberLiquidState()
    val wallpaperLayout = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val canLib = theme.glass && Build.VERSION.SDK_INT >= 33 && wallImage != null

    val (now, is24) = rememberTime(0)
    val sys24 = is24 || isSystem24Hour(context)
    val timePattern = lockClockTimePattern(sys24, options.face)
    val format = remember(timePattern) { SimpleDateFormat(timePattern, Locale.getDefault()) }
    val dateFormat = remember {
        SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEE d MMM"), Locale.getDefault())
    }
    val time = format.format(now)
    val widgetEntries = lockWidgetEntries(now, sys24, options)
    val hasAnyWidget = widgetEntries.isNotEmpty()

    // Чёткая и кремово-размытая копии обоев (сила размытия берётся из настроек «Сила размытия»).
    val settings = LocalSettings.current
    val fx = LocalFx.current
    val blurKey = if (theme.accentChrome && !fx.lite) (settings.blurStrength * 4f).roundToInt().coerceAtLeast(3) else 0
    val wallSample = rememberLockSample(wallImage, blurKey / 4f)
    val sharpWall = wallSample?.sharp ?: wallImage?.asAndroidBitmap()
    val blurredWall = wallSample?.blurred
    val blurredWallImg = wallSample?.blurredImage
    val lightNotifWall = wallSample?.isLight ?: LockWallpaper.light
    val topWallLight = wallSample?.topIsLight ?: LockWallpaper.light
    LaunchedEffect(topWallLight, lightNotifWall) { onWallLight(topWallLight, lightNotifWall) }

    var dragY by remember { mutableFloatStateOf(0f) }
    var lockDragging by remember { mutableStateOf(false) }
    val dragOffset by animateFloatAsState(
        dragY,
        if (lockDragging) snap() else if (theme.glass) spring(0.9f, 750f) else motion.fastSpatialSpec(),
        label = "lockSwipe",
    )
    var torchOn by remember { mutableStateOf(false) }

    var notifExpanded by remember { mutableStateOf(false) }
    var notifDragging by remember { mutableStateOf(false) }
    var notifDragProgress by remember { mutableStateOf<Float?>(null) }
    var notifHidden by remember { mutableStateOf(false) }
    var actionNotif by remember { mutableStateOf<LockNotificationItem?>(null) }
    val expandAnim = remember { Animatable(0f) }
    val expandProgress = { (notifDragProgress ?: expandAnim.value).coerceIn(0f, 1f) }
    val showWidgets by remember { derivedStateOf { expandProgress() < LOCK_WIDGET_HIDE_PROGRESS } }
    var wakeCount by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.DisposableEffect(context, onUnlock != null) {
        if (onUnlock == null) return@DisposableEffect onDispose { }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                notifHidden = false
                notifExpanded = false
                notifDragging = false
                notifDragProgress = 0f
                actionNotif = null
                wakeCount++
                com.example.expressivelauncher.data.BadgeListenerService.ensureBound(context)
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            context, receiver, android.content.IntentFilter(Intent.ACTION_SCREEN_ON),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(notifications.firstOrNull()?.key) {
        if (notifications.isNotEmpty()) notifHidden = false
        else {
            notifExpanded = false
            notifDragging = false
            actionNotif = null
        }
    }

    LaunchedEffect(notifExpanded, notifications.isEmpty(), notifHidden, notifDragging, wakeCount) {
        if (notifDragging) return@LaunchedEffect
        notifDragProgress?.let { progress ->
            expandAnim.snapTo(progress)
            notifDragProgress = null
        }
        val target = if (notifExpanded && notifications.isNotEmpty() && !notifHidden) 1f else 0f
        expandAnim.animateTo(
            targetValue = target,
            animationSpec = if (theme.glass) {
                spring(dampingRatio = 0.88f, stiffness = 360f)
            } else {
                motion.defaultSpatialSpec()
            },
        )
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF141620))
            .then(
                if (onLongPress != null) Modifier.combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (notifExpanded) {
                            notifExpanded = false
                        }
                    },
                    onLongClick = onLongPress,
                ) else Modifier
            )
            .then(
                if (onUnlock != null) Modifier.pointerInput(notifications.isNotEmpty(), notifHidden, options.unlockStyle) {
                    detectVerticalDragGestures(
                        onDragStart = { lockDragging = true; dragY = 0f },
                        onDragEnd = {
                            lockDragging = false
                            if (dragY < -84.dp.toPx()) {
                                if (options.unlockStyle.hasButton && notifHidden && notifications.isNotEmpty()) {
                                    notifHidden = false
                                    notifExpanded = false
                                } else {
                                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                    unlock?.invoke()
                                }
                            }
                            dragY = 0f
                        },
                        onDragCancel = { lockDragging = false; dragY = 0f },
                        onVerticalDrag = { change, drag ->
                            change.consume()
                            dragY = (dragY + drag).coerceIn(-220.dp.toPx(), 16.dp.toPx())
                        },
                    )
                } else Modifier
            ),
    ) {
        val compact = maxHeight < 460.dp
        val containerW = maxWidth.value
        val containerH = maxHeight.value
        val clockWidthDp = (containerW - if (compact) 28f else 36f).coerceAtLeast(0f)
        val hasUnlock = options.unlockStyle.hasButton
        val fpOffset = if (compact || !hasUnlock) 0f else options.fingerprintOffsetY.coerceIn(0f, minOf(160f, containerH * 0.18f))
        val unlockSpace = if (!hasUnlock) 0f else if (compact) 52f else 72f * options.fingerprintSize.coerceIn(0.6f, 1.6f) + fpOffset

        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { wallpaperLayout.value = it }
                .then(if (canLib) Modifier.liquefiable(lockLiquid) else Modifier),
        ) {
            if (wallImage != null) {
                Image(wallImage, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            if (!theme.glass && blurredWallImg != null && settings.blurBackground && fx.blur && settings.blurStrength > 0f) {
                // В Material 3 Expressive фон плавно размывается при раскрытии уведомлений
                Image(
                    blurredWallImg,
                    null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = expandProgress().coerceIn(0f, 1f) },
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = if (topWallLight) 0.02f else 0.14f),
                            0.28f to Color.Transparent,
                            0.74f to Color.Transparent,
                            1f to Color.Black.copy(alpha = if (theme.glass) 0.34f else 0.22f),
                        ),
                    ),
            )
        }

        CompositionLocalProvider(
            LocalWallLiquid provides (if (canLib) lockLiquid else LocalWallLiquid.current),
            LocalBackdrop provides null,
            LocalLockBlurredWall provides blurredWall,
        ) {
            val swipeAlpha = (1f + dragOffset / 600f).coerceIn(0.45f, 1f)
            val tiltState = rememberLockTilt(
                active = onUnlock != null && !compact && canLib && !topWallLight &&
                    (options.face == LockClockFace.LIQUID || options.face == LockClockFace.SOFT),
            )
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .then(if (onUnlock != null) Modifier.safeDrawingPadding() else Modifier)
                    .graphicsLayer {
                        translationY = dragOffset * 0.45f
                        alpha = swipeAlpha
                    }
                    .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 10.dp else 14.dp),
            ) {
                // Здесь системные отступы уже вычтены. Оставляем место под заголовок,
                // две строки уведомления, края стопки и нижние кнопки при любом масштабе часов.
                val clockLimit = lockClockRoom(
                    available = maxHeight.value,
                    unlockSpace = unlockSpace,
                    fontScale = LocalDensity.current.fontScale,
                    widgets = widgetEntries.size,
                    notifications = !notifHidden && notifications.isNotEmpty(),
                    compact = compact,
                )
                Column(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).fillMaxWidth()) {
                        val expressiveOnWall = remember(accent, topWallLight) {
                            val seed = Hct.fromInt(accent.toArgb())
                            val c = seed.chroma.coerceAtMost(24.0)
                            Color(Hct.from(seed.hue, if (topWallLight) c * 0.55 else c * 0.22, if (topWallLight) 16.0 else 95.0).toInt())
                        }
                        val headerInk = if (theme.glass && !topWallLight) Color.White.copy(alpha = 0.96f) else expressiveOnWall
                        val headerShadow = if (!topWallLight) {
                            Shadow(Color.Black.copy(alpha = 0.34f), Offset(0f, 1.5f), 5f)
                        } else null
                        val dateText = dateFormat.format(now).replaceFirstChar { it.uppercase() }
                        val pixelBlockBelow = !theme.glass && options.face == LockClockFace.BOLD

                        @Composable
                        fun PixelAtAGlanceRow(centered: Boolean, modifier: Modifier = Modifier) {
                            val textStyle = (if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium).copy(
                                fontWeight = FontWeight.Medium,
                                shadow = headerShadow,
                            )
                            val iconSz = if (compact) 13.dp else 17.dp
                            Column(
                                horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = modifier.fillMaxWidth(),
                            ) {
                                if (options.date) {
                                    Text(dateText, color = headerInk, style = textStyle)
                                }
                                if (showWidgets && widgetEntries.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(
                                            if (compact) 8.dp else 12.dp,
                                            if (centered) Alignment.CenterHorizontally else Alignment.Start,
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth().collapseLockWidgets(expandProgress),
                                    ) {
                                        widgetEntries.forEach { (ic, lbl) ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(ic, null, tint = headerInk.copy(alpha = 0.90f), modifier = Modifier.size(iconSz))
                                                Text(lbl, color = headerInk.copy(alpha = 0.94f), style = textStyle)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!theme.glass) {
                            // Вёрстка Google Pixel Android 15/16 M3 Expressive:
                            // - Для Expressive (20/28) и Serif (19/36): лёгкая строка At a Glance сверху слева;
                            // - Для Bold Block (15/43): дата и At a Glance по центру прямо под часами;
                            // - Крупные скульптурные 2-строчные часы в визуальном центре верхней половины экрана.
                            Column(
                                Modifier
                                    .padding(top = if (compact) 4.dp else 8.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (!pixelBlockBelow && (options.date || (hasAnyWidget && showWidgets))) {
                                    PixelAtAGlanceRow(
                                        centered = false,
                                        modifier = Modifier.padding(
                                            start = if (compact) 2.dp else 6.dp,
                                            end = if (compact) 2.dp else 6.dp,
                                        ),
                                    )
                                }
                                val topBreathing = when {
                                    compact -> if (pixelBlockBelow) 14.dp else 12.dp
                                    notifications.isNotEmpty() && !notifHidden -> if (pixelBlockBelow) 18.dp else 14.dp
                                    pixelBlockBelow -> 56.dp
                                    options.face == LockClockFace.SERIF -> 32.dp
                                    else -> 48.dp
                                }
                                Spacer(Modifier.height(topBreathing))

                                LockClockDisplay(
                                    time = time,
                                    options = options,
                                    compact = compact,
                                    maxWidthDp = clockWidthDp,
                                    maxHeightDp = containerH,
                                    heightLimitDp = clockLimit,
                                    accent = accent,
                                    wallpaper = wallImage,
                                    wallpaperLayout = wallpaperLayout,
                                    lightWall = topWallLight,
                                    compressProgress = expandProgress,
                                    tilt = { tiltState.value },
                                    modifier = Modifier
                                        .then(
                                            if (onEditClock != null) {
                                                Modifier.combinedClickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onLongClickLabel = stringResource(R.string.lock_customize_btn),
                                                    onLongClick = onEditClock,
                                                    onClick = { notifExpanded = false },
                                                )
                                            } else Modifier
                                        ),
                                )

                                if (pixelBlockBelow && (options.date || (hasAnyWidget && showWidgets))) {
                                    PixelAtAGlanceRow(
                                        centered = true,
                                        modifier = Modifier.padding(top = if (compact) 8.dp else 18.dp),
                                    )
                                }
                            }
                        } else {
                            Column(
                                Modifier
                                    .padding(top = if (compact) 4.dp else 14.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val batteryHeader = !options.date && widgetEntries.singleOrNull()?.first == Icons.Rounded.BatteryFull
                                if (options.date || batteryHeader) {
                                    Text(
                                        if (batteryHeader) widgetEntries.first().second else dateText,
                                        color = headerInk,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = if (compact) 14.sp else 22.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            shadow = headerShadow,
                                        ),
                                    )
                                    Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                                }

                                LockClockDisplay(
                                    time = time,
                                    options = options,
                                    compact = compact,
                                    maxWidthDp = clockWidthDp,
                                    maxHeightDp = containerH,
                                    heightLimitDp = clockLimit,
                                    accent = accent,
                                    wallpaper = wallImage,
                                    wallpaperLayout = wallpaperLayout,
                                    lightWall = topWallLight,
                                    compressProgress = expandProgress,
                                    tilt = { tiltState.value },
                                    modifier = Modifier
                                        .then(
                                            if (onEditClock != null) {
                                                Modifier.combinedClickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onLongClickLabel = stringResource(R.string.lock_customize_btn),
                                                    onLongClick = onEditClock,
                                                    onClick = { notifExpanded = false },
                                                )
                                            } else Modifier
                                        ),
                                )

                                if (hasAnyWidget && showWidgets && !batteryHeader) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .collapseLockWidgets(expandProgress)
                                            .padding(top = if (compact) 6.dp else 12.dp),
                                    ) {
                                        val ink = if (wallSample?.widgetsOnLight ?: lightNotifWall) Color(0xFF171417) else Color.White
                                        widgetEntries.forEach { (ic, lbl) -> LockWidgetLine(ic, lbl, compact, ink) }
                                    }
                                }
                            }
                        }

                        // Настраиваемое положение уведомлений: от 0f (сразу после виджетов) до 1f (внизу экрана);
                        // при раскрытии стопки плавно поднимается к верху, мягкое затухание граней делает сам LockNotificationStack
                        val notifPos = options.notificationsPosition.coerceIn(0f, 1f)
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            if (!compact && notifications.isNotEmpty()) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .layout { measurable, constraints ->
                                            val child = measurable.measure(constraints.copy(minHeight = 0))
                                            val freeY = (constraints.maxHeight - child.height).coerceAtLeast(0)
                                            val frac = notifPos * (1f - expandProgress())
                                            layout(constraints.maxWidth, constraints.maxHeight) {
                                                child.placeRelative(0, (freeY * frac).roundToInt())
                                            }
                                        },
                                ) {
                                    LockNotificationVisibility(visible = !notifHidden) {
                                        LockNotificationStack(
                                            notifications = notifications,
                                            expanded = notifExpanded,
                                            expandProgress = expandProgress,
                                            sharpWall = sharpWall,
                                            lightWall = lightNotifWall,
                                            onExpand = {
                                                notifDragging = false
                                                notifExpanded = true
                                            },
                                            onCollapse = {
                                                notifDragging = false
                                                notifExpanded = false
                                            },
                                            onDragExpand = { p ->
                                                notifDragging = true
                                                notifDragProgress = p
                                            },
                                            onDragSettle = { shouldExpand ->
                                                notifDragging = false
                                                notifExpanded = shouldExpand
                                            },
                                            onHideDown = {
                                                haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                                                notifDragging = false
                                                notifExpanded = false
                                                notifHidden = true
                                            },
                                            onOpen = { item ->
                                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                                runCatching { item.contentIntent?.send() }
                                                unlock?.invoke()
                                            },
                                            onLongPressItem = { item ->
                                                haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                                                actionNotif = item
                                            },
                                            onSwipeDismiss = { key ->
                                                haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                                                LockNotifications.dismiss(key)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                    }

                    Column(
                        Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                    ) {
                        if (hasUnlock) {
                            // Реальное место в вёрстке вместо отрицательного offset: уведомления сверху никогда не залезут на замок/отпечаток!
                            LockUnlockControl(
                                style = options.unlockStyle,
                                showShape = options.unlockShape,
                                compact = compact,
                                interactive = onUnlock != null && !authenticating,
                                sizeScale = options.fingerprintSize,
                                onUnlock = { unlock?.invoke() },
                                modifier = Modifier
                                    .zIndex(3f)
                                    .graphicsLayer {
                                        if (authenticating && options.unlockStyle == LockUnlockStyle.FINGERPRINT) alpha = 0f
                                    },
                            )
                            if (fpOffset > 1f) {
                                Spacer(Modifier.height(fpOffset.dp))
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = if (compact) 4.dp else if (theme.glass) 22.dp else 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val btnSize = lockShortcutSize(compact, theme.glass)
                            if (options.leftShortcut != LockShortcut.NONE) {
                                LockGlassQuickButton(
                                    icon = options.leftShortcut.icon(),
                                    contentDescription = stringResource(options.leftShortcut.labelRes()),
                                    active = options.leftShortcut == LockShortcut.FLASHLIGHT && torchOn,
                                    compact = compact,
                                    onClick = {
                                        if (onUnlock == null) return@LockGlassQuickButton
                                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                        executeLockShortcut(options.leftShortcut, context, scope, torchOn, { torchOn = it }) { unlock?.invoke() }
                                    },
                                )
                            } else {
                                Spacer(Modifier.size(btnSize))
                            }

                            val showBottomHint = !compact && notifHidden && notifications.isNotEmpty()
                            Box(
                                Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (showBottomHint) {
                                    val hintColor = when {
                                        theme.glass -> Color.White.copy(alpha = 0.80f)
                                        lightNotifWall -> Color(0xFF1B1B1F).copy(alpha = 0.84f)
                                        else -> Color.White.copy(alpha = 0.90f)
                                    }
                                    val hintShadow = if (!theme.glass && !lightNotifWall) {
                                        Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 1.5f), 4f)
                                    } else null
                                    Text(
                                        stringResource(R.string.lock_notifications_show),
                                        color = hintColor,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium.copy(shadow = hintShadow),
                                        modifier = Modifier.clickable { notifHidden = false },
                                    )
                                }
                            }

                            if (options.rightShortcut != LockShortcut.NONE) {
                                LockGlassQuickButton(
                                    icon = options.rightShortcut.icon(),
                                    contentDescription = stringResource(options.rightShortcut.labelRes()),
                                    active = options.rightShortcut == LockShortcut.FLASHLIGHT && torchOn,
                                    compact = compact,
                                    onClick = {
                                        if (onUnlock == null) return@LockGlassQuickButton
                                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                        executeLockShortcut(options.rightShortcut, context, scope, torchOn, { torchOn = it }) { unlock?.invoke() }
                                    },
                                )
                            } else {
                                Spacer(Modifier.size(btnSize))
                            }
                        }
                    }
                }

                // ---------- Контекстное меню по удержанию уведомления ----------
                AnimatedVisibility(
                    visible = actionNotif != null,
                    enter = if (theme.glass) {
                        fadeIn(tween(180)) + scaleIn(spring(0.84f, 400f), initialScale = 0.90f)
                    } else {
                        fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.90f)
                    },
                    exit = if (theme.glass) {
                        fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.92f)
                    } else {
                        fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.92f)
                    },
                    modifier = Modifier.fillMaxSize().zIndex(5f),
                ) {
                    val target = actionNotif ?: return@AnimatedVisibility
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { actionNotif = null },
                        contentAlignment = Alignment.Center,
                    ) {
                        val menuShape = if (theme.glass) RoundedCornerShape(28.dp) else MaterialTheme.shapes.extraLarge
                        val dark = com.example.expressivelauncher.ui.theme.isDarkFor(settings)
                        val ink = if (theme.glass) {
                            if (dark) Color.White else Color(0xFF1C1C1E)
                        } else cs.onSurface
                        val menuBg = if (theme.glass) {
                            if (dark) LiquidDarkMenuColor else Color(0xFFF6F7FB)
                        } else cs.surfaceContainerHigh
                        val danger = if (theme.glass) {
                            if (dark) Color(0xFFFF6961) else Color(0xFFFF3B30)
                        } else cs.error
                        val menuContent: @Composable () -> Unit = {
                            Column(Modifier.padding(vertical = 8.dp, horizontal = 6.dp)) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .then(if (theme.glass) Modifier.liquidPress(subtle = true) else Modifier)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = if (theme.glass) null else ripple(),
                                        ) {
                                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                            LockNotifications.dismiss(target.key)
                                            actionNotif = null
                                        }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, null, tint = ink, modifier = Modifier.size(20.dp))
                                    Text(
                                        stringResource(R.string.lock_notifications_remove),
                                        color = ink,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.6.dp).background(if (theme.glass) ink.copy(alpha = 0.12f) else cs.outlineVariant))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .then(if (theme.glass) Modifier.liquidPress(subtle = true) else Modifier)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = if (theme.glass) null else ripple(),
                                        ) {
                                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                            LockNotifications.clearAll()
                                            actionNotif = null
                                        }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, null, tint = danger, modifier = Modifier.size(20.dp))
                                    Text(
                                        stringResource(R.string.lock_notifications_clear),
                                        color = danger,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                        if (theme.glass) {
                            LiquidSurface(
                                shape = menuShape,
                                color = menuBg,
                                alpha = 0.66f,
                                frosted = true,
                                tintAlphaOverride = 0.82f,
                                shadow = true,
                                contentColor = ink,
                                modifier = Modifier.width(248.dp).liquidPress(draggablePanel = true),
                            ) { menuContent() }
                        } else {
                            Surface(
                                shape = menuShape,
                                color = menuBg,
                                contentColor = ink,
                                shadowElevation = 6.dp,
                                modifier = Modifier.width(248.dp),
                            ) { menuContent() }
                        }
                    }
                }
            }
        }
    }
}

private const val LOCK_WIDGET_HIDE_PROGRESS = 0.25f

private fun Modifier.collapseLockWidgets(progress: () -> Float): Modifier = clipToBounds()
    .layout { measurable, constraints ->
        val widgets = measurable.measure(constraints)
        val fraction = (1f - progress() / LOCK_WIDGET_HIDE_PROGRESS).coerceIn(0f, 1f)
        val height = constraints.constrainHeight((widgets.height * fraction).roundToInt())
        layout(widgets.width, height) { widgets.placeRelative(0, 0) }
    }
    .graphicsLayer { alpha = (1f - progress() / LOCK_WIDGET_HIDE_PROGRESS).coerceIn(0f, 1f) }

@Composable
private fun lockWidgetEntries(now: Date, sys24: Boolean, options: LockScreenOptions): List<Pair<ImageVector, String>> {
    val context = LocalContext.current
    val theme = LocalThemeSpec.current
    val alarmFormat = remember(sys24) {
        SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), if (sys24) "EEE Hm" else "EEE hm"), Locale.getDefault())
    }
    val calDayFormat = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    val battery = remember(now, options.battery) {
        if (options.battery) context.getSystemService(BatteryManager::class.java)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }
        else null
    }
    val alarm = remember(now, options.alarm) {
        if (options.alarm) context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime
        else null
    }
    val wifiOn = remember(now, options.network) {
        if (!options.network) false
        else runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }.getOrDefault(false)
    }
    val weekNum = remember(now, options.weekInfo) {
        Calendar.getInstance().apply { this.time = now }.get(Calendar.WEEK_OF_YEAR)
    }

    return buildList {
        if (alarm != null) add(Icons.Rounded.Alarm to alarmFormat.format(Date(alarm)))
        if (battery != null) add(Icons.Rounded.BatteryFull to stringResource(R.string.lock_percent, battery))
        // Не дублируем календарную дату, если дата уже показана в этой же строке At a Glance
        if (options.calendar && (!options.date || theme.glass)) {
            add(Icons.Rounded.CalendarToday to calDayFormat.format(now))
        }
        if (options.network) add(
            (if (wifiOn) Icons.Rounded.Wifi else Icons.Rounded.WifiOff) to
                stringResource(if (wifiOn) R.string.lock_widget_wifi_on else R.string.lock_widget_offline),
        )
        if (options.weekInfo) add(Icons.Rounded.CalendarMonth to stringResource(R.string.lock_widget_week_fmt, weekNum))
    }
}

@Composable
private fun LockWidgetLine(icon: ImageVector, label: String, compact: Boolean, ink: Color) {
    Row(
        Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(if (compact) 14.dp else 19.dp))
        Text(
            label,
            color = ink,
            style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium).copy(
                shadow = if (ink == Color.White) Shadow(Color.Black.copy(alpha = 0.48f), Offset(0f, 1f), 5f) else null,
            ),
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun LockShortcut.icon(): ImageVector = when (this) {
    LockShortcut.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    LockShortcut.CAMERA -> Icons.Rounded.CameraAlt
    LockShortcut.CALCULATOR -> Icons.Rounded.Calculate
    LockShortcut.CLOCK -> Icons.Rounded.Schedule
    LockShortcut.SETTINGS -> Icons.Rounded.Settings
    LockShortcut.NONE -> Icons.Rounded.Block
}

private fun LockShortcut.labelRes(): Int = when (this) {
    LockShortcut.FLASHLIGHT -> R.string.lock_flashlight
    LockShortcut.CAMERA -> R.string.lock_camera
    LockShortcut.CALCULATOR -> R.string.lock_shortcut_calculator
    LockShortcut.CLOCK -> R.string.lock_shortcut_clock
    LockShortcut.SETTINGS -> R.string.lock_shortcut_settings
    LockShortcut.NONE -> R.string.lock_shortcut_none
}

private fun LockClockFace.labelRes(): Int = when (this) {
    LockClockFace.LIQUID -> R.string.lock_face_liquid
    LockClockFace.EXPRESSIVE -> R.string.lock_face_expressive
    LockClockFace.SOFT -> R.string.lock_face_soft
    LockClockFace.BOLD -> R.string.lock_face_bold
    LockClockFace.SERIF -> R.string.lock_face_serif
    LockClockFace.MONO -> R.string.lock_face_mono
    LockClockFace.STACKED -> R.string.lock_face_stacked
    LockClockFace.OUTLINE -> R.string.lock_face_outline
}

private fun executeLockShortcut(
    shortcut: LockShortcut,
    context: Context,
    scope: CoroutineScope,
    torchOn: Boolean,
    onTorchChange: (Boolean) -> Unit,
    onUnlock: () -> Unit,
) {
    when (shortcut) {
        LockShortcut.NONE -> Unit
        LockShortcut.FLASHLIGHT -> scope.launch(Dispatchers.Default) {
            runCatching {
                val cm = context.getSystemService(CameraManager::class.java)
                val camId = cm.cameraIdList.firstOrNull { id ->
                    cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
                if (camId != null) {
                    val next = !torchOn
                    cm.setTorchMode(camId, next)
                    onTorchChange(next)
                }
            }
        }
        LockShortcut.CAMERA -> {
            runCatching {
                context.startActivity(
                    Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
        LockShortcut.CALCULATOR -> {
            val calcPkgs = listOf(
                "com.google.android.calculator",
                "com.android.calculator2",
                "com.miui.calculator",
                "com.sec.android.app.popupcalculator",
                "com.oneplus.calculator",
            )
            val launched = runCatching {
                val sel = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(sel)
            }.isSuccess || calcPkgs.any { pkg ->
                runCatching {
                    val i = context.packageManager.getLaunchIntentForPackage(pkg) ?: return@runCatching false
                    context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    true
                }.getOrDefault(false)
            }
            if (launched) onUnlock()
        }
        LockShortcut.CLOCK -> {
            val clockPkgs = listOf("com.google.android.deskclock", "com.android.deskclock", "com.miui.deskclock", "com.sec.android.app.clockpackage")
            val launched = runCatching {
                context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess || clockPkgs.any { pkg ->
                runCatching {
                    val i = context.packageManager.getLaunchIntentForPackage(pkg) ?: return@runCatching false
                    context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    true
                }.getOrDefault(false)
            }
            if (launched) onUnlock()
        }
        LockShortcut.SETTINGS -> {
            runCatching {
                context.startActivity(Intent(AndroidSettings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            onUnlock()
        }
    }
}

/**
 * Карусель «КОЛЛЕКЦИИ» по зажатию экрана блокировки:
 * - Показывает сохранённые экраны пользователя (изначально 1, по «+» добавляются новые);
 * - Полностью адаптирована под Liquid Glass, Material 3 Expressive и Material You Lite.
 */
@Composable
private fun LockCollectionsStage(
    collections: List<LockCollectionEntry>,
    activeId: String,
    fallbackWall: ImageBitmap?,
    accent: Color,
    onSelect: (LockCollectionEntry) -> Unit,
    onCustomize: (LockCollectionEntry) -> Unit,
    onDelete: (LockCollectionEntry) -> Unit,
    onPlus: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val initialPage = collections.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage) { collections.size.coerceAtLeast(1) }
    val (now, is24) = rememberTime(0)
    val sys24 = is24 || isSystem24Hour(context)
    val time = remember(now, sys24, theme.glass) {
        val pat = if (sys24) "HH:mm" else if (theme.glass) "h:mm" else "hh:mm"
        SimpleDateFormat(pat, Locale.getDefault()).format(now)
    }
    val dateStr = remember(now) {
        SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEE d MMM"), Locale.getDefault()).format(now)
    }
    val screenBg = cs.surface
    val titleColor = cs.onSurface
    val cardCorner = theme.uniformCorner ?: 38.dp

    Column(
        Modifier
            .fillMaxSize()
            .background(screenBg)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val rawTitle = stringResource(R.string.lock_collections_title)
        val displayTitle = if (theme.glass) rawTitle else rawTitle.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
        Text(
            displayTitle,
            color = titleColor,
            style = if (theme.glass) MaterialTheme.typography.labelLarge else MaterialTheme.typography.headlineSmallEmphasized,
            fontWeight = if (theme.glass) FontWeight.Bold else null,
            letterSpacing = if (theme.glass) 1.2.sp else 0.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
        )

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 42.dp),
            pageSpacing = 18.dp,
        ) { page ->
            val entry = collections.getOrNull(page) ?: return@HorizontalPager
            val preset = entry.presetName?.let { n -> BuiltinWallpaper.entries.firstOrNull { it.name == n } }
            val bmp by produceState<ImageBitmap?>(fallbackWall, entry.id, entry.presetName, entry.photoFile) {
                value = withContext(Dispatchers.IO) {
                    val photo = LockCollectionsStore.photoFile(context, entry.photoFile)
                    when {
                        photo != null -> CustomWallpaper.decode(photo, androidx.compose.ui.unit.IntSize(540, 1200))?.asImageBitmap()
                        preset != null -> preset.render(540, 1200).asImageBitmap()
                        else -> fallbackWall
                    }
                }
            }
            val lightPhoto by produceState(false, bmp) {
                val image = bmp ?: return@produceState
                value = withContext(Dispatchers.Default) {
                    prepareSharpLockWall(image.asAndroidBitmap(), 0f)?.topIsLight == true
                }
            }
            val cardShape = RoundedCornerShape(cardCorner)
            val wallpaperLayout = remember { mutableStateOf<LayoutCoordinates?>(null) }
            val isActive = entry.id == activeId
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { wallpaperLayout.value = it }
                    .clip(cardShape)
                    .background(if (theme.glass) Color(0xFF1C1C1E) else cs.surfaceContainerHigh)
                    .then(
                        when {
                            theme.glass -> Modifier.cornerGlints(cardShape, if (isActive) 1.0f else 0.65f)
                            isActive -> Modifier.border(3.dp, cs.primary, cardShape)
                            else -> Modifier.border(1.dp, cs.outlineVariant.copy(alpha = 0.6f), cardShape)
                        }
                    )
                    .clickable {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        onSelect(entry)
                    },
            ) {
                bmp?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                Column(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp, start = 14.dp, end = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (entry.options.date) {
                        Text(
                            dateStr.replaceFirstChar { it.uppercase() },
                            color = if (lightPhoto) Color(0xFF171417) else Color.White,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 5f),
                            ),
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    LockClockDisplay(
                        time = time,
                        options = entry.options,
                        compact = true,
                        maxWidthDp = 240f,
                        maxHeightDp = 420f,
                        accent = accent,
                        wallpaper = bmp,
                        lightWall = lightPhoto,
                        wallpaperLayout = wallpaperLayout,
                    )
                }

                if (collections.size > 1) {
                    val delBg = if (theme.glass) Color.Black.copy(alpha = 0.45f) else cs.errorContainer
                    val delFg = if (theme.glass) Color.White else cs.onErrorContainer
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(delBg)
                            .clickable {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                onDelete(entry)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = delFg, modifier = Modifier.size(18.dp))
                    }
                }

                val badgeBg = when {
                    theme.glass -> Color.White.copy(alpha = 0.20f)
                    isActive -> cs.secondaryContainer
                    else -> cs.surfaceContainerHigh.copy(alpha = 0.94f)
                }
                val badgeFg = when {
                    theme.glass -> Color.White
                    isActive -> cs.onSecondaryContainer
                    else -> cs.onSurface
                }
                val labelText = preset?.let { stringResource(it.titleRes) }
                    ?: if (entry.photoFile != null) stringResource(R.string.wallpaper_studio_photo)
                    else stringResource(entry.options.face.labelRes())
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 22.dp)
                        .clip(CircleShape)
                        .background(badgeBg)
                        .then(if (theme.glass) Modifier.cornerGlints(CircleShape, 0.85f) else Modifier)
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(if (isActive) Icons.Rounded.Check else Icons.Rounded.Link, null, tint = badgeFg, modifier = Modifier.size(15.dp))
                    Text(labelText, color = badgeFg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        val motion = MaterialTheme.motionScheme
        Row(
            Modifier.padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(collections.size) { i ->
                val sel = i == pagerState.currentPage
                val dotColor = if (theme.glass) titleColor.copy(alpha = if (sel) 0.95f else 0.30f)
                else if (sel) cs.primary else cs.outlineVariant
                val dotW by animateDpAsState(
                    if (sel && !theme.glass) 22.dp else 7.dp,
                    if (theme.glass) snap() else motion.fastSpatialSpec(),
                    label = "lockCollDot",
                )
                Box(
                    Modifier
                        .height(7.dp)
                        .width(dotW)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
        ) {
            val curEntry = collections.getOrNull(pagerState.currentPage) ?: collections.firstOrNull()
            if (theme.glass) {
                val customizeShape = CircleShape
                val plusShape = CircleShape
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .width(196.dp)
                        .height(48.dp)
                        .liquidPress()
                        .clip(customizeShape)
                        .background(cs.surfaceContainerHighest)
                        .cornerGlints(customizeShape, 0.95f)
                        .clickable {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            curEntry?.let(onCustomize)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.lock_customize_btn),
                        color = titleColor,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .size(52.dp)
                        .liquidPress()
                        .clip(plusShape)
                        .background(cs.surfaceContainerHighest)
                        .cornerGlints(plusShape, 0.95f)
                        .clickable {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onPlus()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = titleColor, modifier = Modifier.size(24.dp))
                }
            } else {
                Button(
                    onClick = {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        curEntry?.let(onCustomize)
                    },
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(204.dp)
                        .height(ButtonDefaults.MediumContainerHeight),
                ) {
                    Text(
                        stringResource(R.string.lock_customize_btn),
                        style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                    )
                }

                FloatingActionButton(
                    onClick = {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        onPlus()
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    Icon(Icons.Rounded.Add, stringResource(R.string.lock_collections_title))
                }
            }
        }
    }
}

/**
 * Интерактивный редактор экрана блокировки iOS 26:
 * - Красивая светлая стеклянная панель виджетов + белая Liquid Glass шторка выбора из 5 виджетов;
 * - Белая Liquid Glass шторка выбора угловых кнопок (без чёрной простыни!).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockCustomizeStage(
    initial: LockScreenOptions,
    initialPreset: BuiltinWallpaper?,
    currentWall: ImageBitmap?,
    accent: Color,
    onCancel: () -> Unit,
    onDone: (LockScreenOptions, BuiltinWallpaper?, android.net.Uri?) -> Unit,
) {
    val haptics = LocalHaptics.current
    var draft by remember { mutableStateOf(initial) }
    val presets = BuiltinWallpaper.entries
    var presetIndex by remember { mutableStateOf(presets.indexOf(initialPreset)) }
    var pickedUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var editingSlot by remember { mutableStateOf<EditingShortcutSlot?>(null) }
    var editingWidgets by remember { mutableStateOf(false) }
    var showFaceBadge by remember { mutableStateOf(false) }

    LaunchedEffect(draft.face) {
        if (showFaceBadge) {
            delay(1400)
            showFaceBadge = false
        }
    }
    var editingClock by remember { mutableStateOf(false) }
    var editingColor by remember { mutableStateOf(false) }
    var editingFingerprint by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val handlePhoto: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) {
            pickedUri = uri
            presetIndex = -1
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), handlePhoto)
    val fallbackPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), handlePhoto)
    val getContentPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), handlePhoto)
    val launchPickerNow = {
        val launched = runCatching {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            true
        }.getOrElse { false }
        if (!launched) {
            val openOk = runCatching { fallbackPicker.launch(arrayOf("image/*")); true }.getOrElse { false }
            if (!openOk) runCatching { getContentPicker.launch("image/*") }
        }
        Unit
    }
    val openPhoto = {
        val km = context.getSystemService(android.app.KeyguardManager::class.java)
        val act = context.findActivity()
        if (km != null && km.isKeyguardLocked && act != null) {
            // На реальном заблокированном экране Android не открывает галерею поверх Keyguard: сначала запрашиваем разблокировку
            km.requestDismissKeyguard(act, object : android.app.KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    act.runOnUiThread { launchPickerNow() }
                }
            })
        } else {
            launchPickerNow()
        }
    }

    val activePreset = if (pickedUri == null) presets.getOrNull(presetIndex) else null
    val previewWall by produceState<ImageBitmap?>(currentWall, currentWall, activePreset, pickedUri) {
        value = withContext(Dispatchers.IO) {
            when {
                pickedUri != null -> {
                    val tmp = java.io.File(context.cacheDir, "lock_edit_wall.tmp")
                    runCatching {
                        context.contentResolver.openInputStream(pickedUri!!)?.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                        (CustomWallpaper.decode(tmp, androidx.compose.ui.unit.IntSize(540, 1200))
                            ?: android.graphics.BitmapFactory.decodeFile(tmp.path))?.asImageBitmap()
                    }.getOrNull().also { tmp.delete() }
                }
                activePreset != null -> activePreset.render(540, 1200).asImageBitmap()
                else -> currentWall
            }
        }
    }

    val editLiquid = rememberLiquidState()
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val settings = LocalSettings.current
    val wallpaperLayout = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val canLib = theme.glass && Build.VERSION.SDK_INT >= 33 && previewWall != null
    val surfaceBlur = if (theme.accentChrome && !LocalFx.current.lite) settings.blurStrength.coerceAtLeast(0.75f) else 0f
    val editWallSample = rememberLockSample(previewWall, surfaceBlur)

    val (now, is24) = rememberTime(0)
    val editTilt = rememberLockTilt(
        active = canLib && editWallSample?.topIsLight != true &&
            (draft.face == LockClockFace.LIQUID || draft.face == LockClockFace.SOFT),
    )
    val editCtx = LocalContext.current
    val sys24 = is24 || isSystem24Hour(editCtx)
    val activeWidgets = lockWidgetEntries(now, sys24, draft)
    val timePattern = lockClockTimePattern(sys24, draft.face)
    val time = remember(now, timePattern) { SimpleDateFormat(timePattern, Locale.getDefault()).format(now) }
    val dateStr = remember(now) { SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEE d MMM"), Locale.getDefault()).format(now) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF141222))) {
        val maxW = maxWidth.value
        val maxH = maxHeight.value

        Box(
            Modifier.fillMaxSize()
                .onGloballyPositioned { wallpaperLayout.value = it }
                .then(if (canLib) Modifier.liquefiable(editLiquid) else Modifier),
        ) {
            previewWall?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.16f),
                            0.25f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.28f),
                        ),
                    ),
            )
        }

        CompositionLocalProvider(
            LocalWallLiquid provides (if (canLib) editLiquid else LocalWallLiquid.current),
            LocalBackdrop provides null,
            LocalLockBlurredWall provides editWallSample?.blurred,
        ) {
            if (!theme.glass) {
                // ---------- Material 3 Expressive: чистая раскладка редактора без наложений ----------
                val editTopLight = editWallSample?.topIsLight ?: false
                val editBottomLight = editWallSample?.isLight ?: false
                val editInk = if (editTopLight) Color(0xFF1B1B1F) else Color.White
                val editShadow = if (!editTopLight) Shadow(Color.Black.copy(alpha = 0.30f), Offset(0f, 1.5f), 5f) else null
                val bottomInk = if (editBottomLight) Color(0xFF1B1B1F) else Color.White
                val bottomShadow = if (!editBottomLight) Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 1.5f), 4f) else null
                Column(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .then(if (maxH < 740f) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditorTopPill(stringResource(R.string.cancel)) {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onCancel()
                        }
                        EditorTopPill(stringResource(R.string.home_edit_done), emphasized = true) {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onDone(draft, activePreset, pickedUri)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Дата (тап переключает видимость)
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .border(1.dp, cs.outlineVariant.copy(alpha = 0.65f), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(),
                            ) {
                                haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                                draft = draft.copy(date = !draft.date)
                            }
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            dateStr.replaceFirstChar { it.uppercase() },
                            color = editInk.copy(alpha = if (draft.date) 0.96f else 0.38f),
                            style = MaterialTheme.typography.titleMedium.copy(shadow = editShadow),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    var clockBounds by remember { mutableStateOf<Rect?>(null) }
                    Box(Modifier.fillMaxWidth(0.94f).padding(6.dp)) {
                        LockClockDisplay(
                            time = time,
                            options = draft,
                            compact = false,
                            maxWidthDp = maxW * 0.88f,
                            maxHeightDp = maxH * 0.72f,
                            accent = accent,
                            wallpaper = previewWall,
                            wallpaperLayout = wallpaperLayout,
                            lightWall = editTopLight,
                            tilt = { editTilt.value },
                            onGlyphBounds = { clockBounds = it },
                        )
                        val bounds = clockBounds
                        if (bounds != null) {
                            ClockEditTarget(bounds, cs.outlineVariant.copy(alpha = 0.65f)) {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                editingClock = true
                            }
                            var handleWindowPos by remember { mutableStateOf(Offset.Zero) }
                            val latestDraft by rememberUpdatedState(draft)
                            val handleColor = cs.primary
                            Canvas(
                                Modifier
                                    .clockResizeHandle(bounds, 44.dp)
                                    .size(44.dp)
                                    .onGloballyPositioned { handleWindowPos = it.positionInWindow() }
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            val startWinX = handleWindowPos.x + down.position.x
                                            val startWinY = handleWindowPos.y + down.position.y
                                            val startW = latestDraft.width
                                            val tall = latestDraft.face == LockClockFace.LIQUID
                                            val clockSize = LockClockSize(maxW * 0.88f, maxH * 0.72f)
                                            val startH = latestDraft.height
                                            val startDp = clockSize.heightFor(startH)
                                            val widthSteps = (maxW * if (tall) 0.43f else 0.88f).dp
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!change.pressed) break
                                                change.consume()
                                                val curWinX = handleWindowPos.x + change.position.x
                                                val curWinY = handleWindowPos.y + change.position.y
                                                val dh = (curWinY - startWinY) / density
                                                val dw = (curWinX - startWinX) / widthSteps.toPx().coerceAtLeast(1f)
                                                draft = latestDraft.copy(
                                                    height = if (tall) clockSize.scaleFor(startDp + dh)
                                                    else (startH + dh / 152f).coerceIn(0.70f, LOCK_CLOCK_DEFAULT_MAX_HEIGHT),
                                                    width = (startW + dw).coerceIn(0.60f, 1.20f),
                                                )
                                            }
                                        }
                                    },
                            ) {
                                val pad = 10.dp.toPx()
                                drawArc(
                                    color = handleColor,
                                    startAngle = 8f,
                                    sweepAngle = 74f,
                                    useCenter = false,
                                    topLeft = Offset(pad, pad),
                                    size = androidx.compose.ui.geometry.Size(size.width - pad * 2f, size.height - pad * 2f),
                                    style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Строка At a Glance виджетов (тап открывает выбор виджетов)
                    FlowRow(
                        Modifier
                            .clip(CircleShape)
                            .border(1.dp, cs.outlineVariant.copy(alpha = 0.55f), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(),
                            ) {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                editingWidgets = true
                            }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (activeWidgets.isEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Add, null, tint = editInk.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                                Text(
                                    stringResource(R.string.lock_widgets),
                                    color = editInk.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelLarge.copy(shadow = editShadow),
                                )
                            }
                        } else {
                            activeWidgets.forEach { (ic, lbl) ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(ic, null, tint = editInk.copy(alpha = 0.90f), modifier = Modifier.size(15.dp))
                                    Text(
                                        lbl,
                                        color = editInk.copy(alpha = 0.92f),
                                        style = MaterialTheme.typography.labelLarge.copy(shadow = editShadow),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // M3 Expressive Floating Toolbar — все инструменты редактора в одной чистой капсуле без наложений
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh,
                        contentColor = cs.onSurface,
                        shadowElevation = 4.dp,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalIconButton(
                                onClick = { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); openPhoto() },
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = cs.surfaceContainerHighest,
                                    contentColor = cs.onSurface,
                                ),
                            ) { Icon(Icons.Rounded.PhotoLibrary, stringResource(R.string.lock_wallpaper_pick)) }

                            FilledTonalIconButton(
                                onClick = { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); editingColor = true },
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (draft.useAccent) cs.primary else cs.surfaceContainerHighest,
                                    contentColor = if (draft.useAccent) cs.onPrimary else cs.onSurface,
                                ),
                            ) { Icon(Icons.Rounded.Palette, stringResource(R.string.clock_color)) }

                            FilledTonalIconButton(
                                onClick = { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); editingClock = true },
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = cs.surfaceContainerHighest,
                                    contentColor = cs.onSurface,
                                ),
                            ) { Icon(Icons.Rounded.Schedule, stringResource(R.string.lock_clock_face)) }

                            FilledTonalIconButton(
                                onClick = { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); editingWidgets = true },
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = cs.surfaceContainerHighest,
                                    contentColor = cs.onSurface,
                                ),
                            ) { Icon(Icons.Rounded.AddCircle, stringResource(R.string.lock_widgets)) }

                            if (draft.unlockStyle.hasButton) FilledTonalIconButton(
                                onClick = { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); editingFingerprint = true },
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = cs.surfaceContainerHighest,
                                    contentColor = cs.onSurface,
                                ),
                            ) { Icon(Icons.Rounded.Fingerprint, stringResource(R.string.lock_unlock_style)) }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Нижний ряд: левый ярлык, переключение пресета обоев, правый ярлык
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditableShortcutSlot(
                            shortcut = draft.leftShortcut,
                            onEdit = { editingSlot = EditingShortcutSlot.LEFT },
                            onRemove = {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                draft = draft.copy(leftShortcut = LockShortcut.NONE)
                            },
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(),
                                ) {
                                    haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                                    pickedUri = null
                                    presetIndex = when {
                                        presetIndex < 0 -> 0
                                        presetIndex == presets.lastIndex && currentWall != null -> -1
                                        else -> (presetIndex + 1) % presets.size
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                stringResource(
                                    activePreset?.titleRes ?: if (pickedUri != null) R.string.wallpaper_studio_photo else R.string.lock_wallpaper,
                                ),
                                color = bottomInk,
                                style = MaterialTheme.typography.titleSmall.copy(shadow = bottomShadow),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(presets.size) { i ->
                                    val sel = activePreset != null && i == presetIndex
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(bottomInk.copy(alpha = if (sel) 0.95f else 0.36f)),
                                    )
                                }
                            }
                        }

                        EditableShortcutSlot(
                            shortcut = draft.rightShortcut,
                            onEdit = { editingSlot = EditingShortcutSlot.RIGHT },
                            onRemove = {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                draft = draft.copy(rightShortcut = LockShortcut.NONE)
                            },
                        )
                    }
                }
            } else {
                // ---------- Apple iOS 26 Liquid Glass: чистая вертикальная раскладка редактора без наложений ----------
                val editTopLight = editWallSample?.topIsLight ?: false
                val editInk = if (editTopLight) Color(0xFF171417) else Color.White
                val tools = rememberLockSheetStyle()
                val toolbar = if (com.example.expressivelauncher.ui.lightGlassSurface()) Color.White else LiquidDarkMenuColor
                val frameBorderColor = editInk.copy(alpha = 0.45f)
                Column(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .then(if (maxH < 740f) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Верхняя панель iOS 26 Liquid Glass: Отмена / Готово
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditorTopPill(stringResource(R.string.cancel)) {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onCancel()
                        }
                        EditorTopPill(stringResource(R.string.home_edit_done), emphasized = true) {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onDone(draft, activePreset, pickedUri)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Дата в тонкой рамке
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .border(1.2.dp, frameBorderColor, CircleShape)
                            .clickable {
                                haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                                draft = draft.copy(date = !draft.date)
                            }
                            .padding(horizontal = 22.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            dateStr.replaceFirstChar { it.uppercase() },
                            color = editInk.copy(alpha = if (draft.date) 0.96f else 0.42f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    var clockBounds by remember { mutableStateOf<Rect?>(null) }
                    Box(Modifier.fillMaxWidth(0.96f).padding(6.dp)) {
                        LockClockDisplay(
                            time = time,
                            options = draft,
                            compact = false,
                            maxWidthDp = maxW * 0.90f,
                            maxHeightDp = maxH * 0.72f,
                            accent = accent,
                            wallpaper = previewWall,
                            wallpaperLayout = wallpaperLayout,
                            lightWall = editTopLight,
                            tilt = { editTilt.value },
                            onGlyphBounds = { clockBounds = it },
                        )
                        val bounds = clockBounds
                        if (bounds != null) {
                            ClockEditTarget(bounds, frameBorderColor) {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                editingClock = true
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = showFaceBadge,
                                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                                exit = fadeOut(),
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
                            ) {
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(toolbar.copy(alpha = 0.90f))
                                        .cornerGlints(CircleShape, 0.7f)
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        stringResource(draft.face.labelRes()),
                                        color = tools.ink,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }

                            var handleWindowPos by remember { mutableStateOf(Offset.Zero) }
                            val latestDraft by rememberUpdatedState(draft)
                            Canvas(
                                Modifier
                                    .clockResizeHandle(bounds, 48.dp)
                                    .size(48.dp)
                                    .onGloballyPositioned { handleWindowPos = it.positionInWindow() }
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            val startWinX = handleWindowPos.x + down.position.x
                                            val startWinY = handleWindowPos.y + down.position.y
                                            val startW = latestDraft.width
                                            val tall = latestDraft.face == LockClockFace.LIQUID
                                            val clockSize = LockClockSize(maxW * 0.90f, maxH * 0.72f)
                                            val startH = latestDraft.height
                                            val startDp = clockSize.heightFor(startH)
                                            val widthSteps = (maxW * if (tall) 0.43f else 0.90f).dp
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!change.pressed) break
                                                change.consume()
                                                val curWinX = handleWindowPos.x + change.position.x
                                                val curWinY = handleWindowPos.y + change.position.y
                                                val dh = (curWinY - startWinY) / density
                                                val dw = (curWinX - startWinX) / widthSteps.toPx().coerceAtLeast(1f)
                                                draft = latestDraft.copy(
                                                    height = if (tall) clockSize.scaleFor(startDp + dh)
                                                    else (startH + dh / 152f).coerceIn(0.70f, 3.20f),
                                                    width = (startW + dw).coerceIn(0.60f, 1.20f),
                                                )
                                            }
                                        }
                                    },
                            ) {
                                val pad = 10.dp.toPx()
                                drawArc(
                                    color = Color.White.copy(alpha = 0.95f),
                                    startAngle = 8f,
                                    sweepAngle = 74f,
                                    useCenter = false,
                                    topLeft = Offset(pad, pad),
                                    size = androidx.compose.ui.geometry.Size(size.width - pad * 2f, size.height - pad * 2f),
                                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Компактная стеклянная полоса виджетов (тап открывает выбор)
                    LiquidSurface(
                        shape = RoundedCornerShape(22.dp),
                        clearTint = toolbar,
                        tintAlphaOverride = 0.74f,
                        frosted = false,
                        shadow = false,
                        blockTouches = false,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, frameBorderColor, RoundedCornerShape(22.dp))
                            .clickable {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                editingWidgets = true
                            },
                    ) {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (activeWidgets.isEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.AddCircle, null, tint = tools.ink, modifier = Modifier.size(18.dp))
                                    Text(stringResource(R.string.lock_widgets), color = tools.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                activeWidgets.forEach { (ic, lbl) ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(ic, null, tint = tools.ink.copy(alpha = 0.92f), modifier = Modifier.size(16.dp))
                                        Text(lbl, color = tools.ink.copy(alpha = 0.94f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // Единая стеклянная плавающая панель инструментов iOS 26 Liquid Glass (без наложений!)
                    LiquidSurface(
                        shape = CircleShape,
                        color = toolbar,
                        tintAlphaOverride = 0.82f,
                        frosted = true,
                        shadow = true,
                        blockTouches = false,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            @Composable
                            fun GlassToolBtn(icon: ImageVector, label: Int, active: Boolean = false, onClick: () -> Unit) {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .liquidPress(subtle = true)
                                        .clip(CircleShape)
                                        .background(if (active) tools.accent else tools.chipBg)
                                        .cornerGlints(CircleShape, if (active) 0.9f else 0.5f)
                                        .clickable {
                                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                            onClick()
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(icon, stringResource(label), tint = if (active) tools.onAccent else tools.ink, modifier = Modifier.size(21.dp))
                                }
                            }
                            GlassToolBtn(Icons.Rounded.PhotoLibrary, R.string.lock_wallpaper_pick) { openPhoto() }
                            GlassToolBtn(Icons.Rounded.Palette, R.string.clock_color, active = draft.useAccent || draft.clockColor != 0) { editingColor = true }
                            GlassToolBtn(Icons.Rounded.Schedule, R.string.lock_clock_face) { editingClock = true }
                            GlassToolBtn(Icons.Rounded.AddCircle, R.string.lock_widgets) { editingWidgets = true }
                            if (draft.unlockStyle.hasButton) GlassToolBtn(Icons.Rounded.Fingerprint, R.string.lock_fp_size) { editingFingerprint = true }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Нижний ряд: левый ярлык, переключатель пресета, правый ярлык
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditableShortcutSlot(
                            shortcut = draft.leftShortcut,
                            onEdit = { editingSlot = EditingShortcutSlot.LEFT },
                            onRemove = {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                draft = draft.copy(leftShortcut = LockShortcut.NONE)
                            },
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                                    pickedUri = null
                                    presetIndex = when {
                                        presetIndex < 0 -> 0
                                        presetIndex == presets.lastIndex && currentWall != null -> -1
                                        else -> (presetIndex + 1) % presets.size
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                stringResource(
                                    activePreset?.titleRes ?: if (pickedUri != null) R.string.wallpaper_studio_photo else R.string.lock_wallpaper,
                                ),
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(presets.size) { i ->
                                    val sel = activePreset != null && i == presetIndex
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = if (sel) 0.95f else 0.36f)),
                                    )
                                }
                            }
                        }

                        EditableShortcutSlot(
                            shortcut = draft.rightShortcut,
                            onEdit = { editingSlot = EditingShortcutSlot.RIGHT },
                            onRemove = {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                draft = draft.copy(rightShortcut = LockShortcut.NONE)
                            },
                        )
                    }
                }
            }

            val sheetEnter = if (theme.glass) {
                fadeIn(tween(180)) + slideInVertically(spring(0.84f, 340f)) { it / 2 }
            } else {
                fadeIn(motion.fastEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it }
            }
            val sheetExit = if (theme.glass) {
                fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 }
            } else {
                fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { it }
            }

            AnimatedVisibility(
                visible = editingColor,
                enter = sheetEnter,
                exit = sheetExit,
                modifier = Modifier.fillMaxSize().zIndex(4f),
            ) {
                LockEditorSheetShell(title = stringResource(R.string.clock_color), onDismiss = { editingColor = false }) { style ->
                    com.example.expressivelauncher.ui.settings.ClockColorControls(
                        draft, style.ink, style.accent, showTitle = false,
                    ) { draft = it }
                }
            }

            // ---------- Слой 4: Шторка выбора угловой кнопки ----------
            AnimatedVisibility(
                visible = editingSlot != null,
                enter = sheetEnter,
                exit = sheetExit,
                modifier = Modifier.fillMaxSize().zIndex(4f),
            ) {
                val slot = editingSlot ?: return@AnimatedVisibility
                val current = if (slot == EditingShortcutSlot.LEFT) draft.leftShortcut else draft.rightShortcut
                LockShortcutPickerOverlay(
                    selected = current,
                    onDismiss = { editingSlot = null },
                    onSelect = { chosen ->
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        draft = if (slot == EditingShortcutSlot.LEFT) {
                            draft.copy(leftShortcut = chosen)
                        } else {
                            draft.copy(rightShortcut = chosen)
                        }
                        editingSlot = null
                    },
                )
            }

            // ---------- Слой 5: Шторка выбора виджетов экрана блокировки ----------
            AnimatedVisibility(
                visible = editingWidgets,
                enter = sheetEnter,
                exit = sheetExit,
                modifier = Modifier.fillMaxSize().zIndex(5f),
            ) {
                LockWidgetPickerOverlay(
                    draft = draft,
                    onUpdate = { draft = it },
                    onDismiss = { editingWidgets = false },
                )
            }

            // ---------- Слой 6: Шторка настройки часов ----------
            AnimatedVisibility(
                visible = editingClock,
                enter = sheetEnter,
                exit = sheetExit,
                modifier = Modifier.fillMaxSize().zIndex(6f),
            ) {
                LockClockCustomizeOverlay(
                    draft = draft,
                    onUpdate = { draft = it },
                    onDismiss = { editingClock = false },
                )
            }

            // ---------- Слой 7: Шторка настройки отпечатка ----------
            AnimatedVisibility(
                visible = editingFingerprint,
                enter = sheetEnter,
                exit = sheetExit,
                modifier = Modifier.fillMaxSize().zIndex(7f),
            ) {
                LockFingerprintCustomizeOverlay(
                    draft = draft,
                    onUpdate = { draft = it },
                    onDismiss = { editingFingerprint = false },
                )
            }
        }
    }
}

@Composable
private fun EditableShortcutSlot(
    shortcut: LockShortcut,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    Box(Modifier.size(66.dp), contentAlignment = Alignment.Center) {
        if (shortcut == LockShortcut.NONE) {
            if (theme.glass) {
                LiquidSurface(
                    shape = CircleShape,
                    color = Color.White,
                    alpha = 0.24f,
                    frosted = false,
                    shadow = false,
                    blockTouches = false,
                    modifier = Modifier
                        .size(62.dp)
                        .liquidPress()
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                        .clickable {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onEdit()
                        },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            } else {
                val slotShape = if (theme.lite) RoundedCornerShape(16.dp) else CircleShape
                Box(
                    Modifier
                        .size(if (theme.lite) 58.dp else 62.dp)
                        .m3LockSurface(slotShape)
                        .border(1.dp, cs.outlineVariant, slotShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(),
                        ) {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onEdit()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = cs.onSurface, modifier = Modifier.size(26.dp))
                }
            }
        } else {
            LockGlassQuickButton(
                icon = shortcut.icon(),
                contentDescription = stringResource(shortcut.labelRes()),
                active = false,
                compact = false,
                onClick = {
                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                    onEdit()
                },
            )
            if (theme.glass) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-2).dp, y = (-2).dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.94f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Remove, null, tint = Color(0xFF1C1C1E), modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

private data class LockSheetStyle(
    val ink: Color,
    val mutedInk: Color,
    val accent: Color,
    val onAccent: Color,
    val chipBg: Color,
    val closeBg: Color,
    val rowSelectedBg: Color,
    val itemShape: androidx.compose.ui.graphics.Shape,
    val chipShape: androidx.compose.ui.graphics.Shape,
    val isGlass: Boolean,
)

@Composable
private fun rememberLockSheetStyle(): LockSheetStyle {
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val dark = com.example.expressivelauncher.ui.theme.isDarkFor(LocalSettings.current)
    return when {
        theme.glass && dark -> LockSheetStyle(
            ink = Color.White,
            mutedInk = Color.White.copy(alpha = 0.65f),
            accent = Color(0xFF65A8FF),
            onAccent = Color(0xFF101218),
            chipBg = Color.White.copy(alpha = 0.10f),
            closeBg = Color.White.copy(alpha = 0.12f),
            rowSelectedBg = Color(0xFF65A8FF).copy(alpha = 0.18f),
            itemShape = RoundedCornerShape(20.dp),
            chipShape = CircleShape,
            isGlass = true,
        )
        theme.glass -> LockSheetStyle(
            ink = Color(0xFF1C1C1E),
            mutedInk = Color(0xFF1C1C1E).copy(alpha = 0.65f),
            accent = Color(0xFF0067D9),
            onAccent = Color.White,
            chipBg = Color.Black.copy(alpha = 0.06f),
            closeBg = Color.Black.copy(alpha = 0.08f),
            rowSelectedBg = Color(0xFF0067D9).copy(alpha = 0.12f),
            itemShape = RoundedCornerShape(20.dp),
            chipShape = CircleShape,
            isGlass = true,
        )
        theme.accentChrome -> LockSheetStyle(
            ink = cs.onSurface,
            mutedInk = cs.onSurfaceVariant,
            accent = cs.primary,
            onAccent = cs.onPrimary,
            chipBg = cs.surfaceContainerHigh,
            closeBg = cs.secondaryContainer,
            rowSelectedBg = cs.secondaryContainer,
            itemShape = MaterialTheme.shapes.largeIncreased,
            chipShape = CircleShape,
            isGlass = false,
        )
        else -> LockSheetStyle(
            ink = cs.onSurface,
            mutedInk = cs.onSurfaceVariant,
            accent = cs.primary,
            onAccent = cs.onPrimary,
            chipBg = cs.surfaceContainerHighest,
            closeBg = cs.surfaceContainerHighest,
            rowSelectedBg = cs.secondaryContainer,
            itemShape = RoundedCornerShape(14.dp),
            chipShape = RoundedCornerShape(12.dp),
            isGlass = false,
        )
    }
}

@Composable
private fun LockEditorSheetShell(
    title: String,
    onDismiss: () -> Unit,
    spacing: androidx.compose.ui.unit.Dp = 12.dp,
    content: @Composable (LockSheetStyle) -> Unit,
) {
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val style = rememberLockSheetStyle()
    BackHandler(onBack = onDismiss)
    val drag = rememberSheetDrag(onDismiss)
    val sheetLimit = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp * .62f
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .then(if (!theme.glass) Modifier.background(cs.scrim.copy(alpha = 0.32f)) else Modifier)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        val body: @Composable () -> Unit = {
            Column(
                Modifier
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = if (theme.glass) 18.dp else 12.dp,
                        bottom = 20.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                if (!theme.glass) {
                    // Стандартный M3 Expressive Drag Handle
                    Box(Modifier.fillMaxWidth().then(drag.handle).padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .width(32.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(cs.onSurfaceVariant.copy(alpha = 0.4f)),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().then(drag.handle), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        color = style.ink,
                        style = if (theme.glass) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLargeEmphasized,
                        fontWeight = if (theme.glass) FontWeight.Bold else null,
                    )
                    if (theme.glass) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .liquidPress(subtle = true)
                                .clip(CircleShape)
                                .background(style.closeBg)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = style.ink, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        FilledTonalIconButton(
                            onClick = onDismiss,
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cancel), modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) { content(style) }
            }
        }
        if (theme.glass) {
            LiquidSurface(
                shape = RoundedCornerShape(32.dp),
                color = if (com.example.expressivelauncher.ui.theme.isDarkFor(LocalSettings.current)) LiquidDarkMenuColor else Color.White,
                alpha = 0.88f,
                frosted = true,
                tintAlphaOverride = 0.88f,
                shadow = true,
                contentColor = style.ink,
                modifier = drag.panel
                    .heightIn(max = sheetLimit)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) { body() }
        } else {
            val sheetShape = RoundedCornerShape(
                topStart = if (theme.lite) 20.dp else 28.dp,
                topEnd = if (theme.lite) 20.dp else 28.dp,
            )
            Surface(
                shape = sheetShape,
                color = cs.surfaceContainerLow,
                contentColor = cs.onSurface,
                shadowElevation = 6.dp,
                modifier = drag.panel.fillMaxWidth().heightIn(max = sheetLimit),
            ) {
                Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) { body() }
            }
        }
    }
}

/**
 * Шторка выбора угловой кнопки, адаптированная под активную тему.
 */
@Composable
private fun LockShortcutPickerOverlay(
    selected: LockShortcut,
    onDismiss: () -> Unit,
    onSelect: (LockShortcut) -> Unit,
) {
    val options = listOf(
        LockShortcut.FLASHLIGHT,
        LockShortcut.CAMERA,
        LockShortcut.CALCULATOR,
        LockShortcut.CLOCK,
        LockShortcut.SETTINGS,
        LockShortcut.NONE,
    )
    LockEditorSheetShell(title = stringResource(R.string.lock_shortcut_pick), onDismiss = onDismiss) { style ->
        options.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { sc ->
                    val active = sc == selected
                    val fg = if (active) style.onAccent else style.ink
                    Column(
                        Modifier
                            .weight(1f)
                            .then(if (style.isGlass) Modifier.liquidPress(subtle = true) else Modifier)
                            .clip(style.itemShape)
                            .background(if (active) style.accent else style.chipBg)
                            .then(if (style.isGlass) Modifier.cornerGlints(style.itemShape, if (active) 0.9f else 0.4f) else Modifier)
                            .clickable { onSelect(sc) }
                            .padding(vertical = 14.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(sc.icon(), null, tint = fg, modifier = Modifier.size(24.dp))
                        Text(
                            stringResource(sc.labelRes()),
                            color = fg,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Шторка настройки часов (шрифт, толщина/объём и закругление цифр).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockClockCustomizeOverlay(
    draft: LockScreenOptions,
    onUpdate: (LockScreenOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHaptics.current
    LockEditorSheetShell(title = stringResource(R.string.lock_clock_face), onDismiss = onDismiss) { style ->
        val sliderColors = androidx.compose.material3.SliderDefaults.colors(
            thumbColor = style.accent,
            activeTrackColor = style.accent,
            inactiveTrackColor = style.chipBg,
        )
        val orderedFaces = if (style.isGlass) LockClockFace.entries else listOf(
            LockClockFace.EXPRESSIVE,
            LockClockFace.BOLD,
            LockClockFace.SERIF,
            LockClockFace.STACKED,
            LockClockFace.SOFT,
            LockClockFace.MONO,
            LockClockFace.OUTLINE,
            LockClockFace.LIQUID,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            orderedFaces.forEach { face ->
                val active = draft.face == face
                if (style.isGlass) {
                    Box(
                        Modifier
                            .liquidPress(subtle = true)
                            .clip(style.chipShape)
                            .background(if (active) style.accent else style.chipBg)
                            .clickable {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                onUpdate(draft.copy(face = face))
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            stringResource(face.labelRes()),
                            color = if (active) style.onAccent else style.ink,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    FilterChip(
                        selected = active,
                        onClick = {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onUpdate(draft.copy(face = face))
                        },
                        label = { Text(stringResource(face.labelRes())) },
                        leadingIcon = if (active) {
                            { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                        } else null,
                    )
                }
            }
        }
        com.example.expressivelauncher.ui.settings.ClockColorControls(draft, style.ink, style.accent, onChange = onUpdate)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.lock_clock_depth), color = style.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.lock_percent, (draft.depth * 100f).roundToInt()), color = style.mutedInk, style = MaterialTheme.typography.labelMedium)
            }
            androidx.compose.material3.Slider(
                value = draft.depth.coerceIn(0.5f, 1.9f),
                onValueChange = { onUpdate(draft.copy(depth = it)) },
                valueRange = 0.5f..1.9f,
                colors = sliderColors,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.lock_clock_roundness), color = style.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.lock_percent, (draft.roundness * 100f).roundToInt()), color = style.mutedInk, style = MaterialTheme.typography.labelMedium)
            }
            androidx.compose.material3.Slider(
                value = draft.roundness.coerceIn(0f, 1f),
                onValueChange = { onUpdate(draft.copy(roundness = it)) },
                valueRange = 0f..1f,
                colors = sliderColors,
            )
        }
    }
}

/**
 * Шторка настройки отпечатка/кнопки разблокировки (размер и положение по вертикали).
 */
@Composable
private fun LockFingerprintCustomizeOverlay(
    draft: LockScreenOptions,
    onUpdate: (LockScreenOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    LockEditorSheetShell(title = stringResource(R.string.lock_unlock_style), onDismiss = onDismiss) { style ->
        val sliderColors = androidx.compose.material3.SliderDefaults.colors(
            thumbColor = style.accent,
            activeTrackColor = style.accent,
            inactiveTrackColor = style.chipBg,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.lock_unlock_shape),
                color = style.ink,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            androidx.compose.material3.Switch(
                checked = draft.unlockShape,
                onCheckedChange = { onUpdate(draft.copy(unlockShape = it)) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.lock_fp_size), color = style.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.lock_percent, (draft.fingerprintSize * 100f).roundToInt()), color = style.mutedInk, style = MaterialTheme.typography.labelMedium)
            }
            androidx.compose.material3.Slider(
                value = draft.fingerprintSize.coerceIn(0.6f, 1.6f),
                onValueChange = { onUpdate(draft.copy(fingerprintSize = it)) },
                valueRange = 0.6f..1.6f,
                colors = sliderColors,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.lock_fp_position), color = style.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text("${draft.fingerprintOffsetY.roundToInt()} dp", color = style.mutedInk, style = MaterialTheme.typography.labelMedium)
            }
            androidx.compose.material3.Slider(
                value = draft.fingerprintOffsetY.coerceIn(-36f, 240f),
                onValueChange = { onUpdate(draft.copy(fingerprintOffsetY = it)) },
                valueRange = -36f..240f,
                colors = sliderColors,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.lock_notif_position), color = style.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.lock_percent, (draft.notificationsPosition * 100f).roundToInt()), color = style.mutedInk, style = MaterialTheme.typography.labelMedium)
            }
            androidx.compose.material3.Slider(
                value = draft.notificationsPosition.coerceIn(0f, 1f),
                onValueChange = { onUpdate(draft.copy(notificationsPosition = it)) },
                valueRange = 0f..1f,
                colors = sliderColors,
            )
        }
    }
}

/**
 * Шторка выбора виджетов экрана блокировки (5 виджетов).
 */
@Composable
private fun LockWidgetPickerOverlay(
    draft: LockScreenOptions,
    onUpdate: (LockScreenOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHaptics.current
    data class WidgetChoice(
        val icon: ImageVector,
        val title: String,
        val enabled: Boolean,
        val toggle: () -> LockScreenOptions,
    )
    val choices = listOf(
        WidgetChoice(Icons.Rounded.BatteryFull, stringResource(R.string.lock_battery), draft.battery) { draft.copy(battery = !draft.battery) },
        WidgetChoice(Icons.Rounded.Alarm, stringResource(R.string.lock_alarm), draft.alarm) { draft.copy(alarm = !draft.alarm) },
        WidgetChoice(Icons.Rounded.CalendarToday, stringResource(R.string.lock_widget_calendar), draft.calendar) { draft.copy(calendar = !draft.calendar) },
        WidgetChoice(Icons.Rounded.Wifi, stringResource(R.string.lock_widget_network), draft.network) { draft.copy(network = !draft.network) },
        WidgetChoice(Icons.Rounded.CalendarMonth, stringResource(R.string.lock_widget_week), draft.weekInfo) { draft.copy(weekInfo = !draft.weekInfo) },
    )
    LockEditorSheetShell(
        title = stringResource(R.string.lock_widgets_pick_title),
        onDismiss = onDismiss,
        spacing = 8.dp,
    ) { style ->
        choices.forEach { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (style.isGlass) Modifier.liquidPress(subtle = true) else Modifier)
                    .clip(style.itemShape)
                    .background(if (item.enabled && style.isGlass) style.rowSelectedBg else style.chipBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = if (style.isGlass) null else ripple(),
                    ) {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        onUpdate(item.toggle())
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    item.icon,
                    null,
                    tint = if (item.enabled) style.accent else style.mutedInk,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    item.title,
                    color = style.ink,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (style.isGlass) {
                    Box(
                        Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (item.enabled) style.accent else style.closeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (item.enabled) {
                            Icon(Icons.Rounded.Check, null, tint = style.onAccent, modifier = Modifier.size(15.dp))
                        } else {
                            Icon(Icons.Rounded.Add, null, tint = style.mutedInk, modifier = Modifier.size(15.dp))
                        }
                    }
                } else {
                    Switch(
                        checked = item.enabled,
                        onCheckedChange = {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onUpdate(item.toggle())
                        },
                        thumbContent = if (item.enabled) {
                            { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                        } else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorTopPill(text: String, emphasized: Boolean = false, onClick: () -> Unit) {
    val theme = LocalThemeSpec.current
    if (!theme.glass) {
        if (emphasized) {
            Button(
                onClick = onClick,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(text)
            }
        } else {
            FilledTonalButton(
                onClick = onClick,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(text)
            }
        }
        return
    }
    // Светлая тема или светлые обои: вторичная капсула белая с тёмной подписью; синяя «Готово» — всегда с белой
    val light = com.example.expressivelauncher.ui.lightGlassSurface()
    LiquidSurface(
        shape = CircleShape,
        color = when {
            emphasized -> Color(0xFF0067D9)
            light -> Color.White
            else -> Color(0xFF1C1E26)
        },
        tintAlphaOverride = if (emphasized) 0.96f else 0.78f,
        frosted = true,
        shadow = false,
        blockTouches = false,
        modifier = Modifier
            .liquidPress()
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.padding(horizontal = 18.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
            Text(
                text,
                color = if (emphasized || !light) Color.White else Color(0xFF1C1C1E),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun LockNotificationVisibility(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) + slideInVertically(spring(0.86f, 240f)) { it },
        exit = fadeOut(tween(240)) + slideOutVertically(tween(260)) { it },
    ) { content() }
}

@Composable
private fun LockNotificationStack(
    notifications: List<LockNotificationItem>,
    expanded: Boolean,
    expandProgress: () -> Float,
    sharpWall: Bitmap?,
    lightWall: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onDragExpand: (Float) -> Unit,
    onDragSettle: (Boolean) -> Unit,
    onHideDown: () -> Unit,
    onOpen: (LockNotificationItem) -> Unit,
    onLongPressItem: (LockNotificationItem) -> Unit,
    onSwipeDismiss: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val verticalDragAnim = remember { Animatable(0f) }
    val collapsedSwipeX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // LazyColumn сохраняет позицию по ключу. При новом уведомлении прежняя первая
    // карточка уходит под стопку и становится прозрачной. В свёрнутом виде показываем только верхнюю.
    val progress by rememberUpdatedState(expandProgress)
    val revealing by remember { derivedStateOf { progress() > 0f } }
    val visibleItems = if (expanded || revealing) notifications else listOf(notifications.first())
    LaunchedEffect(expanded, notifications.first().key) {
        if (!expanded && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            listState.scrollToItem(0)
        }
    }

    val expandedState = rememberUpdatedState(expanded)
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && expandedState.value && available.y > 26f &&
                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                ) {
                    onCollapse()
                    return available
                }
                return Offset.Zero
            }
        }
    }

    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val darkGlass = theme.glass && com.example.expressivelauncher.ui.theme.isDarkFor(LocalSettings.current)
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val expandDragDistancePx = with(density) { 170.dp.toPx() }
    val peekCount = (notifications.size - 1).coerceIn(0, 2)
    val peekStep = 7.dp
    val cardShape = RoundedCornerShape(if (theme.glass) 24.dp else 28.dp)

    val topItem = notifications.first()
    var firstCardHeight by remember(topItem.key) { mutableIntStateOf(0) }
    var frontWindowY by remember { mutableFloatStateOf(0f) }
    val deckGestures = if (expanded) Modifier else {
        Modifier
            .onGloballyPositioned { frontWindowY = it.positionInWindow().y }
            .pointerInput(notifications.size, topItem.key) {
                var startWinY = 0f
                var totalY = 0f
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        startWinY = frontWindowY + offset.y
                        totalY = 0f
                    },
                    onDragEnd = {
                        when {
                            totalY < -36.dp.toPx() -> onDragSettle(true)
                            totalY > 40.dp.toPx() -> onHideDown()
                            else -> onDragSettle(false)
                        }
                        totalY = 0f
                        scope.launch { verticalDragAnim.animateTo(0f, spring(0.85f, 450f)) }
                    },
                    onDragCancel = {
                        totalY = 0f
                        onDragSettle(false)
                        scope.launch { verticalDragAnim.animateTo(0f, spring(0.85f, 450f)) }
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        totalY = (frontWindowY + change.position.y) - startWinY
                        if (totalY < 0f) {
                            // Интерактивно раскрываем стопку и сжимаем часы прямо за пальцем в экранных координатах!
                            val progress = (-totalY / expandDragDistancePx).coerceIn(0f, 1f)
                            onDragExpand(progress)
                            scope.launch { verticalDragAnim.snapTo(0f) }
                        } else {
                            onDragExpand(0f)
                            scope.launch { verticalDragAnim.snapTo(totalY) }
                        }
                    },
                )
            }
            .pointerInput(topItem.key) {
                var sumX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { sumX = 0f },
                    onDragEnd = {
                        if (abs(sumX) >= dismissThresholdPx) {
                            onSwipeDismiss(topItem.key)
                            scope.launch { collapsedSwipeX.snapTo(0f) }
                        } else {
                            scope.launch { collapsedSwipeX.animateTo(0f, spring(0.80f, 480f)) }
                        }
                    },
                    onDragCancel = {
                        scope.launch { collapsedSwipeX.animateTo(0f, spring(0.80f, 480f)) }
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        sumX += amount
                        scope.launch { collapsedSwipeX.snapTo(sumX) }
                    },
                )
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (notifications.size > 1) onExpand() else onOpen(topItem) },
                onLongClick = { onLongPressItem(topItem) },
            )
    }

    LazyColumn(
        state = listState,
        userScrollEnabled = expanded,
        contentPadding = PaddingValues(bottom = if (expanded || revealing) 0.dp else peekStep * peekCount),
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val list = measurable.measure(constraints)
                val cardHeight = if (firstCardHeight > 0) firstCardHeight else 90.dp.roundToPx()
                val deckHeight = (cardHeight + (peekStep * peekCount).roundToPx()).coerceAtMost(list.height)
                val height = deckHeight + ((list.height - deckHeight) * expandProgress()).roundToInt()
                layout(list.width, height) { list.placeRelative(0, 0) }
            }
            .offset { IntOffset(0, (verticalDragAnim.value * 0.35f).coerceIn(0f, 24.dp.toPx()).roundToInt()) }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val fadePx = 28.dp.toPx().coerceAtMost(size.height * 0.25f)
                if (expandedState.value && fadePx > 1f) {
                    if (listState.canScrollBackward) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to Color.Black,
                                startY = 0f,
                                endY = fadePx,
                            ),
                            size = androidx.compose.ui.geometry.Size(size.width, fadePx),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    if (listState.canScrollForward) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black,
                                1f to Color.Transparent,
                                startY = size.height - fadePx,
                                endY = size.height,
                            ),
                            topLeft = Offset(0f, size.height - fadePx),
                            size = androidx.compose.ui.geometry.Size(size.width, fadePx),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
            }
            .nestedScroll(nested),
        verticalArrangement = Arrangement.spacedBy(if (theme.glass) 10.dp else if (theme.lite) 8.dp else 5.dp),
    ) {
        itemsIndexed(visibleItems, key = { _, item -> item.key }) { index, item ->
            val isFront = index == 0
            // Плавный морфинг скруглений синхронно с раскрытием стопки (никаких резких скачков граней!)
            val morphP by remember { derivedStateOf { expandProgress().coerceIn(0f, 1f) } }
            val expressiveCardShape = when {
                theme.glass -> cardShape
                theme.lite -> RoundedCornerShape(16.dp)
                notifications.size <= 1 -> RoundedCornerShape(28.dp)
                else -> {
                    val inner = (28f - 18f * morphP).coerceIn(10f, 28f).dp
                    when (index) {
                        0 -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = inner, bottomEnd = inner)
                        notifications.lastIndex -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = 28.dp, bottomEnd = 28.dp)
                        else -> RoundedCornerShape(inner)
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .then(if (isFront) {
                        Modifier.onSizeChanged { firstCardHeight = it.height }.then(deckGestures)
                    } else {
                        Modifier.graphicsLayer {
                            alpha = ((expandProgress() - 0.20f) / 0.35f).coerceIn(0f, 1f)
                        }
                    }),
            ) {
                if (isFront) {
                    for (layer in peekCount downTo 1) {
                        val inset = 8.dp * layer
                        if (theme.glass) {
                            val fillAlpha = if (darkGlass) {
                                if (layer == 1) 0.42f else 0.22f
                            } else if (lightWall) {
                                if (layer == 1) 0.42f else 0.26f
                            } else {
                                if (layer == 1) 0.20f else 0.12f
                            }
                            val rimAlpha = if (layer == 1) 0.48f else 0.28f
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .offset(y = peekStep * layer)
                                    .padding(start = inset, end = inset, top = 4.dp * layer)
                                    .graphicsLayer { alpha = (1f - expandProgress() * 4f).coerceIn(0f, 1f) }
                                    .background((if (darkGlass) LiquidDarkMenuColor else Color.White).copy(alpha = fillAlpha), cardShape)
                                    .border(0.75.dp, Color.White.copy(alpha = rimAlpha), cardShape),
                            )
                        } else {
                            // Material 3 Expressive: чистая многослойная тональная стопка
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .offset(y = peekStep * layer)
                                    .padding(start = inset, end = inset)
                                    .graphicsLayer {
                                        alpha = (1f - expandProgress() * 4f).coerceIn(0f, 1f) *
                                            if (layer == 1) 0.8f else 0.45f
                                    }
                                    .m3LockSurface(shape = cardShape, containerColor = cs.surfaceContainerHigh, blurAlpha = 0.57f),
                            )
                        }
                    }
                }
                LockNotificationCard(
                    item = item,
                    sharpWall = sharpWall,
                    lightWall = lightWall,
                    cardShape = expressiveCardShape,
                    glassProgress = expandProgress,
                    enableItemGestures = expanded,
                    onClick = { onOpen(item) },
                    onLongClick = { onLongPressItem(item) },
                    onSwipeDismiss = { onSwipeDismiss(item.key) },
                    modifier = if (isFront && !expanded) {
                        Modifier
                            .offset { IntOffset(collapsedSwipeX.value.roundToInt(), 0) }
                            .graphicsLayer {
                                alpha = (1f - abs(collapsedSwipeX.value) / (dismissThresholdPx * 2.1f)).coerceIn(0.15f, 1f)
                            }
                    } else Modifier,
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LockNotificationCard(
    item: LockNotificationItem,
    sharpWall: Bitmap?,
    lightWall: Boolean,
    cardShape: RoundedCornerShape,
    glassProgress: () -> Float,
    enableItemGestures: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val windowSize = LocalWindowInfo.current.containerSize
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val dragX = remember(item.key) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val cardPosition = remember { mutableStateOf(Offset.Zero) }

    val cached = remember(item.packageName) { notifAppCache.get(item.packageName) }
    val appInfo by produceState(cached, item.packageName) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.Default) {
            val pm = context.packageManager
            val ai = runCatching { pm.getApplicationInfo(item.packageName, 0) }.getOrNull()
                ?: return@withContext (item.packageName to null)
            val name = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(item.packageName)
            val icon = runCatching { pm.getApplicationIcon(ai).toBitmap(96, 96).asImageBitmap() }.getOrNull()
            (name to icon).also { notifAppCache.put(item.packageName, it) }
        }
    }
    val relTime = remember(item.postTime) {
        val mins = ((System.currentTimeMillis() - item.postTime) / 60_000L).coerceAtLeast(0L)
        when {
            mins < 1L -> null
            mins < 60L -> "${mins}м"
            else -> "${mins / 60L}ч"
        }
    }

    val darkGlass = theme.glass && com.example.expressivelauncher.ui.theme.isDarkFor(LocalSettings.current)
    val lightGlass = theme.glass && !darkGlass
    val ink = when {
        theme.glass -> if (lightGlass) Color(0xFF14151A) else Color.White
        else -> cs.onSurface
    }
    val textShadow = if (theme.glass) {
        if (lightGlass) Shadow(Color.White.copy(alpha = 0.55f), Offset(0f, 1f), 3f)
        else Shadow(Color.Black.copy(alpha = 0.48f), Offset(0f, 1.5f), 5f)
    } else null
    val iconPlateBg = when {
        theme.glass -> if (lightGlass) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f)
        else -> cs.surfaceContainerHighest
    }
    val iconShape = if (theme.glass) RoundedCornerShape(10.dp) else CircleShape
    val gesturesEnabled by rememberUpdatedState(enableItemGestures)
    val onClickLatest by rememberUpdatedState(onClick)
    val onLongClickLatest by rememberUpdatedState(onLongClick)
    val onSwipeDismissLatest by rememberUpdatedState(onSwipeDismiss)

    val cardModifier = modifier
        .fillMaxWidth()
        .offset { IntOffset(if (gesturesEnabled) dragX.value.roundToInt() else 0, 0) }
        .graphicsLayer {
            if (gesturesEnabled) {
                alpha = (1f - abs(dragX.value) / (dismissThresholdPx * 2.1f)).coerceIn(0.15f, 1f)
            }
        }
        .then(if (enableItemGestures) Modifier.pointerInput(item.key) {
            var sumX = 0f
            detectHorizontalDragGestures(
                onDragStart = { sumX = dragX.value },
                onDragEnd = {
                    if (!gesturesEnabled) return@detectHorizontalDragGestures
                    if (abs(sumX) >= dismissThresholdPx) onSwipeDismissLatest()
                    else scope.launch { dragX.animateTo(0f, spring(0.80f, 480f)) }
                },
                onDragCancel = {
                    if (gesturesEnabled) scope.launch { dragX.animateTo(0f, spring(0.80f, 480f)) }
                },
                onHorizontalDrag = { change, amount ->
                    if (!gesturesEnabled) return@detectHorizontalDragGestures
                    change.consume()
                    sumX += amount
                    scope.launch { dragX.snapTo(sumX) }
                },
            )
        } else Modifier)

    val cardBody: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .combinedClickable(
                    enabled = enableItemGestures,
                    onClick = { onClickLatest() },
                    onLongClick = { onLongClickLatest() },
                )
                .padding(
                    horizontal = if (theme.glass) 14.dp else 16.dp,
                    vertical = if (theme.glass) 11.dp else 14.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Box(
                Modifier
                    .size(if (theme.glass) 36.dp else 40.dp)
                    .clip(iconShape)
                    .background(iconPlateBg),
                contentAlignment = Alignment.Center,
            ) {
                val icon = appInfo?.second
                if (icon != null) {
                    Image(icon, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Rounded.Notifications, null, tint = ink, modifier = Modifier.size(19.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title.ifEmpty { appInfo?.first.orEmpty() },
                        color = ink,
                        style = MaterialTheme.typography.titleSmall.copy(shadow = textShadow),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        relTime ?: stringResource(R.string.lock_notifications_now),
                        color = ink.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                    )
                }
                if (item.text.isNotEmpty()) {
                    Text(
                        item.text,
                        color = ink.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (!theme.glass) {
        // Material 3 Expressive / Lite: при включённом размытии — реальное матовое размытие обоев под карточкой; без него — чистая тональная поверхность
        Box(
            cardModifier.m3LockSurface(cardShape),
        ) {
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides cs.onSurface) {
                cardBody()
            }
        }
        return
    }

    val fluidity = LocalSettings.current.glassFluidity
    val opacity = when {
        darkGlass && lightWall -> 0.64f
        darkGlass -> 0.43f
        lightWall -> 0.35f
        else -> 0.66f
    }
    val glassTint = (if (darkGlass) LiquidDarkMenuColor else Color.White).copy(alpha = opacity)
    Box(
        modifier = cardModifier
            .onGloballyPositioned { coords ->
                cardPosition.value = coords.positionInWindow()
            }
            .drawWithCache {
                val r = 24.dp.toPx()
                val rect = RectF(0f, 0f, size.width, size.height)
                val wallShader = if (sharpWall != null && windowSize.width > 0 && windowSize.height > 0) {
                    BitmapShader(sharpWall, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                        val wm = Matrix()
                        setCropWallMatrix(wm, sharpWall.width, sharpWall.height, windowSize.width, windowSize.height)
                        setLocalMatrix(wm)
                    }
                } else null
                val liquidShader = if (Build.VERSION.SDK_INT >= 33) {
                    RuntimeShader(NOTIF_LIQUID_AGSL).apply {
                        val empty = LinearGradient(0f, 0f, 1f, 0f, 0, 0, Shader.TileMode.CLAMP)
                        setInputShader("wall", wallShader ?: empty)
                        setFloatUniform("size", size.width, size.height)
                        setFloatUniform("radius", r)
                        val half = minOf(size.width, size.height) * 0.5f
                        setFloatUniform("band", minOf(30.dp.toPx(), half * 0.96f).coerceAtLeast(1f))
                        setFloatUniform("dp", 1.dp.toPx())
                        setFloatUniform("tint", glassTint.red, glassTint.green, glassTint.blue, glassTint.alpha)
                        setFloatUniform("useWall", if (wallShader != null) 1f else 0f)
                    }
                } else null
                val liquidPaint = liquidShader?.let { Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = it } }
                val fallbackFill = if (liquidPaint == null) Paint(Paint.ANTI_ALIAS_FLAG).apply { color = glassTint.toArgb() } else null
                val stroke = 1.2.dp.toPx()
                val innerRect = RectF(stroke * 0.5f, stroke * 0.5f, size.width - stroke * 0.5f, size.height - stroke * 0.5f)
                val fallbackRim = if (liquidPaint == null) Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    shader = Specular.cornerRim(size.width, size.height, 1.0f, rim = 0.22f)
                } else null
                var lastX = Float.NaN
                var lastY = Float.NaN
                var lastProgress = Float.NaN
                onDrawBehind {
                    drawIntoCanvas { cv ->
                        val c = cv.nativeCanvas
                        if (liquidPaint != null && Build.VERSION.SDK_INT >= 33) {
                            val origin = cardPosition.value
                            val progress = glassProgress()
                            if (origin.x != lastX || origin.y != lastY) {
                                lastX = origin.x
                                lastY = origin.y
                                liquidShader.setFloatUniform("cardOrigin", origin.x, origin.y)
                            }
                            if (progress != lastProgress) {
                                lastProgress = progress
                                val bend = ((16f - 4f * progress) * fluidity).dp.toPx().coerceAtMost(size.height * 0.57f)
                                liquidShader.setFloatUniform("bendPx", bend)
                            }
                            c.drawRoundRect(rect, r, r, liquidPaint)
                        } else {
                            fallbackFill?.let { c.drawRoundRect(rect, r, r, it) }
                            fallbackRim?.let { c.drawRoundRect(innerRect, r, r, it) }
                        }
                    }
                }
            },
    ) { cardBody() }
}

/**
 * Плавный датчик наклона телефона для живого перелива бликов и параллакса Liquid Glass на часах.
 * Работает только пока открыт экран блокировки и сразу отписывается при его скрытии.
 */
@Composable
private fun rememberLockTilt(active: Boolean): State<Offset> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(Offset.Zero) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val trackTilt = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    androidx.compose.runtime.DisposableEffect(context, trackTilt) {
        if (!trackTilt) {
            state.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? android.hardware.SensorManager
        val sensor = sm?.getDefaultSensor(android.hardware.Sensor.TYPE_GRAVITY)
            ?: sm?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
        if (sm == null || sensor == null) return@DisposableEffect onDispose {}
        var sx = 0f
        var sy = 0f
        var baseX: Float? = null
        var baseY: Float? = null
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(event: android.hardware.SensorEvent) {
                val gx = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val gy = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                if (baseX == null) {
                    baseX = gx
                    baseY = gy
                }
                val tx = ((gx - (baseX ?: 0f)) * 1.8f).coerceIn(-1f, 1f)
                val ty = ((gy - (baseY ?: 0f)) * 1.8f).coerceIn(-1f, 1f)
                // Плавно адаптируем базовую позу и сглаживаем дрожание руки
                baseX = (baseX ?: gx) + (gx - (baseX ?: gx)) * 0.008f
                baseY = (baseY ?: gy) + (gy - (baseY ?: gy)) * 0.008f
                sx += (tx - sx) * 0.16f
                sy += (ty - sy) * 0.16f
                if (abs(sx - state.value.x) > 0.008f || abs(sy - state.value.y) > 0.008f) {
                    state.value = Offset(sx, sy)
                }
            }
            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) = Unit
        }
        runCatching { sm.registerListener(listener, sensor, android.hardware.SensorManager.SENSOR_DELAY_GAME) }
        onDispose { runCatching { sm.unregisterListener(listener) } }
    }
    return state
}

private class ClockRenderCache {
    var time: String = ""
    var widthPx: Float = -1f
    var fullHeightPx: Float = -1f
    var compactHeightPx: Float = -1f
    var face: LockClockFace? = null
    var stacked: Boolean = false
    var compact: Boolean = false
    var widthSetting: Float = -1f
    var thickness: Float = -1f
    var roundness: Float = -1f
    var density: Float = -1f
    var tintArgb: Int = 0
    var secondaryTintArgb: Int = 0
    var glass: Boolean = false
    var lensRef: Any? = null
    var path: Path = Path()
    var secondaryPath: Path? = null
    var glassPath: Path? = null
    var compactGlassPath: Path? = null
    var compactPath: Path? = null
    var compactSecondaryPath: Path? = null
    var isEmpty: Boolean = true
    var glyphHeightPx: Float = 0f
    var glyphCenterY: Float = 0f
    var shadowPaint: Paint? = null
    var glowPaint: Paint? = null
    var glowStrength: Float = -1f
    var accentArgb: Int = 0
    var fillPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var secondaryFillPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var rimPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    var shadowOffset: Float = 0f
}

private data class ClockPaths(
    val primary: Path,
    val secondary: Path? = null,
) {
    fun combined(): Path = if (secondary == null) primary else Path(primary).apply { addPath(secondary) }
}

@Composable
private fun ClockEditTarget(bounds: Rect, outline: Color, onClick: () -> Unit) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(18.dp)
    val label = stringResource(R.string.lock_clock_face)
    Box(
        Modifier
            .absoluteOffset { IntOffset(bounds.left.roundToInt() - 3.dp.roundToPx(), bounds.top.roundToInt() - 3.dp.roundToPx()) }
            .size(with(density) { bounds.width.toDp() + 6.dp }, with(density) { bounds.height.toDp() + 6.dp })
            .clip(shape).border(1.dp, outline, shape)
            .clickable(onClickLabel = label, onClick = onClick),
    )
}

private fun Modifier.clockResizeHandle(bounds: Rect, target: Dp): Modifier = absoluteOffset {
    val inset = (target - 9.dp).toPx()
    IntOffset((bounds.right - inset).roundToInt(), (bounds.bottom - inset).roundToInt())
}

private class ClockBackdrop(private val bitmap: Bitmap) {
    private val matrix = Matrix()
    private val wallpaperShader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = wallpaperShader
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    fun prepare(
        clock: LayoutCoordinates?,
        wall: LayoutCoordinates?,
        offset: Offset,
        scaleX: Float,
        scaleY: Float,
        stroke: Float,
        opacity: Int,
    ): Paint? {
        if (clock == null || !clock.isAttached || wall == null || !wall.isAttached) return null
        val origin = wall.localPositionOf(clock, offset)
        setCropWallMatrix(matrix, bitmap.width, bitmap.height, wall.size.width, wall.size.height)
        matrix.postTranslate(-origin.x, -origin.y)
        matrix.postScale(1f / scaleX, 1f / scaleY)
        wallpaperShader.setLocalMatrix(matrix)
        paint.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke
        paint.alpha = opacity
        return paint
    }
}

@Composable
private fun LockClockDisplay(
    time: String,
    options: LockScreenOptions,
    compact: Boolean,
    maxWidthDp: Float,
    maxHeightDp: Float,
    accent: Color,
    wallpaper: ImageBitmap? = null,
    wallpaperLayout: State<LayoutCoordinates?>? = null,
    lightWall: Boolean = false,
    heightLimitDp: Float = Float.MAX_VALUE,
    modifier: Modifier = Modifier,
    compressProgress: () -> Float = { 0f },
    tilt: () -> Offset = { Offset.Zero },
    onGlyphBounds: ((Rect?) -> Unit)? = null,
) {
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val clockContext = LocalContext.current
    val tall = options.face == LockClockFace.LIQUID
    val glass = theme.glass && options.face != LockClockFace.OUTLINE
    val pixelStyle = !theme.glass
    val isPixelFace = options.face.usesPixelGlyphs
    val stacked = options.face == LockClockFace.STACKED && maxHeightDp >= 240f
    val widthSetting = options.width.coerceIn(0.6f, 1.2f)
    val fullHeightDp = computeLockClockHeightDp(options, compact, maxWidthDp, maxHeightDp).coerceAtMost(heightLimitDp)
    val compressedHeightDp = computeCompressedClockHeightDp(options, compact, fullHeightDp)
    val primaryColor = cs.primary
    val tertiaryColor = cs.tertiary
    val expressivePair = remember(primaryColor, tertiaryColor, lightWall, options.useAccent, options.face) {
        val pHct = Hct.fromInt(primaryColor.toArgb())
        val isMono = pHct.chroma < 12.0
        when {
            options.face == LockClockFace.BOLD -> {
                // Как на референсе 15 / 43: шахматное двухцветие — молочный пастельный + мягкий акцентный тон
                val c1 = if (isMono) 4.0 else pHct.chroma.coerceAtMost(if (options.useAccent) 16.0 else 10.0)
                val c2 = if (isMono) 8.0 else pHct.chroma.coerceAtMost(if (options.useAccent) 38.0 else 28.0)
                if (lightWall) {
                    Color(Hct.from(pHct.hue, c2, 22.0).toInt()) to Color(Hct.from(pHct.hue, c2 * 0.75, 36.0).toInt())
                } else {
                    Color(Hct.from(pHct.hue, c1, 96.0).toInt()) to Color(Hct.from(pHct.hue, c2, 85.0).toInt())
                }
            }
            options.face == LockClockFace.SERIF -> {
                // Как на референсе 19 / 36: благородный тёплый молочно-белый (или мягкий акцент)
                val c = if (isMono) 4.0 else pHct.chroma.coerceAtMost(if (options.useAccent) 24.0 else 9.0)
                val col = Color(Hct.from(pHct.hue, c, if (lightWall) 16.0 else 94.0).toInt())
                col to col
            }
            else -> {
                // Как на референсе 20 / 28: чистый светлый пастельный тон Google Sans Clock
                val c = if (isMono) 4.0 else pHct.chroma.coerceAtMost(if (options.useAccent) 30.0 else 14.0)
                val col = Color(Hct.from(pHct.hue, c, if (lightWall) 18.0 else 93.0).toInt())
                col to col
            }
        }
    }
    val tint = when {
        options.clockColor != 0 -> Color(options.clockColor)
        glass && lightWall -> if (options.useAccent) expressivePair.first else Color(0xFF171417)
        glass -> if (options.useAccent) lerp(accent, Color.White, 0.22f) else Color.White
        pixelStyle -> expressivePair.first
        lightWall -> if (options.useAccent) expressivePair.first else Color(0xFF171417)
        else -> if (options.useAccent) accent else if (lightWall) Color(0xFF1B1B1F) else Color.White
    }
    val secondaryTint = when {
        glass || options.clockColor != 0 -> tint
        pixelStyle && options.face == LockClockFace.BOLD -> expressivePair.second
        else -> tint
    }
    val clockLayout = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val lens = remember(glass, wallpaper) {
        if (glass && Build.VERSION.SDK_INT >= 33 && wallpaper != null) LockClockGlass(wallpaper.asAndroidBitmap())
        else null
    }
    val compactLens = remember(lens, tall, wallpaper) {
        if (lens != null && tall && wallpaper != null && Build.VERSION.SDK_INT >= 33)
            LockClockGlass(wallpaper.asAndroidBitmap())
        else null
    }
    val clockBlur = if (theme.accentChrome && !LocalFx.current.lite && wallpaperLayout != null) options.clockBlur else 0f
    val blurredDigits by produceState<Bitmap?>(null, wallpaper, clockBlur) {
        value = if (clockBlur > 0f && wallpaper != null) {
            withContext(Dispatchers.Default) { blurLockBitmap(wallpaper.asAndroidBitmap(), 0.3f + clockBlur * 1.55f) }
        } else null
    }
    val clockBackdrop = remember(blurredDigits, clockBlur > 0f) {
        blurredDigits?.takeIf { clockBlur > 0f }?.let(::ClockBackdrop)
    }
    val renderCache = remember { ClockRenderCache() }

    Box(
        modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val padding = if (compact) 8.dp else 14.dp
                val progress = compressProgress().coerceIn(0f, 1f)
                val bodyHeightDp = fullHeightDp + (compressedHeightDp - fullHeightDp) * progress
                val desiredHeight = constraints.constrainHeight((bodyHeightDp.dp.toPx() + padding.toPx()).roundToInt())
                val clock = measurable.measure(constraints.copy(minHeight = desiredHeight, maxHeight = desiredHeight))
                layout(clock.width, desiredHeight) { clock.placeRelative(0, 0) }
            }
            .semantics { contentDescription = time }
            .onGloballyPositioned { clockLayout.value = it }
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val clockThickness = options.depth.coerceIn(0.5f, 1.9f)
                val tintArgb = tint.toArgb()
                val secArgb = secondaryTint.toArgb()
                val accArgb = accent.toArgb()
                val paintChanged = renderCache.density != density ||
                    renderCache.tintArgb != tintArgb ||
                    renderCache.secondaryTintArgb != secArgb ||
                    renderCache.thickness != clockThickness ||
                    renderCache.accentArgb != accArgb ||
                    renderCache.glass != glass
                if (paintChanged) {
                    renderCache.glowStrength = 0f
                    renderCache.tintArgb = tintArgb
                    renderCache.secondaryTintArgb = secArgb
                    renderCache.accentArgb = accArgb
                    renderCache.shadowPaint = if (glass) null else Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.Black.copy(alpha = if (lightWall) 0.10f else 0.22f).toArgb()
                        maskFilter = BlurMaskFilter(6.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                    }
                    // В M3 Expressive нет цветного неонового ореола за типографикой часов
                    renderCache.glowPaint = null
                    renderCache.fillPaint.shader = null
                    renderCache.fillPaint.color = tint.copy(alpha = if (glass) 0.82f else 0.98f).toArgb()
                    renderCache.secondaryFillPaint.color = secondaryTint.copy(alpha = if (glass) 0.82f else 0.98f).toArgb()
                    renderCache.rimPaint.strokeWidth = (2.2f * clockThickness).coerceIn(1.5f, 4.6f).dp.toPx()
                    renderCache.rimPaint.strokeJoin = Paint.Join.ROUND
                    renderCache.rimPaint.strokeCap = Paint.Cap.ROUND
                    renderCache.rimPaint.color = tint.copy(alpha = 0.96f).toArgb()
                    renderCache.shadowOffset = 2.5.dp.toPx()
                }
                val fullHPx = fullHeightDp.dp.toPx() + (if (compact) 8.dp else 14.dp).toPx()
                val compHPx = compressedHeightDp.dp.toPx() + (if (compact) 8.dp else 14.dp).toPx()
                val twoLine = (isPixelFace || stacked) && fullHPx >= 132f * density
                val hasDualMode = !compact && (twoLine || tall)
                // Кэшируем геометрию по целевым высотам (fullHPx / compHPx), а не по живому size.height:
                // при растягивании уведомлений 0 перестроений Path и плавный 120 FPS кросс-морфинг на GPU!
                val geomChanged = renderCache.time != time ||
                    abs(renderCache.widthPx - size.width) > 0.5f ||
                    abs(renderCache.fullHeightPx - fullHPx) > 0.5f ||
                    abs(renderCache.compactHeightPx - compHPx) > 0.5f ||
                    renderCache.face != options.face ||
                    renderCache.stacked != stacked ||
                    renderCache.compact != compact ||
                    renderCache.widthSetting != widthSetting ||
                    renderCache.thickness != clockThickness ||
                    renderCache.roundness != options.roundness ||
                    renderCache.density != density ||
                    renderCache.glass != glass ||
                    renderCache.lensRef !== lens
                if (geomChanged) {
                    renderCache.time = time
                    renderCache.widthPx = size.width
                    renderCache.fullHeightPx = fullHPx
                    renderCache.compactHeightPx = compHPx
                    renderCache.face = options.face
                    renderCache.stacked = stacked
                    renderCache.compact = compact
                    renderCache.widthSetting = widthSetting
                    renderCache.thickness = clockThickness
                    renderCache.roundness = options.roundness
                    renderCache.density = density
                    renderCache.glass = glass
                    renderCache.lensRef = lens

                    fun buildForHeight(hPx: Float, twoLineMode: Boolean): ClockPaths = when {
                        tall -> {
                            val padX = 3.dp.toPx()
                            val padY = (if (compact) 4.dp else 7.dp).toPx()
                            ClockPaths(
                                tallClockPath(
                                    time,
                                    (size.width - padX * 2f).coerceAtLeast(1f),
                                    (hPx - padY * 2f).coerceAtLeast(1f),
                                    widthSetting,
                                    clockThickness,
                                    options.roundness,
                                ).apply { offset(padX, padY) },
                            )
                        }
                        isPixelFace -> {
                            val px = when (options.face) {
                                LockClockFace.BOLD -> pixelBlockClockPaths(
                                    time, size.width, hPx, widthSetting, twoLineMode,
                                )
                                LockClockFace.SERIF -> pixelSerifClockPaths(
                                    clockContext, time, size.width, hPx, widthSetting, clockThickness, twoLineMode,
                                )
                                else -> pixelCleanClockPaths(
                                    clockContext, time, size.width, hPx, widthSetting, clockThickness, twoLineMode,
                                )
                            }
                            ClockPaths(px.primary, px.secondary)
                        }
                        else -> buildFallbackTextClockPath(
                            time,
                            options.face,
                            twoLineMode,
                            size.width,
                            hPx,
                            widthSetting,
                            density,
                            clockThickness,
                            options.roundness,
                        )
                    }

                    val builtFull = buildForHeight(fullHPx, twoLineMode = twoLine)
                    val builtCompact = when {
                        !hasDualMode -> null
                        tall -> buildFallbackTextClockPath(
                            time, LockClockFace.SOFT, false, size.width, compHPx, widthSetting,
                            density, clockThickness, options.roundness,
                        )
                        else -> buildForHeight(compHPx, twoLineMode = false)
                    }
                    val combined = builtFull.combined()
                    val bounds = RectF()
                    combined.computeBounds(bounds, true)
                    renderCache.path = builtFull.primary
                    renderCache.secondaryPath = builtFull.secondary
                    renderCache.compactPath = builtCompact?.primary
                    renderCache.compactSecondaryPath = builtCompact?.secondary
                    onGlyphBounds?.invoke(if (bounds.isEmpty) null else Rect(bounds.left, bounds.top, bounds.right, bounds.bottom))
                    renderCache.isEmpty = bounds.isEmpty
                    renderCache.glyphHeightPx = bounds.height()
                    renderCache.glyphCenterY = bounds.centerY()
                    if (!bounds.isEmpty && Build.VERSION.SDK_INT >= 33) {
                        renderCache.glassPath = combined
                        renderCache.compactGlassPath = if (compactLens != null) builtCompact?.combined() else null
                        lens?.updateGeometry(combined, density)
                        renderCache.compactGlassPath?.let { compactLens?.updateGeometry(it, density) }
                    }
                }
                if (renderCache.isEmpty) return@drawBehind
                if (Build.VERSION.SDK_INT >= 33) {
                    lens?.setTint(tint, options.clockOpacity)
                    compactLens?.setTint(tint, options.clockOpacity)
                }
                val liveTilt = tilt()
                val progress = compressProgress().coerceIn(0f, 1f)
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val p1 = renderCache.path
                    val p2 = renderCache.secondaryPath
                    val cp1 = renderCache.compactPath
                    val cp2 = renderCache.compactSecondaryPath

                    fun drawClockSet(path1: Path, path2: Path?, alphaFrac: Float, scaleX: Float = 1f, scaleY: Float = 1f, offsetX: Float = 0f, offsetY: Float = 0f) {
                        if (alphaFrac <= 0.004f) return
                        val aInt = (alphaFrac.coerceIn(0f, 1f) * 255f).roundToInt()
                        val outline = options.face == LockClockFace.OUTLINE
                        val backdropPaint = clockBackdrop?.prepare(
                            clockLayout.value, wallpaperLayout?.value, Offset(offsetX, offsetY), scaleX, scaleY,
                            if (outline) renderCache.rimPaint.strokeWidth else 0f, aInt,
                        )
                        val inkAlpha = if (backdropPaint != null) 0.74f - clockBlur * 0.19f else 0.98f
                        if (outline) {
                            if (backdropPaint != null) {
                                native.drawPath(path1, backdropPaint)
                                if (path2 != null) native.drawPath(path2, backdropPaint)
                            }
                            renderCache.rimPaint.alpha = when {
                                theme.glass -> (aInt * (0.22f + 0.78f * options.clockOpacity)).roundToInt()
                                backdropPaint != null -> (aInt * inkAlpha).roundToInt()
                                else -> aInt
                            }
                            native.drawPath(path1, renderCache.rimPaint)
                            if (path2 != null) native.drawPath(path2, renderCache.rimPaint)
                        } else {
                            renderCache.shadowPaint?.let { sh ->
                                sh.alpha = ((if (lightWall) 0.10f else 0.18f) * alphaFrac * 255f).roundToInt()
                                native.save()
                                native.translate(0f, renderCache.shadowOffset)
                                native.drawPath(path1, sh)
                                if (path2 != null) native.drawPath(path2, sh)
                                native.restore()
                            }
                            val clockLens = if (path1 === cp1) compactLens else lens
                            val refracted = Build.VERSION.SDK_INT >= 33 &&
                                clockLens?.draw(
                                    native,
                                    (if (path1 === cp1) renderCache.compactGlassPath else renderCache.glassPath) ?: path1,
                                    clockLayout.value,
                                    wallpaperLayout?.value,
                                    liveTilt,
                                    scaleX, scaleY, offsetX, offsetY,
                                    alpha = alphaFrac,
                                ) == true
                            if (!refracted) {
                                if (backdropPaint != null) {
                                    native.drawPath(path1, backdropPaint)
                                    if (path2 != null) native.drawPath(path2, backdropPaint)
                                }
                                val alpha = ((if (glass) 0.22f + 0.78f * options.clockOpacity else inkAlpha) * aInt).roundToInt()
                                renderCache.fillPaint.alpha = alpha
                                renderCache.secondaryFillPaint.alpha = alpha
                                native.drawPath(path1, renderCache.fillPaint)
                                if (path2 != null) native.drawPath(path2, renderCache.secondaryFillPaint)
                            }
                        }
                    }

                    if (cp1 != null && progress > 0.002f) {
                        // Плавный GPU кросс-морфинг 2-строчных часов в компактную 1-строчную версию
                        val expAlpha = 1f - lockSmoothStep(0.25f, 0.57f, progress)
                        val compAlpha = lockSmoothStep(0.38f, 0.72f, progress)
                        val cx = size.width * 0.5f
                        if (expAlpha > 0.004f) {
                            val sExp = (size.height / fullHPx).coerceAtMost(1f)
                            native.save()
                            val dx = cx * (1f - sExp)
                            val dy = (size.height - fullHPx * sExp) * 0.5f
                            native.translate(dx, dy)
                            native.scale(sExp, sExp)
                            drawClockSet(p1, p2, expAlpha, sExp, sExp, dx, dy)
                            native.restore()
                        }
                        if (compAlpha > 0.004f) {
                            val sComp = (size.height / compHPx).coerceAtMost(1f) *
                                (0.90f + 0.10f * lockSmoothStep(0.38f, 1f, progress))
                            native.save()
                            val dx = cx * (1f - sComp)
                            val dy = (size.height - compHPx * sComp) * 0.5f
                            native.translate(dx, dy)
                            native.scale(sComp, sComp)
                            drawClockSet(cp1, cp2, compAlpha, sComp, sComp, dx, dy)
                            native.restore()
                        }
                    } else if (progress > 0.002f && fullHPx > 1f) {
                        // Однострочные часы: плавное пропорциональное сжатие на GPU без перестроения Path
                        val compactGlyphHeight = compressedHeightDp.dp.toPx() * if (tall) 0.96f else 0.72f
                        val compactScale = (compactGlyphHeight / renderCache.glyphHeightPx.coerceAtLeast(1f)).coerceAtMost(1f)
                        val scale = 1f + (compactScale - 1f) * progress
                        native.save()
                        val dx = size.width * 0.5f * (1f - scale)
                        val centerY = renderCache.glyphCenterY + (compHPx * 0.5f - renderCache.glyphCenterY) * progress
                        val dy = centerY - renderCache.glyphCenterY * scale
                        native.translate(dx, dy)
                        native.scale(scale, scale)
                        drawClockSet(p1, p2, 1f, scale, scale, dx, dy)
                        native.restore()
                    } else {
                        drawClockSet(p1, p2, 1f)
                    }
                }
            },
    )
}

private fun roundClockPath(src: Path, radiusPx: Float): Path {
    if (radiusPx <= 0.6f) return src
    val out = Path()
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        pathEffect = CornerPathEffect(radiusPx)
    }
    p.getFillPath(src, out)
    return if (out.isEmpty) src else out
}

private fun buildFallbackTextClockPath(
    time: String,
    face: LockClockFace,
    stacked: Boolean,
    canvasW: Float,
    canvasH: Float,
    widthSetting: Float,
    density: Float,
    thickness: Float = 1.15f,
    roundness: Float = 0.75f,
): ClockPaths {
    val parts = time.split(':')
    // EXPRESSIVE: игривые крупные 2-строчные скульптурные цифры Google Pixel M3 Expressive,
    // которые при сжатии под уведомления плавно переходят в широкую 1-строчную композицию!
    val expressiveTwoLine = face == LockClockFace.EXPRESSIVE && parts.size == 2 && canvasH >= 138f * density
    val isTwoLine = (stacked || expressiveTwoLine) && parts.size == 2
    val lines = if (isTwoLine) parts else listOf(time)
    val lineGap = when {
        expressiveTwoLine -> (6f * density)
        isTwoLine -> 6f * density
        else -> 0f
    }
    val availableWidth = canvasW * (widthSetting * 0.92f).coerceAtMost(0.96f)
    val availableHeight = (canvasH - 10f * density - lineGap.coerceAtLeast(0f) * (lines.size - 1)).coerceAtLeast(1f)
    val baseWeight = when (face) {
        LockClockFace.EXPRESSIVE -> 860
        LockClockFace.BOLD -> 920
        LockClockFace.STACKED -> 880
        LockClockFace.SOFT -> 640
        LockClockFace.SERIF -> 600
        LockClockFace.MONO -> 540
        LockClockFace.OUTLINE -> 720
        else -> 640
    }
    val weight = (baseWeight * (0.58f + 0.42f * thickness)).roundToInt().coerceIn(220, 980)
    val fontFamily = when (face) {
        LockClockFace.SERIF -> Typeface.SERIF
        LockClockFace.MONO -> Typeface.MONOSPACE
        else -> Typeface.SANS_SERIF
    }
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = 100f
        typeface = if (Build.VERSION.SDK_INT >= 28) Typeface.create(fontFamily, weight, false)
        else Typeface.create(fontFamily, if (weight >= 700) Typeface.BOLD else Typeface.NORMAL)
        fontFeatureSettings = "'tnum'"
        if (Build.VERSION.SDK_INT >= 26) {
            val wdth = when (face) {
                LockClockFace.EXPRESSIVE -> 118
                LockClockFace.SOFT -> 116
                LockClockFace.BOLD -> 76
                LockClockFace.STACKED -> 86
                else -> 100
            }
            val rond = (roundness.coerceIn(0f, 1f) * 100f).roundToInt()
            fontVariationSettings = "'wght' $weight, 'wdth' $wdth, 'ROND' $rond"
        }
        letterSpacing = when (face) {
            LockClockFace.BOLD -> -0.055f
            LockClockFace.EXPRESSIVE -> -0.035f
            LockClockFace.STACKED -> -0.04f
            LockClockFace.SERIF -> -0.02f
            else -> -0.015f
        }
        if (face == LockClockFace.SERIF) {
            textSkewX = -0.08f
        }
    }
    val digits = android.graphics.Rect()
    paint.getTextBounds("0123456789", 0, 10, digits)
    val lineHeight = digits.height().coerceAtLeast(1)
    val maxWidth = lines.maxOf { paint.measureText(it) }.coerceAtLeast(1f)
    val scale = minOf(availableWidth / maxWidth, availableHeight / (lineHeight * lines.size))
    val totalHeight = lineHeight * scale * lines.size + lineGap * (lines.size - 1)
    var top = (canvasH - totalHeight) / 2f

    // CornerPathEffect искажает острые вершины глифов, поэтому применяем его только для SOFT;
    // на EXPRESSIVE/BOLD/STACKED закругление задаётся нативной вариативной осью ROND
    val rNorm = roundness.coerceIn(0f, 1f)
    val cornerRadiusPx = if (face == LockClockFace.SOFT) {
        val effectiveRound = 0.35f + 0.65f * rNorm
        (lineHeight * scale * 0.055f * effectiveRound).coerceIn(0f, 10f * density)
    } else 0f

    if (isTwoLine) {
        val pHours = Path()
        val pMins = Path()
        lines.forEachIndexed { idx, line ->
            val glyph = Path()
            paint.getTextPath(line, 0, line.length, 0f, 0f, glyph)
            val dx = (canvasW - paint.measureText(line) * scale) / 2f
            glyph.transform(Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, top - digits.top * scale)
            })
            if (idx == 0) pHours.addPath(glyph) else pMins.addPath(glyph)
            top += lineHeight * scale + lineGap
        }
        return ClockPaths(roundClockPath(pHours, cornerRadiusPx), roundClockPath(pMins, cornerRadiusPx))
    }

    // Однострочный вариант: для EXPRESSIVE разделяем часы и минуты ради двухцветной палитры
    if (face == LockClockFace.EXPRESSIVE && parts.size == 2) {
        val fullW = paint.measureText(time) * scale
        val startX = (canvasW - fullW) / 2f
        val baseY = top - digits.top * scale
        val hourPart = "${parts[0]}:"
        val minPart = parts[1]
        val g1 = Path().also { paint.getTextPath(hourPart, 0, hourPart.length, 0f, 0f, it) }
        val g2 = Path().also { paint.getTextPath(minPart, 0, minPart.length, 0f, 0f, it) }
        g1.transform(Matrix().apply { setScale(scale, scale); postTranslate(startX, baseY) })
        g2.transform(Matrix().apply {
            setScale(scale, scale)
            postTranslate(startX + paint.measureText(hourPart) * scale, baseY)
        })
        return ClockPaths(roundClockPath(g1, cornerRadiusPx), roundClockPath(g2, cornerRadiusPx))
    }

    val glyph = Path()
    paint.getTextPath(time, 0, time.length, 0f, 0f, glyph)
    glyph.transform(Matrix().apply {
        setScale(scale, scale)
        postTranslate((canvasW - paint.measureText(time) * scale) / 2f, top - digits.top * scale)
    })
    return ClockPaths(roundClockPath(glyph, cornerRadiusPx))
}

/**
 * Разблокировка в ОДНО касание для стилей LOCK и PILL (для FINGERPRINT кнопка не мешает — 1 тап/свайп сразу вызывает системный сканер).
 */
@Composable
private fun LockUnlockControl(
    style: LockUnlockStyle,
    compact: Boolean,
    interactive: Boolean,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    sizeScale: Float = 1f,
    showShape: Boolean = true,
) {
    val haptics = LocalHaptics.current
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val unlockCb by rememberUpdatedState(onUnlock)
    val s = if (compact) 1f else sizeScale.coerceIn(0.6f, 1.6f)

    if (style == LockUnlockStyle.PILL) {
        if (!theme.glass) {
            FilledTonalButton(
                onClick = {
                    if (interactive) {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        unlockCb()
                    }
                },
                enabled = interactive || compact,
                shapes = ButtonDefaults.shapes(),
                colors = if (theme.accentChrome) ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = cs.onSurface,
                    disabledContainerColor = Color.Transparent,
                ) else ButtonDefaults.filledTonalButtonColors(),
                contentPadding = PaddingValues(
                    horizontal = if (compact) 18.dp else (28f * s).dp,
                    vertical = if (compact) 8.dp else (12f * s).dp,
                ),
                modifier = if (theme.accentChrome) modifier.m3LockSurface(CircleShape) else modifier,
            ) {
                Text(
                    stringResource(R.string.lock_unlock),
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                )
            }
            return
        }
        LiquidSurface(
            shape = CircleShape,
            clearTint = Color(0xFF16161A),
            tintAlphaOverride = 0.46f,
            frosted = false,
            shadow = true,
            blockTouches = false,
            modifier = modifier
                .liquidPress(interactive)
                .clip(CircleShape)
                .then(
                    if (interactive) Modifier.clickable {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        unlockCb()
                    } else Modifier
                ),
        ) {
            Box(
                Modifier.padding(
                    horizontal = if (compact) 18.dp else (30f * s).dp,
                    vertical = if (compact) 8.dp else (13f * s).dp,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.lock_unlock),
                    color = Color.White,
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        return
    }

    val isFp = style == LockUnlockStyle.FINGERPRINT
    val padSize = if (compact) 46.dp else ((if (isFp) 64f else 60f) * s).dp
    val iconSize = if (compact) 22.dp else ((if (isFp) 30f else 28f) * s).dp
    if (!theme.glass) {
        // Стиль Google Pixel Android 15/16:
        // - При включённой подложке (showShape = true): круглая форма с реальным размытием обоев (m3LockSurface);
        // - При выключенной подложке (showShape = false): чистая минималистичная иконка прямо на обоях (как в примере 19/36).
        val pressSource = remember { MutableInteractionSource() }
        val pressed by pressSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            if (pressed) 0.90f else 1f,
            motion.fastSpatialSpec(),
            label = "unlockScale",
        )
        val cornerPct by animateFloatAsState(
            targetValue = when {
                isFp || !showShape -> 50f
                pressed -> 30f
                else -> 50f
            },
            animationSpec = motion.fastSpatialSpec(),
            label = "unlockShapeMorph",
        )
        val shape = if (isFp || !showShape) CircleShape else RoundedCornerShape(percent = cornerPct.roundToInt())
        Box(
            modifier = modifier
                .size(padSize)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .then(
                    if (showShape) Modifier.m3LockSurface(shape) else Modifier.clip(CircleShape)
                )
                .then(
                    if (interactive) Modifier.clickable(
                        interactionSource = pressSource,
                        indication = ripple(),
                    ) {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        unlockCb()
                    } else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isFp) Icons.Rounded.Fingerprint else Icons.Rounded.Lock,
                contentDescription = stringResource(if (isFp) R.string.lock_system_authenticate else R.string.lock_unlock),
                tint = if (showShape) MaterialTheme.colorScheme.onSurface else Color.White,
                modifier = Modifier.size(iconSize),
            )
        }
        return
    }
    LiquidSurface(
        shape = CircleShape,
        color = Color.White,
        clearTint = Color(0xFF16161A),
        tintAlphaOverride = if (showShape) 0.36f else 0f,
        frosted = false,
        shadow = true,
        blockTouches = false,
        modifier = modifier
            .size(padSize)
            .liquidPress(interactive)
            .clip(CircleShape)
            .then(if (showShape) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape) else Modifier)
            .then(
                if (interactive) Modifier.clickable {
                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                    unlockCb()
                } else Modifier
            ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                if (isFp) Icons.Rounded.Fingerprint else Icons.Rounded.Lock,
                contentDescription = stringResource(if (isFp) R.string.lock_system_authenticate else R.string.lock_unlock),
                tint = Color.White.copy(alpha = 0.96f),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

private fun lockShortcutSize(compact: Boolean, glass: Boolean): Dp =
    if (compact) 40.dp else if (glass) 62.dp else 58.dp

/**
 * Крупная круглая кнопка быстрого действия на экране блокировки (62dp, иконка 26dp).
 * В Material 3 Expressive — тональная кнопка с морфингом формы (круг -> скруглённый квадрат) при активации/нажатии.
 */
@Composable
private fun LockGlassQuickButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val theme = LocalThemeSpec.current
    val size = lockShortcutSize(compact, theme.glass)
    if (!theme.glass) {
        val cs = MaterialTheme.colorScheme
        val motion = MaterialTheme.motionScheme
        val pressSource = remember { MutableInteractionSource() }
        val pressed by pressSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            if (pressed && !compact) 0.92f else 1f,
            motion.fastSpatialSpec(),
            label = "m3QuickScale",
        )
        val cornerPct by animateFloatAsState(
            targetValue = when {
                theme.lite -> 28f
                active || pressed -> 28f
                else -> 50f
            },
            animationSpec = motion.fastSpatialSpec(),
            label = "m3QuickMorph",
        )
        val shape = RoundedCornerShape(percent = cornerPct.roundToInt())
        val fg = when {
            !active -> cs.onSurface
            theme.accentChrome -> cs.primary
            else -> cs.onPrimary
        }
        Box(
            modifier = Modifier
                .requiredSize(size)
                .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                .m3LockSurface(shape, if (active && !theme.accentChrome) cs.primary else cs.surfaceContainerHigh)
                .clickable(
                    interactionSource = pressSource,
                    indication = ripple(),
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, tint = fg, modifier = Modifier.size(if (compact) 19.dp else 25.dp))
        }
        return
    }
    val fg = if (active) Color(0xFF1C1C1E) else Color.White
    LiquidSurface(
        shape = CircleShape,
        color = Color.White,
        clearTint = Color(0xFF16161A),
        tintAlphaOverride = if (active) 0.95f else 0.36f,
        frosted = active,
        shadow = true,
        blockTouches = false,
        modifier = Modifier
            .requiredSize(size)
            .liquidPress(!compact)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription,
                tint = fg,
                modifier = Modifier.size(if (compact) 20.dp else 28.dp),
            )
        }
    }
}

private fun lockSmoothStep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
