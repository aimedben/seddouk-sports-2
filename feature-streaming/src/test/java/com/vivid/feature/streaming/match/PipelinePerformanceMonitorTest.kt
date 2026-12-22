package com.vivid.feature.streaming.match

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PipelinePerformanceMonitorTest {

    @Test
    fun recordsLiveReplayLiveComparisonSnapshotsWithStableResolution() {
        var fakeClockMs = 0L
        var fakeCpuMs = 0L
        var usedBytes = 64L * 1024L * 1024L
        val maxBytes = 512L * 1024L * 1024L

        val monitor = PipelinePerformanceMonitor(
            clockMs = { fakeClockMs },
            cpuTimeMs = { fakeCpuMs },
            heapBytes = { usedBytes to maxBytes },
            availableCores = 4,
        )
        monitor.setTargetFps(30)

        // Phase 1: LIVE before replay (30 frames over 1000ms at 1920x1080, 6ms GL draw)
        repeat(31) {
            fakeClockMs += 33L
            fakeCpuMs += 10L
            monitor.recordGlFrame(
                mode = PipelineSourceMode.LIVE,
                inputWidth = 1920,
                inputHeight = 1080,
                outputWidth = 1920,
                outputHeight = 1080,
                frameDurationMs = 6.0f,
            )
        }

        // Phase 2: Switch to REPLAY (31 frames over 1023ms at 1920x1080, 8ms GL draw)
        usedBytes = 80L * 1024L * 1024L
        monitor.recordReplayCaptureDurationMs(5.0f)
        monitor.recordReplayDecodeDurationMs(3.5f)
        monitor.recordThumbnailCacheResult(hit = false)
        monitor.recordThumbnailCacheResult(hit = true)
        monitor.updateBufferSizeBytes(12L * 1024L * 1024L)
        repeat(32) {
            fakeClockMs += 33L
            fakeCpuMs += 12L
            monitor.recordGlFrame(
                mode = PipelineSourceMode.REPLAY,
                inputWidth = 1920,
                inputHeight = 1080,
                outputWidth = 1920,
                outputHeight = 1080,
                frameDurationMs = 8.0f,
            )
        }

        // Phase 3: Return to LIVE after replay (32 frames over >1000ms after switch)
        usedBytes = 72L * 1024L * 1024L
        repeat(32) {
            fakeClockMs += 33L
            fakeCpuMs += 10L
            monitor.recordGlFrame(
                mode = PipelineSourceMode.LIVE,
                inputWidth = 1920,
                inputHeight = 1080,
                outputWidth = 1920,
                outputHeight = 1080,
                frameDurationMs = 6.0f,
            )
        }

        val state = monitor.state.value
        assertEquals(PipelineSourceMode.LIVE, state.mode)
        assertEquals("1920×1080", state.resolutionLabel())
        assertEquals(12.0f, state.bufferRamMb, 0.2f)
        assertEquals(1L, state.thumbnailCacheHits)
        assertEquals(1L, state.thumbnailCacheMisses)
        assertEquals(5.0f, state.replayCaptureMs, 0.1f)
        assertEquals(3.5f, state.replayDecodeMs, 0.1f)
        assertTrue(state.isGlBudgetHealthy())
        assertTrue(state.cpuPercent > 0f)

        val before = state.liveBeforeReplay
        val during = state.duringReplay
        val after = state.liveAfterReplay
        assertNotNull(before)
        assertNotNull(during)
        assertNotNull(after)
        assertEquals("1920×1080", before!!.resolutionLabel())
        assertEquals("1920×1080", during!!.resolutionLabel())
        assertEquals("1920×1080", after!!.resolutionLabel())
        assertEquals(0L, after.slowFramesCount)
        assertTrue(after.outputFps >= 28f && after.outputFps <= 32f)
    }

    @Test
    fun adaptiveThrottle_protectsLiveHeadroomUnderGlPressureAndRecoversWithHysteresis() {
        var fakeClockMs = 0L
        val monitor = PipelinePerformanceMonitor(
            clockMs = { fakeClockMs },
            cpuTimeMs = { 0L },
            heapBytes = { (32L * 1024L * 1024L) to (512L * 1024L * 1024L) },
            availableCores = 4,
        )
        monitor.setTargetFps(30) // budget = 33.3ms, enter throttle > 24ms, exit < 16.6ms

        assertTrue(monitor.hasReplayCaptureHeadroom())

        // Sustained heavy GL load (30ms frames) must disable optional Replay capture
        repeat(20) {
            fakeClockMs += 33L
            monitor.recordGlFrame(PipelineSourceMode.LIVE, 1920, 1080, 1920, 1080, 30.0f)
        }
        assertFalse(monitor.hasReplayCaptureHeadroom())
        monitor.recordAdaptiveThrottleSkip()

        // Moderate load (20ms) sits inside hysteresis band -> stays throttled (no flapping)
        repeat(2) {
            fakeClockMs += 33L
            monitor.recordGlFrame(PipelineSourceMode.LIVE, 1920, 1080, 1920, 1080, 20.0f)
        }
        assertFalse(monitor.hasReplayCaptureHeadroom())

        // Sustained recovery (8ms frames) re-enables Replay capture automatically
        repeat(25) {
            fakeClockMs += 33L
            monitor.recordGlFrame(PipelineSourceMode.LIVE, 1920, 1080, 1920, 1080, 8.0f)
        }
        assertTrue(monitor.hasReplayCaptureHeadroom())

        // Push report window past 1s to verify telemetry captures skip counter & slow frames
        repeat(10) {
            fakeClockMs += 33L
            monitor.recordGlFrame(PipelineSourceMode.LIVE, 1920, 1080, 1920, 1080, 8.0f)
        }
        assertEquals(1L, monitor.state.value.adaptiveThrottleSkips)
        assertTrue(monitor.state.value.slowFramesCount == 0L)
    }

    @Test
    fun resetComparisonSnapshots_clearsAllHistoricalMetrics() {
        var fakeClockMs = 0L
        val monitor = PipelinePerformanceMonitor(
            clockMs = { fakeClockMs },
            cpuTimeMs = { 0L },
            heapBytes = { (32L * 1024L * 1024L) to (512L * 1024L * 1024L) },
            availableCores = 2,
        )
        monitor.setTargetFps(60)
        repeat(40) {
            fakeClockMs += 33L
            monitor.recordGlFrame(PipelineSourceMode.LIVE, 1920, 1080, 1920, 1080, 19.0f)
        }
        assertTrue(monitor.state.value.slowFramesCount > 0L)
        monitor.resetComparisonSnapshots()
        assertEquals(0L, monitor.state.value.slowFramesCount)
        assertEquals(null, monitor.state.value.liveBeforeReplay)
        assertTrue(monitor.hasReplayCaptureHeadroom())
    }
}
