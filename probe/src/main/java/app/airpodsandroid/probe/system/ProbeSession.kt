package app.airpodsandroid.probe.system

import android.app.Activity
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import app.airpodsandroid.probe.BuildConfig
import app.airpodsandroid.probe.core.AddressAliasRegistry
import app.airpodsandroid.probe.core.BleEventFields
import app.airpodsandroid.probe.core.BleObservation
import app.airpodsandroid.probe.core.BluetoothLogic
import app.airpodsandroid.probe.core.EventRecorder
import app.airpodsandroid.probe.core.ExportBuilder
import app.airpodsandroid.probe.core.PermissionPolicy
import app.airpodsandroid.probe.core.Redaction
import app.airpodsandroid.probe.core.ScanRecordParser
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors

class ProbeSession(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val aliasRegistry = AddressAliasRegistry()
    private val recorder = EventRecorder(
        monotonicClock = { SystemClock.elapsedRealtimeNanos() },
        utcClock = { Instant.now().toString() },
    )
    private val runId = "run-${UUID.randomUUID()}"
    private val runStartedAtUtc = Instant.now().toString()
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "probe-export").apply { isDaemon = true }
    }

    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val locationManager = appContext.getSystemService(LocationManager::class.java)
    private var adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var foreground = false
    private var bluetoothReceiverRegistered = false
    private var audioCallbackRegistered = false
    private var communicationListenerRegistered = false
    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null

    private var environment = EnvironmentUi(
        manufacturer = Build.MANUFACTURER.orEmpty(),
        model = Build.MODEL.orEmpty(),
        release = Build.VERSION.RELEASE.orEmpty(),
        sdk = Build.VERSION.SDK_INT,
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE.toLong(),
        bluetoothAvailable = false,
        bluetoothEnabled = false,
        adapterStateLabel = "不可用",
        systemLocationSwitchEnabled = false,
        permissions = PermissionPolicy.required.map { PermissionUi(it, PermissionPolicy.displayName(it), false, false) },
    )
    private var bondedDevices: List<BondedDeviceUi> = emptyList()
    private var audioRoute = AudioRouteUi(emptyList(), emptyList(), "不可用")

    private var permissionRequestAttempted = false
    private var permanentlyDenied = emptySet<String>()

    private var scanActive = false
    private var scanStatus = "尚未开始"
    private var scanResultCount = 0
    private var appleResultCount = 0
    private val recentApple = ArrayDeque<AppleBroadcastUi>()
    private var scanCapReached = false
    private var activeScanner: BluetoothLeScanner? = null
    private var activeScanCallback: ScanCallback? = null

    private var mediaCaptureActive = false
    private var mediaSession: MediaSession? = null
    private var dispatchPairCount = 0
    private var callbackEventCount = 0
    private var latestCallback: String? = null
    private var tonePlaying = false

    private var exportRunning = false
    private var lastExportFile: File? = null
    private var lastExportError: String? = null

    private var throttledUiPending = false
    private val listeners = CopyOnWriteArraySet<Listener>()

    private val tonePlayer = ProbeTonePlayer(
        onStarted = {
            mainHandler.post {
                tonePlaying = true
                recorder.record(
                    "tone_440hz_started",
                    mapOf(
                        "frequencyHz" to 440,
                        "durationMs" to 1_000,
                        "relativeGain" to 0.08,
                        "audioUsage" to "USAGE_MEDIA",
                        "audibilityConfirmedByApp" to false,
                    ),
                )
                notifyNow()
            }
        },
        onFinished = { outcome ->
            mainHandler.post {
                tonePlaying = false
                recorder.record("tone_440hz_finished", mapOf("outcome" to outcome, "audioRecorded" to false))
                notifyNow()
            }
        },
    )

    init {
        recoverInterruptedScanMarker()
    }

    fun addListener(listener: Listener) {
        listeners += listener
    }

    fun removeListener(listener: Listener) {
        listeners -= listener
    }

    fun environmentUi(): EnvironmentUi = environment

    fun bondedDevicesUi(): List<BondedDeviceUi> = bondedDevices.toList()

    fun audioRouteUi(): AudioRouteUi = audioRoute

    fun scanUi(): ScanUi = ScanUi(
        active = scanActive,
        status = scanStatus,
        locationSwitchWarning = environment.systemLocationSwitchEnabled.not(),
        resultCount = scanResultCount,
        appleCount = appleResultCount,
        aliasCount = aliasRegistry.aliasesIssued(AddressAliasRegistry.Kind.BLE),
        resultCap = MAX_SCAN_RESULTS,
        capReached = scanCapReached,
        recentApple = recentApple.toList(),
    )

    fun mediaUi(): MediaUi = MediaUi(
        captureActive = mediaCaptureActive,
        dispatchPairCount = dispatchPairCount,
        callbackEventCount = callbackEventCount,
        tonePlaying = tonePlaying,
        latestCallback = latestCallback,
    )

    fun exportUi(): ExportUi = ExportUi(
        running = exportRunning,
        lastFilePath = lastExportFile?.absolutePath,
        lastFileName = lastExportFile?.name,
        lastError = lastExportError,
    )

    fun events(): List<app.airpodsandroid.probe.core.ProbeEvent> = recorder.snapshot()

    fun eventCount(): Int = recorder.size()

    fun markPermissionRequestStarted() {
        permissionRequestAttempted = true
        recorder.record("permission_request_started", mapOf("requested" to PermissionPolicy.required))
        notifyNow()
    }

    fun onPermissionResult(result: Map<String, Boolean>) {
        fun requested(permission: String): Boolean? = result[permission]
        fun actual(permission: String): Boolean = isGranted(permission)
        recorder.record(
            "permission_request_result",
            mapOf(
                "BLUETOOTH_SCAN" to linkedMapOf(
                    "requested" to requested(PermissionPolicy.BLUETOOTH_SCAN),
                    "actualGrantedAfterRequest" to actual(PermissionPolicy.BLUETOOTH_SCAN),
                ),
                "BLUETOOTH_CONNECT" to linkedMapOf(
                    "requested" to requested(PermissionPolicy.BLUETOOTH_CONNECT),
                    "actualGrantedAfterRequest" to actual(PermissionPolicy.BLUETOOTH_CONNECT),
                ),
                "ACCESS_COARSE_LOCATION" to linkedMapOf(
                    "requested" to requested(PermissionPolicy.ACCESS_COARSE_LOCATION),
                    "actualGrantedAfterRequest" to actual(PermissionPolicy.ACCESS_COARSE_LOCATION),
                ),
                "ACCESS_FINE_LOCATION" to linkedMapOf(
                    "requested" to requested(PermissionPolicy.ACCESS_FINE_LOCATION),
                    "actualGrantedAfterRequest" to actual(PermissionPolicy.ACCESS_FINE_LOCATION),
                ),
            ),
        )
        refreshEnvironment("permission_result", activity = null)
        if (isGranted(PermissionPolicy.BLUETOOTH_CONNECT)) {
            openProfileProxies()
            refreshBondedAndProfiles("permission_result")
        }
    }

    fun syncPermissionUi(activity: Activity) {
        val granted = PermissionPolicy.required.associateWith(::isGranted)
        val newlyPermanent = if (permissionRequestAttempted) {
            PermissionPolicy.required.filter { !granted.getValue(it) && !activity.shouldShowRequestPermissionRationale(it) }.toSet()
        } else {
            emptySet()
        }
        if (newlyPermanent != permanentlyDenied) {
            permanentlyDenied = newlyPermanent
            refreshEnvironment("permission_rationale_rechecked", activity = null)
        }
    }

    fun onForegroundStart() {
        if (foreground) return
        foreground = true
        recorder.record("foreground_entered")
        registerBluetoothReceiver()
        registerAudioObservers()
        openProfileProxies()
        refreshEnvironment("foreground_entered", activity = null)
        refreshBondedAndProfiles("foreground_entered")
        refreshRoutes("foreground_entered", record = true)
        notifyNow()
    }

    fun onActivityResumed(activity: Activity) {
        syncPermissionUi(activity)
        refreshEnvironment("activity_resumed", activity = null)
        reconcileActiveOperationsWithPermissions()
    }

    fun onForegroundStop() {
        if (!foreground) return
        stopBleScan("activity_stopped")
        stopMediaCapture("activity_stopped")
        tonePlayer.cancel("activity_stopped")
        unregisterBluetoothReceiver()
        unregisterAudioObservers()
        closeProfileProxies()
        foreground = false
        refreshEnvironment("foreground_stopped", activity = null)
        recorder.record("foreground_left")
        notifyNow()
    }

    fun refreshAllFromUser() {
        refreshEnvironment("user_refresh", activity = null)
        refreshBondedAndProfiles("user_refresh")
        refreshRoutes("user_refresh", record = true)
        notifyNow()
    }

    private fun isGranted(permission: String): Boolean =
        appContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun refreshEnvironment(reason: String, activity: Activity?) {
        val currentAdapter = bluetoothManager?.adapter
        adapter = currentAdapter
        val permissionRows = PermissionPolicy.required.map { permission ->
            val granted = isGranted(permission)
            PermissionUi(
                name = permission,
                label = PermissionPolicy.displayName(permission),
                granted = granted,
                permanentlyDenied = permission in permanentlyDenied,
            )
        }
        val adapterState = try {
            currentAdapter?.state ?: -1
        } catch (_: SecurityException) {
            -1
        }
        val enabled = try {
            currentAdapter?.isEnabled == true
        } catch (_: SecurityException) {
            false
        }
        val locationSwitch = try {
            locationManager?.isLocationEnabled == true
        } catch (_: SecurityException) {
            false
        }
        environment = EnvironmentUi(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            release = Build.VERSION.RELEASE.orEmpty(),
            sdk = Build.VERSION.SDK_INT,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE.toLong(),
            bluetoothAvailable = currentAdapter != null,
            bluetoothEnabled = enabled,
            adapterStateLabel = if (currentAdapter == null) "设备无蓝牙适配器" else BluetoothLogic.adapterState(adapterState),
            systemLocationSwitchEnabled = locationSwitch,
            permissions = permissionRows,
        )
        recorder.record(
            "environment_snapshot",
            environmentFields(reason).toMutableMap().apply { put("permissions", permissionFields()) },
        )
        notifyNow()
    }

    private fun environmentFields(reason: String): Map<String, Any?> = linkedMapOf(
        "reason" to reason,
        "manufacturer" to environment.manufacturer,
        "model" to environment.model,
        "androidRelease" to environment.release,
        "androidSdk" to environment.sdk,
        "appVersionName" to environment.versionName,
        "appVersionCode" to environment.versionCode,
        "packageName" to appContext.packageName,
        "bluetoothAdapterAvailable" to environment.bluetoothAvailable,
        "bluetoothEnabled" to environment.bluetoothEnabled,
        "bluetoothAdapterState" to environment.adapterStateLabel,
        "systemLocationSwitchEnabled" to environment.systemLocationSwitchEnabled,
        "locationDataRead" to false,
        "neverForLocationDeclared" to false,
    )

    private fun permissionFields(): Map<String, Any?> = linkedMapOf(
        "BLUETOOTH_SCAN" to linkedMapOf(
            "actualGranted" to isGranted(PermissionPolicy.BLUETOOTH_SCAN),
            "permanentlyDeniedThisRun" to (PermissionPolicy.BLUETOOTH_SCAN in permanentlyDenied),
        ),
        "BLUETOOTH_CONNECT" to linkedMapOf(
            "actualGranted" to isGranted(PermissionPolicy.BLUETOOTH_CONNECT),
            "permanentlyDeniedThisRun" to (PermissionPolicy.BLUETOOTH_CONNECT in permanentlyDenied),
        ),
        "ACCESS_COARSE_LOCATION" to linkedMapOf(
            "actualGranted" to isGranted(PermissionPolicy.ACCESS_COARSE_LOCATION),
            "permanentlyDeniedThisRun" to (PermissionPolicy.ACCESS_COARSE_LOCATION in permanentlyDenied),
            "locationValuesRead" to false,
            "purpose" to "required alongside FINE in the Android 12+ permission dialog",
        ),
        "ACCESS_FINE_LOCATION" to linkedMapOf(
            "actualGranted" to isGranted(PermissionPolicy.ACCESS_FINE_LOCATION),
            "permanentlyDeniedThisRun" to (PermissionPolicy.ACCESS_FINE_LOCATION in permanentlyDenied),
            "locationValuesRead" to false,
            "purpose" to "unfiltered BLE scan admission only",
        ),
    )

    private fun reconcileActiveOperationsWithPermissions() {
        if (scanActive && PermissionPolicy.required.any { !isGranted(it) }) {
            stopBleScan("permission_revoked")
            scanStatus = "权限已撤销，扫描已停止"
        }
        if (foreground && isGranted(PermissionPolicy.BLUETOOTH_CONNECT) && (a2dpProxy == null || headsetProxy == null)) {
            openProfileProxies()
        }
        refreshBondedAndProfiles("activity_resumed")
        refreshRoutes("activity_resumed", record = true)
    }

    fun markScanPermissionRevokedIfNeeded() {
        if (scanActive && PermissionPolicy.required.any { !isGranted(it) }) stopBleScan("permission_revoked")
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (!foreground) return
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
            }
            recorder.record(
                "profile_proxy_connected",
                mapOf("profile" to profileName(profile), "proxyAvailable" to true),
            )
            refreshBondedAndProfiles("profile_proxy_connected")
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
            recorder.record("profile_proxy_disconnected", mapOf("profile" to profileName(profile)))
            notifyNow()
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent ?: return
            try {
                handleBluetoothBroadcast(intent)
            } catch (_: SecurityException) {
                recorder.record(
                    "bluetooth_observer_error",
                    mapOf("action" to (intent.action ?: "unknown"), "errorType" to "SecurityException"),
                )
                notifyNow()
            } catch (_: RuntimeException) {
                recorder.record(
                    "bluetooth_observer_error",
                    mapOf("action" to (intent.action ?: "unknown"), "errorType" to "RuntimeException"),
                )
                notifyNow()
            }
        }
    }

    private fun registerBluetoothReceiver() {
        if (bluetoothReceiverRegistered) return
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
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.registerReceiver(bluetoothReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appContext.registerReceiver(bluetoothReceiver, filter)
            }
            bluetoothReceiverRegistered = true
            recorder.record("bluetooth_observers_registered")
        } catch (_: RuntimeException) {
            recorder.record("bluetooth_observer_registration_failed")
        }
    }

    private fun unregisterBluetoothReceiver() {
        if (!bluetoothReceiverRegistered) return
        try {
            appContext.unregisterReceiver(bluetoothReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was already torn down by the framework.
        }
        bluetoothReceiverRegistered = false
    }

    private fun openProfileProxies() {
        val currentAdapter = bluetoothManager?.adapter ?: return
        adapter = currentAdapter
        try {
            if (a2dpProxy == null) {
                val requested = currentAdapter.getProfileProxy(appContext, profileListener, BluetoothProfile.A2DP)
                recorder.record("profile_proxy_requested", mapOf("profile" to "A2DP", "accepted" to requested))
            }
            if (headsetProxy == null) {
                val requested = currentAdapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HEADSET)
                recorder.record("profile_proxy_requested", mapOf("profile" to "HFP", "accepted" to requested))
            }
        } catch (_: SecurityException) {
            recorder.record("profile_proxy_request_failed", mapOf("errorType" to "SecurityException"))
        } catch (_: RuntimeException) {
            recorder.record("profile_proxy_request_failed", mapOf("errorType" to "RuntimeException"))
        }
        notifyNow()
    }

    private fun closeProfileProxies() {
        val currentAdapter = bluetoothManager?.adapter
        a2dpProxy?.let { proxy -> currentAdapter?.closeProfileProxy(BluetoothProfile.A2DP, proxy) }
        headsetProxy?.let { proxy -> currentAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, proxy) }
        a2dpProxy = null
        headsetProxy = null
    }

    private fun handleBluetoothBroadcast(intent: Intent) {
        val action = intent.action ?: return
        when (action) {
            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)
                val previous = intent.getIntExtra(BluetoothAdapter.EXTRA_PREVIOUS_STATE, -1)
                recorder.record(
                    "adapter_state_changed",
                    mapOf(
                        "state" to BluetoothLogic.adapterState(state),
                        "previousState" to BluetoothLogic.adapterState(previous),
                    ),
                )
                refreshEnvironment("adapter_state_changed", activity = null)
                if (scanActive && state != BluetoothLogic.STATE_ON) stopBleScan("adapter_no_longer_enabled")
                refreshBondedAndProfiles("adapter_state_changed")
            }
            BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                val device = intent.bluetoothDeviceExtra()
                val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothLogic.BOND_NONE)
                val previous = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, BluetoothLogic.BOND_NONE)
                recorder.record(
                    "bond_state_changed",
                    deviceFields(device).toMutableMap().apply {
                        put("state", BluetoothLogic.bondState(state))
                        put("previousState", BluetoothLogic.bondState(previous))
                    },
                )
                refreshBondedAndProfiles("bond_state_changed")
            }
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                val device = intent.bluetoothDeviceExtra()
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                val previous = intent.getIntExtra(BluetoothProfile.EXTRA_PREVIOUS_STATE, -1)
                val proxyState = try { device?.let { a2dpProxy?.getConnectionState(it) } } catch (_: SecurityException) { null }
                recorder.record(
                    "a2dp_connection_state_changed",
                    deviceFields(device).toMutableMap().apply {
                        put("broadcastState", BluetoothLogic.profileState(state))
                        put("previousBroadcastState", BluetoothLogic.profileState(previous))
                        put("proxyConnectionState", (proxyState?.let(BluetoothLogic::profileState) ?: "unavailable"))
                    },
                )
                refreshBondedAndProfiles("a2dp_connection_state_changed")
            }
            BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED -> {
                val device = intent.bluetoothDeviceExtra()
                val state = intent.getIntExtra(BluetoothA2dp.EXTRA_STATE, -1)
                recorder.record(
                    "a2dp_playing_state_changed",
                    deviceFields(device).toMutableMap().apply {
                        put("state", if (state == BluetoothA2dp.STATE_PLAYING) "PLAYING" else if (state == BluetoothA2dp.STATE_NOT_PLAYING) "NOT_PLAYING" else "UNKNOWN_$state")
                    },
                )
                notifyNow()
            }
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                val device = intent.bluetoothDeviceExtra()
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                val previous = intent.getIntExtra(BluetoothProfile.EXTRA_PREVIOUS_STATE, -1)
                val proxyState = try { device?.let { headsetProxy?.getConnectionState(it) } } catch (_: SecurityException) { null }
                recorder.record(
                    "hfp_connection_state_changed",
                    deviceFields(device).toMutableMap().apply {
                        put("broadcastState", BluetoothLogic.profileState(state))
                        put("previousBroadcastState", BluetoothLogic.profileState(previous))
                        put("proxyConnectionState", (proxyState?.let(BluetoothLogic::profileState) ?: "unavailable"))
                    },
                )
                refreshBondedAndProfiles("hfp_connection_state_changed")
            }
            BluetoothHeadset.ACTION_AUDIO_STATE_CHANGED -> {
                val device = intent.bluetoothDeviceExtra()
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                val previous = intent.getIntExtra(BluetoothProfile.EXTRA_PREVIOUS_STATE, -1)
                recorder.record(
                    "hfp_audio_state_changed",
                    deviceFields(device).toMutableMap().apply {
                        put("state", BluetoothLogic.hfpAudioState(state))
                        put("previousState", BluetoothLogic.hfpAudioState(previous))
                    },
                )
                refreshBondedAndProfiles("hfp_audio_state_changed")
            }
            BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val device = intent.bluetoothDeviceExtra()
                recorder.record(
                    "acl_state_changed",
                    deviceFields(device).toMutableMap().apply {
                        put("state", if (action == BluetoothDevice.ACTION_ACL_CONNECTED) "CONNECTED" else "DISCONNECTED")
                    },
                )
                refreshBondedAndProfiles("acl_state_changed")
            }
        }
    }

    private fun refreshBondedAndProfiles(reason: String) {
        val rows = mutableListOf<BondedDeviceUi>()
        val eventRows = mutableListOf<Map<String, Any?>>()
        if (!isGranted(PermissionPolicy.BLUETOOTH_CONNECT)) {
            bondedDevices = emptyList()
            recorder.record(
                "bluetooth_state_snapshot",
                mapOf(
                    "reason" to reason,
                    "availability" to "BLUETOOTH_CONNECT permission missing",
                    "devices" to emptyList<Any?>(),
                ),
            )
            notifyNow()
            return
        }
        try {
            val currentAdapter = bluetoothManager?.adapter
            adapter = currentAdapter
            currentAdapter?.bondedDevices.orEmpty().forEach { device ->
                val alias = aliasRegistry.aliasFor(device.address, AddressAliasRegistry.Kind.CLASSIC)
                val nameHint = Redaction.sanitizeDeviceName(device.name)
                val bond = try { device.bondState } catch (_: SecurityException) { -1 }
                val a2dpState = try { a2dpProxy?.getConnectionState(device) ?: -1 } catch (_: SecurityException) { -1 }
                val hfpState = try { headsetProxy?.getConnectionState(device) ?: -1 } catch (_: SecurityException) { -1 }
                val hfpAudio = try {
                    when {
                        headsetProxy == null -> -1
                        headsetProxy?.isAudioConnected(device) == true -> BluetoothLogic.HFP_AUDIO_CONNECTED
                        else -> BluetoothLogic.HFP_AUDIO_DISCONNECTED
                    }
                } catch (_: SecurityException) {
                    -1
                }
                val a2dpLabel = if (a2dpState == -1) "代理未就绪" else BluetoothLogic.profileState(a2dpState)
                val hfpLabel = if (hfpState == -1) "代理未就绪" else BluetoothLogic.profileState(hfpState)
                val hfpAudioLabel = if (hfpAudio == -1) "代理未就绪" else BluetoothLogic.hfpAudioState(hfpAudio)
                rows += BondedDeviceUi(alias, nameHint, BluetoothLogic.bondState(bond), a2dpLabel, hfpLabel, hfpAudioLabel)
                eventRows += linkedMapOf(
                    "deviceAlias" to alias,
                    "deviceNameHint" to nameHint,
                    "bondState" to BluetoothLogic.bondState(bond),
                    "a2dpConnection" to a2dpLabel,
                    "hfpConnection" to hfpLabel,
                    "hfpAudio" to hfpAudioLabel,
                )
            }
            bondedDevices = rows
            recorder.record(
                "bluetooth_state_snapshot",
                mapOf(
                    "reason" to reason,
                    "availability" to "available",
                    "a2dpProxyReady" to (a2dpProxy != null),
                    "hfpProxyReady" to (headsetProxy != null),
                    "devices" to eventRows,
                ),
            )
        } catch (_: SecurityException) {
            bondedDevices = emptyList()
            recorder.record("bluetooth_state_unavailable", mapOf("reason" to reason, "errorType" to "SecurityException"))
        } catch (_: RuntimeException) {
            bondedDevices = emptyList()
            recorder.record("bluetooth_state_unavailable", mapOf("reason" to reason, "errorType" to "RuntimeException"))
        }
        notifyNow()
    }

    private fun deviceFields(device: BluetoothDevice?): Map<String, Any?> {
        if (device == null) return mapOf("deviceAlias" to "unavailable", "deviceNameHint" to null)
        val alias = aliasRegistry.aliasFor(device.address, AddressAliasRegistry.Kind.CLASSIC)
        val safeName = try { Redaction.sanitizeDeviceName(device.name) } catch (_: SecurityException) { null }
        return mapOf("deviceAlias" to alias, "deviceNameHint" to safeName)
    }

    private fun profileName(profile: Int): String = when (profile) {
        BluetoothProfile.A2DP -> "A2DP"
        BluetoothProfile.HEADSET -> "HFP"
        else -> "PROFILE_$profile"
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            recorder.record(
                "audio_devices_added",
                mapOf("deviceTypes" to addedDevices.map { BluetoothLogic.audioDeviceType(it.type) }),
            )
            refreshRoutes("audio_devices_added", record = true)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            recorder.record(
                "audio_devices_removed",
                mapOf("deviceTypes" to removedDevices.map { BluetoothLogic.audioDeviceType(it.type) }),
            )
            refreshRoutes("audio_devices_removed", record = true)
        }
    }

    private val communicationDeviceListener = AudioManager.OnCommunicationDeviceChangedListener { device ->
        recorder.record(
            "communication_device_changed",
            mapOf("communicationDeviceType" to deviceType(device)),
        )
        refreshRoutes("communication_device_changed", record = true)
    }

    private fun registerAudioObservers() {
        if (!audioCallbackRegistered) {
            try {
                audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
                audioCallbackRegistered = true
                recorder.record("audio_device_observer_registered")
            } catch (_: RuntimeException) {
                recorder.record("audio_device_observer_registration_failed")
            }
        }
        if (!communicationListenerRegistered) {
            try {
                audioManager.addOnCommunicationDeviceChangedListener(appContext.mainExecutor, communicationDeviceListener)
                communicationListenerRegistered = true
                recorder.record("communication_device_observer_registered")
            } catch (_: RuntimeException) {
                recorder.record("communication_device_observer_registration_failed")
            }
        }
    }

    private fun unregisterAudioObservers() {
        if (audioCallbackRegistered) {
            try {
                audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
            } catch (_: IllegalArgumentException) {
                // Already unregistered by the framework.
            }
            audioCallbackRegistered = false
        }
        if (communicationListenerRegistered) {
            try {
                audioManager.removeOnCommunicationDeviceChangedListener(communicationDeviceListener)
            } catch (_: RuntimeException) {
                // Listener belongs to the Activity lifetime and is being torn down anyway.
            }
            communicationListenerRegistered = false
        }
    }

    private fun refreshRoutes(reason: String, record: Boolean) {
        val media = queryRouteCandidates(AudioAttributes.USAGE_MEDIA)
        val voice = queryRouteCandidates(AudioAttributes.USAGE_VOICE_COMMUNICATION)
        val communication = try { audioManager.communicationDevice } catch (_: RuntimeException) { null }
        audioRoute = AudioRouteUi(
            mediaCandidates = media,
            voiceCandidates = voice,
            communicationDevice = deviceType(communication),
        )
        if (record) {
            recorder.record(
                "audio_route_snapshot",
                mapOf(
                    "reason" to reason,
                    "routeQueryMethod" to if (Build.VERSION.SDK_INT >= 33) "getAudioDevicesForAttributes" else "getDevices_outputs_fallback",
                    "mediaAttributeRoutedDeviceTypes" to media,
                    "voiceCommunicationAttributeRoutedDeviceTypes" to voice,
                    "selectedCommunicationDeviceType" to audioRoute.communicationDevice,
                    "audioMode" to audioManager.mode,
                    "actualAudibilityInferred" to false,
                ),
            )
        }
        notifyNow()
    }

    private fun queryRouteCandidates(usage: Int): List<String> {
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                val attributes = AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(
                        if (usage == AudioAttributes.USAGE_VOICE_COMMUNICATION) {
                            AudioAttributes.CONTENT_TYPE_SPEECH
                        } else {
                            AudioAttributes.CONTENT_TYPE_MUSIC
                        },
                    )
                    .build()
                audioManager.getAudioDevicesForAttributes(attributes).map { BluetoothLogic.audioDeviceType(it.type) }.distinct()
            } else {
                audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                    .filter { it.isSink }
                    .map { BluetoothLogic.audioDeviceType(it.type) }
                    .distinct()
            }
        } catch (_: RuntimeException) {
            emptyList()
        }
    }

    private fun deviceType(device: AudioDeviceInfo?): String =
        device?.let { BluetoothLogic.audioDeviceType(it.type) } ?: "NONE"

    fun startBleScan() {
        if (scanActive) return
        recorder.record("scan_start_requested")
        if (!foreground) {
            failScanStart("foreground_required", "请让探针保持在前台")
            return
        }
        if (scanCapReached) {
            failScanStart("result_cap_already_reached", "本次运行已达结果上限，请先导出")
            return
        }
        val missing = PermissionPolicy.required.filter { !isGranted(it) }
        if (missing.isNotEmpty()) {
            recorder.record("scan_unavailable", mapOf("reason" to "permission_missing", "missing" to missing))
            scanStatus = "缺少权限，未启动扫描"
            notifyNow()
            return
        }
        val currentAdapter = try { bluetoothManager?.adapter } catch (_: RuntimeException) { null }
        adapter = currentAdapter
        if (currentAdapter == null) {
            recorder.record("scan_unavailable", mapOf("reason" to "bluetooth_adapter_unavailable"))
            scanStatus = "此设备没有可用蓝牙适配器"
            notifyNow()
            return
        }
        val enabled = try { currentAdapter.isEnabled } catch (_: SecurityException) { false }
        if (!enabled) {
            recorder.record("scan_unavailable", mapOf("reason" to "bluetooth_disabled"))
            scanStatus = "蓝牙关闭，未启动扫描"
            notifyNow()
            return
        }
        val scanner = try { currentAdapter.bluetoothLeScanner } catch (_: SecurityException) { null }
        if (scanner == null) {
            recorder.record("scan_unavailable", mapOf("reason" to "scanner_unavailable"))
            scanStatus = "蓝牙扫描器不可用"
            notifyNow()
            return
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
            .setNumOfMatches(ScanSettings.MATCH_NUM_MAX_ADVERTISEMENT)
            .build()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                recordBleResult(callbackType, result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { recordBleResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
            }

            override fun onScanFailed(errorCode: Int) {
                if (activeScanCallback !== this) return
                val wasActive = scanActive
                scanActive = false
                activeScanner = null
                activeScanCallback = null
                clearScanActiveMarker()
                scanStatus = "扫描失败：${BluetoothLogic.scanFailure(errorCode)}"
                recorder.record(
                    "scan_failed",
                    mapOf("errorCode" to errorCode, "errorLabel" to BluetoothLogic.scanFailure(errorCode), "wasActive" to wasActive),
                )
                notifyNow()
            }
        }
        activeScanner = scanner
        activeScanCallback = callback
        scanActive = true
        scanStatus = "扫描启动中…"
        try {
            // No filters and neverForLocation is absent: one unfiltered callback stream,
            // including legacy and extended advertisements, with no GATT connection.
            scanner.startScan(null, settings, callback)
        } catch (_: SecurityException) {
            activeScanner = null
            activeScanCallback = null
            scanActive = false
            recorder.record("scan_start_failed", mapOf("errorType" to "SecurityException"))
            scanStatus = "系统拒绝启动扫描（权限或系统策略）"
            notifyNow()
            return
        } catch (_: RuntimeException) {
            activeScanner = null
            activeScanCallback = null
            scanActive = false
            recorder.record("scan_start_failed", mapOf("errorType" to "RuntimeException"))
            scanStatus = "蓝牙栈拒绝启动扫描"
            notifyNow()
            return
        }
        if (scanActive) {
            scanStatus = "正在前台扫描（无过滤器）"
            recorder.record(
                "scan_started",
                mapOf(
                    "filters" to "none",
                    "scanMode" to "LOW_LATENCY",
                    "reportDelayMs" to 0,
                    "callbacksForLegacyAndExtended" to true,
                    "systemLocationSwitchEnabled" to environment.systemLocationSwitchEnabled,
                ),
            )
            writeScanActiveMarker()
        }
        notifyNow()
    }

    private fun failScanStart(reason: String, userStatus: String) {
        recorder.record("scan_unavailable", mapOf("reason" to reason))
        scanStatus = userStatus
        notifyNow()
    }

    fun stopBleScan(reason: String) {
        if (!scanActive) return
        scanActive = false
        val scanner = activeScanner
        val callback = activeScanCallback
        activeScanner = null
        activeScanCallback = null
        if (scanner != null && callback != null) {
            try {
                scanner.stopScan(callback)
            } catch (_: SecurityException) {
                recorder.record("scan_stop_call_failed", mapOf("reason" to reason, "errorType" to "SecurityException"))
            } catch (_: RuntimeException) {
                recorder.record("scan_stop_call_failed", mapOf("reason" to reason, "errorType" to "RuntimeException"))
            }
        }
        scanStatus = scanStopLabel(reason)
        clearScanActiveMarker()
        recorder.record("scan_stopped", mapOf("reason" to reason, "resultCount" to scanResultCount))
        notifyNow()
    }

    private fun scanStopLabel(reason: String): String = when (reason) {
        "user_requested" -> "已停止扫描"
        "result_cap_reached" -> "达到 $MAX_SCAN_RESULTS 条结果上限，已自动停止"
        "permission_revoked" -> "权限已撤销，扫描已停止"
        "adapter_no_longer_enabled" -> "蓝牙关闭，扫描已停止"
        "activity_stopped" -> "应用进入后台，扫描已停止"
        "event_store_cap_reached" -> "事件存储达到上限，扫描已停止"
        else -> "扫描已停止（$reason）"
    }

    private fun recordBleResult(callbackType: Int, result: ScanResult) {
        if (!scanActive || activeScanCallback == null) return
        if (PermissionPolicy.required.any { !isGranted(it) }) {
            stopBleScan("permission_revoked")
            return
        }
        if (scanResultCount >= MAX_SCAN_RESULTS) {
            scanCapReached = true
            stopBleScan("result_cap_reached")
            return
        }
        try {
            val device = result.device
            val hardwareAddress = try { result.device.address } catch (_: SecurityException) { null }
            val alias = aliasRegistry.aliasFor(hardwareAddress, AddressAliasRegistry.Kind.BLE)
            val addressType = if (Build.VERSION.SDK_INT >= 35) {
                try { BluetoothLogic.addressType(device.addressType) } catch (_: SecurityException) { "unavailable" }
            } else {
                "unavailable_before_api35"
            }
            val scanRecord = result.scanRecord
            val rawBytes = scanRecord?.bytes
            val fallbackApplePayload = try { scanRecord?.getManufacturerSpecificData(APPLE_COMPANY_ID) } catch (_: RuntimeException) { null }
            val parsed = ScanRecordParser.parseAndSanitize(rawBytes, fallbackApplePayload)
            val observation = BleObservation(
                sessionAlias = alias,
                rssiDbm = result.rssi,
                observedMonotonicNanos = result.timestampNanos,
                observedUtc = Instant.now().toString(),
                addressType = addressType,
                connectable = result.isConnectable,
                legacy = result.isLegacy,
                callbackType = callbackType,
                primaryPhy = result.primaryPhy,
                secondaryPhy = result.secondaryPhy,
                txPower = result.txPower,
            )
            val fields = BleEventFields.build(observation, parsed)
            if (!recorder.record("scan_result", fields)) {
                scanCapReached = true
                stopBleScan("event_store_cap_reached")
                return
            }
            scanResultCount += 1
            parsed.appleManufacturer?.let { apple ->
                appleResultCount += 1
                recentApple.addFirst(
                    AppleBroadcastUi(
                        alias = alias,
                        observedUtc = observation.observedUtc,
                        rssiDbm = observation.rssiDbm,
                        manufacturerDataHex = apple.manufacturerDataHex,
                        rawLength = apple.rawLength,
                        payloadLength = apple.payloadLength,
                    ),
                )
                while (recentApple.size > MAX_RECENT_APPLE) recentApple.removeLast()
            }
            if (scanResultCount >= MAX_SCAN_RESULTS) {
                scanCapReached = true
                stopBleScan("result_cap_reached")
            } else {
                scheduleThrottledUi()
            }
        } catch (_: SecurityException) {
            recorder.record("scan_result_unavailable", mapOf("errorType" to "SecurityException"))
            stopBleScan("permission_revoked")
        } catch (_: RuntimeException) {
            recorder.record("scan_result_unavailable", mapOf("errorType" to "RuntimeException"))
            scheduleThrottledUi()
        }
    }

    private fun scanMarkerFile(): File = File(appContext.filesDir, "probe_scan_active.marker")

    private fun writeScanActiveMarker() {
        try {
            val marker = scanMarkerFile()
            FileOutputStream(marker).use { output ->
                output.write("$runId\n$runStartedAtUtc\n".toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
        } catch (_: Exception) {
            recorder.record("scan_interrupt_marker_failed")
        }
    }

    private fun clearScanActiveMarker() {
        try {
            val marker = scanMarkerFile()
            if (marker.exists()) marker.delete()
        } catch (_: SecurityException) {
            // The marker is in our private files directory; a failed cleanup is non-fatal.
        }
    }

    private fun recoverInterruptedScanMarker() {
        val marker = scanMarkerFile()
        if (!marker.exists()) return
        val lines = try { marker.readLines().take(2) } catch (_: Exception) { emptyList() }
        try {
            marker.delete()
        } catch (_: SecurityException) {
            // Recovery may continue in memory even if cleanup is denied.
        }
        val previousRunId = lines.getOrNull(0).orEmpty()
        val previousStartedAtUtc = lines.getOrNull(1).orEmpty()
        val missing = PermissionPolicy.required.filter { !isGranted(it) }
        val permissionsMissing = missing.isNotEmpty()
        scanStatus = if (permissionsMissing) {
            "上次扫描被进程中断；重新打开时权限已缺失"
        } else {
            "上次扫描被进程中断，已清除活动标记"
        }
        recorder.record(
            "scan_stopped",
            mapOf(
                "reason" to if (permissionsMissing) "permission_revoked_after_process_restart" else "process_interrupted_previous_run",
                "observedBy" to "persisted_active_marker_recovered_on_next_start",
                "permissionsMissingOnRecovery" to missing,
                "previousRunId" to previousRunId.ifEmpty { "unrecorded" },
                "previousRunStartedAtUtc" to previousStartedAtUtc.ifEmpty { "unrecorded" },
                "previousRunEventsRecovered" to false,
            ),
        )
    }

    private val mediaCallback = object : MediaSession.Callback() {
        override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
            @Suppress("DEPRECATION")
            val key = mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
            if (key != null && mediaCaptureActive) {
                val now = Instant.now().toString()
                val keyName = BluetoothLogic.mediaKeyName(key.keyCode)
                val actionName = BluetoothLogic.keyAction(key.action)
                callbackEventCount += 1
                latestCallback = "$now · $keyName · $actionName"
                recorder.record(
                    "media_button_callback",
                    mapOf(
                        "source" to "MediaSession.Callback.onMediaButtonEvent",
                        "keyCode" to key.keyCode,
                        "keyName" to keyName,
                        "action" to actionName,
                        "repeatCount" to key.repeatCount,
                        "downTime" to key.downTime,
                        "eventTime" to key.eventTime,
                        "captureSessionActive" to true,
                    ),
                )
                notifyNow()
            }
            // Claim only the common media-button vocabulary while this test session is active.
            return mediaCaptureActive
        }
    }

    fun startMediaCapture() {
        if (mediaCaptureActive) return
        if (!foreground) {
            recorder.record("media_capture_start_failed", mapOf("reason" to "foreground_required"))
            notifyNow()
            return
        }
        var newSession: MediaSession? = null
        try {
            val session = MediaSession(appContext, "LiltProbeCapture")
            newSession = session
            mediaSession = session
            session.apply {
                @Suppress("DEPRECATION")
                setFlags(
                    MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                        MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS,
                )
                setPlaybackState(
                    PlaybackState.Builder()
                        // A paused harness is eligible for ordinary media-key selection while
                        // producing no playback. The app never advances this state itself.
                        .setState(PlaybackState.STATE_PAUSED, 0L, 0f)
                        .setActions(
                            PlaybackState.ACTION_PLAY or
                                PlaybackState.ACTION_PAUSE or
                                PlaybackState.ACTION_PLAY_PAUSE or
                                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                                PlaybackState.ACTION_SKIP_TO_NEXT or
                                PlaybackState.ACTION_STOP,
                        )
                        .build(),
                )
                setCallback(mediaCallback, mainHandler)
                setActive(true)
            }
            mediaCaptureActive = session.isActive
            if (mediaCaptureActive) {
                recorder.record(
                    "media_capture_started",
                    mapOf(
                        "mediaSessionActiveRequested" to true,
                        "mediaSessionIsActive" to session.isActive,
                        "playbackState" to "STATE_PAUSED",
                        "harnessProducesAudio" to false,
                        "note" to "A paused, silent test session is eligible for system selection; callbacks are recorded only when delivered.",
                    ),
                )
            } else {
                recorder.record("media_capture_start_failed", mapOf("reason" to "session_not_active_after_setActive_true"))
                session.release()
                mediaSession = null
            }
        } catch (_: RuntimeException) {
            (newSession ?: mediaSession)?.let { runCatching { it.release() } }
            mediaSession = null
            mediaCaptureActive = false
            recorder.record("media_capture_start_failed", mapOf("reason" to "RuntimeException"))
        }
        notifyNow()
    }

    fun stopMediaCapture(reason: String) {
        if (!mediaCaptureActive && mediaSession == null) return
        val session = mediaSession
        mediaCaptureActive = false
        mediaSession = null
        try {
            session?.setActive(false)
            session?.setCallback(null)
            session?.release()
        } catch (_: RuntimeException) {
            recorder.record("media_capture_release_error", mapOf("errorType" to "RuntimeException"))
        }
        recorder.record(
            "media_capture_stopped",
            mapOf("reason" to reason, "setActiveFalseAttempted" to (session != null), "releaseAttempted" to (session != null)),
        )
        notifyNow()
    }

    fun dispatchMediaKey(keyCode: Int) {
        if (!foreground) {
            recorder.record("media_key_dispatch_failed", mapOf("reason" to "foreground_required", "keyCode" to keyCode))
            notifyNow()
            return
        }
        val keyName = BluetoothLogic.mediaKeyName(keyCode)
        val down = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
        try {
            audioManager.dispatchMediaKeyEvent(down)
            recorder.record(
                "media_key_dispatch_call_returned",
                mapOf("keyCode" to keyCode, "keyName" to keyName, "action" to "DOWN", "deliveryConfirmed" to false),
            )
        } catch (_: RuntimeException) {
            recorder.record(
                "media_key_dispatch_failed",
                mapOf("keyCode" to keyCode, "keyName" to keyName, "action" to "DOWN", "errorType" to "RuntimeException"),
            )
            notifyNow()
            return
        }
        val up = KeyEvent(KeyEvent.ACTION_UP, keyCode)
        try {
            audioManager.dispatchMediaKeyEvent(up)
            recorder.record(
                "media_key_dispatch_call_returned",
                mapOf("keyCode" to keyCode, "keyName" to keyName, "action" to "UP", "deliveryConfirmed" to false),
            )
            dispatchPairCount += 1
        } catch (_: RuntimeException) {
            recorder.record(
                "media_key_dispatch_failed",
                mapOf("keyCode" to keyCode, "keyName" to keyName, "action" to "UP", "errorType" to "RuntimeException"),
            )
        }
        notifyNow()
    }

    fun dispatchPlayPause() = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

    fun dispatchPlay() = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)

    fun dispatchPause() = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)

    fun dispatchPrevious() = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    fun dispatchNext() = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)

    fun playOptionalTone() {
        if (!foreground) return
        recorder.record("tone_440hz_requested", mapOf("frequencyHz" to 440, "relativeGain" to 0.08))
        tonePlayer.play()
        notifyNow()
    }

    fun markScene(label: String) {
        val clean = label.trim().take(80)
        if (clean.isEmpty()) return
        recorder.record(
            "scene_marker",
            mapOf("label" to clean, "source" to if (label in BUILT_IN_SCENES) "button" else "custom_note"),
        )
        notifyNow()
    }

    fun exportNow(): Boolean {
        if (exportRunning) return false
        exportRunning = true
        lastExportError = null
        val capturedAt = Instant.now()
        val generatedAtUtc = capturedAt.toString()
        val metadata = linkedMapOf<String, Any?>(
            "packageName" to appContext.packageName,
            "versionName" to BuildConfig.VERSION_NAME,
            "versionCode" to BuildConfig.VERSION_CODE,
            "buildType" to BuildConfig.BUILD_TYPE,
        )
        val environmentSnapshot = environmentFields("export_snapshot").toMutableMap().apply {
            put("permissions", permissionFields())
        }
        val permissionsSnapshot = permissionFields()
        val eventsSnapshot = recorder.snapshot()
        val dropped = recorder.droppedCount()
        val formatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC)
        val fileName = "lilt-probe-${formatter.format(capturedAt)}.json"
        notifyNow()

        ioExecutor.execute {
            try {
                val directory = File(appContext.filesDir, "exports").apply { mkdirs() }
                val target = File(directory, fileName)
                val temporary = File(directory, "$fileName.tmp")
                val json = ExportBuilder.render(
                    generatedAtUtc = generatedAtUtc,
                    runId = runId,
                    runStartedAtUtc = runStartedAtUtc,
                    appMetadata = metadata,
                    environment = environmentSnapshot,
                    permissions = permissionsSnapshot,
                    events = eventsSnapshot,
                    droppedEventCount = dropped,
                )
                FileOutputStream(temporary).use { output ->
                    output.write(json.toByteArray(Charsets.UTF_8))
                    output.fd.sync()
                }
                if (target.exists()) target.delete()
                if (!temporary.renameTo(target)) {
                    temporary.copyTo(target, overwrite = true)
                    temporary.delete()
                }
                mainHandler.post {
                    exportRunning = false
                    lastExportFile = target
                    recorder.record(
                        "export_created",
                        mapOf("fileName" to target.name, "byteLength" to target.length(), "eventCount" to eventsSnapshot.size),
                    )
                    notifyNow()
                }
            } catch (_: Exception) {
                mainHandler.post {
                    exportRunning = false
                    lastExportError = "导出失败，请检查应用私有存储空间"
                    recorder.record("export_failed", mapOf("errorType" to "export_io_or_serialization"))
                    notifyNow()
                }
            }
        }
        return true
    }

    fun latestExportFile(): File? = lastExportFile

    private fun scheduleThrottledUi() {
        if (throttledUiPending) return
        throttledUiPending = true
        mainHandler.postDelayed({
            throttledUiPending = false
            notifyNow()
        }, 250)
    }

    private fun notifyNow() {
        listeners.forEach { it.onProbeChanged() }
    }

    fun interface Listener {
        fun onProbeChanged()
    }

    companion object {
        const val MAX_SCAN_RESULTS = 5_000
        const val MAX_RECENT_APPLE = 30
        private const val APPLE_COMPANY_ID = 0x004C

        val BUILT_IN_SCENES = listOf(
            "开盖", "双耳入耳", "单耳入耳", "摘下", "入盒", "合盒", "播放", "暂停",
            "断开", "重连", "ANC", "通透", "自适应",
        )
    }
}

@Suppress("DEPRECATION")
private fun Intent.bluetoothDeviceExtra(): BluetoothDevice? = getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
