package io.github.vrivrixd.phonon

import kotlin.math.abs

/** How long the quiet gaps inside speech last. */
enum class PauseLength { SHORTER, DEFAULT, LONGER }

/**
 * Shortens or lengthens the sustained quiet gaps between words and sentences, leaving the speech
 * itself alone. It looks at 5 ms frames: a gap keeps its first 100 ms, and then the rest is dropped
 * but for the last 20 ms (shorter), or 120 ms is added before speech resumes (longer). The idea
 * comes from Andre Louis's Phonon for Android (MIT).
 */
class PauseFilter(private val mode: PauseLength) {
    private val frame = FloatArray(FRAME)
    private var filled = 0
    private var heard = false
    private var quiet = 0
    private val held = ArrayDeque<FloatArray>()
    private var out = FloatArray(0)
    private var outSize = 0

    fun process(pcm: FloatArray): FloatArray {
        if (mode == PauseLength.DEFAULT) return pcm
        outSize = 0
        var at = 0
        while (at < pcm.size) {
            val n = minOf(FRAME - filled, pcm.size - at)
            System.arraycopy(pcm, at, frame, filled, n)
            filled += n
            at += n
            if (filled == FRAME) {
                filled = 0
                onFrame()
            }
        }
        return out.copyOf(outSize)
    }

    /** What is still held at the end of the utterance. */
    fun finish(): FloatArray {
        if (mode == PauseLength.DEFAULT) return FloatArray(0)
        outSize = 0
        releaseHeld()
        emit(frame, filled)
        filled = 0
        return out.copyOf(outSize)
    }

    private fun onFrame() {
        if (frame.any { abs(it) > QUIET }) {
            releaseHeld()
            if (mode == PauseLength.LONGER && quiet >= KEEP) emit(FloatArray(EXTRA), EXTRA)
            quiet = 0
            heard = true
        } else if (heard && ++quiet > KEEP && mode == PauseLength.SHORTER) {
            held.addLast(frame.copyOf())
            if (held.size > TAIL) held.removeFirst()
            return
        }
        emit(frame, FRAME)
    }

    private fun releaseHeld() {
        while (held.isNotEmpty()) emit(held.removeFirst(), FRAME)
    }

    private fun emit(pcm: FloatArray, n: Int) {
        if (outSize + n > out.size) out = out.copyOf(maxOf(out.size * 2, outSize + n))
        System.arraycopy(pcm, 0, out, outSize, n)
        outSize += n
    }

    private companion object {
        const val FRAME = AudioPipeline.SAMPLE_RATE / 200 // 5 ms
        const val QUIET = 0.003f
        const val KEEP = 20 // frames: 100 ms
        const val TAIL = 4 // frames: 20 ms
        const val EXTRA = 24 * FRAME // 120 ms
    }
}
