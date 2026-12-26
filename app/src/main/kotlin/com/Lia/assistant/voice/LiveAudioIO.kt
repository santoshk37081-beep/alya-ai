package com.Lia.assistant.voice

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import kotlin.math.sqrt

class LiveAudioIO(
    private val onMicChunk: (ByteArray) -> Unit,
    private val onMicAmplitude: (Float) -> Unit
) {
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null
    @Volatile
    private var recording = false
    private var recordThread: Thread? = null
    @Volatile
    private var volume = 1.0f

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (recording) return
        val minBuf = AudioRecord.getMinBufferSize(
            16000,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            16000,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf
        )
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            return
        }
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true }
            }
        } catch (_: Exception) {}
        try {
            if (NoiseSuppressor.isAvailable()) {
                ns = NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true }
            }
        } catch (_: Exception) {}
        try {
            if (AutomaticGainControl.isAvailable()) {
                agc = AutomaticGainControl.create(rec.audioSessionId)?.apply { enabled = true }
            }
        } catch (_: Exception) {}

        audioRecord = rec
        recording = true
        rec.startRecording()
        recordThread = Thread({
            val buf = ByteArray(2048)
            var consecutiveErrors = 0
            while (recording) {
                val read = try {
                    rec.read(buf, 0, buf.size)
                } catch (_: Exception) {
                    -1
                }
                if (read > 0) {
                    consecutiveErrors = 0
                    val chunk = if (read == buf.size) buf.copyOf() else buf.copyOf(read)
                    onMicAmplitude(rms(chunk))
                    onMicChunk(chunk)
                } else {
                    consecutiveErrors++
                    try { Thread.sleep(25L) } catch (_: InterruptedException) { break }
                    if (consecutiveErrors >= 40) {
                        try {
                            rec.stop()
                            rec.startRecording()
                        } catch (_: Exception) {}
                        consecutiveErrors = 0
                    }
                }
            }
        }, "AlyaMicCapture").apply { start() }
    }

    @Synchronized
    private fun ensureTrack(): AudioTrack {
        audioTrack?.let { return it }
        val minBuf = AudioTrack.getMinBufferSize(
            24000,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(24000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 4)
            .build()
        track.setVolume(volume)
        track.play()
        audioTrack = track
        return track
    }

    fun playChunk(pcmBytes: ByteArray): Float {
        if (pcmBytes.isEmpty()) return 0f
        val track = ensureTrack()
        track.write(pcmBytes, 0, pcmBytes.size)
        return rms(pcmBytes)
    }

    fun flushPlayback() {
        audioTrack?.let {
            try {
                it.pause()
                it.flush()
                it.play()
            } catch (_: Exception) {}
        }
    }

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        audioTrack?.setVolume(volume)
    }

    fun stopRecording() {
        recording = false
        try { recordThread?.join(300) } catch (_: Exception) {}
        recordThread = null
        try { audioRecord?.stop() } catch (_: Exception) {}
        try { audioRecord?.release() } catch (_: Exception) {}
        audioRecord = null
        try { aec?.release() } catch (_: Exception) {}
        try { ns?.release() } catch (_: Exception) {}
        try { agc?.release() } catch (_: Exception) {}
        aec = null; ns = null; agc = null
    }

    fun release() {
        stopRecording()
        audioTrack?.let {
            try { it.pause(); it.flush(); it.stop(); it.release() } catch (_: Exception) {}
        }
        audioTrack = null
    }

    companion object {
        fun rms(pcmBytes: ByteArray): Float {
            if (pcmBytes.size < 2) return 0f
            var sumSq = 0.0
            var count = 0
            var i = 0
            while (i + 1 < pcmBytes.size) {
                val lo = pcmBytes[i].toInt() and 0xFF
                val hi = pcmBytes[i + 1].toInt()
                val sample = ((hi shl 8) or lo).toShort().toDouble()
                sumSq += sample * sample
                count++
                i += 2
            }
            if (count == 0) return 0f
            return (sqrt(sumSq / count) / 32768.0).toFloat().coerceIn(0f, 1f)
        }
    }
}
