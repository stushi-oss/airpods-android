package app.airpodsandroid.manager

import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.system.MediaKeyAction
import app.airpodsandroid.manager.system.MediaKeyController
import app.airpodsandroid.manager.system.MediaKeyTransport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaKeyControllerTest {
    private data class Sent(val action: MediaKeyAction, val keyCode: Int)

    private class FakeTransport : MediaKeyTransport {
        val sent = mutableListOf<Sent>()
        var failOn: MediaKeyAction? = null

        override fun send(action: MediaKeyAction, keyCode: Int) {
            sent += Sent(action, keyCode)
            if (action == failOn) error("injected transport failure")
        }
    }

    @Test
    fun everyCommandSendsExactlyOneDownThenOneUpWithItsRealKeyCode() {
        val transport = FakeTransport()
        val controller = MediaKeyController(transport)

        val playPause = controller.dispatch(MediaCommand.PLAY_PAUSE)
        val next = controller.dispatch(MediaCommand.NEXT)
        val previous = controller.dispatch(MediaCommand.PREVIOUS)

        assertTrue(playPause.successful)
        assertTrue(next.successful)
        assertTrue(previous.successful)
        assertEquals(
            listOf(
                Sent(MediaKeyAction.DOWN, 85),
                Sent(MediaKeyAction.UP, 85),
                Sent(MediaKeyAction.DOWN, 87),
                Sent(MediaKeyAction.UP, 87),
                Sent(MediaKeyAction.DOWN, 88),
                Sent(MediaKeyAction.UP, 88),
            ),
            transport.sent,
        )
    }

    @Test
    fun failedDownDoesNotSendAnOrphanUp() {
        val transport = FakeTransport().apply { failOn = MediaKeyAction.DOWN }
        val result = MediaKeyController(transport).dispatch(MediaCommand.NEXT)

        assertFalse(result.successful)
        assertFalse(result.upFailed)
        assertEquals(listOf(Sent(MediaKeyAction.DOWN, 87)), transport.sent)
    }

    @Test
    fun failedUpIsReportedAsAnIncompletePair() {
        val transport = FakeTransport().apply { failOn = MediaKeyAction.UP }
        val result = MediaKeyController(transport).dispatch(MediaCommand.PLAY_PAUSE)

        assertFalse(result.successful)
        assertTrue(result.upFailed)
        assertEquals(
            listOf(Sent(MediaKeyAction.DOWN, 85), Sent(MediaKeyAction.UP, 85)),
            transport.sent,
        )
    }
}
