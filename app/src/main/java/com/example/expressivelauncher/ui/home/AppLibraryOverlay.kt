package com.example.expressivelauncher.ui.home

import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import com.example.expressivelauncher.ui.components.fadeUnderNavigationBar
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.RecentApps
import com.example.expressivelauncher.data.SearchEngines
import com.example.expressivelauncher.data.SearchLogic
import com.example.expressivelauncher.data.displayLabel
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.AppIconImage
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.rememberLiquidState
import com.example.expressivelauncher.ui.components.LocalBackdrop
import com.example.expressivelauncher.ui.components.LocalWallLiquid
import com.example.expressivelauncher.ui.components.liquidPress
import com.example.expressivelauncher.ui.components.LiquidSurface
import com.example.expressivelauncher.ui.components.blurredWallpaperBackground
import com.example.expressivelauncher.ui.components.bouncyClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class LibraryPod(
    val id: String,
    val titleRes: Int,
    val apps: List<AppInfo>,
    /** В «Предложениях» все 4 слота — крупные значки без мини-сетки в 4-м углу (как в iOS App Library). */
    val directFour: Boolean = false,
)

/**
 * Библиотека приложений Liquid Glass.
 * Используется и как основное меню приложений (свайп вверх в теме Liquid Glass),
 * и при зажатии кнопки «Поиск».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppLibraryOverlay(
    apps: List<AppInfo>,
    workTab: Boolean?,
    onSwitchProfile: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    onWebSearch: ((String) -> Unit)? = null,
    focusSearchSignal: Int = 0,
    autoFocusSearch: Boolean = false,
    active: Boolean,
    menuOpen: Boolean,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val settings = LocalSettings.current
    val engine = SearchEngines[settings.searchEngine.coerceIn(SearchEngines.indices)]
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    LaunchedEffect(Unit) { RecentApps.load(context) }
    LaunchedEffect(active, focusSearchSignal, autoFocusSearch) {
        if (!active) {
            query = ""
            expandedId = null
            if (searchFocused) focusManager.clearFocus(force = true)
            gridState.scrollToItem(0)
        } else if (focusSearchSignal > 0 || autoFocusSearch) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val recentKeys = RecentApps.keys
    val pods by androidx.compose.runtime.key(apps) {
        produceState(emptyList<LibraryPod>(), apps, recentKeys) {
            value = withContext(Dispatchers.Default) { buildLibraryPods(apps, recentKeys) }
        }
    }
    LaunchedEffect(workTab) { gridState.scrollToItem(0) }
    val expandedPod = pods.firstOrNull { it.id == expandedId }
    BackHandler(enabled = active && !menuOpen) {
        when {
            expandedPod != null -> expandedId = null
            query.isNotEmpty() || searchFocused -> {
                query = ""
                focusManager.clearFocus()
            }
            else -> onDismiss()
        }
    }

    val searchResults = remember(query, apps) {
        if (query.isBlank()) emptyList() else SearchLogic.searchApps(apps, query)
    }

    val libLiquid = rememberLiquidState()
    val canLib = Build.VERSION.SDK_INT >= 33
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardTint = if (dark) Color(0xFF202024) else Color(0xFFF9F9FB)
    val cardInk = if (dark) Color.White else Color(0xFF1C1C1E)
    var lastExpandedPod by remember { mutableStateOf<LibraryPod?>(null) }
    LaunchedEffect(expandedPod) {
        if (expandedPod != null) lastExpandedPod = expandedPod else expandedId = null
    }
    val podFocus by animateFloatAsState(
        targetValue = if (expandedPod != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 380f),
        label = "libraryPodFocus",
    )

    Box(
        modifier
            .fillMaxSize()
            .then(
                if (active) Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    if (expandedPod != null) expandedId = null else onDismiss()
                } else Modifier
            ),
    ) {
        // Фоновый слой-источник для стекла (НИКОГДА не содержит внутри себя стеклянные панели — иначе SIGSEGV)
        Box(
            Modifier
                .fillMaxSize()
                .then(if (canLib) Modifier.liquefiable(libLiquid) else Modifier)
                .blurredWallpaperBackground(
                    fallback = cardTint.copy(alpha = 0.88f),
                    scrim = if (dark) 0.52f else 0.61f,
                    scrimColor = if (dark) Color.Black else cardTint,
                ),
        )

        CompositionLocalProvider(
            LocalWallLiquid provides (if (canLib) libLiquid else null),
            LocalBackdrop provides null,
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val bgScale = 1f - 0.06f * podFocus
                    alpha = 1f - 0.62f * podFocus
                    scaleX = bgScale
                    scaleY = bgScale
                }
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .imePadding()
                .padding(horizontal = 18.dp),
        ) {
            Spacer(Modifier.height(10.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidSurface(
                    shape = CircleShape,
                    clearTint = cardTint,
                    tintAlphaOverride = if (dark) 0.48f else 0.60f,
                    shadow = false,
                    blockTouches = false,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).liquidPress(),
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = cardInk),
                        cursorBrush = SolidColor(cardInk),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            val trimmed = query.trim()
                            val autoMatch = settings.autoLaunchSingle && searchResults.isNotEmpty() &&
                                (searchResults.size == 1 || searchResults.first().sortKey.startsWith(trimmed.lowercase()))
                            when {
                                autoMatch -> onLaunch(searchResults.first(), null)
                                trimmed.isNotEmpty() && onWebSearch != null -> onWebSearch(engine.url(trimmed))
                                else -> searchResults.firstOrNull()?.let { onLaunch(it, null) }
                            }
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                            .onFocusChanged { searchFocused = it.isFocused },
                        decorationBox = { inner ->
                            Row(
                                Modifier.padding(start = 16.dp, end = if (query.isEmpty()) 16.dp else 0.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Search, null, tint = cardInk, modifier = Modifier.size(21.dp))
                                Box(Modifier.weight(1f)) {
                                    if (query.isEmpty()) Text(
                                        stringResource(if (searchFocused) R.string.search_apps else R.string.app_library_title),
                                        color = cardInk.copy(alpha = 0.96f),
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    inner()
                                }
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Rounded.Close, stringResource(R.string.clear_search), tint = cardInk)
                                    }
                                }
                            }
                        },
                    )
                }
                if (onOpenSettings != null) {
                    LiquidSurface(
                        shape = CircleShape,
                        clearTint = cardTint,
                        tintAlphaOverride = if (dark) 0.48f else 0.60f,
                        shadow = false,
                        blockTouches = false,
                        modifier = Modifier.size(48.dp).liquidPress().clip(CircleShape).clickable {
                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                            onOpenSettings()
                        },
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Settings, stringResource(R.string.home_settings), tint = cardInk)
                        }
                    }
                }
            }

            if (workTab != null) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().background(cardTint.copy(alpha = 0.60f), CircleShape).padding(3.dp)) {
                    for (work in listOf(false, true)) {
                        val selected = workTab == work
                        Box(
                            Modifier.weight(1f).heightIn(min = 40.dp).clip(CircleShape)
                                .background(if (selected) cardInk else Color.Transparent)
                                .selectable(selected, role = Role.Tab) {
                                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                    onSwitchProfile(work)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(if (work) R.string.profile_work else R.string.profile_personal),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) cardTint else cardInk,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            val navInset = WindowInsets.navigationBars.exclude(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
            AnimatedContent(
                targetState = query.isNotBlank(),
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(spring(0.84f, 420f), initialScale = 0.96f)) togetherWith
                        (fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.97f))
                },
                label = "librarySearchSwitch",
                modifier = Modifier.weight(1f).fadeUnderNavigationBar(navInset),
            ) { searching ->
            if (searching) {
                val trimmed = query.trim()
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 18.dp + navInset),
                ) {
                    itemsIndexed(searchResults, key = { _, app -> app.key }) { index, app ->
                        val top = if (index == 0) 24.dp else 0.dp
                        val bottom = if (index == searchResults.lastIndex) 24.dp else 0.dp
                        val shape = RoundedCornerShape(top, top, bottom, bottom)
                        Row(
                            Modifier.fillMaxWidth().clip(shape).background(cardTint.copy(alpha = 0.90f))
                                .bouncyClickable(
                                    { rect ->
                                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                        val start = rect.left + with(density) { 16.dp.toPx() }
                                        val side = with(density) { 42.dp.toPx() }
                                        onLaunch(app, Rect(start, rect.center.y - side / 2, start + side, rect.center.y + side / 2))
                                    },
                                    { rect -> onMenu(app, rect) },
                                )
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AppIconImage(app, 42.dp)
                            Text(
                                app.displayLabel, color = cardInk, style = MaterialTheme.typography.titleMedium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (onWebSearch != null && trimmed.isNotEmpty()) {
                        item(key = "web") {
                            val webShape = RoundedCornerShape(24.dp)
                            val divider = cardInk.copy(alpha = 0.10f)
                            Box(Modifier.padding(top = 12.dp).background(cardTint.copy(alpha = 0.90f), webShape)) {
                                Column(Modifier.fillMaxWidth().clip(webShape)) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .liquidPress()
                                            .clickable {
                                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                                onWebSearch(engine.url(trimmed))
                                            }
                                            .padding(horizontal = 18.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        EngineMark(engine, Modifier.size(36.dp))
                                        Text(
                                            stringResource(R.string.search_web, trimmed, engine.name),
                                            color = cardInk,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(0.7.dp).background(divider))
                                    FlowRow(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        for (alt in SearchEngines) {
                                            val isCur = alt.name == engine.name
                                            val chipBg = if (isCur) Color(alt.color).copy(alpha = 0.22f) else cardInk.copy(alpha = 0.08f)
                                            Row(
                                                Modifier
                                                    .clip(CircleShape)
                                                    .background(chipBg)
                                                    .clickable {
                                                        haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                                        onWebSearch(alt.url(trimmed))
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                EngineMark(alt, Modifier.size(18.dp))
                                                Text(
                                                    alt.name,
                                                    color = cardInk,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isCur) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(132.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 18.dp + navInset),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(pods, key = { it.id }) { pod ->
                        LibraryPodCard(
                            pod = pod,
                            ink = cardInk,
                            dark = dark,
                            onLaunch = onLaunch,
                            onMenu = onMenu,
                            onExpand = {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                expandedId = pod.id
                            },
                        )
                    }
                }
            }
            }
        }

        // Раскрытая категория поверх библиотеки: фон плавно затемняется, а карточка пружинно раскрывается и закрывается
        AnimatedVisibility(
            visible = expandedPod != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
        ) {
            val pod = expandedPod ?: lastExpandedPod ?: return@AnimatedVisibility
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { expandedId = null }
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val modalShape = RoundedCornerShape(36.dp)
                val darkModal = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val modalBg = if (darkModal) Color(0xFF1C1E26) else Color.White
                val modalInk = if (darkModal) Color.White else Color(0xFF1C1C1E)
                LiquidSurface(
                    shape = modalShape,
                    color = modalBg,
                    tintAlphaOverride = 0.88f,
                    frosted = true,
                    shadow = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateEnterExit(
                            enter = fadeIn(tween(170)) + scaleIn(
                                spring(dampingRatio = 0.78f, stiffness = 360f),
                                initialScale = 0.62f,
                            ),
                            exit = fadeOut(tween(150)) + scaleOut(
                                tween(170),
                                targetScale = 0.68f,
                            ),
                        ),
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(pod.titleRes),
                            color = modalInk,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 16.dp),
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(68.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 8.dp),
                        ) {
                            items(pod.apps, key = { it.key }) { app ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.bouncyClickable(
                                        { r ->
                                            val side = with(density) { 56.dp.toPx() }
                                            onLaunch(app, Rect(r.center.x - side / 2, r.top, r.center.x + side / 2, r.top + side))
                                        },
                                        { r -> onMenu(app, r) },
                                    ),
                                ) {
                                    AppIconImage(app, 56.dp)
                                    if (settings.drawerLabels && com.example.expressivelauncher.data.AppStyles.of(app.key)?.hideLabel != true) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            app.displayLabel,
                                            color = modalInk,
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun LibraryPodCard(
    pod: LibraryPod,
    ink: Color,
    dark: Boolean,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
    onExpand: () -> Unit,
) {
    val podShape = RoundedCornerShape(28.dp)
    val density = LocalDensity.current
    val title = stringResource(pod.titleRes)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).liquidPress(subtle = true).clip(podShape)
                .background(Color.White.copy(alpha = if (dark) 0.14f else 0.42f))
                .clickable(onClickLabel = title, onClick = onExpand),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(14.dp)) {
                val gap = 10.dp
                val slotSide = (maxWidth - gap) / 2f
                val showMiniCluster = !pod.directFour && pod.apps.size > 4
                val bigCount = if (showMiniCluster) 3 else minOf(pod.apps.size, 4)

                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    for (row in 0..1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            for (col in 0..1) {
                                val idx = row * 2 + col
                                if (showMiniCluster && idx == 3) {
                                    // Правый нижний угол: мини-сетка 2×2 из 4 значков (тап раскрывает всю категорию)
                                    MiniClusterSlot(
                                        apps = pod.apps.subList(3, minOf(7, pod.apps.size)),
                                        side = slotSide,
                                        onClick = onExpand,
                                    )
                                } else if (idx < bigCount) {
                                    val app = pod.apps[idx]
                                    val px = with(density) { slotSide.toPx() }
                                    Box(
                                        Modifier
                                            .size(slotSide)
                                            .semantics { contentDescription = app.displayLabel }
                                            .bouncyClickable(
                                                { r ->
                                                    onLaunch(
                                                        app,
                                                        Rect(r.center.x - px / 2f, r.center.y - px / 2f, r.center.x + px / 2f, r.center.y + px / 2f),
                                                    )
                                                },
                                                { r -> onMenu(app, r) },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AppIconImage(app, slotSide * 0.94f)
                                    }
                                } else {
                                    Spacer(Modifier.size(slotSide))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            color = ink,
            style = MaterialTheme.typography.labelMedium.copy(
                shadow = if (!dark) null else androidx.compose.ui.graphics.Shadow(
                    color = Color.Black.copy(alpha = 0.45f),
                    offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                    blurRadius = 4f,
                ),
            ),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniClusterSlot(apps: List<AppInfo>, side: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val gap = 4.dp
    val mini = (side - gap) / 2f
    Box(
        Modifier
            .size(side)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (r in 0..1) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (c in 0..1) {
                        val a = apps.getOrNull(r * 2 + c)
                        if (a != null) {
                            AppIconImage(a, mini * 0.92f, showBadge = false)
                        } else {
                            Spacer(Modifier.size(mini))
                        }
                    }
                }
            }
        }
    }
}

private fun buildLibraryPods(
    apps: List<AppInfo>,
    recentKeys: List<String>,
): List<LibraryPod> {
    if (apps.isEmpty()) return emptyList()
    val suggestions = RecentApps.suggestions(apps, recentKeys, 4)
    val recentAdded = apps.sortedByDescending { it.installTime }.take(8)

    val social = ArrayList<AppInfo>()
    val utilities = ArrayList<AppInfo>()
    val productivity = ArrayList<AppInfo>()
    val creativity = ArrayList<AppInfo>()
    val games = ArrayList<AppInfo>()
    val other = ArrayList<AppInfo>()

    for (app in apps) {
        val pkg = app.packageName.lowercase()
        val cat = app.category
        when {
            cat == ApplicationInfo.CATEGORY_GAME || "game" in pkg -> games += app
            cat == ApplicationInfo.CATEGORY_SOCIAL ||
                pkg.anyOf("telegram", "whatsapp", "viber", "discord", "vkontakte", "instagram", "facebook", "twitter", "threads", "messenger", "messaging", "dialer", "contacts") ->
                social += app
            cat == ApplicationInfo.CATEGORY_IMAGE || cat == ApplicationInfo.CATEGORY_VIDEO || cat == ApplicationInfo.CATEGORY_AUDIO ||
                pkg.anyOf("camera", "photos", "gallery", "music", "spotify", "youtube", "tiktok", "netflix", "player", "video", "editor") ->
                creativity += app
            cat == ApplicationInfo.CATEGORY_PRODUCTIVITY || cat == ApplicationInfo.CATEGORY_NEWS ||
                pkg.anyOf("mail", "gmail", "calendar", "notes", "docs", "sheets", "office", "notion", "bank", "sber", "tinkoff", "wallet", "pay", "finance") ->
                productivity += app
            app.isSystem ||
                pkg.anyOf("settings", "calculator", "clock", "deskclock", "files", "documents", "browser", "chrome", "safari", "vpn", "weather", "maps") ->
                utilities += app
            else -> other += app
        }
    }

    return buildList {
        if (suggestions.isNotEmpty()) add(LibraryPod("suggestions", R.string.cat_suggestions, suggestions, directFour = true))
        if (recentAdded.isNotEmpty()) add(LibraryPod("recent", R.string.cat_recent, recentAdded))
        if (social.isNotEmpty()) add(LibraryPod("social", R.string.cat_social, social))
        if (utilities.isNotEmpty()) add(LibraryPod("utilities", R.string.cat_utilities, utilities))
        if (productivity.isNotEmpty()) add(LibraryPod("productivity", R.string.cat_productivity, productivity))
        if (creativity.isNotEmpty()) add(LibraryPod("creativity", R.string.cat_creativity, creativity))
        if (games.isNotEmpty()) add(LibraryPod("games", R.string.cat_games, games))
        if (other.isNotEmpty()) add(LibraryPod("other", R.string.cat_other_apps, other))
    }
}

private fun String.anyOf(vararg needles: String): Boolean = needles.any { it in this }
