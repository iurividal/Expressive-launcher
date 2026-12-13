package com.example.expressivelauncher.ui.home

import com.example.expressivelauncher.ui.components.accentGlow
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.AppStyle
import com.example.expressivelauncher.data.AppStyles
import com.example.expressivelauncher.data.IconThemeInfo
import com.example.expressivelauncher.data.ItemType
import com.example.expressivelauncher.data.LoadedIconTheme
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.LocalRepo
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.AppIconImage
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import com.example.expressivelauncher.ui.components.rememberAppIconLook
import com.example.expressivelauncher.ui.components.ThemedSurface
import com.example.expressivelauncher.ui.settings.ActionItem
import com.example.expressivelauncher.ui.settings.ChoiceItem
import com.example.expressivelauncher.ui.settings.ColorPickerDialog
import com.example.expressivelauncher.ui.settings.ColorRow
import com.example.expressivelauncher.ui.settings.GroupItem
import com.example.expressivelauncher.ui.settings.SettingsSection
import com.example.expressivelauncher.ui.settings.ShapePicker
import com.example.expressivelauncher.ui.settings.SliderItem
import com.example.expressivelauncher.ui.settings.ToggleItem
import kotlin.math.roundToInt

/** Какое приложение сейчас настраивается; меню значка (на столе и в меню приложений) задаёт, стол показывает панель. */
object AppCustomize {
    var app by mutableStateOf<AppInfo?>(null)
}

/**
 * Настройка одного приложения под себя: картинка значка, форма, размер, плитка (1×2, 2×1, ширина и толщина),
 * своё название и подпись. Всё применяется сразу — значок на столе меняется, пока панель открыта.
 */
@Composable
fun AnimatedVisibilityScope.AppStyleSheet(app: AppInfo, vm: LauncherViewModel, onChangeIcon: (AppInfo) -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val repo = LocalRepo.current
    val settings = LocalSettings.current
    val items by vm.items.collectAsState()
    val homeItem = remember(items, app.key) {
        items.firstOrNull { it.type == ItemType.APP && !it.inDock && it.appKey == app.key }
    }
    val style = AppStyles.of(app.key) ?: AppStyle()
    val look = rememberAppIconLook(app, style)
    val iconThemes by vm.iconThemes.collectAsState()
    var editBackground by remember(app.key) { mutableStateOf<Boolean?>(null) }
    var showPackPicker by remember(app.key) { mutableStateOf(false) }
    fun update(f: (AppStyle) -> AppStyle) = AppStyles.set(context, app.key, f(AppStyles.of(app.key) ?: AppStyle()))
    val hasCustomIcon = repo.hasOverride(app) || !style.iconPackId.isNullOrBlank()
    BackHandler {
        if (showPackPicker) showPackPicker = false else onDismiss()
    }
    LaunchedEffect(app.key) { repo.refreshThemes() }
    val openedAt = remember { android.os.SystemClock.uptimeMillis() }
    Box(
        Modifier.fillMaxSize().background(cs.scrim.copy(alpha = 0.32f)).clickable(interactionSource = null, indication = null) {
            if (android.os.SystemClock.uptimeMillis() - openedAt > MENU_GUARD_MS) onDismiss()
        },
    )
    val glass = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current.glass
    val dark = cs.surface.luminance() < 0.5f
    Box(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val drag = rememberSheetDrag(onDismiss)
        val sheetAnim = drag.panel.animateEnterExit(
            enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it },
            exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it },
        )
        val sheetBody: @Composable () -> Unit = {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Превью: значок так, как он выглядит на столе — с выбранной формой и размером
                Row(drag.handle, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                        AppIconImage(app, 64.dp, showBadge = false, look = look)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.app_style_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (glass) (if (dark) Color.White else Color(0xFF1C1C1E)) else cs.onSurface,
                        )
                        Text(
                            app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (glass) (if (dark) Color(0xFF98989F) else Color(0xFF6E6E73)) else cs.onSurfaceVariant,
                        )
                    }
                }
                SettingsSection(null) {
                    ActionItem(Icons.Rounded.Image, stringResource(R.string.menu_change_icon), stringResource(R.string.app_style_icon_hint), onClick = { onChangeIcon(app) })
                    ActionItem(
                        Icons.Rounded.Style,
                        stringResource(R.string.app_style_pick_pack),
                        if (iconThemes.isEmpty()) stringResource(R.string.app_style_no_packs)
                        else stringResource(R.string.app_style_pick_pack_hint),
                        onClick = {
                            if (iconThemes.isNotEmpty()) showPackPicker = true
                        },
                    )
                    if (hasCustomIcon) {
                        ActionItem(Icons.Rounded.Restore, stringResource(R.string.menu_reset_icon), null, onClick = {
                            if (repo.hasOverride(app)) repo.clearOverride(app)
                            if (style.iconPackId != null || style.iconDrawable != null) {
                                update { it.copy(iconPackId = null, iconDrawable = null) }
                                repo.invalidateAppIcon(app.key)
                            }
                        })
                    }
                }
                val foreground = look?.themedForeground
                if (look != null && foreground != null) {
                    SettingsSection(null) {
                        ColorRow(stringResource(R.string.themed_icon_colors), look.background) { editBackground = true }
                        ColorRow(stringResource(R.string.themed_icon_glyph), foreground) { editBackground = false }
                        if (style.themedBackground != null || style.themedForeground != null) {
                            ActionItem(Icons.Rounded.Restore, stringResource(R.string.app_style_colors_default), null, onClick = {
                                update { it.copy(themedBackground = null, themedForeground = null) }
                            })
                        }
                    }
                    editBackground?.let { background ->
                        ColorPickerDialog(
                            initial = (if (background) look.background else foreground).toArgb(),
                            onDismiss = { editBackground = null },
                            onPick = { color ->
                                update { if (background) it.copy(themedBackground = color) else it.copy(themedForeground = color) }
                                editBackground = null
                            },
                        )
                    }
                }
                SettingsSection(stringResource(R.string.app_style_shape)) {
                    GroupItem {
                        Column(Modifier.padding(top = 8.dp)) {
                            ShapePicker(style.shape ?: settings.iconShape) { v -> update { it.copy(shape = v) } }
                        }
                    }
                    if (style.shape != null) {
                        ActionItem(Icons.Rounded.Restore, stringResource(R.string.app_style_shape_default), null, onClick = { update { it.copy(shape = null) } })
                    }
                    SliderItem(Icons.Rounded.PhotoSizeSelectLarge, stringResource(R.string.app_style_size), style.scale, 0.6f..1.4f, { "${(it * 100).roundToInt()}%" }, steps = 7) { v ->
                        update { it.copy(scale = v) }
                    }
                }
                SettingsSection(stringResource(R.string.app_style_tile)) {
                    if (homeItem != null && !settings.lockLayout) {
                        val spans = listOf(
                            (1 to 1) to "1×1",
                            (2 to 1) to "2×1",
                            (1 to 2) to "1×2",
                            (2 to 2) to "2×2",
                        )
                        ChoiceItem(
                            Icons.Rounded.AspectRatio,
                            stringResource(R.string.app_style_tile_span),
                            null,
                            spans,
                            homeItem.w to homeItem.h,
                        ) { (nw, nh) ->
                            val nx = homeItem.x.coerceIn(0, (settings.columns - nw).coerceAtLeast(0))
                            val ny = homeItem.y.coerceIn(0, (settings.rows - nh).coerceAtLeast(0))
                            vm.setItemBounds(homeItem.id, nx, ny, nw, nh)
                        }
                    }
                    SliderItem(
                        Icons.Rounded.SwapHoriz,
                        stringResource(R.string.app_style_tile_width),
                        style.tileWidthScale,
                        0.55f..1f,
                        { "${(it * 100).roundToInt()}%" },
                        steps = 8,
                    ) { v ->
                        update { it.copy(tileWidthScale = v) }
                    }
                    SliderItem(
                        Icons.Rounded.Height,
                        stringResource(R.string.app_style_tile_height),
                        style.tileHeightScale,
                        0.55f..1f,
                        { "${(it * 100).roundToInt()}%" },
                        steps = 8,
                    ) { v ->
                        update { it.copy(tileHeightScale = v) }
                    }
                }
                SettingsSection(stringResource(R.string.app_style_name)) {
                    GroupItem {
                        var text by remember(app.key) { mutableStateOf(style.label ?: "") }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { v -> text = v; update { it.copy(label = v.takeIf { s -> s.isNotBlank() }) } },
                            placeholder = { Text(app.label) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            leadingIcon = { androidx.compose.material3.Icon(Icons.Rounded.TextFields, null) },
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                        )
                    }
                    ToggleItem(Icons.Rounded.TextFields, stringResource(R.string.app_style_show_label), null, !style.hideLabel) { on ->
                        update { it.copy(hideLabel = !on) }
                    }
                }
                if (!style.isDefault || hasCustomIcon) {
                    SettingsSection(null) {
                        ActionItem(Icons.Rounded.Restore, stringResource(R.string.app_style_reset), null, onClick = {
                            AppStyles.set(context, app.key, AppStyle())
                            if (repo.hasOverride(app)) repo.clearOverride(app)
                            repo.invalidateAppIcon(app.key)
                        })
                    }
                }
            }
        }
        if (glass) {
            val sheetShape = RoundedCornerShape(32.dp)
            // Чистая сплошная панель редактирования значков (без жидкого стекла и нижних теней)
            Surface(
                shape = sheetShape,
                color = if (dark) Color(0xFF0B0B0E) else Color(0xFFF2F2F7),
                contentColor = if (dark) Color.White else Color(0xFF1C1C1E),
                modifier = Modifier
                    .padding(12.dp)
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .then(sheetAnim),
            ) { sheetBody() }
        } else {
            ThemedSurface(
                shape = MaterialTheme.shapes.extraLargeIncreased,
                color = cs.surfaceContainer,
                contentColor = cs.onSurface,
                shadowElevation = 3.dp,
                blurPanel = false,
                modifier = Modifier.padding(12.dp).fillMaxWidth().heightIn(max = 640.dp)
                    .accentGlow(MaterialTheme.shapes.extraLargeIncreased)
                    .then(sheetAnim),
            ) { sheetBody() }
        }
    }
    if (showPackPicker && iconThemes.isNotEmpty()) {
        IconPackPickerDialog(
            app = app,
            themes = iconThemes,
            initialThemeId = style.iconPackId?.takeIf { id -> iconThemes.any { it.id == id } }
                ?: settings.iconTheme.takeIf { id -> iconThemes.any { it.id == id } }
                ?: iconThemes.first().id,
            onDismiss = { showPackPicker = false },
            onPick = { packId, drawableName ->
                if (repo.hasOverride(app)) repo.clearOverride(app)
                update { it.copy(iconPackId = packId, iconDrawable = drawableName) }
                repo.invalidateAppIcon(app.key)
                showPackPicker = false
            },
        )
    }
}

@Composable
private fun IconPackPickerDialog(
    app: AppInfo,
    themes: List<IconThemeInfo>,
    initialThemeId: String,
    onDismiss: () -> Unit,
    onPick: (packId: String, drawableName: String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val repo = LocalRepo.current
    val haptics = LocalHaptics.current
    var selectedPackId by remember(initialThemeId) { mutableStateOf(initialThemeId) }
    var query by remember { mutableStateOf("") }

    val loadedTheme by produceState<LoadedIconTheme?>(null, selectedPackId) {
        value = null
        value = repo.loadThemeForPicker(selectedPackId)
    }
    val allNames by produceState<List<String>>(emptyList(), loadedTheme) {
        val t = loadedTheme ?: run { value = emptyList(); return@produceState }
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { t.allDrawables() }
    }
    val suggested = remember(loadedTheme, app.packageName, app.className) {
        loadedTheme?.suggestedDrawable(app.packageName, app.className)
    }
    val filtered = remember(allNames, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allNames else allNames.filter { it.lowercase().contains(q) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainer,
            contentColor = cs.onSurface,
            shadowElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 28.dp)
                .fillMaxWidth()
                .heightIn(min = 360.dp, max = 680.dp),
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        stringResource(R.string.app_style_pick_pack),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cancel))
                    }
                }
                // Переключатель установленных наборов значков
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (t in themes) {
                        FilterChip(
                            selected = t.id == selectedPackId,
                            onClick = {
                                haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                                selectedPackId = t.id
                            },
                            label = { Text(t.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
                // Поиск значков по имени внутри набора
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.app_style_pack_search)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, null)
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Рекомендуемый значок для данного приложения (если есть в appfilter)
                val activeTheme = loadedTheme
                if (activeTheme != null && suggested != null && query.isBlank()) {
                    val recBmp by produceState<ImageBitmap?>(null, activeTheme, suggested) {
                        value = repo.renderThemeDrawable(activeTheme, suggested)
                    }
                    if (recBmp != null) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(cs.secondaryContainer)
                                .clickable {
                                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                    onPick(selectedPackId, suggested)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(recBmp!!, contentDescription = suggested, modifier = Modifier.size(44.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.app_style_pack_recommended),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = cs.onSecondaryContainer,
                                )
                                Text(
                                    suggested,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSecondaryContainer.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                // Сетка всех значков выбранного набора
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (activeTheme == null) {
                        CircularProgressIndicator()
                    } else if (filtered.isEmpty()) {
                        Text(
                            stringResource(R.string.nothing_found),
                            color = cs.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(filtered, key = { "$selectedPackId|$it" }) { drawableName ->
                                PackIconGridTile(
                                    loaded = activeTheme,
                                    drawableName = drawableName,
                                    onClick = {
                                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                        onPick(selectedPackId, drawableName)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackIconGridTile(
    loaded: LoadedIconTheme,
    drawableName: String,
    onClick: () -> Unit,
) {
    val repo = LocalRepo.current
    val cs = MaterialTheme.colorScheme
    val bmp by produceState<ImageBitmap?>(null, loaded, drawableName) {
        value = repo.renderThemeDrawable(loaded, drawableName)
    }
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(bmp!!, contentDescription = drawableName, modifier = Modifier.fillMaxSize())
        }
    }
}
