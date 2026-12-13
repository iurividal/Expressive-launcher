package com.example.expressivelauncher.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

@RequiresApi(33)
internal class LockClockGlass(private val wallpaper: Bitmap) {
    private val wallpaperShader = BitmapShader(wallpaper, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
    }
    private var wallpaperWidth = 0
    private var wallpaperHeight = 0
    private var lastOrigin = Offset.Unspecified
    private var lastX = Offset.Unspecified
    private var lastY = Offset.Unspecified
    private var lastTilt = Offset.Unspecified
    private val shader = RuntimeShader(CLOCK_GLASS_AGSL)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = this@LockClockGlass.shader }

    // Reusable ALPHA_8 mask & shader so animating clock compression does zero per-frame bitmap allocations.
    private var maskBitmap: Bitmap? = null
    private var maskCanvas: Canvas? = null
    private var bevelShader: BitmapShader? = null
    private val bevelMatrix = Matrix()
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastMaskBlur = -1f

    // Soft elevation shadow behind transparent glass digits so they stay crisp even on bright white wallpapers.
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(56, 12, 24, 52)
    }
    private var lastShadowDp = -1f
    private var shadowOffsetY = 0f

    fun updateGeometry(path: Path, dp: Float) {
        val bounds = RectF()
        path.computeBounds(bounds, true)
        if (bounds.isEmpty) return

        val glyphCenterX = bounds.centerX()
        val glyphCenterY = bounds.centerY()
        val glyphW = bounds.width().coerceAtLeast(1f)
        val glyphH = bounds.height().coerceAtLeast(1f)
        val glyphTop = bounds.top

        // Generous convex bevel radius scaled sensibly for both compact and full-size clocks.
        val blurPx = (7.2f * dp).coerceAtMost(minOf(glyphW, glyphH) * 0.16f).coerceAtLeast(2.6f * dp)
        val pad = blurPx * 2.8f
        val left = floor(bounds.left - pad)
        val top = floor(bounds.top - pad)
        val width = ceil(bounds.right + pad - left).coerceAtLeast(1f)
        val height = ceil(bounds.bottom + pad - top).coerceAtLeast(1f)
        val scale = minOf(1f, 320f / maxOf(width, height))
        val targetW = ceil(width * scale).toInt().coerceAtLeast(1)
        val targetH = ceil(height * scale).toInt().coerceAtLeast(1)

        var bmp = maskBitmap
        if (bmp == null || bmp.width < targetW || bmp.height < targetH ||
            bmp.width > targetW * 2 + 64 || bmp.height > targetH * 2 + 64
        ) {
            bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ALPHA_8)
            maskBitmap = bmp
            maskCanvas = Canvas(bmp)
            bevelShader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
            }
        } else {
            bmp.eraseColor(0)
        }

        val scaledBlur = (blurPx * scale).coerceAtLeast(0.8f)
        if (kotlin.math.abs(scaledBlur - lastMaskBlur) > 0.08f) {
            lastMaskBlur = scaledBlur
            maskPaint.maskFilter = BlurMaskFilter(scaledBlur, BlurMaskFilter.Blur.NORMAL)
        }

        val c = maskCanvas!!
        c.save()
        c.scale(scale, scale)
        c.translate(-left, -top)
        c.drawPath(path, maskPaint)
        c.restore()

        val bevel = bevelShader!!
        bevelMatrix.setScale(1f / scale, 1f / scale)
        bevelMatrix.postTranslate(left, top)
        bevel.setLocalMatrix(bevelMatrix)
        shader.setInputShader("bevel", bevel)

        if (kotlin.math.abs(dp - lastShadowDp) > 0.05f) {
            lastShadowDp = dp
            shadowOffsetY = 2.4f * dp
            shadowPaint.maskFilter = BlurMaskFilter(6.5f * dp, BlurMaskFilter.Blur.NORMAL)
        }

        shader.setFloatUniform("stepPx", maxOf(1.35f / scale, 1.35f * dp))
        shader.setFloatUniform("refraction", 18f * dp)
        shader.setFloatUniform("dp", dp)
        shader.setFloatUniform("boxCenter", glyphCenterX, glyphCenterY)
        shader.setFloatUniform("boxSize", glyphW, glyphH)
        shader.setFloatUniform("boxTop", glyphTop)
    }

    private var lastTint = Color.Unspecified
    private var lastOpacity = -1f

    fun setTint(tint: Color, opacity: Float) {
        if (lastTint == tint && lastOpacity == opacity) return
        lastTint = tint
        lastOpacity = opacity
        shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, opacity.coerceIn(0f, 1f))
    }

    fun draw(
        canvas: Canvas,
        path: Path,
        clock: LayoutCoordinates?,
        wall: LayoutCoordinates?,
        tilt: Offset,
        scaleX: Float = 1f,
        scaleY: Float = 1f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        alpha: Float = 1f,
    ): Boolean {
        if (clock == null || wall == null || !clock.isAttached || !wall.isAttached) return false
        val origin = wall.localPositionOf(clock, Offset(offsetX, offsetY))
        val x = wall.localPositionOf(clock, Offset(offsetX + scaleX, offsetY)) - origin
        val y = wall.localPositionOf(clock, Offset(offsetX, offsetY + scaleY)) - origin
        val (width, height) = wall.size
        if (!origin.x.isFinite() || !origin.y.isFinite() || width <= 0 || height <= 0) return false
        if (width != wallpaperWidth || height != wallpaperHeight) {
            wallpaperWidth = width
            wallpaperHeight = height
            val photoScale = maxOf(width.toFloat() / wallpaper.width, height.toFloat() / wallpaper.height)
            val photoMatrix = Matrix().apply {
                setScale(photoScale, photoScale)
                postTranslate((width - wallpaper.width * photoScale) / 2f, (height - wallpaper.height * photoScale) / 2f)
            }
            wallpaperShader.setLocalMatrix(photoMatrix)
            shader.setInputShader("photo", wallpaperShader)
        }
        if (tilt != lastTilt) {
            lastTilt = tilt
            val lx = -0.58f + tilt.x * 0.32f
            val ly = -0.81f + tilt.y * 0.32f
            val length = hypot(lx, ly).coerceAtLeast(0.001f)
            shader.setFloatUniform("light", lx / length, ly / length)
            shader.setFloatUniform("tiltShift", tilt.x, tilt.y)
        }
        if (origin != lastOrigin) {
            lastOrigin = origin
            shader.setFloatUniform("origin", origin.x, origin.y)
        }
        if (x != lastX || y != lastY) {
            lastX = x
            lastY = y
            shader.setFloatUniform("basisX", x.x, x.y)
            shader.setFloatUniform("basisY", y.x, y.y)
        }

        canvas.save()
        canvas.translate(0f, shadowOffsetY)
        shadowPaint.alpha = (56f * alpha).toInt()
        canvas.drawPath(path, shadowPaint)
        canvas.restore()

        paint.alpha = (255f * alpha).toInt()
        canvas.drawPath(path, paint)
        return true
    }
}

private const val CLOCK_GLASS_AGSL = """
uniform shader photo;
uniform shader bevel;
uniform float2 origin;
uniform float2 basisX;
uniform float2 basisY;
uniform float stepPx;
uniform float refraction;
uniform float dp;
uniform float2 boxCenter;
uniform float2 boxSize;
uniform float boxTop;
uniform float4 tint;
uniform float2 light;
uniform float2 tiltShift;

float3 boostSat(float3 c, float sat) {
    float l = dot(c, float3(0.299, 0.587, 0.114));
    return clamp(mix(float3(l), c, sat), 0.0, 1.0);
}

half4 main(float2 p) {
    float2 dx = float2(stepPx, 0.0);
    float2 dy = float2(0.0, stepPx);
    float2 gradient = float2(
        bevel.eval(p - dx).a - bevel.eval(p + dx).a,
        bevel.eval(p - dy).a - bevel.eval(p + dy).a
    );
    float coverage = float(bevel.eval(p).a);
    float gLen = length(gradient);
    float2 nDir = gradient / max(gLen, 0.055);

    // Full convex liquid-glass lens profile across the rounded digit stroke.
    float edgeDepth = clamp((coverage - 0.44) / 0.50, 0.0, 1.0);
    float t = 1.0 - edgeDepth;
    float bendAmt = pow(t, 1.65);

    // Wallpaper coordinate + optical center magnification + live tilt parallax.
    float2 wallpaper = origin + basisX * p.x + basisY * p.y;
    float2 relCenter = (p - boxCenter) / max(boxSize, float2(1.0));
    float2 centerOff = (-relCenter * (12.0 * dp)) + tiltShift * (12.0 * dp);
    float2 baseUv = wallpaper + basisX * centerOff.x + basisY * centerOff.y;

    // Strong curved-edge refraction + subtle cylindrical core lensing + prismatic RGB dispersion.
    float wallSlope = clamp(gLen * 2.6, 0.0, 1.0);
    float bendPx = bendAmt * refraction + wallSlope * (6.5 * dp);
    float2 bend = (basisX * nDir.x + basisY * nDir.y) * bendPx;
    float rCh = float(photo.eval(baseUv + bend * 1.08).r);
    float gCh = float(photo.eval(baseUv + bend).g);
    float bCh = float(photo.eval(baseUv + bend * 0.92).b);
    // Diffuse the interior of the lens only. Keep the bevel crisp and the wallpaper outside untouched.
    float2 uv = baseUv + bend;
    float2 u = basisX * (dp * 3.2);
    float2 v = basisY * (dp * 3.2);
    float3 crystal = float3(rCh, gCh, bCh);
    float3 diffuse = crystal * 4.0;
    diffuse += 2.0 * float3(photo.eval(uv + u).rgb + photo.eval(uv - u).rgb);
    diffuse += 2.0 * float3(photo.eval(uv + v).rgb + photo.eval(uv - v).rgb);
    diffuse += float3(photo.eval(uv + u + v).rgb + photo.eval(uv - u - v).rgb);
    diffuse += float3(photo.eval(uv + u - v).rgb + photo.eval(uv - u + v).rgb);
    float3 glassBg = boostSat(mix(crystal, diffuse / 16.0, 0.96 - 0.60 * bendAmt), 1.08);

    float bgLum = dot(glassBg, float3(0.2126, 0.7152, 0.0722));
    float lightBg = smoothstep(0.55, 0.90, bgLum);

    float facing = dot(nDir, light);
    float lit = max(facing, 0.0);
    float backLit = max(-facing, 0.0);

    // Colorful Fresnel edge refraction: deepens the wallpaper's own color (never dull grey/black!).
    float3 deepColor = boostSat(glassBg * (0.44 + 0.56 * glassBg), 1.38);
    float3 crystalCool = mix(deepColor, deepColor * float3(0.80, 0.90, 1.04), 0.34 * lightBg);
    float bevelDepth = bendAmt * (0.28 + 0.58 * backLit);
    float3 color = mix(glassBg, crystalCool, bevelDepth * (0.34 + 0.44 * lightBg));

    // Tint is independent of reflections and refraction, even with a fully clear lens.
    color = mix(color, tint.rgb, tint.a);

    // Glossy sky reflection across the upper portion of each glyph.
    float topFrac = clamp(1.0 - (p.y - boxTop) / max(boxSize.y, 1.0), 0.0, 1.0);
    float topSheen = 0.13 * topFrac * topFrac * (1.0 - 0.50 * lightBg);

    // Crisp outer specular rim + curved bevel glossy sheen + opposite-edge internal caustic bounce.
    float rim = 1.0 - smoothstep(0.47, 0.64, coverage);
    float litSpec = rim * (0.32 + 0.88 * pow(lit, 1.8)) + bendAmt * 0.42 * pow(lit, 2.0);
    float caustic = rim * (0.64 * pow(backLit, 2.2)) + bendAmt * 0.22 * pow(backLit, 1.9);
    float glow = litSpec + caustic + topSheen;

    // Crisp inner crystal glass refraction line just behind the bright rim on very bright wallpapers.
    float innerBand = smoothstep(0.56, 0.67, coverage) * (1.0 - smoothstep(0.67, 0.82, coverage));
    color = mix(color, crystalCool * 0.84, innerBand * lightBg * 0.30);

    float3 specColor = mix(float3(1.0), tint.rgb, tint.a * 0.22);
    color = clamp(color + specColor * glow, 0.0, 1.0);

    return half4(half3(color), 1.0);
}
"""
