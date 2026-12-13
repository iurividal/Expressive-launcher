package com.example.expressivelauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class SheetDrag(val panel: Modifier, val handle: Modifier)

/** Drag only the header. The rest of the sheet retains its own scroll and slider gestures. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberSheetDrag(onDismiss: () -> Unit): SheetDrag {
    val dismiss by rememberUpdatedState(onDismiss)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val distance = with(density) { 92.dp.toPx() }
    val fling = with(density) { 950.dp.toPx() }
    val motion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val position = remember { mutableFloatStateOf(0f) }
    var settle by remember { mutableStateOf<Job?>(null) }
    val drag = rememberDraggableState { delta ->
        position.floatValue = (position.floatValue + delta).coerceAtLeast(0f)
    }
    return SheetDrag(
        panel = Modifier.graphicsLayer { translationY = position.floatValue },
        handle = Modifier.draggable(
            state = drag,
            orientation = Orientation.Vertical,
            onDragStarted = { settle?.cancel() },
            onDragStopped = { velocity ->
                if (position.floatValue >= distance || velocity > fling) {
                    dismiss()
                } else {
                    settle = scope.launch {
                        Animatable(position.floatValue).animateTo(0f, motion) {
                            position.floatValue = value.coerceAtLeast(0f)
                        }
                    }
                }
            },
        ),
    )
}
