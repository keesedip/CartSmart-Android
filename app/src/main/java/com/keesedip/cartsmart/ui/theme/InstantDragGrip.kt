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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/**
 * Instant-grab drag handle (⋮⋮) that starts dragging immediately on touch-down with zero
 * long-press delay. Consumes pointer events in [PointerEventPass.Initial] so parent
 * scroll containers (like LazyColumn) never steal the drag, and computes deltas in window
 * coordinates so visual translation and item swaps never cause jitter.
 */
@Composable
fun InstantDragGrip(
    itemKey: Any,
    isDragging: Boolean,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentStart by rememberUpdatedState(onDragStart)
    val currentDelta by rememberUpdatedState(onDragDelta)
    val currentEnd by rememberUpdatedState(onDragEnd)
    var gripCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = modifier
            .size(width = 34.dp, height = 42.dp)
            .onGloballyPositioned { gripCoords = it }
            .pointerInput(itemKey) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    down.consume()

                    var lastScreenY = gripCoords
                        ?.takeIf { it.isAttached }
                        ?.localToWindow(down.position)
                        ?.y
                        ?: down.position.y

                    var active = true
                    currentStart()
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

                            val screenY = gripCoords
                                ?.takeIf { it.isAttached }
                                ?.localToWindow(change.position)
                                ?.y
                                ?: change.position.y

                            val deltaY = screenY - lastScreenY
                            lastScreenY = screenY
                            change.consume()

                            if (deltaY != 0f) {
                                currentDelta(deltaY)
                            }
                        }
                    } finally {
                        if (active) {
                            active = false
                            currentEnd()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = "Direkt ziehen zum Sortieren",
            tint = if (isDragging) {
                BrandEmerald
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f)
            },
            modifier = Modifier.size(21.dp),
        )
    }
}
