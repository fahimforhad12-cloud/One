package app.sawari.launcher

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.SystemClock

/** The current drive: speed, distance and time. */
object Drive {
    private val trip = TripMeter()
    private var startedAt = SystemClock.elapsedRealtime()
    private var lastFix = 0L
    private var lastSpeed = 0f
    private var previous: Location? = null
    var listener: (() -> Unit)? = null

    /** Metres per second, or null without a recent GPS fix. Never a stale number. */
    val speed: Float? get() = lastSpeed.takeIf { lastFix > 0 && SystemClock.elapsedRealtime() - lastFix < 5000 }
    val meters get() = trip.meters
    val elapsedMs get() = SystemClock.elapsedRealtime() - startedAt

    fun newDrive() {
        trip.reset()
        startedAt = SystemClock.elapsedRealtime()
        lastFix = 0
    }

    fun onFix(l: Location) {
        lastFix = SystemClock.elapsedRealtime()
        lastSpeed = if (l.hasSpeed()) l.speed else speedBetween(previous, l)
        previous = l
        trip.add(lastSpeed, l.elapsedRealtimeNanos / 1_000_000)
        listener?.invoke()
    }

    /** For receivers that report only a position. */
    private fun speedBetween(a: Location?, b: Location): Float {
        val s = ((b.elapsedRealtimeNanos - (a ?: return 0f).elapsedRealtimeNanos) / 1e9).toFloat()
        if (s !in .5f..5f) return 0f
        // Slower is position noise while parked, faster is a jump to a corrected position
        val now = (a.distanceTo(b) / s).takeIf { it in 2f..70f } ?: return 0f
        return if (lastSpeed > 0) (lastSpeed * 2 + now) / 3 else now // fix times are uneven
    }

    fun save(p: SharedPreferences) =
        p.edit().putFloat("tripMeters", trip.meters.toFloat()).putLong("tripStart", startedAt).apply()

    fun restore(p: SharedPreferences) {
        trip.meters = p.getFloat("tripMeters", 0f).toDouble()
        startedAt = p.getLong("tripStart", startedAt)
    }

    fun allowed(c: Context) =
        c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
}

/** Keeps measuring the drive while another app, such as maps, is on screen. */
class DriveService : Service(), LocationListener {
    private val manager by lazy { getSystemService(LocationManager::class.java) }
    private var listening = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        startForeground(1, notification())
        if (!Drive.allowed(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!listening) {
            try {
                manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0f, this)
                listening = true
            } catch (e: IllegalArgumentException) { // no GPS in this unit
                stopSelf()
            } catch (e: SecurityException) { // permission taken away meanwhile
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        manager.removeUpdates(this)
        super.onDestroy()
    }

    override fun onLocationChanged(l: Location) = Drive.onFix(l)

    // Android 10 and older call these, and crash if they are missing
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(p: String?, s: Int, b: Bundle?) {}
    override fun onProviderEnabled(p: String) {}
    override fun onProviderDisabled(p: String) {}

    @Suppress("DEPRECATION")
    private fun notification(): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel("drive", "Current drive", NotificationManager.IMPORTANCE_LOW))
            Notification.Builder(this, "drive")
        } else Notification.Builder(this)
        return b.setSmallIcon(R.drawable.ic_drive)
            .setContentTitle("Measuring your drive")
            .setContentText("Speed and distance from GPS. Nothing leaves this device.")
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, HomeActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .build()
    }

    companion object {
        fun start(c: Context) {
            if (!Drive.allowed(c)) return
            val i = Intent(c, DriveService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (e: IllegalStateException) { // left the screen meanwhile; the next visit starts it
            }
        }

        fun stop(c: Context) = c.stopService(Intent(c, DriveService::class.java))
    }
}
