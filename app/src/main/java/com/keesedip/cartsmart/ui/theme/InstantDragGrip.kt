package com.keesedip.cartsmart.ui.theme

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/**
 * Holds drag state and resting grip hitboxes in the stationary parent Column's coordinate space.
 * Keeping pointerInput on the stationary parent Column ensures that reordering items or changing
 * a dragged row's visuals NEVER disposes or cancels the active gesture, and deltas stay 100%
 * jitter-free even across rapid multi-row swaps.
 */
class InstantReorderState {
    var draggingId by mutableStateOf<String?>(null)
    var dragOffsetY by mutableFloatStateOf(0f)
    var containerCoords by mutableStateOf<LayoutCoordinates?>(null)
    val rowHeights = mutableStateMapOf<String, Float>()
    val gripCoordsMap = mutableStateMapOf<String, LayoutCoordinates>()

    fun findHitGripId(localX: Float, localY: Float, slopPx: Float): String? {
        val container = containerCoords?.takeIf { it.isAttached } ?: return null
        for ((id, gripCoords) in gripCoordsMap) {
            if (!gripCoords.isAttached) continue
            val rect = runCatching {
                container.localBoundingBoxOf(sourceCoordinates = gripCoords, clipBounds = false)
            }.getOrNull() ?: continue
            if (
                localX >= rect.left - slopPx &&
                localX <= rect.right + slopPx &&
                localY >= rect.top - slopPx &&
                localY <= rect.bottom + slopPx
            ) {
                return id
            }
        }
        return null
    }
}

@Composable
fun rememberInstantReorderState(key: Any = Unit): InstantReorderState =
    remember(key) { InstantReorderState() }

/**
 * Attaches an instant-grab (0 ms hold delay) vertical drag handler to a stationary Column.
 * Only activates when the initial finger touch lands on a registered [InstantDragGrip];
 * touches anywhere else pass through completely untouched for normal taps and scrolling.
 */
fun Modifier.instantReorderColumn(
    state: InstantReorderState,
    onDragStart: (String) -> Unit,
    onDragDelta: (String, Float) -> Unit,
    onDragEnd: (String) -> Unit,
): Modifier = composed {
    val currentStart by rememberUpdatedState(onDragStart)
    val currentDelta by rememberUpdatedState(onDragDelta)
    val currentEnd by rememberUpdatedState(onDragEnd)

    this
        .onGloballyPositioned { coords ->
            state.containerCoords = coords
        }
        .pointerInput(state) {
            val hitSlopPx = 8.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                val hitId = state.findHitGripId(
                    localX = down.position.x,
                    localY = down.position.y,
                    slopPx = hitSlopPx,
                ) ?: return@awaitEachGesture

                down.consume()
                var lastY = down.position.y
                var active = true
                currentStart(hitId)
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            change.consume()
                            break
                        }

                        val curY = change.position.y
                        val deltaY = curY - lastY
                        lastY = curY
                        change.consume()

                        if (deltaY != 0f) {
                            currentDelta(hitId, deltaY)
                        }
                    }
                } finally {
                    if (active) {
                        active = false
                        currentEnd(hitId)
                    }
                }
            }
        }
}

/**
 * Visual ⋮⋮ grip handle that registers its [LayoutCoordinates] in [reorderState]
 * so the parent [instantReorderColumn] can grab touches instantaneously with 0 ms delay.
 */
@Composable
fun InstantDragGrip(
    itemId: String,
    isDragging: Boolean,
    reorderState: InstantReorderState,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(itemId, reorderState) {
        onDispose {
            reorderState.gripCoordsMap.remove(itemId)
        }
    }

    Box(
        modifier = modifier
            .size(width = 36.dp, height = 42.dp)
            .onGloballyPositioned { gripCoords ->
                reorderState.gripCoordsMap[itemId] = gripCoords
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = "Direkt ziehen zum Sortieren",
            tint = if (isDragging) {
                BrandEmerald
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            },
            modifier = Modifier.size(21.dp),
        )
    }
}
