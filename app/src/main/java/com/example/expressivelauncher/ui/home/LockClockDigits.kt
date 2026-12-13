package com.example.expressivelauncher.ui.home

import android.graphics.CornerPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

private const val DIGIT_WIDTH = 33f
private const val DIGIT_HEIGHT = 132f
private const val SEPARATOR_WIDTH = 13f

private fun clockGlyphs(time: String): String = time.filter { it.isDigit() || it == ':' }

private fun widthFraction(widthSetting: Float): Float = if (widthSetting < 1f) 0.4f + widthSetting * 0.55f else 0.95f + (widthSetting - 1f) * 0.22f

private fun clockTracking(widthSetting: Float, thickness: Float): Float =
    6.2f + (widthSetting - 1f) * 5f + (thickness - 1f).coerceAtLeast(0f) * 4.5f

private fun clockGroupWidth(glyphs: String, tracking: Float): Float =
    glyphs.count { it.isDigit() } * DIGIT_WIDTH + glyphs.count { it == ':' } * SEPARATOR_WIDTH +
        tracking * (glyphs.length - 1)

/**
 * Строит типографически выверенную геометрию цифр часов в стиле SF Pro / SF Rounded (iOS 26):
 * - Плавные кубические кривые Безье (без ломаных углов и «сегментного» вида);
 * - Оптическая компенсация толщины штриха и угла флага «1» на любой высоте (от 82dp до 380dp);
 * - Плавное скругление от 0% (чистый геометрический гротеск) до 100% (округлый SF Rounded);
 * - Гарантированная единая высота всех цифр 0..9 до субпикселя.
 */
internal fun tallClockPath(
    time: String,
    width: Float,
    height: Float,
    widthSetting: Float,
    thickness: Float = 1.15f,
    roundness: Float = 0.75f,
): Path {
    val glyphs = clockGlyphs(time)
    if (glyphs.isEmpty() || width <= 0f || height <= 0f) return Path()
    val thick = thickness.coerceIn(0.5f, 1.9f)
    val rNorm = roundness.coerceIn(0f, 1f)
    val tracking = clockTracking(widthSetting, thick)
    val groupWidth = clockGroupWidth(glyphs, tracking)
    val scaleY = height / DIGIT_HEIGHT
    val widthRatio = if (glyphs.length == 4) 0.83f else 1f
    val scaleX = minOf(width * widthRatio * widthFraction(widthSetting) / groupWidth, scaleY * 2.45f)
    val strokeScale = minOf(scaleX, scaleY * 1.42f)
    val strokeWidthPx = (8.4f * thick * strokeScale).coerceAtMost(13.6f * scaleX)
    val hw = strokeWidthPx * 0.5f

    val topCapY = 5f * scaleY - hw
    val botCapY = 127f * scaleY + hw
    val targetH = (botCapY - topCapY).coerceAtLeast(1f)
    val left = (width - groupWidth * scaleX) / 2f

    // Оптические радиусы скругления замкнутых овалов (0, 6, 8, 9)
    val cornerRx = (3.2f + 11f * rNorm).coerceAtMost(11.5f)
    val aspect = (scaleX / scaleY).coerceIn(0.45f, 2.8f)
    val zeroRy = (cornerRx * aspect).coerceIn(5f, 34f)
    val bowlRy = (cornerRx * aspect * 0.92f).coerceIn(5f, 26f)

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        strokeCap = if (rNorm >= 0.95f) Paint.Cap.ROUND else Paint.Cap.SQUARE
        strokeJoin = Paint.Join.ROUND
    }
    val endCornerRadius = if (rNorm < 0.95f && rNorm > 0.02f) {
        (hw * rNorm * rNorm * rNorm * 0.65f).coerceAtLeast(1f)
    } else 0f
    val smoothPaint = if (endCornerRadius > 0.5f) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            pathEffect = CornerPathEffect(endCornerRadius)
        }
    } else null

    val verticalClamp = Path().apply {
        addRect(-width, topCapY, width * 2f, botCapY, Path.Direction.CW)
    }

    val result = Path().apply {
        fillType = Path.FillType.EVEN_ODD
    }

    fun normalizeHeight(p: Path) {
        val b = RectF()
        p.computeBounds(b, true)
        if (!b.isEmpty && b.height() > 1f) {
            val sy = targetH / b.height()
            val fix = Matrix().apply {
                postTranslate(0f, -b.top)
                postScale(1f, sy)
                postTranslate(0f, topCapY)
            }
            p.transform(fix)
        }
    }

    var x = 0f
    for (glyph in glyphs) {
        val digit = glyph.digitToIntOrNull()
        if (digit == null) {
            val center = left + (x + SEPARATOR_WIDTH / 2f) * scaleX
            val dotR = (5.4f * (0.75f + 0.25f * thick) * strokeScale).coerceAtMost(7.2f * scaleX)
            val dotCorner = dotR * (0.6f + rNorm).coerceAtMost(1f)
            result.addRoundRect(
                center - dotR, 40f * scaleY - dotR,
                center + dotR, 40f * scaleY + dotR,
                dotCorner, dotCorner, Path.Direction.CW,
            )
            result.addRoundRect(
                center - dotR, 92f * scaleY - dotR,
                center + dotR, 92f * scaleY + dotR,
                dotCorner, dotCorner, Path.Direction.CW,
            )
            x += SEPARATOR_WIDTH + tracking
        } else {
            val dx = left + x * scaleX

            fun ringOuter(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float): Path {
                val pl = dx + l * scaleX - hw
                val pt = t * scaleY - hw
                val pr = dx + r * scaleX + hw
                val pb = b * scaleY + hw
                val maxRx = (pr - pl) * 0.5f
                val maxRy = (pb - pt) * 0.5f
                val extra = hw * (0.35f + 0.65f * rNorm)
                val prx = (rx * scaleX + extra).coerceAtMost(maxRx)
                val pry = (ry * scaleY + extra).coerceAtMost(maxRy)
                return Path().apply { addRoundRect(pl, pt, pr, pb, prx, pry, Path.Direction.CW) }
            }

            fun ringInner(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, dir: Path.Direction): Path? {
                val il = dx + l * scaleX + hw
                val it = t * scaleY + hw
                val ir = dx + r * scaleX - hw
                val ib = b * scaleY - hw
                if (ir <= il + 1.5f || ib <= it + 1.5f) return null
                val maxRx = (ir - il) * 0.5f
                val maxRy = (ib - it) * 0.5f
                val irx = ((rx * scaleX - hw * 0.55f).coerceAtLeast(1.5f) * (0.35f + 0.65f * rNorm)).coerceAtMost(maxRx)
                val iry = ((ry * scaleY - hw * 0.55f).coerceAtLeast(1.5f) * (0.35f + 0.65f * rNorm)).coerceAtMost(maxRy)
                return Path().apply { addRoundRect(il, it, ir, ib, irx, iry, dir) }
            }

            fun strokeOpen(skeleton: Path): Path {
                val raw = Path()
                stroke.getFillPath(skeleton, raw)
                raw.op(raw, Path.Op.UNION)
                raw.op(verticalClamp, Path.Op.INTERSECT)
                return if (smoothPaint != null) {
                    Path().also { smoothPaint.getFillPath(raw, it) }
                } else raw
            }

            val m = Matrix().apply {
                setScale(scaleX, scaleY)
                postTranslate(dx, 0f)
            }

            val digitPath = when (digit) {
                0 -> {
                    val body = ringOuter(5f, 5f, 28f, 127f, cornerRx, zeroRy)
                    ringInner(5f, 5f, 28f, 127f, cornerRx, zeroRy, Path.Direction.CCW)?.let { body.addPath(it) }
                    body
                }
                1 -> {
                    // Современная стройная «1» в стиле SF Pro / SF Rounded: наклонный верхний клюв, без громоздкой «подошвы»
                    val flagDrop = (13f * aspect).coerceIn(5f, 22f)
                    val skel = Path().apply {
                        moveTo(7.5f, 5f + flagDrop)
                        lineTo(20f, 5f)
                        lineTo(20f, 127f)
                    }.apply { transform(m) }
                    strokeOpen(skel)
                }
                8 -> {
                    val urx = cornerRx * 0.90f
                    val ury = bowlRy * 0.86f
                    val lry = bowlRy * 0.96f
                    val body = ringOuter(6.5f, 5f, 26.5f, 62f, urx, ury)
                    body.op(ringOuter(5f, 61f, 28f, 127f, cornerRx, lry), Path.Op.UNION)
                    ringInner(6.5f, 5f, 26.5f, 62f, urx, ury, Path.Direction.CW)?.let { body.op(it, Path.Op.DIFFERENCE) }
                    ringInner(5f, 61f, 28f, 127f, cornerRx, lry, Path.Direction.CW)?.let { body.op(it, Path.Op.DIFFERENCE) }
                    body
                }
                6, 9 -> {
                    val archDrop = (10.5f * aspect).coerceIn(5f, 18f)
                    val tailSkel = Path().apply {
                        moveTo(27f, 27f)
                        lineTo(27f, 5f + archDrop)
                        cubicTo(27f, 5f + archDrop * 0.45f, 22.5f, 5f, 16.5f, 5f)
                        cubicTo(10f, 5f, 5f, 5f + archDrop * 0.45f, 5f, 5f + archDrop)
                        lineTo(5f, 92f)
                    }.apply { transform(m) }
                    val tailOut = strokeOpen(tailSkel)
                    val body = ringOuter(5f, 56f, 28f, 127f, cornerRx, bowlRy)
                    body.op(tailOut, Path.Op.UNION)
                    ringInner(5f, 56f, 28f, 127f, cornerRx, bowlRy, Path.Direction.CW)?.let {
                        body.op(it, Path.Op.DIFFERENCE)
                    }
                    if (digit == 9) {
                        val m9 = Matrix().apply {
                            val cx = dx + (DIGIT_WIDTH / 2f) * scaleX
                            val cy = (DIGIT_HEIGHT / 2f) * scaleY
                            setScale(-1f, -1f, cx, cy)
                        }
                        body.transform(m9)
                    }
                    body
                }
                else -> {
                    val skeleton = buildSculptedDigit(digit, aspect).apply { transform(m) }
                    strokeOpen(skeleton)
                }
            }
            normalizeHeight(digitPath)
            result.addPath(digitPath)
            x += DIGIT_WIDTH + tracking
        }
    }
    return result
}

/**
 * Скульптурные кубические кривые Безье для открытых цифр 2, 3, 4, 5, 7 (в стиле SF Pro / SF Rounded).
 */
private fun buildSculptedDigit(digit: Int, aspect: Float): Path = Path().apply {
    when (digit) {
        2 -> {
            // Плавная верхняя дуга и элегантная S-кривая к основанию
            val radius = (11f * aspect).coerceIn(5f, 18f)
            moveTo(5.5f, 30f)
            lineTo(5.5f, 5f + radius)
            cubicTo(5.5f, 5f + radius * 0.45f, 10.5f, 5f, 16.8f, 5f)
            cubicTo(23.5f, 5f, 27.8f, 5f + radius * 0.45f, 27.8f, 5f + radius)
            lineTo(27.8f, 31f)
            cubicTo(27.8f, 57f, 5.5f, 90f, 5.5f, 116f)
            lineTo(5.5f, 127f)
            lineTo(28.2f, 127f)
        }
        3 -> {
            val radius = (11f * aspect).coerceIn(5f, 18f)
            moveTo(6f, 27f)
            lineTo(6f, 5f + radius)
            cubicTo(6f, 5f + radius * 0.45f, 10.5f, 5f, 16.5f, 5f)
            cubicTo(22.5f, 5f, 27f, 5f + radius * 0.45f, 27f, 5f + radius)
            lineTo(27f, 62f - radius)
            cubicTo(27f, 62f - radius * 0.4f, 22f, 62f, 15f, 62f)
            cubicTo(22f, 62f, 28f, 62f + radius * 0.4f, 28f, 62f + radius)
            lineTo(28f, 127f - radius)
            cubicTo(28f, 127f - radius * 0.45f, 23f, 127f, 16.5f, 127f)
            cubicTo(10f, 127f, 5f, 127f - radius * 0.45f, 5f, 127f - radius)
            lineTo(5f, 101f)
        }
        4 -> {
            // Чистая открытая «4» со сбалансированным треугольником
            moveTo(22.8f, 5f)
            lineTo(22.8f, 127f)
            moveTo(21.8f, 6.5f)
            lineTo(5.0f, 86f)
            lineTo(28.5f, 86f)
        }
        5 -> {
            val radius = (11f * aspect).coerceIn(5f, 18f)
            moveTo(27f, 5f)
            lineTo(7f, 5f)
            lineTo(6f, 59f)
            cubicTo(8f, 53f, 12f, 52f, 17f, 52f)
            cubicTo(23.5f, 52f, 28f, 52f + radius * 0.45f, 28f, 52f + radius)
            lineTo(28f, 127f - radius)
            cubicTo(28f, 127f - radius * 0.45f, 23f, 127f, 16.5f, 127f)
            cubicTo(10f, 127f, 5f, 127f - radius * 0.45f, 5f, 127f - radius)
            lineTo(5f, 105f)
        }
        7 -> {
            // Уверенная верхняя перекладина и лёгкий изящный изгиб диагонали
            moveTo(4.8f, 5f)
            lineTo(28.2f, 5f)
            cubicTo(28.2f, 20f, 16.5f, 74f, 11.5f, 127f)
        }
    }
}
