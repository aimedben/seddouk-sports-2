package com.vivid.feature.streaming.match

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.vivid.feature.streaming.storage.AssetRepository
import com.vivid.feature.streaming.storage.StorageFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Memory-bounded continuous rolling video frame ring buffer for professional
 * single-program-output sports replay.
 *
 * - Supports configurable replay windows from 10s up to 120s (dynamically bounded by heap budget).
 * - Continuously accepts live camera frames even while Replay is playing.
 * - Exposes full non-linear transport controls: pause/resume, exact timeline scrubbing,
 *   ±N second skip, live speed changes (0.5x, 1x, 1.5x, 2x), restart from beginning,
 *   and one-shot low-resolution timeline thumbnail extraction.
 */
@Singleton
class RollingReplayBuffer @Inject constructor(
    private val assetRepository: AssetRepository,
) {
    data class BufferedFrame(
        val id: Long,
        val timestampMs: Long,
        val jpegBytes: ByteArray,
        val width: Int,
        val height: Int,
    ) {
        constructor(
            timestampMs: Long,
            jpegBytes: ByteArray,
            width: Int,
            height: Int,
        ) : this(id = 0L, timestampMs = timestampMs, jpegBytes = jpegBytes, width = width, height = height)
    }

    data class TimelineThumbnail(
        val fraction: Float,
        val timestampMs: Long,
        val bitmap: Bitmap,
    )

    companion object {
        const val MAX_BUFFER_SECONDS = 120
        const val TARGET_CAPTURE_FPS = 8
        const val ECO_CAPTURE_FPS = 5
        const val DEFAULT_REPEAT_COUNT = 4
        const val MAX_REPEAT_COUNT = 4
        const val THUMBNAIL_WIDTH = 120
        const val THUMBNAIL_HEIGHT = 68
        private const val MAX_FRAME_COUNT = MAX_BUFFER_SECONDS * TARGET_CAPTURE_FPS
        private const val MAX_CACHED_THUMBNAILS = 64
        private const val MIN_BUFFER_BYTES = 32L * 1024L * 1024L
        private const val MAX_BUFFER_BYTES = 96L * 1024L * 1024L
        internal const val STANDARD_JPEG_QUALITY = 76
        internal const val ECO_JPEG_QUALITY = 62
        private val CLIP_STAMP = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

        fun computeDeviceBufferBudgetBytes(maxHeapBytes: Long = Runtime.getRuntime().maxMemory()): Long =
            (maxHeapBytes / 5L).coerceIn(MIN_BUFFER_BYTES, MAX_BUFFER_BYTES)
    }

    @Volatile
    var targetCaptureFps: Int = ECO_CAPTURE_FPS
        set(value) {
            field = value.coerceIn(2, TARGET_CAPTURE_FPS)
        }

    @Volatile
    var jpegQuality: Int = ECO_JPEG_QUALITY
        set(value) {
            field = value.coerceIn(45, 92)
        }

    @Volatile
    var maxBufferBytes: Long = computeDeviceBufferBudgetBytes()

    internal fun currentCaptureIntervalMs(): Long = (1_000L / targetCaptureFps.coerceIn(2, TARGET_CAPTURE_FPS))

    private val lock = Any()
    private val compressLock = Any()
    private val compressBuffer = ByteArrayOutputStream(32_768)
    private val frames = ArrayDeque<BufferedFrame>(MAX_FRAME_COUNT + 8)
    private var nextFrameId = 1L
    private var totalBytes = 0L
    private var lastCaptureMs = 0L

    // Bounded LRU thumbnail cache keyed by frame ID (~16 KB each in RGB_565 -> ~1 MB max)
    private val thumbnailCacheLock = Any()
    private val thumbnailCache = object : LinkedHashMap<Long, Bitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Bitmap>?): Boolean =
            size > MAX_CACHED_THUMBNAILS
    }

    @Volatile
    var onThumbnailCacheResult: (Boolean) -> Unit = {}

    // Active playback snapshot (decoupled from live rolling ring buffer writes)
    private var activeSnapshot: List<BufferedFrame> = emptyList()
    private var playbackStartWallMs: Long = 0L
    private var pausedVirtualMs: Long = 0L
    @Volatile var playbackSpeed: Float = 1.0f
        private set
    private var playbackDurationVirtualMs: Long = 0L
    private var repeatTotal: Int = 1
    @Volatile var activeLoop: Int = 0
        private set
    @Volatile var activeLoopTotal: Int = 1
        private set
    @Volatile var isPlaying: Boolean = false
        private set
    @Volatile var isPaused: Boolean = false
        private set
    @Volatile var isPrepared: Boolean = false
        private set
    @Volatile var snapshotRevision: Long = 0L
        private set

    fun shouldCaptureFrame(nowMs: Long): Boolean = synchronized(lock) {
        nowMs - lastCaptureMs >= currentCaptureIntervalMs()
    }

    /** Appends a live camera frame to the rolling buffer (safe to call even while replaying). */
    fun pushBitmap(bitmap: Bitmap, nowMs: Long) {
        if (bitmap.isRecycled) return
        val intervalMs = currentCaptureIntervalMs()
        synchronized(lock) {
            if (nowMs - lastCaptureMs < intervalMs) return
            lastCaptureMs = nowMs
        }
        val quality = jpegQuality
        val jpeg = synchronized(compressLock) {
            compressBuffer.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, compressBuffer)
            compressBuffer.toByteArray()
        }
        pushCompressedFrame(
            BufferedFrame(
                id = 0L,
                timestampMs = nowMs,
                jpegBytes = jpeg,
                width = bitmap.width,
                height = bitmap.height,
            ),
        )
    }

    /** Low-level insert used directly by capture hooks and unit tests. */
    fun pushCompressedFrame(frame: BufferedFrame) {
        synchronized(lock) {
            val assignedId = if (frame.id > 0L) frame.id else nextFrameId++
            val stored = if (frame.id == assignedId) frame else frame.copy(id = assignedId)
            frames.addLast(stored)
            totalBytes += stored.jpegBytes.size
            val minTimestamp = stored.timestampMs - (MAX_BUFFER_SECONDS * 1_000L)
            val budget = maxBufferBytes
            while (
                frames.size > MAX_FRAME_COUNT ||
                totalBytes > budget ||
                (frames.size > 1 && frames.first().timestampMs < minTimestamp)
            ) {
                val dropped = frames.removeFirst()
                totalBytes -= dropped.jpegBytes.size
            }
        }
    }

    /** Seconds of contiguous video currently buffered. */
    fun bufferedDurationSeconds(): Float = synchronized(lock) {
        if (frames.size < 2) return 0f
        val spanMs = (frames.last().timestampMs - frames.first().timestampMs).coerceAtLeast(0L)
        return (spanMs / 1_000f).coerceAtMost(MAX_BUFFER_SECONDS.toFloat())
    }

    fun bufferSizeBytes(): Long = synchronized(lock) { totalBytes }

    fun frameCount(): Int = synchronized(lock) { frames.size }

    fun activeSnapshotBoundsMs(): Pair<Long, Long>? = synchronized(lock) {
        if (activeSnapshot.size < 2) null else activeSnapshot.first().timestampMs to activeSnapshot.last().timestampMs
    }

    fun activeSnapshotFrameCount(): Int = synchronized(lock) { activeSnapshot.size }

    /**
     * Snapshots the exact lookback slice at click time WITHOUT starting playback yet.
     * Supports any duration from 1s up to [MAX_BUFFER_SECONDS] (120s).
     */
    fun prepareSnapshot(
        seconds: Int,
        speed: Float = 1.0f,
        repeatCount: Int = 1,
    ): Boolean {
        val clampedSeconds = seconds.coerceIn(1, MAX_BUFFER_SECONDS)
        val clampedSpeed = speed.coerceIn(0.25f, 2.0f)
        val clampedRepeats = repeatCount.coerceIn(1, MAX_REPEAT_COUNT)
        synchronized(lock) {
            if (frames.isEmpty()) return false
            val cutoff = frames.last().timestampMs - (clampedSeconds * 1_000L)
            val slice = frames.filter { it.timestampMs >= cutoff }.let { filtered ->
                if (filtered.size >= 2) filtered else frames.takeLast(minOf(frames.size, 20))
            }
            if (slice.size < 2) return false
            activeSnapshot = slice
            playbackSpeed = clampedSpeed
            repeatTotal = clampedRepeats
            activeLoopTotal = clampedRepeats
            activeLoop = 0
            pausedVirtualMs = 0L
            playbackDurationVirtualMs = (slice.last().timestampMs - slice.first().timestampMs).coerceAtLeast(500L)
            isPlaying = false
            isPaused = false
            isPrepared = true
            snapshotRevision++
            return true
        }
    }

    /** Activates a previously prepared snapshot (typically at the stinger cut point). */
    fun beginPreparedPlayback(nowMs: Long = System.currentTimeMillis()): Boolean {
        synchronized(lock) {
            if (!isPrepared || activeSnapshot.size < 2) return false
            playbackStartWallMs = nowMs
            pausedVirtualMs = 0L
            activeLoop = 1
            isPrepared = false
            isPaused = false
            isPlaying = true
            return true
        }
    }

    /** Immediately re-slices the live buffer to a new duration while staying in Replay mode. */
    fun switchWindowDuration(
        seconds: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        synchronized(lock) {
            val speed = playbackSpeed
            val repeats = repeatTotal
            val ok = prepareSnapshot(seconds = seconds, speed = speed, repeatCount = repeats)
            if (!ok) return false
            return beginPreparedPlayback(nowMs)
        }
    }

    /** Returns the latest buffered frame for preview monitors. */
    fun peekLatestFrameData(): BufferedFrame? = synchronized(lock) {
        frames.lastOrNull()
    }

    /** Snapshots the last [seconds] of buffered frames and starts non-destructive playback. */
    fun startPlayback(
        seconds: Int,
        speed: Float = 1.0f,
        nowMs: Long = System.currentTimeMillis(),
        repeatCount: Int = 1,
    ): Boolean {
        if (!prepareSnapshot(seconds, speed, repeatCount)) return false
        return beginPreparedPlayback(nowMs)
    }

    /** Pauses replay on the exact current frame without returning to live. */
    fun pausePlayback(nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            if (!isPlaying || isPaused) return
            pausedVirtualMs = currentTotalVirtualMsLocked(nowMs)
            isPaused = true
        }
    }

    /** Resumes replay from the exact paused timestamp. */
    fun resumePlayback(nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            if (!isPlaying || !isPaused) return
            val speed = playbackSpeed.coerceAtLeast(0.1f)
            playbackStartWallMs = nowMs - (pausedVirtualMs / speed).toLong()
            isPaused = false
        }
    }

    fun togglePause(nowMs: Long = System.currentTimeMillis()): Boolean {
        synchronized(lock) {
            if (!isPlaying) return false
            if (isPaused) resumePlayback(nowMs) else pausePlayback(nowMs)
            return isPaused
        }
    }

    /** Changes playback speed seamlessly without jumping the timeline position. */
    fun setPlaybackSpeed(speed: Float, nowMs: Long = System.currentTimeMillis()) {
        val clamped = speed.coerceIn(0.25f, 2.0f)
        synchronized(lock) {
            if (isPlaying) {
                val curVirtual = currentTotalVirtualMsLocked(nowMs)
                playbackSpeed = clamped
                pausedVirtualMs = curVirtual
                playbackStartWallMs = nowMs - (curVirtual / clamped).toLong()
            } else {
                playbackSpeed = clamped
            }
        }
    }

    /** Seeks within the active loop to a normalized fraction `0f..1f`. */
    fun seekToProgress(progress: Float, nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            if (!isPlaying || playbackDurationVirtualMs <= 0L) return
            val clamped = progress.coerceIn(0f, 0.999f)
            val loopOffsetMs = (clamped * playbackDurationVirtualMs).toLong()
            seekWithinCurrentLoopLocked(loopOffsetMs, nowMs)
        }
    }

    /** Jumps forward or backward by [deltaSeconds] inside the active replay window. */
    fun skipBySeconds(deltaSeconds: Int, nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            if (!isPlaying || playbackDurationVirtualMs <= 0L) return
            val currentLoopMs = currentTotalVirtualMsLocked(nowMs) % playbackDurationVirtualMs
            val targetMs = (currentLoopMs + deltaSeconds * 1_000L).coerceIn(0L, (playbackDurationVirtualMs - 1L).coerceAtLeast(0L))
            seekWithinCurrentLoopLocked(targetMs, nowMs)
        }
    }

    /** Jumps back to the start of the active replay clip (loop 1). */
    fun restartFromBeginning(nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            if (!isPlaying || playbackDurationVirtualMs <= 0L) return
            activeLoop = 1
            pausedVirtualMs = 0L
            playbackStartWallMs = nowMs
        }
    }

    private fun seekWithinCurrentLoopLocked(targetLoopMs: Long, nowMs: Long) {
        val loopIdx = (activeLoop - 1).coerceIn(0, repeatTotal - 1)
        val totalVirtual = (loopIdx * playbackDurationVirtualMs) + targetLoopMs
        pausedVirtualMs = totalVirtual
        val speed = playbackSpeed.coerceAtLeast(0.1f)
        playbackStartWallMs = nowMs - (totalVirtual / speed).toLong()
    }

    private fun currentTotalVirtualMsLocked(nowMs: Long): Long {
        if (isPaused) return pausedVirtualMs
        val elapsedWallMs = (nowMs - playbackStartWallMs).coerceAtLeast(0L)
        return (elapsedWallMs * playbackSpeed).toLong()
    }

    /** Returns the current decoded replay frame & progress (0..1), or null when finished/stopped. */
    fun samplePlaybackFrame(nowMs: Long = System.currentTimeMillis()): Pair<Bitmap, Float>? {
        val frameData = samplePlaybackData(nowMs) ?: return null
        val (frame, progress) = frameData
        val bmp = BitmapFactory.decodeByteArray(frame.jpegBytes, 0, frame.jpegBytes.size) ?: return null
        return bmp to progress
    }

    /** Returns the raw buffered frame & progress (0..1) without Bitmap decoding (JVM-testable). */
    fun samplePlaybackData(nowMs: Long = System.currentTimeMillis()): Pair<BufferedFrame, Float>? {
        synchronized(lock) {
            if (!isPlaying || activeSnapshot.size < 2) return null
            val elapsedVirtualMs = currentTotalVirtualMsLocked(nowMs)
            val totalVirtualMs = playbackDurationVirtualMs * repeatTotal
            if (!isPaused && elapsedVirtualMs >= totalVirtualMs) {
                isPlaying = false
                isPaused = false
                activeLoop = 0
                return null
            }
            val safeVirtualMs = elapsedVirtualMs.coerceIn(0L, (totalVirtualMs - 1L).coerceAtLeast(0L))
            val loopIndex = (safeVirtualMs / playbackDurationVirtualMs).toInt().coerceIn(0, repeatTotal - 1)
            val loopVirtualMs = safeVirtualMs % playbackDurationVirtualMs
            activeLoop = loopIndex + 1
            val startTs = activeSnapshot.first().timestampMs
            val targetTs = startTs + loopVirtualMs
            val frame = activeSnapshot.lastOrNull { it.timestampMs <= targetTs } ?: activeSnapshot.first()
            val progress = (loopVirtualMs.toFloat() / playbackDurationVirtualMs.toFloat()).coerceIn(0f, 1f)
            return frame to progress
        }
    }

    /** Returns real `(progress 0..1, elapsedMs, totalMs)` for the current replay loop. */
    fun playbackProgressSnapshot(nowMs: Long = System.currentTimeMillis()): Triple<Float, Long, Long> {
        synchronized(lock) {
            if (!isPlaying || playbackDurationVirtualMs <= 0L) return Triple(0f, 0L, 0L)
            val totalVirtual = currentTotalVirtualMsLocked(nowMs)
            val maxTotal = playbackDurationVirtualMs * repeatTotal
            val clamped = totalVirtual.coerceIn(0L, maxTotal)
            val loopVirtualMs = if (clamped >= maxTotal && !isPaused) {
                playbackDurationVirtualMs
            } else {
                clamped % playbackDurationVirtualMs
            }
            val progress = (loopVirtualMs.toFloat() / playbackDurationVirtualMs.toFloat()).coerceIn(0f, 1f)
            return Triple(progress, loopVirtualMs, playbackDurationVirtualMs)
        }
    }

    /**
     * Generates a compact, low-resolution filmstrip of thumbnails from the active snapshot ONCE
     * so scrubbing the timeline never triggers heavy decoding.
     */
    suspend fun extractTimelineThumbnails(count: Int = 8): List<TimelineThumbnail> = withContext(Dispatchers.IO) {
        val sampleTargets: List<Pair<Float, BufferedFrame>> = synchronized(lock) {
            if (activeSnapshot.size < 2) return@withContext emptyList()
            val targetCount = count.coerceIn(2, 16)
            val maxIdx = activeSnapshot.lastIndex
            (0 until targetCount).map { i ->
                val frac = if (targetCount == 1) 0f else i.toFloat() / (targetCount - 1).toFloat()
                val idx = (frac * maxIdx).toInt().coerceIn(0, maxIdx)
                frac to activeSnapshot[idx]
            }
        }
        sampleTargets.mapNotNull { (frac, frame) ->
            val cached = synchronized(thumbnailCacheLock) {
                thumbnailCache[frame.id]?.takeIf { !it.isRecycled }
            }
            if (cached != null) {
                onThumbnailCacheResult(true)
                return@mapNotNull TimelineThumbnail(
                    fraction = frac,
                    timestampMs = frame.timestampMs,
                    bitmap = cached,
                )
            }
            onThumbnailCacheResult(false)
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
                inSampleSize = computeThumbnailSampleSize(frame.width, frame.height, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT)
            }
            val raw = runCatching {
                BitmapFactory.decodeByteArray(frame.jpegBytes, 0, frame.jpegBytes.size, opts)
            }.getOrNull() ?: return@mapNotNull null
            val scaled = if (raw.width != THUMBNAIL_WIDTH || raw.height != THUMBNAIL_HEIGHT) {
                Bitmap.createScaledBitmap(raw, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT, true).also {
                    if (it !== raw) raw.recycle()
                }
            } else {
                raw
            }
            synchronized(thumbnailCacheLock) {
                thumbnailCache[frame.id] = scaled
            }
            TimelineThumbnail(
                fraction = frac,
                timestampMs = frame.timestampMs,
                bitmap = scaled,
            )
        }
    }

    private fun computeThumbnailSampleSize(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Int {
        var sample = 1
        while ((srcW / (sample * 2)) >= dstW && (srcH / (sample * 2)) >= dstH) {
            sample *= 2
        }
        return sample
    }

    /** Returns the raw frame nearest to normalized position `0f..1f` without altering playback. */
    fun peekSnapshotFrameAt(progress: Float): BufferedFrame? = synchronized(lock) {
        if (activeSnapshot.isEmpty()) return null
        val idx = (progress.coerceIn(0f, 1f) * activeSnapshot.lastIndex).toInt().coerceIn(0, activeSnapshot.lastIndex)
        activeSnapshot[idx]
    }

    fun returnToLive() {
        synchronized(lock) {
            isPlaying = false
            isPaused = false
            isPrepared = false
            activeLoop = 0
            pausedVirtualMs = 0L
            activeSnapshot = emptyList()
        }
    }

    fun clear() {
        synchronized(thumbnailCacheLock) {
            thumbnailCache.clear()
        }
        synchronized(lock) {
            frames.clear()
            totalBytes = 0L
            activeSnapshot = emptyList()
            isPlaying = false
            isPaused = false
            isPrepared = false
            pausedVirtualMs = 0L
        }
    }

    /**
     * Saves the current replay slice (or last [seconds] from the rolling buffer) as a
     * playable H.264 MP4 clip inside `SeddoukSports/Recordings/` using Android MediaCodec/MediaMuxer.
     */
    suspend fun saveClip(
        eventLabel: String,
        seconds: Int = 10,
    ): Result<File> = withContext(Dispatchers.IO) {
        val slice: List<BufferedFrame> = synchronized(lock) {
            if (activeSnapshot.size >= 2) {
                activeSnapshot
            } else if (frames.size >= 2) {
                val cutoff = frames.last().timestampMs - (seconds.coerceIn(1, MAX_BUFFER_SECONDS) * 1_000L)
                frames.filter { it.timestampMs >= cutoff }
            } else {
                emptyList()
            }
        }
        if (slice.size < 2) {
            return@withContext Result.failure(IllegalStateException("Tampon de replay insuffisant."))
        }
        runCatching {
            val outDir = assetRepository.folder(StorageFolder.RECORDINGS)
            val safeLabel = AssetRepository.sanitizeFileName(eventLabel.ifBlank { "highlight" })
            val outFile = File(outDir, "${safeLabel}_${CLIP_STAMP.format(Date())}.mp4")
            encodeJpegsToMp4(slice, outFile)
            outFile
        }
    }

    private fun encodeJpegsToMp4(slice: List<BufferedFrame>, outFile: File) {
        val first = slice.first()
        val width = (first.width and 1.inv()).coerceAtLeast(320)
        val height = (first.height and 1.inv()).coerceAtLeast(240)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, TARGET_CAPTURE_FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            val baseTs = slice.first().timestampMs

            fun drain(endOfStream: Boolean) {
                while (true) {
                    val outIdx = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) return
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            check(!muxerStarted)
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val buf = codec.getOutputBuffer(outIdx)
                            if (buf != null && info.size > 0 && muxerStarted) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                muxer.writeSampleData(trackIndex, buf, info)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                        }
                    }
                }
            }

            for (frame in slice) {
                val bmp = BitmapFactory.decodeByteArray(frame.jpegBytes, 0, frame.jpegBytes.size) ?: continue
                val scaled = if (bmp.width != width || bmp.height != height) {
                    Bitmap.createScaledBitmap(bmp, width, height, true).also { bmp.recycle() }
                } else {
                    bmp
                }
                val inIdx = codec.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    val inputBuf = codec.getInputBuffer(inIdx)
                    val yuv = bitmapToNv12(scaled, width, height)
                    inputBuf?.clear()
                    inputBuf?.put(yuv, 0, minOf(yuv.size, inputBuf.capacity()))
                    val ptsUs = ((frame.timestampMs - baseTs).coerceAtLeast(0L)) * 1_000L
                    codec.queueInputBuffer(inIdx, 0, minOf(yuv.size, inputBuf?.capacity() ?: 0), ptsUs, 0)
                }
                scaled.recycle()
                drain(endOfStream = false)
            }

            val endIdx = codec.dequeueInputBuffer(10_000L)
            if (endIdx >= 0) {
                codec.queueInputBuffer(endIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drain(endOfStream = true)
        } catch (err: Exception) {
            Timber.w(err, "MP4 replay export failed")
            if (outFile.exists()) outFile.delete()
            throw err
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun bitmapToNv12(bitmap: Bitmap, width: Int, height: Int): ByteArray {
        val argb = IntArray(width * height)
        bitmap.getPixels(argb, 0, width, 0, 0, width, height)
        val yuv = ByteArray(width * height * 3 / 2)
        var yIndex = 0
        var uvIndex = width * height
        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = y.coerceIn(0, 255).toByte()
                if ((j and 1) == 0 && (i and 1) == 0 && uvIndex + 1 < yuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uvIndex++] = u.coerceIn(0, 255).toByte()
                    yuv[uvIndex++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return yuv
    }
}
