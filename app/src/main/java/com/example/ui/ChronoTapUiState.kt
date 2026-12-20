package com.example.ui

import com.example.time.FireResult
import com.example.time.NtpSyncResult

enum class ChronoTab {
    CONTROL,
    TARGET,
    LOG,
}

sealed interface NtpSyncState {
    data object Unsynced : NtpSyncState
    data object Syncing : NtpSyncState
    data class Synced(val result: NtpSyncResult) : NtpSyncState
    data class Failed(val message: String) : NtpSyncState
}

sealed interface TapScheduleState {
    data object Idle : TapScheduleState

    data class Armed(
        val targetEpochMs: Long,
        val targetFormatted: String,
        val rolledOverTomorrow: Boolean,
        val xPx: Float,
        val yPx: Float,
        val durationMs: Long,
        val totalWindowMs: Long,
    ) : TapScheduleState

    data class Firing(
        val result: FireResult,
    ) : TapScheduleState

    data class Completed(
        val result: FireResult,
    ) : TapScheduleState
}

enum class TapSource {
    SCHEDULED,
    TEST,
}

data class TapLogEntry(
    val id: Long,
    val scheduledTimeFormatted: String,
    val actualTimeFormatted: String,
    val deltaMs: Long,
    val xPx: Float,
    val yPx: Float,
    val durationMs: Long,
    val ntpOffsetAppliedMs: Long,
    val source: TapSource,
    val gestureSucceeded: Boolean = true,
)

data class TapPulseEvent(
    val eventId: Long,
    val xPx: Float,
    val yPx: Float,
    val deltaMs: Long,
    val durationMs: Long,
)

data class ChronoTapUiState(
    val selectedTab: ChronoTab = ChronoTab.CONTROL,
    val isAccessibilityEnabled: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val showFloatingTargetOverlay: Boolean = false,
    val isReticleLocked: Boolean = false,
    val targetX: Float = 540f,
    val targetY: Float = 1120f,
    val stageWidthPx: Float = 1080f,
    val stageHeightPx: Float = 2400f,
    val targetTimeInput: String = "",
    val targetTimeError: String? = null,
    val durationInput: String = "50",
    val durationError: String? = null,
    val rolledOverPreview: Boolean = false,
    val currentClockFormatted: String = "00:00:00.000",
    val remainingCountdownMs: Long = 0L,
    val ntpSyncState: NtpSyncState = NtpSyncState.Unsynced,
    val ntpHost: String = "pool.ntp.org",
    val scheduleState: TapScheduleState = TapScheduleState.Idle,
    val lastPulseEvent: TapPulseEvent? = null,
    val hitCounter: Int = 0,
    val logs: List<TapLogEntry> = emptyList(),
    val statusBannerMessage: String? = null,
) {
    val ntpOffsetMs: Long
        get() = (ntpSyncState as? NtpSyncState.Synced)?.result?.offsetMs ?: 0L

    val isArmedOrFiring: Boolean
        get() = scheduleState is TapScheduleState.Armed || scheduleState is TapScheduleState.Firing

    val averageAbsDeltaMs: Double?
        get() = if (logs.isEmpty()) null else logs.map { kotlin.math.abs(it.deltaMs) }.average()

    val bestAbsDeltaMs: Long?
        get() = logs.minOfOrNull { kotlin.math.abs(it.deltaMs) }
}
