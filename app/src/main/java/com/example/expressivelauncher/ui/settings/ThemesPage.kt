@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.expressivelauncher.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.ColorSource
import com.example.expressivelauncher.data.GlassIconStyle
import com.example.expressivelauncher.data.IconHighlight
import com.example.expressivelauncher.data.Settings
import com.example.expressivelauncher.data.ThemeMode
import com.example.expressivelauncher.ui.components.toComposeShape
import com.example.expressivelauncher.ui.theme.LauncherThemes
import com.example.expressivelauncher.ui.theme.SeedColors
import com.example.expressivelauncher.ui.theme.ThemeOption
import com.example.expressivelauncher.ui.theme.ThemeSpec
import com.example.expressivelauncher.ui.theme.accentColors
import com.example.expressivelauncher.ui.theme.rememberThemeSwitch
import kotlin.math.roundToInt

/** Динамические цвета из обоев есть только на Android 12+. */
val dynamicColorSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Страница «Темы»: выбор темы, её собственные настройки и светлый/тёмный режим. */
@Composable
fun ThemesPage(vm: LauncherViewModel) {
    val s by vm.settings.collectAsState()
    val switch = rememberThemeSwitch()
    ThemeCarousel(LauncherThemes.of(s.style)) { spec ->
        vm.updateSettings { it.copy(style = spec.style) }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ThemeOptionsSection(vm, LauncherThemes.of(s.style))
        SettingsSection(stringResource(R.string.appearance_mode)) { ThemeModeItem(vm) }
    }
}

/**
 * Мини-рабочий стол в стиле темы [spec]: реальные обои пользователя (или спокойный студийный фон),
 * часы, ряд значков и док — без пёстрых «нейрослопных» кругов, радужных градиентов и фальшивых полосок.
 */
@Composable
fun MiniDesktop(spec: ThemeSpec, s: Settings, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val wall = com.example.expressivelauncher.ui.components.CustomWallpaper.image
    val outer = when {
        spec.uniformCorner != null -> RoundedCornerShape(spec.uniformCorner)
        spec.glass -> RoundedCornerShape(24.dp)
        else -> RoundedCornerShape(20.dp)
    }
    val fallbackBg = when {
        spec.glass -> Brush.verticalGradient(listOf(Color(0xFF132038), Color(0xFF1E3554), Color(0xFF0E1624)))
        spec.lite -> Brush.verticalGradient(listOf(Color(0xFF1F242C), Color(0xFF2B313B)))
        else -> Brush.verticalGradient(listOf(cs.surfaceContainerHighest, cs.surfaceContainerHigh))
    }
    val darkBackdrop = wall != null || spec.glass || spec.lite || cs.surface.luminance() < 0.5f
    Box(
        modifier
            .clip(outer)
            .background(fallbackBg)
            .border(0.75.dp, cs.outlineVariant.copy(alpha = 0.35f), outer),
    ) {
        if (wall != null) {
            androidx.compose.foundation.Image(
                wall,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.30f),
                        0.5f to Color.Black.copy(alpha = 0.10f),
                        1f to Color.Black.copy(alpha = 0.38f),
                    ),
                ),
            )
        }
        MiniClock(spec, darkBackdrop, Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 10.dp))
        val columns = s.columns.coerceIn(4, 5)
        val glyphs = listOf(Icons.Rounded.Call, Icons.Rounded.Email, Icons.Rounded.PhotoCamera, Icons.Rounded.MusicNote, Icons.Rounded.Map)
        val iconSize = (26f * s.iconScale).coerceIn(22f, if (spec.accentChrome) 26f else 30f).dp
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (i in 0 until columns) {
                    MiniIcon(spec, s, i, glyphs[i % glyphs.size], iconSize)
                }
            }
            if (s.showDock) MiniDock(spec, s, columns.coerceAtMost(4), iconSize, glyphs)
        }
    }
}

@Composable
private fun MiniClock(spec: ThemeSpec, onDark: Boolean, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val ink = if (onDark) Color.White else cs.onSurface
    val shadow = if (onDark) androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.4f), androidx.compose.ui.geometry.Offset(0f, 1f), 4f) else null
    when {
        spec.glass -> Text("12:30", modifier, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light, style = MaterialTheme.typography.headlineMedium.copy(shadow = shadow))
        spec.boldHeadlines -> Text(
            "12:30",
            modifier = modifier,
            color = ink,
            style = MaterialTheme.typography.headlineSmallEmphasized.copy(shadow = shadow),
        )
        else -> Text("12:30", modifier, color = ink, fontSize = 24.sp, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.headlineSmall.copy(shadow = shadow))
    }
}

/** Значок превью: стеклянная плашка, единая форма Expressive или стоковый круг — честно повторяет реальный стол. */
@Composable
private fun MiniIcon(spec: ThemeSpec, s: Settings, index: Int, glyph: ImageVector, size: Dp) {
    val cs = MaterialTheme.colorScheme
    val ac = accentColors()
    val shape: Shape
    val bg: Color
    val fg: Color
    when {
        spec.glass -> { shape = RoundedCornerShape(size * 0.3f); bg = Color.White.copy(alpha = 0.22f); fg = Color.White }
        // Lite: как значки стокового Pixel — белые круги с цветным рисунком
        spec.lite -> {
            shape = CircleShape; bg = Color.White
            fg = listOf(Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFF34A853), Color(0xFFFBBC05))[index % 4]
        }
        else -> {
            // M3 Expressive: единая форма значков из настроек и спокойная тональная палитра без карнавала
            shape = s.iconShape.toComposeShape()
            bg = if (spec.accentChrome) ac.field else cs.secondaryContainer
            fg = if (spec.accentChrome) ac.onField else cs.onSecondaryContainer
        }
    }
    Box(
        Modifier.size(size).clip(shape).background(bg)
            .then(if (spec.glass) Modifier.border(1.dp, Color.White.copy(alpha = 0.45f), shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(glyph, null, tint = fg, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun MiniDock(spec: ThemeSpec, s: Settings, count: Int, iconSize: Dp, glyphs: List<ImageVector>) {
    val cs = MaterialTheme.colorScheme
    val ac = accentColors()
    if (spec.accentChrome) {
        // Реальный док M3 Expressive: акцентная тёмная панель со светлой строкой поиска и рядом значков внутри
        val dockShape = RoundedCornerShape(14.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(dockShape)
                .background(ac.panel)
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(11.dp)
                    .clip(CircleShape)
                    .background(ac.field)
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = ac.onField, modifier = Modifier.size(8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (i in 0 until count) MiniIcon(spec, s, i + 3, glyphs[(i + 3) % glyphs.size], iconSize * 0.75f)
            }
        }
        return
    }
    val shape = when {
        spec.uniformCorner != null -> RoundedCornerShape(spec.uniformCorner)
        else -> RoundedCornerShape(50)
    }
    val bg = when {
        spec.glass -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.16f)))
        // Lite: у дока нет панели, значки прямо на обоях — как на рабочем столе в этой теме
        spec.lite -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
        else -> Brush.verticalGradient(listOf(cs.surfaceContainerHigh, cs.surfaceContainerHigh))
    }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(bg)
            .then(if (spec.glass) Modifier.border(1.dp, Color.White.copy(alpha = 0.5f), shape) else Modifier)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        for (i in 0 until count) MiniIcon(spec, s, i + 3, glyphs[(i + 3) % glyphs.size], iconSize * 0.85f)
    }
}

/** Светлый / тёмный / как в системе. Меняется с кросс-фейдом. */
@Composable
fun ThemeModeItem(vm: LauncherViewModel) {
    val s by vm.settings.collectAsState()
    val switch = rememberThemeSwitch()
    ChoiceItem(
        Icons.Rounded.Contrast, stringResource(R.string.appearance_mode), null,
        listOf(
            ThemeMode.SYSTEM to stringResource(R.string.theme_system),
            ThemeMode.LIGHT to stringResource(R.string.theme_light),
            ThemeMode.DARK to stringResource(R.string.theme_dark),
        ),
        s.themeMode,
    ) { v -> switch { vm.updateSettings { it.copy(themeMode = v) } } }
}

/** «Динамические цвета из обоев» и свой акцент, если они выключены или недоступны (Android ниже 12). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DynamicColorItems(vm: LauncherViewModel) {
    val s by vm.settings.collectAsState()
    val switch = rememberThemeSwitch()
    if (dynamicColorSupported) {
        ToggleItem(
            Icons.Rounded.Wallpaper, stringResource(R.string.dynamic_colors), stringResource(R.string.dynamic_colors_hint),
            s.colorSource == ColorSource.WALLPAPER,
        ) { on -> switch { vm.updateSettings { it.copy(colorSource = if (on) ColorSource.WALLPAPER else ColorSource.CUSTOM) } } }
    }
    if (s.colorSource == ColorSource.CUSTOM || !dynamicColorSupported) {
        GroupItem {
            Column(Modifier.padding(16.dp)) {
                ItemTitle(Icons.Rounded.Palette, stringResource(R.string.accent_color), null)
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (c in SeedColors) {
                        ColorDot(Color(c), s.seedColor == c && s.colorSource == ColorSource.CUSTOM, size = 40.dp) {
                            switch { vm.updateSettings { it.copy(seedColor = c, colorSource = ColorSource.CUSTOM) } }
                        }
                    }
                }
            }
        }
    }
}

/** Настройки, которые есть у выбранной темы. */
@Composable
fun ThemeOptionsSection(vm: LauncherViewModel, spec: ThemeSpec) {
    val s by vm.settings.collectAsState()
    fun upd(f: (Settings) -> Settings) = vm.updateSettings(f)
    SettingsSection(stringResource(R.string.theme_preferences)) {
        LauncherWallpaperItems(vm)
        if (ThemeOption.BLUR_STRENGTH in spec.options) {
            SliderItem(Icons.Rounded.BlurOn, stringResource(R.string.blur_strength), s.blurStrength, 0.25f..2f, { "${(it * 100).roundToInt()}%" }, steps = 6) { v ->
                upd { it.copy(blurStrength = v) }
            }
            if (Build.VERSION.SDK_INT < 31) InfoItem(stringResource(R.string.glass_no_blur_old_android))
        }
        if (ThemeOption.GLASS_OPACITY in spec.options) {
            SliderItem(
                Icons.Rounded.BlurOn, stringResource(R.string.glass_fluidity), s.glassFluidity / 1.5f,
                0.2f..2f, { "${(it * 100).roundToInt()}%" }, steps = 17,
            ) { v -> upd { it.copy(glassFluidity = v * 1.5f) } }
            // Показываем прозрачность, храним плотность тонировки
            SliderItem(Icons.Rounded.Opacity, stringResource(R.string.glass_transparency), 1f - s.glassOpacity, 0.2f..0.85f, { "${(it * 100).roundToInt()}%" }, steps = 12) { v ->
                upd { it.copy(glassOpacity = 1f - v) }
            }
        }
        if (ThemeOption.DYNAMIC_COLOR in spec.options || ThemeOption.ACCENT in spec.options) DynamicColorItems(vm)
        if (ThemeOption.GLOW in spec.options) {
            val off = stringResource(R.string.glow_off)
            SliderItem(Icons.Rounded.Lightbulb, stringResource(R.string.glow_strength), s.glowStrength, 0f..1f, { if (it < 0.01f) off else "${(it * 100).roundToInt()}%" }, steps = 9) { v ->
                upd { it.copy(glowStrength = v) }
            }
        }
        if (ThemeOption.BLUR_EVERYWHERE in spec.options) {
            ToggleItem(Icons.Rounded.BlurOn, stringResource(R.string.blur_everywhere), stringResource(R.string.blur_everywhere_hint), s.blurEverywhere) { v ->
                upd { it.copy(blurEverywhere = v) }
            }
        }
        if (ThemeOption.ANIM_INTENSITY in spec.options) {
            SliderItem(Icons.Rounded.Animation, stringResource(R.string.anim_intensity), s.animBounce, 0f..2f, { "${(it * 100).roundToInt()}%" }, steps = 7) { v ->
                upd { it.copy(animBounce = v) }
            }
        }
        if (spec.lite) InfoItem(stringResource(R.string.theme_lite_info))
    }
    if (ThemeOption.GLASS_ICONS in spec.options) {
        // Отдельный раздел «Иконки»: блики, их сила, стиль, маска и набор значков
        SettingsSection(stringResource(R.string.glass_icons_section)) {
            ChoiceItem(
                Icons.Rounded.WaterDrop, stringResource(R.string.icon_highlights), stringResource(R.string.icon_highlights_hint),
                listOf(
                    IconHighlight.OFF to stringResource(R.string.highlight_off),
                    IconHighlight.CORNERS to stringResource(R.string.highlight_corners),
                    IconHighlight.FULL to stringResource(R.string.highlight_full),
                ),
                s.glassIconHighlight,
            ) { v -> upd { it.copy(glassIconHighlight = v) } }
            if (s.glassIconHighlight != IconHighlight.OFF) {
                SliderItem(Icons.Rounded.WaterDrop, stringResource(R.string.highlight_strength), s.glassHighlightStrength, 0.2f..1.2f, { "${(it * 100).roundToInt()}%" }, steps = 9) { v ->
                    upd { it.copy(glassHighlightStrength = v) }
                }
            }
            ChoiceItem(
                Icons.Rounded.Palette, stringResource(R.string.glass_icon_style), null,
                listOf(
                    GlassIconStyle.NORMAL to stringResource(R.string.icon_style_normal),
                    GlassIconStyle.CLEAR to stringResource(R.string.icon_style_clear),
                    GlassIconStyle.TINTED to stringResource(R.string.icon_style_tinted),
                ),
                s.glassIconStyle,
            ) { v -> upd { it.copy(glassIconStyle = v) } }
            GroupItem {
                Column(Modifier.padding(top = 12.dp)) {
                    Text(
                        stringResource(R.string.icon_mask), Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    )
                    ShapePicker(s.glassIconShape) { v -> upd { it.copy(glassIconShape = v) } }
                }
            }
            IconPackPicker(vm)
        }
    }
}

@Composable
private fun InfoItem(text: String) {
    GroupItem { Box(Modifier.padding(12.dp)) { InfoCard(Icons.Rounded.Palette, text) } }
}

/**
 * Выбор набора значков (icon pack формата ADW / Nova / Lawnchair, appfilter.xml). Наборы ищутся среди
 * установленных приложений; значков Apple в лаунчере нет — набор в стиле iOS 26 ставится из Google Play.
 * Приложения, которых нет в наборе, получают обычный значок с маской темы.
 */
@Composable
fun IconPackPicker(vm: LauncherViewModel) {
    val s by vm.settings.collectAsState()
    val themes by vm.iconThemes.collectAsState()
    val repo = com.example.expressivelauncher.ui.LocalRepo.current
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { repo.refreshThemes() }
    val packs = themes.filter { it.id.startsWith("pack:") }
    fun select(id: String) = vm.updateSettings { it.copy(iconTheme = id) }
    GroupItem(onClick = { select("") }) {
        PackRow(stringResource(R.string.icon_theme_system), s.iconTheme.isEmpty())
    }
    for (p in packs) {
        GroupItem(onClick = { select(p.id) }) { PackRow(p.name, s.iconTheme == p.id) }
    }
    ActionItem(
        Icons.Rounded.Search, stringResource(R.string.icon_pack_find), stringResource(R.string.icon_pack_find_hint),
        onClick = {
            val q = android.net.Uri.encode("iOS 26 icon pack")
            val market = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://search?q=$q&c=apps"))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            val web = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/search?q=$q&c=apps"))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(market) }.onFailure { runCatching { context.startActivity(web) } }
        },
    )
}

@Composable
private fun PackRow(name: String, selected: Boolean) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, tint = cs.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * «Обои лаунчера»: своя картинка, которую лаунчер рисует сам. Только её жидкое стекло может преломлять:
 * пикселей живых обоев приложению система не даёт. Картинка выбирается системным выбором фото —
 * без разрешений на доступ к файлам.
 */
@Composable
fun LauncherWallpaperItems(vm: LauncherViewModel) {
    val s by vm.settings.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val version = com.example.expressivelauncher.ui.components.CustomWallpaper.version
    val hasFile = remember(version) { com.example.expressivelauncher.ui.components.CustomWallpaper.hasFile(context) }
    val failed = stringResource(R.string.custom_wallpaper_failed)
    val applied = stringResource(R.string.wallpaper_applied)
    val handleUri: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) scope.launch {
            if (com.example.expressivelauncher.ui.components.CustomWallpaper.save(context, uri)) {
                vm.updateSettings { it.copy(customWallpaper = true) }
                com.example.expressivelauncher.ui.components.CustomWallpaper.applyToSystem(context)
                com.example.expressivelauncher.ui.components.LauncherToast.show(applied)
            } else {
                com.example.expressivelauncher.ui.components.LauncherToast.show(failed)
            }
        }
    }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
        onResult = handleUri,
    )
    val fallbackPick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
        onResult = handleUri,
    )
    val launchPicker = {
        runCatching {
            pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            runCatching { fallbackPick.launch(arrayOf("image/*")) }
        }
        Unit
    }
    ToggleItem(
        Icons.Rounded.Wallpaper, stringResource(R.string.custom_wallpaper), stringResource(R.string.custom_wallpaper_hint),
        s.customWallpaper && hasFile,
    ) { on ->
        if (on && !hasFile) launchPicker() else {
            vm.updateSettings { it.copy(customWallpaper = on) }
            if (on) scope.launch { com.example.expressivelauncher.ui.components.CustomWallpaper.applyToSystem(context) }
        }
    }
    ActionItem(Icons.Rounded.Palette, stringResource(R.string.custom_wallpaper_pick), stringResource(R.string.custom_wallpaper_pick_hint), onClick = launchPicker)
    GroupItem {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.wallpaper_presets), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.example.expressivelauncher.ui.home.BuiltinWallpaperStrip { preset ->
                scope.launch {
                    val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { preset.render(1080, 2400) }
                    if (com.example.expressivelauncher.ui.components.CustomWallpaper.saveBitmap(context, bmp)) {
                        vm.updateSettings { it.copy(customWallpaper = true) }
                        com.example.expressivelauncher.ui.components.CustomWallpaper.applyToSystem(context)
                        com.example.expressivelauncher.ui.components.LauncherToast.show(applied)
                    }
                }
            }
        }
    }
    if (hasFile && s.customWallpaper) {
        // Правка своих обоев: затемнение, размытие (запекается в картинку — стекло видит то же), листание
        SliderItem(Icons.Rounded.Opacity, stringResource(R.string.wallpaper_dim), s.wallpaperDim, 0f..0.7f, { "${(it * 100).roundToInt()}%" }) { v ->
            vm.updateSettings { it.copy(wallpaperDim = v) }
        }
        SliderItem(Icons.Rounded.BlurOn, stringResource(R.string.wallpaper_blur), s.wallpaperBlur, 0f..1f, { "${(it * 100).roundToInt()}%" }, steps = 9) { v ->
            vm.updateSettings { it.copy(wallpaperBlur = v) }
        }
        ToggleItem(Icons.Rounded.Wallpaper, stringResource(R.string.wallpaper_parallax), stringResource(R.string.wallpaper_parallax_hint), s.wallpaperParallax) { on ->
            vm.updateSettings { it.copy(wallpaperParallax = on) }
        }
    }
}
