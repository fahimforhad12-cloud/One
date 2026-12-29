package app.sawari.launcher

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings

/** Works out when the car has been started or switched off, and tells the home screen. */
class SawariApp : Application() {
    interface CarListener {
        fun onCarStarted()
        fun onCarOff()
    }

    lateinit var prefs: Prefs
    lateinit var sounds: Sounds
    var listener: CarListener? = null

    private var greetUntil = 0L
    private var screenOffAt = 0L
    private var saidGoodbye = false
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        Fonts.load(this)
        prefs = Prefs(this)
        sounds = Sounds(this, prefs)
        Drive.restore(prefs.store)
        MediaHub.start(this)

        // Head units start fresh after a power cut; a relaunch while driving is not a new start.
        val now = SystemClock.elapsedRealtime()
        val lastSeen = prefs.store.getLong(KEY_SEEN, 0)
        val rebooted = Starts.rebooted(prefs.store.getInt(KEY_BOOT, -1), bootCount(), lastSeen, now)
        if (Starts.isNewStart(rebooted, now - lastSeen, threshold(everyMs = 2 * 60_000L))) {
            // A slow unit can start the music service long before it shows the home screen
            carStarted(greetWithinMs = 2 * 60_000L)
        }
        prefs.store.edit().putInt(KEY_BOOT, bootCount()).putLong(KEY_SEEN, now).apply()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_SHUTDOWN)
        }
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = onPower(i.action)
        }, filter)
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (getSystemService(PowerManager::class.java).isInteractive) remember()
                handler.postDelayed(this, 30_000)
            }
        }, 30_000)
    }

    private fun onPower(action: String?) {
        val now = SystemClock.elapsedRealtime()
        when (action) {
            Intent.ACTION_SCREEN_OFF -> {
                screenOffAt = now
                remember()
            }
            Intent.ACTION_SCREEN_ON ->
                if (screenOffAt > 0 && Starts.isNewStart(false, now - screenOffAt, threshold(everyMs = 5000))) carStarted()
            Intent.ACTION_POWER_DISCONNECTED, Intent.ACTION_SHUTDOWN -> {
                remember()
                if (!saidGoodbye) {
                    saidGoodbye = true
                    listener?.onCarOff()
                }
            }
            // Units that never sleep only report the key through their power supply
            Intent.ACTION_POWER_CONNECTED -> if (saidGoodbye) carStarted()
        }
    }

    private fun carStarted(greetWithinMs: Long = 20_000) {
        saidGoodbye = false
        greetUntil = SystemClock.elapsedRealtime() + greetWithinMs
        Drive.newDrive()
        listener?.onCarStarted()
    }

    /** True once per start, and only while the start is still recent enough to greet. */
    fun takeWelcome(): Boolean {
        val fresh = SystemClock.elapsedRealtime() < greetUntil
        greetUntil = 0
        return fresh && prefs.welcome != Prefs.WELCOME_NEVER
    }

    /** The welcome was cut off before it could be seen. */
    fun greetAgain() {
        greetUntil = SystemClock.elapsedRealtime() + 20_000
    }

    private fun threshold(everyMs: Long) = if (prefs.welcome == Prefs.WELCOME_EVERY) everyMs else Starts.LONG_OFF_MS

    private fun remember() {
        prefs.store.edit().putLong(KEY_SEEN, SystemClock.elapsedRealtime()).apply()
        Drive.save(prefs.store)
    }

    private fun bootCount() =
        if (Build.VERSION.SDK_INT >= 24) Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0) else 0

    private companion object {
        const val KEY_SEEN = "lastSeen"
        const val KEY_BOOT = "bootCount"
    }
}

val Context.sawari get() = applicationContext as SawariApp
