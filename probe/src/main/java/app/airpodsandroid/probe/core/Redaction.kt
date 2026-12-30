package app.airpodsandroid.probe.core

import java.util.Locale

object Redaction {
    const val SCHEMA_VERSION = "lilt.probe.export/1"

    private val colonMac = Regex("(?i)(?<![0-9a-f])(?:[0-9a-f]{2}:){5}[0-9a-f]{2}(?![0-9a-f])")
    private val dashMac = Regex("(?i)(?<![0-9a-f])(?:[0-9a-f]{2}-){5}[0-9a-f]{2}(?![0-9a-f])")
    private val forbiddenKeys = setOf(
        "address", "mac", "macaddress", "rawaddress", "irk", "irktoken", "encryptionkey",
        "enckey", "serial", "serialnumber", "devicename", "rawdevicename", "untrusteddevicename",
    )

    /**
     * Owner-defined names are never needed to correlate a standard profile. Keep only an
     * AirPods-family hint so event logs cannot expose a person's custom device name.
     */
    fun sanitizeDeviceName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return if (raw.contains("airpods", ignoreCase = true)) "AirPods" else "其他蓝牙设备（名称已省略）"
    }

    fun redactText(value: String): String = value
        .replace(colonMac, "[redacted-bluetooth-address]")
        .replace(dashMac, "[redacted-bluetooth-address]")

    /** Defensive allowlist sanitizer for event data; serializers call this again at export time. */
    fun sanitizeEventData(data: Map<String, Any?>): Map<String, Any?> = data.entries.associate { (key, value) ->
        val normalized = key.lowercase(Locale.ROOT).replace("_", "").replace("-", "")
        require(normalized !in forbiddenKeys) { "Forbidden sensitive field in event: $key" }
        key to sanitizeValue(value)
    }

    fun sanitizeStructure(value: Any?): Any? = sanitizeValue(value)

    private fun sanitizeValue(value: Any?): Any? = when (value) {
        is String -> redactText(value)
        is Map<*, *> -> value.entries.associate { (key, item) ->
            require(key is String) { "Map keys must be strings" }
            val normalized = key.lowercase(Locale.ROOT).replace("_", "").replace("-", "")
            require(normalized !in forbiddenKeys) { "Forbidden sensitive field in nested data: $key" }
            key to sanitizeValue(item)
        }
        is Iterable<*> -> value.map(::sanitizeValue)
        is Array<*> -> value.map(::sanitizeValue)
        is Number, is Boolean, null -> value
        else -> throw IllegalArgumentException("Unsupported event value type: ${value::class.qualifiedName}")
    }
}
