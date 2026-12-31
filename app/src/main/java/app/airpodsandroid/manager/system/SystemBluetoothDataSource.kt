package app.airpodsandroid.manager.system

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import app.airpodsandroid.manager.model.AdapterAvailability
import app.airpodsandroid.manager.model.AdapterUiState
import app.airpodsandroid.manager.model.BluetoothDeviceCandidate
import app.airpodsandroid.manager.model.BluetoothStateCopy
import app.airpodsandroid.manager.model.BluetoothUiState
import app.airpodsandroid.manager.model.BondedAudioDeviceUi
import app.airpodsandroid.manager.model.HfpAudioStatus
import app.airpodsandroid.manager.model.ProfileStatus
import app.airpodsandroid.manager.model.isAudioDeviceCandidate

class SystemBluetoothDataSource(
    context: Context,
    private val permissionAccess: PermissionAccess,
    private val clock: () -> Long = System::currentTimeMillis,
) : BluetoothDataSource {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)

    private var listener: ((BluetoothUiState) -> Unit)? = null
    private var started = false
    private var receiverRegistered = false
    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private var a2dpRequestFailed = false
    private var headsetRequestFailed = false

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            onMain {
                if (!started) return@onMain
                when (profile) {
                    BluetoothProfile.A2DP -> {
                        a2dpProxy = proxy as? BluetoothA2dp
                        a2dpRequestFailed = a2dpProxy == null
                    }
                    BluetoothProfile.HEADSET -> {
                        headsetProxy = proxy as? BluetoothHeadset
                        headsetRequestFailed = headsetProxy == null
                    }
                }
                refresh()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            onMain {
                if (!started) return@onMain
                when (profile) {
                    BluetoothProfile.A2DP -> {
                        a2dpProxy = null
                        a2dpRequestFailed = false
                    }
                    BluetoothProfile.HEADSET -> {
                        headsetProxy = null
                        headsetRequestFailed = false
                    }
                }
                ensureProfileProxiesAndPublish()
            }
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!started) return
            refresh()
        }
    }

    override fun start(onSnapshot: (BluetoothUiState) -> Unit) {
        onMain {
            listener = onSnapshot
            started = true
            registerBluetoothReceiver()
            refresh()
        }
    }

    override fun refresh() {
        onMain {
            if (!started) return@onMain
            ensureProfileProxiesAndPublish()
        }
    }

    override fun stop() {
        onMain {
            started = false
            listener = null
            unregisterBluetoothReceiver()
            closeProfileProxies()
        }
    }

    private fun ensureProfileProxiesAndPublish() {
        if (!permissionAccess.isGranted()) {
            closeProfileProxies()
            publish(BluetoothUiState())
            return
        }

        val adapter = try {
            bluetoothManager?.adapter
        } catch (_: SecurityException) {
            null
        } catch (_: RuntimeException) {
            null
        }
        if (adapter == null) {
            closeProfileProxies()
            publish(
                BluetoothUiState(
                    adapter = AdapterUiState(AdapterAvailability.ABSENT, app.airpodsandroid.manager.model.AdapterPowerState.UNKNOWN),
                    updatedAtMillis = clock(),
                ),
            )
            return
        }

        val power = readAdapterPower(adapter)
        if (power == app.airpodsandroid.manager.model.AdapterPowerState.ON) {
            openProfileProxies(adapter)
        } else {
            closeProfileProxies()
        }
        publish(readSnapshot(adapter, power))
    }

    private fun readAdapterPower(adapter: BluetoothAdapter): app.airpodsandroid.manager.model.AdapterPowerState =
        try {
            BluetoothStateCopy.powerState(adapter.state)
        } catch (_: SecurityException) {
            app.airpodsandroid.manager.model.AdapterPowerState.UNKNOWN
        } catch (_: RuntimeException) {
            app.airpodsandroid.manager.model.AdapterPowerState.UNKNOWN
        }

    private fun readSnapshot(
        adapter: BluetoothAdapter,
        power: app.airpodsandroid.manager.model.AdapterPowerState,
    ): BluetoothUiState {
        val timestamp = clock()
        return try {
            val rows = adapter.bondedDevices.orEmpty().mapNotNull { device ->
                val name = try {
                    device.name?.trim()?.takeIf { it.isNotEmpty() }
                } catch (_: SecurityException) {
                    null
                }
                val majorClass = try {
                    device.bluetoothClass?.majorDeviceClass
                } catch (_: SecurityException) {
                    null
                }
                val a2dp = readProfileStatus(device, a2dpProxy, a2dpRequestFailed)
                val hfp = readProfileStatus(device, headsetProxy, headsetRequestFailed)
                val candidate = BluetoothDeviceCandidate(name, majorClass, a2dp, hfp)
                if (!isAudioDeviceCandidate(candidate)) return@mapNotNull null

                BondedAudioDeviceUi(
                    id = device.address,
                    name = name ?: "未命名音频设备",
                    bond = BluetoothStateCopy.bondStatus(
                        try {
                            device.bondState
                        } catch (_: SecurityException) {
                            -1
                        },
                    ),
                    a2dp = a2dp,
                    hfp = hfp,
                    hfpAudio = readHfpAudioStatus(device),
                )
            }.sortedWith(
                compareBy<BondedAudioDeviceUi> { it.name.lowercase() }.thenBy { it.id },
            )
            BluetoothUiState(
                adapter = AdapterUiState(AdapterAvailability.PRESENT, power),
                devices = rows,
                updatedAtMillis = timestamp,
            )
        } catch (_: SecurityException) {
            BluetoothUiState(
                adapter = AdapterUiState(AdapterAvailability.PRESENT, power),
                updatedAtMillis = timestamp,
                readError = true,
            )
        } catch (_: RuntimeException) {
            BluetoothUiState(
                adapter = AdapterUiState(AdapterAvailability.PRESENT, power),
                updatedAtMillis = timestamp,
                readError = true,
            )
        }
    }

    private fun readProfileStatus(
        device: BluetoothDevice,
        proxy: BluetoothProfile?,
        requestFailed: Boolean,
    ): ProfileStatus {
        if (proxy == null) {
            return if (requestFailed || !permissionAccess.isGranted()) ProfileStatus.UNAVAILABLE else ProfileStatus.PENDING
        }
        return try {
            BluetoothStateCopy.profileStatus(proxy.getConnectionState(device), proxyReady = true)
        } catch (_: SecurityException) {
            ProfileStatus.UNAVAILABLE
        } catch (_: RuntimeException) {
            ProfileStatus.UNAVAILABLE
        }
    }

    private fun readHfpAudioStatus(device: BluetoothDevice): HfpAudioStatus {
        val proxy = headsetProxy ?: return if (headsetRequestFailed || !permissionAccess.isGranted()) {
            HfpAudioStatus.UNAVAILABLE
        } else {
            HfpAudioStatus.PENDING
        }
        return try {
            val code = if (proxy.isAudioConnected(device)) {
                BluetoothStateCopy.HFP_AUDIO_CONNECTED
            } else {
                BluetoothStateCopy.HFP_AUDIO_DISCONNECTED
            }
            BluetoothStateCopy.hfpAudioStatus(code, proxyReady = true)
        } catch (_: SecurityException) {
            HfpAudioStatus.UNAVAILABLE
        } catch (_: RuntimeException) {
            HfpAudioStatus.UNAVAILABLE
        }
    }

    private fun openProfileProxies(adapter: BluetoothAdapter) {
        try {
            if (a2dpProxy == null && !a2dpRequestFailed) {
                val accepted = adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.A2DP)
                if (!accepted) a2dpRequestFailed = true
            }
            if (headsetProxy == null && !headsetRequestFailed) {
                val accepted = adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HEADSET)
                if (!accepted) headsetRequestFailed = true
            }
        } catch (_: SecurityException) {
            a2dpRequestFailed = a2dpProxy == null
            headsetRequestFailed = headsetProxy == null
        } catch (_: RuntimeException) {
            a2dpRequestFailed = a2dpProxy == null
            headsetRequestFailed = headsetProxy == null
        }
    }

    private fun closeProfileProxies() {
        val currentAdapter = try {
            bluetoothManager?.adapter
        } catch (_: RuntimeException) {
            null
        }
        try {
            a2dpProxy?.let { currentAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
            headsetProxy?.let { currentAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        } catch (_: RuntimeException) {
            // A framework teardown may already have released a proxy.
        }
        a2dpProxy = null
        headsetProxy = null
        a2dpRequestFailed = false
        headsetRequestFailed = false
    }

    private fun registerBluetoothReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_AUDIO_STATE_CHANGED)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(bluetoothReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appContext.registerReceiver(bluetoothReceiver, filter)
            }
            receiverRegistered = true
        } catch (_: RuntimeException) {
            receiverRegistered = false
        }
    }

    private fun unregisterBluetoothReceiver() {
        if (!receiverRegistered) return
        try {
            appContext.unregisterReceiver(bluetoothReceiver)
        } catch (_: IllegalArgumentException) {
            // Already removed by a framework teardown.
        }
        receiverRegistered = false
    }

    private fun publish(snapshot: BluetoothUiState) {
        listener?.invoke(snapshot)
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }
}
