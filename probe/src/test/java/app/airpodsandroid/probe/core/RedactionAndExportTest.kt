package app.airpodsandroid.probe.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactionAndExportTest {
    @Test
    fun jsonEscapesControlsQuotesAndUnicodeSeparators() {
        val encoded = JsonCodec.stringify(
            linkedMapOf(
                "text" to "quote\" slash\\ line\n tab\t nul\u0000",
                "array" to listOf(1, true, null),
                "float" to 1.5,
            ),
        )

        assertEquals("{\"text\":\"quote\\\" slash\\\\ line\\n tab\\t nul\\u0000\",\"array\":[1,true,null],\"float\":1.5}", encoded)
    }

    @Test
    fun namesAndAddressPatternsAreRedactedWithoutChangingRawHex() {
        assertEquals("AirPods", Redaction.sanitizeDeviceName("Owner's AirPods Pro 3"))
        assertEquals("其他蓝牙设备（名称已省略）", Redaction.sanitizeDeviceName("Private Car"))
        assertEquals(
            "seen [redacted-bluetooth-address] and [redacted-bluetooth-address]",
            Redaction.redactText("seen AA:BB:CC:DD:EE:FF and 11-22-33-44-55-66"),
        )
        assertEquals("001122334455", Redaction.redactText("001122334455"))
    }

    @Test
    fun forbiddenSensitiveKeysAreRejectedAtEveryDepth() {
        assertThrows(IllegalArgumentException::class.java) {
            Redaction.sanitizeEventData(mapOf("address" to "AA:BB:CC:DD:EE:FF"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            Redaction.sanitizeEventData(mapOf("nested" to mapOf("enc_key" to "secret")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            Redaction.sanitizeEventData(mapOf("serialNumber" to "hidden"))
        }
    }

    @Test
    fun recorderIsBoundedAndExportHasSchemaAndDefensiveRedaction() {
        val recorder = EventRecorder(maxEvents = 2, monotonicClock = { 42L }, utcClock = { "2026-12-31T00:00:00Z" })
        assertTrue(recorder.record("scene_marker", mapOf("label" to "note AA:BB:CC:DD:EE:FF", "addressAlias" to "A1")))
        assertTrue(recorder.record("scan_started", mapOf("filters" to "none")))
        assertFalse(recorder.record("scan_stopped"))
        assertEquals(1L, recorder.droppedCount())
        assertEquals(listOf(1L, 2L), recorder.snapshot().map { it.sequence })

        val json = ExportBuilder.render(
            generatedAtUtc = "2026-12-31T00:01:00Z",
            runId = "run-test",
            runStartedAtUtc = "2026-12-31T00:00:00Z",
            appMetadata = mapOf("versionName" to "0.1.0", "note" to "AA:BB:CC:DD:EE:FF"),
            environment = mapOf("manufacturer" to "Example", "androidSdk" to 37),
            permissions = mapOf("BLUETOOTH_SCAN" to true),
            events = recorder.snapshot(),
            droppedEventCount = recorder.droppedCount(),
        )

        assertTrue(json.startsWith("{\"schemaVersion\":\"lilt.probe.export/1\",\"generatedAtUtc\":\"2026-12-31T00:01:00Z\""))
        assertTrue(json.contains("\"droppedEventCount\":1"))
        assertTrue(json.contains("\"rawBluetoothAddressesExported\":false"))
        assertTrue(json.contains("\"addressAlias\":\"A1\""))
        assertFalse(json.contains("AA:BB:CC:DD:EE:FF"))
    }
}
