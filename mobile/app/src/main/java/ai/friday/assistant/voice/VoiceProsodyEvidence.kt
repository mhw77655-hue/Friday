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

        // YIN cumulative-mean normalized difference: choose the first credible
        // periodicity minimum rather than the largest autocorrelation peak.
        // The latter can prefer a later subharmonic and halve the estimated F0.
        val difference = DoubleArray(maximumLag + 1)
        for (lag in 1..maximumLag) {
            var sum = 0.0
            val count = frameSize - lag
            for (i in 0 until count) {
                val delta = (pcm[start + i] - mean) - (pcm[start + i + lag] - mean)
                sum += delta * delta
            }
            difference[lag] = sum
        }

        val normalized = DoubleArray(maximumLag + 1)
        var cumulative = 0.0
        for (lag in 1..maximumLag) {
            cumulative += difference[lag]
            normalized[lag] = if (cumulative <= 1e-12) 1.0
            else difference[lag] * lag / cumulative
        }

        var selectedLag = -1
        for (lag in minimumLag..maximumLag) {
            if (normalized[lag] < 0.20) {
                selectedLag = lag
                while (selectedLag < maximumLag &&
                    normalized[selectedLag + 1] < normalized[selectedLag]
                ) {
                    selectedLag++
                }
                break
            }
        }
        if (selectedLag < 0) {
            selectedLag = (minimumLag..maximumLag).minByOrNull { normalized[it] } ?: return null
        }
        if (normalized[selectedLag] > 0.35) return null

        // Parabolic interpolation around the selected minimum reduces integer-lag bias.
        val left = normalized.getOrNull(selectedLag - 1) ?: normalized[selectedLag]
        val center = normalized[selectedLag]
        val right = normalized.getOrNull(selectedLag + 1) ?: center
        val denominator = left - 2.0 * center + right
        val correction = if (kotlin.math.abs(denominator) < 1e-9) 0.0
        else (0.5 * (left - right) / denominator).coerceIn(-0.5, 0.5)
        val refinedLag = selectedLag + correction
        return (sampleRateHz.toDouble() / refinedLag).takeIf { it in 50.0..500.0 }
    }

    private fun percentile(sorted: List<Double>, quantile: Double): Double {
        val index = ((sorted.size - 1) * quantile).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }
}
