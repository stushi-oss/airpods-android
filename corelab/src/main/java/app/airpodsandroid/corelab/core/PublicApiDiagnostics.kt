package app.airpodsandroid.corelab.core

import java.io.IOException

enum class PublicApiStage(val label: String) {
    SETTINGS_BUILD("settings-build"),
    CREATE_SOCKET("createUsingSocketSettings"),
    CONNECT("connect"),
    READ_ONLY_EXCHANGE("只读握手／订阅收发"),
}

/** A safe diagnostic, intentionally constructed without Throwable.localizedMessage. */
data class SafePublicApiFailure(
    val stage: PublicApiStage,
    val operation: String,
    val exceptionType: String,
    val classificationCode: String,
    val stageBoundary: String,
) {
    fun display(candidateNumber: Int, candidateCount: Int): String = buildString {
        append("[候选 ").append(candidateNumber).append('/').append(candidateCount)
        append(" · 公开 API 分阶段诊断]\n")
        append("失败阶段：").append(stage.label).append('\n')
        append("细分操作：").append(operation).append('\n')
        append("异常类型：").append(exceptionType).append('\n')
        append("分类码：").append(classificationCode).append('\n')
        append("阶段含义：").append(stageBoundary)
    }
}

object SafePublicApiDiagnostics {
    fun capture(stage: PublicApiStage, operation: String, error: Exception): SafePublicApiFailure {
        val type = when (error) {
            is IllegalArgumentException -> "IllegalArgumentException"
            is SecurityException -> "SecurityException"
            is IOException -> error.javaClass.simpleName.ifBlank { "IOException" }
            is RuntimeException -> "RuntimeException"
            else -> error.javaClass.simpleName.ifBlank { "Exception" }
        }
        val code = when (error) {
            is IllegalArgumentException -> "INVALID_ARGUMENT"
            is SecurityException -> "SECURITY_REJECTED"
            is IOException -> "IO_FAILURE"
            else -> "RUNTIME_FAILURE"
        }
        return SafePublicApiFailure(
            stage = stage,
            operation = operation,
            exceptionType = type,
            classificationCode = code,
            stageBoundary = boundary(stage),
        )
    }

    fun boundary(stage: PublicApiStage): String = when (stage) {
        PublicApiStage.SETTINGS_BUILD ->
            "尚未调用 createUsingSocketSettings 或 connect；与候选设备选择、ACL 和 ROM 的经典 L2CAP 连通性无关。"
        PublicApiStage.CREATE_SOCKET ->
            "尚未调用 connect；不能据此判断候选设备或 ROM 的经典 L2CAP 连接结果。"
        PublicApiStage.CONNECT ->
            "已进入 connect；从这里开始，候选设备、ACL、系统蓝牙栈与 ROM 都可能影响结果。"
        PublicApiStage.READ_ONLY_EXCHANGE ->
            "connect 已成功返回；此异常来自本地只读握手／订阅收发，不是 connect 或公开 settings 参数错误。"
    }
}

data class PublicApiProbeResult(
    val label: String,
    val outcome: String,
    val exceptionType: String?,
    val classificationCode: String,
) {
    fun display(): String = if (exceptionType == null) {
        "• $label：$outcome（$classificationCode）"
    } else {
        "• $label：$outcome，$exceptionType / $classificationCode"
    }
}

object PublicApiProbeRenderer {
    fun render(results: List<PublicApiProbeResult>): String = buildString {
        append("[公开 API 能力探测 · 无候选设备／无权限请求／不连接]")
        results.forEach { append("\n").append(it.display()) }
        append("\n边界：只调用内存中的 BluetoothSocketSettings.Builder；没有创建设备 socket 或调用 connect。")
    }

    fun rejected(label: String, error: Exception): PublicApiProbeResult {
        val failure = SafePublicApiDiagnostics.capture(PublicApiStage.SETTINGS_BUILD, label, error)
        return PublicApiProbeResult(
            label = label,
            outcome = "REJECTED，${failure.stage.label} / ${failure.operation}",
            exceptionType = failure.exceptionType,
            classificationCode = failure.classificationCode,
        )
    }

    fun accepted(label: String): PublicApiProbeResult = PublicApiProbeResult(
        label = label,
        outcome = "ACCEPTED",
        exceptionType = null,
        classificationCode = "OK",
    )
}
