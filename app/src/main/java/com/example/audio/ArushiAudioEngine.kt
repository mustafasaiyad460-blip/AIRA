package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

data class QueuedAudioChunk(
    val pcmBytes: ByteArray,
    val sampleRate: Int,
    val epoch: Long,
    val label: String = "gemini_audio"
)

class ArushiAudioEngine(
    private val context: Context,
    private val logger: PipelineLogger
) {
    companion object {
        const val INPUT_SAMPLE_RATE = 16_000
        const val DEFAULT_OUTPUT_SAMPLE_RATE = 24_000
        private const val CHUNK_SAMPLES = 640 // 40ms at 16kHz for ultra-low latency
        private const val CHUNK_BYTES = CHUNK_SAMPLES * 2 // 16-bit mono
    }

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val trackLock = Any()
    private val currentEpoch = AtomicLong(0L)
    private val isRecording = AtomicBoolean(false)
    private val recordSessionToken = AtomicLong(0L)

    @Volatile
    private var activeMicCallback: (suspend (ByteArray) -> Unit)? = null

    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var gainControl: AutomaticGainControl? = null
    private var recordJob: Job? = null
    private var micRestartJob: Job? = null

    val audioRouteManager: AudioRouteManager = AudioRouteManager(
        context = context,
        logger = logger,
        onActiveRouteChanged = { _, _, shouldRestartMic ->
            synchronized(trackLock) {
                audioTrack?.let { track ->
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        audioRouteManager.applyPreferredOutput(track)
                    }
                }
            }
            if (shouldRestartMic && isRecording.get() && activeMicCallback != null) {
                restartMicrophoneCaptureForRouteChange()
            }
        }
    )

    val audioRouteState: StateFlow<AudioRouteState> = audioRouteManager.state

    private var audioTrack: AudioTrack? = null
    private var currentTrackSampleRate = DEFAULT_OUTPUT_SAMPLE_RATE
    private var playbackChannel = Channel<QueuedAudioChunk>(Channel.UNLIMITED)
    private var playbackJob: Job? = null

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _speakerLevel = MutableStateFlow(0f)
    val speakerLevel: StateFlow<Float> = _speakerLevel.asStateFlow()

    private val _isPlayingAudio = MutableStateFlow(false)
    val isPlayingAudio: StateFlow<Boolean> = _isPlayingAudio.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _isHalfDuplexPaused = MutableStateFlow(false)
    val isHalfDuplexPaused: StateFlow<Boolean> = _isHalfDuplexPaused.asStateFlow()

    fun setMicrophoneMuted(muted: Boolean) {
        _isMicMuted.value = muted
        if (muted) {
            _micLevel.value = 0f
        }
        logger.log("MIC", if (muted) "Microphone muted" else "Microphone unmuted")
    }

    fun setHalfDuplexPaused(paused: Boolean) {
        val changed = _isHalfDuplexPaused.value != paused
        _isHalfDuplexPaused.value = paused
        if (paused) {
            _micLevel.value = 0f
        }
        if (changed) {
            logger.log("HALF_DUPLEX", if (paused) "Mic paused (speaking/thinking/standby)" else "Mic resumed (listening)")
        }
    }

    fun toggleMicrophoneMuted(): Boolean {
        val next = !_isMicMuted.value
        setMicrophoneMuted(next)
        return next
    }

    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setAudioMode(mode: AudioOutputMode) {
        audioRouteManager.setAudioMode(mode)
    }

    fun selectManualMicrophone(deviceId: Int?) {
        audioRouteManager.selectManualMicrophone(deviceId)
    }

    fun refreshAudioDevices(emitToastOnChange: Boolean = false) {
        audioRouteManager.refreshDevices(emitToastOnChange = emitToastOnChange, applyAndRestart = false)
    }

    fun dismissAudioToast(toastId: Long) {
        audioRouteManager.dismissToast(toastId)
    }

    fun hasBluetoothConnectPermission(): Boolean = audioRouteManager.hasBluetoothConnectPermission()

    fun prepareOutputSystem(sampleRate: Int = DEFAULT_OUTPUT_SAMPLE_RATE) {
        synchronized(trackLock) {
            routeAudioToActiveMode()
            ensureAudioTrackLocked(sampleRate)
            startPlaybackConsumerLocked()
        }
    }

    private fun routeAudioToActiveMode() {
        try {
            val (selectedIn, selectedOut) = audioRouteManager.applyActiveSystemRoute()
            logger.log(
                "AUDIO_OUTPUT",
                "Audio route active (mode=${audioRouteState.value.mode.name}, mic=${selectedIn?.productName ?: audioRouteState.value.activeMicLabel}, out=${selectedOut?.productName ?: audioRouteState.value.activeOutputLabel})"
            )
        } catch (e: Exception) {
            logger.log("AUDIO_OUTPUT", "Failed to configure AudioManager routing", isError = true, throwable = e)
        }
    }

    private fun ensureAudioTrackLocked(sampleRate: Int): AudioTrack {
        val existing = audioTrack
        if (existing != null &&
            existing.state == AudioTrack.STATE_INITIALIZED &&
            currentTrackSampleRate == sampleRate
        ) {
            if (existing.playState != AudioTrack.PLAYSTATE_PLAYING) {
                existing.play()
                logger.log("AUDIO_OUTPUT", "AudioTrack resumed (playState=${existing.playState})")
            }
            return existing
        }

        existing?.let {
            try {
                it.pause()
                it.flush()
                it.release()
            } catch (_: Exception) {
            }
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRate / 5 * 2)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            logger.log("AUDIO_OUTPUT", "AudioTrack failed to initialize at ${sampleRate}Hz", isError = true)
            throw IllegalStateException("AudioTrack initialization failed at ${sampleRate}Hz")
        }

        track.setVolume(AudioTrack.getMaxVolume())
        audioRouteManager.applyPreferredOutput(track)
        track.play()
        audioTrack = track
        currentTrackSampleRate = sampleRate
        logger.log(
            "AUDIO_OUTPUT",
            "Persistent AudioTrack initialized & started (${sampleRate}Hz, mono, 16-bit PCM, buf=${minBuf}B)"
        )
        return track
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun startPlaybackConsumerLocked() {
        if (playbackJob?.isActive == true) return
        playbackJob = engineScope.launch {
            logger.log("AUDIO_QUEUE", "Sequential AudioTrack playback consumer started")
            var chunksPlayed = 0L
            for (chunk in playbackChannel) {
                if (chunk.epoch != currentEpoch.get()) {
                    logger.log("AUDIO_QUEUE", "Skipped stale chunk from interrupted turn (epoch=${chunk.epoch})")
                    if (playbackChannel.isEmpty) {
                        _speakerLevel.value = 0f
                        _isPlayingAudio.value = false
                    }
                    continue
                }
                try {
                    val track = synchronized(trackLock) {
                        ensureAudioTrackLocked(chunk.sampleRate)
                    }
                    _isPlayingAudio.value = true
                    if (chunksPlayed == 0L || chunk.label == "diagnostic_440hz") {
                        logger.log(
                            "AUDIO_PLAYBACK",
                            "Audio playback started (${chunk.label}, ${chunk.pcmBytes.size}B, ${chunk.sampleRate}Hz)"
                        )
                    }

                    // Write in ~25ms sub-frames with WRITE_NON_BLOCKING so interruptAndClear() never deadlocks
                    val subFrameBytes = ((chunk.sampleRate / 40) * 2).coerceAtLeast(512)
                    var offset = 0
                    var zeroWriteRetries = 0
                    while (offset < chunk.pcmBytes.size && chunk.epoch == currentEpoch.get()) {
                        val sliceEnd = (offset + subFrameBytes).coerceAtMost(chunk.pcmBytes.size)
                        val frameLen = sliceEnd - offset
                        _speakerLevel.value = computePcm16RmsRange(chunk.pcmBytes, offset, sliceEnd)
                        val written = track.write(
                            chunk.pcmBytes,
                            offset,
                            frameLen,
                            AudioTrack.WRITE_NON_BLOCKING
                        )
                        if (written < 0) {
                            logger.log("AUDIO_PLAYBACK", "AudioTrack.write error code=$written", isError = true)
                            break
                        } else if (written == 0) {
                            zeroWriteRetries++
                            if (zeroWriteRetries > 120) {
                                logger.log("AUDIO_PLAYBACK", "AudioTrack buffer stalled; dropping remainder of chunk", isError = true)
                                break
                            }
                            delay(6)
                        } else {
                            zeroWriteRetries = 0
                            offset += written
                        }
                    }
                    chunksPlayed++
                    if (chunk.label == "diagnostic_440hz") {
                        logger.log("SPEAKER_TEST", "440Hz diagnostic tone playback completed ($offset bytes written)")
                    }
                } catch (e: Exception) {
                    logger.log("AUDIO_PLAYBACK", "Audio playback error", isError = true, throwable = e)
                }

                if (playbackChannel.isEmpty) {
                    // Brief grace period so consecutive streaming chunks don't flicker UI state
                    delay(75)
                    if (playbackChannel.isEmpty) {
                        _speakerLevel.value = 0f
                        _isPlayingAudio.value = false
                    }
                }
            }
        }
    }

    fun enqueuePcmChunk(pcmBytes: ByteArray, mimeType: String, label: String = "gemini_audio") {
        if (pcmBytes.isEmpty()) return
        val sampleRate = parseSampleRateFromMime(mimeType)
        val epoch = currentEpoch.get()
        synchronized(trackLock) {
            startPlaybackConsumerLocked()
        }
        val result = playbackChannel.trySend(
            QueuedAudioChunk(
                pcmBytes = pcmBytes,
                sampleRate = sampleRate,
                epoch = epoch,
                label = label
            )
        )
        if (result.isFailure) {
            logger.log("AUDIO_QUEUE", "Failed to enqueue PCM chunk (${pcmBytes.size}B)", isError = true)
        }
    }

    fun interruptAndClear() {
        val newEpoch = currentEpoch.incrementAndGet()
        var drained = 0
        while (playbackChannel.tryReceive().isSuccess) {
            drained++
        }
        synchronized(trackLock) {
            audioTrack?.let { track ->
                try {
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        track.pause()
                        track.flush()
                        track.play()
                    }
                } catch (e: Exception) {
                    logger.log("AUDIO_OUTPUT", "Error flushing AudioTrack on interruption", isError = true, throwable = e)
                }
            }
        }
        _speakerLevel.value = 0f
        _isPlayingAudio.value = false
        logger.log("AUDIO_INTERRUPT", "Audio playback interrupted & cleared ($drained queued chunks dropped, epoch=$newEpoch)")
    }

    suspend fun playDiagnosticTone440Hz() = withContext(Dispatchers.IO) {
        logger.log("SPEAKER_TEST", "Speaker diagnostic triggered: preparing persistent AudioTrack at 24kHz")
        prepareOutputSystem(DEFAULT_OUTPUT_SAMPLE_RATE)

        val durationSeconds = 0.45
        val sampleCount = (DEFAULT_OUTPUT_SAMPLE_RATE * durationSeconds).toInt()
        val fadeSamples = (DEFAULT_OUTPUT_SAMPLE_RATE * 0.02).toInt()
        val byteBuffer = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until sampleCount) {
            val env = when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i > sampleCount - fadeSamples -> (sampleCount - i).toDouble() / fadeSamples
                else -> 1.0
            }
            val sample = (sin(2.0 * PI * 440.0 * i / DEFAULT_OUTPUT_SAMPLE_RATE) * 0.45 * env * Short.MAX_VALUE).toInt()
            byteBuffer.putShort(sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
        }

        val pcm = byteBuffer.array()
        logger.log("SPEAKER_TEST", "Generated 440Hz PCM buffer (${pcm.size}B, ${durationSeconds}s) -> routing through output queue")
        enqueuePcmChunk(pcm, "audio/pcm;rate=$DEFAULT_OUTPUT_SAMPLE_RATE", label = "diagnostic_440hz")
    }

    @SuppressLint("MissingPermission")
    fun startMicrophoneCapture(onAudioChunk: suspend (ByteArray) -> Unit) {
        if (!hasRecordPermission()) {
            logger.log("MIC", "Microphone permission missing — cannot start capture", isError = true)
            return
        }
        activeMicCallback = onAudioChunk
        if (isRecording.getAndSet(true)) {
            logger.log("MIC", "Microphone capture already active")
            return
        }
        launchMicrophoneLoop(onAudioChunk)
    }

    private fun restartMicrophoneCaptureForRouteChange() {
        val callback = activeMicCallback ?: return
        micRestartJob?.cancel()
        micRestartJob = engineScope.launch {
            logger.log("MIC", "Restarting microphone stream to apply new audio device (${audioRouteState.value.activeMicLabel})")
            val oldJob = recordJob
            recordSessionToken.incrementAndGet()
            oldJob?.cancel()
            runCatching { oldJob?.join() }
            delay(85)
            if (isRecording.get() && activeMicCallback === callback) {
                launchMicrophoneLoop(callback)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun launchMicrophoneLoop(onAudioChunk: suspend (ByteArray) -> Unit) {
        val myToken = recordSessionToken.incrementAndGet()
        recordJob = engineScope.launch {
            val minBufferSize = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(CHUNK_BYTES * 2)

            var recorder: AudioRecord? = null
            try {
                recorder = createAudioRecord(minBufferSize * 2)
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    logger.log("MIC", "AudioRecord failed to initialize", isError = true)
                    if (recordSessionToken.get() == myToken) {
                        isRecording.set(false)
                    }
                    return@launch
                }
                audioRecord = recorder
                audioRouteManager.applyPreferredInput(recorder)
                attachAudioEffects(recorder.audioSessionId)

                recorder.startRecording()
                val routedLabel = audioRouteState.value.activeMicLabel
                logger.log("MIC", "Microphone started (16kHz, mono, 16-bit PCM, device=$routedLabel, buffer=${minBufferSize * 2}B)")

                val readBuffer = ByteArray(CHUNK_BYTES)
                var chunkIndex = 0L
                while (isActive && isRecording.get() && recordSessionToken.get() == myToken) {
                    val bytesRead = recorder.read(readBuffer, 0, readBuffer.size)
                    if (bytesRead > 0) {
                        if (_isMicMuted.value || _isHalfDuplexPaused.value) {
                            _micLevel.value = 0f
                            continue
                        }
                        val chunk = readBuffer.copyOf(bytesRead)
                        _micLevel.value = computePcm16Rms(chunk)
                        if (chunkIndex == 0L || chunkIndex % 40L == 0L) {
                            logger.log("MIC_CHUNK", "Captured PCM chunk #$chunkIndex (${chunk.size}B, rms=${"%.3f".format(_micLevel.value)})")
                        }
                        chunkIndex++
                        onAudioChunk(chunk)
                    } else if (bytesRead < 0) {
                        logger.log("MIC", "AudioRecord.read returned error=$bytesRead", isError = true)
                        delay(25)
                    }
                }
            } catch (e: Exception) {
                logger.log("MIC", "Microphone capture error", isError = true, throwable = e)
            } finally {
                releaseRecorder(recorder)
                if (recordSessionToken.get() == myToken) {
                    _micLevel.value = 0f
                    isRecording.set(false)
                    logger.log("MIC", "Microphone stopped")
                } else {
                    logger.log("MIC", "Previous microphone stream released for route switch")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferSize: Int): AudioRecord {
        val commRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )
        if (commRecord.state == AudioRecord.STATE_INITIALIZED) {
            return commRecord
        }
        commRecord.release()
        logger.log("MIC", "VOICE_COMMUNICATION unavailable, falling back to MIC source")
        return AudioRecord(
            MediaRecorder.AudioSource.MIC,
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )
    }

    private fun attachAudioEffects(sessionId: Int) {
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                logger.log("MIC_FX", "AcousticEchoCanceler enabled=${echoCanceler?.enabled}")
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                logger.log("MIC_FX", "NoiseSuppressor enabled=${noiseSuppressor?.enabled}")
            }
            if (AutomaticGainControl.isAvailable()) {
                gainControl = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
                logger.log("MIC_FX", "AutomaticGainControl enabled=${gainControl?.enabled}")
            }
        } catch (e: Exception) {
            logger.log("MIC_FX", "Could not attach AEC/NS/AGC audio effects", isError = true, throwable = e)
        }
    }

    private fun releaseRecorder(recorder: AudioRecord?) {
        try {
            echoCanceler?.release()
            echoCanceler = null
            noiseSuppressor?.release()
            noiseSuppressor = null
            gainControl?.release()
            gainControl = null
            recorder?.let {
                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    it.stop()
                }
                it.release()
            }
            audioRecord = null
        } catch (e: Exception) {
            logger.log("MIC", "Error releasing AudioRecord", isError = true, throwable = e)
        }
    }

    fun stopMicrophoneCapture() {
        isRecording.set(false)
        activeMicCallback = null
        micRestartJob?.cancel()
        micRestartJob = null
        recordSessionToken.incrementAndGet()
        recordJob?.cancel()
        recordJob = null
        _micLevel.value = 0f
    }

    fun release() {
        stopMicrophoneCapture()
        interruptAndClear()
        playbackJob?.cancel()
        playbackJob = null
        audioRouteManager.release()
        synchronized(trackLock) {
            audioTrack?.let {
                try {
                    it.pause()
                    it.flush()
                    it.release()
                } catch (_: Exception) {
                }
            }
            audioTrack = null
        }
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audioManager?.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }

    private fun parseSampleRateFromMime(mimeType: String): Int {
        val match = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE).find(mimeType)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 8000..48000 }
            ?: DEFAULT_OUTPUT_SAMPLE_RATE
    }

    private fun computePcm16Rms(pcmBytes: ByteArray): Float {
        return computePcm16RmsRange(pcmBytes, 0, pcmBytes.size)
    }

    private fun computePcm16RmsRange(pcmBytes: ByteArray, start: Int, end: Int): Float {
        if (end - start < 2) return 0f
        var sumSquares = 0.0
        var count = 0
        var i = start
        while (i + 1 < end) {
            val lo = pcmBytes[i].toInt() and 0xFF
            val hi = pcmBytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
            sumSquares += sample * sample
            count++
            i += 2
        }
        if (count == 0) return 0f
        val rms = sqrt(sumSquares / count).toFloat()
        return (abs(rms) * 4.2f).coerceIn(0f, 1f)
    }
}
