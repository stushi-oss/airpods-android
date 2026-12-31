package app.airpodsandroid.corelab.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AapReadOnlyParserTest {
    private fun bytes(value: String): ByteArray =
        value.split(" ").filter { it.isNotBlank() }.map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun parsesPublishedBatteryExample() {
        val frame = AapReadOnlyParser.parse(
            bytes("04 00 04 00 04 00 03 02 01 64 02 01 04 01 63 01 01 08 01 11 02 01")
        ) as AapReadOnlyFrame.Battery
        assertEquals(100, frame.components.getValue("right").levelPercent)
        assertEquals("放电", frame.components.getValue("right").statusLabel)
        assertEquals(99, frame.components.getValue("left").levelPercent)
        assertEquals("充电", frame.components.getValue("left").statusLabel)
        assertEquals(17, frame.components.getValue("case").levelPercent)
    }

    @Test
    fun parsesCurrentModeWithoutSendingAnything() {
        val frame = AapReadOnlyParser.parse(bytes("04 00 04 00 09 00 0d 04 00 00 00"))
            as AapReadOnlyFrame.ListeningMode
        assertEquals(4, frame.value)
        assertEquals("自适应", frame.label)
    }

    @Test
    fun handshakeResponseRetainsOnlyItsSafeRawResponse() {
        val raw = bytes("01 00 04 00 00 00 01 00 03 00 00 00 00 00 00 00 00 00")
        val frame = AapReadOnlyParser.parse(raw) as AapReadOnlyFrame.ConnectResponse
        assertEquals(0, frame.status)
        assertEquals(1, frame.major)
        assertEquals(3, frame.minor)
        assertEquals(raw.toList(), bytes(frame.rawHex).toList())
    }

    @Test
    fun parsesEarPlacement() {
        val frame = AapReadOnlyParser.parse(bytes("04 00 04 00 06 00 00 02"))
            as AapReadOnlyFrame.EarDetection
        assertEquals("在耳", frame.primary)
        assertEquals("在盒", frame.secondary)
    }

    @Test
    fun metadataBodyIsNeverRetainedInDisplayModel() {
        val secretLikeBody = "53 45 43 52 45 54 2d 53 45 52 49 41 4c"
        val frame = AapReadOnlyParser.parse(bytes("04 00 04 00 1d 00 $secretLikeBody"))
        assertTrue(frame is AapReadOnlyFrame.Other)
        val display = frame.toString()
        assertFalse(display.contains("53, 45"))
        assertFalse(display.contains("SECRET"))
        assertTrue(display.contains("0x001d"))
    }

    @Test
    fun malformedBatteryIsWithheld() {
        val frame = AapReadOnlyParser.parse(bytes("04 00 04 00 04 00 03 02 01 64 02"))
        assertTrue(frame is AapReadOnlyFrame.Other)
        assertTrue(frame.toString().contains("电量包计数或长度无效"))
    }

    @Test
    fun outboundPacketsContainNoControlWrite() {
        assertEquals(16, AapReadOnlyPackets.handshake.size)
        assertEquals(2, AapReadOnlyPackets.notifications.size)
        val baseline = AapReadOnlyPackets.defaultOutbound()
        assertEquals(3, baseline.size)
        assertTrue(baseline.all { it.size >= 6 })
        assertTrue(baseline.none { it[4] == 0x09.toByte() })
        assertTrue(baseline.none { it[4] == 0x30.toByte() })
        assertTrue(baseline.none { it[4] == 0x31.toByte() })
        assertTrue(baseline.none { it[4] == 0x4D.toByte() })
        assertEquals(0x4D, AapReadOnlyPackets.optionalInitExt[4].toInt() and 0xFF)
        assertTrue(
            AapReadOnlyPackets.optionalInitExt[4] != 0x09.toByte() &&
                AapReadOnlyPackets.optionalInitExt[4] != 0x30.toByte() &&
                AapReadOnlyPackets.optionalInitExt[4] != 0x31.toByte()
        )
    }
}
