package com.example.time

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Result of a single UDP SNTP (RFC 4330) clock synchronization query.
 *
 * @param serverHost Hostname of the NTP server that responded.
 * @param offsetMs Signed offset to add to [System.currentTimeMillis] to match NTP time.
 * @param roundTripMs Measured network round-trip latency in milliseconds.
 * @param syncedAtWallMs Local wall-clock timestamp when sync completed.
 */
data class NtpSyncResult(
    val serverHost: String,
    val offsetMs: Long,
    val roundTripMs: Long,
    val syncedAtWallMs: Long,
)

/**
 * Lightweight UDP SNTP client using standard [DatagramSocket] to measure device clock drift
 * against public NTP servers such as `pool.ntp.org`.
 */
class SntpClient(
    private val timeoutMs: Int = 3500,
    private val fallbackHosts: List<String> = listOf("pool.ntp.org", "time.google.com", "time.cloudflare.com"),
) {

    suspend fun sync(primaryHost: String = "pool.ntp.org"): Result<NtpSyncResult> =
        withContext(Dispatchers.IO) {
            val hostsToTry = buildList {
                add(primaryHost.trim())
                fallbackHosts.forEach { if (!contains(it)) add(it) }
            }.filter { it.isNotBlank() }

            var lastError: Throwable? = null
            for (host in hostsToTry) {
                try {
                    val result = queryHost(host)
                    return@withContext Result.success(result)
                } catch (t: Throwable) {
                    lastError = t
                }
            }
            Result.failure(lastError ?: IllegalStateException("Unable to reach any NTP server"))
        }

    private fun queryHost(host: String): NtpSyncResult {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            socket.soTimeout = timeoutMs

            val address = InetAddress.getByName(host)
            val requestWallMs = System.currentTimeMillis()
            val requestTicksMs = SystemClock.elapsedRealtime()
            val requestBuffer = buildRequestPacket(requestWallMs)
            val request = DatagramPacket(requestBuffer, requestBuffer.size, address, NTP_PORT)

            socket.send(request)

            // Use a dedicated receive buffer so stale request bytes cannot mask a truncated reply.
            val responseBuffer = ByteArray(NTP_PACKET_SIZE)
            val response = DatagramPacket(responseBuffer, responseBuffer.size)
            socket.receive(response)
            val responseTicksMs = SystemClock.elapsedRealtime()

            return parseResponsePacket(
                host = host,
                requestWallMs = requestWallMs,
                requestTicksMs = requestTicksMs,
                responseTicksMs = responseTicksMs,
                buffer = responseBuffer,
                length = response.length,
            )
        } finally {
            socket?.close()
        }
    }

    internal fun buildRequestPacket(requestWallMs: Long): ByteArray {
        val buffer = ByteArray(NTP_PACKET_SIZE)
        // LI = 0, VN = 3 (NTPv3), Mode = 3 (Client)
        buffer[0] = NTP_MODE_CLIENT_V3
        writeTimeStamp(buffer, TRANSMIT_TIME_OFFSET, requestWallMs)
        return buffer
    }

    internal fun parseResponsePacket(
        host: String,
        requestWallMs: Long,
        requestTicksMs: Long,
        responseTicksMs: Long,
        buffer: ByteArray,
        length: Int,
    ): NtpSyncResult {
        if (length < NTP_PACKET_SIZE || buffer.size < NTP_PACKET_SIZE) {
            throw IllegalStateException("Truncated NTP response (length=$length)")
        }

        val leap = (buffer[0].toInt() shr 6) and 0x03
        val mode = buffer[0].toInt() and 0x07
        val stratum = buffer[1].toInt() and 0xFF
        if (leap == 3 || (mode != 4 && mode != 5) || stratum == 0 || stratum > 15) {
            throw IllegalStateException("Invalid NTP response (leap=$leap, stratum=$stratum, mode=$mode)")
        }

        val originateTimeMs = readTimeStamp(buffer, ORIGINATE_TIME_OFFSET)
        val receiveTimeMs = readTimeStamp(buffer, RECEIVE_TIME_OFFSET)
        val transmitTimeMs = readTimeStamp(buffer, TRANSMIT_TIME_OFFSET)
        if (receiveTimeMs <= 0L || transmitTimeMs <= 0L) {
            throw IllegalStateException("Malformed NTP timestamps")
        }

        val elapsedMs = (responseTicksMs - requestTicksMs).coerceAtLeast(0L)
        val responseWallMs = requestWallMs + elapsedMs
        val t1 = if (originateTimeMs > 0L) originateTimeMs else requestWallMs
        val roundTripMs = (elapsedMs - (transmitTimeMs - receiveTimeMs)).coerceAtLeast(0L)
        val clockOffsetMs = ((receiveTimeMs - t1) + (transmitTimeMs - responseWallMs)) / 2L

        return NtpSyncResult(
            serverHost = host,
            offsetMs = clockOffsetMs,
            roundTripMs = roundTripMs,
            syncedAtWallMs = responseWallMs,
        )
    }

    internal fun read32(buffer: ByteArray, offset: Int): Long {
        val b0 = buffer[offset].toLong() and 0xFFL
        val b1 = buffer[offset + 1].toLong() and 0xFFL
        val b2 = buffer[offset + 2].toLong() and 0xFFL
        val b3 = buffer[offset + 3].toLong() and 0xFFL
        return (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
    }

    internal fun readTimeStamp(buffer: ByteArray, offset: Int): Long {
        val seconds = read32(buffer, offset)
        val fraction = read32(buffer, offset + 4)
        if (seconds == 0L && fraction == 0L) return 0L
        return (seconds - OFFSET_1900_TO_1970) * 1000L + (fraction * 1000L) / 0x100000000L
    }

    internal fun writeTimeStamp(buffer: ByteArray, offset: Int, timeMs: Long) {
        if (timeMs == 0L) {
            buffer.fill(0, offset, offset + 8)
            return
        }
        val seconds = timeMs / 1000L + OFFSET_1900_TO_1970
        val millis = timeMs % 1000L
        val fraction = (millis * 0x100000000L) / 1000L

        var idx = offset
        buffer[idx++] = (seconds shr 24).toByte()
        buffer[idx++] = (seconds shr 16).toByte()
        buffer[idx++] = (seconds shr 8).toByte()
        buffer[idx++] = seconds.toByte()

        buffer[idx++] = (fraction shr 24).toByte()
        buffer[idx++] = (fraction shr 16).toByte()
        buffer[idx++] = (fraction shr 8).toByte()
        buffer[idx] = fraction.toByte()
    }

    companion object {
        internal const val NTP_PORT = 123
        internal const val NTP_PACKET_SIZE = 48
        internal const val NTP_MODE_CLIENT_V3: Byte = 0x1B // 00 011 011 (LI=0, VN=3, Mode=3)

        internal const val ORIGINATE_TIME_OFFSET = 24
        internal const val RECEIVE_TIME_OFFSET = 32
        internal const val TRANSMIT_TIME_OFFSET = 40

        // Seconds between 1900-01-01 (NTP epoch) and 1970-01-01 (Unix epoch)
        private const val OFFSET_1900_TO_1970 = 2_208_988_800L
    }
}
