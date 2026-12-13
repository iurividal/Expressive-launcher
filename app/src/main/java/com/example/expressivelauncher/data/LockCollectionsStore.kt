package com.example.expressivelauncher.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Сохранённый вариант экрана блокировки в «Коллекциях»: хранит собственные настройки часов/виджетов/кнопок
 * и свои обои (встроенный пресет [presetName] или локальный файл [photoFile]).
 */
data class LockCollectionEntry(
    val id: String,
    val title: String,
    val options: LockScreenOptions,
    val presetName: String? = null,
    val photoFile: String? = null,
)

object LockCollectionsStore {
    private const val PREFS = "lock_collections"
    private const val KEY_LIST = "items_json"
    private const val KEY_ACTIVE = "active_id"

    fun load(context: Context, currentOptions: LockScreenOptions, defaultPresetName: String?): Pair<List<LockCollectionEntry>, String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LIST, null)
        val parsed = parseList(raw)
        if (parsed.isNotEmpty()) {
            val active = prefs.getString(KEY_ACTIVE, null)?.takeIf { id -> parsed.any { it.id == id } }
                ?: parsed.first().id
            return parsed to active
        }
        // Изначально в коллекциях ровно 1 экран — текущий экран блокировки пользователя
        val initial = LockCollectionEntry(
            id = "primary",
            title = "",
            options = currentOptions,
            presetName = defaultPresetName,
            photoFile = null,
        )
        save(context, listOf(initial), initial.id)
        return listOf(initial) to initial.id
    }

    /** Сбрасывает встроенный пресет у активной коллекции и при наличии файла сохраняет его копию за коллекцией. */
    fun clearActivePreset(context: Context, snapshotSource: File? = null) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val parsed = parseList(prefs.getString(KEY_LIST, null))
        if (parsed.isEmpty()) return
        val active = prefs.getString(KEY_ACTIVE, null)?.takeIf { id -> parsed.any { it.id == id } }
            ?: parsed.first().id
        val snapName = snapshotSource?.takeIf { it.exists() && it.length() > 0L }
            ?.let { snapshotFileForCollection(context, it) }
        val updated = parsed.map { item ->
            if (item.id == active) {
                if (snapName != null && item.photoFile != null && item.photoFile != snapName) {
                    deletePhoto(context, item.photoFile)
                }
                item.copy(presetName = null, photoFile = snapName)
            } else item
        }
        save(context, updated, active)
    }

    /**
     * Защищает коллекции с пользовательским фото (у которых ещё нет отдельного `photoFile`):
     * копирует [fallbackFile] в личный файл коллекции, чтобы смена обоев на встроенные в другой
     * или этой коллекции не уничтожила фото пользователя.
     */
    fun ensurePhotoSnapshotted(
        context: Context,
        items: List<LockCollectionEntry>,
        activeId: String,
        fallbackFile: File?,
    ): List<LockCollectionEntry> {
        val src = fallbackFile?.takeIf { it.exists() && it.length() > 0L } ?: return items
        var changed = false
        val updated = items.map { item ->
            if (item.presetName == null && item.photoFile == null) {
                val copied = snapshotFileForCollection(context, src)
                if (copied != null) {
                    changed = true
                    item.copy(photoFile = copied)
                } else item
            } else item
        }
        if (changed) save(context, updated, activeId)
        return updated
    }

    fun snapshotFileForCollection(context: Context, src: File): String? = runCatching {
        if (!src.exists() || src.length() <= 0L) return null
        val name = "lock_col_${UUID.randomUUID().toString().take(8)}.img"
        val dst = File(context.filesDir, name)
        src.copyTo(dst, overwrite = true)
        name
    }.getOrNull()

    fun save(context: Context, items: List<LockCollectionEntry>, activeId: String) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(item.toJson())
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, arr.toString())
            .putString(KEY_ACTIVE, activeId)
            .apply()
    }

    fun savePhotoForCollection(context: Context, uri: Uri): String? = runCatching {
        val name = "lock_col_${UUID.randomUUID().toString().take(8)}.img"
        val dst = File(context.filesDir, name)
        context.contentResolver.openInputStream(uri)?.use { inp ->
            dst.outputStream().use { out -> inp.copyTo(out) }
        } ?: return null
        name
    }.getOrNull()

    fun photoFile(context: Context, fileName: String?): File? =
        fileName?.takeIf { it.isNotEmpty() }?.let { File(context.filesDir, it) }?.takeIf { it.exists() }

    fun deletePhoto(context: Context, fileName: String?) {
        photoFile(context, fileName)?.delete()
    }

    private fun parseList(raw: String?): List<LockCollectionEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(fromJson(o))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun LockCollectionEntry.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        if (presetName != null) put("presetName", presetName)
        if (photoFile != null) put("photoFile", photoFile)
        put("face", options.face.name)
        put("width", options.width.toDouble())
        put("height", options.height.toDouble())
        put("depth", options.depth.toDouble())
        put("roundness", options.roundness.toDouble())
        put("date", options.date)
        put("battery", options.battery)
        put("alarm", options.alarm)
        put("calendar", options.calendar)
        put("network", options.network)
        put("weekInfo", options.weekInfo)
        put("unlockStyle", options.unlockStyle.name)
        put("unlockShape", options.unlockShape)
        put("fpSize", options.fingerprintSize.toDouble())
        put("fpOffsetY", options.fingerprintOffsetY.toDouble())
        put("notifPos", options.notificationsPosition.toDouble())
        put("useAccent", options.useAccent)
        put("clockColor", options.clockColor)
        put("clockOpacity", options.clockOpacity.toDouble())
        put("clockBlur", options.clockBlur.toDouble())
        put("leftShortcut", options.leftShortcut.name)
        put("rightShortcut", options.rightShortcut.name)
    }

    private fun fromJson(o: JSONObject): LockCollectionEntry {
        val d = LockScreenOptions()
        fun <T : Enum<T>> enumOf(key: String, def: T, values: Array<T>): T {
            val s = o.optString(key, "")
            return values.firstOrNull { it.name == s } ?: def
        }
        val opts = LockScreenOptions(
            enabled = true,
            face = enumOf("face", d.face, LockClockFace.entries.toTypedArray()),
            width = o.optDouble("width", d.width.toDouble()).toFloat().coerceIn(0.6f, 1.2f),
            height = o.optDouble("height", d.height.toDouble()).toFloat().coerceIn(0.7f, LOCK_CLOCK_GLASS_MAX_HEIGHT),
            depth = o.optDouble("depth", d.depth.toDouble()).toFloat().coerceIn(0.5f, 1.9f),
            roundness = o.optDouble("roundness", d.roundness.toDouble()).toFloat().coerceIn(0f, 1f),
            date = o.optBoolean("date", d.date),
            battery = o.optBoolean("battery", d.battery),
            alarm = o.optBoolean("alarm", d.alarm),
            calendar = o.optBoolean("calendar", d.calendar),
            network = o.optBoolean("network", d.network),
            weekInfo = o.optBoolean("weekInfo", d.weekInfo),
            unlockStyle = enumOf("unlockStyle", d.unlockStyle, LockUnlockStyle.entries.toTypedArray()),
            unlockShape = o.optBoolean("unlockShape", d.unlockShape),
            fingerprintSize = o.optDouble("fpSize", d.fingerprintSize.toDouble()).toFloat().coerceIn(0.6f, 1.6f),
            fingerprintOffsetY = o.optDouble("fpOffsetY", d.fingerprintOffsetY.toDouble()).toFloat().coerceIn(-36f, 240f),
            notificationsPosition = o.optDouble("notifPos", d.notificationsPosition.toDouble()).toFloat().coerceIn(0f, 1f),
            useAccent = o.optBoolean("useAccent", d.useAccent),
            clockColor = o.optInt("clockColor", 0),
            clockOpacity = o.optDouble("clockOpacity", d.clockOpacity.toDouble()).toFloat().coerceIn(0f, 1f),
            clockBlur = o.optDouble("clockBlur", d.clockBlur.toDouble()).toFloat().coerceIn(0f, 1f),
            leftShortcut = enumOf("leftShortcut", d.leftShortcut, LockShortcut.entries.toTypedArray()),
            rightShortcut = enumOf("rightShortcut", d.rightShortcut, LockShortcut.entries.toTypedArray()),
        )
        return LockCollectionEntry(
            id = o.optString("id", UUID.randomUUID().toString()),
            title = o.optString("title", ""),
            options = opts,
            presetName = o.optString("presetName", "").takeIf { it.isNotEmpty() },
            photoFile = o.optString("photoFile", "").takeIf { it.isNotEmpty() },
        )
    }
}
