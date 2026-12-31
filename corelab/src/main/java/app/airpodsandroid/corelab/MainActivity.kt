package app.airpodsandroid.corelab

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.bluetooth.BluetoothSocketSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.airpodsandroid.corelab.core.AapReadOnlyFrame
import app.airpodsandroid.corelab.core.AapReadOnlyPackets
import app.airpodsandroid.corelab.core.AapReadOnlyParser
import app.airpodsandroid.corelab.core.AppleAdvertisementParser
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

    private val executor = Executors.newSingleThreadExecutor()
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        status.text = "等待权限。此实验只观察 BLE，或订阅 AACP 电量/入耳/当前模式；不会写模式。"
        refreshCandidates()
    }

    private fun buildUi(): View {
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
        root.addView(buttonRow(
            Button(this).also { it.text = "下一个已绑定经典设备"; it.setOnClickListener { nextCandidate() } },
            Button(this).also { it.text = "断开实验"; it.setOnClickListener { stopAacp("用户停止") } },
        ))
        root.addView(buttonRow(connectButton, Button(this).also { it.visibility = View.INVISIBLE }))
        aacpOutput = body(12f).also { root.addView(it) }
        root.addView(body(13f).also {
            it.text = "安全边界：不显示本地名称、MAC、序列号、密钥或其他包体；不请求 IRK/ENC_KEY；不发送 0x09 控制写入。仅保存在本次内存。"
        })
        return ScrollView(this).apply { addView(root) }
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

    @SuppressLint("Range") // Android lint models this as 0..255; a BR/EDR PSM is a 16-bit value.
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
        connectButton.isEnabled = false
        status.text = "正在用公开 createUsingSocketSettings 连接 PSM 0x1001…"
        executor.execute {
            var socket: BluetoothSocket? = null
            var readBack = false
            try {
                val settings = BluetoothSocketSettings.Builder()
                    .setSocketType(BluetoothSocket.TYPE_L2CAP)
                    .setL2capPsm(0x1001)
                    .setAuthenticationRequired(false)
                    .setEncryptionRequired(false)
                    .build()
                socket = device.createUsingSocketSettings(settings)
                aacpSocket = socket
                socket.connect()
                uiStatus(generation, "PSM 0x1001 已连通；发送握手与通知订阅，未请求密钥。")
                socket.outputStream.apply {
                    write(AapReadOnlyPackets.handshake)
                    AapReadOnlyPackets.notifications.forEach(::write)
                    flush()
                }
                uiStatus(generation, "握手/通知订阅已发送；等待安全白名单内的回读…")
                val buffer = ByteArray(2048)
                while (generation == aacpGeneration && socket.isConnected) {
                    val count = socket.inputStream.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    val frame = AapReadOnlyParser.parse(buffer.copyOf(count))
                    if (frame is AapReadOnlyFrame.Battery || frame is AapReadOnlyFrame.EarDetection ||
                        frame is AapReadOnlyFrame.ListeningMode
                    ) {
                        readBack = true
                    }
                    addLine(aacpLines, frame.toDisplay())
                    runOnUiThread {
                        if (generation == aacpGeneration) {
                            aacpOutput.text = aacpLines.joinToString("\n")
                            status.text = if (readBack) "只读回读成功：已收到并校验安全白名单内的 AACP 状态包。"
                            else "已连通并收到包，但尚未收到可判定的电量/入耳/当前模式。"
                        }
                    }
                }
            } catch (error: SecurityException) {
                uiStatus(generation, "失败：系统拒绝公开 L2CAP socket 权限。")
            } catch (error: IllegalArgumentException) {
                uiStatus(generation, "失败：公开 L2CAP 参数被拒绝。")
            } catch (error: java.io.IOException) {
                uiStatus(generation, "失败：L2CAP I/O ${error.javaClass.simpleName}（未显示可能含标识的异常文本）。")
            } catch (error: RuntimeException) {
                uiStatus(generation, "失败：运行时异常 ${error.javaClass.simpleName}。")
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
                        if (readBack) status.text = "只读实验结束：${aacpLines.count { !it.startsWith("收到非目标") }} 条状态回读已保留在屏幕。"
                    }
                }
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
        status.text = "AACP 实验已断开（$reason）。"
    }

    private fun uiStatus(generation: Int, value: String) {
        runOnUiThread {
            if (generation == aacpGeneration) status.text = value
        }
    }

    private fun AapReadOnlyFrame.toDisplay(): String = when (this) {
        is AapReadOnlyFrame.ConnectResponse -> "握手回应：status=$status，协议 $major.$minor"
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
        super.onDestroy()
    }

    companion object {
        private const val APPLE_COMPANY_ID = 0x004C
    }
}
