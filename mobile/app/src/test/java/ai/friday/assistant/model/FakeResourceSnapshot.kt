package ai.friday.assistant.model

/**
 * Injectable fake [ResourceSnapshot] for deterministic governor tests.
 */
data class FakeResourceSnapshot(
    override val availableMemoryMb: Long,
    override val cpuLoadPercent: Double,
    override val thermalLevel: Int,
    override val batteryPercent: Int,
    override val isCharging: Boolean,
    override val cpuLoadStatus: String = "available",
    override val thermalStatus: String = "unknown"
) : ResourceSnapshot