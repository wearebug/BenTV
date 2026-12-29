package cn.bentv.launcher.cast

import android.content.Context
import android.os.SystemClock
import cn.bentv.launcher.wallpaper.PhoneServer
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/** The TV as phones see it in 小柚投屏's device list: the name it advertises and the LAN address. */
data class CastDevice(val name: String, val ip: String)

/**
 * Reads 小柚投屏's own mDNS advertisement (_youplus._tcp, and _airplay._tcp beside it) on this
 * device: the service registers the name phones list it under ("小柚投屏_19") while 小柚投屏's
 * cast service runs, and drops it when the service stops. So an answer here is both the name to
 * show and the proof that casting is up; no answer means the service is not running.
 *
 * The query goes to the TV's own LAN address (and loopback) first, then as a multicast with the
 * QU bit so the service answers by unicast; any reply from another host on the LAN is ignored.
 */
object CastBeacon {
    /** How often the chip's owners ask again: the service takes a moment to register, and drops the name when it stops. */
    const val POLL_MS = 4_000L
    private val TYPES = listOf("_youplus._tcp.local", "_airplay._tcp.local")
    private const val TTL_MS = 1_100L
    private const val SELF_WAIT_MS = 350L
    private const val MAX_PACKET = 1_400

    /** Blocking; call on a background thread. Null when the name cannot be read or nothing answers. */
    fun probe(context: Context): CastDevice? {
        val ip = runCatching { PhoneServer.lanAddress(context) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val query = query()
        val buf = ByteArray(MAX_PACKET)
        val names = HashMap<String, String>()
        val start = SystemClock.uptimeMillis()
        val socket = runCatching { DatagramSocket() }.getOrNull() ?: return null
        socket.use { s ->
            runCatching { s.send(DatagramPacket(query, query.size, InetAddress.getByName(ip), 5353)) }
            runCatching { s.send(DatagramPacket(query, query.size, InetAddress.getLoopbackAddress(), 5353)) }
            var multicastSent = false
            while (true) {
                val elapsed = SystemClock.uptimeMillis() - start
                if (elapsed >= TTL_MS) break
                if (!multicastSent && elapsed >= SELF_WAIT_MS) {
                    multicastSent = true
                    runCatching { s.send(DatagramPacket(query, query.size, InetAddress.getByName("224.0.0.251"), 5353)) }
                }
                s.soTimeout = ((if (!multicastSent) SELF_WAIT_MS else TTL_MS) - elapsed).toInt().coerceAtLeast(1)
                val packet = DatagramPacket(buf, buf.size)
                try {
                    s.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (_: Exception) {
                    break
                }
                val from = packet.address?.hostAddress
                if (from != ip && packet.address?.isLoopbackAddress != true) continue
                parseNames(packet.data, packet.length, names)
                // The preferred type answered: no need to wait for the other one.
                names[TYPES.first()]?.let { return CastDevice(it, ip) }
                if (names.isNotEmpty() && SystemClock.uptimeMillis() - start >= SELF_WAIT_MS + 120) break
            }
        }
        for (type in TYPES) names[type]?.let { return CastDevice(it, ip) }
        return null
    }

    private fun query(): ByteArray {
        val out = ByteArrayOutputStream()
        // Header: id 0 (mDNS), flags 0, one question per type, no records.
        out.write(byteArrayOf(0, 0, 0, 0, 0, TYPES.size.toByte(), 0, 0, 0, 0, 0, 0))
        for (type in TYPES) {
            for (label in type.split('.')) {
                val b = label.toByteArray(Charsets.UTF_8)
                out.write(b.size)
                out.write(b)
            }
            out.write(0)
            // PTR (12), IN with the QU bit (0x8001): reply by unicast.
            out.write(byteArrayOf(0, 12, 0x80.toByte(), 0x01))
        }
        return out.toByteArray()
    }

    /** PTR records with a positive TTL name the advertised instance for their service type. */
    private fun parseNames(d: ByteArray, len: Int, into: MutableMap<String, String>) {
        if (len < 12) return
        val qd = u16(d, 4)
        val total = qd + u16(d, 6) + u16(d, 8) + u16(d, 10)
        var off = 12
        for (i in 0 until total) {
            val (name, next) = readName(d, off, len) ?: return
            off = next
            if (i < qd) {
                off += 4
                if (off > len) return
                continue
            }
            if (off + 10 > len) return
            val type = u16(d, off)
            val ttl = (u32(d, off + 4))
            val rdlen = u16(d, off + 8)
            val rdStart = off + 10
            val rdEnd = rdStart + rdlen
            if (rdEnd > len) return
            off = rdEnd
            if (type != 12) continue
            val key = name.joinToString(".").lowercase()
            val service = TYPES.firstOrNull { it == key } ?: continue
            // TTL 0 is the goodbye packet sent when the service goes away.
            if (ttl == 0L) { into.remove(service); continue }
            val (instance, _) = readName(d, rdStart, rdEnd) ?: continue
            instance.firstOrNull()?.let { into[service] = it }
        }
    }

    /** A DNS name (labels, with compression pointers) and the offset right after it. */
    private fun readName(d: ByteArray, start: Int, len: Int): Pair<List<String>, Int>? {
        val labels = ArrayList<String>()
        var i = start
        var after = -1
        var jumps = 0
        while (true) {
            if (i >= len) return null
            val n = d[i].toInt() and 0xff
            if (n == 0) {
                i++
                break
            }
            if (n and 0xc0 == 0xc0) {
                if (i + 1 >= len) return null
                val ptr = ((n and 0x3f) shl 8) or (d[i + 1].toInt() and 0xff)
                if (after < 0) after = i + 2
                if (++jumps > 16 || ptr >= len) return null
                i = ptr
                continue
            }
            if (n and 0xc0 != 0 || i + 1 + n > len) return null
            labels.add(String(d, i + 1, n, Charsets.UTF_8))
            if (labels.size > 16) return null
            i += 1 + n
        }
        return labels to (if (after >= 0) after else i)
    }

    private fun u16(d: ByteArray, o: Int): Int = ((d[o].toInt() and 0xff) shl 8) or (d[o + 1].toInt() and 0xff)

    private fun u32(d: ByteArray, o: Int): Long =
        ((d[o].toLong() and 0xff) shl 24) or ((d[o + 1].toLong() and 0xff) shl 16) or
            ((d[o + 2].toLong() and 0xff) shl 8) or (d[o + 3].toLong() and 0xff)
}
