package com.ytpulse.engine

/**
 * Real-time friendly float-PCM processor for YT PULSE.
 *
 * Processing order: input gain -> linked stereo compressor -> low-shelf bass
 * -> 10-band peaking EQ -> output safety ceiling.
 *
 * This DSP core is independent of the YouTube playback hook. It must not be
 * described as active in YouTube until the player PCM path calls [process].
 */
class PulseProcessor {
    companion object {
        val BAND_FREQUENCIES_HZ = floatArrayOf(
            31.5f, 63f, 125f, 250f, 500f, 1_000f, 2_000f, 4_000f, 8_000f, 16_000f
        )
        private const val BASS_FREQUENCY_HZ = 85f
        private const val EQ_Q = 1.0f
    }

    var enabled: Boolean = true
    var inputGain: Float = 1.0f
    var outputCeiling: Float = 0.98f
    var bassGainDb: Float = 0.0f
    var compressorEnabled: Boolean = true
    var compressorThresholdDb: Float = -12.0f
    var compressorRatio: Float = 3.0f
    var compressorAttackMs: Float = 10.0f
    var compressorReleaseMs: Float = 120.0f
    var makeupGainDb: Float = 0.0f

    /** Ten peaking-EQ gains, in dB, from 31.5 Hz through 16 kHz. */
    val equalizerGainsDb = FloatArray(BAND_FREQUENCIES_HZ.size)

    private var filters: Array<Array<Biquad>> = emptyArray()
    private var configuredChannels = 0
    private var configuredSampleRate = 0
    private var configuredSignature = 0
    private var envelope = 0f

    fun isReady(): Boolean = true

    fun setEqualizerBand(index: Int, gainDb: Float) {
        require(index in equalizerGainsDb.indices) { "EQ band index out of range: $index" }
        equalizerGainsDb[index] = gainDb.coerceIn(-12f, 12f)
    }

    /**
     * Processes mono or interleaved PCM in place and returns the same array.
     * [channelCount] is normally 1 or 2; [sampleRate] must match the source PCM.
     */
    @JvmOverloads
    fun process(
        samples: FloatArray,
        sampleRate: Int = 48_000,
        channelCount: Int = 2,
    ): FloatArray {
        if (!enabled || samples.isEmpty()) return samples
        require(sampleRate >= 8_000) { "Unsupported PCM sample rate: $sampleRate" }
        require(channelCount in 1..8) { "Unsupported channel count: $channelCount" }
        require(samples.size % channelCount == 0) {
            "PCM sample count must be divisible by channel count"
        }

        configureFilters(sampleRate, channelCount)

        val gain = inputGain.coerceIn(0f, 4f)
        val ceiling = outputCeiling.coerceIn(0.1f, 1f)
        val makeup = dbToLinear(makeupGainDb.coerceIn(-12f, 12f))
        val threshold = dbToLinear(compressorThresholdDb.coerceIn(-48f, 0f))
        val ratio = compressorRatio.coerceIn(1f, 12f)
        val attack = smoothingCoefficient(compressorAttackMs.coerceIn(1f, 100f), sampleRate)
        val release = smoothingCoefficient(compressorReleaseMs.coerceIn(10f, 1_000f), sampleRate)

        var frame = 0
        while (frame < samples.size) {
            var peak = 0f
            for (channel in 0 until channelCount) {
                val value = kotlin.math.abs(samples[frame + channel] * gain)
                if (value > peak) peak = value
            }

            val coefficient = if (peak > envelope) attack else release
            envelope = coefficient * envelope + (1f - coefficient) * peak

            var compressorGain = 1f
            if (compressorEnabled && envelope > threshold && envelope > 0f) {
                val compressedLevel = threshold *
                    Math.pow((envelope / threshold).toDouble(), (1f / ratio).toDouble()).toFloat()
                compressorGain = (compressedLevel / envelope) * makeup
            } else if (compressorEnabled) {
                compressorGain = makeup
            } else {
                compressorGain = makeup
            }

            for (channel in 0 until channelCount) {
                var value = samples[frame + channel] * gain * compressorGain
                val channelFilters = filters[channel]
                for (filter in channelFilters) value = filter.process(value)
                samples[frame + channel] = softClip(value, ceiling)
            }
            frame += channelCount
        }
        return samples
    }

    fun reset() {
        enabled = true
        inputGain = 1f
        outputCeiling = 0.98f
        bassGainDb = 0f
        compressorEnabled = true
        compressorThresholdDb = -12f
        compressorRatio = 3f
        compressorAttackMs = 10f
        compressorReleaseMs = 120f
        makeupGainDb = 0f
        equalizerGainsDb.fill(0f)
        envelope = 0f
        configuredSignature = 0
        filters = emptyArray()
        configuredChannels = 0
        configuredSampleRate = 0
    }

    private fun configureFilters(sampleRate: Int, channelCount: Int) {
        var signature = bassGainDb.toBits()
        signature = 31 * signature + equalizerGainsDb.contentHashCode()
        if (sampleRate == configuredSampleRate &&
            channelCount == configuredChannels &&
            signature == configuredSignature
        ) return

        filters = Array(channelCount) { Array(BAND_FREQUENCIES_HZ.size + 1) { Biquad() } }
        for (channel in 0 until channelCount) {
            filters[channel][0].setLowShelf(
                sampleRate,
                BASS_FREQUENCY_HZ,
                bassGainDb.coerceIn(-12f, 12f),
            )
            for (band in BAND_FREQUENCIES_HZ.indices) {
                filters[channel][band + 1].setPeaking(
                    sampleRate,
                    BAND_FREQUENCIES_HZ[band],
                    EQ_Q,
                    equalizerGainsDb[band].coerceIn(-12f, 12f),
                )
            }
        }
        configuredSampleRate = sampleRate
        configuredChannels = channelCount
        configuredSignature = signature
    }

    private fun smoothingCoefficient(milliseconds: Float, sampleRate: Int): Float =
        kotlin.math.exp(-1f / (sampleRate * milliseconds / 1_000f))

    private fun dbToLinear(db: Float): Float =
        Math.pow(10.0, (db / 20f).toDouble()).toFloat()

    /** Smooth peak control: leaves normal levels untouched and rounds only peaks above the knee. */
    private fun softClip(sample: Float, ceiling: Float): Float {
        val magnitude = kotlin.math.abs(sample)
        val knee = ceiling * 0.85f
        if (magnitude <= knee) return sample
        val headroom = ceiling - knee
        val shaped = knee + headroom * kotlin.math.tanh((magnitude - knee) / headroom)
        return kotlin.math.sign(sample) * shaped
    }

    /** Direct Form II Transposed biquad; one instance is maintained per channel. */
    private class Biquad {
        private var b0 = 1f
        private var b1 = 0f
        private var b2 = 0f
        private var a1 = 0f
        private var a2 = 0f
        private var z1 = 0f
        private var z2 = 0f

        fun setPeaking(sampleRate: Int, frequency: Float, q: Float, gainDb: Float) {
            if (kotlin.math.abs(gainDb) < 0.001f || frequency >= sampleRate * 0.49f) {
                setIdentity()
                return
            }
            val a = Math.pow(10.0, (gainDb / 40f).toDouble()).toFloat()
            val omega = (2.0 * Math.PI * frequency / sampleRate).toFloat()
            val cosine = kotlin.math.cos(omega)
            val alpha = kotlin.math.sin(omega) / (2f * q)
            normalize(
                1f + alpha * a,
                -2f * cosine,
                1f - alpha * a,
                1f + alpha / a,
                -2f * cosine,
                1f - alpha / a,
            )
        }

        fun setLowShelf(sampleRate: Int, frequency: Float, gainDb: Float) {
            if (kotlin.math.abs(gainDb) < 0.001f || frequency >= sampleRate * 0.49f) {
                setIdentity()
                return
            }
            val a = Math.pow(10.0, (gainDb / 40f).toDouble()).toFloat()
            val omega = (2.0 * Math.PI * frequency / sampleRate).toFloat()
            val cosine = kotlin.math.cos(omega)
            val sine = kotlin.math.sin(omega)
            val alpha = sine / 2f * kotlin.math.sqrt(2f)
            val beta = 2f * kotlin.math.sqrt(a) * alpha
            normalize(
                a * ((a + 1f) - (a - 1f) * cosine + beta),
                2f * a * ((a - 1f) - (a + 1f) * cosine),
                a * ((a + 1f) - (a - 1f) * cosine - beta),
                (a + 1f) + (a - 1f) * cosine + beta,
                -2f * ((a - 1f) + (a + 1f) * cosine),
                (a + 1f) + (a - 1f) * cosine - beta,
            )
        }

        private fun normalize(nb0: Float, nb1: Float, nb2: Float, na0: Float, na1: Float, na2: Float) {
            if (na0 == 0f) {
                setIdentity()
                return
            }
            b0 = nb0 / na0
            b1 = nb1 / na0
            b2 = nb2 / na0
            a1 = na1 / na0
            a2 = na2 / na0
            z1 = 0f
            z2 = 0f
        }

        private fun setIdentity() {
            b0 = 1f; b1 = 0f; b2 = 0f; a1 = 0f; a2 = 0f
            z1 = 0f; z2 = 0f
        }

        fun process(input: Float): Float {
            val output = b0 * input + z1
            z1 = b1 * input - a1 * output + z2
            z2 = b2 * input - a2 * output
            return output
        }
    }
}
