@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.example.expressivelauncher.ui.home

import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.components.BuiltinWallpaper
import com.example.expressivelauncher.ui.components.CustomWallpaper
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import com.example.expressivelauncher.ui.components.LauncherToast
import com.example.expressivelauncher.ui.components.LockWallpaper
import com.example.expressivelauncher.ui.components.cornerGlints
import com.example.expressivelauncher.ui.components.liquidPress
import com.example.expressivelauncher.ui.components.toComposeShape
import com.example.expressivelauncher.ui.theme.LocalThemeSpec
import com.example.expressivelauncher.ui.theme.accentColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class WallpaperTarget { BOTH, HOME, LOCK }

private val StudioColorPairs = listOf(
    intArrayOf(0xFF142130.toInt(), 0xFF233B52.toInt(), 0xFF101924.toInt()),
    intArrayOf(0xFF23182B.toInt(), 0xFF47314E.toInt(), 0xFF1C1424.toInt()),
    intArrayOf(0xFF18241E.toInt(), 0xFF33473C.toInt(), 0xFF151E19.toInt()),
    intArrayOf(0xFF16181D.toInt(), 0xFF282C35.toInt(), 0xFF101216.toInt()),
)

/**
 * Полноэкранная студия обоев в стиле Apple HIG iOS 26 (скриншот 6 справа):
 * чёрный фон, сверху капсулы «Отменить» и «Готово», в центре живой макет рабочего стола на обоях,
 * снизу круглые переключатели Коллекций («Пара»), Цвета, Фото и Размытия.
 */
@Composable
fun AnimatedVisibilityScope.WallpaperSheet(vm: LauncherViewModel, onDismiss: () -> Unit, onSystemPicker: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val ac = accentColors()
    val s by vm.settings.collectAsState()
    val appliedMsg = stringResource(R.string.wallpaper_applied)
    val failedMsg = stringResource(R.string.custom_wallpaper_failed)

    BackHandler { onDismiss() }

    val defaultPreset = if (theme.glass) BuiltinWallpaper.LIQUID_AZURE else BuiltinWallpaper.EXPRESSIVE_BLOOM
    var target by remember { mutableStateOf(WallpaperTarget.BOTH) }
    var selectedPreset by remember { mutableStateOf<BuiltinWallpaper?>(if (CustomWallpaper.image == null) defaultPreset else null) }
    var colorIndex by remember { mutableIntStateOf(-1) }
    var pickedUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var blurOn by remember { mutableStateOf(s.wallpaperBlur > 0.25f) }

    val handleUri: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) {
            pickedUri = uri
            selectedPreset = null
            colorIndex = -1
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), handleUri)
    val fallbackPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), handleUri)
    val launchPhotoPicker = {
        runCatching {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            runCatching { fallbackPicker.launch(arrayOf("image/*")) }
        }
        Unit
    }

    val previewBitmap by produceState<ImageBitmap?>(CustomWallpaper.image, selectedPreset, colorIndex, pickedUri) {
        value = withContext(Dispatchers.IO) {
            when {
                pickedUri != null -> {
                    val tmp = java.io.File(context.cacheDir, "wall_preview.tmp")
                    runCatching {
                        context.contentResolver.openInputStream(pickedUri!!)?.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                        CustomWallpaper.decode(tmp, androidx.compose.ui.unit.IntSize(540, 1200))?.asImageBitmap()
                    }.getOrNull().also { tmp.delete() }
                }
                colorIndex >= 0 -> renderColorGradient(StudioColorPairs[colorIndex % StudioColorPairs.size], 540, 1200).asImageBitmap()
                selectedPreset != null -> selectedPreset!!.render(540, 1200).asImageBitmap()
                else -> CustomWallpaper.image ?: BuiltinWallpaper.LIQUID_AZURE.render(540, 1200).asImageBitmap()
            }
        }
    }

    val lightGlass = theme.glass && com.example.expressivelauncher.ui.lightGlassSurface()
    val studioBg = when {
        lightGlass -> Color(0xFFF2F2F7)
        theme.glass -> Color(0xFF0B0C10)
        else -> cs.surface
    }
    val studioInk = if (lightGlass) Color(0xFF1C1C1E) else Color.White
    val cardBg = cs.surfaceContainerHigh
    val cardCorner = theme.uniformCorner ?: 36.dp

    Box(
        Modifier
            .fillMaxSize()
            .background(studioBg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---------- Верхняя панель: ТОЛЬКО «Отменить» слева и «Готово» справа (всегда на экране!) ----------
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioGlassPill(stringResource(R.string.cancel)) {
                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                    onDismiss()
                }

                StudioGlassPill(stringResource(R.string.home_edit_done), highlighted = true) {
                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                    scope.launch {
                        val applyHome = target != WallpaperTarget.LOCK
                        val applyLock = target != WallpaperTarget.HOME
                        var ok = true
                        if (pickedUri != null) {
                            if (applyHome) ok = ok && CustomWallpaper.save(context, pickedUri!!)
                            if (applyLock) ok = ok && LockWallpaper.save(context, pickedUri!!)
                        } else if (colorIndex >= 0 || selectedPreset != null) {
                            val bmp = withContext(Dispatchers.Default) {
                                if (colorIndex >= 0) renderColorGradient(StudioColorPairs[colorIndex % StudioColorPairs.size], 1080, 2400)
                                else selectedPreset!!.render(1080, 2400)
                            }
                            if (applyHome) ok = ok && CustomWallpaper.saveBitmap(context, bmp)
                            if (applyLock) ok = ok && LockWallpaper.saveBitmap(context, bmp)
                        }
                        if (ok) {
                            vm.updateSettings {
                                it.copy(
                                    customWallpaper = if (applyHome) true else it.customWallpaper,
                                    wallpaperBlur = if (blurOn) 0.55f else 0f,
                                )
                            }
                            if (applyHome && CustomWallpaper.hasFile(context)) {
                                CustomWallpaper.applyToSystem(context, WallpaperManager.FLAG_SYSTEM)
                            }
                            if (applyLock && LockWallpaper.hasFile(context)) {
                                withContext(Dispatchers.IO) {
                                    com.example.expressivelauncher.data.LockCollectionsStore.clearActivePreset(
                                        context,
                                        LockWallpaper.file(context),
                                    )
                                }
                                LockWallpaper.applyToSystemLock(context)
                            }
                            LauncherToast.show(appliedMsg)
                            onDismiss()
                        } else {
                            LauncherToast.show(failedMsg)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ---------- Центральная карточка живого предпросмотра ----------
            val cardShape = RoundedCornerShape(cardCorner)
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(0.47f)
                    .clip(cardShape)
                    .background(cardBg)
                    .then(
                        if (theme.glass) Modifier.cornerGlints(cardShape, 0.7f)
                        else Modifier.border(1.dp, cs.outlineVariant.copy(alpha = 0.6f), cardShape)
                    ),
            ) {
                previewBitmap?.let { img ->
                    Image(
                        img,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (blurOn) Modifier.blur(20.dp) else Modifier),
                    )
                }

                // Чистый минималистичный макет поверх обоев: центр обоев полностью открыт (без пустых квадратов и полосок)
                val previewShadow = androidx.compose.ui.graphics.Shadow(
                    Color.Black.copy(alpha = 0.42f),
                    androidx.compose.ui.geometry.Offset(0f, 1.5f),
                    5f,
                )
                if (target == WallpaperTarget.LOCK) {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 12.dp)) {
                            Text(
                                "12:30",
                                color = Color.White,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = if (theme.glass) FontWeight.Light else FontWeight.Bold,
                                    shadow = previewShadow,
                                ),
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.36f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Wallpaper, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(13.dp))
                            }
                            Box(
                                Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.36f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Settings, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                            }
                            Box(
                                Modifier.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.36f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.CameraAlt, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                } else {
                    val iconShape = when {
                        theme.lite -> CircleShape
                        theme.glass -> RoundedCornerShape(9.dp)
                        else -> s.iconShape.toComposeShape()
                    }
                    val dockSample = listOf(
                        Icons.Rounded.Call to Color(0xFF2E7D32),
                        Icons.Rounded.Explore to Color(0xFF1565C0),
                        Icons.Rounded.Email to Color(0xFF455A64),
                        Icons.Rounded.MusicNote to Color(0xFFC2185B),
                    )
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.Start,
                    ) {
                        // Лёгкие часы сверху слева, оставляя центр обоев полностью свободным
                        Text(
                            "12:30",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = if (theme.glass) FontWeight.Light else FontWeight.Bold,
                                shadow = previewShadow,
                            ),
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        )

                        if (theme.accentChrome) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(ac.panel.copy(alpha = 0.94f))
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    for ((ic, _) in dockSample) {
                                        Box(
                                            Modifier.size(26.dp).clip(iconShape).background(ac.field),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(ic, null, tint = ac.onField, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(CircleShape)
                                        .background(ac.field)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.Search, null, tint = ac.onField, modifier = Modifier.size(9.dp))
                                    Text(stringResource(R.string.liquid_search_pill), color = ac.onField, fontSize = 8.sp)
                                }
                            }
                        } else {
                            val dockBg = if (theme.glass) Color.White.copy(alpha = 0.22f) else Color.Transparent
                            val dockShape = RoundedCornerShape(if (theme.glass) 20.dp else 22.dp)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(dockShape)
                                    .background(dockBg)
                                    .then(if (theme.glass) Modifier.cornerGlints(dockShape, 0.80f) else Modifier)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                for ((ic, bg) in dockSample) {
                                    Box(
                                        Modifier
                                            .size(28.dp)
                                            .clip(iconShape)
                                            .background(if (theme.glass) Color.White.copy(alpha = 0.24f) else bg)
                                            .then(if (theme.glass) Modifier.border(0.75.dp, Color.White.copy(alpha = 0.45f), iconShape) else Modifier),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(ic, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Переключатель цели под превью: M3 Expressive Connected ButtonGroup / Liquid Glass Segmented
            val targets = listOf(
                WallpaperTarget.BOTH to stringResource(R.string.wallpaper_studio_pair),
                WallpaperTarget.HOME to stringResource(R.string.wallpaper_apply_home),
                WallpaperTarget.LOCK to stringResource(R.string.wallpaper_apply_lock),
            )
            com.example.expressivelauncher.ui.settings.ButtonGroup(targets, target) { target = it }

            Spacer(Modifier.height(12.dp))

            // ---------- Лента встроенных коллекций ----------
            BuiltinWallpaperStrip(
                selected = selectedPreset,
                onDarkSurface = theme.glass && !lightGlass,
                onPick = { preset ->
                    haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                    selectedPreset = preset
                    colorIndex = -1
                    pickedUri = null
                },
            )

            Spacer(Modifier.height(16.dp))

            // ---------- Нижний ряд кнопок студии (Пара / Цвет / Фото / Системные | Размытие) ----------
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioCircleButton(
                    label = stringResource(R.string.wallpaper_studio_pair),
                    selected = selectedPreset != null,
                    brush = Brush.linearGradient(listOf(Color(0xFF8EECE8), Color(0xFF1A48CC))),
                    onClick = {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        val list = BuiltinWallpaper.entries
                        val nextIdx = if (selectedPreset == null) 0 else (list.indexOf(selectedPreset) + 1) % list.size
                        selectedPreset = list[nextIdx]
                        colorIndex = -1
                        pickedUri = null
                    },
                )
                StudioCircleButton(
                    label = stringResource(R.string.wallpaper_studio_color),
                    selected = colorIndex >= 0,
                    brush = Brush.linearGradient(listOf(Color(0xFFFFDF85), Color(0xFFF4A261))),
                    onClick = {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        colorIndex = (colorIndex + 1) % StudioColorPairs.size
                        selectedPreset = null
                        pickedUri = null
                    },
                )
                StudioCircleButton(
                    label = stringResource(R.string.wallpaper_studio_photo),
                    selected = pickedUri != null,
                    icon = Icons.Rounded.PhotoLibrary,
                    onClick = {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        launchPhotoPicker()
                    },
                )
                StudioCircleButton(
                    label = stringResource(R.string.home_wallpaper),
                    selected = false,
                    icon = Icons.Rounded.Wallpaper,
                    onClick = {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        onSystemPicker()
                    },
                )

                val divColor = if (theme.glass) studioInk.copy(alpha = 0.22f) else cs.outlineVariant
                Box(Modifier.width(1.dp).height(38.dp).background(divColor))

                StudioCircleButton(
                    label = stringResource(R.string.wallpaper_studio_blur),
                    selected = blurOn,
                    icon = Icons.Rounded.WaterDrop,
                    onClick = {
                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                        blurOn = !blurOn
                    },
                )
            }
        }
    }
}

@Composable
private fun StudioGlassPill(text: String, highlighted: Boolean = false, onClick: () -> Unit) {
    val theme = LocalThemeSpec.current
    if (!theme.glass) {
        if (highlighted) {
            Button(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(text) }
        } else {
            FilledTonalButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(text) }
        }
        return
    }
    // В светлой теме вторичная капсула («Отменить») — белая с тёмной подписью, как в iOS;
    // на тёмном фоне студии — прозрачное светлое стекло с белой подписью
    val light = com.example.expressivelauncher.ui.lightGlassSurface()
    val bg = when {
        highlighted -> Color(0xFF007AFF).copy(alpha = 0.90f)
        light -> Color.White.copy(alpha = 0.94f)
        else -> Color.White.copy(alpha = 0.18f)
    }
    val ink = if (highlighted || !light) Color.White else Color(0xFF1C1C1E)
    Box(
        Modifier
            .liquidPress()
            .clip(CircleShape)
            .background(bg)
            .cornerGlints(CircleShape, if (highlighted) 1.0f else 0.8f)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink, style = MaterialTheme.typography.labelLarge, fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
private fun StudioCircleButton(
    label: String,
    selected: Boolean,
    brush: Brush? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    val corner by animateDpAsState(
        targetValue = if (!theme.glass && selected && !theme.lite) 14.dp else 22.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "studioBtnCorner",
    )
    val btnShape = if (theme.glass) CircleShape else RoundedCornerShape(corner.coerceAtLeast(0.dp))
    val bg = when {
        theme.glass -> if (selected) cs.onSurface.copy(alpha = 0.20f) else cs.surfaceContainerHigh
        selected -> cs.primaryContainer
        else -> cs.surfaceContainerHigh
    }
    val iconTint = when {
        theme.glass -> cs.onSurface
        selected -> cs.onPrimaryContainer
        else -> cs.onSurfaceVariant
    }
    val labelColor = when {
        theme.glass -> cs.onSurface.copy(alpha = if (selected) 1f else 0.76f)
        selected -> cs.onSurface
        else -> cs.onSurfaceVariant
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .then(if (theme.glass) Modifier.liquidPress() else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = if (theme.glass) null else ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(btnShape)
                .then(
                    if (brush != null) Modifier.background(brush)
                    else Modifier.background(bg)
                )
                .then(
                    when {
                        theme.glass -> Modifier.cornerGlints(btnShape, if (selected) 1.25f else 0.65f)
                        selected && brush != null -> Modifier.border(2.dp, cs.primary, btnShape)
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            label,
            color = labelColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected && !theme.glass) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

private fun renderColorGradient(colors: IntArray, w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), colors, null, Shader.TileMode.CLAMP)
    }
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    return bmp
}

/** Горизонтальная лента встроенных обоев с живыми миниатюрами. */
@Composable
fun BuiltinWallpaperStrip(
    selected: BuiltinWallpaper? = null,
    onDarkSurface: Boolean = false,
    onPick: (BuiltinWallpaper) -> Unit,
) {
    val theme = LocalThemeSpec.current
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (preset in BuiltinWallpaper.entries) {
            val isSel = preset == selected
            val thumb by produceState<ImageBitmap?>(null, preset) {
                value = withContext(Dispatchers.Default) { preset.render(160, 320).asImageBitmap() }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .then(if (theme.glass) Modifier.liquidPress() else Modifier)
                    .clickable { onPick(preset) },
            ) {
                val thumbShape = RoundedCornerShape(16.dp)
                val borderColor = if (onDarkSurface) Color.White else cs.primary
                val labelColor = when {
                    onDarkSurface -> if (isSel) Color.White else Color.White.copy(alpha = 0.65f)
                    isSel -> cs.onSurface
                    else -> cs.onSurfaceVariant
                }
                Box(
                    Modifier
                        .size(width = 62.dp, height = 108.dp)
                        .clip(thumbShape)
                        .background(if (onDarkSurface) Color(0xFF2C2C2E) else cs.surfaceContainerHighest)
                        .then(
                            when {
                                isSel -> Modifier.border(2.5.dp, borderColor, thumbShape)
                                theme.glass && onDarkSurface -> Modifier.cornerGlints(thumbShape, 0.7f)
                                else -> Modifier
                            }
                        ),
                ) {
                    thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                }
                Text(
                    stringResource(preset.titleRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
