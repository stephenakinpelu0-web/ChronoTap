package com.example

import com.example.time.TimeFormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TimeFormatUtilsTest {

    @Test
    fun parseTimeOfDay_validWithMillis() {
        val parsed = TimeFormatUtils.parseTimeOfDay("14:30:05.250")
        assertNotNull(parsed)
        assertEquals(14, parsed!!.hour)
        assertEquals(30, parsed.minute)
        assertEquals(5, parsed.second)
        assertEquals(250, parsed.millis)
        assertEquals("14:30:05.250", parsed.format())
    }

    @Test
    fun parseTimeOfDay_padsShortFraction() {
        val parsed = TimeFormatUtils.parseTimeOfDay("09:05:01.4")
        assertNotNull(parsed)
        assertEquals(400, parsed!!.millis)
        assertEquals("09:05:01.400", parsed.format())
    }

    @Test
    fun parseTimeOfDay_rejectsOutOfRangeValues() {
        assertNull(TimeFormatUtils.parseTimeOfDay("24:00:00.000"))
        assertNull(TimeFormatUtils.parseTimeOfDay("12:60:00.000"))
        assertNull(TimeFormatUtils.parseTimeOfDay("12:00:60.000"))
        assertNull(TimeFormatUtils.parseTimeOfDay("bad-input"))
    }

    @Test
    fun resolveNextTargetEpoch_sameDayWhenInFuture() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val parsed = TimeFormatUtils.parseTimeOfDay("10:05:00.250")!!
        val resolved = TimeFormatUtils.resolveNextTargetEpoch(parsed, base)
        assertFalse(resolved.rolledOverTomorrow)
        assertEquals(300_250L, resolved.targetEpochMs - base)
    }

    @Test
    fun resolveNextTargetEpoch_rollsOverToTomorrowWhenPassed() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val parsed = TimeFormatUtils.parseTimeOfDay("09:59:59.999")!!
        val resolved = TimeFormatUtils.resolveNextTargetEpoch(parsed, base)
        assertTrue(resolved.rolledOverTomorrow)
        assertEquals(86_399_999L, resolved.targetEpochMs - base)
    }

    @Test
    fun formatCountdown_formatsZeroAndPositiveDurations() {
        assertEquals("00:00:00.000", TimeFormatUtils.formatCountdown(0L))
        assertEquals("00:00:00.000", TimeFormatUtils.formatCountdown(-50L))
        assertEquals("01:02:03.456", TimeFormatUtils.formatCountdown(3_723_456L))
    }

    @Test
    fun formatSignedMs_handlesPositiveZeroNegative() {
        assertEquals("+12 ms", TimeFormatUtils.formatSignedMs(12L))
        assertEquals("0 ms", TimeFormatUtils.formatSignedMs(0L))
        assertEquals("-7 ms", TimeFormatUtils.formatSignedMs(-7L))
    }

    @Test
    fun resolveNextTargetEpoch_handlesMidnightRolloverCleanly() {
        val lateNight = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 23, 59, 59)
            set(Calendar.MILLISECOND, 500)
        }.timeInMillis
        val parsed = TimeFormatUtils.parseTimeOfDay("00:00:00.100")!!
        val resolved = TimeFormatUtils.resolveNextTargetEpoch(parsed, lateNight)
        assertTrue(resolved.rolledOverTomorrow)
        assertEquals(600L, resolved.targetEpochMs - lateNight)
    }

    @Test
    fun parseTimeOfDay_handlesWhitespaceAndRejectsFourDigitFraction() {
        val parsed = TimeFormatUtils.parseTimeOfDay("  08:09:10.05  ")
        assertNotNull(parsed)
        assertEquals(50, parsed!!.millis)
        assertNull(TimeFormatUtils.parseTimeOfDay("08:09:10.1234"))
        assertNull(TimeFormatUtils.parseTimeOfDay(""))
    }
}
