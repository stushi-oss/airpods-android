package app.airpodsandroid.corelab.core

data class ParsedAppleAdvertisement(
    val payloadHex: String,
    val classification: String,
    val modelCandidate: String?,
    val fields: List<String>,
)

/** Conservative keyless view of one Apple manufacturer payload. */
object AppleAdvertisementParser {
    private const val PRO3_MODEL = 0x2720

    fun parse(payload: ByteArray): ParsedAppleAdvertisement {
        val rawHex = payload.toHex()
        if (payload.size != 27 || payload[0] != 0x07.toByte() || payload[1] != 0x19.toByte() ||
            payload[2] != 0x01.toByte()
        ) {
            return ParsedAppleAdvertisement(
                payloadHex = rawHex,
                classification = "未知结构：保留原始 payload，不推测",
                modelCandidate = null,
                fields = emptyList(),
            )
        }
        val model = ((payload[3].toInt() and 0xFF) shl 8) or (payload[4].toInt() and 0xFF)
        if (model != PRO3_MODEL) {
            return ParsedAppleAdvertisement(
                payloadHex = rawHex,
                classification = "27 字节公开布局，但型号候选不是 Pro 3",
                modelCandidate = "0x${model.toString(16).padStart(4, '0')}",
                fields = emptyList(),
            )
        }

        val status = payload[5].toInt() and 0xFF
        val batteries = payload[6].toInt() and 0xFF
        val flagsCase = payload[7].toInt() and 0xFF
        val lid = payload[8].toInt() and 0xFF
        val leftPrimary = bit(status, 5)
        val flipped = !leftPrimary
        val left = if (flipped) batteries ushr 4 else batteries and 0x0F
        val right = if (flipped) batteries and 0x0F else batteries ushr 4
        val case = flagsCase and 0x0F
        val flags = flagsCase ushr 4
        val inCase = bit(status, 6)
        val oldFlip = flipped
        val modernFlip = flipped xor inCase
        val oldLeft = if (oldFlip) bit(status, 3) else bit(status, 1)
        val oldRight = if (oldFlip) bit(status, 1) else bit(status, 3)
        val modernLeft = if (modernFlip) bit(status, 3) else bit(status, 1)
        val modernRight = if (modernFlip) bit(status, 1) else bit(status, 3)
        val leftCharging = bit(flags, if (flipped) 1 else 0)
        val rightCharging = bit(flags, if (flipped) 0 else 1)
        val hasCaseContext = bit(status, 6) || bit(status, 4) || bit(status, 2)
        val reliableLid = bit(status, 6) || bit(status, 2)
        val lidText = when {
            !hasCaseContext -> "不在盒"
            !reliableLid -> "未知（盒外广播携带的可能为旧值）"
            bit(lid, 3) -> "关闭"
            else -> "打开"
        }
        val earText = if (oldLeft == modernLeft && oldRight == modernRight) {
            "左=${inEar(oldLeft)}，右=${inEar(oldRight)}（两套公开映射一致）"
        } else {
            "映射有分歧：OpenPods 旧式 左=${inEar(oldLeft)}/右=${inEar(oldRight)}；" +
                "LibrePods/CAPod 现代式 左=${inEar(modernLeft)}/右=${inEar(modernRight)}"
        }
        val fields = listOf(
            "型号候选：AirPods Pro 3（0x2720，仍待本机样本与 Apple 真值核对）",
            "主麦克风候选：${if (leftPrimary) "左" else "右"}",
            "左耳电量候选：${battery(left)}",
            "右耳电量候选：${battery(right)}",
            "盒电量候选：${battery(case)}",
            "充电候选：左=${onOff(leftCharging)}，右=${onOff(rightCharging)}，盒=${onOff(bit(flags, 2))}",
            "入耳候选：$earText",
            "盒盖候选：$lidText（仅箱内广播可信）",
            "状态原始值：status=0x${status.toString(16).padStart(2, '0')}，flags=0x${flags.toString(16)}",
        )
        return ParsedAppleAdvertisement(
            payloadHex = rawHex,
            classification = "Pro 3 公开 27 字节布局候选；未用 IRK/ENC_KEY 解码",
            modelCandidate = "AirPods Pro 3",
            fields = fields,
        )
    }

    private fun battery(value: Int): String = when (value) {
        in 0..10 -> "${value * 10}%（10% 档候选）"
        15 -> "无值/断开"
        in 11..14 -> "来源冲突（100% 或无效），不判定"
        else -> "未知"
    }

    private fun bit(value: Int, index: Int) = (value and (1 shl index)) != 0
    private fun inEar(value: Boolean) = if (value) "在耳" else "不在耳"
    private fun onOff(value: Boolean) = if (value) "是" else "否"
}
