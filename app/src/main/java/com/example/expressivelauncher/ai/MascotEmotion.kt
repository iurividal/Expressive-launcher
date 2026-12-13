package com.example.expressivelauncher.ai

import androidx.compose.runtime.Immutable

/**
 * 15 эмоциональных состояний персонажа Kumo.
 * Каждое состояние имеет уникальную геометрию корпуса, мимику глаз, век и характер движения.
 */
enum class MascotEmotion(val wireName: String) {
    NEUTRAL("neutral"),
    HAPPY("happy"),
    EXCITED("excited"),
    SAD("sad"),
    ANGRY("angry"),
    ANNOYED("annoyed"),
    SURPRISED("surprised"),
    CONFUSED("confused"),
    EMBARRASSED("embarrassed"),
    CURIOUS("curious"),
    BORED("bored"),
    SLEEPY("sleepy"),
    FOCUSED("focused"),
    IRONIC("ironic"),
    SCARED("scared"),
    ;

    companion object {
        fun fromWire(value: String?): MascotEmotion =
            entries.firstOrNull { it.wireName.equals(value?.trim(), ignoreCase = true) } ?: NEUTRAL
    }
}

enum class MascotGaze(val wireName: String) {
    CENTER("center"),
    UP("up"),
    DOWN("down"),
    LEFT("left"),
    RIGHT("right"),
    INPUT("input"),
    USER("user"),
    AWAY("away"),
    ;

    companion object {
        fun fromWire(value: String?): MascotGaze =
            entries.firstOrNull { it.wireName.equals(value?.trim(), ignoreCase = true) } ?: USER
    }
}

enum class MascotGesture(val wireName: String) {
    NONE("none"),
    NOD("nod"),
    SHAKE("shake"),
    BOUNCE("bounce"),
    SPIN("spin"),
    SHIVER("shiver"),
    YAWN("yawn"),
    TILT("tilt"),
    WINK("wink"),
    CELEBRATE("celebrate"),
    ;

    companion object {
        fun fromWire(value: String?): MascotGesture =
            entries.firstOrNull { it.wireName.equals(value?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class MascotActivity {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    SUCCESS,
    ERROR,
}

/** Структурированная эмоциональная команда от модели (или локальной реакции). */
@Immutable
data class MascotExpression(
    val emotion: MascotEmotion = MascotEmotion.NEUTRAL,
    val intensity: Float = 0.6f,
    val gaze: MascotGaze = MascotGaze.USER,
    val gesture: MascotGesture = MascotGesture.NONE,
    val seq: Int = 0,
)

/**
 * Полная процедурная поза персонажа для плавной spring-интерполяции между эмоциями.
 */
@Immutable
data class EmotionPose(
    /** Выбор целевой формы морфинга корпуса: 0 = 12-зубчатое печенье, 1 = острая звезда, 2 = мягкий пухлый круг, 3 = 8-лепестковый цветок. */
    val morphShape: Int = 0,
    val morphWeight: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val bodyTiltDeg: Float = 0f,
    val leftEyeScaleX: Float = 1f,
    val leftEyeScaleY: Float = 1f,
    val rightEyeScaleX: Float = 1f,
    val rightEyeScaleY: Float = 1f,
    /** Наклон глаз в градусах (как в Rectangle 7/8.svg — 8°). */
    val leftEyeTiltDeg: Float = 8f,
    val rightEyeTiltDeg: Float = 8f,
    /** Верхние веки (0 — открыты, 0.85 — почти закрыты). */
    val leftUpperLid: Float = 0f,
    val rightUpperLid: Float = 0f,
    /** Угол верхнего века: >0 — игровая злость (\ /), <0 — грусть/тревога (/ \). */
    val upperLidAngleDeg: Float = 0f,
    /** Нижнее «улыбчивое» веко (0..0.75), приподнимающееся снизу как щёчки при смехе. */
    val lowerSmileLid: Float = 0f,
    /** Румянец (для смущения и радости). */
    val blushAlpha: Float = 0f,
    /** Искры восторга вокруг корпуса. */
    val sparkleAlpha: Float = 0f,
    /** Лёгкий сдвиг оттенка корпуса в градусах HCT для эмоциональной окраски. */
    val hueShiftDeg: Float = 0f,
    /** Коэффициент дрожи/вибрации (для игривой злости или испуга). */
    val tremor: Float = 0f,
    /** Амплитуда дыхания. */
    val breathAmp: Float = 0.022f,
)

fun poseFor(emotion: MascotEmotion, rawIntensity: Float): EmotionPose {
    val k = rawIntensity.coerceIn(0.15f, 1f)
    fun mix(neutral: Float, full: Float): Float = neutral + (full - neutral) * k
    return when (emotion) {
        MascotEmotion.NEUTRAL -> EmotionPose(
            morphShape = 0, morphWeight = 0f,
            scaleX = 1f, scaleY = 1f, bodyTiltDeg = 0f,
            leftEyeTiltDeg = 8f, rightEyeTiltDeg = 8f,
            breathAmp = 0.022f,
        )
        MascotEmotion.HAPPY -> EmotionPose(
            morphShape = 3, morphWeight = mix(0f, 0.25f),
            scaleX = mix(1f, 1.05f), scaleY = mix(1f, 0.96f),
            bodyTiltDeg = mix(0f, -4f),
            leftEyeScaleX = 1.05f, leftEyeScaleY = mix(1f, 0.88f),
            rightEyeScaleX = 1.05f, rightEyeScaleY = mix(1f, 0.88f),
            leftEyeTiltDeg = 6f, rightEyeTiltDeg = 6f,
            lowerSmileLid = mix(0.25f, 0.56f),
            blushAlpha = mix(0.12f, 0.34f),
            hueShiftDeg = mix(0f, 12f),
            breathAmp = 0.032f,
        )
        MascotEmotion.EXCITED -> EmotionPose(
            morphShape = 1, morphWeight = mix(0.1f, 0.45f),
            scaleX = mix(1f, 1.08f), scaleY = mix(1f, 1.06f),
            bodyTiltDeg = mix(0f, -6f),
            leftEyeScaleX = mix(1f, 1.18f), leftEyeScaleY = mix(1f, 1.15f),
            rightEyeScaleX = mix(1f, 1.18f), rightEyeScaleY = mix(1f, 1.15f),
            leftEyeTiltDeg = 5f, rightEyeTiltDeg = 5f,
            lowerSmileLid = mix(0.18f, 0.42f),
            blushAlpha = mix(0.18f, 0.42f),
            sparkleAlpha = mix(0.3f, 1f),
            hueShiftDeg = mix(0f, 22f),
            breathAmp = 0.042f,
        )
        MascotEmotion.SAD -> EmotionPose(
            morphShape = 2, morphWeight = mix(0.15f, 0.55f),
            scaleX = mix(1f, 1.06f), scaleY = mix(1f, 0.91f),
            bodyTiltDeg = mix(0f, 5f),
            leftEyeScaleX = 0.96f, leftEyeScaleY = mix(1f, 0.84f),
            rightEyeScaleX = 0.96f, rightEyeScaleY = mix(1f, 0.84f),
            leftEyeTiltDeg = 4f, rightEyeTiltDeg = 12f,
            leftUpperLid = mix(0.15f, 0.42f), rightUpperLid = mix(0.15f, 0.42f),
            upperLidAngleDeg = mix(-8f, -24f),
            hueShiftDeg = mix(0f, -18f),
            breathAmp = 0.015f,
        )
        MascotEmotion.ANGRY -> EmotionPose(
            morphShape = 1, morphWeight = mix(0.3f, 0.85f),
            scaleX = mix(1f, 1.06f), scaleY = mix(1f, 0.95f),
            bodyTiltDeg = mix(0f, -3f),
            leftEyeScaleX = 1.04f, leftEyeScaleY = mix(1f, 0.80f),
            rightEyeScaleX = 1.04f, rightEyeScaleY = mix(1f, 0.80f),
            leftEyeTiltDeg = 12f, rightEyeTiltDeg = 2f,
            leftUpperLid = mix(0.24f, 0.52f), rightUpperLid = mix(0.24f, 0.52f),
            upperLidAngleDeg = mix(12f, 28f),
            hueShiftDeg = mix(0f, -34f),
            tremor = mix(0.15f, 0.55f),
            breathAmp = 0.036f,
        )
        MascotEmotion.ANNOYED -> EmotionPose(
            morphShape = 1, morphWeight = mix(0.12f, 0.42f),
            scaleX = 1.02f, scaleY = 0.97f,
            bodyTiltDeg = mix(0f, 4f),
            leftEyeScaleX = 1.02f, leftEyeScaleY = mix(1f, 0.72f),
            rightEyeScaleX = 1.02f, rightEyeScaleY = mix(1f, 0.78f),
            leftEyeTiltDeg = 9f, rightEyeTiltDeg = 6f,
            leftUpperLid = mix(0.25f, 0.52f), rightUpperLid = mix(0.18f, 0.42f),
            upperLidAngleDeg = mix(6f, 16f),
            hueShiftDeg = mix(0f, -16f),
            breathAmp = 0.018f,
        )
        MascotEmotion.SURPRISED -> EmotionPose(
            morphShape = 2, morphWeight = mix(0.2f, 0.65f),
            scaleX = mix(1f, 0.96f), scaleY = mix(1f, 1.11f),
            bodyTiltDeg = 0f,
            leftEyeScaleX = mix(1f, 1.24f), leftEyeScaleY = mix(1f, 1.26f),
            rightEyeScaleX = mix(1f, 1.24f), rightEyeScaleY = mix(1f, 1.26f),
            leftEyeTiltDeg = 4f, rightEyeTiltDeg = 4f,
            sparkleAlpha = mix(0.1f, 0.45f),
            breathAmp = 0.026f,
        )
        MascotEmotion.CONFUSED -> EmotionPose(
            morphShape = 3, morphWeight = mix(0.15f, 0.48f),
            scaleX = 1f, scaleY = 1f,
            bodyTiltDeg = mix(4f, 11f),
            leftEyeScaleX = 1.12f, leftEyeScaleY = 1.12f,
            rightEyeScaleX = 0.88f, rightEyeScaleY = 0.78f,
            leftEyeTiltDeg = 4f, rightEyeTiltDeg = 13f,
            leftUpperLid = 0.05f, rightUpperLid = mix(0.18f, 0.38f),
            upperLidAngleDeg = -8f,
            breathAmp = 0.02f,
        )
        MascotEmotion.EMBARRASSED -> EmotionPose(
            morphShape = 2, morphWeight = mix(0.15f, 0.48f),
            scaleX = mix(1f, 1.04f), scaleY = mix(1f, 0.94f),
            bodyTiltDeg = mix(3f, 8f),
            leftEyeScaleX = 0.94f, leftEyeScaleY = mix(1f, 0.82f),
            rightEyeScaleX = 0.94f, rightEyeScaleY = mix(1f, 0.82f),
            leftEyeTiltDeg = 6f, rightEyeTiltDeg = 10f,
            lowerSmileLid = mix(0.14f, 0.32f),
            blushAlpha = mix(0.45f, 0.95f),
            hueShiftDeg = mix(0f, 18f),
            breathAmp = 0.028f,
        )
        MascotEmotion.CURIOUS -> EmotionPose(
            morphShape = 3, morphWeight = mix(0.1f, 0.38f),
            scaleX = 0.98f, scaleY = 1.04f,
            bodyTiltDeg = mix(-5f, -12f),
            leftEyeScaleX = 1.10f, leftEyeScaleY = 1.14f,
            rightEyeScaleX = 0.98f, rightEyeScaleY = 1.04f,
            leftEyeTiltDeg = 6f, rightEyeTiltDeg = 10f,
            breathAmp = 0.026f,
        )
        MascotEmotion.BORED -> EmotionPose(
            morphShape = 2, morphWeight = mix(0.15f, 0.40f),
            scaleX = mix(1f, 1.05f), scaleY = mix(1f, 0.94f),
            bodyTiltDeg = mix(2f, 5f),
            leftEyeScaleX = 1f, leftEyeScaleY = 0.92f,
            rightEyeScaleX = 1f, rightEyeScaleY = 0.92f,
            leftUpperLid = mix(0.32f, 0.56f), rightUpperLid = mix(0.32f, 0.56f),
            upperLidAngleDeg = 0f,
            breathAmp = 0.014f,
        )
        MascotEmotion.SLEEPY -> EmotionPose(
            morphShape = 2, morphWeight = mix(0.25f, 0.65f),
            scaleX = mix(1f, 1.07f), scaleY = mix(1f, 0.91f),
            bodyTiltDeg = mix(3f, 7f),
            leftEyeScaleX = 1f, leftEyeScaleY = 0.82f,
            rightEyeScaleX = 1f, rightEyeScaleY = 0.82f,
            leftUpperLid = mix(0.48f, 0.78f), rightUpperLid = mix(0.48f, 0.78f),
            upperLidAngleDeg = -4f,
            hueShiftDeg = mix(0f, -14f),
            breathAmp = 0.036f,
        )
        MascotEmotion.FOCUSED -> EmotionPose(
            morphShape = 3, morphWeight = mix(0.2f, 0.55f),
            scaleX = 0.99f, scaleY = 1.02f,
            bodyTiltDeg = -2f,
            leftEyeScaleX = 0.96f, leftEyeScaleY = 0.88f,
            rightEyeScaleX = 0.96f, rightEyeScaleY = 0.88f,
            leftUpperLid = mix(0.12f, 0.28f), rightUpperLid = mix(0.12f, 0.28f),
            upperLidAngleDeg = 6f,
            breathAmp = 0.018f,
        )
        MascotEmotion.IRONIC -> EmotionPose(
            morphShape = 0, morphWeight = 0f,
            scaleX = 1.02f, scaleY = 0.99f,
            bodyTiltDeg = mix(-3f, -8f),
            leftEyeScaleX = 1.06f, leftEyeScaleY = 0.76f,
            rightEyeScaleX = 1.04f, rightEyeScaleY = 1.06f,
            leftEyeTiltDeg = 10f, rightEyeTiltDeg = 6f,
            leftUpperLid = mix(0.28f, 0.52f), rightUpperLid = 0.06f,
            lowerSmileLid = mix(0.10f, 0.24f),
            breathAmp = 0.02f,
        )
        MascotEmotion.SCARED -> EmotionPose(
            morphShape = 2, morphWeight = mix(0.2f, 0.55f),
            scaleX = mix(1f, 0.92f), scaleY = mix(1f, 1.09f),
            bodyTiltDeg = 0f,
            leftEyeScaleX = mix(1f, 0.86f), leftEyeScaleY = mix(1f, 1.24f),
            rightEyeScaleX = mix(1f, 0.86f), rightEyeScaleY = mix(1f, 1.24f),
            leftEyeTiltDeg = 3f, rightEyeTiltDeg = 12f,
            leftUpperLid = mix(0.08f, 0.22f), rightUpperLid = mix(0.08f, 0.22f),
            upperLidAngleDeg = mix(-10f, -22f),
            tremor = mix(0.25f, 0.75f),
            breathAmp = 0.032f,
        )
    }
}
