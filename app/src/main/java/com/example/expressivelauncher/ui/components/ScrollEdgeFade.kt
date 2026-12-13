package com.example.expressivelauncher.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Draws the same gradual veil as the settings in Expressive Keyboard. */
fun Modifier.scrollEdgeFade(top: Dp, bottom: Dp, tint: Color): Modifier = drawWithCache {
    val topHeight = if (top > 0.dp) (top + 28.dp).toPx().coerceAtMost(size.height * .42f) else 0f
    val bottomHeight = if (bottom > 0.dp) (bottom + 34.dp).toPx().coerceAtMost(size.height * .42f) else 0f
    val colors = listOf(.98f, .92f, .76f, .48f, .22f, .06f, 0f)
    val stops = listOf(0f, .22f, .44f, .64f, .80f, .92f, 1f)
    val topBrush = if (topHeight > 0f) Brush.verticalGradient(
        *stops.zip(colors.map { tint.copy(alpha = it) }).toTypedArray(), endY = topHeight,
    ) else null
    val bottomStart = size.height - bottomHeight
    val bottomBrush = if (bottomHeight > 0f) Brush.verticalGradient(
        *stops.zip(colors.map { tint.copy(alpha = it) }).asReversed()
            .map { (position, color) -> (1f - position) to color }.toTypedArray(),
        startY = bottomStart, endY = size.height,
    ) else null
    onDrawWithContent {
        drawContent()
        if (topBrush != null) drawRect(topBrush, size = Size(size.width, topHeight))
        if (bottomBrush != null) drawRect(bottomBrush, Offset(0f, bottomStart), Size(size.width, bottomHeight))
    }
}

/** Fade icon rows into the existing translucent background under the navigation handle. */
internal fun Modifier.fadeUnderNavigationBar(inset: Dp): Modifier {
    if (inset <= 0.dp) return this
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val depth = (inset + 18.dp).toPx().coerceAtMost(size.height)
        val start = size.height - depth
        val brush = Brush.verticalGradient(
            0f to Color.Transparent, .38f to Color.Black.copy(alpha = .14f),
            .64f to Color.Black.copy(alpha = .52f), 1f to Color.Black,
            startY = start, endY = size.height,
        )
        onDrawWithContent {
            drawContent()
            if (depth > 0f) drawRect(brush, Offset(0f, start), Size(size.width, depth), blendMode = BlendMode.DstOut)
        }
    }
}
