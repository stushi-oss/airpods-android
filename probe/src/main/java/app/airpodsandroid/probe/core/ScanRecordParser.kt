package app.airpodsandroid.probe.core

data class AppleManufacturerData(
    val companyId: Int = 0x004C,
    /** The manufacturer-specific AD value: 16-bit company ID followed by its payload. */
    val manufacturerDataHex: String,
    val payloadHex: String,
    val rawLength: Int,
    val payloadLength: Int,
    /** Complete AD structure: length, type 0xFF, company ID, payload. */
    val rawAdStructureHex: String,
)

data class ParsedScanRecord(
    val rawScanRecordHex: String,
    val rawScanRecordLength: Int,
    val localNameRedacted: Boolean,
    val malformedAdStructure: Boolean,
    val appleManufacturer: AppleManufacturerData?,
)

/**
 * Parses only public AD structure. It never decrypts, derives identities, or interprets
 * Apple payload fields. Local-name payloads are zeroed before bytes reach an event.
 */
object ScanRecordParser {
    private const val AD_LOCAL_NAME_SHORT = 0x08
    private const val AD_LOCAL_NAME_COMPLETE = 0x09
    private const val AD_MANUFACTURER_SPECIFIC = 0xFF
    private const val APPLE_COMPANY_ID = 0x004C

    fun parseAndSanitize(raw: ByteArray?, fallbackApplePayload: ByteArray? = null): ParsedScanRecord {
        if (raw == null || raw.isEmpty()) {
            val fallback = fallbackApplePayload?.takeIf { it.isNotEmpty() }?.let { payload ->
                AppleManufacturerData(
                    manufacturerDataHex = "4c00" + payload.toHex(),
                    payloadHex = payload.toHex(),
                    rawLength = payload.size + 2,
                    payloadLength = payload.size,
                    rawAdStructureHex = "",
                )
            }
            return ParsedScanRecord("", 0, false, false, fallback)
        }

        val sanitized = raw.copyOf()
        var redactedName = false
        var malformed = false
        var apple: AppleManufacturerData? = null
        var cursor = 0

        while (cursor < raw.size) {
            val length = raw[cursor].toInt() and 0xFF
            if (length == 0) {
                cursor += 1
                continue
            }
            val endExclusive = cursor + 1 + length
            if (endExclusive > raw.size) {
                // An incomplete structure cannot be classified safely. Preserve its length,
                // but zero it rather than risk exporting an unparsed local name.
                malformed = true
                for (index in cursor until sanitized.size) sanitized[index] = 0
                break
            }

            val valueStart = cursor + 2
            val adType = raw[cursor + 1].toInt() and 0xFF
            if (adType == AD_LOCAL_NAME_SHORT || adType == AD_LOCAL_NAME_COMPLETE) {
                redactedName = true
                for (index in valueStart until endExclusive) sanitized[index] = 0
            }

            if (adType == AD_MANUFACTURER_SPECIFIC && length >= 3) {
                val companyId = (raw[valueStart].toInt() and 0xFF) or
                    ((raw[valueStart + 1].toInt() and 0xFF) shl 8)
                if (companyId == APPLE_COMPANY_ID && apple == null) {
                    val payloadStart = valueStart + 2
                    val payload = raw.copyOfRange(payloadStart, endExclusive)
                    apple = AppleManufacturerData(
                        manufacturerDataHex = raw.copyOfRange(valueStart, endExclusive).toHex(),
                        payloadHex = payload.toHex(),
                        rawLength = endExclusive - valueStart,
                        payloadLength = payload.size,
                        rawAdStructureHex = raw.copyOfRange(cursor, endExclusive).toHex(),
                    )
                }
            }
            cursor = endExclusive
        }

        return ParsedScanRecord(
            rawScanRecordHex = sanitized.toHex(),
            rawScanRecordLength = sanitized.size,
            localNameRedacted = redactedName,
            malformedAdStructure = malformed,
            appleManufacturer = apple ?: fallbackApplePayload?.takeIf { it.isNotEmpty() }?.let { payload ->
                AppleManufacturerData(
                    manufacturerDataHex = "4c00" + payload.toHex(),
                    payloadHex = payload.toHex(),
                    rawLength = payload.size + 2,
                    payloadLength = payload.size,
                    rawAdStructureHex = "",
                )
            },
        )
    }
}

data class BleObservation(
    val sessionAlias: String,
    val rssiDbm: Int,
    val observedMonotonicNanos: Long,
    val observedUtc: String,
    val addressType: String,
    val connectable: Boolean?,
    val legacy: Boolean?,
    val callbackType: Int,
    val primaryPhy: Int,
    val secondaryPhy: Int,
    val txPower: Int,
)

object BleEventFields {
    fun build(observation: BleObservation, record: ParsedScanRecord): Map<String, Any?> {
        val data = linkedMapOf<String, Any?>(
            "addressAlias" to observation.sessionAlias,
            "rssiDbm" to observation.rssiDbm,
            "observedMonotonicNanos" to observation.observedMonotonicNanos,
            "observedUtc" to observation.observedUtc,
            "addressType" to observation.addressType,
            "connectable" to observation.connectable,
            "legacy" to observation.legacy,
            "callbackType" to observation.callbackType,
            "primaryPhy" to observation.primaryPhy,
            "secondaryPhy" to observation.secondaryPhy,
            "txPower" to observation.txPower,
            "rawScanRecordHex" to record.rawScanRecordHex,
            "rawScanRecordLength" to record.rawScanRecordLength,
            "localNameAdPayloadZeroed" to record.localNameRedacted,
            "malformedAdStructure" to record.malformedAdStructure,
            "appleManufacturerPresent" to (record.appleManufacturer != null),
        )
        record.appleManufacturer?.let { apple ->
            data["appleCompanyId"] = "0x004C"
            data["appleManufacturerDataHex"] = apple.manufacturerDataHex
            data["appleManufacturerPayloadHex"] = apple.payloadHex
            data["appleManufacturerRawLength"] = apple.rawLength
            data["appleManufacturerPayloadLength"] = apple.payloadLength
            data["appleManufacturerAdStructureHex"] = apple.rawAdStructureHex
        }
        return data
    }
}

internal fun ByteArray.toHex(): String {
    val digits = "0123456789abcdef"
    return buildString(size * 2) {
        for (byte in this@toHex) {
            val value = byte.toInt() and 0xFF
            append(digits[value ushr 4])
            append(digits[value and 0x0F])
        }
    }
}
