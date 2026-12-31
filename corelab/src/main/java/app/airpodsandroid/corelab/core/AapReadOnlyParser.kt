package app.airpodsandroid.corelab.core

/** Fixed protocol facts only: one session-open packet and two notification subscriptions. */
object AapReadOnlyPackets {
    val handshake = hex("00 00 04 00 01 00 02 00 00 00 00 00 00 00 00 00")
    val notifications = listOf(
        hex("04 00 04 00 0f 00 ff ff ef ff"),
        hex("04 00 04 00 0f 00 ff ff ff ff"),
    )

    /** CAPod's optional H2+ InitExt. It is never part of the default outbound sequence. */
    val optionalInitExt = hex("04 00 04 00 4d 00 d7 00 00 00 00 00 00 00")

    /** The complete default sequence: one handshake and two notification subscriptions only. */
    fun defaultOutbound(): List<ByteArray> = listOf(handshake) + notifications

    private fun hex(value: String): ByteArray =
        value.split(" ").map { it.toInt(16).toByte() }.toByteArray()
}

sealed interface AapReadOnlyFrame {
    data class ConnectResponse(
        val status: Int,
        val major: Int,
        val minor: Int,
        val rawHex: String,
    ) : AapReadOnlyFrame

    data class Battery(
        val rawHex: String,
        val components: Map<String, Component>,
    ) : AapReadOnlyFrame {
        data class Component(val levelPercent: Int, val status: Int, val statusLabel: String)
    }

    data class EarDetection(
        val rawHex: String,
        val primary: String,
        val secondary: String,
    ) : AapReadOnlyFrame

    data class ListeningMode(val rawHex: String, val value: Int, val label: String) : AapReadOnlyFrame

    data class Other(
        val packetType: String,
        val opcode: String?,
        val length: Int,
        val reason: String,
    ) : AapReadOnlyFrame
}

/**
 * A deliberately small allowlist decoder. Unknown packets are described by length and opcode only,
 * because other AACP traffic can contain MAC addresses, serial numbers, and private key material.
 */
object AapReadOnlyParser {
    private const val TYPE_MESSAGE = 0x0004
    private const val BATTERY_INFO = 0x0004
    private const val EAR_DETECTION = 0x0006
    private const val CONTROL = 0x0009
    private const val LISTENING_MODE_ID = 0x0D

    fun parse(value: ByteArray): AapReadOnlyFrame {
        if (value.size < 4) {
            return AapReadOnlyFrame.Other("short", null, value.size, "包短于 4 字节；不显示内容")
        }
        val type = le16(value, 0)
        if (type == 0x0001 && value.size >= 18) {
            return AapReadOnlyFrame.ConnectResponse(
                le16(value, 4),
                le16(value, 6),
                le16(value, 8),
                value.copyOf(18).toHex(),
            )
        }
        if (type != TYPE_MESSAGE || value.size < 6) {
            return AapReadOnlyFrame.Other(
                "0x${type.toString(16).padStart(4, '0')}",
                null,
                value.size,
                "非消息包或长度不足；内容不显示",
            )
        }
        val opcode = le16(value, 4)
        return when (opcode) {
            BATTERY_INFO -> parseBattery(value)
            EAR_DETECTION -> parseEarDetection(value)
            CONTROL -> parseListeningMode(value)
            else -> AapReadOnlyFrame.Other(
                "0x0004",
                "0x${opcode.toString(16).padStart(4, '0')}",
                value.size,
                "非目标通知；包体不显示",
            )
        }
    }

    private fun parseBattery(value: ByteArray): AapReadOnlyFrame {
        if (value.size < 7 || value[0] != 0x04.toByte() || value[2] != 0x04.toByte()) {
            return withheld(opcode = BATTERY_INFO, length = value.size, reason = "电量包头部无效；不显示内容")
        }
        val count = value[6].toInt() and 0xFF
        if (count !in 1..3 || value.size != 7 + count * 5) {
            return withheld(opcode = BATTERY_INFO, length = value.size, reason = "电量包计数或长度无效；不显示内容")
        }
        val components = linkedMapOf<String, AapReadOnlyFrame.Battery.Component>()
        var offset = 7
        repeat(count) {
            val component = value[offset].toInt() and 0xFF
            val spacer = value[offset + 1].toInt() and 0xFF
            val level = value[offset + 2].toInt() and 0xFF
            val status = value[offset + 3].toInt() and 0xFF
            val end = value[offset + 4].toInt() and 0xFF
            val name = when (component) {
                0x02 -> "right"
                0x04 -> "left"
                0x08 -> "case"
                else -> null
            }
            val statusLabel = statusLabel(status)
            if (spacer != 1 || end != 1 || name == null || level > 100 || statusLabel == null || components.containsKey(name)) {
                return withheld(opcode = BATTERY_INFO, length = value.size, reason = "电量记录无效；不显示内容")
            }
            components[name] = AapReadOnlyFrame.Battery.Component(level, status, statusLabel)
            offset += 5
        }
        return AapReadOnlyFrame.Battery(value.toHex(), components)
    }

    private fun parseEarDetection(value: ByteArray): AapReadOnlyFrame {
        if (value.size != 8 || value[6].toInt() and 0xFF !in 0..2 || value[7].toInt() and 0xFF !in 0..2) {
            return withheld(opcode = EAR_DETECTION, length = value.size, reason = "入耳通知格式未知；不显示内容")
        }
        return AapReadOnlyFrame.EarDetection(
            rawHex = value.toHex(),
            primary = placement(value[6].toInt() and 0xFF),
            secondary = placement(value[7].toInt() and 0xFF),
        )
    }

    private fun parseListeningMode(value: ByteArray): AapReadOnlyFrame {
        if (value.size != 11 || value[6].toInt() and 0xFF != LISTENING_MODE_ID ||
            value[8] != 0.toByte() || value[9] != 0.toByte() || value[10] != 0.toByte()
        ) {
            return withheld(opcode = CONTROL, length = value.size, reason = "非听音模式控制回读；不显示内容")
        }
        val mode = value[7].toInt() and 0xFF
        val label = when (mode) {
            1 -> "关闭"
            2 -> "主动降噪"
            3 -> "通透"
            4 -> "自适应"
            else -> return withheld(opcode = CONTROL, length = value.size, reason = "听音模式值未知；不显示内容")
        }
        return AapReadOnlyFrame.ListeningMode(value.toHex(), mode, label)
    }

    private fun withheld(opcode: Int, length: Int, reason: String) = AapReadOnlyFrame.Other(
        packetType = "0x0004",
        opcode = "0x${opcode.toString(16).padStart(4, '0')}",
        length = length,
        reason = reason,
    )

    private fun placement(value: Int): String = when (value) {
        0 -> "在耳"
        1 -> "离耳"
        2 -> "在盒"
        else -> "未知"
    }

    private fun statusLabel(value: Int): String? = when (value) {
        0 -> "未知"
        1 -> "充电"
        2 -> "放电"
        4 -> "断开"
        5 -> "优化充电"
        else -> null
    }

    private fun le16(value: ByteArray, offset: Int): Int =
        (value[offset].toInt() and 0xFF) or ((value[offset + 1].toInt() and 0xFF) shl 8)
}

fun ByteArray.toHex(): String = joinToString(" ") { byte -> "%02x".format(byte.toInt() and 0xFF) }
