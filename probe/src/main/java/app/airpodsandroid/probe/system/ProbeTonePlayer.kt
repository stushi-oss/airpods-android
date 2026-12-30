package app.airpodsandroid.probe.system

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Optional local 440 Hz PCM. No recording, file, microphone, or hidden route control. */
class ProbeTonePlayer(
    private val onStarted: () -> Unit,
    private val onFinished: (String) -> Unit,
) {
    private val busy = AtomicBoolean(false)
    private val cancelReason = AtomicReference<String?>(null)
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "probe-440hz").apply { isDaemon = true }
    }

    @Volatile
    private var activeTrack: AudioTrack? = null

    fun play() {
        if (!busy.compareAndSet(false, true)) return
        cancelReason.set(null)
        executor.execute {
            var track: AudioTrack? = null
            try {
                val sampleRate = 48_000
                val durationMs = 1_000
                val sampleCount = sampleRate * durationMs / 1_000
                val pcm = ByteArray(sampleCount * 2)
                for (index in 0 until sampleCount) {
                    val envelope = minOf(1.0, index / 480.0, (sampleCount - index) / 480.0)
                    val sample = (Math.sin(2.0 * Math.PI * 440.0 * index / sampleRate) * 5_500.0 * envelope).toInt()
                    pcm[index * 2] = (sample and 0xFF).toByte()
                    pcm[index * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
                }
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setSampleRate(sampleRate)
                            .build(),
                    )
                    .setBufferSizeInBytes(pcm.size)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                activeTrack = track
                track.setVolume(0.08f)
                val written = track.write(pcm, 0, pcm.size)
                check(written == pcm.size) { "AudioTrack write incomplete" }
                if (cancelReason.get() != null) {
                    onFinished("cancelled_${cancelReason.get()}")
                    return@execute
                }
                track.play()
                onStarted()
                repeat(10) {
                    if (cancelReason.get() == null) Thread.sleep(100)
                }
                onFinished(cancelReason.get()?.let { "cancelled_$it" } ?: "completed")
            } catch (_: Exception) {
                onFinished("failed_audio_output")
            } finally {
                try {
                    if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                } catch (_: Exception) {
                    // Release still runs below.
                }
                try {
                    track?.release()
                } catch (_: Exception) {
                    // No further resource remains to release.
                }
                if (activeTrack === track) activeTrack = null
                busy.set(false)
            }
        }
    }

    fun cancel(reason: String) {
        val track = activeTrack
        if (busy.get()) {
            cancelReason.compareAndSet(null, reason)
            if (track != null) {
                try {
                    track.pause()
                    track.flush()
                } catch (_: Exception) {
                    // The worker releases the track in its finally block.
                }
            }
        }
    }
}
