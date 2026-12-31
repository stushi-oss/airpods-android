package app.airpodsandroid.corelab.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AapReadOnlyObservationTest {
    private val connectResponse = AapReadOnlyFrame.ConnectResponse(
        status = 0,
        major = 1,
        minor = 3,
        rawHex = "01 00 04 00 00 00 01 00 03 00 00 00 00 00 00 00 00 00",
    )
    private val battery = AapReadOnlyFrame.Battery(
        rawHex = "safe fixture",
        components = mapOf("left" to AapReadOnlyFrame.Battery.Component(80, 2, "放电")),
    )
    private val withheldReply = AapReadOnlyFrame.Other("0x0004", "0x004b", 7, "非目标通知；包体不显示")

    @Test
    fun defaultSequenceHasNoOptionalInitExt() {
        val observation = AapReadOnlyObservation()
        assertFalse(observation.tryMarkOptionalInitExtSent())
        assertFalse(AapReadOnlyPackets.defaultOutbound().any { it[4] == 0x4D.toByte() })
    }

    @Test
    fun targetBeforeOptionalIsBaselineSuccess() {
        val observation = AapReadOnlyObservation()
        observation.markBaselineSent()
        val event = observation.observe(battery)
        assertEquals(AapObservationPhase.DEFAULT_BASELINE, event.phase)
        assertTrue(event.targetState)
        assertEquals(AapObservationOutcome.TARGET_IN_DEFAULT_BASELINE, observation.outcome())
    }

    @Test
    fun optionalIsOneShotAndTargetAfterIsOnlyTimeAssociation() {
        val observation = AapReadOnlyObservation()
        observation.markBaselineSent()
        assertTrue(observation.tryMarkOptionalInitExtSent())
        assertFalse(observation.tryMarkOptionalInitExtSent())
        val event = observation.observe(battery)
        assertEquals(AapObservationPhase.AFTER_OPTIONAL_INIT_EXT, event.phase)
        assertEquals(AapObservationOutcome.TARGET_AFTER_OPTIONAL_INIT_EXT, observation.outcome())
    }

    @Test
    fun replyWithoutTargetIsDistinctFromNoChannel() {
        val observation = AapReadOnlyObservation()
        observation.markBaselineSent()
        val event = observation.observe(withheldReply)
        assertTrue(event.protocolReply)
        assertFalse(event.targetState)
        assertEquals(AapObservationOutcome.AACP_REPLIED_NO_TARGET_BASELINE, observation.outcome())
    }

    @Test
    fun noReplyBeforeAndAfterRemainsExplicit() {
        val observation = AapReadOnlyObservation()
        observation.markBaselineSent()
        assertEquals(AapObservationOutcome.NO_AACP_REPLY_BASELINE, observation.outcome())
        assertTrue(observation.tryMarkOptionalInitExtSent())
        assertEquals(AapObservationOutcome.NO_AACP_REPLY_AFTER_OPTIONAL_INIT_EXT, observation.outcome())
    }

    @Test
    fun handshakeResponseProvesProtocolReplyButNotTargetReadback() {
        val observation = AapReadOnlyObservation()
        observation.markBaselineSent()
        observation.observe(connectResponse)
        assertEquals(AapObservationOutcome.AACP_REPLIED_NO_TARGET_BASELINE, observation.outcome())
    }

    @Test
    fun baselineReplyRemainsEvidenceOfChannelAfterOptionalStep() {
        val observation = AapReadOnlyObservation()
        observation.markBaselineSent()
        observation.observe(connectResponse)
        assertTrue(observation.tryMarkOptionalInitExtSent())
        assertEquals(AapObservationOutcome.AACP_REPLIED_NO_TARGET_AFTER_OPTIONAL_INIT_EXT, observation.outcome())
    }

    @Test
    fun baselineAndLaterTargetAreBothRecorded() {
        val observation = AapReadOnlyObservation()
        observation.markBaselineSent()
        observation.observe(battery)
        assertTrue(observation.tryMarkOptionalInitExtSent())
        observation.observe(battery)
        assertEquals(AapObservationOutcome.TARGET_BOTH_AND_AFTER_OPTIONAL_INIT_EXT, observation.outcome())
    }
}
