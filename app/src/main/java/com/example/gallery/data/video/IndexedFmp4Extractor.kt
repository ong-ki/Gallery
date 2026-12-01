package com.example.gallery.data.video

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.IndexSeekMap
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mp4.FragmentedMp4Extractor

/** Stock fragmented-MP4 extractor, but with a real seek map/duration from [Fmp4Index]. */
@OptIn(UnstableApi::class)
class IndexedFmp4Extractor(private val index: Fmp4Index) : Extractor {
    private val delegate = FragmentedMp4Extractor()

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun init(output: ExtractorOutput) {
        delegate.init(object : ExtractorOutput {
            override fun track(id: Int, type: Int): TrackOutput = output.track(id, type)
            override fun endTracks() = output.endTracks()
            override fun seekMap(seekMap: SeekMap) {
                output.seekMap(IndexSeekMap(index.positions, index.timesUs, index.durationUs))
            }
        })
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int = delegate.read(input, seekPosition)

    override fun seek(position: Long, timeUs: Long) = delegate.seek(position, timeUs)

    override fun release() = delegate.release()

    companion object {
        fun factory(index: Fmp4Index) = ExtractorsFactory { arrayOf(IndexedFmp4Extractor(index)) }
    }
}
