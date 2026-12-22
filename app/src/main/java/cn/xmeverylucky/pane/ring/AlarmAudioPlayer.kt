package cn.xmeverylucky.pane.ring

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Vibrator
import cn.xmeverylucky.pane.diag.DiagLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import java.io.IOException

internal class AlarmAudioPlayer(
    private val context: Context,
    private val scope: CoroutineScope,
) {

    private var player: MediaPlayer? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var crescendoJob: Job? = null
    private var vibrator: Vibrator? = null

    fun playLooping(
        candidateUris: List<Uri>,
        crescendoMs: Long = 0L,
        logTag: String,
    ) {
        releaseAudio()
        if (candidateUris.isEmpty()) return

        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        requestAudioFocus(alarmAttrs)

        for (uri in candidateUris) {
            val mp = MediaPlayer()
            var pendingCrescendo: Job? = null
            val started = try {
                mp.setAudioAttributes(alarmAttrs)
                mp.setDataSource(context, uri)
                mp.isLooping = true
                mp.setOnErrorListener { _, _, _ ->
                    if (player === mp) releaseAudio()
                    true
                }
                mp.prepare()
                if (crescendoMs > 0L) {
                    pendingCrescendo = AlarmFeedback.launchCrescendo(mp, crescendoMs, scope) { player === mp }
                }
                mp.start()
                true
            } catch (_: IOException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalStateException) {
                false
            }

            if (started) {
                DiagLog.log("$logTag playing ringtone $uri (crescendo=${crescendoMs}ms)")
                player = mp
                crescendoJob = pendingCrescendo
                return
            }
            pendingCrescendo?.cancel()
            DiagLog.log("$logTag ringtone failed: $uri")
            releaseMediaPlayerQuietly(mp)
        }
        abandonAudioFocus()
    }

    fun startVibration(pattern: LongArray, repeat: Int = 0) {
        stopVibration()
        vibrator = AlarmFeedback.startVibration(
            context = context,
            pattern = pattern,
            repeat = repeat,
            isAlarmUsage = true,
        )
    }

    fun stopVibration() {
        vibrator?.cancel()
        vibrator = null
    }

    fun releaseAll() {
        releaseAudio()
        abandonAudioFocus()
        stopVibration()
    }

    fun releaseAudio() {
        crescendoJob?.cancel()
        crescendoJob = null
        player?.let { mp ->
            mp.setOnErrorListener(null)
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: IllegalStateException) {
            }
            releaseMediaPlayerQuietly(mp)
        }
        player = null
    }

    private fun requestAudioFocus(attrs: AudioAttributes) {
        if (audioFocusRequest != null) return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs)
            .setWillPauseWhenDucked(false)
            .build()
        val am = context.getSystemService(AudioManager::class.java) ?: return
        if (am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            audioFocusRequest = req
        }
    }

    private fun abandonAudioFocus() {
        val req = audioFocusRequest ?: return
        audioFocusRequest = null
        context.getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(req)
    }

    private fun releaseMediaPlayerQuietly(mp: MediaPlayer) {
        try {
            mp.release()
        } catch (_: Exception) {
        }
    }
}
