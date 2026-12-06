package com.ytpulse.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sqrt

class PulseProcessorTest {
    @Test
    fun unitySettingsPreserveAudioBelowCeiling() {
        val samples = floatArrayOf(0.1f, -0.1f, 0.2f, -0.2f)
        val expected = samples.copyOf()

        PulseProcessor().process(samples, sampleRate = 48_000, channelCount = 2)

        assertArrayEquals(expected, samples, 0.0001f)
    }

    @Test
    fun disabledEngineLeavesPcmUntouched() {
        val processor = PulseProcessor().apply {
            enabled = false
            inputGain = 4f
            bassGainDb = 12f
            equalizerGainsDb[5] = 12f
        }
        val samples = floatArrayOf(0.2f, -0.4f, 0.6f, -0.8f)
        val expected = samples.copyOf()

        processor.process(samples, sampleRate = 48_000, channelCount = 2)

        assertArrayEquals(expected, samples, 0f)
    }

    @Test
    fun equalizerBoostChangesTargetBand() {
        val processor = PulseProcessor().apply {
            compressorEnabled = false
            equalizerGainsDb[5] = 6f // 1 kHz
        }
        val samples = FloatArray(4_800) { index ->
            (0.1 * kotlin.math.sin(2.0 * PI * 1_000.0 * index / 48_000.0)).toFloat()
        }
        val inputRms = rms(samples)

        processor.process(samples, sampleRate = 48_000, channelCount = 1)

        assertTrue("1 kHz EQ boost should raise the test tone", rms(samples) > inputRms * 1.2)
    }

    @Test
    fun compressorReducesLevelAboveThreshold() {
        val processor = PulseProcessor().apply {
            compressorEnabled = true
            compressorThresholdDb = -18f
            compressorRatio = 4f
        }
        val samples = FloatArray(4_800) { 0.8f }

        processor.process(samples, sampleRate = 48_000, channelCount = 1)

        assertTrue("Compressor should reduce a sustained hot signal", samples.last() < 0.65f)
    }

    @Test
    fun outputCeilingPreventsOverRangeSamples() {
        val processor = PulseProcessor().apply {
            compressorEnabled = false
            inputGain = 4f
            outputCeiling = 0.9f
        }
        val samples = floatArrayOf(0.5f, -0.5f)

        processor.process(samples, sampleRate = 48_000, channelCount = 2)

        assertArrayEquals(floatArrayOf(0.9f, -0.9f), samples, 0.0001f)
    }

    private fun rms(samples: FloatArray): Double {
        var sum = 0.0
        for (sample in samples) sum += sample * sample
        return sqrt(sum / samples.size)
    }
}
