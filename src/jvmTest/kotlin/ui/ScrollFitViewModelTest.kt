package ui

import com.sdercolin.vlabeler.model.EntryNotes
import com.sdercolin.vlabeler.ui.editor.ScrollFitViewModel
import com.sdercolin.vlabeler.ui.editor.labeler.marker.EntryInPixel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ScrollFitViewModelTest {

    @Test
    fun `emit delivers the pending value with the current mode`() = runTest {
        val viewModel = ScrollFitViewModel(this)
        val events = mutableListOf<ScrollFitViewModel.Event>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.eventFlow.collect { events.add(it) }
        }

        viewModel.setMode(ScrollFitViewModel.Mode.FORWARD)
        viewModel.emit()
        advanceUntilIdle()
        assertEquals(listOf(ScrollFitViewModel.Event(0, ScrollFitViewModel.Mode.FORWARD)), events)

        collector.cancel()
    }

    @Test
    fun `emit resets the mode to normal`() = runTest {
        val viewModel = ScrollFitViewModel(this)
        val events = mutableListOf<ScrollFitViewModel.Event>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.eventFlow.collect { events.add(it) }
        }

        viewModel.setMode(ScrollFitViewModel.Mode.FORWARD)
        viewModel.emit()
        viewModel.emit()
        advanceUntilIdle()
        assertEquals(
            listOf(
                ScrollFitViewModel.Event(0, ScrollFitViewModel.Mode.FORWARD),
                ScrollFitViewModel.Event(0, ScrollFitViewModel.Mode.NORMAL),
            ),
            events,
        )

        collector.cancel()
    }

    @Test
    fun `emitNext alone does not emit an event`() = runTest {
        val viewModel = ScrollFitViewModel(this)
        val events = mutableListOf<ScrollFitViewModel.Event>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.eventFlow.collect { events.add(it) }
        }

        viewModel.emitNext()
        advanceUntilIdle()
        assertEquals(emptyList(), events)

        collector.cancel()
    }

    @Test
    fun `update without a matching entry does not emit even when waiting`() = runTest {
        val viewModel = ScrollFitViewModel(this)
        val events = mutableListOf<ScrollFitViewModel.Event>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.eventFlow.collect { events.add(it) }
        }

        viewModel.emitNext()
        viewModel.update(
            showLeftSide = true,
            horizontalScrollState = androidx.compose.foundation.ScrollState(0),
            canvasLength = 1000f,
            entriesInPixel = emptyList(),
            currentIndex = 0,
        )
        advanceUntilIdle()
        assertEquals(emptyList(), events)

        collector.cancel()
    }

    private fun entry(start: Float, end: Float, points: List<Float> = listOf()) = EntryInPixel(
        index = 0,
        sample = "s",
        name = "e",
        start = start,
        end = end,
        points = points,
        extras = listOf(),
        notes = EntryNotes(),
    )

    private fun calculate(
        entry: EntryInPixel,
        targetPointIndex: Int? = null,
        mode: ScrollFitViewModel.Mode = ScrollFitViewModel.Mode.NORMAL,
    ) = ScrollFitViewModel.calculateScrollValue(
        showLeftSide = true,
        scrollMax = 9000,
        canvasLength = 10000f,
        entry = entry,
        targetPointIndex = targetPointIndex,
        mode = mode,
    )

    @Test
    fun `calculateScrollValue centers a short entry without a target`() {
        assertEquals(4300, calculate(entry(4600f, 5000f)))
    }

    @Test
    fun `calculateScrollValue centers the target point`() {
        val long = entry(1000f, 9000f, points = listOf(1500f, 2000f))
        assertEquals(1500, calculate(long, targetPointIndex = 1))
        assertEquals(1500, calculate(long, targetPointIndex = 1, mode = ScrollFitViewModel.Mode.FORWARD))
    }

    @Test
    fun `calculateScrollValue falls back to the entry when the target point is missing`() {
        val short = entry(4000f, 6000f, points = listOf(4500f))
        assertEquals(calculate(short), calculate(short, targetPointIndex = 3))
    }

    @Test
    fun `calculateScrollValue clamps to the scroll range`() {
        assertEquals(0, calculate(entry(0f, 100f, points = listOf(10f)), targetPointIndex = 0))
        assertEquals(9000, calculate(entry(9900f, 10000f, points = listOf(9990f)), targetPointIndex = 0))
    }
}
