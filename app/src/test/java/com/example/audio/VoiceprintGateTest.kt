package com.example.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class VoiceprintGateTest {

    private fun synthesizeVoicePcm(
        f0Hz: Double,
        durationMs: Int,
        harmonicWeights: DoubleArray,
        amplitude: Double = 0.28,
        sampleRate: Int = VoiceprintEngine.SAMPLE_RATE
    ): ByteArray {
        val sampleCount = (sampleRate * durationMs) / 1000
        val buffer = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleRate.toDouble()
            var sample = 0.0
            for (h in harmonicWeights.indices) {
                sample += harmonicWeights[h] * sin(2.0 * PI * f0Hz * (h + 1) * t)
            }
            val norm = harmonicWeights.sum().coerceAtLeast(1.0)
            val pcmShort = ((sample / norm) * amplitude * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            buffer.putShort(pcmShort)
        }
        return buffer.array()
    }

    private fun chunkPcm(pcm: ByteArray, chunkBytes: Int = 1280): List<ByteArray> {
        val chunks = mutableListOf<ByteArray>()
        var offset = 0
        while (offset + chunkBytes <= pcm.size) {
            chunks += pcm.copyOfRange(offset, offset + chunkBytes)
            offset += chunkBytes
        }
        return chunks
    }

    @Test
    fun ownerMatchesAndDifferentSpeakersAreBlocked() {
        val ownerWeights = doubleArrayOf(1.0, 0.75, 0.45, 0.20, 0.12)
        val strangerHighWeights = doubleArrayOf(0.5, 1.0, 0.65, 0.45, 0.30)
        val strangerLowWeights = doubleArrayOf(1.0, 0.25, 0.85, 0.10, 0.40)

        val ownerEnrollPcm = synthesizeVoicePcm(f0Hz = 125.0, durationMs = 1500, harmonicWeights = ownerWeights)
        val ownerFrames = VoiceprintEngine.extractVoicedFrames(ownerEnrollPcm)
        val profile = VoiceprintEngine.buildProfile(ownerFrames)
        assertNotNull("Expected valid enrolled voice profile", profile)

        val ownerVerifyFrames = VoiceprintEngine.extractVoicedFrames(
            synthesizeVoicePcm(f0Hz = 128.0, durationMs = 500, harmonicWeights = ownerWeights)
        )
        val ownerResult = VoiceprintEngine.scoreFramesAgainstProfile(ownerVerifyFrames, profile!!)
        assertTrue("Expected owner voice to match (score=${ownerResult.score})", ownerResult.matched)

        val femaleStrangerFrames = VoiceprintEngine.extractVoicedFrames(
            synthesizeVoicePcm(f0Hz = 235.0, durationMs = 500, harmonicWeights = strangerHighWeights)
        )
        val femaleResult = VoiceprintEngine.scoreFramesAgainstProfile(femaleStrangerFrames, profile)
        assertFalse("Expected high-pitch stranger to be blocked (score=${femaleResult.score})", femaleResult.matched)

        val similarPitchStrangerFrames = VoiceprintEngine.extractVoicedFrames(
            synthesizeVoicePcm(f0Hz = 148.0, durationMs = 500, harmonicWeights = strangerLowWeights)
        )
        val similarPitchResult = VoiceprintEngine.scoreFramesAgainstProfile(similarPitchStrangerFrames, profile)
        assertFalse(
            "Expected different-formant nearby speaker to be blocked (score=${similarPitchResult.score})",
            similarPitchResult.matched
        )
    }

    @Test
    fun ambientNoiseAndInterruptedSecondSpeakerTriggerCleanSilenceFlush() {
        val ownerWeights = doubleArrayOf(1.0, 0.75, 0.45, 0.20, 0.12)
        val strangerWeights = doubleArrayOf(0.4, 0.9, 0.7, 0.55, 0.35)

        val profile = VoiceprintEngine.buildProfile(
            VoiceprintEngine.extractVoicedFrames(
                synthesizeVoicePcm(f0Hz = 125.0, durationMs = 1500, harmonicWeights = ownerWeights)
            )
        )!!
        val gate = RealtimeVoiceGate(profile)

        // 1. Stranger speaks first -> must NEVER open gate
        val strangerChunks = chunkPcm(synthesizeVoicePcm(f0Hz = 220.0, durationMs = 600, harmonicWeights = strangerWeights))
        var anyStrangerForwarded = false
        for (c in strangerChunks) {
            val (decision, _) = gate.processChunk(c, arushiCurrentlySpeaking = false)
            if (decision is VoiceGateDecision.ForwardAudio) {
                anyStrangerForwarded = true
            }
        }
        assertFalse("Stranger audio must never be forwarded", anyStrangerForwarded)

        // 2. Owner speaks -> gate confirms and forwards audio
        val ownerChunks = chunkPcm(synthesizeVoicePcm(f0Hz = 126.0, durationMs = 600, harmonicWeights = ownerWeights))
        var ownerForwarded = false
        for (c in ownerChunks) {
            val (decision, snapshot) = gate.processChunk(c, arushiCurrentlySpeaking = false)
            if (decision is VoiceGateDecision.ForwardAudio) {
                ownerForwarded = true
                assertEquals(VoiceGateMode.OWNER_CONFIRMED, snapshot.mode)
            }
        }
        assertTrue("Owner voice should open gate and forward audio", ownerForwarded)

        // 3. Stranger cuts in immediately after owner -> must flush >= 800ms clean digital silence and close gate
        var flushDecision: VoiceGateDecision.FlushTurnSilence? = null
        var postFlushForwarded = false
        for (c in strangerChunks) {
            val (decision, _) = gate.processChunk(c, arushiCurrentlySpeaking = false)
            when (decision) {
                is VoiceGateDecision.FlushTurnSilence -> flushDecision = decision
                is VoiceGateDecision.ForwardAudio -> if (flushDecision != null) postFlushForwarded = true
                VoiceGateDecision.DropChunk -> Unit
            }
        }
        assertNotNull("Gate should flush clean turn silence when second speaker interrupts", flushDecision)
        val flushedMs = flushDecision!!.silenceChunks.size * 40
        assertTrue("Expected at least 800ms silence flush for reliable VAD turn-end, got ${flushedMs}ms", flushedMs >= 800)
        assertFalse("Stranger audio after silence flush must be blocked", postFlushForwarded)
    }

    @Test
    fun olderLowThresholdProfileIsAutomaticallyUpgraded() {
        val legacyProfile = VoiceProfile(
            mfccMean = List(VoiceprintEngine.NUM_MFCC) { 0f },
            mfccStd = List(VoiceprintEngine.NUM_MFCC) { 0.1f },
            meanLogPitch = 4.8f,
            pitchStd = 0.15f,
            enrolledFrames = 120,
            calibratedThreshold = 0.45f,
            strictness = VoiceLockStrictness.BALANCED,
            enabled = true
        )
        assertTrue(
            "Expected legacy low calibrated threshold to be raised >= 0.58f",
            VoiceprintEngine.effectiveThreshold(legacyProfile) >= 0.58f
        )
    }
}
