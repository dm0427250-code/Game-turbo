package com.example.data.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Procedurally synthesizes a realistic supercharged V8 / superbike engine rev roar
 * and turbocharger spool sound effect when Game Turbo activates on game launch.
 */
object TurboSoundEngine {
    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playJob: Job? = null

    @Volatile
    private var cachedRevPcm: ShortArray? = null

    fun playTurboRev(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null && audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            return
        }

        playJob?.cancel()
        playJob = scope.launch {
            val samples = cachedRevPcm ?: buildEngineRevWaveform().also { cachedRevPcm = it }
            val bufBytes = samples.size * 2

            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufBytes.coerceAtLeast(8192))
                .setTransferMode(AudioTrack.MODE_STATIC)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }

            val track = runCatching { builder.build() }.getOrNull() ?: return@launch
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                return@launch
            }

            runCatching {
                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / SAMPLE_RATE + 140L
                kotlinx.coroutines.delay(durationMs)
            }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun buildEngineRevWaveform(): ShortArray {
        val durationSec = 1.45
        val totalSamples = (SAMPLE_RATE * durationSec).toInt()
        val pcm = ShortArray(totalSamples)

        var phaseEngine = 0.0
        var phaseSub = 0.0
        var phaseTurbo = 0.0
        var lpState = 0.0
        var noiseSeed = 1973517L

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / totalSamples

            // Engine RPM curve: quick aggressive throttle blip up to redline, brief hold, exhaust drop
            val rpmFactor = when {
                t < 0.48 -> {
                    val u = t / 0.48
                    u * u * (3.0 - 2.0 * u)
                }
                t < 0.72 -> {
                    1.0 - 0.14 * ((t - 0.48) / 0.24) + 0.04 * sin((t - 0.48) * 90.0)
                }
                else -> {
                    val u = (t - 0.72) / 0.28
                    (0.86 * (1.0 - 0.65 * u)).coerceAtLeast(0.25)
                }
            }

            // V8 / Superbike firing fundamental: 46 Hz idle growl -> 195 Hz redline roar
            val baseFreq = 46.0 + 149.0 * rpmFactor
            phaseEngine += (2.0 * PI * baseFreq) / SAMPLE_RATE
            phaseSub += (2.0 * PI * (baseFreq * 0.5)) / SAMPLE_RATE

            // Turbocharger spool whistle sweeping 1.6 kHz -> 5.2 kHz
            val turboFreq = 1600.0 + 3600.0 * rpmFactor
            phaseTurbo += (2.0 * PI * turboFreq) / SAMPLE_RATE

            // Multi-harmonic cylinder firing waveform + soft saturation (exhaust growl)
            val f1 = sin(phaseEngine)
            val f2 = 0.75 * sin(phaseEngine * 2.0 + 0.3)
            val f3 = 0.52 * sin(phaseEngine * 3.0)
            val f4 = 0.30 * sin(phaseEngine * 4.0)
            val sub = 0.65 * sin(phaseSub)

            // Filtered exhaust rasp noise
            noiseSeed = (noiseSeed * 1103515245L + 12345L) and 0x7fffffffL
            val white = (noiseSeed.toDouble() / 0x7fffffffL.toDouble()) * 2.0 - 1.0
            lpState = lpState + 0.22 * (white - lpState)

            // Blow-off turbo flutter when lifting off peak throttle (t ~ 0.70..0.92)
            val turboEnvelope = when {
                t < 0.55 -> (t / 0.55) * 0.22
                t < 0.78 -> 0.26 * (0.65 + 0.35 * sin((t - 0.55) * 85.0))
                else -> 0.16 * exp(-(t - 0.78) * 10.0)
            }
            val turboTone = sin(phaseTurbo) * turboEnvelope

            val rawEngine = tanh((f1 + f2 + f3 + f4 + sub + lpState * (0.35 + 0.3 * rpmFactor)) * 1.35)

            // Smooth attack and exhaust tail decay
            val ampEnv = when {
                t < 0.05 -> t / 0.05
                t < 0.70 -> 0.92
                else -> 0.92 * (1.0 - (t - 0.70) / 0.30).coerceIn(0.0, 1.0)
            }

            val mixed = (rawEngine * 0.78 + turboTone * 0.32) * ampEnv
            pcm[i] = (mixed * 26000.0).roundToInt().coerceIn(-32767, 32767).toShort()
        }
        return pcm
    }
}
