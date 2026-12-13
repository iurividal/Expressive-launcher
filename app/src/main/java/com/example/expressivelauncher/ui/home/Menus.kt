@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.example.expressivelauncher.ui.home

import com.example.expressivelauncher.ui.theme.accentColors
import android.content.pm.ShortcutInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.expressivelauncher.ui.components.LiquidSurface
import com.example.expressivelauncher.ui.components.liquidPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MenuDefaults
import com.example.expressivelauncher.ui.components.CustomWallpaper
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import com.example.expressivelauncher.ui.components.staggerIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.HomeItem
import com.example.expressivelauncher.data.ItemType
import com.example.expressivelauncher.data.ShortcutEntry
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.LocalFx
import com.example.expressivelauncher.ui.LocalRepo
import com.example.expressivelauncher.ui.LocalSettings
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import com.example.expressivelauncher.ui.components.GlassPanel
import com.example.expressivelauncher.ui.components.ThemedSurface
import com.example.expressivelauncher.ui.components.accentGlow
import kotlin.math.roundToInt

internal val LiquidDarkMenuColor = Color(0xFF1E1F26)

/** Размещает содержимое рядом с [anchor] (координаты окна): под ним, а если не помещается — над ним, не залезая под вырез камеры и системные бары. */
@Composable
fun AnchoredBox(anchor: Rect, content: @Composable () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val gap = with(density) { 8.dp.roundToPx() }
    val margin = with(density) { 12.dp.roundToPx() }
    val topSafe = WindowInsets.statusBars.getTop(density) + margin
    val bottomSafe = WindowInsets.navigationBars.getBottom(density) + margin
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val availH = (constraints.maxHeight - topSafe - bottomSafe).coerceAtLeast(1)
        val placeable = measurables.first().measure(
            Constraints(maxWidth = (constraints.maxWidth - 2 * margin).coerceAtLeast(1), maxHeight = availH)
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            val x = (anchor.center.x - placeable.width / 2f).roundToInt()
                .coerceIn(margin, (constraints.maxWidth - placeable.width - margin).coerceAtLeast(margin))
            val below = anchor.bottom + gap + placeable.height <= constraints.maxHeight - bottomSafe
            val maxY = (constraints.maxHeight - bottomSafe - placeable.height).coerceAtLeast(topSafe)
            val y = (if (below) anchor.bottom + gap else anchor.top - gap - placeable.height).roundToInt()
                .coerceIn(topSafe, maxY)
            placeable.place(x, y)
        }
    }
}

/** Меню вырастает из элемента, к которому привязано, и сворачивается обратно; [target] == null — закрыто. */
@Composable
fun <T : Any> AnimatedAnchoredMenu(target: T?, anchor: (T) -> Rect, screen: Size, content: @Composable (T) -> Unit) {
    var last by remember { mutableStateOf<T?>(null) }
    if (target != null) last = target
    val shown = last ?: return
    val a = anchor(shown)
    val origin = TransformOrigin((a.center.x / screen.width).coerceIn(0f, 1f), (a.center.y / screen.height).coerceIn(0f, 1f))
    val motion = MaterialTheme.motionScheme
    val glass = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current.glass
    AnimatedVisibility(
        visible = target != null,
        // В Liquid Glass — сочный упругий spring-морфинг прямо из значка приложения!
        enter = if (glass) {
            scaleIn(
                androidx.compose.animation.core.spring(dampingRatio = 0.90f, stiffness = 390f),
                initialScale = 0.78f,
                transformOrigin = origin,
            ) + fadeIn(androidx.compose.animation.core.tween(150))
        } else {
            scaleIn(motion.defaultSpatialSpec(), initialScale = 0.84f, transformOrigin = origin) + fadeIn(motion.fastEffectsSpec())
        },
        exit = if (glass) {
            scaleOut(
                androidx.compose.animation.core.tween(170, easing = androidx.compose.animation.core.FastOutLinearInEasing),
                targetScale = 0.78f,
                transformOrigin = origin,
            ) + fadeOut(androidx.compose.animation.core.tween(140))
        } else {
            scaleOut(motion.fastSpatialSpec(), targetScale = 0.84f, transformOrigin = origin) + fadeOut(motion.fastEffectsSpec())
        },
    ) {
        AnchoredBox(a) { content(shown) }
    }
}

/** Пункт меню. [custom] — произвольная строка вместо обычного пункта (например, изменение размера виджета). */
private class MenuEntry(
    val text: String = "",
    val icon: ImageVector? = null,
    val image: ImageBitmap? = null,
    val destructive: Boolean = false,
    val custom: (@Composable () -> Unit)? = null,
    val onClick: () -> Unit = {},
)

/**
 * Меню Material 3 Expressive: пункты разбиты на группы, группы стоят отдельными контейнерами с зазором,
 * у крайних групп внешние углы крупнее. Пункты — обычные значки и подписи, без цветных подложек.
 */
@Composable
private fun ExpressiveMenu(groups: List<List<MenuEntry>>) {
    val filled = groups.filter { it.isNotEmpty() }
    val haptics = LocalHaptics.current
    val cs = MaterialTheme.colorScheme
    val s = LocalSettings.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val panelBlur = spec.accentChrome && s.blurEverywhere
    Column(Modifier.width(IntrinsicSize.Max).widthIn(min = 200.dp, max = 300.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(MenuGroupGap)) {
        filled.forEachIndexed { gi, entries ->
            // Liquid Glass — стеклянные группы меню; Expressive с «Размытие везде» — размытие прямо на самой панели меню
            ThemedSurface(
                shape = menuGroupShape(gi, filled.size),
                color = cs.surfaceContainerLow,
                contentColor = cs.onSurface,
                shadowElevation = 3.dp,
                blurPanel = panelBlur,
                modifier = Modifier.fillMaxWidth().accentGlow(menuGroupShape(gi, filled.size)),
            ) {
                Column(Modifier.padding(vertical = 4.dp, horizontal = 4.dp)) {
                    entries.forEachIndexed { i, e ->
                        if (e.custom != null) e.custom.invoke()
                        else {
                            val tint = if (e.destructive) cs.error else cs.onSurfaceVariant
                            DropdownMenuItem(
                                text = { Text(e.text) },
                                onClick = { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); e.onClick() },
                                shape = menuItemShape(i, entries.size),
                                leadingIcon = {
                                    when {
                                        e.image != null -> Image(e.image, null, Modifier.size(24.dp).clip(CircleShape))
                                        e.icon != null -> Icon(e.icon, null, tint = tint)
                                    }
                                },
                                colors = MenuDefaults.itemColors(
                                    textColor = if (e.destructive) cs.error else cs.onSurface,
                                    leadingIconColor = tint,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Зазор между группами меню. */
private val MenuGroupGap = 4.dp

/** Группа меню: снаружи крупные скругления 24 dp, на стыках между группами — 10 dp. */
private fun menuGroupShape(index: Int, count: Int): RoundedCornerShape {
    val big = 24.dp; val small = 10.dp
    val top = if (index == 0) big else small
    val bottom = if (index == count - 1) big else small
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** Пункт меню: подсветка нажатия повторяет форму группы, крайние пункты скруглены сильнее. */
private fun menuItemShape(index: Int, count: Int): RoundedCornerShape {
    val big = 20.dp; val small = 8.dp
    val top = if (index == 0) big else small
    val bottom = if (index == count - 1) big else small
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** Ярлыки приложения (долгое нажатие): загружаются в фоне, до загрузки группы нет. */
@Composable
private fun shortcutEntries(app: AppInfo, onShortcut: (ShortcutInfo) -> Unit, onDismiss: () -> Unit): List<MenuEntry> {
    val repo = LocalRepo.current
    val shortcuts by produceState(emptyList<ShortcutEntry>(), app.key) { value = repo.shortcuts(app) }
    return shortcuts.map { s ->
        MenuEntry(s.label, icon = Icons.AutoMirrored.Rounded.OpenInNew, image = s.icon) { onShortcut(s.info); onDismiss() }
    }
}

/** Свой значок для одного приложения: сменить и вернуть обратно. */
@Composable
private fun iconOverrideEntries(app: AppInfo, onChangeIcon: (AppInfo) -> Unit, onDismiss: () -> Unit): List<MenuEntry> {
    val repo = LocalRepo.current
    return listOfNotNull(
        MenuEntry(stringResource(R.string.menu_customize), Icons.Rounded.Tune) { AppCustomize.app = app; onDismiss() },
        // «Сменить значок» и «Вернуть значок» — внутри «Настроить значок», в меню не дублируются
    )
}

/** Меню элемента на рабочем столе. */
@Composable
fun ItemMenu(
    item: HomeItem,
    app: AppInfo?,
    vm: LauncherViewModel,
    onDismiss: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onLaunchShortcut: (ShortcutInfo) -> Unit,
    onChangeIcon: (AppInfo) -> Unit,
    onSelect: (() -> Unit)? = null,
    onResize: (() -> Unit)? = null,
    onEditHome: (() -> Unit)? = null,
    onConfigureWidget: ((Int) -> Unit)? = null,
) {
    val repo = LocalRepo.current
    val settings = LocalSettings.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val shortcuts = if (item.type == ItemType.APP && app != null) shortcutEntries(app, onLaunchShortcut, onDismiss) else emptyList()

    if (spec.glass) {
        val entries = buildList {
            when (item.type) {
                ItemType.APP -> if (app != null) {
                    add(MenuEntry(stringResource(R.string.menu_customize), Icons.Rounded.Tune) { AppCustomize.app = app; onDismiss() })
                    if (onEditHome != null) {
                        add(MenuEntry(stringResource(R.string.menu_edit_home), Icons.Rounded.Edit) { onEditHome() })
                    }
                    add(MenuEntry(stringResource(R.string.menu_app_info), Icons.Rounded.Info) { repo.openAppInfo(app, null); onDismiss() })
                }
                ItemType.FOLDER -> {
                    add(MenuEntry(stringResource(R.string.menu_open), Icons.AutoMirrored.Rounded.OpenInNew) { onOpenFolder(item.id); onDismiss() })
                    if (!item.inDock) add(
                        MenuEntry(
                            stringResource(if (item.largeFolder) R.string.folder_make_small else R.string.folder_make_large),
                            Icons.Rounded.Tune,
                        ) { vm.setFolderSize(item.id, !item.largeFolder); onDismiss() },
                    )
                    if (onEditHome != null) add(MenuEntry(stringResource(R.string.menu_edit_home), Icons.Rounded.Edit) { onEditHome() })
                }
                ItemType.WIDGET -> {
                    if (onConfigureWidget != null && vm.widgets.canReconfigure(item.widgetId)) {
                        add(MenuEntry(stringResource(R.string.menu_reconfigure_widget), Icons.Rounded.Tune) { onConfigureWidget(item.widgetId); onDismiss() })
                    }
                    if (onEditHome != null) add(MenuEntry(stringResource(R.string.menu_edit_home), Icons.Rounded.Edit) { onEditHome() })
                }
                ItemType.CLOCK -> if (onEditHome != null) {
                    add(MenuEntry(stringResource(R.string.menu_edit_home), Icons.Rounded.Edit) { onEditHome() })
                }
            }
            addAll(shortcuts)
            add(MenuEntry(stringResource(R.string.menu_remove), Icons.Rounded.Close, destructive = true) { vm.removeItem(item.id); onDismiss() })
            if (item.type == ItemType.APP && app != null && !app.isSystem) {
                add(MenuEntry(stringResource(R.string.menu_uninstall), Icons.Rounded.RemoveCircleOutline, destructive = true) { repo.uninstall(app); onDismiss() })
            }
        }
        val showSizeBar = item.type == ItemType.APP && !item.inDock && !settings.lockLayout
        LiquidContextMenu(
            entries = entries,
            footer = if (showSizeBar) {
                {
                    AppSizeFooterBar(
                        currentW = item.w,
                        currentH = item.h,
                        onPickSpan = { nw, nh ->
                            val nx = item.x.coerceIn(0, (settings.columns - nw).coerceAtLeast(0))
                            val ny = item.y.coerceIn(0, (settings.rows - nh).coerceAtLeast(0))
                            vm.setItemBounds(item.id, nx, ny, nw, nh)
                            onDismiss()
                        },
                        onCustomResize = onResize?.let { r -> { onDismiss(); r() } },
                    )
                }
            } else null,
        )
        return
    }

    val overrides = if (item.type == ItemType.APP && app != null) iconOverrideEntries(app, onChangeIcon, onDismiss) else emptyList()
    val main = buildList {
        when (item.type) {
            ItemType.APP -> if (app != null) {
                add(MenuEntry(stringResource(R.string.menu_app_info), Icons.Rounded.Info) { repo.openAppInfo(app, null); onDismiss() })
                if (!item.inDock) add(MenuEntry(stringResource(R.string.menu_to_dock), Icons.Rounded.Home) { vm.moveToDock(item.id); onDismiss() })
                addAll(overrides)
            }
            ItemType.FOLDER -> {
                add(MenuEntry(stringResource(R.string.menu_open), Icons.AutoMirrored.Rounded.OpenInNew) { onOpenFolder(item.id); onDismiss() })
                // Размер папки: обычная 1×1 или большая 2×2 с сеткой 3×3 в миниатюре (в доке — только обычная)
                if (!item.inDock) add(MenuEntry(
                    stringResource(if (item.largeFolder) R.string.folder_make_small else R.string.folder_make_large),
                    Icons.Rounded.Tune,
                ) { vm.setFolderSize(item.id, !item.largeFolder); onDismiss() })
            }
            ItemType.WIDGET -> {
                if (onConfigureWidget != null && vm.widgets.canReconfigure(item.widgetId)) {
                    add(MenuEntry(stringResource(R.string.menu_reconfigure_widget), Icons.Rounded.Settings) { onConfigureWidget(item.widgetId); onDismiss() })
                }
                val w = stringResource(R.string.widget_width)
                val h = stringResource(R.string.widget_height)
                add(MenuEntry(custom = { ResizeRow(w, { vm.resizeWidget(item.id, -1, 0) }, { vm.resizeWidget(item.id, 1, 0) }) }))
                add(MenuEntry(custom = { ResizeRow(h, { vm.resizeWidget(item.id, 0, -1) }, { vm.resizeWidget(item.id, 0, 1) }) }))
            }
            ItemType.CLOCK -> Unit
        }
        if (onResize != null) {
            add(MenuEntry(stringResource(R.string.menu_resize), Icons.Rounded.Tune) { onDismiss(); onResize() })
        }
        if (onSelect != null && (item.type == ItemType.APP || item.type == ItemType.FOLDER)) {
            add(MenuEntry(stringResource(R.string.menu_select_more), Icons.Rounded.SelectAll) { onDismiss(); onSelect() })
        }
    }
    // Необратимые действия — отдельной группой в конце, цветом ошибки
    val danger = buildList {
        if (item.type == ItemType.APP && app != null && !app.isSystem) {
            add(MenuEntry(stringResource(R.string.menu_uninstall), Icons.Rounded.Delete, destructive = true) { repo.uninstall(app); onDismiss() })
        }
        add(MenuEntry(stringResource(R.string.menu_remove), Icons.Rounded.Close, destructive = true) { vm.removeItem(item.id); onDismiss() })
    }
    ExpressiveMenu(listOf(shortcuts, main, danger))
}

@Composable
private fun ResizeRow(label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        FilledTonalIconButton(onClick = onMinus, shapes = IconButtonDefaults.shapes(), modifier = with(com.example.expressivelauncher.ui.components.GlassControls) { Modifier.control() }, colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = com.example.expressivelauncher.ui.components.glassContainer(MaterialTheme.colorScheme.secondaryContainer))) { Icon(Icons.Rounded.Remove, null) }
        Spacer(Modifier.size(4.dp))
        FilledTonalIconButton(onClick = onPlus, shapes = IconButtonDefaults.shapes(), modifier = with(com.example.expressivelauncher.ui.components.GlassControls) { Modifier.control() }, colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = com.example.expressivelauncher.ui.components.glassContainer(MaterialTheme.colorScheme.secondaryContainer))) { Icon(Icons.Rounded.Add, null) }
    }
}

/** Меню приложения в шторке. */
@Composable
fun DrawerAppMenu(
    app: AppInfo,
    alreadyOnHome: Boolean,
    vm: LauncherViewModel,
    onDismiss: () -> Unit,
    onAdded: () -> Unit,
    onShortcut: (ShortcutInfo) -> Unit,
    onChangeIcon: (AppInfo) -> Unit,
    onSelect: () -> Unit,
) {
    val repo = LocalRepo.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val shortcuts = shortcutEntries(app, onShortcut, onDismiss)

    if (spec.glass) {
        val entries = buildList {
            if (!alreadyOnHome) add(MenuEntry(stringResource(R.string.menu_add_home), Icons.Rounded.Home) { vm.addApp(app); onAdded() })
            add(MenuEntry(stringResource(R.string.menu_customize), Icons.Rounded.Tune) { AppCustomize.app = app; onDismiss() })
            add(MenuEntry(stringResource(R.string.menu_hide), Icons.Rounded.VisibilityOff) {
                vm.updateSettings { it.copy(hiddenApps = it.hiddenApps + app.key) }; onDismiss()
            })
            add(MenuEntry(stringResource(R.string.menu_app_info), Icons.Rounded.Info) { repo.openAppInfo(app, null); onDismiss() })
            addAll(shortcuts)
            if (!app.isSystem) {
                add(MenuEntry(stringResource(R.string.menu_uninstall), Icons.Rounded.RemoveCircleOutline, destructive = true) { repo.uninstall(app); onDismiss() })
            }
        }
        LiquidContextMenu(entries = entries)
        return
    }

    val overrides = iconOverrideEntries(app, onChangeIcon, onDismiss)
    val main = buildList {
        if (!alreadyOnHome) add(MenuEntry(stringResource(R.string.menu_add_home), Icons.Rounded.Home) { vm.addApp(app); onAdded() })
        add(MenuEntry(stringResource(R.string.menu_select_more), Icons.Rounded.SelectAll) { onDismiss(); onSelect() })
        add(MenuEntry(stringResource(R.string.menu_hide), Icons.Rounded.VisibilityOff) {
            vm.updateSettings { it.copy(hiddenApps = it.hiddenApps + app.key) }; onDismiss()
        })
        addAll(overrides)
        add(MenuEntry(stringResource(R.string.menu_app_info), Icons.Rounded.Info) { repo.openAppInfo(app, null); onDismiss() })
    }
    val danger = if (!app.isSystem) {
        listOf(MenuEntry(stringResource(R.string.menu_uninstall), Icons.Rounded.Delete, destructive = true) { repo.uninstall(app); onDismiss() })
    } else emptyList()
    ExpressiveMenu(listOf(shortcuts, main, danger))
}

/**
 * Контекстное меню приложения в стиле Apple HIG iOS 26 Liquid Glass (скриншот 3):
 * единая скруглённая матовая стеклянная карточка, которая сама вытягивается за пальцем (`liquidPress`),
 * каждая строка внутри вытягивается при удержании (`liquidPress`), сверху красное удаление,
 * внизу — панель переключения размеров плитки (1×1, 2×1, 1×2, 2×2).
 */
@Composable
private fun LiquidContextMenu(
    entries: List<MenuEntry>,
    footer: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHaptics.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val bg = if (dark) LiquidDarkMenuColor else Color(0xFFF6F7FB)
    val ink = if (dark) Color.White else Color(0xFF1C1C1E)
    val danger = if (dark) Color(0xFFFF8B83) else Color(0xFFB2221B)
    val shape = RoundedCornerShape(28.dp)

    LiquidSurface(
        shape = shape,
        color = bg,
        alpha = 0.66f,
        frosted = true,
        tintAlphaOverride = 0.82f,
        shadow = true,
        contentColor = ink,
        modifier = Modifier.width(248.dp).liquidPress(draggablePanel = true),
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            entries.forEachIndexed { index, e ->
                if (index > 0) {
                    val newGroup = e.destructive != entries[index - 1].destructive
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(start = if (newGroup) 0.dp else 52.dp)
                            .height(if (newGroup) 5.dp else 0.5.dp)
                            .background(ink.copy(alpha = if (newGroup) 0.06f else 0.13f)),
                    )
                }
                if (e.custom != null) {
                    Box(Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) { e.custom.invoke() }
                } else {
                    val itemColor = if (e.destructive) danger else ink
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .liquidPress(subtle = true)
                            .clickable {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                e.onClick()
                            }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                            when {
                                e.image != null -> Image(e.image, null, Modifier.size(20.dp).clip(CircleShape))
                                e.icon != null -> Icon(e.icon, null, tint = itemColor, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text(
                            e.text,
                            color = itemColor,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (footer != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .height(0.6.dp)
                        .background(ink.copy(alpha = 0.10f)),
                )
                footer()
            }
        }
    }
}

/** Нижняя панель выбора размера плитки в карточке меню (как 5 иконок внизу скриншота 3). */
@Composable
private fun AppSizeFooterBar(
    currentW: Int,
    currentH: Int,
    onPickSpan: (Int, Int) -> Unit,
    onCustomResize: (() -> Unit)?,
) {
    val haptics = LocalHaptics.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val ink = if (dark) Color.White else Color(0xFF1C1C1E)
    val pillBg = if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val options = listOf(
            Triple(1, 1, 0),
            Triple(2, 1, 1),
            Triple(1, 2, 2),
            Triple(2, 2, 3),
        )
        options.forEach { (w, h, kind) ->
            val selected = currentW == w && currentH == h
            Box(
                Modifier
                    .size(width = 42.dp, height = 38.dp)
                    .liquidPress()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) pillBg else Color.Transparent)
                    .clickable {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        onPickSpan(w, h)
                    },
                contentAlignment = Alignment.Center,
            ) {
                SizeGlyph(kind = kind, color = if (selected) ink else ink.copy(alpha = 0.52f))
            }
        }
        if (onCustomResize != null) {
            Box(
                Modifier
                    .size(width = 42.dp, height = 38.dp)
                    .liquidPress()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        onCustomResize()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Tune, null, tint = ink.copy(alpha = 0.65f), modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun SizeGlyph(kind: Int, color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val st = 1.6.dp.toPx()
        val r = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        when (kind) {
            0 -> {
                // 1×1 сетка 2×2 точек (как первая иконка на скриншоте 3)
                val dot = size.width * 0.36f
                val gap = size.width * 0.14f
                val cr = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                drawRoundRect(color, Offset(0f, 0f), Size(dot, dot), cr)
                drawRoundRect(color, Offset(dot + gap, 0f), Size(dot, dot), cr)
                drawRoundRect(color, Offset(0f, dot + gap), Size(dot, dot), cr)
                drawRoundRect(color, Offset(dot + gap, dot + gap), Size(dot, dot), cr)
            }
            1 -> {
                // 2×1 широкая карточка
                drawRoundRect(color, Offset(0f, size.height * 0.22f), Size(size.width, size.height * 0.56f), r, style = Stroke(st))
                drawCircle(color, 1.5.dp.toPx(), Offset(size.width * 0.26f, size.height * 0.44f))
            }
            2 -> {
                // 1×2 вертикальная карточка
                drawRoundRect(color, Offset(size.width * 0.18f, 0f), Size(size.width * 0.64f, size.height), r, style = Stroke(st))
                drawCircle(color, 1.5.dp.toPx(), Offset(size.width * 0.42f, size.height * 0.28f))
            }
            else -> {
                // 2×2 большая карточка
                drawRoundRect(color, Offset(0f, 0f), size, r, style = Stroke(st))
                drawCircle(color, 1.8.dp.toPx(), Offset(size.width * 0.30f, size.height * 0.30f))
            }
        }
    }
}

/** Сколько после открытия меню касание фона ещё не закрывает его. */
const val MENU_GUARD_MS = 350L

/**
 * Меню долгого нажатия на пустом месте — по приёмам Expressive: одно главное действие (виджеты) крупнее
 * и залито основным цветом, остальные тональные и круглые — контраст цвета и формы задаёт иерархию.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AnimatedVisibilityScope.HomeMenu(
    vm: LauncherViewModel,
    anchor: Offset,
    onDismiss: () -> Unit,
    onWidgets: () -> Unit,
    onWallpaper: () -> Unit,
    onApps: () -> Unit,
    onSettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val s = LocalSettings.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    // Меню появляется, пока палец ещё на экране: случайное касание ладонью или вторым пальцем
    // в первые мгновения не должно его закрывать
    val openedAt = remember { android.os.SystemClock.uptimeMillis() }
    val useLawnchair = !spec.glass && s.homeMenuStyle == com.example.expressivelauncher.data.HomeMenuStyle.LAWNCHAIR
    Box(
        Modifier
            .fillMaxSize()
            .background(
                when {
                    useLawnchair -> Color.Transparent
                    spec.accentChrome -> cs.scrim.copy(alpha = 0.45f)
                    else -> cs.scrim.copy(alpha = 0.30f)
                },
            )
            .clickable(interactionSource = null, indication = null) {
                if (android.os.SystemClock.uptimeMillis() - openedAt > MENU_GUARD_MS) onDismiss()
            },
    )
    if (useLawnchair) {
        val pop = Modifier.animateEnterExit(
            enter = scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.93f) +
                fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.88f) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        )
        AnchoredBox(Rect(anchor, 1f)) {
            LawnchairHomeMenu(
                vm = vm,
                onDismiss = onDismiss,
                onWallpaper = onWallpaper,
                onWidgets = onWidgets,
                onApps = onApps,
                onSettings = onSettings,
                modifier = pop,
            )
        }
        return
    }
    val slide = Modifier.animateEnterExit(
        enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it },
        exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it },
    )
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars), contentAlignment = Alignment.BottomCenter) {
        if (spec.accentChrome) {
            AccentHomeMenu(onWidgets, onWallpaper, onSettings, Modifier.padding(horizontal = 12.dp, vertical = 4.dp).widthIn(max = 480.dp).fillMaxWidth().then(slide))
            return@Box
        }
        ThemedSurface(
            shape = MaterialTheme.shapes.extraLargeIncreased,
            color = cs.surfaceContainer,
            contentColor = cs.onSurface,
            shadowElevation = 3.dp,
            modifier = Modifier.padding(16.dp).fillMaxWidth().then(slide),
        ) {
            // Liquid Glass: три одинаковые стеклянные плитки, как в iOS; в Lite главная — крупнее и залита цветом
            val glassTheme = spec.glass
            Row(Modifier.padding(12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeMenuTile(
                    Icons.Rounded.Widgets, stringResource(R.string.home_widgets), cs.primary, cs.onPrimary,
                    rest = 28.dp, pressed = 16.dp, emphasized = !glassTheme, onClick = onWidgets,
                    modifier = Modifier.weight(if (glassTheme) 1f else 1.4f).fillMaxHeight().staggerIn(0),
                )
                HomeMenuTile(
                    Icons.Rounded.Wallpaper, stringResource(R.string.home_wallpaper), cs.secondaryContainer, cs.onSecondaryContainer,
                    rest = 28.dp, pressed = 16.dp, emphasized = false, onClick = onWallpaper,
                    modifier = Modifier.weight(1f).fillMaxHeight().staggerIn(1),
                )
                HomeMenuTile(
                    Icons.Rounded.Settings, stringResource(R.string.home_settings), cs.tertiaryContainer, cs.onTertiaryContainer,
                    rest = 28.dp, pressed = 16.dp, emphasized = false, onClick = onSettings,
                    modifier = Modifier.weight(1f).fillMaxHeight().staggerIn(2),
                )
            }
        }
    }
}

/**
 * Компактное меню рабочего стола в стиле Lawnchair / Pixel:
 * отдельные сгруппированные карточки с прозрачными зазорами-разделителями (сквозь них видны чёткие обои),
 * цвет и размытие самой панели — как у контекстного меню приложения ([ExpressiveMenu]).
 */
@Composable
private fun LawnchairHomeMenu(
    vm: LauncherViewModel,
    onDismiss: () -> Unit,
    onWallpaper: () -> Unit,
    onWidgets: () -> Unit,
    onApps: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val cs = MaterialTheme.colorScheme
    val s = LocalSettings.current
    val spec = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current
    val appliedMsg = stringResource(R.string.wallpaper_applied)
    // Цвет и поведение размытия самой панели — точно такие же, как в ExpressiveMenu при удержании приложения
    val panelBlur = spec.accentChrome && s.blurEverywhere
    val panelColor = cs.surfaceContainerLow
    val ink = cs.onSurface
    val iconTint = cs.onSurfaceVariant

    val currentWall = com.example.expressivelauncher.ui.components.CustomWallpaper.image
        ?: com.example.expressivelauncher.ui.components.WallpaperBlur.clear?.image
        ?: com.example.expressivelauncher.ui.components.WallpaperBlur.frame?.image
    val recent by produceState<List<java.io.File>>(emptyList(), CustomWallpaper.version) {
        value = CustomWallpaper.recent(context)
    }
    var applying by remember { androidx.compose.runtime.mutableStateOf(false) }

    val outer = 26.dp
    val seam = 6.dp
    val topCardShape = RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = seam, bottomEnd = seam)
    val midCardShape = RoundedCornerShape(seam)
    val botCardShape = RoundedCornerShape(topStart = seam, topEnd = seam, bottomStart = outer, bottomEnd = outer)

    @Composable
    fun MenuRow(
        icon: ImageVector,
        labelRes: Int,
        onClick: () -> Unit,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable {
                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                    onClick()
                }
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            Text(
                stringResource(labelRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = ink,
            )
        }
    }

    Column(
        modifier = modifier.width(316.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // Верхний блок: лента быстрых обоев + «Обои и стиль» в одной карточке (как на макете Lawnchair)
        ThemedSurface(
            shape = topCardShape,
            color = panelColor,
            contentColor = ink,
            shadowElevation = 3.dp,
            blurPanel = panelBlur,
            modifier = Modifier.fillMaxWidth().accentGlow(topCardShape),
        ) {
            Column(Modifier.fillMaxWidth()) {
                if (currentWall != null || recent.isNotEmpty()) Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)
                        .height(114.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Текущие обои
                    if (currentWall != null) Box(
                        Modifier.weight(1.62f).fillMaxHeight().clip(RoundedCornerShape(18.dp))
                            .clickable {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                onWallpaper()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            currentWall,
                            contentDescription = stringResource(R.string.home_wallpaper),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(cs.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = cs.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    for ((index, file) in recent.withIndex()) {
                        val thumb by produceState<ImageBitmap?>(null, file) {
                            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                CustomWallpaper.decode(file, androidx.compose.ui.unit.IntSize(140, 260))?.asImageBitmap()
                            }
                        }
                        val tileShape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier
                                .weight(0.76f)
                                .fillMaxHeight()
                                .clip(tileShape)
                                .background(cs.surfaceContainerHighest)
                                .clickable(enabled = !applying) {
                                    applying = true
                                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                    scope.launch {
                                        val ok = CustomWallpaper.saveFile(context, file)
                                        if (ok) {
                                            vm.updateSettings { it.copy(customWallpaper = true) }
                                            com.example.expressivelauncher.ui.components.CustomWallpaper.applyToSystem(
                                                context,
                                                android.app.WallpaperManager.FLAG_SYSTEM,
                                            )
                                            com.example.expressivelauncher.ui.components.LauncherToast.show(appliedMsg)
                                        }
                                        onDismiss()
                                    }
                                },
                        ) {
                            thumb?.let {
                                Image(
                                    it,
                                    contentDescription = stringResource(R.string.wallpaper_recent, index + 1),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
                MenuRow(Icons.Rounded.Palette, R.string.home_menu_wallpaper_style, onWallpaper)
            }
        }

        // Остальные пункты — отдельными карточками с прозрачными зазорами между ними
        val separateRows = listOf(
            Triple(Icons.Rounded.Widgets, R.string.home_widgets, onWidgets),
            Triple(Icons.Rounded.Apps, R.string.home_menu_apps_list, onApps),
            Triple(Icons.Rounded.Settings, R.string.home_settings, onSettings),
        )
        separateRows.forEachIndexed { idx, (icon, labelRes, act) ->
            val cardShape = if (idx == separateRows.lastIndex) botCardShape else midCardShape
            ThemedSurface(
                shape = cardShape,
                color = panelColor,
                contentColor = ink,
                shadowElevation = 3.dp,
                blurPanel = panelBlur,
                modifier = Modifier.fillMaxWidth().accentGlow(cardShape),
            ) {
                MenuRow(icon, labelRes, act)
            }
        }
    }
}

/**
 * Меню стола в Expressive: насыщенная панель тёмного тона акцента со свечением, внутри — три кнопки во всю
 * ширину, собранные в группу (снаружи крупные углы 28 dp, на стыках 8 dp, как у сгруппированных кнопок M3
 * Expressive). Кнопка под пальцем скругляется сильнее — морфинг формы. Размеры — как у кнопки Medium/Large:
 * высота 72 dp, значок 28 dp, подпись titleLarge.
 */
@Composable
private fun AccentHomeMenu(onWidgets: () -> Unit, onWallpaper: () -> Unit, onSettings: () -> Unit, modifier: Modifier) {
    val ac = accentColors()
    val shape = RoundedCornerShape(36.dp)
    val s = LocalSettings.current
    val blurUnder = s.blurEverywhere && s.blurBackground && s.blurStrength > 0f && LocalFx.current.blur && android.os.Build.VERSION.SDK_INT >= 31
    Box(
        modifier
            .accentGlow(shape)
            .clip(shape)
            // Полупрозрачная — только поверх размытия («Размытие везде»), иначе сквозь неё читался бы док
            .background(ac.panel.copy(alpha = if (blurUnder) 0.78f else 0.97f))
            .padding(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val items = listOf(
                Triple(Icons.Rounded.Widgets, R.string.home_widgets, onWidgets),
                Triple(Icons.Rounded.Wallpaper, R.string.home_wallpaper, onWallpaper),
                Triple(Icons.Rounded.Settings, R.string.home_settings, onSettings),
            )
            items.forEachIndexed { i, (icon, label, click) ->
                AccentMenuButton(icon, stringResource(label), i, items.size, click, Modifier.staggerIn(i))
            }
        }
    }
}

@Composable
private fun AccentMenuButton(icon: ImageVector, text: String, index: Int, count: Int, onClick: () -> Unit, modifier: Modifier) {
    val ac = accentColors()
    val source = remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    val haptics = LocalHaptics.current
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.Dp>()
    // Плавное скругление в капсулу внутри 36dp-контейнера (сохраняет концентричность углов, без «выламывания» рамки)
    val outer = 28.dp; val inner = 8.dp; val pressedCorner = 36.dp
    val top by animateDpAsState(if (isPressed) pressedCorner else if (index == 0) outer else inner, spatial, label = "top")
    val bottom by animateDpAsState(if (isPressed) pressedCorner else if (index == count - 1) outer else inner, spatial, label = "bottom")
    val pressScale by animateFloatAsState(if (isPressed) 0.985f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "accentMenuScale")
    Surface(
        onClick = { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); onClick() },
        shape = RoundedCornerShape(
            // Пружина может «перелететь» за ноль: отрицательные углы Compose не принимает, и это падение
            topStart = top.coerceAtLeast(0.dp), topEnd = top.coerceAtLeast(0.dp),
            bottomStart = bottom.coerceAtLeast(0.dp), bottomEnd = bottom.coerceAtLeast(0.dp),
        ),
        color = ac.field,
        contentColor = ac.onField,
        interactionSource = source,
        modifier = modifier.fillMaxWidth().heightIn(min = 72.dp).graphicsLayer { scaleX = pressScale; scaleY = pressScale },
    ) {
        Row(
            Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

/** Плитка меню: при нажатии углы сжимаются (морфинг формы Expressive). */
@Composable
private fun HomeMenuTile(
    icon: ImageVector, text: String,
    container: Color, onContainer: Color,
    rest: androidx.compose.ui.unit.Dp, pressed: androidx.compose.ui.unit.Dp, emphasized: Boolean,
    onClick: () -> Unit, modifier: Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    val haptics = LocalHaptics.current
    val corner by animateDpAsState(if (isPressed) pressed else rest, MaterialTheme.motionScheme.fastSpatialSpec(), label = "tileCorner")
    val glass = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current.glass
    // В Liquid Glass плитки — стекло поверх стеклянной панели меню: обои не подкладываются второй раз
    ThemedSurface(
        onClick = { haptics.play(HapticKind.CLICK, HapticGroup.TOUCH); onClick() },
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = if (glass) MaterialTheme.colorScheme.onSurface else onContainer,
        interactionSource = source,
        overBlur = true,
        modifier = modifier,
    ) {
        Column(
            Modifier.padding(vertical = 20.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, modifier = Modifier.size(if (emphasized) 32.dp else 24.dp))
            Spacer(Modifier.size(8.dp))
            Text(
                text,
                style = if (emphasized) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.labelLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
