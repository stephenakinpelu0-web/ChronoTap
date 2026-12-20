package com.example.data

import android.content.Context
import com.example.time.NtpSyncResult

/**
 * Lightweight SharedPreferences storage for retaining reticle coordinates, tap hold duration,
 * and last NTP sync measurement across app launches.
 */
class ChronoPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveTarget(xPx: Float, yPx: Float) {
        prefs.edit()
            .putFloat(KEY_TARGET_X, xPx)
            .putFloat(KEY_TARGET_Y, yPx)
            .apply()
    }

    fun loadTargetX(default: Float = 0f): Float = prefs.getFloat(KEY_TARGET_X, default)
    fun loadTargetY(default: Float = 0f): Float = prefs.getFloat(KEY_TARGET_Y, default)

    fun saveDurationMs(durationMs: Long) {
        prefs.edit().putLong(KEY_DURATION_MS, durationMs).apply()
    }

    fun loadDurationMs(default: Long = 50L): Long = prefs.getLong(KEY_DURATION_MS, default)

    fun saveNtpResult(result: NtpSyncResult) {
        prefs.edit()
            .putString(KEY_NTP_HOST, result.serverHost)
            .putLong(KEY_NTP_OFFSET_MS, result.offsetMs)
            .putLong(KEY_NTP_RTT_MS, result.roundTripMs)
            .putLong(KEY_NTP_SYNCED_AT, result.syncedAtWallMs)
            .apply()
    }

    fun loadNtpResult(): NtpSyncResult? {
        val syncedAt = prefs.getLong(KEY_NTP_SYNCED_AT, 0L)
        if (syncedAt <= 0L) return null
        return NtpSyncResult(
            serverHost = prefs.getString(KEY_NTP_HOST, "pool.ntp.org") ?: "pool.ntp.org",
            offsetMs = prefs.getLong(KEY_NTP_OFFSET_MS, 0L),
            roundTripMs = prefs.getLong(KEY_NTP_RTT_MS, 0L),
            syncedAtWallMs = syncedAt,
        )
    }

    companion object {
        private const val PREFS_NAME = "chronotap_prefs"
        private const val KEY_TARGET_X = "target_x"
        private const val KEY_TARGET_Y = "target_y"
        private const val KEY_DURATION_MS = "duration_ms"
        private const val KEY_NTP_HOST = "ntp_host"
        private const val KEY_NTP_OFFSET_MS = "ntp_offset_ms"
        private const val KEY_NTP_RTT_MS = "ntp_rtt_ms"
        private const val KEY_NTP_SYNCED_AT = "ntp_synced_at"
    }
}
