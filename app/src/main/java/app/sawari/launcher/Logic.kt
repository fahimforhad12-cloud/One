package app.sawari.launcher

import java.util.Locale
import kotlin.math.roundToInt

/** Decisions that need no Android classes, so they can be unit tested. */
object Starts {
    const val LONG_OFF_MS = 10 * 60_000L

    /** Whether waking after [gapMs] counts as a new start of the car. */
    fun isNewStart(rebooted: Boolean, gapMs: Long, thresholdMs: Long) = rebooted || gapMs >= thresholdMs

    /** The monotonic clock restarts at boot, so a clock behind the saved one also means a reboot. */
    fun rebooted(savedBoot: Int, boot: Int, savedElapsed: Long, elapsed: Long) =
        savedBoot != boot || elapsed < savedElapsed
}

/** Adds up distance from GPS speed, which is steadier than position when parked or between buildings. */
class TripMeter(var meters: Double = 0.0) {
    private var lastMs = -1L

    fun add(speedMps: Float, timeMs: Long) {
        val dt = timeMs - lastMs
        if (lastMs >= 0 && dt in 1..5000 && speedMps >= MIN_SPEED) meters += speedMps * dt / 1000.0
        if (dt > 0) lastMs = timeMs
    }

    fun reset() {
        meters = 0.0
        lastMs = -1
    }

    companion object {
        const val MIN_SPEED = 0.8f // below this, GPS noise looks like movement
    }
}

object Format {
    fun speed(mps: Float, miles: Boolean): Int =
        if (mps < TripMeter.MIN_SPEED) 0 else (mps * if (miles) 2.23694f else 3.6f).roundToInt()

    fun distance(meters: Double, miles: Boolean): String =
        String.format(Locale.US, if (miles) "%.1f mi" else "%.1f km", meters / if (miles) 1609.344 else 1000.0)

    fun duration(ms: Long): String {
        val min = (ms / 60_000).coerceAtLeast(0)
        return if (min < 60) "$min min" else "${min / 60} h ${min % 60} min"
    }

    fun greeting(hour: Int) = when (hour) {
        in 4..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    /** Index into [Prefs.SKIES]. */
    fun sky(hour: Int) = when (hour) {
        in 5..7 -> 1
        in 8..16 -> 2
        in 17..19 -> 3
        else -> 4
    }
}
