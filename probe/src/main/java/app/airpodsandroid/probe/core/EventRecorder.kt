package app.airpodsandroid.probe.core

data class ProbeEvent(
    val sequence: Long,
    val elapsedRealtimeNanos: Long,
    val utcTime: String,
    val type: String,
    val data: Map<String, Any?>,
)

class EventRecorder(
    private val maxEvents: Int = 12_000,
    private val monotonicClock: () -> Long,
    private val utcClock: () -> String,
) {
    private val events = ArrayList<ProbeEvent>()
    private var sequence = 0L
    private var dropped = 0L

    @Synchronized
    fun record(type: String, data: Map<String, Any?> = emptyMap()): Boolean {
        require(type.isNotBlank()) { "Event type must not be blank" }
        if (events.size >= maxEvents) {
            dropped += 1
            return false
        }
        sequence += 1
        events += ProbeEvent(
            sequence = sequence,
            elapsedRealtimeNanos = monotonicClock(),
            utcTime = utcClock(),
            type = type,
            data = Redaction.sanitizeEventData(data),
        )
        return true
    }

    @Synchronized
    fun snapshot(): List<ProbeEvent> = events.toList()

    @Synchronized
    fun size(): Int = events.size

    @Synchronized
    fun droppedCount(): Long = dropped

    @Synchronized
    fun last(type: String, limit: Int = 20): List<ProbeEvent> =
        events.asReversed().asSequence().filter { it.type == type }.take(limit).toList()
}

object ExportBuilder {
    private val safety = linkedMapOf<String, Any?>(
        "mode" to "read_only_probe",
        "headphoneWrites" to false,
        "gattConnections" to false,
        "rootUsed" to false,
        "privateBluetoothConstructors" to false,
        "aacpL2capUsed" to false,
        "audioRecorded" to false,
        "internetPermissionDeclared" to false,
        "rawBluetoothAddressesExported" to false,
        "bluetoothKeysCollected" to false,
        "localNameAdPayloadsZeroed" to true,
    )

    fun render(
        generatedAtUtc: String,
        runId: String,
        runStartedAtUtc: String,
        appMetadata: Map<String, Any?>,
        environment: Map<String, Any?>,
        permissions: Map<String, Any?>,
        events: List<ProbeEvent>,
        droppedEventCount: Long,
    ): String {
        val cleanEvents = events.map { event ->
            linkedMapOf(
                "seq" to event.sequence,
                "elapsedRealtimeNanos" to event.elapsedRealtimeNanos,
                "utcTime" to Redaction.redactText(event.utcTime),
                "type" to event.type,
                "data" to Redaction.sanitizeEventData(event.data),
            )
        }
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to Redaction.SCHEMA_VERSION,
            "generatedAtUtc" to generatedAtUtc,
            "run" to linkedMapOf(
                "id" to runId,
                "startedAtUtc" to runStartedAtUtc,
                "app" to Redaction.sanitizeStructure(appMetadata),
                "monotonicClock" to "elapsedRealtimeNanos (same boot; not wall clock)",
                "eventCountRetained" to cleanEvents.size,
                "droppedEventCount" to droppedEventCount,
            ),
            "environment" to Redaction.sanitizeStructure(environment),
            "permissions" to Redaction.sanitizeStructure(permissions),
            "safety" to safety,
            "addressPolicy" to "Only session-stable A# (BLE) and C# (classic) aliases are present; raw addresses stay in process memory.",
            "appleManufacturerField" to "appleManufacturerDataHex includes company ID 4c00 plus payload; rawLength includes the two ID bytes.",
            "events" to cleanEvents,
        )
        return JsonCodec.stringify(root)
    }
}
