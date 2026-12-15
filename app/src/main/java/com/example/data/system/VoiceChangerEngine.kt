package com.example.data.system

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.data.model.VoicePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class VoiceEngineState(
    val isMonitorActive: Boolean = false,
    val isRecordingClip: Boolean = false,
    val activePreset: VoicePreset = VoicePreset.ORIGINAL,
    val inputLevel: Float = 0f,
    val lastSavedClipName: String? = null,
    val errorMessage: String? = null
)

object VoiceChangerEngine {
    private const val SAMPLE_RATE = 22050
    private const val RING_SIZE = 4096
    private const val RING_MASK = RING_SIZE - 1
    private const val PITCH_WINDOW_SAMPLES = 768

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(VoiceEngineState())
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var workerJob: Job? = null
    private var clipStream: ByteArrayOutputStream? = null

    fun setPreset(preset: VoicePreset) {
        _state.value = _state.value.copy(activePreset = preset, errorMessage = null)
    }

    fun hasRecordPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun startVoiceMonitor(context: Context, recordClip: Boolean = false) {
        if (!hasRecordPermission(context)) {
            _state.value = _state.value.copy(errorMessage = "Microphone permission required")
            return
        }
        if (workerJob?.isActive == true) {
            if (recordClip && clipStream == null) {
                clipStream = ByteArrayOutputStream()
                _state.value = _state.value.copy(isRecordingClip = true)
            }
            return
        }

        if (recordClip) {
            clipStream = ByteArrayOutputStream()
        }

        workerJob = scope.launch {
            val minRecBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)

            val minTrackBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)

            val audioRecord = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRecBuf * 2
                )
            }.getOrNull()

            if (audioRecord == null || audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                audioRecord?.release()
                _state.value = _state.value.copy(
                    isMonitorActive = false,
                    isRecordingClip = false,
                    errorMessage = "Unable to initialize microphone"
                )
                return@launch
            }

            val trackBuilder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minTrackBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                trackBuilder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }

            val audioTrack = runCatching { trackBuilder.build() }.getOrNull()
            if (audioTrack == null || audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                audioRecord.release()
                audioTrack?.release()
                _state.value = _state.value.copy(
                    isMonitorActive = false,
                    isRecordingClip = false,
                    errorMessage = "Unable to initialize audio output"
                )
                return@launch
            }

            _state.value = _state.value.copy(
                isMonitorActive = true,
                isRecordingClip = recordClip,
                errorMessage = null
            )

            val frameSize = 512
            val inputBuf = ShortArray(frameSize)
            val outputBuf = ShortArray(frameSize)
            val byteOut = ByteArray(frameSize * 2)

            // Continuous circular buffer for glitch-free dual-head pitch & formant shifting
            val pitchRing = FloatArray(RING_SIZE)
            var writePos = 0
            var phasor = 0.0

            // Metallic comb buffer for Robot voice
            val combSize = 95
            val combRing = FloatArray(combSize)
            var combPos = 0

            // Filter & modulation state
            var ringPhase = 0.0
            var elderVibratoPhase = 0.0
            var lpState = 0f
            var hpState = 0f
            var prevIn = 0f

            try {
                audioRecord.startRecording()
                audioTrack.play()

                while (isActive) {
                    val read = audioRecord.read(inputBuf, 0, frameSize)
                    if (read <= 0) continue

                    val preset = _state.value.activePreset
                    var peak = 0

                    for (i in 0 until read) {
                        val rawSample = inputBuf[i].toFloat()
                        pitchRing[writePos] = rawSample

                        val processed: Float = when (preset) {
                            VoicePreset.ORIGINAL -> rawSample

                            VoicePreset.CHILD -> {
                                val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                                phasor = advancePhasor(phasor, 1.44f)
                                // Bright child timbre
                                hpState = 0.90f * (hpState + shifted - prevIn)
                                prevIn = shifted
                                (shifted * 0.72f + hpState * 0.38f) * 1.12f
                            }

                            VoicePreset.LITTLE_GIRL -> {
                                val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                                phasor = advancePhasor(phasor, 1.62f)
                                // Airy, light vocal timbre
                                hpState = 0.93f * (hpState + shifted - prevIn)
                                prevIn = shifted
                                (shifted * 0.65f + hpState * 0.45f) * 1.15f
                            }

                            VoicePreset.FEMALE -> {
                                val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                                phasor = advancePhasor(phasor, 1.26f)
                                // Trim lower chest boom and lift vocal clarity
                                hpState = 0.88f * (hpState + shifted - prevIn)
                                prevIn = shifted
                                (shifted * 0.76f + hpState * 0.30f) * 1.10f
                            }

                            VoicePreset.MALE -> {
                                val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                                phasor = advancePhasor(phasor, 0.78f)
                                // Warm chest low-pass smoothing
                                lpState = lpState + 0.42f * (shifted - lpState)
                                (lpState * 0.82f + shifted * 0.25f) * 1.15f
                            }

                            VoicePreset.ELDER -> {
                                elderVibratoPhase += (2.0 * PI * 5.6) / SAMPLE_RATE
                                if (elderVibratoPhase > 2.0 * PI) elderVibratoPhase -= 2.0 * PI
                                val vibratoMod = sin(elderVibratoPhase).toFloat()
                                val ratio = 0.91f + 0.032f * vibratoMod
                                val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                                phasor = advancePhasor(phasor, ratio)

                                // Warm midrange bandpass + subtle vocal tremor
                                hpState = 0.86f * (hpState + shifted - prevIn)
                                prevIn = shifted
                                lpState = lpState + 0.36f * (hpState - lpState)
                                lpState * (1.0f + 0.12f * vibratoMod) * 1.18f
                            }

                            VoicePreset.ROBOT -> {
                                ringPhase += (2.0 * PI * 68.0) / SAMPLE_RATE
                                if (ringPhase > 2.0 * PI) ringPhase -= 2.0 * PI
                                val carrier = sin(ringPhase).toFloat()
                                val delayed = combRing[combPos]
                                val metallic = rawSample * 0.65f + delayed * 0.48f
                                combRing[combPos] = metallic.coerceIn(-32000f, 32000f)
                                combPos = (combPos + 1) % combSize
                                val modulated = metallic * (0.55f + 0.45f * carrier)
                                ((modulated / 900f).roundToInt() * 900f)
                            }
                        }

                        writePos = (writePos + 1) and RING_MASK
                        val outShort = processed.roundToInt().coerceIn(-32767, 32767).toShort()
                        outputBuf[i] = outShort
                        val a = abs(outShort.toInt())
                        if (a > peak) peak = a
                    }

                    _state.value = _state.value.copy(
                        inputLevel = (peak / 32767f).coerceIn(0f, 1f)
                    )

                    ByteBuffer.wrap(byteOut).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        .put(outputBuf, 0, read)

                    if (_state.value.isMonitorActive) {
                        audioTrack.write(byteOut, 0, read * 2)
                    }
                    if (_state.value.isRecordingClip) {
                        clipStream?.write(byteOut, 0, read * 2)
                    }
                }
            } finally {
                runCatching { audioRecord.stop() }
                runCatching { audioRecord.release() }
                runCatching { audioTrack.stop() }
                runCatching { audioTrack.release() }
            }
        }
    }

    fun stopAndSaveIfRecording(context: Context) {
        val wasRecording = _state.value.isRecordingClip
        val pcmBytes = clipStream?.toByteArray()
        clipStream = null
        workerJob?.cancel()
        workerJob = null
        _state.value = _state.value.copy(
            isMonitorActive = false,
            isRecordingClip = false,
            inputLevel = 0f
        )

        if (wasRecording && pcmBytes != null && pcmBytes.isNotEmpty()) {
            scope.launch {
                val savedName = saveWavToMediaStore(context, pcmBytes, _state.value.activePreset)
                _state.value = _state.value.copy(lastSavedClipName = savedName)
            }
        }
    }

    private fun advancePhasor(phasor: Double, pitchRatio: Float): Double {
        var next = phasor + (1.0 - pitchRatio) / PITCH_WINDOW_SAMPLES.toDouble()
        while (next < 0.0) next += 1.0
        while (next >= 1.0) next -= 1.0
        return next
    }

    private fun shiftPitchContinuous(ring: FloatArray, writePos: Int, phasorA: Double): Float {
        val phasorB = (phasorA + 0.5) % 1.0
        val delayA = phasorA * PITCH_WINDOW_SAMPLES
        val delayB = phasorB * PITCH_WINDOW_SAMPLES

        val sampleA = readInterpolated(ring, writePos, delayA)
        val sampleB = readInterpolated(ring, writePos, delayB)

        val winA = (0.5 * (1.0 - cos(2.0 * PI * phasorA))).toFloat()
        val winB = 1.0f - winA
        return sampleA * winA + sampleB * winB
    }

    private fun readInterpolated(ring: FloatArray, writePos: Int, delaySamples: Double): Float {
        val idxF = writePos - delaySamples
        val idx0 = kotlin.math.floor(idxF).toInt()
        val frac = (idxF - idx0).toFloat()
        val p0 = idx0 and RING_MASK
        val p1 = (idx0 + 1) and RING_MASK
        return ring[p0] * (1f - frac) + ring[p1] * frac
    }

    private fun saveWavToMediaStore(context: Context, pcmData: ByteArray, preset: VoicePreset): String? {
        val fileName = "GameTurbo_Voice_${preset.name}_${System.currentTimeMillis()}.wav"
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/GameTurbo")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null

        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(buildWavHeader(pcmData.size, SAMPLE_RATE, 1, 16))
                out.write(pcmData)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            fileName
        }.getOrNull()
    }

    private fun buildWavHeader(pcmBytes: Int, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val totalDataLen = pcmBytes + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * bitsPerSample / 8).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmBytes)
        }.array()
    }
}
