package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object GalaAudioPlayer {
    private val scope = CoroutineScope(Dispatchers.Default)
    private var introPlayer: MediaPlayer? = null

    fun playEffect(type: String, enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            try {
                when (type) {
                    "star" -> playSweepTone(587.33, 880.0, 140, 0.25, waveform = "sine")
                    "ding" -> playTwoStepTone(784.0, 1046.5, 100, 250, 0.28, waveform = "triangle")
                    "buzzer" -> playSweepTone(145.0, 95.0, 320, 0.25, waveform = "sawtooth")
                    "fanfare" -> {
                        val notes = listOf(523.25, 659.25, 783.99, 1046.5)
                        notes.forEachIndexed { idx, freq ->
                            playSingleNote(freq, 260, 0.25, waveform = "triangle")
                            if (idx < notes.lastIndex) Thread.sleep(15)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun playIntroMusic(context: Context, enabled: Boolean) {
        if (!enabled) return
        try {
            introPlayer?.release()
            introPlayer = MediaPlayer.create(context.applicationContext, R.raw.intro)?.apply {
                setOnCompletionListener { it.release() }
                start()
            }
        } catch (_: Exception) {
        }
    }

    fun stopIntroMusic() {
        try {
            introPlayer?.stop()
            introPlayer?.release()
            introPlayer = null
        } catch (_: Exception) {
        }
    }

    private fun playSingleNote(freq: Double, durationMs: Int, gain: Double, waveform: String) {
        playSweepTone(freq, freq, durationMs, gain, waveform)
    }

    private fun playTwoStepTone(
        freq1: Double,
        freq2: Double,
        splitMs: Int,
        totalMs: Int,
        gain: Double,
        waveform: String
    ) {
        val sampleRate = 22050
        val count = (sampleRate * totalMs) / 1000
        val splitSample = (sampleRate * splitMs) / 1000
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val freq = if (i < splitSample) freq1 else freq2
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-4.0 * i / count.toDouble())
            val wave = sampleWave(phase, waveform)
            samples[i] = (wave * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writeAndPlayPcm(samples, sampleRate)
    }

    private fun playSweepTone(
        startFreq: Double,
        endFreq: Double,
        durationMs: Int,
        gain: Double,
        waveform: String
    ) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count.toDouble()
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-3.5 * t)
            val wave = sampleWave(phase, waveform)
            samples[i] = (wave * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writeAndPlayPcm(samples, sampleRate)
    }

    private fun sampleWave(phase: Double, waveform: String): Double {
        val norm = (phase % (2.0 * PI)) / (2.0 * PI)
        return when (waveform) {
            "triangle" -> 4.0 * kotlin.math.abs(norm - 0.5) - 1.0
            "sawtooth" -> 2.0 * norm - 1.0
            else -> sin(phase)
        }
    }

    private fun writeAndPlayPcm(samples: ShortArray, sampleRate: Int) {
        val bufferBytes = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bufferBytes)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        Thread.sleep((samples.size * 1000L) / sampleRate + 30L)
        track.release()
    }
}
