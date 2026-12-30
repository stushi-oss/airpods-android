package app.airpodsandroid.probe

import android.app.Activity
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.airpodsandroid.probe.core.InsetValues
import app.airpodsandroid.probe.core.ProbeEvent
import app.airpodsandroid.probe.core.WindowInsetPolicy
import app.airpodsandroid.probe.system.ProbeSession
import java.io.File

@SuppressLint("SetTextI18n")
class MainActivity : Activity(), ProbeSession.Listener {
    private lateinit var session: ProbeSession

    private lateinit var environmentText: TextView
    private lateinit var permissionText: TextView
    private lateinit var permissionButton: Button
    private lateinit var bluetoothSettingsButton: Button
    private lateinit var locationSettingsButton: Button
    private lateinit var deviceText: TextView
    private lateinit var routeText: TextView
    private lateinit var scanStatusText: TextView
    private lateinit var scanCountsText: TextView
    private lateinit var scanButton: Button
    private lateinit var recentAppleText: TextView
    private lateinit var mediaStatusText: TextView
    private lateinit var mediaLatestText: TextView
    private lateinit var captureButton: Button
    private lateinit var toneButton: Button
    private lateinit var exportText: TextView
    private lateinit var exportButton: Button
    private lateinit var shareButton: Button
    private lateinit var saveButton: Button
    private lateinit var eventLogText: TextView

    private var renderPending = false
    private var saveCopySource: File? = null

    private val uiColors by lazy {
        UiColors(
            paper = getColor(R.color.probe_paper),
            card = getColor(R.color.probe_card),
            ink = getColor(R.color.probe_ink),
            muted = getColor(R.color.probe_muted),
            accent = getColor(R.color.probe_terracotta),
            accentDark = getColor(R.color.probe_terracotta_dark),
            cream = getColor(R.color.probe_cream),
            line = getColor(R.color.probe_line),
            warning = getColor(R.color.probe_warning),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureEdgeToEdge()
        session = (application as ProbeApplication).probeSession
        val edgeRoot = buildUi()
        setContentView(edgeRoot)
        WindowCompat.getInsetsController(window, edgeRoot).run {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        ViewCompat.requestApplyInsets(edgeRoot)
        render()
    }

    @Suppress("DEPRECATION")
    private fun configureEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // The probe paper color already sits behind both system bars. Avoid an
        // extra contrast scrim on the navigation area.
        window.isNavigationBarContrastEnforced = false
    }

    override fun onStart() {
        super.onStart()
        session.addListener(this)
        session.onForegroundStart()
    }

    override fun onResume() {
        super.onResume()
        session.onActivityResumed(this)
        scheduleRender()
    }

    override fun onStop() {
        session.removeListener(this)
        session.onForegroundStop()
        super.onStop()
    }

    override fun onProbeChanged() {
        scheduleRender()
    }

    private fun scheduleRender() {
        if (renderPending) return
        renderPending = true
        window.decorView.postDelayed({
            renderPending = false
            if (!isFinishing && !isDestroyed) render()
        }, 120)
    }

    private fun buildUi(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(uiColors.paper)
            isFillViewport = true
            clipToPadding = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(36))
        }
        scroll.addView(root)

        root.addView(text("LILT PROBE 0.1", 13f, uiColors.accentDark, bold = true))
        root.addView(text("只读诊断 · 不写入耳机", 27f, uiColors.ink, bold = true).apply {
            setPadding(0, dp(2), 0, dp(4))
        })
        root.addView(text("仅调用 Android 公开 API · 无网络权限 · 不连接 GATT · 不读取位置", 14f, uiColors.muted).apply {
            setPadding(0, 0, 0, dp(16))
        })

        val envCard = card(root, "环境与实际权限")
        environmentText = bodyText(envCard)
        permissionText = bodyText(envCard)
        val permissionRow = row().also { envCard.addView(it) }
        permissionButton = button("申请权限", permissionRow, weight = true)
        permissionButton.setOnClickListener { handlePermissionAction() }
        val settingsRow = row().also { envCard.addView(it) }
        bluetoothSettingsButton = button("蓝牙设置", settingsRow, secondary = true, weight = true).apply {
            setOnClickListener { launchSettings(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        }
        locationSettingsButton = button("系统位置开关", settingsRow, secondary = true, weight = true).apply {
            setOnClickListener { launchSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
        }

        val btCard = card(root, "绑定、Profile 与音频路由")
        deviceText = bodyText(btCard)
        routeText = bodyText(btCard)
        button("刷新系统快照", btCard, secondary = true).apply {
            setOnClickListener { session.refreshAllFromUser() }
        }
        bodyText(btCard).apply {
            text = "A2DP/HFP 数字和候选设备来自系统状态，不等于耳机实际出声。路由是否可闻由下一轮真机听感确认。"
            textSize = 12.5f
        }

        val scanCard = card(root, "BLE 原始观察（只扫描）")
        scanStatusText = bodyText(scanCard, ink = uiColors.ink, bold = true)
        scanCountsText = bodyText(scanCard)
        scanButton = button("开始无过滤扫描", scanCard).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46))
            setOnClickListener {
                if (session.scanUi().active) session.stopBleScan("user_requested") else session.startBleScan()
            }
        }
        bodyText(scanCard).apply {
            text = "请保持本应用在前台并让屏幕点亮。扫描不使用过滤器；地址只显示为本次运行稳定的 A1、A2… 别名。达到 ${ProbeSession.MAX_SCAN_RESULTS} 条结果会自动停止。每个样本最多保留 255 字节广播，界面只刷新最近 Apple 样本。"
            textSize = 12.5f
        }
        scanCard.addView(text("最近 Apple 厂商广播（公司 ID 0x004C）", 13f, uiColors.muted, bold = true))
        recentAppleText = monoText(scanCard, maxLines = 100)

        val mediaCard = card(root, "媒体键：真实调用与真实回调")
        mediaStatusText = bodyText(mediaCard, ink = uiColors.ink, bold = true)
        captureButton = button("开始 MediaSession 捕获", mediaCard).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46))
            setOnClickListener {
                if (session.mediaUi().captureActive) session.stopMediaCapture("user_requested") else session.startMediaCapture()
            }
        }
        mediaCard.addView(text("通过 AudioManager.dispatchMediaKeyEvent 成对请求", 13f, uiColors.muted, bold = true))
        val playRow = row().also { mediaCard.addView(it) }
        button("播放", playRow, weight = true).setOnClickListener { session.dispatchPlay() }
        button("暂停", playRow, weight = true).setOnClickListener { session.dispatchPause() }
        button("播放/暂停", playRow, weight = true).setOnClickListener { session.dispatchPlayPause() }
        val trackRow = row().also { mediaCard.addView(it) }
        button("上一首", trackRow, weight = true).setOnClickListener { session.dispatchPrevious() }
        button("下一首", trackRow, weight = true).setOnClickListener { session.dispatchNext() }
        toneButton = button("440Hz 低音量试音（可选）", mediaCard, secondary = true).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
            setOnClickListener { session.playOptionalTone() }
        }
        bodyText(mediaCard).apply {
            text = "发送按钮请求系统把按键交给当前媒体会话，返回值不证明已送达或已执行。只有测试会话的 onMediaButtonEvent 真实收到时才记录回调。耳机是否把物理按键交给本应用取决于系统会话选择；试音是否可闻也需人工确认。"
            textSize = 12.5f
        }
        mediaCard.addView(text("最近一次真实回调", 13f, uiColors.muted, bold = true))
        mediaLatestText = monoText(mediaCard, maxLines = 4)

        val sceneCard = card(root, "场景打点（写入同一事件流）")
        for (labels in ProbeSession.BUILT_IN_SCENES.chunked(3)) {
            val sceneRow = row().also { sceneCard.addView(it) }
            labels.forEach { label ->
                button(label, sceneRow, secondary = true, weight = true).setOnClickListener { session.markScene(label) }
            }
            repeat(3 - labels.size) { sceneRow.addView(View(this), LinearLayout.LayoutParams(0, dp(40), 1f)) }
        }
        sceneCard.addView(text("自定义短备注（最多 80 字符，请勿填写个人信息）", 12.5f, uiColors.muted))
        val noteRow = row().also { sceneCard.addView(it) }
        val noteInput = EditText(this).apply {
            hint = "例如：开盖后 3 秒"
            filters = arrayOf(InputFilter.LengthFilter(80))
            setSingleLine(true)
            setTextColor(uiColors.ink)
            setHintTextColor(uiColors.muted)
        }
        noteRow.addView(noteInput, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        button("记一笔", noteRow, weight = true).setOnClickListener {
            val note = noteInput.text?.toString().orEmpty().trim()
            if (note.isNotEmpty()) {
                session.markScene(note)
                noteInput.setText("")
            }
        }

        val exportCard = card(root, "脱敏导出")
        exportText = bodyText(exportCard)
        val exportRow = row().also { exportCard.addView(it) }
        exportButton = button("生成 JSON", exportRow, weight = true).apply {
            setOnClickListener { session.exportNow() }
        }
        shareButton = button("系统分享", exportRow, secondary = true, weight = true).apply {
            setOnClickListener { shareLatestExport() }
        }
        saveButton = button("另存到系统文件", exportRow, secondary = true, weight = true).apply {
            setOnClickListener { chooseSaveDestination() }
        }
        bodyText(exportCard).apply {
            text = "导出只含环境、实际权限、实际事件和场景标记。完整 MAC、自定义设备名、序列号、IRK/ENC_KEY、音频、联系人和通知内容不会被写出；BLE 广播中的本地名称字段在记录前清零。"
            textSize = 12.5f
        }

        val eventCard = card(root, "本次运行事件流")
        eventLogText = monoText(eventCard, maxLines = 400)
        eventLogText.text = "等待事件…"

        val edgeRoot = FrameLayout(this).apply {
            setBackgroundColor(uiColors.paper)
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

    private fun render() {
        val env = session.environmentUi()
        environmentText.text = buildString {
            append(env.manufacturer).append(" / ").append(env.model).append('\n')
            append("Android ").append(env.release).append(" · SDK ").append(env.sdk).append('\n')
            append("Lilt Probe ").append(env.versionName).append(" · versionCode ").append(env.versionCode).append('\n')
            append("蓝牙：").append(env.adapterStateLabel)
            append(" · enabled=").append(env.bluetoothEnabled).append('\n')
            append("系统位置开关：").append(if (env.systemLocationSwitchEnabled) "开" else "关")
            append("（只检查开关，不读取位置）\n")
            append("BLE 模式：未声明 neverForLocation，保留未过滤厂商广播")
        }
        permissionText.text = env.permissions.joinToString("\n") { permission ->
            val state = when {
                permission.granted -> "已授予"
                permission.permanentlyDenied -> "未授予 · 本次运行不再询问"
                else -> "未授予"
            }
            "${permission.label}：$state"
        }
        val missing = env.permissions.filter { !it.granted }
        permissionButton.text = when {
            missing.isEmpty() -> "刷新权限状态"
            missing.any { it.permanentlyDenied } -> "打开应用设置"
            else -> "申请所需权限"
        }
        permissionButton.alpha = 1f
        bluetoothSettingsButton.alpha = 1f
        locationSettingsButton.alpha = if (env.systemLocationSwitchEnabled) 0.55f else 1f

        val devices = session.bondedDevicesUi()
        deviceText.text = buildString {
            append("已绑定设备（名称只保留 AirPods 提示）\n")
            if (devices.isEmpty()) append("未读到绑定设备：可能未授权、蓝牙栈尚未返回或没有绑定。\n")
            devices.forEach { device ->
                append(device.alias).append(" · ").append(device.nameHint ?: "名称不可用")
                append(" · 绑定：").append(device.bondLabel).append('\n')
                append("  A2DP：").append(device.a2dpLabel)
                append(" · HFP：").append(device.hfpLabel)
                append(" · ").append(device.hfpAudioLabel).append('\n')
            }
        }
        val route = session.audioRouteUi()
        routeText.text = buildString {
            append("媒体属性当前路由：").append(route.mediaCandidates.joinToString().ifEmpty { "无" }).append('\n')
            append("通话属性当前路由：").append(route.voiceCandidates.joinToString().ifEmpty { "无" }).append('\n')
            append("当前通信设备：").append(route.communicationDevice)
        }

        val scan = session.scanUi()
        scanStatusText.text = "扫描状态：${scan.status}"
        scanStatusText.setTextColor(uiColors.ink)
        scanCountsText.text = buildString {
            append("结果 ").append(scan.resultCount).append(" / ").append(scan.resultCap)
            append(" · Apple ").append(scan.appleCount)
            append(" · 本次别名 ").append(scan.aliasCount)
            if (!scan.active && scan.resultCount == 0) append("\n尚无结果：可能是未开始、授权/蓝牙问题，或附近没有广播。")
            if (scan.locationSwitchWarning) append("\n提示：系统位置开关关闭时，未过滤 BLE 扫描可能返回空结果；探针不读取位置。")
        }
        scanButton.text = when {
            scan.active -> "停止扫描"
            scan.capReached -> "本次运行已达结果上限"
            else -> "开始无过滤扫描"
        }
        scanButton.isEnabled = scan.active || !scan.capReached
        scanButton.alpha = if (scanButton.isEnabled) 1f else 0.5f
        recentAppleText.text = if (scan.recentApple.isEmpty()) {
            "尚未收到带 0x004C 厂商数据的扫描结果。"
        } else {
            scan.recentApple.take(12).joinToString("\n\n") { apple ->
                "${apple.alias} · ${apple.observedUtc.substringAfter('T').take(12)} UTC · ${apple.rssiDbm} dBm\n" +
                    "厂商数据 ${apple.rawLength} B（payload ${apple.payloadLength} B）\n${apple.manufacturerDataHex}"
            }
        }

        val media = session.mediaUi()
        mediaStatusText.text = buildString {
            append("测试会话：").append(if (media.captureActive) "active · 正在等待系统派发" else "inactive · 已释放")
            append("\n已返回的 DOWN/UP 对：").append(media.dispatchPairCount)
            append(" · 真实回调事件：").append(media.callbackEventCount)
            append(" · 试音：").append(if (media.tonePlaying) "播放中" else "未播放")
        }
        captureButton.text = if (media.captureActive) "停止捕获并释放 MediaSession" else "开始 MediaSession 捕获"
        captureButton.alpha = 1f
        toneButton.isEnabled = !media.tonePlaying
        toneButton.alpha = if (toneButton.isEnabled) 1f else 0.5f
        mediaLatestText.text = media.latestCallback ?: "尚未收到回调（没有自动生成的成功结果）"

        val export = session.exportUi()
        exportButton.isEnabled = !export.running
        exportButton.alpha = if (exportButton.isEnabled) 1f else 0.5f
        shareButton.isEnabled = export.lastFilePath != null && !export.running
        saveButton.isEnabled = shareButton.isEnabled
        shareButton.alpha = if (shareButton.isEnabled) 1f else 0.5f
        saveButton.alpha = if (saveButton.isEnabled) 1f else 0.5f
        exportText.text = when {
            export.running -> "正在生成并写入应用私有目录…"
            export.lastError != null -> export.lastError
            export.lastFilePath != null -> "最近导出（应用私有目录）\n${export.lastFilePath}\n请使用“系统分享”或“另存到系统文件”取出。"
            else -> "尚未导出。文件将保存到应用自有目录 ${File(filesDir, "exports").absolutePath}/。"
        }

        val events = session.events()
        eventLogText.text = if (events.isEmpty()) {
            "暂无事件"
        } else {
            events.takeLast(80).asReversed().joinToString("\n") { summarize(it) }
        }
    }

    private fun summarize(event: ProbeEvent): String {
        val time = event.utcTime.substringAfter('T').take(12)
        val detail = when (event.type) {
            "scan_result" -> buildString {
                append(event.data["addressAlias"]).append(" rssi=").append(event.data["rssiDbm"])
                event.data["appleManufacturerDataHex"]?.let { hex ->
                    val text = hex.toString()
                    append(" Apple(").append(event.data["appleManufacturerRawLength"]).append("B)=")
                    append(if (text.length > 46) text.take(46) + "…" else text)
                }
            }
            "scene_marker" -> "${event.data["label"]}"
            "media_button_callback" -> "${event.data["keyName"]} ${event.data["action"]}"
            "media_key_dispatch_call_returned" -> "${event.data["keyName"]} ${event.data["action"]} request returned"
            "adapter_state_changed" -> "${event.data["previousState"]} → ${event.data["state"]}"
            "a2dp_connection_state_changed", "hfp_connection_state_changed" ->
                "${event.data["deviceAlias"]} ${event.data["broadcastState"]}"
            "audio_route_snapshot" -> "media=${event.data["mediaAttributeRoutedDeviceTypes"]} comm=${event.data["selectedCommunicationDeviceType"]}"
            "scan_started", "scan_stopped", "scan_failed", "scan_unavailable", "export_created", "export_failed" ->
                event.data.entries.take(3).joinToString(" ") { "${it.key}=${it.value}" }
            else -> ""
        }
        return "$time  #${event.sequence.toString().padStart(4, '0')}  ${event.type}  $detail".trimEnd()
    }

    private fun handlePermissionAction() {
        session.syncPermissionUi(this)
        val env = session.environmentUi()
        val missing = env.permissions.filter { !it.granted }
        if (missing.isEmpty()) {
            session.refreshAllFromUser()
            return
        }
        if (missing.any { it.permanentlyDenied }) {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
            return
        }
        session.markPermissionRequestStarted()
        requestPermissions(missing.map { it.name }.toTypedArray(), REQUEST_PROBE_PERMISSIONS)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_PROBE_PERMISSIONS) return
        val result = permissions.indices.associate { index ->
            permissions[index] to (grantResults.getOrNull(index) == android.content.pm.PackageManager.PERMISSION_GRANTED)
        }
        session.syncPermissionUi(this)
        session.onPermissionResult(result)
    }

    private fun shareLatestExport() {
        val file = session.latestExportFile() ?: return
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Lilt Probe 脱敏导出")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "分享脱敏 JSON"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "没有可接收 JSON 的系统分享入口", Toast.LENGTH_LONG).show()
        } catch (_: IllegalArgumentException) {
            Toast.makeText(this, "导出文件已不可用，请重新生成", Toast.LENGTH_LONG).show()
        }
    }

    private fun chooseSaveDestination() {
        val file = session.latestExportFile() ?: return
        saveCopySource = file
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, file.name)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_SAVE_EXPORT_COPY)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "系统文件选择器不可用", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Activity; retained for the public ACTION_CREATE_DOCUMENT contract")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_SAVE_EXPORT_COPY) return
        val source = saveCopySource
        saveCopySource = null
        if (resultCode != RESULT_OK || data?.data == null || source == null) return
        try {
            contentResolver.openOutputStream(data.data!!, "w")?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: error("null output stream")
            Toast.makeText(this, "已另存脱敏 JSON 副本", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "另存失败，请重新导出或使用系统分享", Toast.LENGTH_LONG).show()
        }
    }

    private fun launchSettings(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "系统没有对应的设置页面", Toast.LENGTH_SHORT).show()
        }
    }

    private fun card(parent: LinearLayout, title: String): LinearLayout {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(uiColors.card)
                setStroke(dp(1), uiColors.line)
            }
        }
        content.addView(text(title, 18f, uiColors.ink, bold = true).apply {
            setPadding(0, 0, 0, dp(9))
        })
        parent.addView(content, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(13)
        })
        return content
    }

    private fun row(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun bodyText(parent: LinearLayout, ink: Int = uiColors.ink, bold: Boolean = false): TextView =
        text("", 15f, ink, bold).also { view ->
            view.setLineSpacing(0f, 1.15f)
            view.setPadding(0, 0, 0, dp(9))
            view.setTextIsSelectable(true)
            parent.addView(view)
        }

    private fun monoText(parent: LinearLayout, maxLines: Int): TextView = TextView(this).apply {
        typeface = Typeface.MONOSPACE
        textSize = 11.5f
        setTextColor(uiColors.ink)
        setLineSpacing(0f, 1.08f)
        setTextIsSelectable(true)
        setPadding(dp(9), dp(8), dp(9), dp(8))
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(uiColors.cream)
        }
        this.maxLines = maxLines
        parent.addView(this, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(3)
            bottomMargin = dp(10)
        })
    }

    private fun button(
        label: String,
        parent: LinearLayout,
        secondary: Boolean = false,
        weight: Boolean = false,
    ): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13.5f
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(8), 0, dp(8), 0)
        setTextColor(if (secondary) uiColors.ink else Color.WHITE)
        backgroundTintList = ColorStateList.valueOf(if (secondary) uiColors.cream else uiColors.accent)
        stateListAnimator = null
        val params = if (weight) {
            LinearLayout.LayoutParams(0, dp(42), 1f)
        } else {
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
        }
        params.setMargins(dp(2), dp(3), dp(2), dp(3))
        layoutParams = params
        parent.addView(this)
    }

    private fun text(value: String, sizeSp: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = value
        textSize = sizeSp
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private data class UiColors(
        val paper: Int,
        val card: Int,
        val ink: Int,
        val muted: Int,
        val accent: Int,
        val accentDark: Int,
        val cream: Int,
        val line: Int,
        val warning: Int,
    )

    companion object {
        private const val REQUEST_PROBE_PERMISSIONS = 3701
        private const val REQUEST_SAVE_EXPORT_COPY = 3702
    }
}
