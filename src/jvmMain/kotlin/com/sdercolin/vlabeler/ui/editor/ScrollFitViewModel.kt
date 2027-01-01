package com.sdercolin.vlabeler.ui.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import com.sdercolin.vlabeler.ui.editor.labeler.marker.EntryInPixel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

@Stable
class ScrollFitViewModel(private val coroutineScope: CoroutineScope) {

    private val _eventFlow = MutableSharedFlow<Event>(replay = 0)
    val eventFlow = _eventFlow.asSharedFlow()

    private var pendingValue: Int = 0
    private var waitingNext = false

    data class Event(val value: Int, val mode: Mode)

    /**
     * Fitting mode
     */
    enum class Mode {
        /**
         * Normal mode, place the entry in the center of the screen. If the entry is too long, place the specified side
         * of the entry on the same side of the screen with some margin.
         */
        NORMAL,

        /**
         * Forward mode, place the entry's start in the center of the screen. Only forward (right) movement is emitted.
         */
        FORWARD,
    }

    private var mode: Mode = Mode.NORMAL

    /**
     * Set the fitting mode before calling [update]. Any [emit] call will reset the mode to [Mode.NORMAL].
     */
    fun setMode(mode: Mode) {
        this.mode = mode
    }

    fun update(
        showLeftSide: Boolean,
        horizontalScrollState: ScrollState,
        canvasLength: Float,
        entriesInPixel: List<EntryInPixel>,
        currentIndex: Int,
        targetPointIndex: Int? = null,
    ) {
        val entry = entriesInPixel.find { it.index == currentIndex } ?: return
        update(
            calculateScrollValue(
                showLeftSide,
                horizontalScrollState.maxValue,
                canvasLength,
                entry,
                targetPointIndex,
                mode,
            ),
        )
    }

    private fun update(value: Int) {
        pendingValue = value
        if (waitingNext) {
            waitingNext = false
            emit()
        }
    }

    fun emit() {
        val eventMode = mode
        mode = Mode.NORMAL
        coroutineScope.launch {
            _eventFlow.emit(Event(pendingValue, eventMode))
        }
    }

    fun emitNext() {
        waitingNext = true
    }

    companion object {
        private const val MIN_SCREEN_RATIO_OFFSET = 20

        /**
         * Calculates the scroll value to fit the [entry] on the screen. If [targetPointIndex] refers to an existing
         * point of the entry, that point is placed in the center of the screen regardless of the [mode].
         */
        internal fun calculateScrollValue(
            showLeftSide: Boolean,
            scrollMax: Int,
            canvasLength: Float,
            entry: EntryInPixel,
            targetPointIndex: Int?,
            mode: Mode,
        ): Int {
            val screenLength = canvasLength - scrollMax
            val start = entry.start
            val end = entry.end
            val targetPoint = targetPointIndex?.let { entry.points.getOrNull(it) }
            val target = if (targetPoint != null) {
                targetPoint - screenLength / 2
            } else {
                val center = if (end - start <= screenLength - (2 * screenLength / MIN_SCREEN_RATIO_OFFSET)) {
                    (start + end) / 2
                } else {
                    if (showLeftSide) {
                        start + screenLength / 2 - screenLength / MIN_SCREEN_RATIO_OFFSET
                    } else {
                        end - screenLength / 2 + screenLength / MIN_SCREEN_RATIO_OFFSET
                    }
                }
                when (mode) {
                    Mode.NORMAL -> center - screenLength / 2
                    Mode.FORWARD -> start - screenLength / 2
                }
            }
            return target.toInt().coerceAtMost(scrollMax).coerceAtLeast(0)
        }
    }
}
