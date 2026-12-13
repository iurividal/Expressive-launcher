package com.example.expressivelauncher.ui.settings

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.expressivelauncher.R
import com.example.expressivelauncher.ui.theme.LauncherThemes
import com.example.expressivelauncher.ui.theme.ThemeSpec

@Composable
internal fun ThemeCarousel(spec: ThemeSpec, onSelect: (ThemeSpec) -> Unit) {
    val themes = LauncherThemes.all
    val current = themes.indexOf(spec)
    fun step(delta: Int) = onSelect(themes[(current + delta + themes.size) % themes.size])
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scheme = MaterialTheme.colorScheme
    val screen = LocalConfiguration.current.screenHeightDp.dp
    val screenPixels = with(androidx.compose.ui.platform.LocalDensity.current) { screen.toPx() }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var inView by remember { mutableStateOf(false) }
    BoxWithConstraints(
        Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 452.dp).fillMaxWidth().pointerInput(current, rtl) {
            var distance = 0f
            detectHorizontalDragGestures(
                onDragStart = { distance = 0f },
                onDragEnd = {
                    if (kotlin.math.abs(distance) > 48.dp.toPx()) step(if ((distance < 0f) xor rtl) 1 else -1)
                },
            ) { _, delta -> distance += delta }
        },
        contentAlignment = Alignment.Center,
    ) {
        val width = minOf(maxWidth, 452.dp)
        val height = minOf(width * 1.40f, (screen * 0.62f).coerceAtLeast(260.dp))
        Column(
            Modifier.width(width),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AnimatedContent(
                targetState = spec,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "theme title",
            ) { selected ->
                Text(
                    stringResource(selected.title), Modifier.padding(horizontal = 24.dp),
                    color = scheme.onSurface, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                )
            }
            Box(
                Modifier.height(height)
                    .aspectRatio(1f / 2.04f, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(28.dp))
                    .onGloballyPositioned {
                        val bounds = it.boundsInWindow()
                        inView = bounds.bottom > 0f && bounds.top < screenPixels
                    },
            ) {
                AnimatedContent(
                    targetState = spec,
                    transitionSpec = {
                        (fadeIn(tween(260)) + slideInHorizontally(tween(300)) { it / 6 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(300)) { -it / 6 })
                    },
                    label = "theme preview",
                ) { selected ->
                    val (clip, poster) = when {
                        selected.glass -> R.raw.preview_glass to R.drawable.preview_glass_still
                        selected.lite -> R.raw.preview_lite to R.drawable.preview_lite_still
                        else -> R.raw.preview_expressive to R.drawable.preview_expressive_still
                    }
                    Box(Modifier.fillMaxSize()) {
                        Image(painterResource(poster), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        if (selected == spec && inView && lifecycle.isAtLeast(Lifecycle.State.RESUMED)) {
                            key(clip) {
                                AndroidView(factory = { ThemeVideo(it, clip) }, modifier = Modifier.fillMaxSize(),
                                    onRelease = { it.close() })
                            }
                        }
                    }
                }
            }
        }
        for (next in listOf(false, true)) {
            val shape = androidx.compose.foundation.shape.CircleShape
            Surface(
                onClick = { step(if (next) 1 else -1) },
                shape = shape, color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer,
                modifier = Modifier.align(if (next) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 12.dp).size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (next) Icons.AutoMirrored.Rounded.ArrowForward else Icons.AutoMirrored.Rounded.ArrowBack,
                        stringResource(if (next) R.string.theme_next else R.string.theme_previous),
                        Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

/** Only the visible theme holds a decoder. Keep the still visible until the first frame arrives. */
private class ThemeVideo(context: Context, private val clip: Int) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    init {
        alpha = 0f
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        close()
        try {
            val media = MediaPlayer()
            player = media
            resources.openRawResourceFd(clip).use { media.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val surface = Surface(texture)
            try { media.setSurface(surface) } finally { surface.release() }
            media.setVolume(0f, 0f)
            media.isLooping = true
            media.setOnPreparedListener { if (it === player) it.start() }
            media.setOnErrorListener { failed, _, _ -> if (failed === player) close(); true }
            media.prepareAsync()
        } catch (_: Exception) {
            close()
        }
    }

    fun close() {
        alpha = 0f
        player?.release()
        player = null
    }
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean { close(); return true }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) { if (player != null && alpha == 0f) alpha = 1f }
}
