package app.airpodsandroid.corelab

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.bluetooth.BluetoothSocketSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.airpodsandroid.corelab.core.AapObservationOutcome
import app.airpodsandroid.corelab.core.AapObservationPhase
import app.airpodsandroid.corelab.core.AapReadOnlyObservation
import app.airpodsandroid.corelab.core.AapReadOnlyFrame
import app.airpodsandroid.corelab.core.AapReadOnlyPackets
import app.airpodsandroid.corelab.core.AapReadOnlyParser
import app.airpodsandroid.corelab.core.AppleAdvertisementParser
import app.airpodsandroid.corelab.core.InsetValues
import app.airpodsandroid.corelab.core.PublicApiProbeRenderer
import app.airpodsandroid.corelab.core.PublicApiStage
import app.airpodsandroid.corelab.core.PublicL2capApiProbe
import app.airpodsandroid.corelab.core.SafePublicApiDiagnostics
import app.airpodsandroid.corelab.core.WindowInsetPolicy
import java.time.Instant
import java.util.concurrent.Executors

/**
 * Isolated first experiment. This activity never sends an AACP control command (opcode 0x09) or
 * a proximity-key request, stores no addresses or payloads, and has no export capability.
 */
class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var bleOutput: TextView
    private lateinit var aacpOutput: TextView
    private lateinit var candidateStatus: TextView
    private lateinit var scanButton: Button
    private lateinit var connectButton: Button
    private lateinit var initExtButton: Button

    private val executor = Executors.newSingleThreadExecutor()
    private val optionalSendExecutor = Executors.newSingleThreadExecutor()
    private val aliases = HashMap<BluetoothDevice, String>()
    private val bleLines = ArrayDeque<String>()
    private val aacpLines = ArrayDeque<String>()
    private var scanCallback: ScanCallback? = null
    private var scanSequence = 0
    private var appleCount = 0
    @Volatile private var aacpSocket: BluetoothSocket? = null
    @Volatile private var aacpGeneration = 0
    private var candidates: List<BluetoothDevice> = emptyList()
    private var candidateIndex = 0
    private var observation = AapReadOnlyObservation()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureEdgeToEdge()
        val edgeRoot = buildUi()
        setContentView(edgeRoot)
        WindowCompat.getInsetsController(window, edgeRoot).run {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        ViewCompat.requestApplyInsets(edgeRoot)
        status.text = if (missingPermissions().isEmpty()) {
            "权限已授予。此实验只观察 BLE，或订阅 AACP 电量/入耳/当前模式；不会写模式。"
        } else {
            "等待权限。此实验只观察 BLE，或订阅 AACP 电量/入耳/当前模式；不会写模式。"
        }
        refreshCandidates()
    }

    @Suppress("DEPRECATION")
    private fun configureEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.isNavigationBarContrastEnforced = false
    }

    private fun buildUi(): View {
        val paper = Color.rgb(248, 246, 241)
        val scroll = ScrollView(this).apply {
            setBackgroundColor(paper)
            isFillViewport = true
            clipToPadding = true
            clipChildren = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }
        root.addView(title("Lilt corelab · Android 17 只读"))
        status = body().also { root.addView(it) }
        root.addView(buttonRow(
            Button(this).also { scanButton = it; it.text = "权限并扫描"; it.setOnClickListener { requestPermissionsAndScan() } },
            Button(this).also { it.text = "停止 BLE"; it.setOnClickListener { stopBleScan("用户停止") } },
        ))
        root.addView(section("BLE 原始观察（未知格式只保留原始 payload）"))
        bleOutput = body(12f).also { root.addView(it) }

        root.addView(section("AACP PSM 0x1001（公开 API）"))
        candidateStatus = body().also { root.addView(it) }
        connectButton = Button(this).apply {
            text = "只读握手并订阅通知"
            setOnClickListener { startAacp() }
        }
        initExtButton = Button(this).apply {
            isAllCaps = false
            text = "可选 InitExt（默认不发）"
            isEnabled = false
            setOnClickListener { confirmOptionalInitExt() }
        }
        root.addView(Button(this).apply {
            text = "公开 API 能力探测（不连接、不选设备）"
            setOnClickListener { runPublicApiCapabilityProbe() }
        })
        root.addView(buttonRow(
            Button(this).also { it.text = "下一个已绑定经典设备"; it.setOnClickListener { nextCandidate() } },
            Button(this).also { it.text = "断开实验"; it.setOnClickListener { stopAacp("用户停止") } },
        ))
        root.addView(buttonRow(connectButton, initExtButton))
        root.addView(body(13f).also {
            it.text = "默认基线只发 1 次握手和 2 次通知订阅。InitExt 是另一步手动可选项：只为当前会话追加一次，不是听音模式写入；基线阶段始终单独保留。"
        })
        aacpOutput = body(12f).also { root.addView(it) }
        root.addView(body(13f).also {
            it.text = "安全边界：不显示本地名称、MAC、序列号、密钥或其他包体；不请求 0x30/0x31 密钥；不发送 0x09 控制写入；无 root、反射或 native hook。仅保存在本次内存。"
        })
        scroll.addView(root)

        val edgeRoot = FrameLayout(this).apply {
            setBackgroundColor(paper)
            clipToPadding = true
            clipChildren = true
            addView(
                scroll,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        ViewCompat.setOnApplyWindowInsetsListener(edgeRoot) { view, windowInsets ->
            val safeArea = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val padding = WindowInsetPolicy.contentPadding(
                safeArea = InsetValues(safeArea.left, safeArea.top, safeArea.right, safeArea.bottom),
                ime = InsetValues(ime.left, ime.top, ime.right, ime.bottom),
            )
            view.setPadding(padding.left, padding.top, padding.right, padding.bottom)
            WindowInsetsCompat.CONSUMED
        }
        return edgeRoot
    }

    private fun title(value: String) = TextView(this).apply { text = value; textSize = 21f }
    private fun section(value: String) = TextView(this).apply {
        text = value
        textSize = 16f
        setPadding(0, dp(20), 0, dp(6))
    }
    private fun body(size: Float = 15f) = TextView(this).apply {
        textSize = size
        setTextIsSelectable(true)
        setPadding(0, dp(6), 0, dp(6))
    }
    private fun buttonRow(first: Button, second: Button) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(first, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(second, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun requiredPermissions() = arrayOf(
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION,
    )

    private fun missingPermissions(): List<String> =
        requiredPermissions().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    private fun requestPermissionsAndScan() {
        val missing = missingPermissions()
        if (missing.isEmpty()) startBleScan() else requestPermissions(missing.toTypedArray(), 37)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != 37) return
        refreshCandidates()
        if (missingPermissions().isEmpty()) startBleScan() else {
            status.text = "失败：权限不完整（${missingPermissions().joinToString { it.substringAfterLast('.') }}）；未扫描或连接。"
        }
    }

    private fun startBleScan() {
        if (missingPermissions().isNotEmpty()) {
            status.text = "失败：缺少 BLE/连接权限；未扫描。"
            return
        }
        if (scanCallback != null) return
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            status.text = "失败：本机没有蓝牙适配器。"
            return
        }
        if (!adapter.isEnabled) {
            status.text = "失败：蓝牙未开启。"
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            status.text = "失败：系统未提供 BLE 扫描器。"
            return
        }
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) = recordScan(result)
            override fun onScanFailed(errorCode: Int) {
                scanCallback = null
                scanButton.isEnabled = true
                status.text = "失败：BLE 扫描器返回错误 $errorCode。"
            }
        }
        scanCallback = callback
        scanButton.isEnabled = false
        appleCount = 0
        status.text = "BLE 扫描中（无厂商过滤，仅展示 Apple payload）…"
        try {
            scanner.startScan(
                null,
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                callback,
            )
        } catch (error: SecurityException) {
            scanCallback = null
            scanButton.isEnabled = true
            status.text = "失败：系统拒绝 BLE 扫描权限。"
        } catch (error: RuntimeException) {
            scanCallback = null
            scanButton.isEnabled = true
            status.text = "失败：BLE 扫描调用异常 ${error.javaClass.simpleName}。"
        }
    }

    private fun recordScan(result: ScanResult) {
        val payload = try {
            result.scanRecord?.getManufacturerSpecificData(APPLE_COMPANY_ID)
        } catch (_: RuntimeException) {
            null
        } ?: return
        appleCount += 1
        scanSequence += 1
        val alias = aliases.getOrPut(result.device) { "A${aliases.size + 1}" }
        val parsed = AppleAdvertisementParser.parse(payload)
        val header = StringBuilder().apply {
            append("#").append(scanSequence)
            append("  ").append(alias)
            append("  ").append(result.rssi).append(" dBm")
            append("  ").append(Instant.now())
            append("  type=").append(result.device.addressType)
            append("\n").append(parsed.classification)
            append("\npayload: ").append(parsed.payloadHex)
        }
        parsed.fields.forEach { header.append("\n").append(it) }
        addLine(bleLines, header.toString())
        bleOutput.text = bleLines.joinToString("\n\n")
        status.text = "BLE 扫描中：已见 $appleCount 条 Apple payload，保留最近 ${bleLines.size} 条。"
    }

    private fun stopBleScan(reason: String) {
        val callback = scanCallback ?: return
        scanCallback = null
        scanButton.isEnabled = true
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
            try {
                getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner?.stopScan(callback)
            } catch (_: RuntimeException) {
                // The UI state is already stopped; no device data is involved.
            }
        }
        status.text = "BLE 已停止（$reason）：共见 $appleCount 条 Apple payload。"
    }

    private fun refreshCandidates() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            candidates = emptyList()
            candidateStatus.text = "尚无连接权限。"
            return
        }
        candidates = try {
            getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices
                ?.filter { it.type != BluetoothDevice.DEVICE_TYPE_LE }
                ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
        if (candidateIndex >= candidates.size) candidateIndex = 0
        candidateStatus.text = if (candidates.isEmpty()) "没有已绑定的经典设备；先在系统设置配对 AirPods。" else {
            "已选候选 ${candidateIndex + 1}/${candidates.size}（仅内部保存对象，不显示名称或地址）。"
        }
    }

    private fun nextCandidate() {
        if (candidates.isNotEmpty()) {
            candidateIndex = (candidateIndex + 1) % candidates.size
            candidateStatus.text = "已选候选 ${candidateIndex + 1}/${candidates.size}。"
        }
    }

    private fun runPublicApiCapabilityProbe() {
        val report = PublicApiProbeRenderer.render(PublicL2capApiProbe.run())
        addLine(aacpLines, report)
        aacpOutput.text = aacpLines.joinToString("\n")
        status.text = "公开 API 能力探测完成；只构造 settings，没有设备对象、权限请求或 socket connect。"
    }

    @SuppressLint("Range") // Lazily reproduce the invalid public settings call for a staged diagnostic.
    private fun startAacp() {
        if (aacpSocket != null || !connectButton.isEnabled) return
        if (missingPermissions().isNotEmpty()) {
            status.text = "失败：缺少 BLUETOOTH_CONNECT；未打开 AACP。"
            return
        }
        refreshCandidates()
        val device = candidates.getOrNull(candidateIndex)
        if (device == null) {
            status.text = "失败：没有可选的已绑定经典设备。"
            return
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null || !adapter.isEnabled) {
            status.text = "失败：蓝牙未开启。"
            return
        }
        val generation = ++aacpGeneration
        val aapObservation = AapReadOnlyObservation()
        val candidateNumber = candidateIndex + 1
        val candidateCount = candidates.size
        observation = aapObservation
        connectButton.isEnabled = false
        initExtButton.apply {
            isEnabled = false
            text = "可选 InitExt（默认不发）"
        }
        addLine(aacpLines, "[候选 $candidateNumber/$candidateCount · 公开 API 三阶段诊断开始]")
        aacpOutput.text = aacpLines.joinToString("\n")
        status.text = "候选 $candidateNumber/$candidateCount：开始 settings-build → create → connect 分阶段诊断…"
        executor.execute {
            var socket: BluetoothSocket? = null
            var terminalMessage: String? = null
            var stage = PublicApiStage.SETTINGS_BUILD
            var operation = "new BluetoothSocketSettings.Builder()"
            try {
                val builder = BluetoothSocketSettings.Builder()
                operation = "setSocketType(TYPE_L2CAP=3)"
                builder.setSocketType(BluetoothSocket.TYPE_L2CAP)
                operation = "setL2capPsm(0x1001)"
                builder.setL2capPsm(0x1001)
                operation = "setAuthenticationRequired(false)"
                builder.setAuthenticationRequired(false)
                operation = "setEncryptionRequired(false)"
                builder.setEncryptionRequired(false)
                operation = "build()"
                val settings = builder.build()

                stage = PublicApiStage.CREATE_SOCKET
                operation = "device.createUsingSocketSettings(settings)"
                socket = device.createUsingSocketSettings(settings)
                aacpSocket = socket

                stage = PublicApiStage.CONNECT
                operation = "BluetoothSocket.connect()"
                socket.connect()

                stage = PublicApiStage.READ_ONLY_EXCHANGE
                operation = "write(handshake, notification subscriptions)"
                uiStatus(generation, "PSM 0x1001 已连通；只发默认握手与通知订阅，InitExt 保持未发。")
                socket.outputStream.apply {
                    AapReadOnlyPackets.defaultOutbound().forEach(::write)
                    flush()
                }
                aapObservation.markBaselineSent()
                runOnUiThread {
                    if (generation == aacpGeneration) {
                        initExtButton.isEnabled = true
                        status.text = outcomeMessage(aapObservation.outcome())
                    }
                }
                val buffer = ByteArray(2048)
                while (generation == aacpGeneration && socket.isConnected) {
                    val count = socket.inputStream.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    val frame = AapReadOnlyParser.parse(buffer.copyOf(count))
                    val event = aapObservation.observe(frame)
                    addLine(aacpLines, eventPrefix(event.phase) + frame.toDisplay())
                    runOnUiThread {
                        if (generation == aacpGeneration) {
                            aacpOutput.text = aacpLines.joinToString("\n")
                            status.text = outcomeMessage(aapObservation.outcome())
                            if (event.phase == AapObservationPhase.DEFAULT_BASELINE && event.targetState) {
                                initExtButton.apply {
                                    isEnabled = false
                                    text = "基线已回读，无需 InitExt"
                                }
                            }
                        }
                    }
                }
            } catch (error: Exception) {
                val failure = SafePublicApiDiagnostics.capture(stage, operation, error)
                terminalMessage = "失败：${failure.stage.label} / ${failure.operation}，" +
                    "${failure.exceptionType}（${failure.classificationCode}）。"
                addLine(aacpLines, failure.display(candidateNumber, candidateCount))
                runOnUiThread {
                    if (generation == aacpGeneration) aacpOutput.text = aacpLines.joinToString("\n")
                }
                uiStatus(generation, terminalMessage)
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {
                    // Closing is best effort.
                }
                if (aacpSocket === socket) aacpSocket = null
                runOnUiThread {
                    if (generation == aacpGeneration) {
                        connectButton.isEnabled = true
                        initExtButton.isEnabled = false
                        status.text = terminalMessage ?: outcomeMessage(aapObservation.outcome())
                    }
                }
            }
        }
    }

    private fun confirmOptionalInitExt() {
        val socket = aacpSocket ?: return
        if (!socket.isConnected || !initExtButton.isEnabled) return
        AlertDialog.Builder(this)
            .setTitle("可选：当前会话补发一次 InitExt（0x4D）")
            .setMessage(
                "默认基线已经开启并单独保留。此步骤只在当前已打开的 AACP socket 追加一次 CAPod 的 H2+ InitExt，" +
                    "预期用于初始化本次协议会话的高级功能，不是听音模式写入，也不是持久的 0x09/0x0D 设置；" +
                    "它不会请求密钥。只有在默认基线没有目标回读、需要区分初始化不足与通道/订阅问题时才选择。"
            )
            .setNegativeButton("取消", null)
            .setPositiveButton("发送一次") { _, _ -> sendOptionalInitExt(socket) }
            .show()
    }

    private fun sendOptionalInitExt(socket: BluetoothSocket) {
        if (!observation.tryMarkOptionalInitExtSent()) return
        val generation = aacpGeneration
        initExtButton.apply {
            isEnabled = false
            text = "InitExt 已发送一次"
        }
        optionalSendExecutor.execute {
            try {
                socket.outputStream.apply {
                    write(AapReadOnlyPackets.optionalInitExt)
                    flush()
                }
                addLine(aacpLines, "[默认基线结束] 手动追加一次可选 InitExt 0x4D（当前会话；不是听音模式写入）")
                runOnUiThread {
                    if (generation == aacpGeneration) {
                        aacpOutput.text = aacpLines.joinToString("\n")
                        status.text = outcomeMessage(observation.outcome())
                    }
                }
            } catch (error: java.io.IOException) {
                try {
                    socket.close()
                } catch (_: Exception) {
                    // Closing is best effort; the optional write itself did not succeed.
                }
                uiStatus(generation, "可选 InitExt 写入失败 ${error.javaClass.simpleName}；当前会话将结束，未发送任何控制命令。")
            }
        }
    }

    private fun stopAacp(reason: String) {
        aacpGeneration += 1
        try {
            aacpSocket?.close()
        } catch (_: Exception) {
            // Closing is best effort and does not send an AACP command.
        }
        aacpSocket = null
        connectButton.isEnabled = true
        initExtButton.isEnabled = false
        status.text = "AACP 实验已断开（$reason）。"
    }

    private fun uiStatus(generation: Int, value: String) {
        runOnUiThread {
            if (generation == aacpGeneration) status.text = value
        }
    }

    private fun eventPrefix(phase: AapObservationPhase): String = when (phase) {
        AapObservationPhase.DEFAULT_BASELINE -> "[默认基线 · 未发 InitExt] "
        AapObservationPhase.AFTER_OPTIONAL_INIT_EXT -> "[可选 InitExt 后] "
    }

    private fun outcomeMessage(outcome: AapObservationOutcome): String = when (outcome) {
        AapObservationOutcome.SOCKET_NOT_CONNECTED ->
            "失败：公开 L2CAP socket 未进入可发送基线包的状态。"
        AapObservationOutcome.NO_AACP_REPLY_BASELINE ->
            "socket 已连接，但默认基线没有任何 AACP 回应；InitExt 未发。先归为握手／通道无回应，不能归为缺初始化。"
        AapObservationOutcome.NO_AACP_REPLY_AFTER_OPTIONAL_INIT_EXT ->
            "socket 已连接，补发一次 InitExt 后仍无任何 AACP 回应；仍是握手／通道无回应，不能证明问题只是缺初始化。"
        AapObservationOutcome.AACP_REPLIED_NO_TARGET_BASELINE ->
            "AACP 已有协议回应，但默认基线尚无目标状态；InitExt 仍未发。可手动补发一次，以区分初始化、订阅或固件行为。"
        AapObservationOutcome.AACP_REPLIED_NO_TARGET_AFTER_OPTIONAL_INIT_EXT ->
            "AACP 有协议回应，补发 InitExt 后仍无电量／入耳／当前模式；不是无通道，但 InitExt 未解决该回读。"
        AapObservationOutcome.TARGET_IN_DEFAULT_BASELINE ->
            "默认基线已收到目标状态回读：本次会话未发 InitExt 即成功；继续观察变化以累计后续读数证据。"
        AapObservationOutcome.TARGET_AFTER_OPTIONAL_INIT_EXT ->
            "默认基线没有目标状态；补发 InitExt 后收到回读，这是时间关联，尚不能单凭此证明因果。"
        AapObservationOutcome.TARGET_BOTH_AND_AFTER_OPTIONAL_INIT_EXT ->
            "默认基线已成功回读，补发后仍收到变化；本次会话基础读数不依赖 InitExt，后段仍单独记录。"
    }

    private fun AapReadOnlyFrame.toDisplay(): String = when (this) {
        is AapReadOnlyFrame.ConnectResponse -> "握手回应：status=$status，协议 $major.$minor\nraw: $rawHex"
        is AapReadOnlyFrame.Battery -> buildString {
            append("电量通知：")
            append(components.entries.joinToString { "${it.key} ${it.value.levelPercent}% ${it.value.statusLabel}" })
            append("\nraw: ").append(rawHex)
        }
        is AapReadOnlyFrame.EarDetection -> "入耳通知：主耳=${primary}，副耳=${secondary}\nraw: $rawHex"
        is AapReadOnlyFrame.ListeningMode -> "当前听音模式：$label（$value）\nraw: $rawHex"
        is AapReadOnlyFrame.Other -> "收到非目标${opcode ?: packetType}，长 $length B：$reason"
    }

    private fun addLine(target: ArrayDeque<String>, line: String) {
        target.addFirst(line)
        while (target.size > 24) target.removeLast()
    }

    override fun onDestroy() {
        stopBleScan("Activity 销毁")
        stopAacp("Activity 销毁")
        executor.shutdownNow()
        optionalSendExecutor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val APPLE_COMPANY_ID = 0x004C
    }
}
