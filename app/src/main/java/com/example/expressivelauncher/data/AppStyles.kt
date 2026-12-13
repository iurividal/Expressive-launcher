package com.example.expressivelauncher.data

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONObject

/**
 * Свой вид одного приложения: форма значка, размер, название и подпись. null — как у всех (из общих настроек).
 * Картинка значка хранится отдельно — это «Сменить значок» в [AppRepository].
 */
data class AppStyle(
    val shape: IconShape? = null,
    /** Масштаб значка, 0.6..1.4; 1 — как у всех. */
    val scale: Float = 1f,
    /** Ширина растянутой плитки приложения (1×2, 2×1, 2×2 и т. д.), 0.55..1.0. */
    val tileWidthScale: Float = 1f,
    /** Высота / толщина растянутой плитки приложения (1×2, 2×1, 2×2 и т. д.), 0.55..1.0. */
    val tileHeightScale: Float = 1f,
    val label: String? = null,
    val hideLabel: Boolean = false,
    val themedBackground: Int? = null,
    val themedForeground: Int? = null,
    /** Идентификатор набора значков (pack:... / file:...) для отдельной иконки этого приложения. */
    val iconPackId: String? = null,
    /** Имя ресурса/файла значка внутри [iconPackId]. */
    val iconDrawable: String? = null,
) {
    val isDefault: Boolean
        get() = shape == null && scale == 1f && tileWidthScale == 1f && tileHeightScale == 1f &&
            label.isNullOrBlank() && !hideLabel &&
            themedBackground == null && themedForeground == null &&
            iconPackId.isNullOrBlank() && iconDrawable.isNullOrBlank()
}

/** Настройки вида приложений по ключу приложения. Состояние Compose: изменения сразу видны на столе и в меню. */
object AppStyles {
    private const val PREFS = "app_styles"
    private val map = mutableStateMapOf<String, AppStyle>()
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for ((key, value) in prefs.all) {
            val json = (value as? String)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: continue
            map[key] = AppStyle(
                shape = json.optString("shape").takeIf { it.isNotEmpty() }?.let { n -> IconShape.entries.firstOrNull { it.name == n } },
                scale = json.optDouble("scale", 1.0).toFloat().coerceIn(0.6f, 1.4f),
                tileWidthScale = json.optDouble("tileWidth", 1.0).toFloat().coerceIn(0.55f, 1f),
                tileHeightScale = json.optDouble("tileHeight", 1.0).toFloat().coerceIn(0.55f, 1f),
                label = json.optString("label").takeIf { it.isNotBlank() },
                hideLabel = json.optBoolean("hideLabel", false),
                themedBackground = json.optInt("themedBackground").takeUnless { json.isNull("themedBackground") },
                themedForeground = json.optInt("themedForeground").takeUnless { json.isNull("themedForeground") },
                iconPackId = json.optString("iconPackId").takeIf { it.isNotBlank() },
                iconDrawable = json.optString("iconDrawable").takeIf { it.isNotBlank() },
            )
        }
    }

    fun of(key: String): AppStyle? = map[key]

    fun snapshotAll(): Map<String, AppStyle?> = map.toMap()

    /** Сбрасывает индивидуальные формы значков (при глобальной смене формы через Kumo). */
    fun clearCustomShapes(context: Context): Map<String, AppStyle?> {
        val before = HashMap<String, AppStyle?>()
        for ((key, style) in map.toList()) {
            if (style.shape != null) {
                before[key] = style
                set(context, key, style.copy(shape = null))
            }
        }
        return before
    }

    fun set(context: Context, key: String, style: AppStyle) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (style.isDefault) {
            map.remove(key)
            prefs.remove(key)
        } else {
            map[key] = style
            prefs.putString(key, JSONObject().apply {
                style.shape?.let { put("shape", it.name) }
                put("scale", style.scale.toDouble())
                put("tileWidth", style.tileWidthScale.toDouble())
                put("tileHeight", style.tileHeightScale.toDouble())
                style.label?.takeIf { it.isNotBlank() }?.let { put("label", it) }
                put("hideLabel", style.hideLabel)
                style.themedBackground?.let { put("themedBackground", it) }
                style.themedForeground?.let { put("themedForeground", it) }
                style.iconPackId?.takeIf { it.isNotBlank() }?.let { put("iconPackId", it) }
                style.iconDrawable?.takeIf { it.isNotBlank() }?.let { put("iconDrawable", it) }
            }.toString())
        }
        prefs.apply()
    }
}

/** Название приложения с учётом своего имени. */
val AppInfo.displayLabel: String get() = AppStyles.of(key)?.label ?: label
