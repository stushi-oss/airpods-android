package app.airpodsandroid.probe.core

/** Small dependency-free JSON encoder so export sanitization can be tested on the JVM. */
object JsonCodec {
    fun stringify(value: Any?): String = buildString {
        appendValue(this, value)
    }

    private fun appendValue(out: StringBuilder, value: Any?) {
        when (value) {
            null -> out.append("null")
            is String -> appendString(out, value)
            is Boolean -> out.append(value.toString())
            is Byte, is Short, is Int, is Long -> out.append(value.toString())
            is Float -> appendFiniteNumber(out, value.toDouble())
            is Double -> appendFiniteNumber(out, value)
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((key, item) in value) {
                    require(key is String) { "JSON object keys must be strings" }
                    if (!first) out.append(',')
                    first = false
                    appendString(out, key)
                    out.append(':')
                    appendValue(out, item)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                var first = true
                for (item in value) {
                    if (!first) out.append(',')
                    first = false
                    appendValue(out, item)
                }
                out.append(']')
            }
            is Array<*> -> appendValue(out, value.asList())
            else -> throw IllegalArgumentException("Unsupported JSON value: ${value::class.qualifiedName}")
        }
    }

    private fun appendFiniteNumber(out: StringBuilder, value: Double) {
        require(value.isFinite()) { "JSON cannot represent NaN or infinity" }
        out.append(value.toString())
    }

    private fun appendString(out: StringBuilder, value: String) {
        out.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> {
                    if (ch.code < 0x20 || ch == '\u2028' || ch == '\u2029') {
                        out.append("\\u")
                        out.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        out.append(ch)
                    }
                }
            }
        }
        out.append('"')
    }
}
