package com.example

import com.example.time.SntpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SntpClientTest {

    private val client = SntpClient()

    @Test
    fun buildRequestPacket_setsValidClientHeaderAndTimestamp() {
        val nowMs = 1_760_000_000_123L
        val packet = client.buildRequestPacket(nowMs)
        assertEquals(SntpClient.NTP_PACKET_SIZE, packet.size)
        assertEquals(SntpClient.NTP_MODE_CLIENT_V3, packet[0])

        val decodedTx = client.readTimeStamp(packet, SntpClient.TRANSMIT_TIME_OFFSET)
        assertTrue(
            "Expected round-trip timestamp within 1ms (got $decodedTx vs $nowMs)",
            abs(decodedTx - nowMs) <= 1L,
        )
    }

    @Test
    fun parseResponsePacket_computesExpectedOffsetAndRtt() {
        val requestWall = 1_760_000_000_000L
        val requestTicks = 10_000L
        val responseTicks = 10_040L // 40ms total elapsed

        // Simulate server whose clock is +250ms ahead of device and took 10ms processing
        val serverReceive = requestWall + 250L + 15L
        val serverTransmit = serverReceive + 10L

        val response = ByteArray(SntpClient.NTP_PACKET_SIZE)
        response[0] = 0x1C.toByte() // LI=0, VN=3, Mode=4 (Server)
        response[1] = 2 // Stratum 2
        client.writeTimeStamp(response, SntpClient.ORIGINATE_TIME_OFFSET, requestWall)
        client.writeTimeStamp(response, SntpClient.RECEIVE_TIME_OFFSET, serverReceive)
        client.writeTimeStamp(response, SntpClient.TRANSMIT_TIME_OFFSET, serverTransmit)

        val result = client.parseResponsePacket(
            host = "pool.ntp.org",
            requestWallMs = requestWall,
            requestTicksMs = requestTicks,
            responseTicksMs = responseTicks,
            buffer = response,
            length = response.size,
        )

        assertEquals("pool.ntp.org", result.serverHost)
        assertTrue("Expected RTT around 30ms (got ${result.roundTripMs})", abs(result.roundTripMs - 30L) <= 2L)
        assertTrue("Expected offset around +250ms (got ${result.offsetMs})", abs(result.offsetMs - 250L) <= 2L)
    }

    @Test(expected = IllegalStateException::class)
    fun parseResponsePacket_rejectsTruncatedPacket() {
        val buffer = ByteArray(20)
        client.parseResponsePacket("pool.ntp.org", 1_000L, 100L, 110L, buffer, 20)
    }

    @Test(expected = IllegalStateException::class)
    fun parseResponsePacket_rejectsKissOfDeathStratumZero() {
        val buffer = ByteArray(SntpClient.NTP_PACKET_SIZE)
        buffer[0] = 0x1C.toByte()
        buffer[1] = 0 // KoD
        client.writeTimeStamp(buffer, SntpClient.RECEIVE_TIME_OFFSET, 1_760_000_000_000L)
        client.writeTimeStamp(buffer, SntpClient.TRANSMIT_TIME_OFFSET, 1_760_000_000_005L)
        client.parseResponsePacket("pool.ntp.org", 1_760_000_000_000L, 100L, 110L, buffer, buffer.size)
    }

    @Test(expected = IllegalStateException::class)
    fun parseResponsePacket_rejectsUnsynchronizedLeapIndicator() {
        val buffer = ByteArray(SntpClient.NTP_PACKET_SIZE)
        buffer[0] = 0xDC.toByte() // LI=3 (alarm), VN=3, Mode=4
        buffer[1] = 2
        client.writeTimeStamp(buffer, SntpClient.RECEIVE_TIME_OFFSET, 1_760_000_000_000L)
        client.writeTimeStamp(buffer, SntpClient.TRANSMIT_TIME_OFFSET, 1_760_000_000_005L)
        client.parseResponsePacket("pool.ntp.org", 1_760_000_000_000L, 100L, 110L, buffer, buffer.size)
    }

    @Test(expected = IllegalStateException::class)
    fun parseResponsePacket_rejectsZeroTimestamps() {
        val buffer = ByteArray(SntpClient.NTP_PACKET_SIZE)
        buffer[0] = 0x1C.toByte()
        buffer[1] = 2
        client.parseResponsePacket("pool.ntp.org", 1_760_000_000_000L, 100L, 110L, buffer, buffer.size)
    }
}
