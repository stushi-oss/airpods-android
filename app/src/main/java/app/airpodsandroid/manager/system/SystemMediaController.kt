package app.airpodsandroid.manager.system

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.model.MediaDispatchResult

enum class MediaKeyAction {
    DOWN,
    UP,
}

interface MediaKeyTransport {
    fun send(action: MediaKeyAction, keyCode: Int)
}

class AudioManagerMediaKeyTransport(context: Context) : MediaKeyTransport {
    private val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)

    override fun send(action: MediaKeyAction, keyCode: Int) {
        val androidAction = when (action) {
            MediaKeyAction.DOWN -> KeyEvent.ACTION_DOWN
            MediaKeyAction.UP -> KeyEvent.ACTION_UP
        }
        audioManager.dispatchMediaKeyEvent(KeyEvent(androidAction, keyCode))
    }
}

class MediaKeyController(
    private val transport: MediaKeyTransport,
) : MediaController {
    override fun dispatch(command: MediaCommand): MediaDispatchResult {
        try {
            transport.send(MediaKeyAction.DOWN, command.keyCode)
        } catch (_: RuntimeException) {
            return MediaDispatchResult(command = command, successful = false)
        }

        return try {
            transport.send(MediaKeyAction.UP, command.keyCode)
            MediaDispatchResult(command = command, successful = true)
        } catch (_: RuntimeException) {
            MediaDispatchResult(command = command, successful = false, upFailed = true)
        }
    }
}
