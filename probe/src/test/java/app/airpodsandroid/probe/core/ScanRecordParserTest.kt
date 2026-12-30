package app.airpodsandroid.probe.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class ScanRecordParserTest {
    @Test
    fun preservesAppleManufacturerValueAndRedactsLocalNameInPlace() {
        val secretName = "OwnerPrivateAirPods".toByteArray()
        val appleValue = byteArrayOf(0x4C, 0x00, 0x01, 0x02, 0x03, 0xAA.toByte())
        val raw = ad(0x01, byteArrayOf(0x06)) +
            ad(0x09, secretName) +
            ad(0xFF, appleValue)

        val parsed = ScanRecordParser.parseAndSanitize(raw)
        val apple = parsed.appleManufacturer

        assertNotNull(apple)
        assertEquals("4c00010203aa", apple!!.manufacturerDataHex)
        assertEquals("010203aa", apple.payloadHex)
        assertEquals(6, apple.rawLength)
        assertEquals(4, apple.payloadLength)
        assertEquals("07ff4c00010203aa", apple.rawAdStructureHex)
        assertTrue(parsed.localNameRedacted)
        assertEquals(raw.size, parsed.rawScanRecordLength)
        assertFalse(parsed.rawScanRecordHex.contains(secretName.toHex()))
        assertTrue(parsed.rawScanRecordHex.contains("09" + "00".repeat(secretName.size)))
        assertFalse(parsed.malformedAdStructure)
    }

    @Test
    fun eventFieldsUseOnlyAliasAndRawAppleBytes() {
        val apple = ad(0xFF, byteArrayOf(0x4C, 0x00, 0x11, 0x22))
        val record = ScanRecordParser.parseAndSanitize(apple)
        val observation = BleObservation(
            sessionAlias = "A1",
            rssiDbm = -63,
            observedMonotonicNanos = 1234L,
            observedUtc = "2026-12-31T01:02:03Z",
            addressType = "random",
            connectable = true,
            legacy = true,
            callbackType = 1,
            primaryPhy = 1,
            secondaryPhy = 0,
            txPower = 127,
        )

        val fields = BleEventFields.build(observation, record)

        assertEquals("A1", fields["addressAlias"])
        assertEquals("4c001122", fields["appleManufacturerDataHex"])
        assertEquals(true, fields["appleManufacturerPresent"])
        assertFalse(fields.keys.any { it.equals("address", ignoreCase = true) })
        assertEquals("05ff4c001122", fields["rawScanRecordHex"])
    }

    @Test
    fun incompleteStructureIsZeroedAndReported() {
        val parsed = ScanRecordParser.parseAndSanitize(byteArrayOf(0x05, 0x09, 0x41, 0x42))

        assertTrue(parsed.malformedAdStructure)
        assertEquals("00000000", parsed.rawScanRecordHex)
        assertEquals(null, parsed.appleManufacturer)
    }

    @Test
    fun fallbackManufacturerPayloadStillKeepsCompanyIdAndLength() {
        val parsed = ScanRecordParser.parseAndSanitize(null, byteArrayOf(0x01, 0x02))

        assertEquals("", parsed.rawScanRecordHex)
        assertEquals("4c000102", parsed.appleManufacturer?.manufacturerDataHex)
        assertEquals(4, parsed.appleManufacturer?.rawLength)
        assertEquals(2, parsed.appleManufacturer?.payloadLength)
    }

    @Test
    fun aliasesAreStableCaseInsensitiveAndConcurrentSafe() {
        val registry = AddressAliasRegistry()
        val first = registry.aliasFor("AA:BB:CC:DD:EE:FF")
        assertEquals(first, registry.aliasFor("aa:bb:cc:dd:ee:ff"))
        assertEquals("A1", first)
        val pool = Executors.newFixedThreadPool(8)
        try {
            val tasks = (0 until 64).map { Callable { registry.aliasFor("AA:BB:CC:DD:EE:FF") } }
            val results = pool.invokeAll(tasks).map { it.get() }
            assertTrue(results.all { it == first })
            assertEquals(1, registry.aliasesIssued(AddressAliasRegistry.Kind.BLE))
        } finally {
            pool.shutdownNow()
        }
    }

    private fun ad(type: Int, payload: ByteArray): ByteArray =
        byteArrayOf((payload.size + 1).toByte(), type.toByte()) + payload
}
