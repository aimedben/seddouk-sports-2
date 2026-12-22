package com.vivid.feature.streaming.match

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.SystemClock
import android.view.Surface
import com.pedro.encoder.input.gl.render.filters.BaseFilterRender
import com.pedro.encoder.utils.gl.GlUtil
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * High-performance single-output GLES2 filter installed inside RootEncoder's filter chain:
 *
 * 1. Composites the **scoreboard** and **event graphics** directly into the outgoing RTMP
 *    stream and live preview using `glTexSubImage2D` (zero texture reallocation stalls).
 * 2. Switches the single Program Output seamlessly between **LIVE** (`previousTexId`),
 *    **REPLAY** (`replayTexId` from off-GL `inBitmap` pool), and **STINGER** (`stingerTexId`)
 *    without disconnecting YouTube RTMP or restarting the hardware encoder.
 * 3. Continuously captures raw live camera frames (`previousTexId`) into a dedicated downscaled
 *    FBO using a **zero-allocation 2-slot ping-pong Bitmap pool** and GPU-side Y-flip, even
 *    while Replay or Stinger plays.
 * 4. Eliminates the legacy full-1080p `glReadPixels` (~8.3 MB stall) completely — all optional
 *    monitor thumbnails downscale on GPU into a `320×180` FBO first and run only when demanded.
 * 5. Reports real monotonic `draw()` frame timings and output dimensions to
 *    [onGlFrameMeasured] for live vs replay verification and adaptive throttling.
 */
class BroadcastOverlayFilterRender(
    private val overlaySource: () -> Bitmap?,
    private val replayFrameSource: () -> Bitmap?,
    private val shouldCaptureReplayFrame: () -> Boolean,
    private val onReplayFrameCaptured: (Bitmap) -> Unit,
    private val isStingerActive: () -> Boolean = { false },
    private val stingerVideoSize: () -> Pair<Int, Int> = { 1920 to 1080 },
    private val onStingerSurfaceReady: (Surface?) -> Unit = {},
    private val onStingerSurfaceReleased: (Surface) -> Unit = { onStingerSurfaceReady(null) },
    private val shouldCaptureLiveMonitor: () -> Boolean = { false },
    private val onLiveMonitorCaptured: (Bitmap) -> Unit = {},
    private val onProgramMonitorCaptured: (Bitmap) -> Unit = {},
    private val shouldCaptureProgramMonitor: () -> Boolean = { false },
    private val replayCaptureSize: () -> Pair<Int, Int> = { 480 to 270 },
    private val replayTextureSource: () -> Pair<Long, Bitmap>? = { null },
    private val onGlFrameMeasured: (PipelineSourceMode, Int, Int, Float) -> Unit = { _, _, _, _ -> },
) : BaseFilterRender() {
    @Volatile
    var isReleased: Boolean = false
        private set

    // Main compositor shader (camera / replay + overlay bitmap)
    private var program = 0
    private var aPosition = -1
    private var aTexCoord = -1
    private var uMvp = -1
    private var uSt = -1
    private var uCamera = -1
    private var uOverlay = -1
    private var uReplay = -1
    private var uHasOverlay = -1
    private var uHasReplay = -1

    // Separate OES shader for hardware-decoded full-screen stinger video
    private var stingerProgram = 0
    private var saPosition = -1
    private var saTexCoord = -1
    private var suMvp = -1
    private var suSt = -1
    private var suTex = -1
    private var stingerTexId = 0
    private var stingerSurfaceTexture: SurfaceTexture? = null
    private var stingerSurface: Surface? = null
    private val stingerFrameAvailable = AtomicBoolean(false)
    private var hasStingerFrame = false
    private val stingerStMatrix = FloatArray(16)
    private val stingerMvpMatrix = FloatArray(16)

    // Simple GPU downscale + Y-flip shader for lightweight 320x180 monitor & replay FBOs
    private var monitorProgram = 0
    private var maPosition = -1
    private var maTexCoord = -1
    private var muTex = -1
    private var muFlipY = -1
    private var liveMonitorFbo = 0
    private var liveMonitorTexId = 0
    private var liveMonitorBuf: ByteBuffer? = null
    private var lastLiveMonitorCaptureMs = 0L
    private var lastProgramMonitorCaptureMs = 0L
    private val monitorFboWidth = 320
    private val monitorFboHeight = 180

    // 3-slot ring pool for monitor thumbnails (zero per-frame allocations & safe for Compose)
    private val monitorBitmapRing: Array<Bitmap?> = arrayOfNulls(3)
    private var monitorRingIdx = 0

    // Dedicated downscaled FBO + 2-slot ping-pong Bitmap pool for low-overhead Replay capture
    private var replayFbo = 0
    private var replayFboTexId = 0
    private var replayFboW = 0
    private var replayFboH = 0
    private var replayReadbackBuf: ByteBuffer? = null
    private val replayCapturePool: Array<Bitmap?> = arrayOfNulls(2)
    private var replayPoolIdx = 0

    // GPU textures with tracked dimensions for zero-reallocation texSubImage2D uploads
    private var overlayTexId = 0
    private var overlayTexW = 0
    private var overlayTexH = 0
    private var replayTexId = 0
    private var replayTexW = 0
    private var replayTexH = 0
    private var hasOverlayTex = false
    private var hasReplayTex = false
    private var lastUploadedReplayFrameId = -1L

    private val pendingOverlay = AtomicReference<Bitmap?>(null)
    private var lastUploadedOverlay: Bitmap? = null
    private val scratchPrevFbo = IntArray(1)
    private val scratchPrevViewport = IntArray(4)

    init {
        val vertices = floatArrayOf(
            -1f, -1f, 0f, 0f, 0f,
            1f, -1f, 0f, 1f, 0f,
            -1f, 1f, 0f, 0f, 1f,
            1f, 1f, 0f, 1f, 1f,
        )
        squareVertex = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(vertices)
                position(0)
            }
        Matrix.setIdentityM(MVPMatrix, 0)
        Matrix.setIdentityM(STMatrix, 0)
        Matrix.setIdentityM(stingerStMatrix, 0)
        Matrix.setIdentityM(stingerMvpMatrix, 0)
    }

    /** Optional push API for direct bitmap injection from [BroadcastOverlayController]. */
    fun submitOverlayBitmap(bitmap: Bitmap?) {
        pendingOverlay.getAndSet(bitmap)?.recycle()
    }

    @Synchronized
    override fun initGlFilter(context: Context) {
        isReleased = false
        program = GlUtil.createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        check(program != 0) { "Failed to compile BroadcastOverlayFilterRender shader" }
        aPosition = GLES20.glGetAttribLocation(program, "aPosition")
        aTexCoord = GLES20.glGetAttribLocation(program, "aTextureCoord")
        uMvp = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        uSt = GLES20.glGetUniformLocation(program, "uSTMatrix")
        uCamera = GLES20.glGetUniformLocation(program, "uCamera")
        uOverlay = GLES20.glGetUniformLocation(program, "uOverlay")
        uReplay = GLES20.glGetUniformLocation(program, "uReplay")
        uHasOverlay = GLES20.glGetUniformLocation(program, "uHasOverlay")
        uHasReplay = GLES20.glGetUniformLocation(program, "uHasReplay")

        val ids = IntArray(2)
        GLES20.glGenTextures(2, ids, 0)
        overlayTexId = ids[0]
        replayTexId = ids[1]
        overlayTexW = 0
        overlayTexH = 0
        replayTexW = 0
        replayTexH = 0
        configure2DTexture(overlayTexId)
        configure2DTexture(replayTexId)

        initStingerGl()
        initMonitorFbo()
    }

    private fun initStingerGl() {
        runCatching {
            val sp = GlUtil.createProgram(STINGER_VERTEX_SHADER, STINGER_FRAGMENT_SHADER)
            if (sp == 0) return
            stingerProgram = sp
            saPosition = GLES20.glGetAttribLocation(sp, "aPosition")
            saTexCoord = GLES20.glGetAttribLocation(sp, "aTextureCoord")
            suMvp = GLES20.glGetUniformLocation(sp, "uMVPMatrix")
            suSt = GLES20.glGetUniformLocation(sp, "uSTMatrix")
            suTex = GLES20.glGetUniformLocation(sp, "uStinger")

            val extIds = IntArray(1)
            GLES20.glGenTextures(1, extIds, 0)
            stingerTexId = extIds[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, stingerTexId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val st = SurfaceTexture(stingerTexId).apply {
                setOnFrameAvailableListener {
                    stingerFrameAvailable.set(true)
                }
            }
            val surface = Surface(st)
            stingerSurfaceTexture = st
            stingerSurface = surface
            onStingerSurfaceReady(surface)
        }
    }

    private fun initMonitorFbo() {
        runCatching {
            val mp = GlUtil.createProgram(MONITOR_VERTEX_SHADER, MONITOR_FRAGMENT_SHADER)
            if (mp == 0) return
            monitorProgram = mp
            maPosition = GLES20.glGetAttribLocation(mp, "aPosition")
            maTexCoord = GLES20.glGetAttribLocation(mp, "aTextureCoord")
            muTex = GLES20.glGetUniformLocation(mp, "uTex")
            muFlipY = GLES20.glGetUniformLocation(mp, "uFlipY")

            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            liveMonitorTexId = tex[0]
            configure2DTexture(liveMonitorTexId)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
                monitorFboWidth, monitorFboHeight, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
            )

            val fbo = IntArray(1)
            GLES20.glGenFramebuffers(1, fbo, 0)
            liveMonitorFbo = fbo[0]
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, liveMonitorFbo)
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D, liveMonitorTexId, 0,
            )
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            liveMonitorBuf = ByteBuffer.allocateDirect(monitorFboWidth * monitorFboHeight * 4)
                .order(ByteOrder.nativeOrder())
        }
    }

    private fun configure2DTexture(texId: Int) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    @Synchronized
    override fun draw() {
        if (isReleased || program == 0) return

        val drawStartNanos = SystemClock.elapsedRealtimeNanos()
        val outputFbo = getRenderHandler().fboId[0]
        val nowMs = SystemClock.elapsedRealtime()

        // 0. Pull any newly decoded stinger video frame on the GL thread
        val st = stingerSurfaceTexture
        if (st != null && stingerFrameAvailable.compareAndSet(true, false)) {
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(stingerStMatrix)
                hasStingerFrame = true
            }
        }
        val stingerOn = isStingerActive()
        if (!stingerOn) {
            hasStingerFrame = false
        }

        // 1. Optional lightweight 320x180 capture of live stadium camera (previousTexId)
        //    Runs ONLY when a visible PiP monitor actually demands it.
        if (liveMonitorFbo != 0 && shouldCaptureLiveMonitor() &&
            (nowMs - lastLiveMonitorCaptureMs >= MONITOR_CAPTURE_INTERVAL_MS)
        ) {
            lastLiveMonitorCaptureMs = nowMs
            captureTextureToMonitor(previousTexId, onLiveMonitorCaptured)
        }

        // 2. Bind RootEncoder's output FBO and full native viewport (e.g. 1920x1080)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, outputFbo)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glDisable(GLES20.GL_BLEND)

        var activeMode = PipelineSourceMode.LIVE
        try {
            // Upload broadcast graphics bitmap ONLY when changed (reuse GPU texture via texSubImage2D)
            val pushed = pendingOverlay.getAndSet(null) ?: overlaySource()
            if (pushed != null && !pushed.isRecycled) {
                if (pushed !== lastUploadedOverlay) {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
                    if (pushed.width == overlayTexW && pushed.height == overlayTexH) {
                        GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, pushed)
                    } else {
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, pushed, 0)
                        overlayTexW = pushed.width
                        overlayTexH = pushed.height
                    }
                    lastUploadedOverlay = pushed
                }
                hasOverlayTex = true
            } else if (pushed == null) {
                lastUploadedOverlay = null
                hasOverlayTex = false
            }

            // Upload cached replay frame ONLY when frame ID advances (reuse GPU texture via texSubImage2D)
            val keyedReplay = replayTextureSource()
            if (keyedReplay != null && !keyedReplay.second.isRecycled) {
                val (frameId, replayBmp) = keyedReplay
                if (frameId != lastUploadedReplayFrameId) {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, replayTexId)
                    if (replayBmp.width == replayTexW && replayBmp.height == replayTexH) {
                        GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, replayBmp)
                    } else {
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, replayBmp, 0)
                        replayTexW = replayBmp.width
                        replayTexH = replayBmp.height
                    }
                    lastUploadedReplayFrameId = frameId
                }
                hasReplayTex = true
            } else {
                val legacyReplayBmp = replayFrameSource()
                if (legacyReplayBmp != null && !legacyReplayBmp.isRecycled) {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, replayTexId)
                    if (legacyReplayBmp.width == replayTexW && legacyReplayBmp.height == replayTexH) {
                        GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, legacyReplayBmp)
                    } else {
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, legacyReplayBmp, 0)
                        replayTexW = legacyReplayBmp.width
                        replayTexH = legacyReplayBmp.height
                    }
                    hasReplayTex = true
                    lastUploadedReplayFrameId = -1L
                    legacyReplayBmp.recycle()
                } else {
                    hasReplayTex = false
                    lastUploadedReplayFrameId = -1L
                }
            }

            if (stingerOn && hasStingerFrame && stingerProgram != 0) {
                activeMode = PipelineSourceMode.STINGER
                drawStingerFullscreen()
            } else {
                activeMode = if (hasReplayTex) PipelineSourceMode.REPLAY else PipelineSourceMode.LIVE
                GLES20.glUseProgram(program)
                squareVertex.position(0)
                GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 20, squareVertex)
                GLES20.glEnableVertexAttribArray(aPosition)
                squareVertex.position(3)
                GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 20, squareVertex)
                GLES20.glEnableVertexAttribArray(aTexCoord)

                GLES20.glUniformMatrix4fv(uMvp, 1, false, MVPMatrix, 0)
                GLES20.glUniformMatrix4fv(uSt, 1, false, STMatrix, 0)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexId)
                GLES20.glUniform1i(uCamera, 0)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
                GLES20.glUniform1i(uOverlay, 1)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, replayTexId)
                GLES20.glUniform1i(uReplay, 2)

                GLES20.glUniform1f(uHasOverlay, if (hasOverlayTex) 1f else 0f)
                GLES20.glUniform1f(uHasReplay, if (hasReplayTex) 1f else 0f)

                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GlUtil.disableResources(aPosition, aTexCoord)
            }

            // Optional GPU-downscaled 320x180 program monitor capture (NEVER full-res glReadPixels!)
            if (liveMonitorFbo != 0 &&
                shouldCaptureProgramMonitor() &&
                (nowMs - lastProgramMonitorCaptureMs >= MONITOR_CAPTURE_INTERVAL_MS)
            ) {
                lastProgramMonitorCaptureMs = nowMs
                val srcTex = if (hasReplayTex && !stingerOn) replayTexId else previousTexId
                captureTextureToMonitor(srcTex, onProgramMonitorCaptured)
            }

            // Continuously capture raw live camera (previousTexId) into the rolling buffer
            // EVEN WHILE Replay or Stinger plays (zero-allocation 2-slot ping-pong pool).
            if (shouldCaptureReplayFrame() && width > 0 && height > 0) {
                captureCurrentFrameToBuffer()
            }
        } finally {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            val elapsedMs = (SystemClock.elapsedRealtimeNanos() - drawStartNanos) / 1_000_000f
            onGlFrameMeasured(activeMode, width, height, elapsedMs)
        }
    }

    override fun drawFilter() = Unit

    private fun drawStingerFullscreen() {
        val (vidW, vidH) = stingerVideoSize()
        val outW = width.coerceAtLeast(1).toFloat()
        val outH = height.coerceAtLeast(1).toFloat()
        val srcAspect = vidW.coerceAtLeast(1).toFloat() / vidH.coerceAtLeast(1).toFloat()
        val dstAspect = outW / outH

        Matrix.setIdentityM(stingerMvpMatrix, 0)
        val scaleX: Float
        val scaleY: Float
        if (srcAspect > dstAspect) {
            scaleX = srcAspect / dstAspect
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = dstAspect / srcAspect
        }
        Matrix.scaleM(stingerMvpMatrix, 0, scaleX, scaleY, 1f)

        GLES20.glUseProgram(stingerProgram)
        squareVertex.position(0)
        GLES20.glVertexAttribPointer(saPosition, 3, GLES20.GL_FLOAT, false, 20, squareVertex)
        GLES20.glEnableVertexAttribArray(saPosition)
        squareVertex.position(3)
        GLES20.glVertexAttribPointer(saTexCoord, 2, GLES20.GL_FLOAT, false, 20, squareVertex)
        GLES20.glEnableVertexAttribArray(saTexCoord)

        GLES20.glUniformMatrix4fv(suMvp, 1, false, stingerMvpMatrix, 0)
        GLES20.glUniformMatrix4fv(suSt, 1, false, stingerStMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, stingerTexId)
        GLES20.glUniform1i(suTex, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.disableResources(saPosition, saTexCoord)
    }

    private fun captureTextureToMonitor(texId: Int, sink: (Bitmap) -> Unit) {
        val buf = liveMonitorBuf ?: return
        if (monitorProgram == 0 || liveMonitorFbo == 0 || texId == 0) return

        val slot = monitorRingIdx % monitorBitmapRing.size
        monitorRingIdx++
        val target = monitorBitmapRing[slot]?.takeIf { !it.isRecycled }
            ?: Bitmap.createBitmap(monitorFboWidth, monitorFboHeight, Bitmap.Config.ARGB_8888).also {
                monitorBitmapRing[slot] = it
            }

        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, scratchPrevFbo, 0)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, scratchPrevViewport, 0)

        runCatching {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, liveMonitorFbo)
            GLES20.glViewport(0, 0, monitorFboWidth, monitorFboHeight)
            GLES20.glUseProgram(monitorProgram)
            squareVertex.position(0)
            GLES20.glVertexAttribPointer(maPosition, 3, GLES20.GL_FLOAT, false, 20, squareVertex)
            GLES20.glEnableVertexAttribArray(maPosition)
            squareVertex.position(3)
            GLES20.glVertexAttribPointer(maTexCoord, 2, GLES20.GL_FLOAT, false, 20, squareVertex)
            GLES20.glEnableVertexAttribArray(maTexCoord)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(muTex, 0)
            GLES20.glUniform1f(muFlipY, 1f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.disableResources(maPosition, maTexCoord)

            buf.position(0)
            GLES20.glReadPixels(
                0, 0, monitorFboWidth, monitorFboHeight,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf,
            )
            buf.position(0)
            target.copyPixelsFromBuffer(buf)
            sink(target)
        }.also {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, scratchPrevFbo[0])
            GLES20.glViewport(scratchPrevViewport[0], scratchPrevViewport[1], scratchPrevViewport[2], scratchPrevViewport[3])
        }
    }

    private fun captureCurrentFrameToBuffer() {
        val (rawW, rawH) = replayCaptureSize()
        val targetW = rawW.coerceIn(160, 640) and 1.inv()
        val targetH = rawH.coerceIn(90, 360) and 1.inv()
        if (monitorProgram == 0 || previousTexId == 0) return
        ensureReplayFbo(targetW, targetH)
        val buf = replayReadbackBuf ?: return
        if (replayFbo == 0) return

        val slot = replayPoolIdx and 1
        replayPoolIdx++
        val target = replayCapturePool[slot]?.takeIf {
            !it.isRecycled && it.width == targetW && it.height == targetH
        } ?: Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).also {
            replayCapturePool[slot] = it
        }

        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, scratchPrevFbo, 0)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, scratchPrevViewport, 0)

        runCatching {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, replayFbo)
            GLES20.glViewport(0, 0, targetW, targetH)
            GLES20.glUseProgram(monitorProgram)
            squareVertex.position(0)
            GLES20.glVertexAttribPointer(maPosition, 3, GLES20.GL_FLOAT, false, 20, squareVertex)
            GLES20.glEnableVertexAttribArray(maPosition)
            squareVertex.position(3)
            GLES20.glVertexAttribPointer(maTexCoord, 2, GLES20.GL_FLOAT, false, 20, squareVertex)
            GLES20.glEnableVertexAttribArray(maTexCoord)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexId)
            GLES20.glUniform1i(muTex, 0)
            GLES20.glUniform1f(muFlipY, 1f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.disableResources(maPosition, maTexCoord)

            buf.position(0)
            GLES20.glReadPixels(0, 0, targetW, targetH, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
            buf.position(0)
            target.copyPixelsFromBuffer(buf)
            onReplayFrameCaptured(target)
        }.also {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, scratchPrevFbo[0])
            GLES20.glViewport(scratchPrevViewport[0], scratchPrevViewport[1], scratchPrevViewport[2], scratchPrevViewport[3])
        }
    }

    private fun ensureReplayFbo(targetW: Int, targetH: Int) {
        if (replayFbo != 0 && replayFboW == targetW && replayFboH == targetH) return
        if (replayFboTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(replayFboTexId), 0)
            replayFboTexId = 0
        }
        if (replayFbo != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(replayFbo), 0)
            replayFbo = 0
        }
        replayFboW = targetW
        replayFboH = targetH
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        replayFboTexId = tex[0]
        configure2DTexture(replayFboTexId)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
            targetW, targetH, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
        )
        val fbo = IntArray(1)
        GLES20.glGenFramebuffers(1, fbo, 0)
        replayFbo = fbo[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, replayFbo)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, replayFboTexId, 0,
        )
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        replayReadbackBuf = ByteBuffer.allocateDirect(targetW * targetH * 4).order(ByteOrder.nativeOrder())
        for (i in replayCapturePool.indices) {
            replayCapturePool[i]?.recycle()
            replayCapturePool[i] = null
        }
    }

    override fun disableResources() {
        GlUtil.disableResources(aPosition, aTexCoord)
    }

    @Synchronized
    override fun release() {
        isReleased = true
        stingerSurface?.let(onStingerSurfaceReleased)
        pendingOverlay.getAndSet(null)?.recycle()
        lastUploadedOverlay = null
        liveMonitorBuf = null
        replayReadbackBuf = null
        for (i in replayCapturePool.indices) {
            replayCapturePool[i]?.recycle()
            replayCapturePool[i] = null
        }
        // Do not recycle monitorBitmapRing immediately; Compose may hold a reference for one frame
        for (i in monitorBitmapRing.indices) {
            monitorBitmapRing[i] = null
        }
        replayFboW = 0
        replayFboH = 0
        overlayTexW = 0
        overlayTexH = 0
        replayTexW = 0
        replayTexH = 0
        runCatching { stingerSurface?.release() }
        stingerSurface = null
        runCatching { stingerSurfaceTexture?.release() }
        stingerSurfaceTexture = null
        stingerFrameAvailable.set(false)
        hasStingerFrame = false

        if (overlayTexId != 0 || replayTexId != 0) {
            GLES20.glDeleteTextures(2, intArrayOf(overlayTexId, replayTexId), 0)
            overlayTexId = 0
            replayTexId = 0
        }
        if (stingerTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(stingerTexId), 0)
            stingerTexId = 0
        }
        if (liveMonitorTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(liveMonitorTexId), 0)
            liveMonitorTexId = 0
        }
        if (liveMonitorFbo != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(liveMonitorFbo), 0)
            liveMonitorFbo = 0
        }
        if (replayFboTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(replayFboTexId), 0)
            replayFboTexId = 0
        }
        if (replayFbo != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(replayFbo), 0)
            replayFbo = 0
        }
        if (program != 0) {
            GLES20.glDeleteProgram(program)
            program = 0
        }
        if (stingerProgram != 0) {
            GLES20.glDeleteProgram(stingerProgram)
            stingerProgram = 0
        }
        if (monitorProgram != 0) {
            GLES20.glDeleteProgram(monitorProgram)
            monitorProgram = 0
        }
        hasOverlayTex = false
        hasReplayTex = false
    }

    companion object {
        private const val MONITOR_CAPTURE_INTERVAL_MS = 250L // ~4 fps lightweight PiP monitor when visible

        private const val VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uSTMatrix;
            attribute vec4 aPosition;
            attribute vec2 aTextureCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                vTexCoord = (uSTMatrix * vec4(aTextureCoord, 0.0, 1.0)).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uCamera;
            uniform sampler2D uOverlay;
            uniform sampler2D uReplay;
            uniform float uHasOverlay;
            uniform float uHasReplay;
            void main() {
                vec2 flipUv = vec2(vTexCoord.x, 1.0 - vTexCoord.y);
                vec4 baseColor = uHasReplay > 0.5
                    ? texture2D(uReplay, flipUv)
                    : texture2D(uCamera, vTexCoord);
                if (uHasOverlay > 0.5) {
                    vec4 ov = texture2D(uOverlay, flipUv);
                    gl_FragColor = vec4(mix(baseColor.rgb, ov.rgb, ov.a), 1.0);
                } else {
                    gl_FragColor = baseColor;
                }
            }
        """

        private const val STINGER_VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uSTMatrix;
            attribute vec4 aPosition;
            attribute vec2 aTextureCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                vTexCoord = (uSTMatrix * vec4(aTextureCoord, 0.0, 1.0)).xy;
            }
        """

        private const val STINGER_FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uStinger;
            void main() {
                gl_FragColor = texture2D(uStinger, vTexCoord);
            }
        """

        private const val MONITOR_VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec2 aTextureCoord;
            uniform float uFlipY;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = uFlipY > 0.5
                    ? vec2(aTextureCoord.x, 1.0 - aTextureCoord.y)
                    : aTextureCoord;
            }
        """

        private const val MONITOR_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTex;
            void main() {
                gl_FragColor = texture2D(uTex, vTexCoord);
            }
        """
    }
}
