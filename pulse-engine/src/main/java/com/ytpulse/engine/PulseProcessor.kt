package com.ytpulse.engine

/** Initial normalized-float PCM processor. Not connected to YouTube playback yet. */
class PulseProcessor {
    var enabled: Boolean = true
    var inputGain: Float = 1.0f
    var outputCeiling: Float = 0.98f

    fun isReady(): Boolean = true

    /** Applies input gain and a safety ceiling to mono or interleaved PCM samples. */
    fun process(samples: FloatArray): FloatArray {
        if (!enabled) return samples
        val gain = inputGain.coerceIn(0.0f, 4.0f)
        val ceiling = outputCeiling.coerceIn(0.1f, 1.0f)
        for (i in samples.indices) {
            samples[i] = (samples[i] * gain).coerceIn(-ceiling, ceiling)
        }
        return samples
    }

    fun reset() {
        inputGain = 1.0f
        outputCeiling = 0.98f
        enabled = true
    }
}
