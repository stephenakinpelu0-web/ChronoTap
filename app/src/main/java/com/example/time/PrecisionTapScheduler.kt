package com.example.time

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * Outcome emitted immediately when the scheduled tap fires.
 */
data class FireResult(
    val scheduledEpochMs: Long,
    val actualFireEpochMs: Long,
    val deltaMs: Long,
    val xPx: Float,
    val yPx: Float,
    val durationMs: Long,
    val ntpOffsetAppliedMs: Long,
)

/**
 * High-precision exact-time scheduler using coroutine delay down to the final [SPIN_WAIT_WINDOW_MS]
 * window, followed by a tight spin-wait loop against drift-corrected wall time.
 *
 * Uses a monotonic generation token so rapid cancel-and-reschedule calls can never allow a stale
 * job to emit ticks, fire, or overwrite the active schedule state.
 */
class PrecisionTapScheduler(
    private val clockProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val generationCounter = AtomicLong(0L)

    @Volatile
    private var scheduledJob: Job? = null

    val isScheduled: Boolean
        get() = scheduledJob?.isActive == true

    fun schedule(
        scope: CoroutineScope,
        targetEpochMs: Long,
        xPx: Float,
        yPx: Float,
        durationMs: Long,
        ntpOffsetMs: Long,
        onTick: (remainingMs: Long) -> Unit,
        onFiring: (FireResult) -> Unit,
        onCompleted: (FireResult) -> Unit,
    ) {
        val generation = generationCounter.incrementAndGet()
        scheduledJob?.cancel()
        scheduledJob = scope.launch(Dispatchers.Default) {
            try {
                // Phase 1: Coarse-to-fine coroutine delay until inside the spin-wait window.
                while (isActive && generationCounter.get() == generation) {
                    val nowCorrected = clockProvider() + ntpOffsetMs
                    val remaining = targetEpochMs - nowCorrected
                    if (remaining <= SPIN_WAIT_WINDOW_MS) {
                        break
                    }
                    onTick(remaining)
                    val sleepMs = when {
                        remaining > 1_000L -> 50L
                        remaining > 150L -> 16L
                        else -> (remaining - SPIN_WAIT_WINDOW_MS).coerceAtLeast(1L)
                    }
                    delay(sleepMs)
                }

                // Phase 2: Tight spin-wait for the final ~50 ms to maximize millisecond accuracy.
                while (isActive && generationCounter.get() == generation) {
                    val nowCorrected = clockProvider() + ntpOffsetMs
                    if (nowCorrected >= targetEpochMs) {
                        if (generationCounter.get() != generation) return@launch
                        val actual = nowCorrected
                        val result = FireResult(
                            scheduledEpochMs = targetEpochMs,
                            actualFireEpochMs = actual,
                            deltaMs = actual - targetEpochMs,
                            xPx = xPx,
                            yPx = yPx,
                            durationMs = durationMs,
                            ntpOffsetAppliedMs = ntpOffsetMs,
                        )
                        onTick(0L)
                        onFiring(result)
                        // Simulate exact tap hold duration before marking gesture complete.
                        delay(durationMs.coerceAtLeast(10L))
                        if (isActive && generationCounter.get() == generation) {
                            onCompleted(result)
                        }
                        return@launch
                    }
                    // Yield cooperatively without heavy OS scheduler sleep inside final window.
                    Thread.yield()
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun cancel() {
        generationCounter.incrementAndGet()
        scheduledJob?.cancel()
        scheduledJob = null
    }

    companion object {
        const val SPIN_WAIT_WINDOW_MS = 50L
    }
}
