package app.airpodsandroid.corelab.core

enum class AapObservationPhase { DEFAULT_BASELINE, AFTER_OPTIONAL_INIT_EXT }

data class AapObservationEvent(
    val phase: AapObservationPhase,
    val protocolReply: Boolean,
    val targetState: Boolean,
)

enum class AapObservationOutcome {
    SOCKET_NOT_CONNECTED,
    NO_AACP_REPLY_BASELINE,
    NO_AACP_REPLY_AFTER_OPTIONAL_INIT_EXT,
    AACP_REPLIED_NO_TARGET_BASELINE,
    AACP_REPLIED_NO_TARGET_AFTER_OPTIONAL_INIT_EXT,
    TARGET_IN_DEFAULT_BASELINE,
    TARGET_AFTER_OPTIONAL_INIT_EXT,
    TARGET_BOTH_AND_AFTER_OPTIONAL_INIT_EXT,
}

/** Pure experiment state: whether a packet appeared before or after the optional 0x4D step. */
class AapReadOnlyObservation {
    private var baselineSent = false
    private var optionalInitExtSent = false
    private var replyBefore = false
    private var replyAfter = false
    private var targetBefore = false
    private var targetAfter = false

    @Synchronized
    fun markBaselineSent() {
        baselineSent = true
    }

    @Synchronized
    fun tryMarkOptionalInitExtSent(): Boolean {
        if (!baselineSent || optionalInitExtSent) return false
        optionalInitExtSent = true
        return true
    }

    @Synchronized
    fun observe(frame: AapReadOnlyFrame): AapObservationEvent {
        val phase = if (optionalInitExtSent) {
            AapObservationPhase.AFTER_OPTIONAL_INIT_EXT
        } else {
            AapObservationPhase.DEFAULT_BASELINE
        }
        val target = frame is AapReadOnlyFrame.Battery || frame is AapReadOnlyFrame.EarDetection ||
            frame is AapReadOnlyFrame.ListeningMode
        val reply = target || frame is AapReadOnlyFrame.ConnectResponse ||
            (frame is AapReadOnlyFrame.Other && frame.opcode != null)
        if (reply) {
            if (phase == AapObservationPhase.DEFAULT_BASELINE) replyBefore = true else replyAfter = true
        }
        if (target) {
            if (phase == AapObservationPhase.DEFAULT_BASELINE) targetBefore = true else targetAfter = true
        }
        return AapObservationEvent(phase, reply, target)
    }

    @Synchronized
    fun outcome(): AapObservationOutcome = when {
        !baselineSent -> AapObservationOutcome.SOCKET_NOT_CONNECTED
        targetBefore && targetAfter -> AapObservationOutcome.TARGET_BOTH_AND_AFTER_OPTIONAL_INIT_EXT
        targetBefore -> AapObservationOutcome.TARGET_IN_DEFAULT_BASELINE
        targetAfter -> AapObservationOutcome.TARGET_AFTER_OPTIONAL_INIT_EXT
        optionalInitExtSent && (replyBefore || replyAfter) ->
            AapObservationOutcome.AACP_REPLIED_NO_TARGET_AFTER_OPTIONAL_INIT_EXT
        optionalInitExtSent -> AapObservationOutcome.NO_AACP_REPLY_AFTER_OPTIONAL_INIT_EXT
        replyBefore -> AapObservationOutcome.AACP_REPLIED_NO_TARGET_BASELINE
        else -> AapObservationOutcome.NO_AACP_REPLY_BASELINE
    }
}
