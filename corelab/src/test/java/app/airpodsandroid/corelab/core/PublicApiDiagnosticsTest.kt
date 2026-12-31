package app.airpodsandroid.corelab.core

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PublicApiDiagnosticsTest {
    @Test
    fun settingsFailureUsesExceptionTypeAndNeverRawMessage() {
        val secretLikeMessage = "invalid socketType - AA:BB:CC:DD:EE:FF"
        val failure = SafePublicApiDiagnostics.capture(
            PublicApiStage.SETTINGS_BUILD,
            "setSocketType(TYPE_L2CAP=3)",
            IllegalArgumentException(secretLikeMessage),
        )

        val display = failure.display(candidateNumber = 1, candidateCount = 2)
        assertEquals("IllegalArgumentException", failure.exceptionType)
        assertEquals("INVALID_ARGUMENT", failure.classificationCode)
        assertFalse(display.contains(secretLikeMessage))
        assertFalse(display.contains("AA:BB"))
        assertTrue(display.contains("尚未调用 createUsingSocketSettings 或 connect"))
        assertTrue(display.contains("无关"))
    }

    @Test
    fun phasesRespectTheActualCallBoundary() {
        val create = SafePublicApiDiagnostics.boundary(PublicApiStage.CREATE_SOCKET)
        val connect = SafePublicApiDiagnostics.boundary(PublicApiStage.CONNECT)
        val exchange = SafePublicApiDiagnostics.boundary(PublicApiStage.READ_ONLY_EXCHANGE)

        assertTrue(create.contains("尚未调用 connect"))
        assertTrue(connect.contains("已进入 connect"))
        assertTrue(connect.contains("ROM"))
        assertTrue(exchange.contains("connect 已成功返回"))
        assertTrue(exchange.contains("不是 connect"))
    }

    @Test
    fun securityAndIoHaveStableSafeCodes() {
        val security = SafePublicApiDiagnostics.capture(
            PublicApiStage.CONNECT,
            "BluetoothSocket.connect()",
            SecurityException("private MAC AA:BB"),
        )
        val io = SafePublicApiDiagnostics.capture(
            PublicApiStage.CONNECT,
            "BluetoothSocket.connect()",
            IOException("sensitive raw text"),
        )

        assertEquals("SecurityException", security.exceptionType)
        assertEquals("SECURITY_REJECTED", security.classificationCode)
        assertEquals("IOException", io.exceptionType)
        assertEquals("IO_FAILURE", io.classificationCode)
        assertFalse(security.display(1, 2).contains("AA:BB"))
        assertFalse(io.display(1, 2).contains("sensitive raw text"))
    }

    @Test
    fun capabilityReportShowsAcceptedAndRejectedSeparately() {
        val report = PublicApiProbeRenderer.render(
            listOf(
                PublicApiProbeRenderer.rejected(
                    "setSocketType(TYPE_L2CAP=3)",
                    IllegalArgumentException("raw detail"),
                ),
                PublicApiProbeRenderer.accepted("TYPE_LE + PSM 129 + build()"),
            )
        )

        assertTrue(report.contains("无候选设备"))
        assertTrue(report.contains("setSocketType(TYPE_L2CAP=3)：REJECTED"))
        assertTrue(report.contains("IllegalArgumentException / INVALID_ARGUMENT"))
        assertTrue(report.contains("TYPE_LE + PSM 129 + build()：ACCEPTED（OK）"))
        assertFalse(report.contains("raw detail"))
        assertTrue(report.contains("没有创建设备 socket 或调用 connect"))
    }
}
