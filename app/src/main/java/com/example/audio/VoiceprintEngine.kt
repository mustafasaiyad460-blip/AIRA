package com.example.audio

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
enum class VoiceLockStrictness(val threshold: Float, val label: String) {
    BALANCED(0.62f, "Balanced"),
    STRICT(0.72f, "Strict")
}

@Serializable
data class VoiceProfile(
    val mfccMean: List<Float>,
    val mfccStd: List<Float>,
    val meanLogPitch: Float,
    val pitchStd: Float,
    val enrolledFrames: Int,
    val calibratedThreshold: Float? = null,
    val strictness: VoiceLockStrictness = VoiceLockStrictness.BALANCED,
    val enabled: Boolean = true,
    val requireStartConfirmation: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

enum class VoiceGateMode {
    UNPROTECTED,
    AWAITING_CONFIRMATION,
    OWNER_CONFIRMED,
    FILTERING_AMBIENT,
    BLOCKED_OTHER_SPEAKER
}

data class VoiceGateSnapshot(
    val hasProfile: Boolean = false,
    val lockEnabled: Boolean = false,
    val mode: VoiceGateMode = VoiceGateMode.UNPROTECTED,
    val isConfirmedThisSession: Boolean = false,
    val lastScore: Float = 0f,
    val blockedSpeechBursts: Int = 0
)

sealed interface VoiceGateDecision {
    data class ForwardAudio(
        val chunks: List<ByteArray>,
        val justConfirmedOwner: Boolean
    ) : VoiceGateDecision

    data class FlushTurnSilence(val silenceChunks: List<ByteArray>) : VoiceGateDecision
    data object DropChunk : VoiceGateDecision
}

data class FrameFeatures(
    val mfcc: FloatArray,
    val logPitch: Float,
    val rms: Float,
    val harmonicity: Float
)

data class MatchResult(
    val matched: Boolean,
    val score: Float,
    val mfccCosine: Float,
    val zScoreSimilarity: Float,
    val pitchAgreement: Float
)

/**
 * Pure-Kotlin on-device DSP speaker verification & crowd noise rejection engine.
 * Uses channel-invariant L2-normalized formant MFCCs (C2..C13 emphasized, C1 heavily attenuated),
 * exact Pearson autocorrelation pitch F0 with strict pitch-ratio gating, and self-calibrated
 * thresholds so only the enrolled owner's voice passes while nearby speakers & ambient chatter
 * are reliably blocked.
 */
object VoiceprintEngine {
    const val SAMPLE_RATE = 16_000
    private const val FFT_SIZE = 512
    private const val FRAME_SIZE = 400 // 25ms at 16kHz
    private const val FRAME_HOP = 200  // 12.5ms
    private const val NUM_MEL_FILTERS = 22
    const val NUM_MFCC = 13 // C1..C13

    private val hammingWindow = FloatArray(FRAME_SIZE) { n ->
        (0.54 - 0.46 * cos(2.0 * PI * n / (FRAME_SIZE - 1))).toFloat()
    }

    private val cosLut = FloatArray(FFT_SIZE / 2) { k ->
        cos(-2.0 * PI * k / FFT_SIZE).toFloat()
    }
    private val sinLut = FloatArray(FFT_SIZE / 2) { k ->
        sin(-2.0 * PI * k / FFT_SIZE).toFloat()
    }

    private val melFilterBank: Array<FloatArray> by lazy { buildMelFilterBank() }
    private val dctMatrix: Array<FloatArray> by lazy { buildDctMatrix() }

    private fun hzToMel(hz: Double): Double = 2595.0 * log10(1.0 + hz / 700.0)
    private fun melToHz(mel: Double): Double = 700.0 * (Math.pow(10.0, mel / 2595.0) - 1.0)

    private fun buildMelFilterBank(): Array<FloatArray> {
        val spectrumBins = FFT_SIZE / 2 + 1
        val lowMel = hzToMel(85.0)
        val highMel = hzToMel(7400.0)
        val melPoints = DoubleArray(NUM_MEL_FILTERS + 2) { i ->
            lowMel + i * (highMel - lowMel) / (NUM_MEL_FILTERS + 1)
        }
        val binIndices = IntArray(NUM_MEL_FILTERS + 2) { i ->
            val hz = melToHz(melPoints[i])
            ((FFT_SIZE + 1) * hz / SAMPLE_RATE).toInt().coerceIn(0, spectrumBins - 1)
        }

        return Array(NUM_MEL_FILTERS) { m ->
            val filter = FloatArray(spectrumBins)
            val left = binIndices[m]
            val center = binIndices[m + 1].coerceAtLeast(left + 1)
            val right = binIndices[m + 2].coerceAtLeast(center + 1)
            for (k in left until center) {
                filter[k] = (k - left).toFloat() / (center - left).toFloat()
            }
            for (k in center..min(right, spectrumBins - 1)) {
                filter[k] = if (right == center) 1f else (right - k).toFloat() / (right - center).toFloat()
            }
            filter
        }
    }

    private fun buildDctMatrix(): Array<FloatArray> {
        return Array(NUM_MFCC) { idx ->
            val c = idx + 1
            FloatArray(NUM_MEL_FILTERS) { m ->
                cos(PI * c * (m + 0.5) / NUM_MEL_FILTERS).toFloat()
            }
        }
    }

    fun extractVoicedFrames(
        pcmBytes: ByteArray,
        minEnergyThreshold: Float = 0.008f
    ): List<FrameFeatures> {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount < FRAME_SIZE) return emptyList()

        val samples = FloatArray(sampleCount) { i ->
            val lo = pcmBytes[i * 2].toInt() and 0xFF
            val hi = pcmBytes[i * 2 + 1].toInt()
            ((hi shl 8) or lo).toShort().toFloat() / 32768f
        }

        // Remove DC offset to keep autocorrelation and spectrum clean
        var mean = 0.0
        for (s in samples) mean += s
        val dc = (mean / sampleCount).toFloat()
        for (i in 0 until sampleCount) {
            samples[i] -= dc
        }

        // Pre-emphasis for crisp vocal-tract formants
        val emphasized = FloatArray(sampleCount)
        emphasized[0] = samples[0]
        for (i in 1 until sampleCount) {
            emphasized[i] = samples[i] - 0.95f * samples[i - 1]
        }

        val frames = mutableListOf<FrameFeatures>()
        var offset = 0
        while (offset + FRAME_SIZE <= sampleCount) {
            val rms = computeRms(samples, offset, FRAME_SIZE)
            if (rms >= minEnergyThreshold) {
                val zcr = computeZcr(samples, offset, FRAME_SIZE)
                val (f0Hz, harmonicity) = estimatePitchAndHarmonicity(samples, offset, FRAME_SIZE)
                // Require clearly harmonic periodic speech so fan/TV/distant crowd noise is discarded early
                if (harmonicity >= 0.34f && zcr < 0.38f && f0Hz in 65f..390f) {
                    val rawMfcc = computeMfcc(emphasized, offset)
                    val shapeVector = normalizeFormantShape(rawMfcc)
                    frames += FrameFeatures(
                        mfcc = shapeVector,
                        logPitch = ln(f0Hz),
                        rms = rms,
                        harmonicity = harmonicity
                    )
                }
            }
            offset += FRAME_HOP
        }
        return frames
    }

    private fun normalizeFormantShape(rawMfcc: FloatArray): FloatArray {
        // Heavily attenuate C1 (mic distance / room bass tilt) so C2..C13 carry true vocal-tract identity
        val out = FloatArray(NUM_MFCC)
        var sumSq = 0f
        for (c in 0 until NUM_MFCC) {
            val weight = if (c == 0) 0.15f else 1.0f
            val v = rawMfcc[c] * weight
            out[c] = v
            sumSq += v * v
        }
        val norm = sqrt(sumSq).coerceAtLeast(1e-5f)
        for (c in 0 until NUM_MFCC) {
            out[c] /= norm
        }
        return out
    }

    private fun computeRms(samples: FloatArray, offset: Int, len: Int): Float {
        var sum = 0.0
        for (i in 0 until len) {
            val s = samples[offset + i]
            sum += s * s
        }
        return sqrt(sum / len).toFloat()
    }

    private fun computeZcr(samples: FloatArray, offset: Int, len: Int): Float {
        var crossings = 0
        var prev = samples[offset] >= 0f
        for (i in 1 until len) {
            val curr = samples[offset + i] >= 0f
            if (curr != prev) crossings++
            prev = curr
        }
        return crossings.toFloat() / len.toFloat()
    }

    private fun estimatePitchAndHarmonicity(
        samples: FloatArray,
        offset: Int,
        len: Int
    ): Pair<Float, Float> {
        var bestLag = 0
        var bestNormCorr = 0f
        val maxLag = min(246, len - 32) // 65Hz .. 390Hz (lags 41..246)
        for (lag in 41..maxLag) {
            var cross = 0.0
            var energyHead = 0.0
            var energyTail = 0.0
            val overlap = len - lag
            for (i in 0 until overlap) {
                val a = samples[offset + i]
                val b = samples[offset + i + lag]
                cross += a * b
                energyHead += a * a
                energyTail += b * b
            }
            val denom = sqrt(energyHead * energyTail)
            if (denom > 1e-8) {
                val normCorr = (cross / denom).toFloat()
                if (normCorr > bestNormCorr) {
                    bestNormCorr = normCorr
                    bestLag = lag
                }
            }
        }

        val f0 = if (bestLag > 0) SAMPLE_RATE.toFloat() / bestLag.toFloat() else 0f
        return f0 to bestNormCorr.coerceIn(0f, 1f)
    }

    private fun computeMfcc(emphasized: FloatArray, offset: Int): FloatArray {
        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        for (i in 0 until FRAME_SIZE) {
            real[i] = emphasized[offset + i] * hammingWindow[i]
        }

        fftInPlace(real, imag)

        val spectrumBins = FFT_SIZE / 2 + 1
        val powerSpec = FloatArray(spectrumBins) { k ->
            val r = real[k]
            val im = imag[k]
            (r * r + im * im) / FFT_SIZE
        }

        val logMel = FloatArray(NUM_MEL_FILTERS) { m ->
            val filter = melFilterBank[m]
            var energy = 1e-7
            for (k in 0 until spectrumBins) {
                val w = filter[k]
                if (w > 0f) {
                    energy += powerSpec[k] * w
                }
            }
            ln(energy).toFloat()
        }

        return FloatArray(NUM_MFCC) { c ->
            val row = dctMatrix[c]
            var sum = 0f
            for (m in 0 until NUM_MEL_FILTERS) {
                sum += row[m] * logMel[m]
            }
            sum
        }
    }

    private fun fftInPlace(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                val ti = imag[i]
                real[i] = real[j]
                imag[i] = imag[j]
                real[j] = tr
                imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val half = len shr 1
            val step = FFT_SIZE / len
            for (start in 0 until n step len) {
                var lutIdx = 0
                for (k in 0 until half) {
                    val wr = cosLut[lutIdx]
                    val wi = sinLut[lutIdx]
                    val evenIdx = start + k
                    val oddIdx = evenIdx + half
                    val oddR = real[oddIdx]
                    val oddI = imag[oddIdx]
                    val tr = wr * oddR - wi * oddI
                    val ti = wr * oddI + wi * oddR
                    real[oddIdx] = real[evenIdx] - tr
                    imag[oddIdx] = imag[evenIdx] - ti
                    real[evenIdx] = real[evenIdx] + tr
                    imag[evenIdx] = imag[evenIdx] + ti
                    lutIdx += step
                }
            }
            len = len shl 1
        }
    }

    fun buildProfile(
        frames: List<FrameFeatures>,
        strictness: VoiceLockStrictness = VoiceLockStrictness.BALANCED
    ): VoiceProfile? {
        if (frames.size < 30) return null

        val baseProfile = buildRawProfile(frames, strictness, calibratedThreshold = null)

        // Leave-one-third-out self-calibration with tighter floor so strangers don't slip through
        val calibrated = if (frames.size >= 60) {
            val third = frames.size / 3
            val splits = listOf(
                frames.subList(0, third),
                frames.subList(third, third * 2),
                frames.subList(third * 2, frames.size)
            )
            val selfScores = splits.mapIndexedNotNull { idx, heldOut ->
                val train = splits.filterIndexed { i, _ -> i != idx }.flatten()
                val subProfile = buildRawProfile(train, strictness, null)
                if (heldOut.size >= 8) scoreFramesAgainstProfile(heldOut, subProfile).score else null
            }
            val minSelf = selfScores.minOrNull()
            if (minSelf != null) {
                (minSelf - 0.08f).coerceIn(0.58f, 0.78f)
            } else {
                strictness.threshold
            }
        } else {
            strictness.threshold
        }

        return baseProfile.copy(calibratedThreshold = calibrated)
    }

    private fun buildRawProfile(
        frames: List<FrameFeatures>,
        strictness: VoiceLockStrictness,
        calibratedThreshold: Float?
    ): VoiceProfile {
        val n = frames.size.toFloat()
        val meanMfcc = FloatArray(NUM_MFCC)
        var meanLogPitch = 0f
        for (f in frames) {
            for (c in 0 until NUM_MFCC) {
                meanMfcc[c] += f.mfcc[c]
            }
            meanLogPitch += f.logPitch
        }
        for (c in 0 until NUM_MFCC) {
            meanMfcc[c] /= n
        }
        meanLogPitch /= n

        val varMfcc = FloatArray(NUM_MFCC)
        var varPitch = 0f
        for (f in frames) {
            for (c in 0 until NUM_MFCC) {
                val d = f.mfcc[c] - meanMfcc[c]
                varMfcc[c] += d * d
            }
            val dp = f.logPitch - meanLogPitch
            varPitch += dp * dp
        }

        val stdMfcc = List(NUM_MFCC) { c ->
            sqrt(varMfcc[c] / n).coerceAtLeast(0.06f)
        }
        val pitchStd = sqrt(varPitch / n).coerceAtLeast(0.14f)

        return VoiceProfile(
            mfccMean = meanMfcc.toList(),
            mfccStd = stdMfcc,
            meanLogPitch = meanLogPitch,
            pitchStd = pitchStd,
            enrolledFrames = frames.size,
            calibratedThreshold = calibratedThreshold,
            strictness = strictness,
            enabled = true,
            requireStartConfirmation = true,
            createdAt = System.currentTimeMillis()
        )
    }

    fun effectiveThreshold(profile: VoiceProfile): Float {
        val rawBase = profile.calibratedThreshold ?: VoiceLockStrictness.BALANCED.threshold
        // Upgrade older loose profiles (saved with threshold < 0.58) automatically without forcing re-record
        val base = rawBase.coerceAtLeast(VoiceLockStrictness.BALANCED.threshold - 0.04f)
        return when (profile.strictness) {
            VoiceLockStrictness.BALANCED -> base.coerceIn(0.58f, 0.78f)
            VoiceLockStrictness.STRICT -> (base + 0.09f).coerceIn(0.68f, 0.86f)
        }
    }

    fun scoreFramesAgainstProfile(
        frames: List<FrameFeatures>,
        profile: VoiceProfile
    ): MatchResult {
        if (frames.isEmpty() || profile.mfccMean.size != NUM_MFCC || profile.mfccStd.size != NUM_MFCC) {
            return MatchResult(false, 0f, 0f, 0f, 0f)
        }

        val avgMfcc = FloatArray(NUM_MFCC)
        var avgLogPitch = 0f
        for (f in frames) {
            for (c in 0 until NUM_MFCC) {
                avgMfcc[c] += f.mfcc[c]
            }
            avgLogPitch += f.logPitch
        }
        val count = frames.size.toFloat()
        for (c in 0 until NUM_MFCC) {
            avgMfcc[c] /= count
        }
        avgLogPitch /= count

        var dot = 0f
        var normA = 0f
        var normB = 0f
        var zDistSqSum = 0f

        for (c in 0 until NUM_MFCC) {
            val a = avgMfcc[c]
            val b = profile.mfccMean[c]
            val s = profile.mfccStd[c].coerceAtLeast(0.06f)
            dot += a * b
            normA += a * a
            normB += b * b
            val z = (a - b) / s
            zDistSqSum += min(5.5f, z * z)
        }

        val rawCosine = if (normA > 1e-6f && normB > 1e-6f) {
            (dot / sqrt(normA * normB)).coerceIn(-1f, 1f)
        } else {
            0f
        }
        // Sharpen cosine range (0.50..1.0) so two different speakers on the same mic separate cleanly
        val cosineNorm = ((rawCosine - 0.50f) / 0.50f).coerceIn(0f, 1f)

        val avgZDistSq = zDistSqSum / NUM_MFCC.toFloat()
        val zSim = exp(-0.42 * avgZDistSq.toDouble()).toFloat().coerceIn(0f, 1f)

        val pitchDiff = abs(avgLogPitch - profile.meanLogPitch)
        val pitchZ = pitchDiff / profile.pitchStd.coerceAtLeast(0.14f)
        val rawPitchAgreement = exp(-0.34 * (pitchZ * pitchZ).toDouble()).toFloat().coerceIn(0f, 1f)
        // Strongly penalize large F0 jumps (> ~28% Hz difference, e.g., male vs female / child / deep stranger)
        val pitchAgreement = if (pitchDiff > 0.25f) {
            rawPitchAgreement * 0.35f
        } else {
            rawPitchAgreement
        }

        val combinedRaw = (0.44f * cosineNorm + 0.28f * zSim + 0.28f * pitchAgreement).coerceIn(0f, 1f)
        // Prevent a stranger with very different pitch or weak formant match from slipping through
        val combined = if (pitchDiff > 0.36f || cosineNorm < 0.25f) {
            min(combinedRaw, 0.42f)
        } else {
            combinedRaw
        }
        val matched = combined >= effectiveThreshold(profile)

        return MatchResult(
            matched = matched,
            score = combined,
            mfccCosine = cosineNorm,
            zScoreSimilarity = zSim,
            pitchAgreement = pitchAgreement
        )
    }
}

/**
 * Stateful real-time streaming gate per Gemini Live session.
 * Strictly blocks ambient crowd chatter and nearby speakers, prevents pre-roll leakage,
 * prevents non-owner interruption while the assistant is replying, and flushes enough clean
 * digital silence on turn end so Gemini Live never hangs waiting for VAD end-of-speech.
 */
class RealtimeVoiceGate(
    private val profile: VoiceProfile
) {
    private val preRollQueue = ArrayDeque<ByteArray>(5)
    private val recentBurstWindow = ArrayDeque<FrameFeatures>(20)

    private var adaptiveNoiseFloor = 0.006f
    private var confirmedInSession = !profile.requireStartConfirmation
    private var gateOpen = false
    private var ownerSilenceHangoverMs = 0L
    private var unvoicedGapMs = 0L
    private var consecutiveOwnerMatchChunks = 0
    private var consecutiveNonOwnerChunks = 0
    private var lastScore = 0f
    private var blockedBursts = 0
    private var blockedHoldMs = 0L
    private var inBlockedBurst = false

    fun initialSnapshot(): VoiceGateSnapshot = VoiceGateSnapshot(
        hasProfile = true,
        lockEnabled = profile.enabled,
        mode = if (profile.requireStartConfirmation) {
            VoiceGateMode.AWAITING_CONFIRMATION
        } else {
            VoiceGateMode.FILTERING_AMBIENT
        },
        isConfirmedThisSession = confirmedInSession,
        lastScore = 0f,
        blockedSpeechBursts = 0
    )

    fun resetBurstBuffers() {
        preRollQueue.clear()
        recentBurstWindow.clear()
        gateOpen = false
        ownerSilenceHangoverMs = 0L
        unvoicedGapMs = 0L
        consecutiveOwnerMatchChunks = 0
        consecutiveNonOwnerChunks = 0
    }

    fun processChunk(
        pcmBytes: ByteArray,
        arushiCurrentlySpeaking: Boolean
    ): Pair<VoiceGateDecision, VoiceGateSnapshot> {
        val chunkDurationMs = ((pcmBytes.size / 2) * 1000L / VoiceprintEngine.SAMPLE_RATE).coerceAtLeast(20L)
        val chunkRms = computeChunkRms(pcmBytes)
        val baseSpeechThreshold = max(0.008f, adaptiveNoiseFloor * 2.4f)
        // Require stronger near-field voice while Arushi is generating/speaking so echo & nearby talkers can't barge in
        val speechThreshold = if (arushiCurrentlySpeaking) {
            max(baseSpeechThreshold * 1.45f, 0.018f)
        } else {
            baseSpeechThreshold
        }

        // Slowly adapt room noise floor on quiet frames only when Arushi is quiet
        if (chunkRms < baseSpeechThreshold * 0.85f && !arushiCurrentlySpeaking) {
            adaptiveNoiseFloor = (0.95f * adaptiveNoiseFloor + 0.05f * chunkRms).coerceIn(0.003f, 0.025f)
        }

        val voicedFrames = VoiceprintEngine.extractVoicedFrames(
            pcmBytes = pcmBytes,
            minEnergyThreshold = speechThreshold
        )

        if (voicedFrames.isEmpty()) {
            inBlockedBurst = false
            consecutiveNonOwnerChunks = 0
            consecutiveOwnerMatchChunks = 0
            unvoicedGapMs += chunkDurationMs
            if (blockedHoldMs > 0L) {
                blockedHoldMs = (blockedHoldMs - chunkDurationMs).coerceAtLeast(0L)
            }

            // Clear stale acoustic buffer & pre-roll on idle gap so prior noise never contaminates next utterance
            if (!gateOpen && unvoicedGapMs >= 160L) {
                recentBurstWindow.clear()
                preRollQueue.clear()
            }

            if (gateOpen) {
                ownerSilenceHangoverMs += chunkDurationMs
                if (ownerSilenceHangoverMs <= 280L) {
                    return VoiceGateDecision.ForwardAudio(listOf(pcmBytes), false) to currentSnapshot(
                        VoiceGateMode.OWNER_CONFIRMED
                    )
                } else {
                    // Flush ~950ms clean digital silence so Gemini Live VAD ALWAYS ends the turn and replies
                    return closeGateWithSilenceFlush(
                        chunkSize = pcmBytes.size,
                        chunkDurationMs = chunkDurationMs,
                        nextMode = if (confirmedInSession) VoiceGateMode.OWNER_CONFIRMED else VoiceGateMode.AWAITING_CONFIRMATION
                    )
                }
            }

            return VoiceGateDecision.DropChunk to currentSnapshot(idleMode())
        }

        unvoicedGapMs = 0L

        // Buffer compact pre-roll (~160ms) only from active non-blocked speech when not interrupting Arushi
        if (!gateOpen && !inBlockedBurst && !arushiCurrentlySpeaking) {
            if (preRollQueue.size >= 4) {
                preRollQueue.removeFirst()
            }
            preRollQueue.addLast(pcmBytes)
        }

        for (f in voicedFrames) {
            if (recentBurstWindow.size >= 16) {
                recentBurstWindow.removeFirst()
            }
            recentBurstWindow.addLast(f)
        }

        // Wait for at least 5 voiced frames (~60ms) before scoring
        if (recentBurstWindow.size < 5) {
            return if (gateOpen && !arushiCurrentlySpeaking) {
                ownerSilenceHangoverMs = 0L
                VoiceGateDecision.ForwardAudio(listOf(pcmBytes), false) to currentSnapshot(VoiceGateMode.OWNER_CONFIRMED)
            } else {
                VoiceGateDecision.DropChunk to currentSnapshot(idleMode())
            }
        }

        // Evaluate the latest burst directly so old owner frames never mask a second speaker talking right after
        val latestWindow = recentBurstWindow.toList()
        val match = VoiceprintEngine.scoreFramesAgainstProfile(latestWindow, profile)
        // Also check the freshest tail (~8 frames) when gate is open to catch an instant speaker switch
        val tailMatch = if (gateOpen && latestWindow.size >= 10) {
            VoiceprintEngine.scoreFramesAgainstProfile(latestWindow.takeLast(8), profile)
        } else {
            match
        }
        val activeScore = if (gateOpen) min(match.score, tailMatch.score) else match.score
        lastScore = activeScore

        val baseThreshold = VoiceprintEngine.effectiveThreshold(profile)
        val effectiveThreshold = when {
            arushiCurrentlySpeaking && !gateOpen -> (baseThreshold + 0.06f).coerceAtMost(0.88f)
            gateOpen -> (baseThreshold - 0.04f).coerceAtLeast(0.52f)
            else -> baseThreshold
        }
        val isOwner = activeScore >= effectiveThreshold

        return if (isOwner) {
            consecutiveNonOwnerChunks = 0
            consecutiveOwnerMatchChunks++

            if (!gateOpen) {
                // Require sustained owner confirmation before opening (stronger bar if Arushi is actively replying)
                val neededChunks = if (arushiCurrentlySpeaking) 4 else 2
                if (consecutiveOwnerMatchChunks < neededChunks) {
                    return VoiceGateDecision.DropChunk to currentSnapshot(idleMode())
                }

                val wasConfirmedBefore = confirmedInSession
                confirmedInSession = true
                inBlockedBurst = false
                blockedHoldMs = 0L
                ownerSilenceHangoverMs = 0L
                gateOpen = true

                val toSend = if (arushiCurrentlySpeaking) {
                    preRollQueue.clear()
                    listOf(pcmBytes)
                } else {
                    val buffered = preRollQueue.toList()
                    preRollQueue.clear()
                    if (buffered.isNotEmpty()) buffered else listOf(pcmBytes)
                }

                VoiceGateDecision.ForwardAudio(
                    chunks = toSend,
                    justConfirmedOwner = !wasConfirmedBefore
                ) to currentSnapshot(VoiceGateMode.OWNER_CONFIRMED)
            } else {
                ownerSilenceHangoverMs = 0L
                inBlockedBurst = false
                blockedHoldMs = 0L
                VoiceGateDecision.ForwardAudio(
                    chunks = listOf(pcmBytes),
                    justConfirmedOwner = false
                ) to currentSnapshot(VoiceGateMode.OWNER_CONFIRMED)
            }
        } else {
            consecutiveOwnerMatchChunks = 0
            consecutiveNonOwnerChunks++

            // While gate is open, tolerate at most 1 brief consonant dip; 2+ non-owner chunks close the gate immediately
            if (gateOpen && consecutiveNonOwnerChunks < 2) {
                return VoiceGateDecision.ForwardAudio(listOf(pcmBytes), false) to currentSnapshot(
                    VoiceGateMode.OWNER_CONFIRMED
                )
            }

            if (!inBlockedBurst) {
                inBlockedBurst = true
                blockedBursts++
            }
            blockedHoldMs = 1200L
            // Immediately purge pre-roll & burst buffer so the stranger's audio can NEVER leak into Gemini Live
            preRollQueue.clear()
            recentBurstWindow.clear()

            if (gateOpen) {
                // Owner finished (or another voice cut in) -> flush ~950ms clean silence so Gemini finishes answering the owner!
                closeGateWithSilenceFlush(
                    chunkSize = pcmBytes.size,
                    chunkDurationMs = chunkDurationMs,
                    nextMode = VoiceGateMode.BLOCKED_OTHER_SPEAKER
                )
            } else {
                VoiceGateDecision.DropChunk to currentSnapshot(VoiceGateMode.BLOCKED_OTHER_SPEAKER)
            }
        }
    }

    private fun closeGateWithSilenceFlush(
        chunkSize: Int,
        chunkDurationMs: Long,
        nextMode: VoiceGateMode
    ): Pair<VoiceGateDecision, VoiceGateSnapshot> {
        gateOpen = false
        ownerSilenceHangoverMs = 0L
        consecutiveOwnerMatchChunks = 0
        consecutiveNonOwnerChunks = 0
        preRollQueue.clear()
        recentBurstWindow.clear()
        val silenceCount = (960L / chunkDurationMs).toInt().coerceIn(10, 30)
        val silenceChunks = List(silenceCount) { ByteArray(chunkSize) }
        return VoiceGateDecision.FlushTurnSilence(silenceChunks) to currentSnapshot(nextMode)
    }

    private fun idleMode(): VoiceGateMode = when {
        blockedHoldMs > 0L -> VoiceGateMode.BLOCKED_OTHER_SPEAKER
        !confirmedInSession -> VoiceGateMode.AWAITING_CONFIRMATION
        else -> VoiceGateMode.FILTERING_AMBIENT
    }

    private fun currentSnapshot(mode: VoiceGateMode): VoiceGateSnapshot = VoiceGateSnapshot(
        hasProfile = true,
        lockEnabled = profile.enabled,
        mode = mode,
        isConfirmedThisSession = confirmedInSession,
        lastScore = lastScore,
        blockedSpeechBursts = blockedBursts
    )

    private fun computeChunkRms(pcmBytes: ByteArray): Float {
        if (pcmBytes.size < 2) return 0f
        var sumSq = 0.0
        var count = 0
        var i = 0
        while (i + 1 < pcmBytes.size) {
            val lo = pcmBytes[i].toInt() and 0xFF
            val hi = pcmBytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
            sumSq += sample * sample
            count++
            i += 2
        }
        return if (count == 0) 0f else sqrt(sumSq / count).toFloat()
    }
}
