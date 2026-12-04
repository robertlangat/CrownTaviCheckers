package com.crowntave.checkers

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { MOVE, CAPTURE, CROWN, END }

/**
 * Subtle sound effects synthesised in code at first use (no audio files ship with the app, which
 * keeps the download small and avoids third-party licences). Each effect is a short PCM buffer
 * played through a static AudioTrack.
 */
class SoundEngine {
    private val rate = 22_050
    private val executor = Executors.newSingleThreadExecutor()
    private val buffers = HashMap<Sfx, ShortArray>()
    private var released = false

    fun play(sfx: Sfx) {
        if (released) return
        executor.execute {
            runCatching {
                val pcm = buffers.getOrPut(sfx) { synth(sfx) }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(pcm.size * 1000L / rate + 50)
                track.release()
            }
        }
    }

    fun release() {
        released = true
        executor.shutdownNow()
    }

    private fun synth(sfx: Sfx): ShortArray = when (sfx) {
        // A wooden "tock": a short decaying low tone with a click of filtered noise.
        Sfx.MOVE -> mix(knock(0, 0.09, 420.0, 0.55))
        // Two knocks, the second brighter: a piece being taken.
        Sfx.CAPTURE -> mix(knock(0, 0.08, 380.0, 0.5), knock((0.075 * rate).toInt(), 0.10, 620.0, 0.45))
        // Rising three-note chime for crowning.
        Sfx.CROWN -> mix(
            bell(0, 0.35, 784.0, 0.22), bell((0.09 * rate).toInt(), 0.35, 988.0, 0.22),
            bell((0.18 * rate).toInt(), 0.45, 1175.0, 0.22),
        )
        // Soft major chord for the end of a match.
        Sfx.END -> mix(bell(0, 0.9, 523.0, 0.18), bell(0, 0.9, 659.0, 0.16), bell(0, 0.9, 784.0, 0.16))
    }

    private class Layer(val offset: Int, val data: DoubleArray)

    private fun knock(offset: Int, seconds: Double, freq: Double, gain: Double): Layer {
        val n = (seconds * rate).toInt()
        val rnd = Random(freq.toInt())
        var lp = 0.0
        return Layer(offset, DoubleArray(n) { i ->
            val t = i.toDouble() / rate
            lp += (rnd.nextDouble(-1.0, 1.0) - lp) * 0.25
            val env = exp(-t * 55)
            gain * env * (0.75 * sin(2 * PI * freq * t) + 0.35 * lp * exp(-t * 160))
        })
    }

    private fun bell(offset: Int, seconds: Double, freq: Double, gain: Double): Layer {
        val n = (seconds * rate).toInt()
        return Layer(offset, DoubleArray(n) { i ->
            val t = i.toDouble() / rate
            val env = exp(-t * 6) * (1 - exp(-t * 400))
            gain * env * (sin(2 * PI * freq * t) + 0.3 * sin(2 * PI * freq * 2.01 * t))
        })
    }

    private fun mix(vararg layers: Layer): ShortArray {
        val len = layers.maxOf { it.offset + it.data.size }
        val out = DoubleArray(len)
        for (l in layers) for (i in l.data.indices) out[l.offset + i] += l.data[i]
        return ShortArray(len) { i -> (out[i].coerceIn(-1.0, 1.0) * 32767 * 0.8).toInt().toShort() }
    }
}
