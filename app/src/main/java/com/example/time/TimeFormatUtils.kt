package com.example.time

import java.util.Calendar
import java.util.Locale

data class ParsedTimeOfDay(
    val hour: Int,
    val minute: Int,
    val second: Int,
    val millis: Int,
) {
    fun format(): String = String.format(
        Locale.US,
        "%02d:%02d:%02d.%03d",
        hour,
        minute,
        second,
        millis,
    )
}

data class ResolvedTargetTime(
    val targetEpochMs: Long,
    val rolledOverTomorrow: Boolean,
    val formattedTime: String,
)

object TimeFormatUtils {

    private val TIME_REGEX = Regex("""^(\d{1,2}):(\d{2}):(\d{2})(?:\.(\d{1,3}))?$""")

    /**
     * Parses a 24-hour time string in `HH:MM:SS.mmm` format (fractional ms optional).
     */
    fun parseTimeOfDay(input: String): ParsedTimeOfDay? {
        val match = TIME_REGEX.matchEntire(input.trim()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val second = match.groupValues[3].toIntOrNull() ?: return null
        val rawMs = match.groupValues[4]
        val millis = if (rawMs.isEmpty()) {
            0
        } else {
            rawMs.padEnd(3, '0').toIntOrNull() ?: return null
        }

        if (hour !in 0..23 || minute !in 0..59 || second !in 0..59 || millis !in 0..999) {
            return null
        }
        return ParsedTimeOfDay(hour, minute, second, millis)
    }

    /**
     * Resolves a [ParsedTimeOfDay] against [nowEpochMs]. If the time has already passed today,
     * automatically rolls over to tomorrow.
     */
    fun resolveNextTargetEpoch(
        time: ParsedTimeOfDay,
        nowEpochMs: Long,
    ): ResolvedTargetTime {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, time.hour)
            set(Calendar.MINUTE, time.minute)
            set(Calendar.SECOND, time.second)
            set(Calendar.MILLISECOND, time.millis)
        }
        var rolledOver = false
        if (cal.timeInMillis <= nowEpochMs) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            rolledOver = true
        }
        return ResolvedTargetTime(
            targetEpochMs = cal.timeInMillis,
            rolledOverTomorrow = rolledOver,
            formattedTime = time.format(),
        )
    }

    /**
     * Formats an epoch millisecond timestamp as local 24-hour `HH:MM:SS.mmm`.
     */
    fun formatEpochTime(epochMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return String.format(
            Locale.US,
            "%02d:%02d:%02d.%03d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND),
            cal.get(Calendar.MILLISECOND),
        )
    }

    /**
     * Formats a remaining countdown duration in milliseconds as `HH:MM:SS.mmm`.
     */
    fun formatCountdown(remainingMs: Long): String {
        val clamped = remainingMs.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val minutes = (clamped % 3_600_000L) / 60_000L
        val seconds = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
    }

    /**
     * Formats a signed millisecond delta such as `+3 ms`, `-1 ms`, or `0 ms`.
     */
    fun formatSignedMs(ms: Long): String = when {
        ms > 0 -> "+$ms ms"
        else -> "$ms ms"
    }

    /**
     * Returns a target time string shifted forward by [offsetMs] from [nowEpochMs],
     * rounded neatly to the whole second when [roundToSecond] is true.
     */
    fun defaultFutureTimeString(
        nowEpochMs: Long,
        offsetMs: Long = 60_000L,
        roundToSecond: Boolean = true,
    ): String {
        val targetMs = if (roundToSecond) {
            ((nowEpochMs + offsetMs) / 1000L) * 1000L
        } else {
            nowEpochMs + offsetMs
        }
        return formatEpochTime(targetMs)
    }
}
