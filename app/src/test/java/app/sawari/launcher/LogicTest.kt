package app.sawari.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun rebootIsAlwaysAStart() {
        assertTrue(Starts.rebooted(savedBoot = 4, boot = 5, savedElapsed = 100, elapsed = 9000))
        assertTrue(Starts.rebooted(savedBoot = 0, boot = 0, savedElapsed = 9000, elapsed = 100))
        assertFalse(Starts.rebooted(savedBoot = 5, boot = 5, savedElapsed = 100, elapsed = 9000))
        assertTrue(Starts.isNewStart(rebooted = true, gapMs = 0, thresholdMs = Starts.LONG_OFF_MS))
    }

    @Test fun relaunchWhileDrivingIsNotAStart() {
        assertFalse(Starts.isNewStart(rebooted = false, gapMs = 30_000, thresholdMs = 120_000))
        assertTrue(Starts.isNewStart(rebooted = false, gapMs = 120_000, thresholdMs = 120_000))
    }

    @Test fun tripAddsSpeedOverTime() {
        val t = TripMeter()
        for (s in 0..60) t.add(20f, s * 1000L) // 72 km/h for a minute
        assertEquals(1200.0, t.meters, .001)
    }

    @Test fun tripIgnoresParkedNoiseGapsAndRepeats() {
        val t = TripMeter()
        for (s in 0..60) t.add(.4f, s * 1000L)
        assertEquals(0.0, t.meters, 0.0)
        t.add(20f, 600_000) // out of a long tunnel
        t.add(20f, 600_000)
        assertEquals(0.0, t.meters, 0.0)
        t.add(20f, 601_000)
        assertEquals(20.0, t.meters, .001)
    }

    @Test fun formats() {
        assertEquals(100, Format.speed(27.78f, miles = false))
        assertEquals(62, Format.speed(27.78f, miles = true))
        assertEquals(0, Format.speed(.5f, miles = false))
        assertEquals("12.4 km", Format.distance(12_400.0, miles = false))
        assertEquals("10.0 mi", Format.distance(16_093.44, miles = true))
        assertEquals("59 min", Format.duration(59 * 60_000L))
        assertEquals("1 h 5 min", Format.duration(65 * 60_000L))
    }

    @Test fun everyHourHasASky() {
        for (h in 0..23) assertTrue(Format.sky(h) in 1..4)
        assertEquals(4, Format.sky(0))
        assertEquals(2, Format.sky(12))
    }
}
