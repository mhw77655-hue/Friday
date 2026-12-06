package ai.friday.assistant.diagnostics

/**
 * Interprets read-only Linux memory telemetry captured through Friday's
 * explicitly granted Shizuku shell service. PSI is a stall signal; MemAvailable
 * alone is not treated as proof of pressure. OOM counters are cumulative.
 */
data class PhoneMemoryPressureReport(
    val deviceManufacturer: String?,
    val deviceModel: String?,
    val socManufacturer: String?,
    val socModel: String?,
    val totalMb: Long?,
    val availableMb: Long?,
    val swapTotalMb: Long?,
    val swapFreeMb: Long?,
    val someAvg10: Double?,
    val fullAvg10: Double?,
    val oomKills: Long?,
    val directPageScans: Long?,
    val topProcesses: List<Pair<String, Long>>,
    val topPackagesByPss: List<PackageMemoryUsage>,
    val topCpuProcesses: List<CpuProcessUsage>,
    val assessment: String,
    val explanation: String
) {
    fun summary(): String = buildString {
        val device = listOfNotNull(deviceManufacturer, deviceModel).filter { it.isNotBlank() }.joinToString(" ")
        val soc = listOfNotNull(socManufacturer, socModel).filter { it.isNotBlank() }.joinToString(" ")
        if (device.isNotBlank()) append("Device: $device")
        if (soc.isNotBlank()) append(" · SoC: $soc")
        if (device.isNotBlank() || soc.isNotBlank()) append(" · ")
        append("Phone memory: ")
        append(assessment)
        append(" · ")
        append("RAM available ")
        append(availableMb?.let { "${it} MB" } ?: "unknown")
        append(" / ")
        append(totalMb?.let { "${it} MB" } ?: "unknown")
        append(" · PSI some avg10=")
        append(someAvg10?.let { "%.2f%%".format(java.util.Locale.ROOT, it) } ?: "unavailable")
        append(" · PSI full avg10=")
        append(fullAvg10?.let { "%.2f%%".format(java.util.Locale.ROOT, it) } ?: "unavailable")
        append(" · cumulative OOM kills=")
        append(oomKills?.toString() ?: "unavailable")
        if (topProcesses.isNotEmpty()) {
            append(" · largest processes by PSS: ")
            append(topProcesses.joinToString { (name, mb) -> "$name ${mb}MB" })
        }
        if (topPackagesByPss.isNotEmpty()) {
            append(" · highest app memory by package PSS: ")
            append(topPackagesByPss.joinToString { usage ->
                "${usage.packageName} ${usage.pssMb}MB (${usage.processCount} processes)"
            })
        }
        if (topCpuProcesses.isNotEmpty()) {
            append(" · highest current CPU consumers: ")
            append(topCpuProcesses.joinToString { usage ->
                "${usage.processName} ${"%.1f".format(java.util.Locale.ROOT, usage.cpuPercent)}% avg" +
                    if (usage.sampleCount >= 2) " across ${usage.sampleCount} samples" else " (single sample)"
            })
        }
        append(". ")
        append(explanation)
        append(" Per-app CPU or battery attribution are not available from this process-memory snapshot.")
    }
}

object PhoneMemoryPressureAnalyzer {
    fun analyze(
        meminfo: String,
        psi: String,
        vmstat: String,
        memoryProcesses: String = "",
        cpuProcesses: String = "",
        deviceManufacturer: String? = null,
        deviceModel: String? = null,
        socManufacturer: String? = null,
        socModel: String? = null
    ): PhoneMemoryPressureReport {
        val memory = parseKeyValues(meminfo)
        val vm = parseKeyValues(vmstat)
        val some = parsePsiAvg10(psi, "some")
        val full = parsePsiAvg10(psi, "full")
        val total = memory["MemTotal"]?.div(1024L)
        val available = memory["MemAvailable"]?.div(1024L)
        val swapTotal = memory["SwapTotal"]?.div(1024L)
        val swapFree = memory["SwapFree"]?.div(1024L)
        val oomKills = vm["oom_kill"]
        val directScans = vm["pgscan_direct"]
        val hasPsi = some != null || full != null
        val severe = (full ?: 0.0) >= SEVERE_FULL_PSI_AVG10 ||
            (some ?: 0.0) >= SEVERE_SOME_PSI_AVG10
        val elevated = (full ?: 0.0) >= ELEVATED_PSI_AVG10 ||
            (some ?: 0.0) >= ELEVATED_PSI_AVG10
        val assessment = when {
            severe -> "SEVERE PRESSURE SIGNAL"
            elevated -> "ELEVATED PRESSURE SIGNAL"
            hasPsi -> "NO SIGNIFICANT PSI STALL SIGNAL"
            else -> "PSI UNAVAILABLE"
        }
        val explanation = when {
            severe -> "The kernel reports sustained memory stalls; Friday should stay in critical mode and avoid loading optional models. This does not identify which other app is responsible."
            elevated -> "The kernel reports measurable memory stalls. Compare this with process PSS and Android low-memory exits before changing device settings."
            hasPsi -> "The kernel reports little current memory-stall time. A low free-memory figure by itself is not evidence of a fault."
            else -> "This kernel did not expose readable PSI data. Use Android low-memory flags and process-exit history as the fallback evidence."
        }
        return PhoneMemoryPressureReport(
            deviceManufacturer = deviceManufacturer?.takeIf { it.isNotBlank() },
            deviceModel = deviceModel?.takeIf { it.isNotBlank() },
            socManufacturer = socManufacturer?.takeIf { it.isNotBlank() },
            socModel = socModel?.takeIf { it.isNotBlank() },
            totalMb = total,
            availableMb = available,
            swapTotalMb = swapTotal,
            swapFreeMb = swapFree,
            someAvg10 = some,
            fullAvg10 = full,
            oomKills = oomKills,
            directPageScans = directScans,
            topProcesses = parseTopProcesses(memoryProcesses),
            topPackagesByPss = parsePackageMemory(memoryProcesses),
            topCpuProcesses = parseTopCpuProcesses(cpuProcesses),
            assessment = assessment,
            explanation = explanation
        )
    }

    /** Aggregates Android's CSV process PSS by owning package name. */
    private fun parsePackageMemory(raw: String): List<PackageMemoryUsage> {
        val grouped = linkedMapOf<String, MutableList<Pair<String, Long>>>()
        raw.lineSequence().forEach { line ->
            val fields = line.split(",", limit = 7)
            if (fields.size < 6 || fields[0] != "proc") return@forEach
            val processName = fields[2].trim().take(160)
            val packageName = processName.substringBefore(':')
            val pssKb = fields[4].toLongOrNull() ?: return@forEach
            if (!PACKAGE_NAME.matches(packageName) || pssKb < 0L) return@forEach
            grouped.getOrPut(packageName) { mutableListOf() } += processName to (pssKb / 1024L)
        }
        return grouped.map { (packageName, processes) ->
            PackageMemoryUsage(
                packageName = packageName,
                pssMb = processes.sumOf { it.second },
                processCount = processes.size,
                processNames = processes.map { it.first }.distinct().take(8)
            )
        }.sortedByDescending { it.pssMb }.take(8)
    }

    private fun parseTopProcesses(raw: String): List<Pair<String, Long>> {
        // Android 14's dumpsys meminfo -c emits CSV rows:
        // proc,type,name,pid,pss_kb,activities
        val compact = raw.lineSequence().mapNotNull { line ->
            val fields = line.split(",", limit = 7)
            if (fields.size < 6 || fields[0] != "proc") return@mapNotNull null
            val pssKb = fields[4].toLongOrNull() ?: return@mapNotNull null
            val name = fields[2].trim().take(80)
            if (name.isBlank()) null else name to (pssKb / 1024L)
        }.toList()
        // Accept the human-readable format as a fallback for OEM variants.
        val readable = Regex("""(?m)^\s*(\d+)\s+kB:\s+([^\s(]+)""")
            .findAll(raw)
            .mapNotNull { match ->
                val kb = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
                val process = match.groupValues[2].take(80)
                if (process.isBlank()) null else process to (kb / 1024L)
            }
            .toList()
        return (compact + readable)
            .distinctBy { it.first }
            .sortedByDescending { it.second }
            .take(8)
    }

    /**
     * Parses one bounded Android top sample. Android variants sometimes combine
     * the state and CPU heading as S[%CPU] while emitting them as two columns;
     * the fallback below accounts for that layout without guessing CPU values.
     */
    private fun parseTopCpuProcesses(raw: String): List<CpuProcessUsage> {
        val lines = raw.lineSequence().toList()
        val headers = lines.indices.filter { index ->
            val upper = lines[index].uppercase()
            upper.contains("PID") && (upper.contains("%CPU") || upper.contains("CPU%"))
        }
        if (headers.isEmpty()) return emptyList()
        val samples = linkedMapOf<String, MutableList<CpuProcessUsage>>()
        headers.forEachIndexed { index, header ->
            val end = headers.getOrNull(index + 1) ?: lines.size
            parseTopCpuProcessesSingle(lines.subList(header, end).joinToString("\\n")).forEach { usage ->
                samples.getOrPut(usage.pid) { mutableListOf() } += usage
            }
        }
        return samples.map { (pid, values) ->
            CpuProcessUsage(
                pid = pid,
                processName = values.last().processName,
                cpuPercent = values.map { it.cpuPercent }.average(),
                sampleCount = values.size,
                peakCpuPercent = values.maxOf { it.cpuPercent }
            )
        }.sortedByDescending { it.cpuPercent }.take(8)
    }

    private fun parseTopCpuProcessesSingle(raw: String): List<CpuProcessUsage> {
        val lines = raw.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
        val headerIndex = lines.indexOfFirst { line ->
            val upper = line.uppercase()
            upper.contains("PID") && (upper.contains("%CPU") || upper.contains("CPU%"))
        }
        if (headerIndex < 0) return emptyList()
        val header = lines[headerIndex].split(Regex("\\s+"))
        // Some Android top variants print the state and CPU labels as one
        // header token ("S[%CPU]") but emit state and CPU as separate fields.
        // Account for that extra output field when locating CPU and command.
        val combinedStateCpuIndex = header.indexOfFirst {
            it.contains("S[%CPU", ignoreCase = true)
        }
        val combinedStateCpuColumn = combinedStateCpuIndex >= 0
        val cpuHeaderIndex = if (combinedStateCpuColumn) combinedStateCpuIndex else
            header.indexOfFirst {
                it.contains("%CPU", ignoreCase = true) || it.equals("CPU%", ignoreCase = true)
            }
        if (cpuHeaderIndex < 0) return emptyList()
        val cpuIndex = cpuHeaderIndex + if (combinedStateCpuColumn) 1 else 0
        val commandHeaderIndex = header.indexOfLast {
            it.equals("ARGS", true) || it.equals("COMMAND", true) || it.equals("CMD", true)
        }
        // Keep the header index here; the row offset is applied once below.
        val commandIndex = commandHeaderIndex
        return lines.drop(headerIndex + 1).mapNotNull { line ->
            val fields = line.split(Regex("\\s+"))
            if (fields.size <= cpuIndex || fields.firstOrNull()?.toIntOrNull() == null) return@mapNotNull null
            val cpuToken = fields.getOrNull(cpuIndex)?.removeSuffix("%")
                ?.toDoubleOrNull()
                ?: fields.getOrNull(cpuIndex + 1)?.removeSuffix("%")?.toDoubleOrNull()
                ?: return@mapNotNull null
            val processStart = if (commandIndex >= 0) {
                commandIndex + if (combinedStateCpuColumn) 1 else 0
            } else fields.lastIndex
            val name = fields.drop(processStart).joinToString(" ").take(160)
            if (name.isBlank() || !cpuToken.isFinite() || cpuToken < 0.0) null
            else CpuProcessUsage(fields[0], name, cpuToken)
        }.distinctBy { it.pid }
            .sortedByDescending { it.cpuPercent }
            .take(8)
    }

    private fun parseKeyValues(raw: String): Map<String, Long> = buildMap {
        raw.lineSequence().forEach { line ->
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size >= 2) {
                val key = parts[0].removeSuffix(":")
                parts[1].toLongOrNull()?.let { put(key, it) }
            }
        }
    }

    private fun parsePsiAvg10(raw: String, kind: String): Double? =
        raw.lineSequence().firstOrNull { it.trimStart().startsWith("$kind ") }
            ?.split(Regex("\\s+"))
            ?.firstOrNull { it.startsWith("avg10=") }
            ?.substringAfter("avg10=")
            ?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 }

    private val PACKAGE_NAME = Regex("""[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+""")
    private const val ELEVATED_PSI_AVG10 = 0.5
    private const val SEVERE_SOME_PSI_AVG10 = 10.0
    private const val SEVERE_FULL_PSI_AVG10 = 1.0
}

/** Package-level aggregation of currently visible process proportional-set size. */
data class PackageMemoryUsage(
    val packageName: String,
    val pssMb: Long,
    val processCount: Int,
    val processNames: List<String>
)

/** One process's CPU share from a single read-only top sample. */
data class CpuProcessUsage(
    val pid: String,
    val processName: String,
    val cpuPercent: Double,
    val sampleCount: Int = 1,
    val peakCpuPercent: Double = cpuPercent
)
