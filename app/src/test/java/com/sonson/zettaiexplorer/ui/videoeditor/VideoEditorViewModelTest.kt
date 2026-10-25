package com.sonson.zettaiexplorer.ui.videoeditor

import com.sonson.zettaiexplorer.data.video.VideoExportJob
import com.sonson.zettaiexplorer.data.video.VideoExportStarter
import com.sonson.zettaiexplorer.domain.MediaDetails
import com.sonson.zettaiexplorer.domain.PixelSize
import com.sonson.zettaiexplorer.domain.ResizeSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoEditorViewModelTest {
    private class RecordingStarter : VideoExportStarter {
        val jobs = mutableListOf<VideoExportJob>()
        override fun start(job: VideoExportJob) {
            jobs += job
        }
    }

    private val starter = RecordingStarter()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(details: MediaDetails = MediaDetails("/v/clip.mp4", 1, 1, 1920, 1080, 60_000L)) =
        VideoEditorViewModel("/v/clip.mp4", { details }, starter)

    @Test
    fun `it reads the duration and the size and starts untouched`() {
        val state = viewModel().state.value

        assertFalse(state.loading)
        assertEquals(60_000L, state.durationMs)
        assertEquals(PixelSize(1920, 1080), state.size)
        assertEquals(PixelSize(1920, 1080), state.output)
        assertFalse(state.savable)
    }

    @Test
    fun `a video with no duration cannot be edited`() {
        val state = viewModel(MediaDetails("/v/clip.mp4", 1, 1)).state.value

        assertTrue(state.failed)
        assertFalse(state.savable)
    }

    @Test
    fun `saving an untouched video starts nothing`() {
        val vm = viewModel()

        vm.saveCopy()

        assertTrue(starter.jobs.isEmpty())
    }

    @Test
    fun `a trimmed copy starts a job with the part kept`() = runBlocking {
        val vm = viewModel()
        vm.setTrim(5_000L, 20_000L)

        vm.saveCopy()

        assertEquals(VideoExportJob("/v/clip.mp4", 5_000L, 20_000L, false, null, replace = false), starter.jobs.single())
        assertEquals(VideoEditorEvent.Started(replace = false), vm.events.first())
        assertEquals(15_000L, vm.state.value.clipLengthMs)
    }

    @Test
    fun `an end at the end of the video is no end`() {
        val vm = viewModel()
        vm.setTrim(5_000L, 60_000L)

        vm.saveCopy()

        assertNull(starter.jobs.single().endMs)
    }

    @Test
    fun `muting alone is enough to export`() {
        val vm = viewModel()
        vm.setMuted(true)

        vm.replaceOriginal()

        assertEquals(VideoExportJob("/v/clip.mp4", 0L, null, true, null, replace = true), starter.jobs.single())
    }

    @Test
    fun `a smaller size gives an even height and shows the result size`() {
        val vm = viewModel()
        vm.setResize(ResizeSpec.Percent(50))

        assertEquals(PixelSize(960, 540), vm.state.value.output)
        vm.saveCopy()

        assertEquals(540, starter.jobs.single().height)
    }

    @Test
    fun `the handles never cross`() {
        val vm = viewModel()

        vm.setTrim(30_000L, 10_000L)

        val edit = vm.state.value.edit
        assertTrue(edit.endMs!! > edit.startMs)
    }

    @Test
    fun `a speed alone is enough to export and travels in the job`() {
        val vm = viewModel()
        vm.setSpeed(2f)

        assertEquals(30_000L, vm.state.value.outputLengthMs)
        vm.saveCopy()

        assertEquals(VideoExportJob("/v/clip.mp4", 0L, null, false, null, replace = false, speed = 2f), starter.jobs.single())
    }

    @Test
    fun `a whole minute is too long for a gif until it is trimmed`() {
        val vm = viewModel()
        vm.setGifMode(true)

        assertTrue(vm.state.value.gifTooLong)
        assertFalse(vm.state.value.savable)
        vm.setTrim(0L, 20_000L)

        assertFalse(vm.state.value.gifTooLong)
        assertTrue(vm.state.value.savable)
        assertEquals(200, vm.state.value.gifFrames)
        assertEquals(PixelSize(480, 270), vm.state.value.output)
    }

    @Test
    fun `a gif job carries the rate and size and never replaces the original`() {
        val vm = viewModel()
        vm.setGifMode(true)
        vm.setTrim(10_000L, 25_000L)
        vm.setGifFps(15)
        vm.setGifSide(320)

        vm.replaceOriginal()

        assertEquals(VideoExportJob("/v/clip.mp4", 10_000L, 25_000L, true, null, replace = false, gifFps = 15, gifSide = 320), starter.jobs.single())
        assertTrue(starter.jobs.single().isGif)
    }

    @Test
    fun `an untouched video can still become a gif when it is short enough`() {
        val short = MediaDetails("/v/clip.mp4", 1, 1, 640, 360, 12_000L)
        val vm = viewModel(short)
        vm.setGifMode(true)

        assertTrue(vm.state.value.savable)
        vm.saveCopy()

        assertEquals(1, starter.jobs.size)
    }
}
