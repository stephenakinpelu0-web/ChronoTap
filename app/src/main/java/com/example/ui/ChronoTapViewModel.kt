package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChronoPreferences
import com.example.service.AccessibilityHelper
import com.example.service.AutoClickService
import com.example.time.FireResult
import com.example.time.PrecisionTapScheduler
import com.example.time.SntpClient
import com.example.time.TimeFormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class ChronoTapViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = ChronoPreferences(application)
    private val sntpClient = SntpClient()
    private val previewScheduler = PrecisionTapScheduler()
    private val idGenerator = AtomicLong(1L)
    private var lastObservedServiceFireId = 0L

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<ChronoTapUiState> = _uiState.asStateFlow()

    init {
        startClockTicker()
        observeAccessibilityService()
    }

    private fun createInitialState(): ChronoTapUiState {
        val savedNtp = preferences.loadNtpResult()
        val offsetMs = savedNtp?.offsetMs ?: 0L
        val nowCorrected = System.currentTimeMillis() + offsetMs
        val defaultTargetTime = TimeFormatUtils.defaultFutureTimeString(nowCorrected, offsetMs = 60_000L)
        val savedDuration = preferences.loadDurationMs(50L).coerceIn(10L, 2000L)
        val savedX = preferences.loadTargetX(540f)
        val savedY = preferences.loadTargetY(1120f)
        val enabled = AccessibilityHelper.isServiceEnabled(getApplication())

        return ChronoTapUiState(
            isAccessibilityEnabled = enabled,
            targetX = savedX.coerceAtLeast(0f),
            targetY = savedY.coerceAtLeast(0f),
            targetTimeInput = defaultTargetTime,
            durationInput = savedDuration.toString(),
            currentClockFormatted = TimeFormatUtils.formatEpochTime(nowCorrected),
            ntpSyncState = if (savedNtp != null) NtpSyncState.Synced(savedNtp) else NtpSyncState.Unsynced,
        )
    }

    private fun observeAccessibilityService() {
        viewModelScope.launch {
            AutoClickService.runtimeState.collect { svc ->
                val enabled = svc.isServiceConnected || AccessibilityHelper.isServiceEnabled(getApplication())
                val newFireResult = svc.lastFireResult
                val hasNewFire = svc.lastFireEventId > 0L &&
                    svc.lastFireEventId != lastObservedServiceFireId &&
                    newFireResult != null
                if (hasNewFire) {
                    lastObservedServiceFireId = svc.lastFireEventId
                }

                _uiState.update { current ->
                    val nextSchedule = when {
                        svc.isFiring && svc.lastFireResult != null ->
                            TapScheduleState.Firing(svc.lastFireResult)
                        svc.isArmed -> TapScheduleState.Armed(
                            targetEpochMs = svc.targetEpochMs,
                            targetFormatted = svc.targetFormatted,
                            rolledOverTomorrow = svc.rolledOverTomorrow,
                            xPx = svc.targetX,
                            yPx = svc.targetY,
                            durationMs = svc.durationMs,
                            totalWindowMs = svc.totalWindowMs,
                        )
                        hasNewFire -> TapScheduleState.Completed(newFireResult!!)
                        current.scheduleState is TapScheduleState.Armed && !previewScheduler.isScheduled ->
                            TapScheduleState.Idle
                        else -> current.scheduleState
                    }

                    val updatedLogs = if (hasNewFire) {
                        val res = newFireResult!!
                        val source = if (svc.lastDispatchSource == "TEST") TapSource.TEST else TapSource.SCHEDULED
                        val entry = TapLogEntry(
                            id = idGenerator.getAndIncrement(),
                            scheduledTimeFormatted = TimeFormatUtils.formatEpochTime(res.scheduledEpochMs),
                            actualTimeFormatted = TimeFormatUtils.formatEpochTime(res.actualFireEpochMs),
                            deltaMs = res.deltaMs,
                            xPx = res.xPx,
                            yPx = res.yPx,
                            durationMs = res.durationMs,
                            ntpOffsetAppliedMs = res.ntpOffsetAppliedMs,
                            source = source,
                            gestureSucceeded = svc.lastGestureSucceeded != false,
                        )
                        (listOf(entry) + current.logs).take(50)
                    } else {
                        current.logs
                    }

                    val pulse = if (hasNewFire) {
                        val res = newFireResult!!
                        TapPulseEvent(
                            eventId = svc.lastFireEventId,
                            xPx = res.xPx,
                            yPx = res.yPx,
                            deltaMs = res.deltaMs,
                            durationMs = res.durationMs,
                        )
                    } else {
                        current.lastPulseEvent
                    }

                    val statusMsg = if (hasNewFire) {
                        val res = newFireResult!!
                        if (svc.lastGestureSucceeded == false) {
                            "Gesture cancelled at (${res.xPx.toInt()}, ${res.yPx.toInt()})"
                        } else {
                            "Dispatched (${res.xPx.toInt()}, ${res.yPx.toInt()}) · Δ ${
                                TimeFormatUtils.formatSignedMs(res.deltaMs)
                            }"
                        }
                    } else {
                        current.statusBannerMessage
                    }

                    current.copy(
                        isAccessibilityEnabled = enabled,
                        isOverlayVisible = svc.isOverlayVisible,
                        isReticleLocked = if (svc.isServiceConnected) svc.isPositionLocked else current.isReticleLocked,
                        targetX = if (svc.isServiceConnected) svc.targetX else current.targetX,
                        targetY = if (svc.isServiceConnected) svc.targetY else current.targetY,
                        stageWidthPx = if (svc.isServiceConnected) svc.screenWidthPx.toFloat() else current.stageWidthPx,
                        stageHeightPx = if (svc.isServiceConnected) svc.screenHeightPx.toFloat() else current.stageHeightPx,
                        remainingCountdownMs = if (svc.isArmed) svc.remainingCountdownMs else current.remainingCountdownMs,
                        scheduleState = nextSchedule,
                        logs = updatedLogs,
                        lastPulseEvent = pulse,
                        hitCounter = if (hasNewFire) current.hitCounter + 1 else current.hitCounter,
                        statusBannerMessage = statusMsg,
                    )
                }
            }
        }
    }

    fun refreshAccessibilityStatus() {
        val enabled = AccessibilityHelper.isServiceEnabled(getApplication())
        _uiState.update { it.copy(isAccessibilityEnabled = enabled) }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                val snapshot = _uiState.value
                val nowCorrected = System.currentTimeMillis() + snapshot.ntpOffsetMs
                val formatted = TimeFormatUtils.formatEpochTime(nowCorrected)
                val parsed = TimeFormatUtils.parseTimeOfDay(snapshot.targetTimeInput)
                val rolledOver = parsed?.let {
                    TimeFormatUtils.resolveNextTargetEpoch(it, nowCorrected).rolledOverTomorrow
                } ?: false

                _uiState.update { current ->
                    current.copy(
                        currentClockFormatted = formatted,
                        rolledOverPreview = if (current.isArmedOrFiring) {
                            (current.scheduleState as? TapScheduleState.Armed)?.rolledOverTomorrow ?: false
                        } else {
                            rolledOver
                        },
                    )
                }
                delay(33L) // ~30 Hz live millisecond readout
            }
        }
    }

    fun selectTab(tab: ChronoTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun toggleFloatingTargetOverlay() {
        val service = AutoClickService.instance
        if (service == null) {
            _uiState.update {
                it.copy(statusBannerMessage = "Enable ChronoTap in Accessibility Settings first.")
            }
            AccessibilityHelper.openAccessibilitySettings(getApplication())
            return
        }

        val state = _uiState.value
        if (state.isOverlayVisible) {
            service.hideFloatingOverlay()
        } else {
            val durationMs = state.durationInput.toLongOrNull()?.coerceIn(10L, 2000L) ?: 50L
            service.showFloatingOverlay(
                targetTimeInput = state.targetTimeInput,
                durationMs = durationMs,
                ntpOffsetMs = state.ntpOffsetMs,
            )
            _uiState.update {
                it.copy(statusBannerMessage = "Floating reticle shown — switch to your target app.")
            }
        }
    }

    fun closeFloatingTargetOverlay() {
        AutoClickService.instance?.hideFloatingOverlay()
        _uiState.update { it.copy(showFloatingTargetOverlay = false) }
    }

    fun openAccessibilitySettings() {
        AccessibilityHelper.openAccessibilitySettings(getApplication())
    }

    fun onStageBoundsChanged(widthPx: Float, heightPx: Float) {
        if (widthPx <= 0f || heightPx <= 0f) return
        if (AutoClickService.isRunning) return
        _uiState.update { state ->
            val clampedX = state.targetX.coerceIn(0f, widthPx)
            val clampedY = state.targetY.coerceIn(0f, heightPx)
            state.copy(
                stageWidthPx = widthPx,
                stageHeightPx = heightPx,
                targetX = clampedX,
                targetY = clampedY,
            )
        }
    }

    fun updateReticlePosition(xPx: Float, yPx: Float) {
        val service = AutoClickService.instance
        if (service != null) {
            if (!AutoClickService.runtimeState.value.isPositionLocked) {
                service.updateTargetCoordinates(xPx, yPx)
            }
            return
        }
        _uiState.update { state ->
            if (state.isReticleLocked) return@update state
            val clampedX = xPx.coerceIn(0f, state.stageWidthPx.coerceAtLeast(1f))
            val clampedY = yPx.coerceIn(0f, state.stageHeightPx.coerceAtLeast(1f))
            preferences.saveTarget(clampedX, clampedY)
            state.copy(targetX = clampedX, targetY = clampedY)
        }
    }

    fun toggleReticleLock() {
        val service = AutoClickService.instance
        if (service != null) {
            service.setPositionLocked(!AutoClickService.runtimeState.value.isPositionLocked)
            return
        }
        _uiState.update { state ->
            val nextLocked = !state.isReticleLocked
            if (nextLocked) preferences.saveTarget(state.targetX, state.targetY)
            state.copy(isReticleLocked = nextLocked)
        }
    }

    fun lockAndCloseOverlay() {
        AutoClickService.instance?.setPositionLocked(true)
        _uiState.update { it.copy(isReticleLocked = true, showFloatingTargetOverlay = false) }
    }

    fun updateTargetTimeInput(value: String) {
        val state = _uiState.value
        val nowCorrected = System.currentTimeMillis() + state.ntpOffsetMs
        val parsed = TimeFormatUtils.parseTimeOfDay(value)
        val rolledOver = parsed?.let {
            TimeFormatUtils.resolveNextTargetEpoch(it, nowCorrected).rolledOverTomorrow
        } ?: false
        val durationMs = state.durationInput.toLongOrNull()?.coerceIn(10L, 2000L) ?: 50L
        AutoClickService.instance?.updatePendingScheduleConfig(value, durationMs, state.ntpOffsetMs)
        _uiState.update {
            it.copy(
                targetTimeInput = value,
                targetTimeError = null,
                rolledOverPreview = rolledOver,
            )
        }
    }

    fun applyQuickPreset(offsetMs: Long) {
        val state = _uiState.value
        val nowCorrected = System.currentTimeMillis() + state.ntpOffsetMs
        val targetString = TimeFormatUtils.defaultFutureTimeString(
            nowEpochMs = nowCorrected,
            offsetMs = offsetMs,
            roundToSecond = offsetMs >= 10_000L,
        )
        val durationMs = state.durationInput.toLongOrNull()?.coerceIn(10L, 2000L) ?: 50L
        AutoClickService.instance?.updatePendingScheduleConfig(targetString, durationMs, state.ntpOffsetMs)
        _uiState.update {
            it.copy(
                targetTimeInput = targetString,
                targetTimeError = null,
                rolledOverPreview = false,
            )
        }
    }

    fun updateDurationInput(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(4)
        val parsedDuration = digitsOnly.toLongOrNull()?.coerceIn(10L, 2000L) ?: 50L
        val state = _uiState.value
        AutoClickService.instance?.updatePendingScheduleConfig(
            state.targetTimeInput,
            parsedDuration,
            state.ntpOffsetMs,
        )
        _uiState.update {
            it.copy(durationInput = digitsOnly, durationError = null)
        }
    }

    fun syncNtpClock() {
        if (_uiState.value.ntpSyncState is NtpSyncState.Syncing) return
        val host = _uiState.value.ntpHost
        _uiState.update { it.copy(ntpSyncState = NtpSyncState.Syncing) }

        viewModelScope.launch {
            val result = sntpClient.sync(primaryHost = host)
            result.onSuccess { syncResult ->
                preferences.saveNtpResult(syncResult)
                val state = _uiState.value
                val durationMs = state.durationInput.toLongOrNull()?.coerceIn(10L, 2000L) ?: 50L
                AutoClickService.instance?.updatePendingScheduleConfig(
                    state.targetTimeInput,
                    durationMs,
                    syncResult.offsetMs,
                )
                _uiState.update {
                    it.copy(
                        ntpSyncState = NtpSyncState.Synced(syncResult),
                        statusBannerMessage = "Synced via ${syncResult.serverHost} (${TimeFormatUtils.formatSignedMs(syncResult.offsetMs)})",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        ntpSyncState = NtpSyncState.Failed(
                            err.localizedMessage ?: "Network timeout",
                        ),
                    )
                }
            }
        }
    }

    fun scheduleTap() {
        val state = _uiState.value
        val parsedTime = TimeFormatUtils.parseTimeOfDay(state.targetTimeInput)
        if (parsedTime == null) {
            _uiState.update {
                it.copy(targetTimeError = "Use 24-hour HH:MM:SS.mmm format (e.g. 14:30:00.250)")
            }
            return
        }

        val durationMs = state.durationInput.toLongOrNull()
        if (durationMs == null || durationMs !in 10L..2000L) {
            _uiState.update {
                it.copy(durationError = "Enter a hold duration between 10 and 2000 ms")
            }
            return
        }

        preferences.saveDurationMs(durationMs)
        preferences.saveTarget(state.targetX, state.targetY)

        val offsetMs = state.ntpOffsetMs
        val nowCorrected = System.currentTimeMillis() + offsetMs
        val resolved = TimeFormatUtils.resolveNextTargetEpoch(parsedTime, nowCorrected)

        val service = AutoClickService.instance
        if (service != null) {
            // Schedule inside the AccessibilityService so it fires on top of other apps
            service.scheduleTap(
                targetEpochMs = resolved.targetEpochMs,
                targetFormatted = resolved.formattedTime,
                rolledOverTomorrow = resolved.rolledOverTomorrow,
                durationMs = durationMs,
                ntpOffsetMs = offsetMs,
            )
            _uiState.update {
                it.copy(
                    targetTimeInput = resolved.formattedTime,
                    targetTimeError = null,
                    durationError = null,
                    statusBannerMessage = if (resolved.rolledOverTomorrow) {
                        "Armed via Accessibility for ${resolved.formattedTime} tomorrow"
                    } else {
                        "Armed via Accessibility for ${resolved.formattedTime}"
                    },
                )
            }
            return
        }

        // Service not enabled yet: prompt clearly and open Accessibility Settings
        _uiState.update {
            it.copy(
                targetTimeInput = resolved.formattedTime,
                statusBannerMessage = "Enable ChronoTap in Accessibility Settings to tap other apps.",
            )
        }
        AccessibilityHelper.openAccessibilitySettings(getApplication())
    }

    fun triggerTestTapNow() {
        val state = _uiState.value
        val durationMs = state.durationInput.toLongOrNull()?.coerceIn(10L, 2000L) ?: 50L
        val service = AutoClickService.instance
        if (service != null) {
            service.dispatchTestTapNow(durationMs, state.ntpOffsetMs)
            return
        }

        // Fallback local visual pulse when testing preview without Accessibility enabled
        val nowCorrected = System.currentTimeMillis() + state.ntpOffsetMs
        val result = FireResult(
            scheduledEpochMs = nowCorrected,
            actualFireEpochMs = nowCorrected,
            deltaMs = 0L,
            xPx = state.targetX,
            yPx = state.targetY,
            durationMs = durationMs,
            ntpOffsetAppliedMs = state.ntpOffsetMs,
        )
        val id = idGenerator.getAndIncrement()
        val entry = TapLogEntry(
            id = id,
            scheduledTimeFormatted = TimeFormatUtils.formatEpochTime(result.scheduledEpochMs),
            actualTimeFormatted = TimeFormatUtils.formatEpochTime(result.actualFireEpochMs),
            deltaMs = result.deltaMs,
            xPx = result.xPx,
            yPx = result.yPx,
            durationMs = result.durationMs,
            ntpOffsetAppliedMs = result.ntpOffsetAppliedMs,
            source = TapSource.TEST,
            gestureSucceeded = true,
        )
        _uiState.update { current ->
            current.copy(
                hitCounter = current.hitCounter + 1,
                lastPulseEvent = TapPulseEvent(id, result.xPx, result.yPx, 0L, durationMs),
                logs = (listOf(entry) + current.logs).take(50),
                statusBannerMessage = "Preview pulse at (${result.xPx.toInt()}, ${result.yPx.toInt()}). Enable Accessibility for real taps.",
            )
        }
    }

    fun cancelSchedule() {
        AutoClickService.instance?.cancelScheduledTap()
        previewScheduler.cancel()
        _uiState.update {
            it.copy(
                scheduleState = TapScheduleState.Idle,
                remainingCountdownMs = 0L,
                statusBannerMessage = "Scheduled tap cancelled",
            )
        }
    }

    fun resetHitCounter() {
        _uiState.update { it.copy(hitCounter = 0) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun consumeBannerMessage() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    override fun onCleared() {
        previewScheduler.cancel()
        super.onCleared()
    }
}
