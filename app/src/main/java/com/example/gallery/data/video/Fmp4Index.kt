package com.example.gallery.data.video

import android.content.Context
import android.net.Uri
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap

/**
 * Duration + seek index for fragmented MP4 files that carry neither a duration in `mvhd`
 * nor a `sidx` index (common for downloaded/streamed videos). ExoPlayer and
 * MediaMetadataRetriever report no duration for such files and cannot seek in them.
 *
 * Only box headers, `moov` and each `moof` (a few KB) are read; `mdat` payloads are skipped.
 */
class Fmp4Index(
    /** File offsets of each fragment (`moof`) of the reference track. */
    val positions: LongArray,
    /** Decode time (µs) at the start of each fragment, relative to the first one. */
    val timesUs: LongArray,
    val durationUs: Long,
) {
    companion object {
        private val cache = ConcurrentHashMap<String, Fmp4Index>()
        private val notFragmented = ConcurrentHashMap.newKeySet<String>()

        /** Returns null for regular MP4s (or files with a `sidx`), which need no help. */
        fun scan(context: Context, uri: Uri): Fmp4Index? {
            val key = uri.toString()
            cache[key]?.let { return it }
            if (key in notFragmented) return null
            val result = try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).channel.use { parse(it) }
                }
            } catch (_: Exception) {
                null
            }
            if (result != null) cache[key] = result else notFragmented += key
            return result
        }

        private class TrackInfo(var timescale: Long = 0, var isVideo: Boolean = false, var defaultDuration: Long = 0)

        private fun parse(ch: FileChannel): Fmp4Index? {
            val fileSize = ch.size()
            val tracks = HashMap<Int, TrackInfo>()
            val refPositions = ArrayList<Long>()
            val refTimes = ArrayList<Long>() // in track timescale units
            var refTrack = -1
            val runningTime = HashMap<Int, Long>()
            val endTime = HashMap<Int, Long>()
            var sawMoof = false
            var pos = 0L
            val header = ByteBuffer.allocate(16)
            while (pos + 8 <= fileSize) {
                header.clear()
                ch.read(header, pos)
                header.flip()
                if (header.remaining() < 8) break
                var size = header.int.toLong() and 0xFFFFFFFFL
                val type = String(ByteArray(4).also { header.get(it) }, Charsets.ISO_8859_1)
                var hdr = 8
                if (size == 1L) {
                    if (header.remaining() < 8) break
                    size = header.long
                    hdr = 16
                } else if (size == 0L) {
                    size = fileSize - pos
                }
                if (size < hdr) break
                when (type) {
                    "sidx" -> return null
                    "moov" -> {
                        if (size > 16_000_000) return null
                        val buf = read(ch, pos + hdr, (size - hdr).toInt())
                        parseMoov(buf, tracks)
                        refTrack = tracks.entries.firstOrNull { it.value.isVideo }?.key ?: tracks.keys.minOrNull() ?: -1
                    }
                    "moof" -> {
                        sawMoof = true
                        if (size > 8_000_000) return null
                        val buf = read(ch, pos + hdr, (size - hdr).toInt())
                        parseMoof(buf, tracks, runningTime, endTime) { trackId, start ->
                            if (trackId == refTrack) {
                                refPositions += pos
                                refTimes += start
                            }
                        }
                    }
                }
                pos += size
            }
            if (!sawMoof || refPositions.isEmpty()) return null
            val ts = tracks[refTrack]?.timescale?.takeIf { it > 0 } ?: return null
            val base = refTimes.first()
            val times = LongArray(refTimes.size) { (refTimes[it] - base) * 1_000_000L / ts }
            var durationUs = 0L
            for ((id, end) in endTime) {
                val t = tracks[id]?.timescale?.takeIf { it > 0 } ?: continue
                val startOffsetUs = if (id == refTrack) base * 1_000_000L / t else 0L
                durationUs = maxOf(durationUs, end * 1_000_000L / t - startOffsetUs)
            }
            if (durationUs <= 0) return null
            return Fmp4Index(refPositions.toLongArray(), times, durationUs)
        }

        private fun read(ch: FileChannel, at: Long, len: Int): ByteBuffer {
            val buf = ByteBuffer.allocate(len)
            var off = at
            while (buf.hasRemaining()) {
                val n = ch.read(buf, off)
                if (n <= 0) break
                off += n
            }
            buf.flip()
            return buf
        }

        /** Iterates child boxes of [buf] (positioned at the first child). */
        private inline fun children(buf: ByteBuffer, block: (type: String, body: ByteBuffer) -> Unit) {
            while (buf.remaining() >= 8) {
                val start = buf.position()
                var size = buf.int.toLong() and 0xFFFFFFFFL
                val type = String(ByteArray(4).also { buf.get(it) }, Charsets.ISO_8859_1)
                if (size == 1L) size = buf.long
                if (size == 0L) size = (buf.limit() - start).toLong()
                val end = (start + size).toInt()
                if (size < 8 || end > buf.limit()) return
                val body = buf.duplicate().apply { limit(end) }
                block(type, body)
                buf.position(end)
            }
        }

        private fun parseMoov(moov: ByteBuffer, tracks: HashMap<Int, TrackInfo>) {
            children(moov) { type, body ->
                when (type) {
                    "trak" -> {
                        var id = -1
                        val info = TrackInfo()
                        children(body) { t, b ->
                            when (t) {
                                "tkhd" -> {
                                    val v = b.get().toInt(); b.position(b.position() + 3)
                                    b.position(b.position() + if (v == 1) 16 else 8)
                                    id = b.int
                                }
                                "mdia" -> children(b) { mt, mb ->
                                    when (mt) {
                                        "mdhd" -> {
                                            val v = mb.get().toInt(); mb.position(mb.position() + 3)
                                            mb.position(mb.position() + if (v == 1) 16 else 8)
                                            info.timescale = mb.int.toLong() and 0xFFFFFFFFL
                                        }
                                        "hdlr" -> {
                                            mb.position(mb.position() + 8)
                                            info.isVideo = String(ByteArray(4).also { mb.get(it) }, Charsets.ISO_8859_1) == "vide"
                                        }
                                    }
                                }
                            }
                        }
                        if (id >= 0) tracks[id] = tracks[id]?.also { it.timescale = info.timescale; it.isVideo = info.isVideo } ?: info
                    }
                    "mvex" -> children(body) { t, b ->
                        if (t == "trex") {
                            b.position(b.position() + 4)
                            val id = b.int
                            b.int // default_sample_description_index
                            val dur = b.int.toLong() and 0xFFFFFFFFL
                            tracks.getOrPut(id) { TrackInfo() }.defaultDuration = dur
                        }
                    }
                }
            }
        }

        private inline fun parseMoof(
            moof: ByteBuffer,
            tracks: Map<Int, TrackInfo>,
            running: HashMap<Int, Long>,
            endTime: HashMap<Int, Long>,
            onFragment: (trackId: Int, startTime: Long) -> Unit,
        ) {
            children(moof) { type, traf ->
                if (type != "traf") return@children
                var trackId = -1
                var defaultDuration = -1L
                var decodeTime = -1L
                var total = 0L
                children(traf) { t, b ->
                    when (t) {
                        "tfhd" -> {
                            val flags = b.int and 0xFFFFFF
                            trackId = b.int
                            if (flags and 0x01 != 0) b.long
                            if (flags and 0x02 != 0) b.int
                            if (flags and 0x08 != 0) defaultDuration = b.int.toLong() and 0xFFFFFFFFL
                        }
                        "tfdt" -> {
                            val v = b.get().toInt(); b.position(b.position() + 3)
                            decodeTime = if (v == 1) b.long else b.int.toLong() and 0xFFFFFFFFL
                        }
                        "trun" -> {
                            val flags = b.int and 0xFFFFFF
                            val count = b.int.toLong() and 0xFFFFFFFFL
                            if (flags and 0x01 != 0) b.int
                            if (flags and 0x04 != 0) b.int
                            val perSampleDuration = flags and 0x100 != 0
                            val stride = (if (flags and 0x200 != 0) 4 else 0) +
                                (if (flags and 0x400 != 0) 4 else 0) + (if (flags and 0x800 != 0) 4 else 0)
                            if (perSampleDuration) {
                                for (i in 0 until count) {
                                    if (b.remaining() < 4) break
                                    total += b.int.toLong() and 0xFFFFFFFFL
                                    b.position((b.position() + stride).coerceAtMost(b.limit()))
                                }
                            } else {
                                val d = if (defaultDuration >= 0) defaultDuration else tracks[trackId]?.defaultDuration ?: 0L
                                total += d * count
                            }
                        }
                    }
                }
                if (trackId < 0) return@children
                val start = if (decodeTime >= 0) decodeTime else running[trackId] ?: 0L
                onFragment(trackId, start)
                running[trackId] = start + total
                endTime[trackId] = maxOf(endTime[trackId] ?: 0L, start + total)
            }
        }
    }
}
