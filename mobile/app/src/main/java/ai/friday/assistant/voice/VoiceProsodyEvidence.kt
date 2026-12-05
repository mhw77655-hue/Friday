package ai.friday.assistant.voice

import kotlin.math.sqrt

/** Ephemeral acoustic measurements from one local utterance; not emotion or speaker identification. */
data class VoiceProsodyEvidence(
    val capturedAtMs: Long,
    val durationMs: Long,
    val sampleRateHz: Int,
    val rms: Double,
    val peak: Double,
    val voicedFraction: Double,
    val pauseFraction: Double,
    val medianPitchHz: Double?,
    val pitchInterquartileRangeHz: Double?
) {
    init {
        require(capturedAtMs > 0L && durationMs > 0L && sampleRateHz > 0)
        require(rms.isFinite() && rms in 0.0..1.0)
        require(peak.isFinite() && peak in 0.0..1.0)
        require(voicedFraction.isFinite() && voicedFraction in 0.0..1.0)
        require(pauseFraction.isFinite() && pauseFraction in 0.0..1.0)
        require(medianPitchHz == null || (medianPitchHz.isFinite() && medianPitchHz in 50.0..500.0))
        require(pitchInterquartileRangeHz == null ||
            (pitchInterquartileRangeHz.isFinite() && pitchInterquartileRangeHz in 0.0..500.0))
    }
}

/** Bounded PCM16 feature extraction; raw samples are not retained by the result. */
object VoiceProsodyExtractor {
    fun extract(
        samples: ShortArray,
        sampleRateHz: Int = 16_000,
        capturedAtMs: Long = System.currentTimeMillis()
    ): VoiceProsodyEvidence? {
        if (sampleRateHz !in 8_000..48_000 || samples.size < sampleRateHz / 10 || capturedAtMs <= 0L) return null
        val stride = if (sampleRateHz >= 16_000) 2 else 1
        val analysisRate = sampleRateHz / stride
        val pcm = DoubleArray((samples.size + stride - 1) / stride) { index ->
            samples[(index * stride).coerceAtMost(samples.lastIndex)] / 32768.0
        }
        if (pcm.isEmpty()) return null

        var squareSum = 0.0
        var peak = 0.0
        for (value in pcm) {
            squareSum += value * value
            peak = maxOf(peak, kotlin.math.abs(value))
        }
        val rms = sqrt(squareSum / pcm.size)
        if (rms < 0.001) return null

        val frameSize = (analysisRate * 0.030).toInt().coerceAtLeast(120)
        val frameCount = pcm.size / frameSize
        if (frameCount < 3) return null
        val frameRms = DoubleArray(frameCount)
        var maxFrameRms = 0.0
        for (frame in 0 until frameCount) {
            val start = frame * frameSize
            var energy = 0.0
            for (i in 0 until frameSize) {
                val value = pcm[start + i]
                energy += value * value
            }
            frameRms[frame] = sqrt(energy / frameSize)
            maxFrameRms = maxOf(maxFrameRms, frameRms[frame])
        }

        val activeThreshold = maxOf(0.0025, maxFrameRms * 0.18)
        var activeFrames = 0
        var pauseFrames = 0
        val pitches = ArrayList<Double>(frameCount)
        for (frame in 0 until frameCount) {
            if (frameRms[frame] < activeThreshold) {
                pauseFrames++
                continue
            }
            activeFrames++
            estimatePitch(pcm, frame * frameSize, frameSize, analysisRate)?.let(pitches::add)
        }

        val sortedPitch = pitches.sorted()
        val median = sortedPitch.takeIf { it.size >= 3 }?.let { percentile(it, 0.50) }
        val iqr = sortedPitch.takeIf { it.size >= 3 }?.let { percentile(it, 0.75) - percentile(it, 0.25) }
        return VoiceProsodyEvidence(
            capturedAtMs = capturedAtMs,
            durationMs = samples.size.toLong() * 1_000L / sampleRateHz,
            sampleRateHz = sampleRateHz,
            rms = rms.coerceIn(0.0, 1.0),
            peak = peak.coerceIn(0.0, 1.0),
            voicedFraction = if (activeFrames == 0) 0.0 else (sortedPitch.size.toDouble() / activeFrames).coerceIn(0.0, 1.0),
            pauseFraction = (pauseFrames.toDouble() / frameCount).coerceIn(0.0, 1.0),
            medianPitchHz = median,
            pitchInterquartileRangeHz = iqr
        )
    }

    private fun estimatePitch(pcm: DoubleArray, start: Int, frameSize: Int, sampleRateHz: Int): Double? {
        if (start < 0 || start + frameSize > pcm.size) return null
        val minimumLag = (sampleRateHz / 350.0).toInt().coerceAtLeast(1)
        val maximumLag = (sampleRateHz / 70.0).toInt().coerceAtMost(frameSize / 2)
        if (maximumLag <= minimumLag) return null
        var mean = 0.0
        for (i in 0 until frameSize) mean += pcm[start + i]
        mean /= frameSize

        var bestLag = -1
        var bestCorrelation = 0.0
        for (lag in minimumLag..maximumLag) {
            var cross = 0.0
            var leftEnergy = 0.0
            var rightEnergy = 0.0
            val count = frameSize - lag
            for (i in 0 until count) {
                val left = pcm[start + i] - mean
                val right = pcm[start + i + lag] - mean
                cross += left * right
                leftEnergy += left * left
                rightEnergy += right * right
            }
            val denominator = sqrt(leftEnergy * rightEnergy)
            val correlation = if (denominator <= 1e-12) 0.0 else cross / denominator
            if (correlation > bestCorrelation) {
                bestCorrelation = correlation
                bestLag = lag
            }
        }
        if (bestLag < 0 || bestCorrelation < 0.45) return null
        return (sampleRateHz.toDouble() / bestLag).takeIf { it in 50.0..500.0 }
    }

    private fun percentile(sorted: List<Double>, quantile: Double): Double {
        val index = ((sorted.size - 1) * quantile).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }
}
