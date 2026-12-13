package com.example.expressivelauncher.ui.home

import com.example.expressivelauncher.data.LOCK_CLOCK_DEFAULT_MAX_HEIGHT
import com.example.expressivelauncher.data.LOCK_CLOCK_GLASS_MAX_HEIGHT

/** Existing height settings keep their appearance, with extra travel above the old maximum. */
internal class LockClockSize(width: Float, height: Float) {
    private val normal = minOf(width * 1.08f, height * 0.411f).coerceAtLeast(1f)
    private val minimum = minOf(normal * 0.65f, 86f)
    private val previousMax = minOf(width * 1.44f, height * 0.55f).coerceAtLeast(normal)
    private val maximum = minOf(width * 1.85f, height * 0.69f).coerceAtLeast(previousMax)

    fun heightFor(scale: Float): Float = when {
        scale <= 1.35f -> interpolate(scale, 0.7f, 1.35f, minimum, normal)
        scale <= LOCK_CLOCK_DEFAULT_MAX_HEIGHT ->
            interpolate(scale, 1.35f, LOCK_CLOCK_DEFAULT_MAX_HEIGHT, normal, previousMax)
        else -> interpolate(scale, LOCK_CLOCK_DEFAULT_MAX_HEIGHT, LOCK_CLOCK_GLASS_MAX_HEIGHT, previousMax, maximum)
    }

    fun scaleFor(dp: Float): Float = when {
        dp <= normal -> interpolate(dp, minimum, normal, 0.7f, 1.35f)
        dp <= previousMax -> interpolate(dp, normal, previousMax, 1.35f, LOCK_CLOCK_DEFAULT_MAX_HEIGHT)
        else -> interpolate(dp, previousMax, maximum, LOCK_CLOCK_DEFAULT_MAX_HEIGHT, LOCK_CLOCK_GLASS_MAX_HEIGHT)
    }

    private fun interpolate(value: Float, start: Float, end: Float, low: Float, high: Float): Float {
        if (end <= start) return low
        val fraction = ((value - start) / (end - start)).coerceIn(0f, 1f)
        return low + (high - low) * fraction
    }
}

/** Space left between the system bars, in dp. Keep the notification deck clear of both controls. */
internal fun lockClockRoom(
    available: Float,
    unlockSpace: Float,
    fontScale: Float,
    widgets: Int,
    notifications: Boolean,
    compact: Boolean,
): Float {
    val scale = fontScale.coerceAtLeast(1f)
    val controls = if (compact) 50f else 84f
    val header = if (compact) 14f + 24f * scale else 32f + 30f * scale
    val widgetRows = (widgets + 1) / 2
    val widgetSpace = if (widgets == 0) 0f else 12f + widgetRows * (12f + 24f * scale)
    val deck = if (compact || !notifications) 0f else 72f + 64f * scale
    return (available - unlockSpace - controls - header - widgetSpace - deck).coerceAtLeast(48f)
}
