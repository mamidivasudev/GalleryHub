package com.junksweep.app.gallery

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max

/** Cuts a piece out of a video without re-encoding it, so it is quick and loses no quality. */
object VideoTrimmer {

    fun durationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }

    fun canReplace(path: String) = File(path).extension.equals("mp4", ignoreCase = true)

    /**
     * Writes [startMs]..[endMs] of the video and returns the file. The cut can only begin at a
     * key frame, so the start may come a moment earlier than chosen.
     */
    fun save(context: Context, path: String, startMs: Long, endMs: Long, replace: Boolean): File {
        val source = File(path)
        require(!replace || canReplace(path)) { "This kind of file can't be replaced" }
        val target = if (replace) source else HiddenStore.freeName(
            source.parentFile ?: error("No folder"),
            "${source.nameWithoutExtension}_trimmed.mp4",
        )
        val temp = File.createTempFile("trim", ".mp4", context.cacheDir)
        try {
            cut(path, temp.path, startMs * 1000, endMs * 1000)
            temp.copyTo(target, overwrite = true)
        } finally {
            temp.delete()
        }
        MediaScannerConnection.scanFile(context, arrayOf(target.path), null, null)
        return target
    }

    private fun cut(from: String, to: String, startUs: Long, endUs: Long) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(from)
            muxer = MediaMuxer(to, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(from)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull()?.let { muxer.setOrientationHint(it) }
            } finally {
                retriever.release()
            }

            val map = HashMap<Int, Int>()
            var bufferSize = 1 shl 20
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (!mime.startsWith("video/") && !mime.startsWith("audio/")) continue
                extractor.selectTrack(i)
                map[i] = muxer.addTrack(format)
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    bufferSize = max(bufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }
            check(map.isNotEmpty()) { "No video found" }

            muxer.start()
            started = true
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val base = extractor.sampleTime.coerceAtLeast(0)
            val buffer = ByteBuffer.allocate(bufferSize)
            val info = android.media.MediaCodec.BufferInfo()
            while (true) {
                val time = extractor.sampleTime
                if (time < 0 || time > endUs) break
                val track = map[extractor.sampleTrackIndex]
                if (track != null) {
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    info.set(0, size, max(0, time - base), if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                    muxer.writeSampleData(track, buffer, info)
                }
                if (!extractor.advance()) break
            }
        } finally {
            extractor.release()
            runCatching { if (started) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }
}
