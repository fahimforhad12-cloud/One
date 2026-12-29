package app.sawari.launcher

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** The welcome and goodbye sounds. They play over music, which dips but does not pause. */
class Sounds(private val context: Context, private val prefs: Prefs) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val focus = AudioManager.OnAudioFocusChangeListener {}
    private var player: MediaPlayer? = null

    private var voiceReady = false
    private var waiting: String? = null
    private var waitingUntil = 0L
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context) { status ->
            // The engine can call back before the constructor returns
            handler.post { if (status == TextToSpeech.SUCCESS) voiceUp() }
        }
    }

    private fun voiceUp() {
        val t = tts ?: return
        if (t.setLanguage(Locale.US) < TextToSpeech.LANG_AVAILABLE) return
        t.setAudioAttributes(attributes)
        t.setSpeechRate(.92f)
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { handler.post { release() } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { handler.post { release() } }
        })
        voiceReady = true
        // Just after boot the engine can take a few seconds; a late greeting is worse than none
        waiting?.let { if (SystemClock.elapsedRealtime() < waitingUntil) speak(it) }
        waiting = null
    }

    fun welcome() {
        val words = "Welcome ${prefs.driver}"
        when (prefs.sound) {
            Prefs.SOUND_CHIME -> chime(R.raw.welcome)
            Prefs.SOUND_CHIME_VOICE -> {
                chime(R.raw.welcome)
                handler.postDelayed({ speak(words) }, 1900)
            }
            Prefs.SOUND_VOICE -> handler.postDelayed({ speak(words) }, 1200)
            Prefs.SOUND_OWN -> if (prefs.ownSound.exists()) play { it.setDataSource(prefs.ownSound.path) } else chime(R.raw.welcome)
        }
    }

    fun goodbye() {
        if (prefs.sound in Prefs.SOUND_CHIME_VOICE..Prefs.SOUND_OWN) chime(R.raw.goodbye)
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        waiting = null
        if (voiceReady) tts?.stop()
        release()
    }

    private fun chime(res: Int) =
        play { it.setDataSource(context, Uri.parse("android.resource://${context.packageName}/$res")) }

    private fun play(source: (MediaPlayer) -> Unit) {
        stop()
        takeFocus()
        val p = MediaPlayer()
        player = p
        try {
            p.setAudioAttributes(attributes)
            source(p)
            p.setOnPreparedListener { it.start() }
            p.setOnCompletionListener { if (player === it) release() }
            p.setOnErrorListener { mp, _, _ -> if (player === mp) release(); true }
            p.prepareAsync()
            handler.postDelayed({ if (player === p) release() }, MAX_MS)
        } catch (e: Exception) { // an unreadable or removed file must not stop the home screen
            release()
        }
    }

    private fun speak(words: String) {
        if (!voiceReady) {
            waiting = words
            waitingUntil = SystemClock.elapsedRealtime() + 3000
            return
        }
        takeFocus()
        tts?.speak(words, TextToSpeech.QUEUE_FLUSH, null, "welcome")
    }

    @Suppress("DEPRECATION") // the replacement needs Android 8
    private fun takeFocus() {
        audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
    }

    @Suppress("DEPRECATION")
    private fun release() {
        player?.release()
        player = null
        if (tts?.isSpeaking != true) audio.abandonAudioFocus(focus)
    }

    private companion object {
        const val MAX_MS = 20_000L
    }
}
