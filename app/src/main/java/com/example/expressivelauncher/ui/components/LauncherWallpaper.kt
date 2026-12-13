package com.example.expressivelauncher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.sync.withLock
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Свои обои лаунчера. Живые обои (например, Pixel AI) рисует система за окном, и их пикселей приложение не получает:
 * жидкому стеклу нечего преломлять. Свою картинку лаунчер рисует сам под столом, а стекло берёт те же пиксели.
 * Картинка копируется в память приложения, поэтому доступ к галерее после выбора не нужен.
 */
object CustomWallpaper {
    private const val FILE = "launcher_wallpaper.img"

    fun file(context: Context) = File(context.filesDir, FILE)

    /** Растёт при каждой смене картинки: по нему перечитываются растр и кэш стекла. */
    var version by mutableIntStateOf(0)
        private set

    /** Включены ли свои обои прямо сейчас (настройка включена и файл есть). Задаёт MainActivity. */
    var active by mutableStateOf(false)

    /** Листаются ли обои вместе со страницами. Задаёт MainActivity из настроек. */
    var parallaxOn by mutableStateOf(true)

    /** Размытие картинки, 0..1. Запекается в растр: фон и стекло видят одну и ту же размытую картинку. */
    var blur = 0f
        private set

    fun setBlur(value: Float) {
        val v = (value * 20f).roundToInt() / 20f
        if (v == blur) return
        blur = v
        changed()
    }

    /** Растр под размер экрана; null — ещё не загружен. */
    var image by mutableStateOf<ImageBitmap?>(null)
        private set

    /** Светлая ли картинка: от этого зависит цвет значков в строке состояния и подписей. */
    var light by mutableStateOf(false)
        private set

    private var loadedKey: String? = null

    fun hasFile(context: Context) = file(context).let { it.exists() && it.length() > 0 }

    private val writes = kotlinx.coroutines.sync.Mutex()
    private fun history(context: Context) = File(context.noBackupFilesDir, "recent_walls")

    private fun recentFiles(context: Context) = history(context).listFiles()
        .orEmpty().filter { it.extension == "img" }.sortedByDescending { it.lastModified() }

    suspend fun recent(context: Context): List<File> = withContext(Dispatchers.IO) {
        writes.withLock { recentFiles(context).take(3) }
    }

    private fun digest(file: File): String {
        val hash = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val bytes = ByteArray(65536)
            while (true) {
                val n = input.read(bytes)
                if (n < 0) break
                hash.update(bytes, 0, n)
            }
        }
        return android.util.Base64.encodeToString(hash.digest(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
    }

    // Only committed home images enter the history. Keep originals for reapplying, never gallery URIs.
    private suspend fun replace(context: Context, write: (File) -> Unit): Boolean {
        val ok = withContext(Dispatchers.IO) {
            writes.withLock {
                val tmp = File(context.filesDir, "$FILE.tmp")
                val active = file(context)
                try {
                    write(tmp)
                    check(tmp.length() > 0)
                    val archive = history(context).apply { mkdirs() }
                    val incoming = File(archive, digest(tmp) + ".img")
                    val previous = if (active.isFile) File(archive, digest(active) + ".img") else null
                    // App storage can reject hard links. Stage a copy, then publish it only on success.
                    val staged = File(archive, "previous.tmp")
                    val copied = previous != null && previous != incoming &&
                        runCatching { active.copyTo(staged, overwrite = true) }.isSuccess
                    try {
                        check(tmp.renameTo(active))
                        if (copied && previous != null) staged.renameTo(previous)
                    } finally {
                        staged.delete()
                    }
                    incoming.delete()
                    recentFiles(context).drop(3).forEach { it.delete() }
                    true
                } catch (_: Exception) {
                    false
                } finally {
                    tmp.delete()
                }
            }
        }
        if (ok) changed()
        return ok
    }

    suspend fun save(context: Context, uri: Uri) = replace(context) { tmp ->
        requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            tmp.outputStream().use { input.copyTo(it) }
        }
        requireNotNull(decodeRaw(tmp, IntSize(64, 64)))
    }

    suspend fun saveBitmap(context: Context, bitmap: Bitmap) = replace(context) { tmp ->
        tmp.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    suspend fun saveFile(context: Context, src: File) = replace(context) { tmp ->
        src.copyTo(tmp, overwrite = true)
        requireNotNull(decodeRaw(tmp, IntSize(64, 64)))
    }

    /**
     * Те же обои ставятся и системными ([flags] — FLAG_SYSTEM, FLAG_LOCK или оба).
     */
    suspend fun applyToSystem(context: Context, flags: Int = android.app.WallpaperManager.FLAG_SYSTEM): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            file(context).inputStream().use {
                android.app.WallpaperManager.getInstance(context).setStream(it, null, true, flags)
            }
        }.isSuccess
    }

    private fun changed() {
        version++
        loadedKey = null
        image = null
        WallpaperGlass.invalidate()
    }

    suspend fun load(context: Context, screen: IntSize) {
        if (screen.width < 2 || screen.height < 2) return
        val requestedVersion = version
        val key = "$requestedVersion|${screen.width}x${screen.height}"
        if (key == loadedKey && image != null) return
        val decoded = withContext(Dispatchers.IO) { decode(file(context), screen) } ?: return
        val (isLight, ready) = withContext(Dispatchers.Default) {
            (luminance(decoded) > 0.50f) to (decoded.copy(Bitmap.Config.HARDWARE, false) ?: decoded).asImageBitmap()
        }
        if (requestedVersion != version) return
        light = isLight
        image = ready
        loadedKey = key
    }

    /**
     * Картинка, уменьшенная так, чтобы покрыть экран (не больше исходной). ImageDecoder (Android 9+) сам
     * поворачивает фото по EXIF; на Android 8.1 — BitmapFactory с прореживанием.
     */
    fun decode(file: File, screen: IntSize): Bitmap? = decodeRaw(file, screen)?.let { softened(it) }

    /** Размытие [blur]: уменьшить, размыть и растянуть обратно — гладко и за десятки миллисекунд в фоне. */
    private fun softened(b: Bitmap): Bitmap {
        val k = blur
        if (k <= 0.01f || b.width < 8 || b.height < 8) return b
        val small = Bitmap.createScaledBitmap(b, max(4, b.width / 4), max(4, b.height / 4), true)
            .let { if (it.isMutable) it else it.copy(Bitmap.Config.ARGB_8888, true) }
        BoxBlur.blur(small, (k * 14f).roundToInt().coerceAtLeast(1))
        return Bitmap.createScaledBitmap(small, b.width, b.height, true)
    }

    private fun decodeRaw(file: File, screen: IntSize): Bitmap? = runCatching {
        if (!file.exists()) return null
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                val iw = info.size.width.toFloat()
                val ih = info.size.height.toFloat()
                val k = min(1f, max(screen.width / iw, screen.height / ih))
                if (k < 1f) decoder.setTargetSize(max(1, (iw * k).roundToInt()), max(1, (ih * k).roundToInt()))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= screen.width && bounds.outHeight / (sample * 2) >= screen.height) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull()

    private fun luminance(b: Bitmap): Float {
        val small = Bitmap.createScaledBitmap(b, 16, 16, true)
        var sum = 0f
        for (y in 0 until 16) for (x in 0 until 16) {
            val c = small.getPixel(x, y)
            sum += (0.2126f * ((c shr 16) and 0xFF) + 0.7152f * ((c shr 8) and 0xFF) + 0.0722f * (c and 0xFF)) / 255f
        }
        return sum / 256f
    }

    /**
     * Где картинка лежит на экране: вписана по высоте, а если от этого уже экрана — по ширине.
     * Ровно так же её раскладывает кэш стекла ([WallpaperBlur]), поэтому стекло и фон совпадают пиксель в пиксель.
     */
    fun fit(iw: Float, ih: Float, sw: Float, sh: Float): Pair<Float, Float> {
        var dh = sh
        var dw = iw * dh / ih
        if (dw < sw) {
            dw = sw
            dh = ih * dw / iw
        }
        return dw to dh
    }
}

/**
 * Обои экрана блокировки лаунчера. Хранятся отдельно от обоев рабочего стола,
 * чтобы можно было поставить, например, Titanium Silk на блокировку и Liquid Sunset на рабочий стол.
 */
object LockWallpaper {
    private const val FILE = "lock_wallpaper.img"

    fun file(context: Context) = File(context.filesDir, FILE)

    var version by mutableIntStateOf(0)
        private set

    var image by mutableStateOf<ImageBitmap?>(null)
        private set

    var light by mutableStateOf(false)
        private set

    private var loadedKey: String? = null

    fun hasFile(context: Context) = file(context).let { it.exists() && it.length() > 0 }

    suspend fun save(context: Context, uri: Uri): Boolean {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(context.filesDir, "$FILE.tmp")
                context.contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                CustomWallpaper.decode(tmp, IntSize(64, 64)) ?: error("not an image")
                if (!tmp.renameTo(file(context))) { tmp.copyTo(file(context), overwrite = true); tmp.delete() }
                true
            }.getOrDefault(false)
        }
        if (ok) changed()
        return ok
    }

    suspend fun saveBitmap(context: Context, bitmap: Bitmap): Boolean {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(context.filesDir, "$FILE.tmp")
                tmp.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                if (!tmp.renameTo(file(context))) { tmp.copyTo(file(context), overwrite = true); tmp.delete() }
                true
            }.getOrDefault(false)
        }
        if (ok) changed()
        return ok
    }

    /** Копирует локальный файл (например, сохранённое фото коллекции) в активные обои экрана блокировки. */
    suspend fun saveFile(context: Context, src: File): Boolean {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                if (!src.exists() || src.length() <= 0L) return@runCatching false
                val tmp = File(context.filesDir, "$FILE.tmp")
                src.copyTo(tmp, overwrite = true)
                CustomWallpaper.decode(tmp, IntSize(64, 64)) ?: error("not an image")
                if (!tmp.renameTo(file(context))) { tmp.copyTo(file(context), overwrite = true); tmp.delete() }
                true
            }.getOrDefault(false)
        }
        if (ok) changed()
        return ok
    }

    fun clear(context: Context) {
        runCatching { file(context).delete() }
        changed()
    }

    suspend fun applyToSystemLock(context: Context): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            file(context).inputStream().use {
                android.app.WallpaperManager.getInstance(context).setStream(it, null, true, android.app.WallpaperManager.FLAG_LOCK)
            }
        }.isSuccess
    }

    private fun changed() {
        version++
        loadedKey = null
        image = null
    }

    suspend fun load(context: Context, screen: IntSize) {
        if (screen.width < 2 || screen.height < 2 || !hasFile(context)) return
        val requestedVersion = version
        val key = "$requestedVersion|${screen.width}x${screen.height}"
        if (key == loadedKey && image != null) return
        val decoded = withContext(Dispatchers.IO) { CustomWallpaper.decode(file(context), screen) } ?: return
        val (isLight, ready) = withContext(Dispatchers.Default) {
            val small = Bitmap.createScaledBitmap(decoded, 16, 16, true)
            var sum = 0f
            for (y in 0 until 16) for (x in 0 until 16) {
                val c = small.getPixel(x, y)
                sum += (0.2126f * ((c shr 16) and 0xFF) + 0.7152f * ((c shr 8) and 0xFF) + 0.0722f * (c and 0xFF)) / 255f
            }
            (sum / 256f > 0.62f) to (decoded.copy(Bitmap.Config.HARDWARE, false) ?: decoded).asImageBitmap()
        }
        if (requestedVersion != version) return
        light = isLight
        image = ready
        loadedKey = key
    }
}

/**
 * Свои обои под столом. Листаются вместе со страницами, как системные ([WallpaperBlur.parallax]).
 * [blurred] — под меню приложений, папкой или настройками: поверх плавно проявляется уже размытая копия
 * из кэша стекла, без размытия на каждом кадре.
 */
@Composable
fun LauncherWallpaper(blurred: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val screen = LocalWindowInfo.current.containerSize
    LaunchedEffect(CustomWallpaper.version, screen) { CustomWallpaper.load(context, screen) }
    // Размытая копия для фона под меню и настройками нужна во всех темах, даже где нет стеклянных панелей
    val strength = com.example.expressivelauncher.ui.LocalSettings.current.blurStrength
    LaunchedEffect(CustomWallpaper.version, screen, strength, WallpaperGlass.key) { WallpaperBlur.ensure(context, screen, strength) }
    val image = CustomWallpaper.image ?: return
    val blurAmount by animateFloatAsState(if (blurred) 1f else 0f, label = "wallpaperBlur")
    Canvas(modifier) {
        val (dw, dh) = CustomWallpaper.fit(image.width.toFloat(), image.height.toFloat(), size.width, size.height)
        val x = -WallpaperBlur.parallax * (dw - size.width).coerceAtLeast(0f)
        val offset = IntOffset(x.roundToInt(), 0)
        val dst = IntSize(dw.roundToInt(), dh.roundToInt())
        val frame = WallpaperBlur.frame
        if (blurAmount < 1f || frame == null || frame.image.hasAlpha) {
            drawImage(image, dstOffset = offset, dstSize = dst, filterQuality = FilterQuality.Low)
        }
        if (blurAmount > 0.01f && frame != null) {
            drawImage(
                frame.image,
                dstOffset = IntOffset((-WallpaperBlur.parallax * (frame.wallWidth - size.width).coerceAtLeast(0f)).roundToInt(), 0),
                dstSize = IntSize(frame.wallWidth.roundToInt(), (frame.image.height / frame.scale).roundToInt()),
                alpha = blurAmount,
                filterQuality = FilterQuality.Low,
            )
        }
    }
}

/**
 * Непрозрачный фон экрана поверх стола (выбор виджетов): размытые обои из кэша стекла и затемнение.
 * Стол под таким экраном не просвечивает. Без картинки обоев — сплошной цвет [fallback].
 */
fun Modifier.blurredWallpaperBackground(fallback: androidx.compose.ui.graphics.Color, scrim: Float = 0.35f, sharp: Boolean = false, scrimColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Black): Modifier =
    this.drawBehind {
        val frame = WallpaperBlur.frame
        val image = if (CustomWallpaper.active) CustomWallpaper.image else null
        if (sharp && image != null) {
            // Чёткие обои лаунчера с затемнением (как под настройками): стекло панелей преломляет саму картинку
            val (dw, dh) = CustomWallpaper.fit(image.width.toFloat(), image.height.toFloat(), size.width, size.height)
            val x = -WallpaperBlur.parallax * (dw - size.width).coerceAtLeast(0f)
            drawImage(image, dstOffset = IntOffset(x.roundToInt(), 0), dstSize = IntSize(dw.roundToInt(), dh.roundToInt()), filterQuality = FilterQuality.Low)
            drawRect(scrimColor.copy(alpha = scrim))
        } else if (frame != null) {
            val w = frame.wallWidth
            val h = frame.image.height / frame.scale
            // Покрыть экран целиком: вписанная по высоте картинка может быть ниже экрана — растягиваем
            val k = maxOf(1f, size.height / h, size.width / w)
            val x = -WallpaperBlur.parallax * (w * k - size.width).coerceAtLeast(0f)
            drawImage(
                frame.image,
                dstOffset = IntOffset(x.roundToInt(), 0),
                dstSize = IntSize((w * k).roundToInt(), (h * k).roundToInt()),
                filterQuality = FilterQuality.Low,
            )
            drawRect(scrimColor.copy(alpha = scrim))
        } else {
            drawRect(fallback)
        }
    }
