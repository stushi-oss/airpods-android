package app.airpodsandroid.corelab.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleAdvertisementParserTest {
    // Public fixed fixture from d4rken-org/capod at 60e5603; contains no MAC, key, or serial.
    private val publicPro3 = "07 19 01 27 20 0B 99 8F 11 00 05 43 A8 85 17 07 FF 41 62 2C FE 5E 20 08 1A 52 40"
        .split(" ").map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun publicFixedPro3FixtureProducesCandidates() {
        val parsed = AppleAdvertisementParser.parse(publicPro3)
        assertEquals("AirPods Pro 3", parsed.modelCandidate)
        assertTrue(parsed.fields.any { it.contains("左耳电量候选：90%") })
        assertTrue(parsed.fields.any { it.contains("右耳电量候选：90%") })
        assertTrue(parsed.fields.any { it.contains("盒电量候选：无值/断开") })
        assertTrue(parsed.fields.any { it.contains("两套公开映射一致") })
    }

    @Test
    fun unknownFormatRetainsOnlyRawPayload() {
        val parsed = AppleAdvertisementParser.parse(byteArrayOf(1, 2, 3, 4))
        assertEquals("01 02 03 04", parsed.payloadHex)
        assertTrue(parsed.fields.isEmpty())
        assertTrue(parsed.classification.contains("不推测"))
    }

    @Test
    fun disputedNibbleIsNotTurnedIntoPercent() {
        val changed = publicPro3.copyOf().also { it[6] = 0xBB.toByte() }
        val parsed = AppleAdvertisementParser.parse(changed)
        assertTrue(parsed.fields.any { it.contains("来源冲突") })
    }
}
