package com.example.expressivelauncher.ai

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings as SysSettings
import android.view.KeyEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.Immutable
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.data.AiButtonPlacement
import com.example.expressivelauncher.data.AiCharacterStyle
import com.example.expressivelauncher.data.AppFont
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.AppLanguage
import com.example.expressivelauncher.data.AppStyle
import com.example.expressivelauncher.data.AppStyles
import com.example.expressivelauncher.data.ClockAlign
import com.example.expressivelauncher.data.ClockStyle
import com.example.expressivelauncher.data.ColorSource
import com.example.expressivelauncher.data.DesktopPlugins
import com.example.expressivelauncher.data.DrawerSort
import com.example.expressivelauncher.data.DrawerStyle
import com.example.expressivelauncher.data.GestureAction
import com.example.expressivelauncher.data.GlassIconStyle
import com.example.expressivelauncher.data.GridLogic
import com.example.expressivelauncher.data.HapticLevel
import com.example.expressivelauncher.data.HomeItem
import com.example.expressivelauncher.data.IconHighlight
import com.example.expressivelauncher.data.IconShape
import com.example.expressivelauncher.data.ItemType
import com.example.expressivelauncher.data.LaunchAnimStyle
import com.example.expressivelauncher.data.LaunchCornerPreset
import com.example.expressivelauncher.data.LauncherStyle
import com.example.expressivelauncher.data.LockClockFace
import com.example.expressivelauncher.data.LockShortcut
import com.example.expressivelauncher.data.LockUnlockStyle
import com.example.expressivelauncher.data.MotionStyle
import com.example.expressivelauncher.data.PageTransition
import com.example.expressivelauncher.data.SearchEngines
import com.example.expressivelauncher.data.SearchLogic
import com.example.expressivelauncher.data.SearchPosition
import com.example.expressivelauncher.data.Settings
import com.example.expressivelauncher.data.ThemeMode
import com.example.expressivelauncher.data.displayLabel
import com.example.expressivelauncher.data.withIconShape
import com.example.expressivelauncher.ui.components.BuiltinWallpaper
import com.example.expressivelauncher.ui.components.CustomWallpaper
import com.example.expressivelauncher.ui.home.HomeActions
import com.example.expressivelauncher.ui.home.SearchLaunch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.random.Random

@Immutable
data class AiToolCall(
    val id: String,
    val name: String,
    val arguments: JSONObject,
)

@Immutable
data class AiActionCard(
    val id: String,
    val toolName: String,
    val title: String,
    val subtitle: String = "",
    val ok: Boolean = true,
    val snapshotId: String? = null,
    val undone: Boolean = false,
)

@Immutable
data class PendingConfirmation(
    val id: String,
    val toolCall: AiToolCall,
    val title: String,
    val description: String,
)

data class ToolExecutionResult(
    val ok: Boolean,
    val summary: String,
    val modelResult: JSONObject,
    val card: AiActionCard? = null,
    val confirmation: PendingConfirmation? = null,
    val closeAssistantAfter: Boolean = false,
)

interface AiHostBridge {
    val currentPage: Int
    fun openDrawer()
    fun openWidgetPicker()
    fun openWallpaperSheet()
    fun launchApp(app: AppInfo)
    fun navigateToPage(page: Int)
}

/**
 * Расширяемый реестр и исполнитель AI Tools для Expressive Launcher.
 *
 * Все действия выполняются строго через существующие методы [LauncherViewModel], [HomeActions],
 * [AppStyles], [DesktopPlugins] и стандартные Android API с валидацией аргументов,
 * подтверждением необратимых операций и поддержкой отмены ([AiUndoManager]).
 */
internal class AiToolExecutor(
    private val context: Context,
    private val vm: LauncherViewModel,
    private val actions: HomeActions,
    private val host: AiHostBridge,
    val undoManager: AiUndoManager,
) {
    private val isRu: Boolean
        get() = context.resources.configuration.locales[0].language.equals("ru", ignoreCase = true)

    fun buildCompactContext(): JSONObject {
        val s = vm.settings.value
        val items = vm.items.value
        return JSONObject().apply {
            put("style", s.style.name)
            put("themeMode", s.themeMode.name)
            put("amoled", s.amoled)
            put("iconShape", s.iconShape.name)
            put("iconScale", (s.iconScale * 100).toInt() / 100.0)
            put("themedIcons", s.themedIcons)
            put("showHomeLabels", s.showHomeLabels)
            put("grid", "${s.columns}x${s.rows}")
            put("showDock", s.showDock)
            put("dockCount", s.dockCount)
            put("clockStyle", s.clockStyle.name)
            put("blurBackground", s.blurBackground)
            put("blurEverywhere", s.blurEverywhere)
            put("pages", GridLogic.pageCount(items))
            put("currentPage", host.currentPage)
            put("widgetsOnHome", items.count { it.type == ItemType.WIDGET })
            put("foldersOnHome", items.count { it.type == ItemType.FOLDER })
            put("canUndo", undoManager.canUndo)
        }
    }

    suspend fun execute(call: AiToolCall, confirmed: Boolean = false): ToolExecutionResult {
        val args = call.arguments
        return when (call.name) {
            "launch_app" -> toolLaunchApp(call.id, args)
            "search_apps" -> toolSearchApps(args)
            "add_app_to_home" -> toolAddAppToHome(call.id, args)
            "remove_home_item" -> toolRemoveHomeItem(call, confirmed)
            "move_home_item" -> toolMoveHomeItem(call.id, args)
            "create_folder" -> toolCreateFolder(call.id, args)
            "rename_folder" -> toolRenameFolder(call.id, args)
            "configure_folder" -> toolConfigureFolder(call.id, args)
            "configure_dock" -> toolConfigureDock(call.id, args)
            "change_theme" -> toolChangeTheme(call.id, args)
            "configure_icons" -> toolConfigureIcons(call.id, args)
            "style_all_icons" -> toolStyleAllIcons(call.id, args)
            "customize_app_icon" -> toolCustomizeAppIcon(call.id, args)
            "batch_customize_icons" -> toolBatchCustomizeIcons(call.id, args)
            "resize_app_tile" -> toolResizeAppTile(call.id, args)
            "set_grid_size" -> toolSetGridSize(call.id, args)
            "configure_fonts" -> toolConfigureFonts(call.id, args)
            "configure_effects" -> toolConfigureEffects(call.id, args)
            "configure_launch_animation" -> toolConfigureLaunchAnimation(call.id, args)
            "configure_clock_and_search" -> toolConfigureClockAndSearch(call.id, args)
            "configure_search_bar" -> toolConfigureSearchBar(call.id, args)
            "configure_drawer" -> toolConfigureDrawer(call.id, args)
            "configure_gestures" -> toolConfigureGestures(call.id, args)
            "configure_haptics" -> toolConfigureHaptics(call.id, args)
            "configure_lockscreen" -> toolConfigureLockscreen(call.id, args)
            "organize_home_screen" -> toolOrganizeHomeScreen(call.id, args)
            "manage_hidden_apps" -> toolManageHiddenApps(call.id, args)
            "change_wallpaper" -> toolChangeWallpaper(call.id, args)
            "apply_desktop_preset" -> toolApplyPreset(call.id, args)
            "configure_assistant" -> toolConfigureAssistant(call.id, args)
            "list_widgets" -> toolListWidgets(args)
            "add_widget" -> toolAddWidget(call.id, args)
            "resize_widget" -> toolResizeWidget(call.id, args)
            "remove_widget" -> toolRemoveWidget(call, confirmed)
            "open_android_settings" -> toolOpenAndroidSettings(call.id, args)
            "set_alarm" -> toolSetAlarm(call.id, args)
            "set_timer" -> toolSetTimer(call.id, args)
            "start_navigation" -> toolStartNavigation(call.id, args)
            "web_search" -> toolWebSearch(call.id, args)
            "device_utility" -> toolDeviceUtility(call, confirmed)
            "control_media" -> toolControlMedia(call.id, args)
            "toggle_flashlight" -> toolToggleFlashlight(call.id, args)
            "get_device_info" -> toolGetDeviceInfo()
            "open_quick_panel" -> toolOpenQuickPanel(call.id, args)
            "clipboard_action" -> toolClipboardAction(call.id, args)
            "share_text" -> toolShareText(call.id, args)
            "camera_action" -> toolCameraAction(call.id, args)
            "system_action" -> toolSystemAction(call.id, args)
            "manage_plugins" -> toolManagePlugins(call.id, args)
            "get_launcher_state" -> toolGetLauncherState(args)
            "undo_action" -> toolUndoAction(call.id, args)
            else -> fail(call.id, call.name, if (isRu) "Неизвестная команда: ${call.name}" else "Unknown tool: ${call.name}")
        }
    }

    // ---------- Приложения ----------

    private fun toolLaunchApp(id: String, args: JSONObject): ToolExecutionResult {
        val query = args.optString("query").trim()
        if (query.isEmpty()) return fail(id, "launch_app", if (isRu) "Не указано название приложения" else "Missing app name")
        val app = resolveApp(query)
            ?: return fail(id, "launch_app", if (isRu) "Приложение «$query» не найдено" else "App '$query' not found")
        host.launchApp(app)
        val title = if (isRu) "Открыто: ${app.displayLabel}" else "Launched ${app.displayLabel}"
        return ok(
            id, "launch_app", title,
            JSONObject().put("ok", true).put("app", app.displayLabel).put("package", app.packageName),
            closeAfter = true,
        )
    }

    private fun toolSearchApps(args: JSONObject): ToolExecutionResult {
        if (!vm.settings.value.aiShareAppList) {
            return ToolExecutionResult(
                ok = false,
                summary = if (isRu) "Доступ к списку приложений отключён в настройках Kumo" else "App list access is disabled in Kumo settings",
                modelResult = JSONObject().put("ok", false).put("error", "app_list_disabled_by_user"),
            )
        }
        val query = args.optString("query").trim()
        val category = args.optString("category").trim().lowercase()
        val all = vm.allApps.value
        val matched = when {
            category.isNotEmpty() && category != "all" -> appsInCategory(category, all)
            query.isNotEmpty() -> {
                val direct = SearchLogic.searchApps(all, query)
                if (direct.isNotEmpty()) direct else listOfNotNull(resolveApp(query))
            }
            else -> all.take(25)
        }.take(20)
        val arr = JSONArray()
        matched.forEach { a -> arr.put(JSONObject().put("name", a.displayLabel).put("package", a.packageName)) }
        return ToolExecutionResult(
            ok = true,
            summary = if (isRu) "Найдено приложений: ${matched.size}" else "Found ${matched.size} apps",
            modelResult = JSONObject().put("ok", true).put("count", matched.size).put("apps", arr),
        )
    }

    private fun toolAddAppToHome(id: String, args: JSONObject): ToolExecutionResult {
        if (vm.settings.value.lockLayout) return fail(id, "add_app_to_home", layoutLockedText())
        val query = args.optString("app_query").trim()
        val app = resolveApp(query) ?: return fail(id, "add_app_to_home", if (isRu) "Не найдено: $query" else "Not found: $query")
        val page = args.optInt("page", host.currentPage).coerceAtLeast(0)
        val snap = recordSnapshot(if (isRu) "Добавлено на стол: ${app.displayLabel}" else "Added ${app.displayLabel}")
        vm.addApp(app, page)
        val title = if (isRu) "Добавлено на стол: ${app.displayLabel}" else "Added ${app.displayLabel} to home"
        return ok(id, "add_app_to_home", title, JSONObject().put("ok", true).put("app", app.displayLabel), snapshotId = snap.id)
    }

    private fun toolRemoveHomeItem(call: AiToolCall, confirmed: Boolean): ToolExecutionResult {
        if (vm.settings.value.lockLayout) return fail(call.id, call.name, layoutLockedText())
        val query = call.arguments.optString("item_query").trim()
        val item = resolveHomeItem(query)
            ?: return fail(call.id, call.name, if (isRu) "Элемент «$query» не найден на столе" else "Item '$query' not found on home")
        val label = itemDisplayName(item)
        if (item.type == ItemType.FOLDER && !confirmed) {
            return ToolExecutionResult(
                ok = false,
                summary = if (isRu) "Требуется подтверждение удаления папки «$label»" else "Confirmation required to remove folder '$label'",
                modelResult = JSONObject().put("ok", false).put("needs_confirmation", true),
                confirmation = PendingConfirmation(
                    id = call.id,
                    toolCall = call,
                    title = if (isRu) "Удалить папку «$label»?" else "Remove folder '$label'?",
                    description = if (isRu) "Папка с ${item.children.size} приложениями будет убрана с рабочего стола (приложения не удалятся)." else "Folder with ${item.children.size} apps will be removed from home screen.",
                ),
            )
        }
        val snap = recordSnapshot(if (isRu) "Убрано со стола: $label" else "Removed $label")
        vm.removeItem(item.id)
        val title = if (isRu) "Убрано со стола: $label" else "Removed $label from home"
        return ok(call.id, call.name, title, JSONObject().put("ok", true).put("removed", label), snapshotId = snap.id)
    }

    private fun toolMoveHomeItem(id: String, args: JSONObject): ToolExecutionResult {
        if (vm.settings.value.lockLayout) return fail(id, "move_home_item", layoutLockedText())
        val query = args.optString("item_query").trim()
        val item = resolveHomeItem(query)
            ?: return fail(id, "move_home_item", if (isRu) "Элемент «$query» не найден на столе" else "Item '$query' not found")
        val s = vm.settings.value
        val page = args.optInt("page", host.currentPage).coerceAtLeast(HomeItem.DOCK)
        val maxCols = if (page == HomeItem.DOCK) s.dockCount else s.columns
        val maxRows = if (page == HomeItem.DOCK) 1 else s.rows
        val x = args.optInt("x", 0).coerceIn(0, (maxCols - 1).coerceAtLeast(0))
        val y = args.optInt("y", 0).coerceIn(0, (maxRows - 1).coerceAtLeast(0))
        val label = itemDisplayName(item)
        val snap = recordSnapshot(if (isRu) "Перемещено: $label" else "Moved $label")
        vm.drop(item.id, page, x, y, merge = false)
        val title = if (isRu) "Перемещено: $label" else "Moved $label"
        return ok(id, "move_home_item", title, JSONObject().put("ok", true).put("item", label).put("page", page).put("x", x).put("y", y), snapshotId = snap.id)
    }

    private fun toolCreateFolder(id: String, args: JSONObject): ToolExecutionResult {
        if (vm.settings.value.lockLayout) return fail(id, "create_folder", layoutLockedText())
        val titleArg = args.optString("title").trim().ifEmpty { if (isRu) "Папка" else "Folder" }
        val large = args.optBoolean("large", false)
        val page = args.optInt("page", host.currentPage).coerceAtLeast(0)
        val category = args.optString("category").trim().lowercase()

        val apps = ArrayList<AppInfo>()
        val queriesArr = args.optJSONArray("app_queries")
        if (queriesArr != null) {
            for (i in 0 until queriesArr.length()) {
                val q = queriesArr.optString(i).trim()
                if (q.isNotEmpty()) resolveApp(q)?.let { apps += it }
            }
        }
        if (apps.size < 2 && category.isNotEmpty()) {
            apps += appsInCategory(category, vm.allApps.value).take(9)
        }
        val uniqueApps = apps.distinctBy { it.key }
        if (uniqueApps.size < 2) {
            return fail(
                id, "create_folder",
                if (isRu) "Для папки нужно хотя бы 2 установленных приложения (найдено: ${uniqueApps.size})"
                else "Need at least 2 installed apps for a folder (found ${uniqueApps.size})",
            )
        }
        val snap = recordSnapshot(if (isRu) "Создана папка «$titleArg»" else "Created folder '$titleArg'")
        val folder = vm.createFolder(titleArg, uniqueApps.map { it.key }, large = large, page = page)
            ?: return fail(id, "create_folder", if (isRu) "Не удалось создать папку" else "Failed to create folder")
        host.navigateToPage(folder.page)
        val title = if (isRu) "Создана папка «$titleArg» (${uniqueApps.size})" else "Created folder '$titleArg' (${uniqueApps.size})"
        return ok(
            id, "create_folder", title,
            JSONObject().put("ok", true).put("title", titleArg).put("count", uniqueApps.size).put("page", folder.page),
            snapshotId = snap.id,
        )
    }

    private fun toolRenameFolder(id: String, args: JSONObject): ToolExecutionResult {
        val currentName = args.optString("current_name").trim()
        val newName = args.optString("new_name").trim()
        if (newName.isEmpty()) return fail(id, "rename_folder", if (isRu) "Пустое название папки" else "Empty folder name")
        val folder = vm.items.value.firstOrNull {
            it.type == ItemType.FOLDER && (currentName.isEmpty() || it.title.equals(currentName, ignoreCase = true) || it.title.contains(currentName, ignoreCase = true))
        } ?: return fail(id, "rename_folder", if (isRu) "Папка «$currentName» не найдена" else "Folder '$currentName' not found")
        val snap = recordSnapshot(if (isRu) "Переименована папка в «$newName»" else "Renamed folder to '$newName'")
        vm.renameFolder(folder.id, newName)
        return ok(id, "rename_folder", if (isRu) "Папка названа «$newName»" else "Renamed folder to '$newName'", JSONObject().put("ok", true), snapshotId = snap.id)
    }

    private fun toolConfigureDock(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Изменены настройки дока" else "Updated dock")
        val changes = ArrayList<String>()
        vm.updateSettings { s ->
            var n = s
            if (args.has("show")) { val v = args.getBoolean("show"); n = n.copy(showDock = v); changes += if (isRu) (if (v) "док показан" else "док скрыт") else (if (v) "dock shown" else "dock hidden") }
            if (args.has("background")) { val v = args.getBoolean("background"); n = n.copy(dockBackground = v); changes += if (isRu) (if (v) "фон дока вкл" else "фон дока выкл") else "dock background" }
            if (args.has("opacity")) { val v = args.getDouble("opacity").toFloat().coerceIn(0f, 1f); n = n.copy(dockOpacity = v); changes += "${(v * 100).toInt()}%" }
            if (args.has("radius")) { val v = args.getInt("radius").coerceIn(8, 48); n = n.copy(dockRadius = v); changes += "${v}dp" }
            if (args.has("height")) { val v = args.getInt("height").coerceIn(64, 112); n = n.copy(dockHeight = v); changes += "${v}dp" }
            if (args.has("count")) { val v = args.getInt("count").coerceIn(3, 6); n = n.copy(dockCount = v); changes += if (isRu) "$v слотов" else "$v slots" }
            n
        }
        val addQuery = args.optString("add_app").trim()
        if (addQuery.isNotEmpty()) {
            val app = resolveApp(addQuery)
            if (app != null && vm.addAppToDock(app)) {
                changes += if (isRu) "+ ${app.displayLabel}" else "+ ${app.displayLabel}"
            } else {
                return fail(id, "configure_dock", if (isRu) "Не удалось добавить «$addQuery» в док (возможно, док заполнен)" else "Could not add '$addQuery' to dock")
            }
        }
        val removeQuery = args.optString("remove_app").trim()
        if (removeQuery.isNotEmpty()) {
            val dockItem = vm.items.value.firstOrNull { it.inDock && itemDisplayName(it).contains(removeQuery, ignoreCase = true) }
            if (dockItem != null) {
                vm.removeItem(dockItem.id)
                changes += "− ${itemDisplayName(dockItem)}"
            }
        }
        val title = if (isRu) "Док обновлён" else "Dock updated"
        val sub = changes.joinToString(" · ")
        return ok(id, "configure_dock", title, JSONObject().put("ok", true).put("changes", sub), subtitle = sub, snapshotId = snap.id)
    }

    // ---------- Внешний вид ----------

    private fun toolChangeTheme(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Изменена тема оформления" else "Theme changed")
        val changes = ArrayList<String>()
        vm.updateSettings { s ->
            var n = s
            args.optString("style").takeIf { it.isNotEmpty() }?.let { raw ->
                LauncherStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { st ->
                    n = n.copy(style = st)
                    changes += when (st) {
                        LauncherStyle.EXPRESSIVE -> "Material 3 Expressive"
                        LauncherStyle.LIQUID_GLASS -> "Liquid Glass"
                        LauncherStyle.LITE -> "Material You Lite"
                    }
                }
            }
            args.optString("mode").takeIf { it.isNotEmpty() }?.let { raw ->
                ThemeMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { m ->
                    n = n.copy(themeMode = m)
                    changes += when (m) {
                        ThemeMode.DARK -> if (isRu) "Тёмная" else "Dark"
                        ThemeMode.LIGHT -> if (isRu) "Светлая" else "Light"
                        ThemeMode.SYSTEM -> if (isRu) "Системная" else "System"
                    }
                }
            }
            if (args.has("amoled")) {
                val v = args.getBoolean("amoled")
                n = n.copy(amoled = v)
                if (v) changes += "AMOLED"
            }
            args.optString("color_source").takeIf { it.isNotEmpty() }?.let { raw ->
                ColorSource.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { cs ->
                    n = n.copy(colorSource = cs)
                    changes += if (cs == ColorSource.WALLPAPER) (if (isRu) "Цвета обоев" else "Dynamic colors") else (if (isRu) "Свой цвет" else "Custom accent")
                }
            }
            args.optString("seed_hex").takeIf { it.isNotEmpty() }?.let { hex ->
                parseHexColor(hex)?.let { c ->
                    n = n.copy(colorSource = ColorSource.CUSTOM, seedColor = c)
                    changes += hex.uppercase()
                }
            }
            args.optString("palette_style").takeIf { it.isNotEmpty() }?.let { p ->
                val idx = when (p.lowercase()) {
                    "tonal" -> 0; "exact", "fidelity" -> 1; "vibrant" -> 2; "expressive" -> 3
                    "rainbow" -> 4; "fruit" -> 5; "neutral" -> 6; "mono", "monochrome" -> 7
                    else -> -1
                }
                if (idx >= 0) {
                    n = n.copy(colorSource = ColorSource.CUSTOM, paletteStyle = idx)
                    changes += p
                }
            }
            if (args.has("contrast")) {
                val c = args.getDouble("contrast").toFloat().coerceIn(0f, 1f)
                n = n.copy(colorSource = ColorSource.CUSTOM, contrast = c)
            }
            n
        }
        val sub = changes.joinToString(" · ")
        val title = if (isRu) "Тема обновлена" else "Theme updated"
        return ok(id, "change_theme", title, JSONObject().put("ok", true).put("changes", sub), subtitle = sub, snapshotId = snap.id)
    }

    private fun toolConfigureIcons(id: String, args: JSONObject): ToolExecutionResult {
        val prevSettings = vm.settings.value
        val prevItems = vm.items.value
        val changes = ArrayList<String>()
        var clearedStyles: Map<String, AppStyle?> = emptyMap()
        vm.updateSettings { s ->
            var n = s
            args.optString("shape").takeIf { it.isNotEmpty() }?.let { raw ->
                IconShape.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { sh ->
                    n = n.withIconShape(n.style, sh)
                    clearedStyles = AppStyles.clearCustomShapes(context)
                    changes += sh.name.lowercase().replace('_', ' ')
                }
            }
            if (args.has("scale")) {
                val sc = args.getDouble("scale").toFloat().coerceIn(0.70f, 1.30f)
                n = n.copy(iconScale = sc)
                changes += "${(sc * 100).toInt()}%"
            } else if (args.has("delta")) {
                val sc = (n.iconScale + args.getDouble("delta").toFloat()).coerceIn(0.70f, 1.30f)
                n = n.copy(iconScale = sc)
                changes += "${(sc * 100).toInt()}%"
            }
            if (args.has("themed_icons")) {
                val v = args.getBoolean("themed_icons")
                n = n.copy(themedIcons = v)
                changes += if (isRu) (if (v) "Тематические вкл" else "Тематические выкл") else (if (v) "Themed on" else "Themed off")
            }
            if (args.has("themed_bg_preset")) n = n.copy(themedIconColors = args.getInt("themed_bg_preset").coerceIn(0, 3))
            if (args.has("themed_fg_preset")) n = n.copy(themedIconFgColors = args.getInt("themed_fg_preset").coerceIn(-1, 3))
            if (args.has("show_home_labels")) {
                val v = args.getBoolean("show_home_labels")
                n = n.copy(showHomeLabels = v)
                changes += if (isRu) (if (v) "Подписи вкл" else "Подписи скрыты") else (if (v) "Labels on" else "Labels hidden")
            }
            if (args.has("show_drawer_labels")) n = n.copy(drawerLabels = args.getBoolean("show_drawer_labels"))
            if (args.has("label_scale")) n = n.copy(labelScale = args.getDouble("label_scale").toFloat().coerceIn(0.8f, 1.3f))
            if (args.has("label_lines")) n = n.copy(labelLines = args.getInt("label_lines").coerceIn(1, 2))
            if (args.has("show_badges")) n = n.copy(showBadges = args.getBoolean("show_badges"))
            n
        }
        val snap = AiSnapshot(
            summary = if (isRu) "Изменены настройки иконок" else "Icons updated",
            settings = prevSettings,
            items = prevItems,
            appStyles = clearedStyles,
        )
        undoManager.push(snap)
        val sub = changes.joinToString(" · ")
        val title = if (isRu) "Иконки обновлены" else "Icons updated"
        return ok(id, "configure_icons", title, JSONObject().put("ok", true).put("changes", sub), subtitle = sub, snapshotId = snap.id)
    }

    /**
     * Назначает разную / случайную / чередующуюся форму (и при желании цвета) КАЖДОЙ иконке за один шаг
     * или сбрасывает все индивидуальные стили. Полностью откатывается по «Отменить».
     */
    private fun toolStyleAllIcons(id: String, args: JSONObject): ToolExecutionResult {
        val mode = args.optString("mode", "random").trim().lowercase()
        val scope = args.optString("scope", "home").trim().lowercase()
        val noAdjacent = args.optBoolean("no_adjacent_repeat", true)
        val randomColors = args.optBoolean("random_colors", false)
        val customScale = if (args.has("scale")) args.getDouble("scale").toFloat().coerceIn(0.65f, 1.35f) else null

        val items = vm.items.value
        val curPage = host.currentPage
        val targetAppKeys: List<String> = when (scope) {
            "page" -> items.filter { it.type == ItemType.APP && it.page == curPage }.sortedWith(compareBy({ it.y }, { it.x })).mapNotNull { it.appKey }
            "dock" -> items.filter { it.type == ItemType.APP && it.inDock }.sortedBy { it.x }.mapNotNull { it.appKey }
            "all" -> vm.allApps.value.map { it.key }
            else -> items.filter { it.type == ItemType.APP }
                .sortedWith(compareBy({ it.page }, { it.y }, { it.x }))
                .mapNotNull { it.appKey }
                .plus(items.filter { it.type == ItemType.FOLDER }.flatMap { it.children })
                .distinct()
        }
        if (targetAppKeys.isEmpty()) {
            return fail(id, "style_all_icons", if (isRu) "Нет иконок для изменения" else "No icons found to style")
        }

        val beforeStyles = HashMap<String, AppStyle?>()
        for (k in targetAppKeys) beforeStyles[k] = AppStyles.of(k)

        if (mode == "reset") {
            val allBefore = AppStyles.snapshotAll()
            for (k in allBefore.keys) {
                AppStyles.set(context, k, AppStyle())
            }
            val snap = AiSnapshot(
                summary = if (isRu) "Сброс индивидуальных стилей иконок" else "Reset custom icon styles",
                settings = vm.settings.value,
                items = items,
                appStyles = allBefore,
            )
            undoManager.push(snap)
            val title = if (isRu) "Стили всех иконок сброшены" else "Reset all custom icon styles"
            return ok(id, "style_all_icons", title, JSONObject().put("ok", true).put("count", allBefore.size), snapshotId = snap.id)
        }

        val allowedShapes = ArrayList<IconShape>()
        val shapesArr = args.optJSONArray("shapes")
        if (shapesArr != null) {
            for (i in 0 until shapesArr.length()) {
                val n = shapesArr.optString(i).trim()
                IconShape.entries.firstOrNull { it.name.equals(n, ignoreCase = true) }?.let { allowedShapes += it }
            }
        }
        val pool = if (allowedShapes.isNotEmpty()) allowedShapes else IconShape.entries.toList()
        val rng = Random(System.nanoTime())
        val paletteHexes = intArrayOf(
            0xFF3E5CF0.toInt(), 0xFF7B4AE2.toInt(), 0xFFE84A7F.toInt(), 0xFFE66C3E.toInt(),
            0xFF289D6D.toInt(), 0xFF1F8EC7.toInt(), 0xFFD99A1E.toInt(), 0xFF5D6B7E.toInt(),
        )
        var prevShape: IconShape? = null
        targetAppKeys.forEachIndexed { idx, key ->
            val chosen = if (mode == "pattern") {
                pool[idx % pool.size]
            } else {
                val candidates = if (noAdjacent && pool.size > 1 && prevShape != null) pool.filter { it != prevShape } else pool
                candidates[rng.nextInt(candidates.size)]
            }
            prevShape = chosen
            val base = AppStyles.of(key) ?: AppStyle()
            val updated = base.copy(
                shape = chosen,
                scale = customScale ?: base.scale,
                themedBackground = if (randomColors) paletteHexes[rng.nextInt(paletteHexes.size)] else base.themedBackground,
            )
            AppStyles.set(context, key, updated)
        }

        val snap = AiSnapshot(
            summary = if (isRu) "Уникальные формы для ${targetAppKeys.size} иконок" else "Styled ${targetAppKeys.size} icons",
            settings = vm.settings.value,
            items = items,
            appStyles = beforeStyles,
        )
        undoManager.push(snap)
        val title = if (isRu) "Формы иконок перемешаны (${targetAppKeys.size})" else "Styled ${targetAppKeys.size} icons"
        val sub = if (isRu) "Каждой иконке назначена своя форма" else "Each icon got its own shape"
        return ok(id, "style_all_icons", title, JSONObject().put("ok", true).put("count", targetAppKeys.size), subtitle = sub, snapshotId = snap.id)
    }

    private fun toolBatchCustomizeIcons(id: String, args: JSONObject): ToolExecutionResult {
        val arr = args.optJSONArray("items")
        if (arr == null || arr.length() == 0) {
            return fail(id, "batch_customize_icons", if (isRu) "Пустой список иконок" else "Empty icon list")
        }
        val beforeStyles = HashMap<String, AppStyle?>()
        var updatedCount = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val q = obj.optString("app_query").trim()
            val app = resolveApp(q) ?: continue
            if (app.key !in beforeStyles) beforeStyles[app.key] = AppStyles.of(app.key)
            val base = AppStyles.of(app.key) ?: AppStyle()
            val shape = if (obj.has("shape")) {
                val sh = obj.optString("shape")
                if (sh.equals("DEFAULT", ignoreCase = true)) null
                else IconShape.entries.firstOrNull { it.name.equals(sh, ignoreCase = true) } ?: base.shape
            } else base.shape
            val updated = base.copy(
                shape = shape,
                scale = if (obj.has("scale")) obj.getDouble("scale").toFloat().coerceIn(0.6f, 1.4f) else base.scale,
                label = if (obj.has("label")) obj.optString("label").takeIf { it.isNotBlank() } else base.label,
                hideLabel = if (obj.has("hide_label")) obj.getBoolean("hide_label") else base.hideLabel,
                themedBackground = if (obj.has("bg_hex")) parseHexColor(obj.optString("bg_hex")) else base.themedBackground,
                themedForeground = if (obj.has("fg_hex")) parseHexColor(obj.optString("fg_hex")) else base.themedForeground,
            )
            AppStyles.set(context, app.key, updated)
            updatedCount++
        }
        if (updatedCount == 0) {
            return fail(id, "batch_customize_icons", if (isRu) "Не удалось найти указанные приложения" else "Could not match specified apps")
        }
        val snap = AiSnapshot(
            summary = if (isRu) "Настроено иконок: $updatedCount" else "Customized $updatedCount icons",
            settings = vm.settings.value,
            items = vm.items.value,
            appStyles = beforeStyles,
        )
        undoManager.push(snap)
        val title = if (isRu) "Обновлено иконок: $updatedCount" else "Updated $updatedCount icons"
        return ok(id, "batch_customize_icons", title, JSONObject().put("ok", true).put("count", updatedCount), snapshotId = snap.id)
    }

    private fun toolResizeAppTile(id: String, args: JSONObject): ToolExecutionResult {
        if (vm.settings.value.lockLayout) return fail(id, "resize_app_tile", layoutLockedText())
        val query = args.optString("app_query").trim()
        val item = resolveHomeItem(query)
            ?: return fail(id, "resize_app_tile", if (isRu) "Значок «$query» не найден на столе" else "App '$query' not found on home")
        if (item.inDock) return fail(id, "resize_app_tile", if (isRu) "В доке нельзя растянуть плитку" else "Dock icons cannot be resized into tiles")
        val s = vm.settings.value
        val nw = args.optInt("width", 2).coerceIn(1, s.columns.coerceAtMost(3))
        val nh = args.optInt("height", 1).coerceIn(1, s.rows.coerceAtMost(3))
        val nx = item.x.coerceAtMost((s.columns - nw).coerceAtLeast(0))
        val ny = item.y.coerceAtMost((s.rows - nh).coerceAtLeast(0))
        val label = itemDisplayName(item)
        val snap = recordSnapshot(if (isRu) "Размер плитки $label: $nw×$nh" else "Resized $label tile to $nw×$nh")
        if (!vm.setItemBounds(item.id, nx, ny, nw, nh)) {
            return fail(id, "resize_app_tile", if (isRu) "На странице не хватает места для плитки $nw×$nh" else "Not enough space for $nw×$nh tile")
        }
        val title = if (isRu) "Плитка $label: $nw×$nh" else "$label tile: $nw×$nh"
        return ok(id, "resize_app_tile", title, JSONObject().put("ok", true).put("w", nw).put("h", nh), snapshotId = snap.id)
    }

    private fun toolConfigureFolder(id: String, args: JSONObject): ToolExecutionResult {
        val name = args.optString("folder_name").trim()
        val folder = vm.items.value.firstOrNull {
            it.type == ItemType.FOLDER && (name.isEmpty() || it.title.equals(name, ignoreCase = true) || it.title.contains(name, ignoreCase = true))
        } ?: return fail(id, "configure_folder", if (isRu) "Папка «$name» не найдена" else "Folder '$name' not found")
        val snap = recordSnapshot(if (isRu) "Настройка папки «${folder.title}»" else "Updated folder '${folder.title}'")
        if (args.has("large")) vm.setFolderSize(folder.id, args.getBoolean("large"))
        if (args.has("columns")) vm.setFolderColumns(folder.id, args.getInt("columns"))
        if (args.has("show_label")) vm.setFolderLabel(folder.id, args.getBoolean("show_label"))
        val remApp = args.optString("remove_app").trim()
        if (remApp.isNotEmpty()) {
            val app = resolveApp(remApp)
            if (app != null && app.key in folder.children) vm.removeFromFolder(folder.id, app.key)
        }
        val title = if (isRu) "Папка «${folder.title.ifEmpty { "Папка" }}» обновлена" else "Folder updated"
        return ok(id, "configure_folder", title, JSONObject().put("ok", true), snapshotId = snap.id)
    }

    private fun toolConfigureFonts(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Изменён шрифт" else "Font updated")
        val changes = ArrayList<String>()
        vm.updateSettings { s ->
            var n = s
            args.optString("font").takeIf { it.isNotEmpty() }?.let { raw ->
                AppFont.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { f ->
                    n = n.copy(font = f)
                    changes += f.name.lowercase()
                }
            }
            if (args.has("scale")) {
                val sc = args.getDouble("scale").toFloat().coerceIn(0.8f, 1.3f)
                n = n.copy(fontScale = sc)
                changes += "${(sc * 100).toInt()}%"
            }
            if (args.has("weight_shift")) {
                n = n.copy(fontWeightShift = args.getInt("weight_shift").coerceIn(-2, 3))
            }
            if (args.has("clock_font_same")) n = n.copy(clockFontSame = args.getBoolean("clock_font_same"))
            args.optString("clock_font").takeIf { it.isNotEmpty() }?.let { raw ->
                AppFont.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { f ->
                    n = n.copy(clockFontSame = false, clockFont = f)
                }
            }
            n
        }
        val title = if (isRu) "Шрифт обновлён" else "Font updated"
        val sub = changes.joinToString(" · ")
        return ok(id, "configure_fonts", title, JSONObject().put("ok", true).put("changes", sub), subtitle = sub, snapshotId = snap.id)
    }

    private fun toolConfigureLaunchAnimation(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Анимация запуска обновлена" else "Launch animation updated")
        val changes = ArrayList<String>()
        vm.updateSettings { s ->
            var n = s
            args.optString("style").takeIf { it.isNotEmpty() }?.let { raw ->
                LaunchAnimStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { st ->
                    n = n.copy(launchAnimStyle = st)
                    changes += st.name
                }
            }
            args.optString("corner_preset").takeIf { it.isNotEmpty() }?.let { raw ->
                LaunchCornerPreset.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { cp ->
                    n = n.copy(launchCornerPreset = cp)
                    changes += cp.name.lowercase()
                }
            }
            if (args.has("close_scale")) n = n.copy(closeAnimScale = args.getDouble("close_scale").toFloat().coerceIn(0.5f, 2.5f))
            if (args.has("ignore_system_speed")) n = n.copy(ignoreSystemAnimSpeed = args.getBoolean("ignore_system_speed"))
            n
        }
        val title = if (isRu) "Анимация запуска обновлена" else "Launch animation updated"
        return ok(id, "configure_launch_animation", title, JSONObject().put("ok", true), subtitle = changes.joinToString(" · "), snapshotId = snap.id)
    }

    private fun toolConfigureSearchBar(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Строка поиска обновлена" else "Search bar updated")
        val changes = ArrayList<String>()
        vm.updateSettings { s ->
            var n = s
            args.optString("engine").takeIf { it.isNotEmpty() }?.let { q ->
                val ql = q.lowercase()
                val idx = SearchEngines.indexOfFirst {
                    it.name.lowercase().contains(ql) ||
                        (ql.contains("яндекс") || ql.contains("yandex")) && it.name.contains("Яндекс")
                }
                if (idx >= 0) {
                    n = n.copy(searchEngine = idx)
                    changes += SearchEngines[idx].name
                }
            }
            args.optJSONArray("buttons")?.let { arr ->
                val btns = (0 until arr.length()).map { arr.optString(it).trim().lowercase() }
                    .filter { it in setOf("voice", "lens", "ai_mode", "gemini", "apps") }
                    .distinct()
                    .take(4)
                n = n.copy(searchButtons = btns)
                changes += if (isRu) "кнопки: ${btns.size}" else "${btns.size} buttons"
            }
            if (args.has("search_google")) n = n.copy(searchGoogle = args.getBoolean("search_google"))
            n
        }
        val title = if (isRu) "Поиск настроен" else "Search bar updated"
        return ok(id, "configure_search_bar", title, JSONObject().put("ok", true), subtitle = changes.joinToString(" · "), snapshotId = snap.id)
    }

    private fun toolConfigureGestures(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Жесты обновлены" else "Gestures updated")
        fun parseAction(key: String, cur: GestureAction): GestureAction {
            val raw = args.optString(key).trim()
            if (raw.isEmpty()) return cur
            return GestureAction.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: cur
        }
        vm.updateSettings { s ->
            s.copy(
                swipeUp = parseAction("swipe_up", s.swipeUp),
                swipeDown = parseAction("swipe_down", s.swipeDown),
                doubleTap = parseAction("double_tap", s.doubleTap),
            )
        }
        val title = if (isRu) "Жесты обновлены" else "Gestures updated"
        return ok(id, "configure_gestures", title, JSONObject().put("ok", true), snapshotId = snap.id)
    }

    private fun toolConfigureHaptics(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Вибрация обновлена" else "Haptics updated")
        vm.updateSettings { s ->
            var n = s
            if (args.has("enabled")) n = n.copy(haptics = args.getBoolean("enabled"))
            args.optString("level").takeIf { it.isNotEmpty() }?.let { raw ->
                HapticLevel.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(hapticLevel = it) }
            }
            if (args.has("touch")) n = n.copy(hapticTouch = args.getBoolean("touch"))
            if (args.has("drag")) n = n.copy(hapticDrag = args.getBoolean("drag"))
            if (args.has("pages")) n = n.copy(hapticPages = args.getBoolean("pages"))
            if (args.has("drawer")) n = n.copy(hapticDrawer = args.getBoolean("drawer"))
            n
        }
        val title = if (isRu) "Виброотклик обновлён" else "Haptics updated"
        return ok(id, "configure_haptics", title, JSONObject().put("ok", true), snapshotId = snap.id)
    }

    private fun toolConfigureLockscreen(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Экран блокировки обновлён" else "Lock screen updated")
        vm.updateSettings { s ->
            var l = s.lockScreen
            if (args.has("enabled")) l = l.copy(enabled = args.getBoolean("enabled"))
            args.optString("face").takeIf { it.isNotEmpty() }?.let { raw ->
                LockClockFace.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { l = l.copy(face = it) }
            }
            if (args.has("date")) l = l.copy(date = args.getBoolean("date"))
            if (args.has("battery")) l = l.copy(battery = args.getBoolean("battery"))
            if (args.has("alarm")) l = l.copy(alarm = args.getBoolean("alarm"))
            if (args.has("calendar")) l = l.copy(calendar = args.getBoolean("calendar"))
            if (args.has("network")) l = l.copy(network = args.getBoolean("network"))
            if (args.has("week_info")) l = l.copy(weekInfo = args.getBoolean("week_info"))
            args.optString("unlock_style").takeIf { it.isNotEmpty() }?.let { raw ->
                LockUnlockStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { l = l.copy(unlockStyle = it) }
            }
            if (args.has("use_accent")) l = l.copy(useAccent = args.getBoolean("use_accent"), clockColor = 0)
            args.optString("left_shortcut").takeIf { it.isNotEmpty() }?.let { raw ->
                LockShortcut.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { l = l.copy(leftShortcut = it) }
            }
            args.optString("right_shortcut").takeIf { it.isNotEmpty() }?.let { raw ->
                LockShortcut.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { l = l.copy(rightShortcut = it) }
            }
            s.copy(lockScreen = l)
        }
        val preview = args.optBoolean("preview", false)
        if (preview) actions.previewLockScreen()
        val title = if (isRu) "Экран блокировки обновлён" else "Lock screen updated"
        return ok(id, "configure_lockscreen", title, JSONObject().put("ok", true), snapshotId = snap.id, closeAfter = preview)
    }

    private fun toolOrganizeHomeScreen(id: String, args: JSONObject): ToolExecutionResult {
        val mode = args.optString("mode").trim().lowercase()
        when (mode) {
            "lock_layout" -> {
                val v = args.optBoolean("value", !vm.settings.value.lockLayout)
                val snap = recordSnapshot(if (isRu) (if (v) "Раскладка закреплена" else "Раскладка разблокирована") else "Layout lock")
                vm.updateSettings { it.copy(lockLayout = v) }
                val title = if (isRu) (if (v) "Раскладка закреплена" else "Раскладка разблокирована") else (if (v) "Layout locked" else "Layout unlocked")
                return ok(id, "organize_home_screen", title, JSONObject().put("ok", true), snapshotId = snap.id)
            }
            "auto_add" -> {
                val v = args.optBoolean("value", true)
                val snap = recordSnapshot(if (isRu) "Автодобавление новых приложений" else "Auto-add new apps")
                vm.updateSettings { it.copy(autoAddNewApps = v) }
                val title = if (isRu) (if (v) "Новые приложения будут добавляться на стол" else "Автодобавление выключено") else "Updated auto-add"
                return ok(id, "organize_home_screen", title, JSONObject().put("ok", true), snapshotId = snap.id)
            }
            "go_to_page" -> {
                val p = args.optInt("page", 0).coerceAtLeast(0)
                host.navigateToPage(p)
                val title = if (isRu) "Страница ${p + 1}" else "Page ${p + 1}"
                return ok(id, "organize_home_screen", title, JSONObject().put("ok", true).put("page", p))
            }
            "compact" -> {
                if (vm.settings.value.lockLayout) return fail(id, "organize_home_screen", layoutLockedText())
                val snap = recordSnapshot(if (isRu) "Уплотнение рабочего стола" else "Compacted home screen")
                val s = vm.settings.value
                vm.updateLayout { list ->
                    val fixed = list.filter { it.inDock || it.type == ItemType.WIDGET || it.type == ItemType.CLOCK }
                    val movable = list.filterNot { it.inDock || it.type == ItemType.WIDGET || it.type == ItemType.CLOCK }
                        .sortedWith(compareBy({ it.page }, { it.y }, { it.x }))
                    var acc = fixed
                    for (item in movable) {
                        val (p, x, y) = GridLogic.findFree(acc, s.columns, s.rows, item.w, item.h, startPage = 0)
                        acc = acc + item.copy(page = p, x = x, y = y)
                    }
                    acc
                }
                val title = if (isRu) "Значки уплотнены" else "Home screen compacted"
                return ok(id, "organize_home_screen", title, JSONObject().put("ok", true), snapshotId = snap.id)
            }
            "sort_alpha" -> {
                if (vm.settings.value.lockLayout) return fail(id, "organize_home_screen", layoutLockedText())
                val snap = recordSnapshot(if (isRu) "Сортировка по алфавиту" else "Sorted home screen")
                val s = vm.settings.value
                val targetPage = if (args.has("page")) args.getInt("page").coerceAtLeast(0) else host.currentPage
                vm.updateLayout { list ->
                    val stay = list.filterNot { !it.inDock && it.page == targetPage && it.type == ItemType.APP }
                    val apps = list.filter { !it.inDock && it.page == targetPage && it.type == ItemType.APP }
                        .sortedBy { itemDisplayName(it).lowercase() }
                    var acc = stay
                    for (item in apps) {
                        val (p, x, y) = GridLogic.findFree(acc, s.columns, s.rows, item.w, item.h, startPage = targetPage)
                        acc = acc + item.copy(page = p, x = x, y = y)
                    }
                    acc
                }
                val title = if (isRu) "Значки отсортированы по алфавиту" else "Apps sorted alphabetically"
                return ok(id, "organize_home_screen", title, JSONObject().put("ok", true), snapshotId = snap.id)
            }
            "group_categories" -> {
                if (vm.settings.value.lockLayout) return fail(id, "organize_home_screen", layoutLockedText())
                val snap = recordSnapshot(if (isRu) "Авто-раскладка по папкам" else "Auto-grouped into folders")
                val homeAppKeys = vm.items.value.filter { !it.inDock && it.type == ItemType.APP }.mapNotNull { it.appKey }.toSet()
                val homeApps = vm.allApps.value.filter { it.key in homeAppKeys }
                val cats = listOf(
                    "social" to (if (isRu) "Общение" else "Social"),
                    "media" to (if (isRu) "Медиа" else "Media"),
                    "games" to (if (isRu) "Игры" else "Games"),
                    "productivity" to (if (isRu) "Работа" else "Work"),
                    "utilities" to (if (isRu) "Утилиты" else "Tools"),
                )
                val used = HashSet<String>()
                var createdCount = 0
                for ((catKey, catTitle) in cats) {
                    val matched = appsInCategory(catKey, homeApps).filter { it.key !in used }
                    if (matched.size >= 2) {
                        vm.createFolder(catTitle, matched.map { it.key }, large = false, page = host.currentPage)
                        matched.forEach { used += it.key }
                        createdCount++
                    }
                }
                if (createdCount == 0) {
                    return fail(id, "organize_home_screen", if (isRu) "На столе недостаточно приложений одной категории для папок" else "Not enough matching apps on home to group")
                }
                val title = if (isRu) "Создано папок: $createdCount" else "Created $createdCount folders"
                return ok(id, "organize_home_screen", title, JSONObject().put("ok", true).put("folders", createdCount), snapshotId = snap.id)
            }
            else -> return fail(id, "organize_home_screen", if (isRu) "Неизвестный режим организации: $mode" else "Unknown organize mode: $mode")
        }
    }

    private fun toolManageHiddenApps(id: String, args: JSONObject): ToolExecutionResult {
        val action = args.optString("action").trim().lowercase()
        val hidden = vm.settings.value.hiddenApps
        if (action == "list") {
            val names = hidden.mapNotNull { vm.repo.byKey[it]?.displayLabel }
            return ToolExecutionResult(
                ok = true,
                summary = if (isRu) "Скрытых приложений: ${names.size}" else "Hidden apps: ${names.size}",
                modelResult = JSONObject().put("ok", true).put("hidden", JSONArray(names)),
            )
        }
        val q = args.optString("app_query").trim()
        val app = resolveApp(q) ?: return fail(id, "manage_hidden_apps", if (isRu) "Приложение «$q» не найдено" else "App '$q' not found")
        val snap = recordSnapshot(if (isRu) "Скрытие приложения ${app.displayLabel}" else "Hidden apps updated")
        return when (action) {
            "hide" -> {
                vm.updateSettings { it.copy(hiddenApps = it.hiddenApps + app.key) }
                ok(id, "manage_hidden_apps", if (isRu) "Скрыто в меню: ${app.displayLabel}" else "Hidden: ${app.displayLabel}", JSONObject().put("ok", true), snapshotId = snap.id)
            }
            "unhide" -> {
                vm.updateSettings { it.copy(hiddenApps = it.hiddenApps - app.key) }
                ok(id, "manage_hidden_apps", if (isRu) "Снова показано: ${app.displayLabel}" else "Unhidden: ${app.displayLabel}", JSONObject().put("ok", true), snapshotId = snap.id)
            }
            else -> fail(id, "manage_hidden_apps", "Unknown action")
        }
    }

    private fun toolConfigureAssistant(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Настройки Кумо обновлены" else "Kumo settings updated")
        vm.updateSettings { s ->
            var n = s
            args.optString("character_style").takeIf { it.isNotEmpty() }?.let { raw ->
                AiCharacterStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(aiCharacterStyle = it) }
            }
            if (args.has("auto_speak")) n = n.copy(aiVoiceAutoSpeak = args.getBoolean("auto_speak"))
            if (args.has("auto_listen")) n = n.copy(aiAutoListenOnOpen = args.getBoolean("auto_listen"))
            if (args.has("wake_word")) n = n.copy(aiWakeWordEnabled = args.getBoolean("wake_word"))
            args.optString("button_placement").takeIf { it.isNotEmpty() }?.let { raw ->
                AiButtonPlacement.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(aiButtonPlacement = it) }
            }
            n
        }
        val title = if (isRu) "Настройки Кумо обновлены" else "Kumo settings updated"
        return ok(id, "configure_assistant", title, JSONObject().put("ok", true), snapshotId = snap.id)
    }

    private fun toolDeviceUtility(call: AiToolCall, confirmed: Boolean): ToolExecutionResult {
        val id = call.id
        val args = call.arguments
        val action = args.optString("action").trim().lowercase()
        return when (action) {
            "dial" -> {
                val phone = args.optString("phone").trim().filter { it.isDigit() || it in "+-() " }.trim()
                if (phone.count { it.isDigit() } < 3) {
                    return fail(id, "device_utility", if (isRu) "Некорректный номер телефона" else "Invalid phone number")
                }
                if (!confirmed) {
                    return ToolExecutionResult(
                        ok = false,
                        summary = if (isRu) "Требуется подтверждение набора $phone" else "Confirmation needed to dial $phone",
                        modelResult = JSONObject().put("ok", false).put("needs_confirmation", true),
                        confirmation = PendingConfirmation(
                            id = id,
                            toolCall = call,
                            title = if (isRu) "Набрать номер $phone?" else "Dial $phone?",
                            description = if (isRu) "Откроется экран набора номера." else "This will open the phone dialer.",
                        ),
                    )
                }
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (!runCatching { context.startActivity(intent) }.isSuccess) return fail(id, "device_utility", if (isRu) "Не удалось открыть звонилку" else "Could not open dialer")
                ok(id, "device_utility", if (isRu) "Набор номера: $phone" else "Dialing $phone", JSONObject().put("ok", true), closeAfter = true)
            }
            "sms" -> {
                val phone = args.optString("phone").trim().filter { it.isDigit() || it in "+-() " }.trim()
                val text = args.optString("text").trim().take(400)
                if (phone.count { it.isDigit() } < 3) {
                    return fail(id, "device_utility", if (isRu) "Некорректный номер получателя" else "Invalid recipient phone number")
                }
                if (!confirmed) {
                    return ToolExecutionResult(
                        ok = false,
                        summary = if (isRu) "Требуется подтверждение SMS на $phone" else "Confirmation needed for SMS to $phone",
                        modelResult = JSONObject().put("ok", false).put("needs_confirmation", true),
                        confirmation = PendingConfirmation(
                            id = id,
                            toolCall = call,
                            title = if (isRu) "Открыть SMS для $phone?" else "Draft SMS to $phone?",
                            description = text.ifEmpty { if (isRu) "Откроется черновик сообщения." else "Opens SMS compose screen." },
                        ),
                    )
                }
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")).apply {
                    if (text.isNotEmpty()) putExtra("sms_body", text)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (!runCatching { context.startActivity(intent) }.isSuccess) return fail(id, "device_utility", if (isRu) "Не удалось открыть сообщения" else "Could not open messages")
                ok(id, "device_utility", if (isRu) "Черновик сообщения" else "Drafted SMS", JSONObject().put("ok", true), closeAfter = true)
            }
            "calendar_event" -> {
                val title = args.optString("title").trim().ifEmpty { args.optString("text").trim() }
                val intent = Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    if (title.isNotEmpty()) putExtra(CalendarContract.Events.TITLE, title)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (!runCatching { context.startActivity(intent) }.isSuccess) return fail(id, "device_utility", if (isRu) "Календарь не найден" else "Calendar app not found")
                ok(id, "device_utility", if (isRu) "Событие в календаре: $title" else "Calendar event: $title", JSONObject().put("ok", true), closeAfter = true)
            }
            "open_alarms" -> {
                actions.openClock()
                ok(id, "device_utility", if (isRu) "Открыты будильники" else "Opened alarms", JSONObject().put("ok", true), closeAfter = true)
            }
            "language" -> {
                val lang = AppLanguage.entries.firstOrNull { it.tag.equals(args.optString("language"), ignoreCase = true) }
                    ?: AppLanguage.SYSTEM
                actions.setLanguage(lang)
                ok(id, "device_utility", if (isRu) "Язык лаунчера изменён" else "Launcher language changed", JSONObject().put("ok", true), closeAfter = true)
            }
            else -> fail(id, "device_utility", if (isRu) "Неизвестная утилита: $action" else "Unknown utility: $action")
        }
    }

    private fun toolCustomizeAppIcon(id: String, args: JSONObject): ToolExecutionResult {
        val query = args.optString("app_query").trim()
        val app = resolveApp(query) ?: return fail(id, "customize_app_icon", if (isRu) "Приложение «$query» не найдено" else "App '$query' not found")
        val before = AppStyles.of(app.key)
        val snap = AiSnapshot(
            summary = if (isRu) "Стиль значка ${app.displayLabel}" else "Icon style for ${app.displayLabel}",
            settings = vm.settings.value,
            items = vm.items.value,
            appStyles = mapOf(app.key to before),
        )
        undoManager.push(snap)
        val updated = if (args.optBoolean("reset", false)) {
            AppStyle()
        } else {
            val base = before ?: AppStyle()
            val shape = if (args.has("shape")) {
                val sh = args.optString("shape")
                if (sh.equals("DEFAULT", ignoreCase = true)) null
                else IconShape.entries.firstOrNull { it.name.equals(sh, ignoreCase = true) } ?: base.shape
            } else base.shape
            base.copy(
                shape = shape,
                scale = if (args.has("scale")) args.getDouble("scale").toFloat().coerceIn(0.6f, 1.4f) else base.scale,
                tileWidthScale = if (args.has("tile_width_scale")) args.getDouble("tile_width_scale").toFloat().coerceIn(0.55f, 1f) else base.tileWidthScale,
                tileHeightScale = if (args.has("tile_height_scale")) args.getDouble("tile_height_scale").toFloat().coerceIn(0.55f, 1f) else base.tileHeightScale,
                label = if (args.has("label")) args.optString("label").takeIf { it.isNotBlank() } else base.label,
                hideLabel = if (args.has("hide_label")) args.getBoolean("hide_label") else base.hideLabel,
                themedBackground = if (args.has("bg_hex")) parseHexColor(args.optString("bg_hex")) else base.themedBackground,
                themedForeground = if (args.has("fg_hex")) parseHexColor(args.optString("fg_hex")) else base.themedForeground,
            )
        }
        AppStyles.set(context, app.key, updated)
        val title = if (isRu) "Значок ${app.displayLabel} обновлён" else "Updated ${app.displayLabel} icon"
        return ok(id, "customize_app_icon", title, JSONObject().put("ok", true).put("app", app.displayLabel), snapshotId = snap.id)
    }

    private fun toolSetGridSize(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Изменена сетка стола" else "Grid changed")
        var cols = vm.settings.value.columns
        var rows = vm.settings.value.rows
        vm.updateSettings { s ->
            cols = if (args.has("columns")) args.getInt("columns").coerceIn(3, 6) else s.columns
            rows = if (args.has("rows")) args.getInt("rows").coerceIn(4, 8) else s.rows
            val pad = if (args.has("padding")) args.getInt("padding").coerceIn(0, 24) else s.gridPadding
            s.copy(columns = cols, rows = rows, gridPadding = pad)
        }
        val title = if (isRu) "Сетка: $cols × $rows" else "Grid: $cols × $rows"
        return ok(id, "set_grid_size", title, JSONObject().put("ok", true).put("columns", cols).put("rows", rows), snapshotId = snap.id)
    }

    private fun toolConfigureEffects(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Изменены эффекты и анимации" else "Effects updated")
        vm.updateSettings { s ->
            var n = s
            if (args.has("blur_background")) n = n.copy(blurBackground = args.getBoolean("blur_background"))
            if (args.has("blur_everywhere")) n = n.copy(blurEverywhere = args.getBoolean("blur_everywhere"))
            if (args.has("blur_strength")) n = n.copy(blurStrength = args.getDouble("blur_strength").toFloat().coerceIn(0f, 1.5f))
            if (args.has("glow_strength")) n = n.copy(glowStrength = args.getDouble("glow_strength").toFloat().coerceIn(0f, 1f))
            if (args.has("corner_scale")) n = n.copy(cornerScale = args.getDouble("corner_scale").toFloat().coerceIn(0.5f, 1.5f))
            if (args.has("glass_opacity")) n = n.copy(glassOpacity = args.getDouble("glass_opacity").toFloat().coerceIn(0.15f, 0.85f))
            args.optString("glass_icon_style").takeIf { it.isNotEmpty() }?.let { raw ->
                GlassIconStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(glassIconStyle = it) }
            }
            args.optString("glass_icon_highlight").takeIf { it.isNotEmpty() }?.let { raw ->
                IconHighlight.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(glassIconHighlight = it) }
            }
            if (args.has("wallpaper_dim")) n = n.copy(wallpaperDim = args.getDouble("wallpaper_dim").toFloat().coerceIn(0f, 0.7f))
            if (args.has("wallpaper_blur")) n = n.copy(wallpaperBlur = args.getDouble("wallpaper_blur").toFloat().coerceIn(0f, 1f))
            if (args.has("wallpaper_parallax")) n = n.copy(wallpaperParallax = args.getBoolean("wallpaper_parallax"))
            args.optString("motion").takeIf { it.isNotEmpty() }?.let { raw ->
                MotionStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(motion = it) }
            }
            if (args.has("anim_speed")) n = n.copy(animSpeed = args.getDouble("anim_speed").toFloat().coerceIn(0.5f, 2.0f))
            if (args.has("anim_bounce")) n = n.copy(animBounce = args.getDouble("anim_bounce").toFloat().coerceIn(0f, 1.5f))
            args.optString("page_transition").takeIf { it.isNotEmpty() }?.let { raw ->
                PageTransition.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(pageTransition = it) }
            }
            if (args.has("launch_animation")) n = n.copy(launchAnimation = args.getBoolean("launch_animation"))
            if (args.has("wake_wave")) n = n.copy(wakeWave = args.getBoolean("wake_wave"))
            n
        }
        val title = if (isRu) "Эффекты и анимации обновлены" else "Effects & animations updated"
        return ok(id, "configure_effects", title, JSONObject().put("ok", true), snapshotId = snap.id)
    }

    private fun toolConfigureClockAndSearch(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Обновлены часы и поиск" else "Clock & search updated")
        vm.updateSettings { s ->
            var n = s
            args.optString("clock_style").takeIf { it.isNotEmpty() }?.let { raw ->
                ClockStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(clockStyle = it) }
            }
            args.optString("clock_align").takeIf { it.isNotEmpty() }?.let { raw ->
                ClockAlign.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(clockAlign = it) }
            }
            if (args.has("clock_scale")) n = n.copy(clockScale = args.getDouble("clock_scale").toFloat().coerceIn(0.7f, 1.4f))
            if (args.has("show_date")) n = n.copy(showDate = args.getBoolean("show_date"))
            if (args.has("show_battery")) n = n.copy(showBattery = args.getBoolean("show_battery"))
            if (args.has("show_search_pill")) n = n.copy(showSearchPill = args.getBoolean("show_search_pill"))
            if (args.has("search_google")) n = n.copy(searchGoogle = args.getBoolean("search_google"))
            if (args.has("show_page_indicator")) n = n.copy(showPageIndicator = args.getBoolean("show_page_indicator"))
            n
        }
        val title = if (isRu) "Часы и поиск обновлены" else "Clock & search bar updated"
        return ok(id, "configure_clock_and_search", title, JSONObject().put("ok", true), snapshotId = snap.id)
    }

    private fun toolConfigureDrawer(id: String, args: JSONObject): ToolExecutionResult {
        val snap = recordSnapshot(if (isRu) "Обновлено меню приложений" else "App drawer updated")
        vm.updateSettings { s ->
            var n = s
            args.optString("style").takeIf { it.isNotEmpty() }?.let { raw ->
                DrawerStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(drawerStyle = it) }
            }
            if (args.has("columns")) n = n.copy(drawerColumns = args.getInt("columns").coerceIn(3, 6))
            args.optString("sort").takeIf { it.isNotEmpty() }?.let { raw ->
                DrawerSort.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(drawerSort = it) }
            }
            args.optString("search_position").takeIf { it.isNotEmpty() }?.let { raw ->
                SearchPosition.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { n = n.copy(searchPosition = it) }
            }
            if (args.has("opacity")) n = n.copy(drawerOpacity = args.getDouble("opacity").toFloat().coerceIn(0.5f, 1f))
            if (args.has("fast_scroller")) n = n.copy(fastScroller = args.getBoolean("fast_scroller"))
            if (args.has("auto_keyboard")) n = n.copy(autoKeyboard = args.getBoolean("auto_keyboard"))
            if (args.has("auto_launch_single")) n = n.copy(autoLaunchSingle = args.getBoolean("auto_launch_single"))
            n
        }
        val title = if (isRu) "Меню приложений обновлено" else "App drawer updated"
        return ok(id, "configure_drawer", title, JSONObject().put("ok", true), snapshotId = snap.id)
    }

    private suspend fun toolChangeWallpaper(id: String, args: JSONObject): ToolExecutionResult {
        val presetName = args.optString("preset").trim()
        if (presetName.isNotEmpty()) {
            val preset = BuiltinWallpaper.entries.firstOrNull { it.name.equals(presetName, ignoreCase = true) }
                ?: return fail(id, "change_wallpaper", if (isRu) "Неизвестные обои: $presetName" else "Unknown wallpaper: $presetName")
            val snap = recordSnapshot(if (isRu) "Смена обоев" else "Wallpaper changed")
            val applied = withContext(Dispatchers.Default) {
                val bmp = preset.render(1080, 2400)
                val saved = CustomWallpaper.saveBitmap(context, bmp)
                bmp.recycle()
                if (saved) CustomWallpaper.applyToSystem(context)
                saved
            }
            if (!applied) return fail(id, "change_wallpaper", if (isRu) "Не удалось применить обои" else "Failed to apply wallpaper")
            vm.updateSettings { it.copy(customWallpaper = true) }
            val label = context.getString(preset.titleRes)
            val title = if (isRu) "Обои: $label" else "Wallpaper: $label"
            return ok(id, "change_wallpaper", title, JSONObject().put("ok", true).put("wallpaper", label), snapshotId = snap.id)
        }
        host.openWallpaperSheet()
        val title = if (isRu) "Открыт выбор обоев" else "Opened wallpaper studio"
        return ok(id, "change_wallpaper", title, JSONObject().put("ok", true).put("opened_picker", true), closeAfter = true)
    }

    private var curatorTurnIdx = 0

    private suspend fun applyStudioWallpaper(preset: BuiltinWallpaper): Boolean = withContext(Dispatchers.Default) {
        runCatching {
            val bmp = preset.render(1080, 2400)
            val saved = CustomWallpaper.saveBitmap(context, bmp)
            bmp.recycle()
            if (saved) CustomWallpaper.applyToSystem(context)
            saved
        }.getOrDefault(false)
    }

    private suspend fun toolApplyPreset(id: String, args: JSONObject): ToolExecutionResult {
        val requested = args.optString("preset").trim().lowercase()
        val prevSettings = vm.settings.value
        val prevItems = vm.items.value
        val clearedStyles = AppStyles.clearCustomShapes(context)
        val snap = AiSnapshot(
            summary = if (isRu) "Стиль рабочего стола: $requested" else "Desktop preset: $requested",
            settings = prevSettings,
            items = prevItems,
            appStyles = clearedStyles,
        )
        undoManager.push(snap)

        // Режим «curator» (когда пользователь просит «сделай на свой вкус» / «оформи красиво»):
        // подбирает цельный студийный образ (обои + палитра + тема + форма иконок + док + часы + анимации),
        // чередуя гармоничные стили, чтобы каждый раз удивлять, но без визуального хаоса.
        val resolvedCurator = if (requested == "curator" || requested == "aesthetic" || requested == "surprise") {
            val looks = listOf("curator_bloom", "curator_azure_glass", "curator_sunset", "curator_obsidian")
            looks[(curatorTurnIdx++) % looks.size]
        } else requested

        val title: String
        val subtitle: String
        when (resolvedCurator) {
            "curator_bloom" -> {
                val wallOk = applyStudioWallpaper(BuiltinWallpaper.EXPRESSIVE_BLOOM)
                vm.updateSettings {
                    it.copy(
                        customWallpaper = wallOk || it.customWallpaper,
                        style = LauncherStyle.EXPRESSIVE,
                        themeMode = ThemeMode.DARK,
                        amoled = false,
                        colorSource = ColorSource.WALLPAPER,
                        paletteStyle = 3,
                        iconShape = IconShape.SQUIRCLE,
                        iconScale = 0.96f,
                        themedIcons = true,
                        themedIconColors = 0,
                        themedIconFgColors = -1,
                        showHomeLabels = true,
                        labelScale = 0.94f,
                        columns = 4,
                        rows = 5,
                        gridPadding = 8,
                        showDock = true,
                        dockBackground = true,
                        dockOpacity = 0.92f,
                        dockRadius = 30,
                        showSearchPill = true,
                        glowStrength = 0.50f,
                        blurEverywhere = true,
                        wallpaperDim = 0.08f,
                        wallpaperBlur = 0f,
                        clockStyle = ClockStyle.COMPACT,
                        clockAlign = ClockAlign.START,
                        showDate = true,
                        showBattery = false,
                        motion = MotionStyle.EXPRESSIVE,
                        launchAnimStyle = LaunchAnimStyle.EXPRESSIVE,
                        pageTransition = PageTransition.DEPTH,
                    )
                }
                title = if (isRu) "Образ: Тёплый Expressive Bloom" else "Curated: Expressive Bloom"
                subtitle = if (isRu) "Студийные обои · Сквиркл · Тематические иконки · Размытие" else "Studio wallpaper · Squircle · Themed icons"
            }
            "curator_azure_glass" -> {
                val wallOk = applyStudioWallpaper(BuiltinWallpaper.LIQUID_AZURE)
                vm.updateSettings {
                    it.copy(
                        customWallpaper = wallOk || it.customWallpaper,
                        style = LauncherStyle.LIQUID_GLASS,
                        themeMode = ThemeMode.DARK,
                        colorSource = ColorSource.WALLPAPER,
                        glassIconStyle = GlassIconStyle.CLEAR,
                        glassIconHighlight = IconHighlight.CORNERS,
                        glassIconShape = IconShape.CONTINUOUS,
                        glassOpacity = 0.30f,
                        blurBackground = true,
                        blurStrength = 0.55f,
                        cornerScale = 1.15f,
                        iconScale = 0.96f,
                        themedIcons = false,
                        showHomeLabels = true,
                        labelScale = 0.94f,
                        columns = 4,
                        rows = 5,
                        showDock = true,
                        dockRadius = 34,
                        showSearchPill = true,
                        wallpaperDim = 0.05f,
                        clockStyle = ClockStyle.COMPACT,
                        clockAlign = ClockAlign.CENTER,
                        launchAnimStyle = LaunchAnimStyle.IOS,
                        pageTransition = PageTransition.DEPTH,
                    )
                }
                title = if (isRu) "Образ: Скандинавское стекло" else "Curated: Nordic Liquid Glass"
                subtitle = if (isRu) "Обои Лазурь · Прозрачное стекло · Блики · Пружины iOS" else "Azure Glass wallpaper · Clear glass · Glints"
            }
            "curator_sunset" -> {
                val wallOk = applyStudioWallpaper(BuiltinWallpaper.LIQUID_SUNSET)
                vm.updateSettings {
                    it.copy(
                        customWallpaper = wallOk || it.customWallpaper,
                        style = LauncherStyle.EXPRESSIVE,
                        themeMode = ThemeMode.LIGHT,
                        colorSource = ColorSource.WALLPAPER,
                        paletteStyle = 0,
                        iconShape = IconShape.COOKIE_9,
                        iconScale = 0.96f,
                        themedIcons = true,
                        themedIconColors = 0,
                        themedIconFgColors = -1,
                        showHomeLabels = false,
                        columns = 4,
                        rows = 5,
                        gridPadding = 10,
                        showDock = true,
                        dockOpacity = 0.88f,
                        dockRadius = 32,
                        showSearchPill = true,
                        glowStrength = 0.38f,
                        blurEverywhere = true,
                        wallpaperDim = 0f,
                        clockStyle = ClockStyle.COMPACT,
                        clockAlign = ClockAlign.CENTER,
                        showDate = true,
                        showBattery = false,
                        launchAnimStyle = LaunchAnimStyle.EXPRESSIVE,
                        pageTransition = PageTransition.DEPTH,
                    )
                }
                title = if (isRu) "Образ: Золотой закат" else "Curated: Golden Sunset"
                subtitle = if (isRu) "Светлая тема · Минимализм без подписей · Фигурные значки" else "Light theme · Minimal no-labels · Studio sunset"
            }
            "curator_obsidian" -> {
                val wallOk = applyStudioWallpaper(BuiltinWallpaper.OBSIDIAN_GLASS)
                vm.updateSettings {
                    it.copy(
                        customWallpaper = wallOk || it.customWallpaper,
                        style = LauncherStyle.EXPRESSIVE,
                        themeMode = ThemeMode.DARK,
                        amoled = true,
                        colorSource = ColorSource.CUSTOM,
                        seedColor = 0xFF6B8AFE.toInt(),
                        paletteStyle = 0,
                        iconShape = IconShape.CONTINUOUS,
                        iconScale = 0.94f,
                        themedIcons = true,
                        themedIconColors = 1,
                        showHomeLabels = false,
                        columns = 4,
                        rows = 6,
                        gridPadding = 10,
                        showDock = true,
                        dockOpacity = 0.86f,
                        dockRadius = 28,
                        glowStrength = 0.34f,
                        blurEverywhere = true,
                        wallpaperDim = 0.14f,
                        clockStyle = ClockStyle.COMPACT,
                        clockAlign = ClockAlign.START,
                        launchAnimStyle = LaunchAnimStyle.IOS,
                        pageTransition = PageTransition.DEPTH,
                    )
                }
                title = if (isRu) "Образ: Обсидиановая студия" else "Curated: Obsidian Studio"
                subtitle = if (isRu) "AMOLED-ночь · Сапфировый акцент · Чистая сетка" else "AMOLED dark · Sapphire accent · Clean grid"
            }
            "pixel" -> {
                vm.updateSettings {
                    it.copy(
                        style = LauncherStyle.LITE,
                        liteIconShape = IconShape.CIRCLE,
                        iconShape = IconShape.CIRCLE,
                        iconScale = 0.98f,
                        colorSource = ColorSource.WALLPAPER,
                        showDock = true,
                        dockBackground = false,
                        showSearchPill = true,
                        searchGoogle = true,
                        showHomeLabels = true,
                        labelScale = 0.95f,
                        themedIcons = true,
                        themedIconColors = 0,
                        columns = 4,
                        rows = 5,
                        clockStyle = ClockStyle.COMPACT,
                        clockAlign = ClockAlign.START,
                        pageTransition = PageTransition.SLIDE,
                        launchAnimStyle = LaunchAnimStyle.EXPRESSIVE,
                    )
                }
                title = if (isRu) "Применён стиль Pixel" else "Applied Pixel style"
                subtitle = if (isRu) "Круглые иконки · Material You · Чистый док" else "Circle icons · Material You · Clean dock"
            }
            "minimal" -> {
                vm.updateSettings {
                    it.copy(
                        style = LauncherStyle.EXPRESSIVE,
                        showHomeLabels = false,
                        iconScale = 0.92f,
                        iconShape = IconShape.SQUIRCLE,
                        themedIcons = true,
                        themedIconColors = 0,
                        clockStyle = ClockStyle.COMPACT,
                        clockAlign = ClockAlign.CENTER,
                        showBattery = false,
                        showDate = true,
                        showDock = true,
                        dockOpacity = 0.84f,
                        dockRadius = 30,
                        glowStrength = 0.30f,
                        blurEverywhere = true,
                        wallpaperDim = 0.10f,
                        columns = 4,
                        rows = 5,
                        gridPadding = 10,
                        launchAnimStyle = LaunchAnimStyle.IOS,
                    )
                }
                title = if (isRu) "Минималистичный стиль" else "Minimalist style applied"
                subtitle = if (isRu) "Без подписей · Тематические сквирклы · Воздушная сетка" else "No labels · Themed squircles · Airy grid"
            }
            "liquid_glass" -> {
                vm.updateSettings {
                    it.copy(
                        style = LauncherStyle.LIQUID_GLASS,
                        glassIconStyle = GlassIconStyle.CLEAR,
                        glassIconHighlight = IconHighlight.CORNERS,
                        glassIconShape = IconShape.CONTINUOUS,
                        glassOpacity = 0.32f,
                        blurBackground = true,
                        blurStrength = 0.55f,
                        cornerScale = 1.15f,
                        iconScale = 0.96f,
                        showHomeLabels = true,
                        launchAnimStyle = LaunchAnimStyle.IOS,
                    )
                }
                title = if (isRu) "Стиль Liquid Glass" else "Liquid Glass style applied"
                subtitle = if (isRu) "Прозрачное стекло · Блики · Плавные пружины" else "Transparent glass · Specular glints"
            }
            "expressive" -> {
                vm.updateSettings {
                    it.copy(
                        style = LauncherStyle.EXPRESSIVE,
                        iconShape = IconShape.COOKIE_9,
                        iconScale = 0.98f,
                        themedIcons = true,
                        themedIconColors = 0,
                        showHomeLabels = true,
                        colorSource = ColorSource.WALLPAPER,
                        paletteStyle = 3,
                        motion = MotionStyle.EXPRESSIVE,
                        animBounce = 0.62f,
                        glowStrength = 0.52f,
                        blurEverywhere = true,
                        clockStyle = ClockStyle.COMPACT,
                        launchAnimStyle = LaunchAnimStyle.EXPRESSIVE,
                    )
                }
                title = if (isRu) "Стиль Material 3 Expressive" else "Material 3 Expressive applied"
                subtitle = if (isRu) "Фигурные иконки · Пружины · Мягкое свечение" else "Expressive shapes · Springs · Glow"
            }
            "oled_night" -> {
                vm.updateSettings {
                    it.copy(
                        style = LauncherStyle.EXPRESSIVE,
                        themeMode = ThemeMode.DARK,
                        amoled = true,
                        iconShape = IconShape.CONTINUOUS,
                        iconScale = 0.95f,
                        themedIcons = true,
                        themedIconColors = 1,
                        wallpaperDim = 0.28f,
                        glowStrength = 0.38f,
                        blurEverywhere = true,
                    )
                }
                title = if (isRu) "Тёмный OLED-стиль" else "OLED Night style applied"
                subtitle = if (isRu) "Тёмная тема · Чисто чёрный · Приглушённые обои" else "Dark mode · Pure black · Dimmed wallpaper"
            }
            else -> return fail(id, "apply_desktop_preset", if (isRu) "Неизвестный пресет: $requested" else "Unknown preset: $requested")
        }
        return ok(id, "apply_desktop_preset", title, JSONObject().put("ok", true).put("preset", resolvedCurator), subtitle = subtitle, snapshotId = snap.id)
    }

    // ---------- Виджеты ----------

    private fun toolListWidgets(args: JSONObject): ToolExecutionResult {
        val query = args.optString("query").trim()
        val matches = findWidgets(query).take(12)
        val arr = JSONArray()
        for (info in matches) {
            val label = runCatching { info.loadLabel(context.packageManager) }.getOrDefault(info.provider.shortClassName)
            arr.put(
                JSONObject()
                    .put("label", label)
                    .put("package", info.provider.packageName)
                    .put("minW", info.minWidth)
                    .put("minH", info.minHeight),
            )
        }
        return ToolExecutionResult(
            ok = true,
            summary = if (isRu) "Найдено виджетов: ${matches.size}" else "Found ${matches.size} widgets",
            modelResult = JSONObject().put("ok", true).put("count", matches.size).put("widgets", arr),
        )
    }

    private fun toolAddWidget(id: String, args: JSONObject): ToolExecutionResult {
        if (vm.settings.value.lockLayout) return fail(id, "add_widget", layoutLockedText())
        val query = args.optString("query").trim()
        val match = findWidgets(query).firstOrNull()
        if (match == null) {
            host.openWidgetPicker()
            return ok(
                id, "add_widget",
                if (isRu) "Виджет «$query» не найден — открыл список виджетов" else "Widget '$query' not found — opened picker",
                JSONObject().put("ok", false).put("opened_picker", true),
                closeAfter = true,
            )
        }
        val s = vm.settings.value
        val density = context.resources.displayMetrics.density
        val defaultW = ceil((match.minWidth / density) / 72f).toInt().coerceIn(2, s.columns)
        val defaultH = ceil((match.minHeight / density) / 76f).toInt().coerceIn(1, s.rows)
        val w = if (args.has("width")) args.getInt("width").coerceIn(1, s.columns) else defaultW
        val h = if (args.has("height")) args.getInt("height").coerceIn(1, s.rows) else defaultH
        val page = args.optInt("page", host.currentPage).coerceAtLeast(0)
        actions.addWidget(match, w, h, page)
        val label = runCatching { match.loadLabel(context.packageManager) }.getOrDefault(query)
        val title = if (isRu) "Добавлен виджет: $label ($w×$h)" else "Added widget: $label ($w×$h)"
        return ok(id, "add_widget", title, JSONObject().put("ok", true).put("widget", label).put("w", w).put("h", h))
    }

    private fun toolResizeWidget(id: String, args: JSONObject): ToolExecutionResult {
        if (vm.settings.value.lockLayout) return fail(id, "resize_widget", layoutLockedText())
        val query = args.optString("query").trim()
        val widget = resolvePlacedWidget(query)
            ?: return fail(id, "resize_widget", if (isRu) "Виджет «$query» на столе не найден" else "Placed widget '$query' not found")
        val s = vm.settings.value
        val nw = args.optInt("width", widget.w).coerceIn(1, s.columns)
        val nh = args.optInt("height", widget.h).coerceIn(1, s.rows)
        val nx = widget.x.coerceAtMost((s.columns - nw).coerceAtLeast(0))
        val ny = widget.y.coerceAtMost((s.rows - nh).coerceAtLeast(0))
        val snap = recordSnapshot(if (isRu) "Изменён размер виджета" else "Resized widget")
        val okBounds = vm.setItemBounds(widget.id, nx, ny, nw, nh)
        if (!okBounds) return fail(id, "resize_widget", if (isRu) "Не хватает места на странице для размера $nw×$nh" else "Not enough space for $nw×$nh")
        val title = if (isRu) "Размер виджета: $nw×$nh" else "Widget resized to $nw×$nh"
        return ok(id, "resize_widget", title, JSONObject().put("ok", true).put("w", nw).put("h", nh), snapshotId = snap.id)
    }

    private fun toolRemoveWidget(call: AiToolCall, confirmed: Boolean): ToolExecutionResult {
        if (vm.settings.value.lockLayout) return fail(call.id, call.name, layoutLockedText())
        val query = call.arguments.optString("query").trim()
        val widget = resolvePlacedWidget(query)
            ?: return fail(call.id, call.name, if (isRu) "Виджет «$query» на столе не найден" else "Placed widget '$query' not found")
        val label = itemDisplayName(widget)
        if (!confirmed) {
            return ToolExecutionResult(
                ok = false,
                summary = if (isRu) "Требуется подтверждение удаления виджета" else "Confirmation needed to remove widget",
                modelResult = JSONObject().put("ok", false).put("needs_confirmation", true),
                confirmation = PendingConfirmation(
                    id = call.id,
                    toolCall = call,
                    title = if (isRu) "Удалить виджет «$label»?" else "Remove widget '$label'?",
                    description = if (isRu) "Виджет будет удалён с рабочего стола." else "This widget will be removed from your home screen.",
                ),
            )
        }
        vm.removeItem(widget.id)
        val title = if (isRu) "Виджет удалён: $label" else "Removed widget: $label"
        return ok(call.id, call.name, title, JSONObject().put("ok", true).put("removed", label))
    }

    // ---------- Система ----------

    private fun toolOpenAndroidSettings(id: String, args: JSONObject): ToolExecutionResult {
        val section = args.optString("section").trim().lowercase()
        if (section == "launcher") {
            actions.openSettings()
            return ok(id, "open_android_settings", if (isRu) "Открыты настройки лаунчера" else "Opened launcher settings", JSONObject().put("ok", true), closeAfter = true)
        }
        val intentAction = when (section) {
            "wifi" -> SysSettings.ACTION_WIFI_SETTINGS
            "bluetooth" -> SysSettings.ACTION_BLUETOOTH_SETTINGS
            "display" -> SysSettings.ACTION_DISPLAY_SETTINGS
            "sound" -> SysSettings.ACTION_SOUND_SETTINGS
            "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "storage" -> SysSettings.ACTION_INTERNAL_STORAGE_SETTINGS
            "apps" -> SysSettings.ACTION_APPLICATION_SETTINGS
            "notifications" -> SysSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            "accessibility" -> SysSettings.ACTION_ACCESSIBILITY_SETTINGS
            "privacy" -> if (Build.VERSION.SDK_INT >= 29) SysSettings.ACTION_PRIVACY_SETTINGS else SysSettings.ACTION_SETTINGS
            "security" -> SysSettings.ACTION_SECURITY_SETTINGS
            "location" -> SysSettings.ACTION_LOCATION_SOURCE_SETTINGS
            "date" -> SysSettings.ACTION_DATE_SETTINGS
            "wallpaper" -> Intent.ACTION_SET_WALLPAPER
            "hotspot" -> "android.settings.TETHER_SETTINGS"
            "dnd" -> SysSettings.ACTION_ZEN_MODE_PRIORITY_SETTINGS
            "developer" -> SysSettings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
            "accounts" -> SysSettings.ACTION_SYNC_SETTINGS
            "about" -> SysSettings.ACTION_DEVICE_INFO_SETTINGS
            "language" -> SysSettings.ACTION_LOCALE_SETTINGS
            else -> SysSettings.ACTION_SETTINGS
        }
        val started = runCatching {
            context.startActivity(Intent(intentAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!started) return fail(id, "open_android_settings", if (isRu) "Не удалось открыть раздел настроек" else "Could not open settings section")
        val title = if (isRu) "Открыты настройки: $section" else "Opened settings: $section"
        return ok(id, "open_android_settings", title, JSONObject().put("ok", true).put("section", section), closeAfter = true)
    }

    private fun toolSetAlarm(id: String, args: JSONObject): ToolExecutionResult {
        val hour = args.optInt("hour", -1)
        val minute = args.optInt("minute", -1)
        if (hour !in 0..23 || minute !in 0..59) {
            return fail(id, "set_alarm", if (isRu) "Некорректное время будильника" else "Invalid alarm time")
        }
        val label = args.optString("label").trim()
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            if (label.isNotEmpty()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching { context.startActivity(intent) }.isSuccess
        if (!started) return fail(id, "set_alarm", if (isRu) "Приложение часов не поддерживает установку будильника" else "Clock app did not handle alarm")
        val timeStr = "%02d:%02d".format(hour, minute)
        val title = if (isRu) "Будильник на $timeStr" else "Alarm set for $timeStr"
        return ok(id, "set_alarm", title, JSONObject().put("ok", true).put("time", timeStr))
    }

    private fun toolSetTimer(id: String, args: JSONObject): ToolExecutionResult {
        val seconds = args.optInt("seconds", 0).coerceIn(1, 86400)
        val label = args.optString("label").trim()
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            if (label.isNotEmpty()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching { context.startActivity(intent) }.isSuccess
        if (!started) return fail(id, "set_timer", if (isRu) "Не удалось запустить таймер" else "Could not start timer")
        val fmt = if (seconds >= 60) "${seconds / 60}m ${seconds % 60}s" else "${seconds}s"
        val title = if (isRu) "Таймер: $fmt" else "Timer: $fmt"
        return ok(id, "set_timer", title, JSONObject().put("ok", true).put("seconds", seconds))
    }

    private fun toolStartNavigation(id: String, args: JSONObject): ToolExecutionResult {
        val dest = args.optString("destination").trim()
        if (dest.isEmpty()) return fail(id, "start_navigation", if (isRu) "Не указан пункт назначения" else "Missing destination")
        val modeChar = when (args.optString("mode").lowercase()) {
            "walk" -> "w"; "bike" -> "b"; "transit" -> "r"; else -> "d"
        }
        val encoded = Uri.encode(dest)
        val intents = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded&mode=$modeChar")),
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")),
        )
        val started = intents.any { i -> runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
        if (!started) return fail(id, "start_navigation", if (isRu) "Карты не установлены" else "No maps app found")
        val title = if (isRu) "Маршрут: $dest" else "Navigation: $dest"
        return ok(id, "start_navigation", title, JSONObject().put("ok", true).put("destination", dest), closeAfter = true)
    }

    private fun toolWebSearch(id: String, args: JSONObject): ToolExecutionResult {
        val query = args.optString("query").trim()
        if (query.isEmpty()) return fail(id, "web_search", if (isRu) "Пустой поисковый запрос" else "Empty search query")
        val engine = SearchEngines.getOrElse(vm.settings.value.searchEngine) { SearchEngines.first() }
        actions.openUrl(engine.url(query))
        val title = if (isRu) "Поиск: $query" else "Web search: $query"
        return ok(id, "web_search", title, JSONObject().put("ok", true).put("query", query), closeAfter = true)
    }

    private fun toolSystemAction(id: String, args: JSONObject): ToolExecutionResult {
        val action = args.optString("action").trim().lowercase()
        when (action) {
            "expand_notifications" -> actions.expandNotifications()
            "open_recents" -> actions.openRecents()
            "lock_screen" -> actions.lockScreen()
            "open_drawer" -> host.openDrawer()
            "open_widget_picker" -> host.openWidgetPicker()
            "open_wallpaper_sheet" -> host.openWallpaperSheet()
            else -> return fail(id, "system_action", if (isRu) "Неизвестное действие: $action" else "Unknown action: $action")
        }
        val title = when (action) {
            "expand_notifications" -> if (isRu) "Шторка уведомлений" else "Notifications opened"
            "open_recents" -> if (isRu) "Недавние приложения" else "Recent apps"
            "lock_screen" -> if (isRu) "Экран заблокирован" else "Screen locked"
            "open_drawer" -> if (isRu) "Меню приложений" else "App drawer opened"
            "open_widget_picker" -> if (isRu) "Выбор виджетов" else "Widget picker opened"
            "open_wallpaper_sheet" -> if (isRu) "Выбор обоев" else "Wallpaper studio opened"
            else -> action
        }
        return ok(id, "system_action", title, JSONObject().put("ok", true), closeAfter = true)
    }

    // ---------- Плагины, состояние и Undo ----------

    private fun toolManagePlugins(id: String, args: JSONObject): ToolExecutionResult {
        val store = DesktopPlugins(context)
        val current = store.current()
        val action = args.optString("action").trim().lowercase()
        if (action == "list") {
            val arr = JSONArray()
            current.forEach { p ->
                arr.put(JSONObject().put("name", p.name).put("enabled", p.enabled).put("interactive", p.interactive))
            }
            return ToolExecutionResult(
                ok = true,
                summary = if (isRu) "Плагинов: ${current.size}" else "Plugins: ${current.size}",
                modelResult = JSONObject().put("ok", true).put("plugins", arr),
            )
        }
        val q = args.optString("name_query").trim()
        val target = current.firstOrNull { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
            ?: return fail(id, "manage_plugins", if (isRu) "Плагин «$q» не найден" else "Plugin '$q' not found")
        val snap = AiSnapshot(
            summary = if (isRu) "Плагин ${target.name}" else "Plugin ${target.name}",
            settings = vm.settings.value,
            items = vm.items.value,
            plugins = current,
        )
        undoManager.push(snap)
        when (action) {
            "enable" -> store.setEnabled(target.id, true)
            "disable" -> store.setEnabled(target.id, false)
            "toggle_touch" -> store.setInteractive(target.id, !target.interactive)
            else -> return fail(id, "manage_plugins", "Unknown plugin action")
        }
        val title = if (isRu) "Плагин ${target.name} обновлён" else "Updated plugin ${target.name}"
        return ok(id, "manage_plugins", title, JSONObject().put("ok", true).put("plugin", target.name), snapshotId = snap.id)
    }

    private fun toolGetLauncherState(args: JSONObject): ToolExecutionResult {
        val state = buildCompactContext()
        if (args.optBoolean("include_items", true)) {
            val arr = JSONArray()
            for (item in vm.items.value.take(40)) {
                arr.put(
                    JSONObject()
                        .put("type", item.type.name)
                        .put("name", itemDisplayName(item))
                        .put("page", item.page)
                        .put("x", item.x)
                        .put("y", item.y)
                        .put("w", item.w)
                        .put("h", item.h),
                )
            }
            state.put("items", arr)
        }
        return ToolExecutionResult(
            ok = true,
            summary = if (isRu) "Состояние рабочего стола прочитано" else "Read launcher state",
            modelResult = state,
        )
    }

    private fun toolUndoAction(id: String, args: JSONObject): ToolExecutionResult {
        val steps = args.optInt("steps", 1).coerceIn(1, 5)
        if (!undoManager.canUndo) {
            return fail(id, "undo_action", if (isRu) "Нет действий для отмены" else "Nothing to undo")
        }
        val reverted = undoManager.undoLatest(context, vm, steps)
        val sub = reverted.joinToString(" · ")
        val title = if (isRu) "Изменения отменены" else "Changes undone"
        return ok(id, "undo_action", title, JSONObject().put("ok", true).put("reverted", sub), subtitle = sub)
    }

    // ---------- Помощники поиска и сопоставления ----------

    private fun recordSnapshot(summary: String): AiSnapshot {
        val snap = AiSnapshot(summary = summary, settings = vm.settings.value, items = vm.items.value)
        undoManager.push(snap)
        return snap
    }

    private fun ok(
        id: String,
        toolName: String,
        title: String,
        modelResult: JSONObject,
        subtitle: String = "",
        snapshotId: String? = null,
        closeAfter: Boolean = false,
    ) = ToolExecutionResult(
        ok = true,
        summary = title,
        modelResult = modelResult,
        card = AiActionCard(id = id, toolName = toolName, title = title, subtitle = subtitle, ok = true, snapshotId = snapshotId),
        closeAssistantAfter = closeAfter,
    )

    private fun fail(id: String, toolName: String, message: String) = ToolExecutionResult(
        ok = false,
        summary = message,
        modelResult = JSONObject().put("ok", false).put("error", message),
        card = AiActionCard(id = id, toolName = toolName, title = message, ok = false),
    )

    private fun layoutLockedText() =
        if (isRu) "Раскладка закреплена в настройках" else "Home screen layout is locked"

    private fun resolveApp(query: String): AppInfo? {
        val apps = vm.allApps.value
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        // 1. Точное совпадение с displayLabel или label
        apps.firstOrNull { it.displayLabel.equals(q, ignoreCase = true) || it.label.equals(q, ignoreCase = true) }?.let { return it }
        // 2. Штатный нечёткий поиск лаунчера
        SearchLogic.searchApps(apps, q).firstOrNull()?.let { return it }
        // 3. Смысловые псевдонимы (RU/EN)
        for ((aliases, pkgHints) in APP_SYNONYMS) {
            if (aliases.any { q.contains(it) }) {
                for (hint in pkgHints) {
                    apps.firstOrNull {
                        it.packageName.lowercase().contains(hint) || it.label.lowercase().contains(hint)
                    }?.let { return it }
                }
            }
        }
        return null
    }

    private fun appsInCategory(category: String, apps: List<AppInfo>): List<AppInfo> {
        val pm = context.packageManager
        val matched = ArrayList<AppInfo>()
        for (app in apps) {
            val ai = runCatching { pm.getApplicationInfo(app.packageName, 0) }.getOrNull()
            val appCat = ai?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
            val pkg = app.packageName.lowercase()
            val lbl = app.label.lowercase()
            val hit = when (category) {
                "games" -> appCat == ApplicationInfo.CATEGORY_GAME ||
                    pkg.contains("game") || pkg.contains("supercell") || pkg.contains("mihoyo") ||
                    pkg.contains("roblox") || pkg.contains("minecraft") || pkg.contains("brawl")
                "social" -> appCat == ApplicationInfo.CATEGORY_SOCIAL ||
                    pkg.contains("telegram") || pkg.contains("extera") || pkg.contains("whatsapp") ||
                    pkg.contains("vkontakte") || pkg.contains("instagram") || pkg.contains("tiktok") ||
                    pkg.contains("discord") || pkg.contains("snapchat") || pkg.contains("messenger")
                "media" -> appCat == ApplicationInfo.CATEGORY_VIDEO || appCat == ApplicationInfo.CATEGORY_AUDIO ||
                    appCat == ApplicationInfo.CATEGORY_IMAGE ||
                    pkg.contains("youtube") || pkg.contains("spotify") || pkg.contains("music") || pkg.contains("gallery") || pkg.contains("photos")
                "productivity" -> appCat == ApplicationInfo.CATEGORY_PRODUCTIVITY ||
                    pkg.contains("docs") || pkg.contains("keep") || pkg.contains("calendar") || pkg.contains("mail") || pkg.contains("notion") || pkg.contains("office")
                "utilities" -> pkg.contains("calculator") || pkg.contains("clock") || pkg.contains("files") ||
                    pkg.contains("settings") || pkg.contains("translate") || lbl.contains("калькулятор") || lbl.contains("часы")
                else -> false
            }
            if (hit) matched += app
        }
        return matched
    }

    private fun resolveHomeItem(query: String): HomeItem? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        val items = vm.items.value
        items.firstOrNull { itemDisplayName(it).equals(q, ignoreCase = true) }?.let { return it }
        items.firstOrNull { itemDisplayName(it).lowercase().contains(q) }?.let { return it }
        val app = resolveApp(q) ?: return null
        return items.firstOrNull { it.appKey == app.key }
    }

    private fun resolvePlacedWidget(query: String): HomeItem? {
        val widgets = vm.items.value.filter { it.type == ItemType.WIDGET }
        if (widgets.isEmpty()) return null
        val q = query.trim().lowercase()
        if (q.isEmpty() || q == "last" || q == "последний") return widgets.last()
        return widgets.firstOrNull { itemDisplayName(it).lowercase().contains(q) || it.provider.lowercase().contains(q) }
            ?: widgets.last()
    }

    private fun itemDisplayName(item: HomeItem): String = when (item.type) {
        ItemType.APP -> item.appKey?.let { vm.repo.byKey[it]?.displayLabel } ?: item.appKey.orEmpty()
        ItemType.FOLDER -> item.title.ifBlank { if (isRu) "Папка" else "Folder" }
        ItemType.WIDGET -> vm.widgets.info(item.widgetId)?.let {
            runCatching { it.loadLabel(context.packageManager) }.getOrNull()
        } ?: item.provider.substringAfterLast('.').substringBefore('#').ifEmpty { "Widget" }
        ItemType.CLOCK -> if (isRu) "Часы" else "Clock"
    }

    private fun findWidgets(query: String): List<AppWidgetProviderInfo> {
        val all = vm.widgets.providers()
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        val pm = context.packageManager
        val expandedTerms = mutableListOf(q)
        for ((aliases, targets) in WIDGET_SYNONYMS) {
            if (aliases.any { q.contains(it) }) expandedTerms += targets
        }
        return all.mapNotNull { info ->
            val label = runCatching { info.loadLabel(pm) }.getOrDefault("").lowercase()
            val cls = info.provider.flattenToShortString().lowercase()
            val appName = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
            }.getOrDefault("").lowercase()
            val score = expandedTerms.maxOf { term ->
                when {
                    label == term -> 100
                    label.startsWith(term) -> 85
                    label.contains(term) -> 70
                    appName.contains(term) -> 55
                    cls.contains(term) -> 45
                    else -> 0
                }
            }
            if (score > 0) info to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }

    private var lastTorchState: Boolean = false

    private fun toolControlMedia(id: String, args: JSONObject): ToolExecutionResult {
        val action = args.optString("action").trim().lowercase()
        val audio = context.getSystemService(AudioManager::class.java)
            ?: return fail(id, "control_media", if (isRu) "Аудиосистема недоступна" else "Audio manager unavailable")
        fun sendMediaKey(keyCode: Int) {
            val now = android.os.SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
        val title = when (action) {
            "play_pause" -> {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                if (isRu) "Пауза / воспроизведение" else "Play / Pause"
            }
            "next" -> {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                if (isRu) "Следующий трек" else "Next track"
            }
            "previous" -> {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                if (isRu) "Предыдущий трек" else "Previous track"
            }
            "volume_up" -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                if (isRu) "Громкость увеличена" else "Volume up"
            }
            "volume_down" -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                if (isRu) "Громкость уменьшена" else "Volume down"
            }
            "mute" -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                if (isRu) "Звук выключен" else "Muted"
            }
            "unmute" -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                if (isRu) "Звук включён" else "Unmuted"
            }
            "set_volume" -> {
                val pct = args.optInt("percent", 50).coerceIn(0, 100)
                val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val target = ((pct / 100f) * maxVol).toInt().coerceIn(0, maxVol)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
                if (isRu) "Громкость: $pct%" else "Volume: $pct%"
            }
            else -> return fail(id, "control_media", if (isRu) "Неизвестное медиа-действие" else "Unknown media action")
        }
        return ok(id, "control_media", title, JSONObject().put("ok", true).put("action", action))
    }

    private fun toolToggleFlashlight(id: String, args: JSONObject): ToolExecutionResult {
        val state = args.optString("state", "toggle").trim().lowercase()
        val cm = context.getSystemService(CameraManager::class.java)
            ?: return fail(id, "toggle_flashlight", if (isRu) "Фонарик недоступен" else "Flashlight unavailable")
        val cameraId = runCatching {
            cm.cameraIdList.firstOrNull { cid ->
                val chars = cm.getCameraCharacteristics(cid)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { cid ->
                cm.getCameraCharacteristics(cid).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
            ?: return fail(id, "toggle_flashlight", if (isRu) "Вспышка не найдена" else "No flashlight available")
        val target = when (state) {
            "on" -> true
            "off" -> false
            else -> !lastTorchState
        }
        val switched = runCatching {
            cm.setTorchMode(cameraId, target)
            lastTorchState = target
            true
        }.getOrDefault(false)
        if (!switched) return fail(id, "toggle_flashlight", if (isRu) "Не удалось переключить фонарик" else "Failed to toggle flashlight")
        val title = if (target) {
            if (isRu) "Фонарик включён" else "Flashlight ON"
        } else {
            if (isRu) "Фонарик выключен" else "Flashlight OFF"
        }
        return ok(id, "toggle_flashlight", title, JSONObject().put("ok", true).put("enabled", target))
    }

    private fun toolGetDeviceInfo(): ToolExecutionResult {
        val bm = context.getSystemService(BatteryManager::class.java)
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
            ?: runCatching {
                val bi = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val lvl = bi?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val sc = bi?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                if (lvl >= 0 && sc > 0) (lvl * 100) / sc else -1
            }.getOrDefault(-1)
        val charging = bm?.isCharging ?: false
        val caps = runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            cm?.getNetworkCapabilities(cm.activeNetwork)
        }.getOrNull()
        val network = when {
            caps == null -> "offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            else -> "online"
        }
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val freeGb = stat?.let { ((it.availableBytes / (1024.0 * 1024.0 * 1024.0)) * 10).toInt() / 10.0 } ?: -1.0
        val totalGb = stat?.let { ((it.totalBytes / (1024.0 * 1024.0 * 1024.0)) * 10).toInt() / 10.0 } ?: -1.0
        val now = Date()
        val locale = if (isRu) Locale.forLanguageTag("ru-RU") else Locale.US
        val timeStr = SimpleDateFormat("HH:mm", locale).format(now)
        val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(now)
        val audio = context.getSystemService(AudioManager::class.java)
        val volPct = audio?.let {
            val max = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            (it.getStreamVolume(AudioManager.STREAM_MUSIC) * 100) / max
        } ?: -1
        val info = JSONObject()
            .put("ok", true)
            .put("battery_percent", batteryPct)
            .put("charging", charging)
            .put("network", network)
            .put("free_storage_gb", freeGb)
            .put("total_storage_gb", totalGb)
            .put("media_volume_percent", volPct)
            .put("time", timeStr)
            .put("date", dateStr)
        return ToolExecutionResult(
            ok = true,
            summary = if (isRu) "Заряд $batteryPct%, $timeStr" else "Battery $batteryPct%, $timeStr",
            modelResult = info,
        )
    }

    private fun toolOpenQuickPanel(id: String, args: JSONObject): ToolExecutionResult {
        val panel = args.optString("panel").trim().lowercase()
        val intent = when (panel) {
            "internet" -> if (Build.VERSION.SDK_INT >= 29) Intent(SysSettings.Panel.ACTION_INTERNET_CONNECTIVITY) else Intent(SysSettings.ACTION_WIFI_SETTINGS)
            "volume" -> if (Build.VERSION.SDK_INT >= 29) Intent(SysSettings.Panel.ACTION_VOLUME) else Intent(SysSettings.ACTION_SOUND_SETTINGS)
            "nfc" -> if (Build.VERSION.SDK_INT >= 29) Intent(SysSettings.Panel.ACTION_NFC) else Intent(SysSettings.ACTION_NFC_SETTINGS)
            "youtube_search" -> {
                val q = args.optString("query").trim()
                if (q.isEmpty()) return fail(id, "open_quick_panel", if (isRu) "Укажите запрос для YouTube" else "Missing YouTube query")
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}"))
            }
            "open_url" -> {
                val rawUrl = args.optString("url").trim()
                val normalized = if (rawUrl.startsWith("https://", ignoreCase = true)) rawUrl
                else if (rawUrl.contains('.') && !rawUrl.contains("://") && !rawUrl.contains(':')) "https://$rawUrl"
                else ""
                val parsed = runCatching { Uri.parse(normalized) }.getOrNull()
                val host = parsed?.host?.lowercase().orEmpty()
                val blockedHost = host.isEmpty() ||
                    host == "localhost" ||
                    host == "::1" ||
                    host.startsWith("127.") ||
                    host.startsWith("10.") ||
                    host.startsWith("192.168.") ||
                    host.startsWith("169.254.") ||
                    Regex("^172\\.(1[6-9]|2\\d|3[0-1])\\.").containsMatchIn(host)
                if (normalized.isEmpty() || parsed?.scheme?.equals("https", ignoreCase = true) != true || blockedHost) {
                    return fail(id, "open_quick_panel", if (isRu) "Разрешены только безопасные публичные HTTPS-ссылки" else "Only safe public HTTPS URLs are allowed")
                }
                Intent(Intent.ACTION_VIEW, parsed)
            }
            else -> return fail(id, "open_quick_panel", if (isRu) "Неизвестная панель" else "Unknown panel")
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (!launched) return fail(id, "open_quick_panel", if (isRu) "Не удалось открыть панель" else "Could not open panel")
        val title = when (panel) {
            "internet" -> if (isRu) "Панель интернета" else "Internet panel"
            "volume" -> if (isRu) "Панель громкости" else "Volume panel"
            "nfc" -> "NFC"
            "youtube_search" -> "YouTube: ${args.optString("query")}"
            else -> if (isRu) "Ссылка открыта" else "Opened link"
        }
        return ok(id, "open_quick_panel", title, JSONObject().put("ok", true).put("panel", panel), closeAfter = panel == "youtube_search" || panel == "open_url")
    }

    private fun toolClipboardAction(id: String, args: JSONObject): ToolExecutionResult {
        val text = args.optString("text").trim().take(2000)
        if (text.isEmpty()) return fail(id, "clipboard_action", if (isRu) "Нет текста для копирования" else "Missing text to copy")
        val cm = context.getSystemService(android.content.ClipboardManager::class.java)
            ?: return fail(id, "clipboard_action", if (isRu) "Буфер обмена недоступен" else "Clipboard unavailable")
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Kumo", text))
        val preview = if (text.length > 42) text.take(42) + "…" else text
        return ok(
            id,
            "clipboard_action",
            if (isRu) "Скопировано в буфер" else "Copied to clipboard",
            JSONObject().put("ok", true).put("length", text.length),
            subtitle = preview,
        )
    }

    private fun toolShareText(id: String, args: JSONObject): ToolExecutionResult {
        val text = args.optString("text").trim().take(2000)
        if (text.isEmpty()) return fail(id, "share_text", if (isRu) "Нет текста для отправки" else "Missing text to share")
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(shareIntent, if (isRu) "Поделиться" else "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!runCatching { context.startActivity(chooser) }.isSuccess) {
            return fail(id, "share_text", if (isRu) "Не удалось открыть меню отправки" else "Could not open share sheet")
        }
        return ok(id, "share_text", if (isRu) "Меню «Поделиться» открыто" else "Share sheet opened", JSONObject().put("ok", true), closeAfter = true)
    }

    private fun toolCameraAction(id: String, args: JSONObject): ToolExecutionResult {
        val mode = args.optString("mode", "photo").trim().lowercase()
        val action = when (mode) {
            "video" -> android.provider.MediaStore.INTENT_ACTION_VIDEO_CAMERA
            else -> android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
        }
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!runCatching { context.startActivity(intent) }.isSuccess) {
            return fail(id, "camera_action", if (isRu) "Камера не найдена" else "Camera app not found")
        }
        val title = if (mode == "video") {
            if (isRu) "Камера (видео)" else "Camera (video)"
        } else {
            if (isRu) "Камера открыта" else "Camera opened"
        }
        return ok(id, "camera_action", title, JSONObject().put("ok", true).put("mode", mode), closeAfter = true)
    }

    private fun parseHexColor(hex: String): Int? = runCatching {
        val clean = hex.trim().removePrefix("#")
        when (clean.length) {
            6 -> (0xFF000000L or clean.toLong(16)).toInt()
            8 -> clean.toLong(16).toInt()
            else -> null
        }
    }.getOrNull()

    companion object {
        private val APP_SYNONYMS = listOf(
            listOf("телеграм", "телега", "тг", "telegram", "tg") to listOf("telegram", "extera", "nekogram", "ayugram", "gram"),
            listOf("ютуб", "youtube", "ютюб") to listOf("youtube"),
            listOf("камера", "camera", "фотка") to listOf("camera", "gcam"),
            listOf("галерея", "фото", "photos", "gallery") to listOf("photos", "gallery"),
            listOf("браузер", "browser", "хром", "chrome", "интернет") to listOf("chrome", "firefox", "browser", "opera", "yandex.browser"),
            listOf("настройки", "settings") to listOf("com.android.settings", "settings"),
            listOf("калькулятор", "calc", "calculator") to listOf("calculator"),
            listOf("часы", "будильник", "clock") to listOf("deskclock", "clock"),
            listOf("почта", "gmail", "mail") to listOf("android.gm", "mail"),
            listOf("заметки", "notes", "keep") to listOf("keep", "notes"),
            listOf("карты", "maps", "навигатор") to listOf("apps.maps", "navi", "2gis"),
            listOf("музыка", "music", "спотифай", "spotify") to listOf("spotify", "music", "ymusic"),
            listOf("телефон", "звонилка", "phone", "dialer") to listOf("dialer", "phone"),
            listOf("сообщения", "смс", "messages") to listOf("messaging", "mms"),
            listOf("файлы", "files", "проводник") to listOf("documentsui", "files", "nbu.files"),
            listOf("тикток", "tiktok") to listOf("musically", "trill", "tiktok"),
            listOf("переводчик", "translate") to listOf("translate"),
            listOf("маркет", "play", "гугл плей") to listOf("vending"),
        )

        private val WIDGET_SYNONYMS = listOf(
            listOf("батаре", "заряд", "аккум", "battery") to listOf("battery", "батар", "заряд", "power", "settingsintelligence"),
            listOf("погод", "weather") to listOf("weather", "погод"),
            listOf("час", "врем", "clock") to listOf("clock", "час", "analog", "digital"),
            listOf("календар", "событ", "calendar") to listOf("calendar", "календар", "agenda"),
            listOf("музык", "плеер", "music") to listOf("music", "spotify", "media", "музык"),
            listOf("заметк", "списк", "note", "keep") to listOf("keep", "note", "заметк"),
            listOf("поиск", "search") to listOf("search", "поиск", "google"),
            listOf("фото", "photo") to listOf("photo", "фото", "gallery"),
        )
    }
}
