package io.github.vrivrixd.phonon

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseFilterTest {
    private val ms = AudioPipeline.SAMPLE_RATE / 1000

    // Speech, a gap, speech. Cut into pieces the way the model delivers audio.
    private fun render(mode: PauseLength, gapMs: Int): FloatArray {
        val input = FloatArray(200 * ms) { 0.5f } + FloatArray(gapMs * ms) + FloatArray(200 * ms) { 0.5f }
        val filter = PauseFilter(mode)
        var out = FloatArray(0)
        for (start in input.indices step 1913) out += filter.process(input.copyOfRange(start, minOf(start + 1913, input.size)))
        return out + filter.finish()
    }

    private fun speech(pcm: FloatArray) = pcm.count { it == 0.5f }

    @Test fun defaultChangesNothing() {
        assertEquals(1000 * ms, render(PauseLength.DEFAULT, 600).size)
    }

    @Test fun shorterCutsALongGapAndKeepsAllSpeech() {
        val out = render(PauseLength.SHORTER, 600)
        assertEquals((400 + 100 + 20) * ms, out.size)
        assertEquals(400 * ms, speech(out))
    }

    @Test fun longerStretchesALongGapAndKeepsAllSpeech() {
        val out = render(PauseLength.LONGER, 600)
        assertEquals((400 + 600 + 120) * ms, out.size)
        assertEquals(400 * ms, speech(out))
    }

    @Test fun shortGapsInsideWordsAreLeftAlone() {
        for (mode in PauseLength.entries) assertEquals(460 * ms, render(mode, 60).size)
    }

    @Test fun theBoostRaisesQuietSoundAndNeverClips() {
        assertEquals(0.3f, AudioPipeline.boosted(0.2f), 1e-6f)
        assertEquals(-0.3f, AudioPipeline.boosted(-0.2f), 1e-6f)
        assertTrue(AudioPipeline.boosted(1f) < 0.95f)
        assertTrue(AudioPipeline.boosted(0.9f) < AudioPipeline.boosted(1f))
        assertArrayEquals(floatArrayOf(0f), floatArrayOf(AudioPipeline.boosted(0f)), 0f)
    }
}
