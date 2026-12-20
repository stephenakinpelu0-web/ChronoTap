package com.example

import com.example.time.FireResult
import com.example.time.PrecisionTapScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class PrecisionTapSchedulerTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun schedule_firesNearExactMillisecondTarget() {
        val scheduler = PrecisionTapScheduler()
        val fireLatch = CountDownLatch(1)
        val completeLatch = CountDownLatch(1)
        val resultRef = AtomicReference<FireResult?>()

        val target = System.currentTimeMillis() + 140L
        scheduler.schedule(
            scope = scope,
            targetEpochMs = target,
            xPx = 540f,
            yPx = 1120f,
            durationMs = 40L,
            ntpOffsetMs = 0L,
            onTick = {},
            onFiring = {
                resultRef.set(it)
                fireLatch.countDown()
            },
            onCompleted = { completeLatch.countDown() },
        )

        assertTrue("Expected tap to fire within 1s", fireLatch.await(1, TimeUnit.SECONDS))
        assertTrue("Expected tap hold completion within 1s", completeLatch.await(1, TimeUnit.SECONDS))

        val result = resultRef.get()
        assertNotNull(result)
        assertEquals(540f, result!!.xPx)
        assertEquals(1120f, result.yPx)
        assertTrue("Tap should not fire early: delta=${result.deltaMs}", result.deltaMs >= 0L)
        assertTrue("Expected tight precision (<= 25 ms) but got ${result.deltaMs} ms", result.deltaMs <= 25L)
    }

    @Test
    fun schedule_pastTargetFiresImmediatelyWithoutHanging() {
        val scheduler = PrecisionTapScheduler()
        val fireLatch = CountDownLatch(1)
        val target = System.currentTimeMillis() - 500L

        scheduler.schedule(
            scope = scope,
            targetEpochMs = target,
            xPx = 100f,
            yPx = 200f,
            durationMs = 15L,
            ntpOffsetMs = 0L,
            onTick = {},
            onFiring = { fireLatch.countDown() },
            onCompleted = {},
        )

        assertTrue("Past target should fire immediately", fireLatch.await(500, TimeUnit.MILLISECONDS))
    }

    @Test
    fun cancel_preventsFiringAndCompletionCallbacks() {
        val scheduler = PrecisionTapScheduler()
        val fired = AtomicInteger(0)
        val completed = AtomicInteger(0)
        val target = System.currentTimeMillis() + 200L

        scheduler.schedule(
            scope = scope,
            targetEpochMs = target,
            xPx = 0f,
            yPx = 0f,
            durationMs = 50L,
            ntpOffsetMs = 0L,
            onTick = {},
            onFiring = { fired.incrementAndGet() },
            onCompleted = { completed.incrementAndGet() },
        )

        Thread.sleep(40L)
        scheduler.cancel()
        assertFalse(scheduler.isScheduled)

        Thread.sleep(260L)
        assertEquals("Cancelled tap must not fire", 0, fired.get())
        assertEquals("Cancelled tap must not complete", 0, completed.get())
    }

    @Test
    fun rapidReschedule_onlyLatestScheduleFires() {
        val scheduler = PrecisionTapScheduler()
        val fireCount = AtomicInteger(0)
        val lastFired = AtomicReference<FireResult?>()
        val latch = CountDownLatch(1)

        val now = System.currentTimeMillis()
        // Rapidly reschedule 5 times; only the final target (x=500) should ever fire.
        for (i in 1..5) {
            scheduler.schedule(
                scope = scope,
                targetEpochMs = now + 90L + (i * 25L),
                xPx = (i * 100).toFloat(),
                yPx = 400f,
                durationMs = 20L,
                ntpOffsetMs = 0L,
                onTick = {},
                onFiring = {
                    fireCount.incrementAndGet()
                    lastFired.set(it)
                    latch.countDown()
                },
                onCompleted = {},
            )
        }

        assertTrue("Expected final schedule to fire", latch.await(1, TimeUnit.SECONDS))
        Thread.sleep(200L)
        assertEquals("Only the latest schedule should fire", 1, fireCount.get())
        assertEquals(500f, lastFired.get()!!.xPx)
    }

    @Test
    fun schedule_appliesPositiveNtpOffsetCorrectly() {
        val scheduler = PrecisionTapScheduler()
        val latch = CountDownLatch(1)
        val startWall = System.currentTimeMillis()
        val offsetMs = 200L
        // Target is +320ms in NTP time, which is only +120ms in local wall time with +200ms offset.
        val targetNtp = startWall + offsetMs + 120L
        val firedAtWall = AtomicReference<Long?>(null)

        scheduler.schedule(
            scope = scope,
            targetEpochMs = targetNtp,
            xPx = 10f,
            yPx = 20f,
            durationMs = 15L,
            ntpOffsetMs = offsetMs,
            onTick = {},
            onFiring = {
                firedAtWall.set(System.currentTimeMillis())
                latch.countDown()
            },
            onCompleted = {},
        )

        assertTrue("NTP-adjusted tap should fire quickly", latch.await(800, TimeUnit.MILLISECONDS))
        val elapsedWall = firedAtWall.get()!! - startWall
        assertTrue(
            "Expected wall elapsed around 120 ms (got $elapsedWall ms)",
            elapsedWall in 105L..220L,
        )
    }
}
