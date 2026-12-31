package app.airpodsandroid.manager.system

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothHeadset
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import app.airpodsandroid.manager.model.AudioCopy
import app.airpodsandroid.manager.model.AudioEndpointUi
import app.airpodsandroid.manager.model.AudioRoutesUi
import app.airpodsandroid.manager.model.RouteQueryMode

class SystemAudioRouteDataSource(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) : AudioRouteDataSource {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(AudioManager::class.java)

    private var listener: ((AudioRoutesUi) -> Unit)? = null
    private var started = false
    private var audioCallbackRegistered = false
    private var communicationListenerRegistered = false
    private var routeReceiverRegistered = false

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
        }
    }

    private val communicationListener = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        AudioManager.OnCommunicationDeviceChangedListener {
            refresh()
        }
    } else {
        null
    }

    private val routeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (started) refresh()
        }
    }

    override fun start(onSnapshot: (AudioRoutesUi) -> Unit) {
        onMain {
            listener = onSnapshot
            started = true
            registerObservers()
            refresh()
        }
    }

    override fun refresh() {
        onMain {
            if (!started) return@onMain
            listener?.invoke(readRoutes())
        }
    }

    override fun stop() {
        onMain {
            if (!started && listener == null) return@onMain
            started = false
            listener = null
            unregisterObservers()
        }
    }

    private fun readRoutes(): AudioRoutesUi {
        val timestamp = clock()
        val candidates = readOutputCandidates()
        val media = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val exact = readMediaEndpointsForAttributes()
            if (exact == null) {
                RouteQueryMode.UNAVAILABLE to emptyList()
            } else {
                RouteQueryMode.EXACT to exact
            }
        } else {
            RouteQueryMode.CANDIDATES_ONLY to candidates
        }

        val communication = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val endpoint = audioManager.communicationDevice?.let(::toEndpoint)
                RouteQueryMode.EXACT to listOfNotNull(endpoint)
            } catch (_: RuntimeException) {
                RouteQueryMode.UNAVAILABLE to emptyList()
            }
        } else {
            RouteQueryMode.CANDIDATES_ONLY to candidates
        }

        return AudioRoutesUi(
            mediaMode = media.first,
            mediaEndpoints = media.second,
            communicationMode = communication.first,
            communicationEndpoints = communication.second,
            updatedAtMillis = timestamp,
        )
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun readMediaEndpointsForAttributes(): List<AudioEndpointUi>? = try {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        audioManager.getAudioDevicesForAttributes(attributes).map(::toEndpoint)
    } catch (_: RuntimeException) {
        null
    }

    private fun readOutputCandidates(): List<AudioEndpointUi> = try {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter(AudioDeviceInfo::isSink)
            .map(::toEndpoint)
    } catch (_: RuntimeException) {
        emptyList()
    }

    private fun toEndpoint(device: AudioDeviceInfo): AudioEndpointUi {
        val productName = runCatching { device.productName?.toString()?.trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
        return AudioEndpointUi(
            typeCode = device.type,
            typeLabel = AudioCopy.deviceTypeLabel(device.type),
            name = productName,
        )
    }

    private fun registerObservers() {
        if (!audioCallbackRegistered) {
            try {
                audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
                audioCallbackRegistered = true
            } catch (_: RuntimeException) {
                audioCallbackRegistered = false
            }
        }
        if (
            !communicationListenerRegistered &&
            communicationListener != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            try {
                audioManager.addOnCommunicationDeviceChangedListener(appContext.mainExecutor, communicationListener)
                communicationListenerRegistered = true
            } catch (_: RuntimeException) {
                communicationListenerRegistered = false
            }
        }
        if (!routeReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                addAction(Intent.ACTION_HEADSET_PLUG)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(routeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("DEPRECATION")
                    appContext.registerReceiver(routeReceiver, filter)
                }
                routeReceiverRegistered = true
            } catch (_: RuntimeException) {
                routeReceiverRegistered = false
            }
        }
    }

    private fun unregisterObservers() {
        if (audioCallbackRegistered) {
            try {
                audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
            } catch (_: RuntimeException) {
                // Already removed by a framework teardown.
            }
            audioCallbackRegistered = false
        }
        if (
            communicationListenerRegistered &&
            communicationListener != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            try {
                audioManager.removeOnCommunicationDeviceChangedListener(communicationListener)
            } catch (_: RuntimeException) {
                // Already removed by a framework teardown.
            }
            communicationListenerRegistered = false
        }
        if (routeReceiverRegistered) {
            try {
                appContext.unregisterReceiver(routeReceiver)
            } catch (_: IllegalArgumentException) {
                // Already removed by a framework teardown.
            }
            routeReceiverRegistered = false
        }
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }
}
