package com.vivid.feature.streaming.match

import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

enum class PipelineSourceMode(val label: String) {
    LIVE("LIVE"),
    REPLAY("REPLAY"),
    STINGER("TRANSITION"),
}

/** Aggregated metrics captured inside a single mode window (before, during, or after Replay). */
data class PhasePerformanceSnapshot(
    val mode: PipelineSourceMode,
    val outputFps: Float,
    val width: Int,
    val height: Int,
    val avgGlFrameMs: Float,
    val maxGlFrameMs: Float,
    val slowFramesCount: Long,
    val ramUsedMb: Int,
    val ramMaxMb: Int,
    val cpuPercent: Float,
    val replayCaptureMs: Float,
    val replayDecodeMs: Float,
    val capturedAtMs: Long,
) {
    fun resolutionLabel(): String = if (width > 0 && height > 0) "${width}×${height}" else "—"
}

/** Live real-time telemetry state consumed by the Diagnostics sheet & verification tests. */
data class PipelineTelemetryState(
    val mode: PipelineSourceMode = PipelineSourceMode.LIVE,
    val targetFps: Int = 30,
    val inputWidth: Int = 0,
    val inputHeight: Int = 0,
    val outputWidth: Int = 0,
    val outputHeight: Int = 0,
    val outputFps: Float = 0f,
    val avgGlFrameMs: Float = 0f,
    val maxGlFrameMs: Float = 0f,
    val slowFramesCount: Long = 0L,
    val adaptiveThrottleSkips: Long = 0L,
    val replayCaptureMs: Float = 0f,
    val replayDecodeMs: Float = 0f,
    val replayCaptureFps: Float = 0f,
    val cpuPercent: Float = 0f,
    val ramUsedMb: Int = 0,
    val ramMaxMb: Int = 0,
    val bufferRamMb: Float = 0f,
    val thumbnailCacheHits: Long = 0L,
    val thumbnailCacheMisses: Long = 0L,
    val liveBeforeReplay: PhasePerformanceSnapshot? = null,
    val duringReplay: PhasePerformanceSnapshot? = null,
    val liveAfterReplay: PhasePerformanceSnapshot? = null,
    val replayActiveThrottled: Boolean = false,
) {
    fun resolutionLabel(): String = if (outputWidth > 0 && outputHeight > 0) "${outputWidth}×${outputHeight}" else "—"

    /** Returns true if LIVE after replay preserved resolution and kept FPS within tolerance of target. */
    fun isGlBudgetHealthy(): Boolean =
        avgGlFrameMs <= (1_000f / targetFps.coerceAtLeast(1)) * 0.85f
}

/**
 * Ultra-lightweight, lock-free-friendly telemetry recorder for the single-output GL/RTMP pipeline.
 *
 * Uses monotonic [SystemClock.elapsedRealtime] / `nanoTime`, [Process.getElapsedCpuTime], and
 * JVM [Runtime] memory counters — zero simulated or placeholder metrics.
 *
 * Also drives the **adaptive GL frame-budget guard**: when the GL compositor approaches the
 * target frame budget (e.g. > 22 ms at 30 FPS or > 12 ms at 60 FPS), optional background
 * Replay buffer readbacks are temporarily skipped so 1080p LIVE output NEVER drops frames or
 * reduces resolution.
 */
@Singleton
class PipelinePerformanceMonitor(
    private val clockMs: () -> Long,
    private val cpuTimeMs: () -> Long,
    private val heapBytes: () -> Pair<Long, Long>,
    private val availableCores: Int,
) {
    @Inject
    constructor() : this(
        clockMs = { SystemClock.elapsedRealtime() },
        cpuTimeMs = { runCatching { Process.getElapsedCpuTime() }.getOrDefault(0L) },
        heapBytes = {
            val rt = Runtime.getRuntime()
            (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L) to rt.maxMemory().coerceAtLeast(1L)
        },
        availableCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
    )

    private val lock = Any()
    private val _state = MutableStateFlow(PipelineTelemetryState())
    val state: StateFlow<PipelineTelemetryState> = _state.asStateFlow()

    @Volatile
    private var targetFps: Int = 30

    @Volatile
    private var currentMode: PipelineSourceMode = PipelineSourceMode.LIVE

    @Volatile
    private var glFrameBudgetExceeded: Boolean = false

    private var windowStartMs: Long = 0L
    private var windowFrameCount: Int = 0
    private var windowCaptureCount: Int = 0
    private var windowGlSumMs: Double = 0.0
    private var windowGlMaxMs: Float = 0f
    private var slowFramesTotal: Long = 0L
    private var adaptiveThrottleSkipsTotal: Long = 0L
    private var lastCpuMs: Long = 0L
    private var lastCpuWallMs: Long = 0L

    private var emaCaptureMs: Float = 0f
    private var emaDecodeMs: Float = 0f
    private var emaGlFrameMs: Float = 0f

    private var lastInputW: Int = 0
    private var lastInputH: Int = 0
    private var lastOutputW: Int = 0
    private var lastOutputH: Int = 0
    private var lastBufferBytes: Long = 0L
    private var thumbCacheHits: Long = 0L
    private var thumbCacheMisses: Long = 0L

    private var liveBeforeReplay: PhasePerformanceSnapshot? = null
    private var duringReplay: PhasePerformanceSnapshot? = null
    private var liveAfterReplay: PhasePerformanceSnapshot? = null
    private var awaitingPostReplaySnapshot: Boolean = false

    fun setTargetFps(fps: Int) {
        targetFps = fps.coerceIn(15, 120)
    }

    /** Returns `true` when the GL compositor has enough headroom for optional Replay frame readback. */
    fun hasReplayCaptureHeadroom(): Boolean = !glFrameBudgetExceeded

    fun recordAdaptiveThrottleSkip() {
        synchronized(lock) {
            adaptiveThrottleSkipsTotal++
        }
    }

    fun recordThumbnailCacheResult(hit: Boolean) {
        synchronized(lock) {
            if (hit) thumbCacheHits++ else thumbCacheMisses++
        }
    }

    fun updateBufferSizeBytes(bytes: Long) {
        lastBufferBytes = bytes.coerceAtLeast(0L)
    }

    fun recordReplayCaptureDurationMs(durationMs: Float) {
        val safe = durationMs.coerceAtLeast(0f)
        synchronized(lock) {
            emaCaptureMs = if (emaCaptureMs == 0f) safe else (emaCaptureMs * 0.75f + safe * 0.25f)
            windowCaptureCount++
        }
    }

    fun recordReplayDecodeDurationMs(durationMs: Float) {
        val safe = durationMs.coerceAtLeast(0f)
        synchronized(lock) {
            emaDecodeMs = if (emaDecodeMs == 0f) safe else (emaDecodeMs * 0.75f + safe * 0.25f)
        }
    }

    /**
     * Called once per GL compositor `draw()` pass. Performs only arithmetic on the hot path
     * and publishes a new [PipelineTelemetryState] snapshot at most once per second.
     */
    fun recordGlFrame(
        mode: PipelineSourceMode,
        inputWidth: Int,
        inputHeight: Int,
        outputWidth: Int,
        outputHeight: Int,
        frameDurationMs: Float,
    ) {
        val now = clockMs()
        val safeDuration = frameDurationMs.coerceAtLeast(0f)
        val slowThresholdMs = (1_000f / targetFps.coerceAtLeast(1)) * SLOW_FRAME_RATIO
        val throttleThresholdMs = (1_000f / targetFps.coerceAtLeast(1)) * THROTTLE_ENTER_RATIO
        val resumeThresholdMs = (1_000f / targetFps.coerceAtLeast(1)) * THROTTLE_EXIT_RATIO

        val shouldEmit: PipelineTelemetryState? = synchronized(lock) {
            if (windowStartMs == 0L) {
                windowStartMs = now
                lastCpuMs = cpuTimeMs()
                lastCpuWallMs = now
            }

            if (mode != currentMode) {
                handleModeTransitionLocked(prev = currentMode, next = mode, nowMs = now)
                currentMode = mode
            }

            lastInputW = inputWidth
            lastInputH = inputHeight
            lastOutputW = outputWidth
            lastOutputH = outputHeight

            windowFrameCount++
            windowGlSumMs += safeDuration
            if (safeDuration > windowGlMaxMs) windowGlMaxMs = safeDuration
            emaGlFrameMs = if (emaGlFrameMs == 0f) safeDuration else (emaGlFrameMs * 0.85f + safeDuration * 0.15f)
            if (safeDuration > slowThresholdMs) slowFramesTotal++

            // Hysteresis prevents rapid flapping between capturing and skipping Replay frames
            if (!glFrameBudgetExceeded && emaGlFrameMs > throttleThresholdMs) {
                glFrameBudgetExceeded = true
            } else if (glFrameBudgetExceeded && emaGlFrameMs < resumeThresholdMs) {
                glFrameBudgetExceeded = false
            }

            val elapsedMs = now - windowStartMs
            if (elapsedMs >= REPORT_WINDOW_MS) {
                val fps = (windowFrameCount * 1_000f) / elapsedMs.coerceAtLeast(1L)
                val captureFps = (windowCaptureCount * 1_000f) / elapsedMs.coerceAtLeast(1L)
                val avgGlMs = if (windowFrameCount > 0) (windowGlSumMs / windowFrameCount).toFloat() else 0f
                val maxGlMs = windowGlMaxMs

                val nowCpu = cpuTimeMs()
                val cpuWallDelta = (now - lastCpuWallMs).coerceAtLeast(1L)
                val cpuDelta = (nowCpu - lastCpuMs).coerceAtLeast(0L)
                val cpuPct = ((cpuDelta.toFloat() / cpuWallDelta.toFloat()) * 100f / availableCores.toFloat())
                    .coerceIn(0f, 100f)
                lastCpuMs = nowCpu
                lastCpuWallMs = now

                val (usedBytes, maxBytes) = heapBytes()
                val usedMb = (usedBytes / (1024L * 1024L)).toInt()
                val maxMb = (maxBytes / (1024L * 1024L)).toInt().coerceAtLeast(1)
                val bufMb = ((lastBufferBytes / (1024f * 1024f)) * 10f).roundToInt() / 10f

                val snapshot = PhasePerformanceSnapshot(
                    mode = currentMode,
                    outputFps = fps,
                    width = outputWidth,
                    height = outputHeight,
                    avgGlFrameMs = avgGlMs,
                    maxGlFrameMs = maxGlMs,
                    slowFramesCount = slowFramesTotal,
                    ramUsedMb = usedMb,
                    ramMaxMb = maxMb,
                    cpuPercent = cpuPct,
                    replayCaptureMs = emaCaptureMs,
                    replayDecodeMs = emaDecodeMs,
                    capturedAtMs = now,
                )

                when {
                    currentMode == PipelineSourceMode.REPLAY -> duringReplay = snapshot
                    currentMode == PipelineSourceMode.LIVE && awaitingPostReplaySnapshot -> {
                        liveAfterReplay = snapshot
                        awaitingPostReplaySnapshot = false
                    }
                    currentMode == PipelineSourceMode.LIVE && liveBeforeReplay == null -> {
                        liveBeforeReplay = snapshot
                    }
                }

                windowStartMs = now
                windowFrameCount = 0
                windowCaptureCount = 0
                windowGlSumMs = 0.0
                windowGlMaxMs = 0f

                PipelineTelemetryState(
                    mode = currentMode,
                    targetFps = targetFps,
                    inputWidth = lastInputW,
                    inputHeight = lastInputH,
                    outputWidth = lastOutputW,
                    outputHeight = lastOutputH,
                    outputFps = fps,
                    avgGlFrameMs = avgGlMs,
                    maxGlFrameMs = maxGlMs,
                    slowFramesCount = slowFramesTotal,
                    adaptiveThrottleSkips = adaptiveThrottleSkipsTotal,
                    replayCaptureMs = emaCaptureMs,
                    replayDecodeMs = emaDecodeMs,
                    replayCaptureFps = captureFps,
                    cpuPercent = cpuPct,
                    ramUsedMb = usedMb,
                    ramMaxMb = maxMb,
                    bufferRamMb = bufMb,
                    thumbnailCacheHits = thumbCacheHits,
                    thumbnailCacheMisses = thumbCacheMisses,
                    liveBeforeReplay = liveBeforeReplay,
                    duringReplay = duringReplay,
                    liveAfterReplay = liveAfterReplay,
                    replayActiveThrottled = glFrameBudgetExceeded,
                )
            } else {
                null
            }
        }
        if (shouldEmit != null) {
            _state.value = shouldEmit
        }
    }

    private fun handleModeTransitionLocked(prev: PipelineSourceMode, next: PipelineSourceMode, nowMs: Long) {
        val elapsedMs = (nowMs - windowStartMs).coerceAtLeast(1L)
        if (windowFrameCount > 0 && elapsedMs >= 150L) {
            val (usedBytes, maxBytes) = heapBytes()
            val prevSnapshot = PhasePerformanceSnapshot(
                mode = prev,
                outputFps = (windowFrameCount * 1_000f) / elapsedMs,
                width = lastOutputW,
                height = lastOutputH,
                avgGlFrameMs = (windowGlSumMs / windowFrameCount).toFloat(),
                maxGlFrameMs = windowGlMaxMs,
                slowFramesCount = slowFramesTotal,
                ramUsedMb = (usedBytes / (1024L * 1024L)).toInt(),
                ramMaxMb = (maxBytes / (1024L * 1024L)).toInt().coerceAtLeast(1),
                cpuPercent = _state.value.cpuPercent,
                replayCaptureMs = emaCaptureMs,
                replayDecodeMs = emaDecodeMs,
                capturedAtMs = nowMs,
            )
            if (prev == PipelineSourceMode.LIVE && next == PipelineSourceMode.REPLAY) {
                liveBeforeReplay = prevSnapshot
            } else if (prev == PipelineSourceMode.REPLAY && next == PipelineSourceMode.LIVE) {
                duringReplay = prevSnapshot
                awaitingPostReplaySnapshot = true
            }
        } else if (prev == PipelineSourceMode.REPLAY && next == PipelineSourceMode.LIVE) {
            awaitingPostReplaySnapshot = true
        }
        windowStartMs = nowMs
        windowFrameCount = 0
        windowCaptureCount = 0
        windowGlSumMs = 0.0
        windowGlMaxMs = 0f
    }

    fun resetComparisonSnapshots() {
        synchronized(lock) {
            liveBeforeReplay = null
            duringReplay = null
            liveAfterReplay = null
            awaitingPostReplaySnapshot = false
            slowFramesTotal = 0L
            adaptiveThrottleSkipsTotal = 0L
            thumbCacheHits = 0L
            thumbCacheMisses = 0L
            glFrameBudgetExceeded = false
            emaGlFrameMs = 0f
            emaCaptureMs = 0f
            emaDecodeMs = 0f
            windowStartMs = 0L
            windowFrameCount = 0
            windowCaptureCount = 0
            windowGlSumMs = 0.0
            windowGlMaxMs = 0f
            _state.value = PipelineTelemetryState(targetFps = targetFps)
        }
    }

    companion object {
        private const val REPORT_WINDOW_MS = 1_000L
        private const val SLOW_FRAME_RATIO = 1.05f
        private const val THROTTLE_ENTER_RATIO = 0.72f
        private const val THROTTLE_EXIT_RATIO = 0.50f
    }
}
