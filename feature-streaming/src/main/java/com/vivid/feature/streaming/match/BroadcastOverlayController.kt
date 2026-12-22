package com.vivid.feature.streaming.match

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import com.pedro.encoder.input.gl.render.filters.BaseFilterRender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single coordinator pushing rendered scoreboard bars, animated match event
 * banners, rolling replay frames, full-screen stinger transition videos, and
 * demand-gated cameraman dual-monitor preview frames into RootEncoder's GL filter chain.
 */
@Singleton
class BroadcastOverlayController @Inject constructor(
    val replayBuffer: RollingReplayBuffer,
    val performanceMonitor: PipelinePerformanceMonitor,
) {
    val pipelineTelemetry: StateFlow<PipelineTelemetryState> = performanceMonitor.state
    private val renderer = BroadcastOverlayRenderer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val stingerPlayer = StingerTransitionPlayer()

    init {
        replayBuffer.onThumbnailCacheResult = { hit ->
            performanceMonitor.recordThumbnailCacheResult(hit)
        }
    }

    private val latestOverlayBitmap = AtomicReference<Bitmap?>(null)
    private var latestState: MatchState = MatchState()

    private val _overlayActive = MutableStateFlow(false)
    val overlayActive: StateFlow<Boolean> = _overlayActive.asStateFlow()

    private val _stingerPhase = MutableStateFlow(StingerPhase.NONE)
    val stingerPhase: StateFlow<StingerPhase> = _stingerPhase.asStateFlow()

    private val _stingerProgress = MutableStateFlow(0f)
    val stingerProgress: StateFlow<Float> = _stingerProgress.asStateFlow()

    /** Lightweight 320x180 continuous raw stadium camera feed for cameraman PiP monitor. */
    private val _liveMonitorFrame = MutableStateFlow<Bitmap?>(null)
    val liveMonitorFrame: StateFlow<Bitmap?> = _liveMonitorFrame.asStateFlow()

    /** Lightweight 320x180 program (replay/stinger) feed for cameraman PiP monitor when swapped. */
    private val _programMonitorFrame = MutableStateFlow<Bitmap?>(null)
    val programMonitorFrame: StateFlow<Bitmap?> = _programMonitorFrame.asStateFlow()

    private val _monitorSwapped = MutableStateFlow(false)
    val monitorSwapped: StateFlow<Boolean> = _monitorSwapped.asStateFlow()

    /** Low-resolution timeline filmstrip extracted once per replay snapshot (never decoded while scrubbing). */
    private val _timelineThumbnails = MutableStateFlow<List<RollingReplayBuffer.TimelineThumbnail>>(emptyList())
    val timelineThumbnails: StateFlow<List<RollingReplayBuffer.TimelineThumbnail>> = _timelineThumbnails.asStateFlow()

    private var stingerWatchJob: Job? = null

    @Volatile
    private var bufferCaptureEnabled: Boolean = false

    @Volatile
    private var ecoModeEnabled: Boolean = true

    @Volatile
    private var activeWidgetSink: ((String, Bitmap) -> Boolean)? = null

    @Volatile
    private var liveMonitorDemand: Boolean = false

    @Volatile
    private var programMonitorDemand: Boolean = false

    // Off-GL-thread 2-slot RGB_565 inBitmap replay decode pool (zero per-frame heap allocation)
    @Volatile
    private var cachedReplayFrame: Pair<Long, Bitmap>? = null
    private val replayDecodePool: Array<Bitmap?> = arrayOfNulls(2)
    private var replayDecodeSlot = 0
    private val replayDecodeBusy = AtomicBoolean(false)
    private var lastRequestedReplayFrameId = -1L

    private val pendingRenderRequest = AtomicReference<Pair<MatchState, Long>?>(null)
    private val renderWorkerRunning = AtomicBoolean(false)
    private val replayEncodeBusy = AtomicBoolean(false)
    private var lastScoreboardKey: String? = null
    private var thumbnailsJob: Job? = null

    /** Declares whether visible UI monitors actually need `320x180` GL readback thumbnails. */
    fun setMonitorCaptureDemand(livePipVisible: Boolean, programPipVisible: Boolean) {
        liveMonitorDemand = livePipVisible
        programMonitorDemand = programPipVisible
    }

    /** Optional hook to also publish scoreboard updates into the existing SceneBitmapRegistry. */
    fun bindSceneWidgetSink(sink: ((String, Bitmap) -> Boolean)?) {
        activeWidgetSink = sink
    }

    fun setBufferCaptureEnabled(enabled: Boolean) {
        bufferCaptureEnabled = enabled
    }

    fun isBufferCaptureEnabled(): Boolean = bufferCaptureEnabled

    fun setEcoMode(enabled: Boolean) {
        ecoModeEnabled = enabled
        replayBuffer.targetCaptureFps = if (enabled) {
            RollingReplayBuffer.ECO_CAPTURE_FPS
        } else {
            RollingReplayBuffer.TARGET_CAPTURE_FPS
        }
        replayBuffer.jpegQuality = if (enabled) {
            RollingReplayBuffer.ECO_JPEG_QUALITY
        } else {
            RollingReplayBuffer.STANDARD_JPEG_QUALITY
        }
    }

    /** Dedicated replay buffer resolution (never degrades the 1080p live camera / YouTube output). */
    fun currentReplayCaptureSize(): Pair<Int, Int> = if (ecoModeEnabled) 480 to 270 else 640 to 360

    /** Extracts low-res thumbnails for the active replay snapshot off the UI/GL threads. */
    fun refreshTimelineThumbnails(count: Int = 8) {
        thumbnailsJob?.cancel()
        thumbnailsJob = scope.launch {
            val thumbs = replayBuffer.extractTimelineThumbnails(count)
            _timelineThumbnails.value = thumbs
        }
    }

    fun clearTimelineThumbnails() {
        thumbnailsJob?.cancel()
        thumbnailsJob = null
        _timelineThumbnails.value = emptyList()
    }

    fun invalidateReplayFrameCache() {
        lastRequestedReplayFrameId = -1L
        cachedReplayFrame = null
    }

    private fun fetchCachedReplayFrame(): Pair<Long, Bitmap>? {
        if (!replayBuffer.isPlaying) {
            if (cachedReplayFrame != null) {
                cachedReplayFrame = null
                lastRequestedReplayFrameId = -1L
            }
            return null
        }
        val sample = replayBuffer.samplePlaybackData(System.currentTimeMillis()) ?: run {
            cachedReplayFrame = null
            lastRequestedReplayFrameId = -1L
            return null
        }
        val frame = sample.first
        val cached = cachedReplayFrame
        if (cached != null && cached.first == frame.id && !cached.second.isRecycled) {
            return cached
        }
        if (frame.id != lastRequestedReplayFrameId && replayDecodeBusy.compareAndSet(false, true)) {
            lastRequestedReplayFrameId = frame.id
            scope.launch {
                val startNs = SystemClock.elapsedRealtimeNanos()
                try {
                    val slot = replayDecodeSlot and 1
                    replayDecodeSlot++
                    val reusable = replayDecodePool[slot]?.takeIf {
                        !it.isRecycled &&
                            it.isMutable &&
                            it.config == Bitmap.Config.RGB_565 &&
                            it.width == frame.width &&
                            it.height == frame.height
                    }
                    val opts = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.RGB_565
                        inMutable = true
                        if (reusable != null) {
                            inBitmap = reusable
                        }
                    }
                    val bmp = runCatching {
                        BitmapFactory.decodeByteArray(frame.jpegBytes, 0, frame.jpegBytes.size, opts)
                    }.getOrElse {
                        // Safe fallback if the JPEG dimensions changed mid-stream
                        BitmapFactory.decodeByteArray(
                            frame.jpegBytes,
                            0,
                            frame.jpegBytes.size,
                            BitmapFactory.Options().apply {
                                inPreferredConfig = Bitmap.Config.RGB_565
                                inMutable = true
                            },
                        )
                    }
                    if (bmp != null) {
                        replayDecodePool[slot] = bmp
                        cachedReplayFrame = frame.id to bmp
                    }
                } finally {
                    val decodeMs = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000f
                    performanceMonitor.recordReplayDecodeDurationMs(decodeMs)
                    replayDecodeBusy.set(false)
                }
            }
        }
        return cached?.takeIf { !it.second.isRecycled }
    }

    fun toggleMonitorSwap() {
        _monitorSwapped.value = !_monitorSwapped.value
    }

    fun setMonitorSwapped(swapped: Boolean) {
        _monitorSwapped.value = swapped
    }

    fun onTeamsChanged() {
        lastScoreboardKey = null
        renderer.clearLogoCache()
    }

    /** Renders the current match state off the UI thread (coalesced) and updates the live broadcast overlay. */
    fun publishState(state: MatchState, nowMs: Long = System.currentTimeMillis()) {
        latestState = state
        val shouldShow = state.scoreboardConfig.visible ||
            state.replay.isPlayingReplay ||
            _stingerPhase.value != StingerPhase.NONE ||
            (state.activeGraphic != null && !state.activeGraphic.isExpired(nowMs))
        _overlayActive.value = shouldShow

        if (!shouldShow) {
            pendingRenderRequest.set(null)
            latestOverlayBitmap.getAndSet(null)?.let { prev ->
                if (!prev.isRecycled) prev.recycle()
            }
            return
        }

        pendingRenderRequest.set(state to nowMs)
        if (!renderWorkerRunning.compareAndSet(false, true)) return

        scope.launch {
            try {
                while (true) {
                    val req = pendingRenderRequest.getAndSet(null) ?: break
                    val (reqState, reqNow) = req
                    val bmp = renderer.renderCompositeOverlay(1280, 720, reqState, reqNow)
                    val prev = latestOverlayBitmap.getAndSet(bmp)
                    if (prev != null && prev !== bmp && !prev.isRecycled) {
                        prev.recycle()
                    }
                    activeWidgetSink?.let { sink ->
                        val sbKey = buildScoreboardKey(reqState)
                        if (sbKey != lastScoreboardKey) {
                            lastScoreboardKey = sbKey
                            renderer.renderScoreboard(reqState)?.let { scoreboardBmp ->
                                try {
                                    sink(SCOREBOARD_WIDGET_SOURCE_ID, scoreboardBmp)
                                } finally {
                                    scoreboardBmp.recycle()
                                }
                            }
                        }
                    }
                }
            } finally {
                renderWorkerRunning.set(false)
                // Catch a race if a new request arrived right before clearing the flag.
                if (pendingRenderRequest.get() != null) {
                    val latest = latestState
                    publishState(latest)
                }
            }
        }
    }

    private fun buildScoreboardKey(s: MatchState): String = buildString(96) {
        append(s.homeTeam.abbreviation).append('|')
        append(s.homeTeam.primaryColorHex).append('|')
        append(s.homeTeam.logoPath.orEmpty()).append('|')
        append(s.awayTeam.abbreviation).append('|')
        append(s.awayTeam.primaryColorHex).append('|')
        append(s.awayTeam.logoPath.orEmpty()).append('|')
        append(s.homeScore).append('-').append(s.awayScore).append('|')
        append(s.clock.elapsedSeconds).append('|')
        append(s.clock.addedTimeMinutes).append('|')
        append(s.clock.period.name).append('|')
        append(s.scoreboardConfig.hashCode())
    }

    /**
     * Plays a full-screen stinger transition onto the broadcast GL pipeline AND runs a
     * deterministic cut-point watcher so [onCutPoint] always fires once at [cutPointFraction]
     * and [onFinished] always cleans up even if hardware playback finishes early or fails.
     */
    fun playStingerTransition(
        context: Context,
        phase: StingerPhase,
        source: StingerSource,
        audioEnabled: Boolean,
        cutPointFraction: Float,
        onCutPoint: () -> Unit,
        onProgress: (Float) -> Unit = {},
        onFinished: () -> Unit,
    ) {
        cancelStinger()
        val cutFraction = cutPointFraction.coerceIn(0.30f, 0.85f)
        val cutFired = AtomicBoolean(false)
        val finishFired = AtomicBoolean(false)

        fun fireCutPointOnce() {
            if (cutFired.compareAndSet(false, true)) {
                onCutPoint()
            }
        }

        fun finishOnce() {
            if (finishFired.compareAndSet(false, true)) {
                fireCutPointOnce()
                _stingerPhase.value = StingerPhase.NONE
                _stingerProgress.value = 0f
                onProgress(0f)
                onFinished()
            }
        }

        _stingerPhase.value = phase
        _stingerProgress.value = 0f
        _overlayActive.value = true

        val durationMs = java.util.concurrent.atomic.AtomicLong(source.durationHintMs.coerceAtLeast(800L))
        val startedAtMs = System.currentTimeMillis()
        val playerStarted = stingerPlayer.play(
            context = context,
            source = source,
            audioEnabled = audioEnabled,
            onPreparedDuration = { realDur ->
                if (realDur > 100L) durationMs.set(realDur)
            },
            onCompleted = {
                stingerWatchJob?.cancel()
                finishOnce()
            },
            onError = {
                stingerWatchJob?.cancel()
                finishOnce()
            },
        )

        stingerWatchJob = scope.launch {
            if (finishFired.get()) return@launch
            if (!playerStarted) {
                // No live GL surface attached (e.g., previewing from offscreen tab or unit test):
                // briefly step through progress so UI state stays coherent, then execute cut cleanly.
                delay(120L)
                fireCutPointOnce()
                delay(120L)
                finishOnce()
                return@launch
            }
            while (isActive && !finishFired.get()) {
                val playerProgress = stingerPlayer.currentProgressOrNull()
                val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
                val targetDur = durationMs.get().coerceAtLeast(800L)
                val wallProgress = (elapsed.toFloat() / targetDur.toFloat()).coerceIn(0f, 1f)
                val progress = playerProgress ?: wallProgress
                _stingerProgress.value = progress
                onProgress(progress)
                if (progress >= cutFraction) {
                    fireCutPointOnce()
                }
                if (elapsed >= targetDur + 750L) {
                    stingerPlayer.stop()
                    finishOnce()
                    break
                }
                delay(40L)
            }
        }
    }

    fun cancelStinger() {
        stingerWatchJob?.cancel()
        stingerWatchJob = null
        stingerPlayer.stop()
        _stingerPhase.value = StingerPhase.NONE
        _stingerProgress.value = 0f
    }

    /** Creates a fresh [BaseFilterRender] for RootEncoder's filter chain. */
    fun createFilterRender(): BaseFilterRender? = runCatching {
        BroadcastOverlayFilterRender(
            overlaySource = { latestOverlayBitmap.get()?.takeIf { !it.isRecycled } },
            replayFrameSource = { null },
            replayTextureSource = ::fetchCachedReplayFrame,
            shouldCaptureReplayFrame = {
                val allowed = bufferCaptureEnabled &&
                    !replayEncodeBusy.get() &&
                    replayBuffer.shouldCaptureFrame(System.currentTimeMillis())
                if (allowed && !performanceMonitor.hasReplayCaptureHeadroom()) {
                    performanceMonitor.recordAdaptiveThrottleSkip()
                    false
                } else {
                    allowed
                }
            },
            onReplayFrameCaptured = { frame ->
                // GL filter owns & reuses the 2-slot ping-pong capture pool: NEVER recycle `frame` here!
                if (replayEncodeBusy.compareAndSet(false, true)) {
                    scope.launch {
                        val startNs = SystemClock.elapsedRealtimeNanos()
                        try {
                            replayBuffer.pushBitmap(frame, System.currentTimeMillis())
                            performanceMonitor.updateBufferSizeBytes(replayBuffer.bufferSizeBytes())
                        } finally {
                            val capMs = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000f
                            performanceMonitor.recordReplayCaptureDurationMs(capMs)
                            replayEncodeBusy.set(false)
                        }
                    }
                }
            },
            isStingerActive = { _stingerPhase.value != StingerPhase.NONE },
            stingerVideoSize = { stingerPlayer.videoWidth to stingerPlayer.videoHeight },
            onStingerSurfaceReady = { surface -> stingerPlayer.attachSurface(surface) },
            onStingerSurfaceReleased = { surface -> stingerPlayer.detachSurface(surface) },
            shouldCaptureLiveMonitor = {
                liveMonitorDemand && (
                    replayBuffer.isPlaying ||
                        _stingerPhase.value != StingerPhase.NONE ||
                        _monitorSwapped.value
                    )
            },
            onLiveMonitorCaptured = { bmp ->
                _liveMonitorFrame.value = bmp
            },
            shouldCaptureProgramMonitor = {
                programMonitorDemand && (
                    _monitorSwapped.value ||
                        replayBuffer.isPlaying ||
                        _stingerPhase.value != StingerPhase.NONE
                    )
            },
            onProgramMonitorCaptured = { bmp ->
                _programMonitorFrame.value = bmp
            },
            replayCaptureSize = ::currentReplayCaptureSize,
            onGlFrameMeasured = { mode, w, h, elapsedMs ->
                performanceMonitor.recordGlFrame(
                    mode = mode,
                    inputWidth = w,
                    inputHeight = h,
                    outputWidth = w,
                    outputHeight = h,
                    frameDurationMs = elapsedMs,
                )
            },
        )
    }.getOrNull()

    fun clear() {
        cancelStinger()
        clearTimelineThumbnails()
        invalidateReplayFrameCache()
        for (i in replayDecodePool.indices) {
            replayDecodePool[i] = null
        }
        latestOverlayBitmap.getAndSet(null)?.recycle()
        _liveMonitorFrame.value = null
        _programMonitorFrame.value = null
        _monitorSwapped.value = false
        liveMonitorDemand = false
        programMonitorDemand = false
        renderer.clearLogoCache()
        _overlayActive.value = false
    }

    companion object {
        const val SCOREBOARD_WIDGET_SOURCE_ID = "seddouk_scoreboard"
    }
}
