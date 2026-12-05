package ai.friday.assistant.model.storage

import android.os.Build
import android.os.StatFs
import java.io.File
import java.util.Locale

/**
 * Reads conservative host facts before an optional Edge0 native library is loaded.
 *
 * CPU support is the intersection across every processor stanza in /proc/cpuinfo:
 * a heterogeneous device is accepted only when every online CPU advertises the
 * required instructions. Unreadable or incomplete evidence fails closed.
 */
object Edge0AndroidHostProbe {
    fun probe(storageRoot: File): Edge0AndroidHostFacts {
        val features = runCatching {
            parseCpuInfo(File("/proc/cpuinfo").readText())
        }.getOrDefault(emptySet())
        val available = runCatching {
            StatFs(storageRoot.absolutePath).availableBytes
        }.getOrDefault(0L)
        return Edge0AndroidHostFacts(
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            sdkInt = Build.VERSION.SDK_INT,
            cpuFeatures = features,
            availableBytes = available
        )
    }

    /** Maps Linux ARM feature spellings to the stable names used by the gate. */
    internal fun parseCpuInfo(cpuInfo: String): Set<String> {
        val perProcessor = ArrayList<Set<String>>()
        var sawProcessor = false
        var currentFeatures: Set<String>? = null
        val standaloneFeatureLines = ArrayList<Set<String>>()

        fun parseFeatureLine(value: String): Set<String> =
            value.lowercase(Locale.ROOT)
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .toSet()

        cpuInfo.lineSequence().forEach { line ->
            val separator = line.indexOf(':')
            if (separator <= 0) return@forEach
            val key = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()
            if (key.equals("processor", ignoreCase = true)) {
                if (sawProcessor) perProcessor += currentFeatures ?: emptySet()
                sawProcessor = true
                currentFeatures = null
            } else if (key.equals("Features", ignoreCase = true) ||
                key.equals("flags", ignoreCase = true)
            ) {
                val parsed = parseFeatureLine(value)
                if (sawProcessor) currentFeatures = parsed else standaloneFeatureLines += parsed
            }
        }
        if (sawProcessor) perProcessor += currentFeatures ?: emptySet()
        val evidence = if (sawProcessor) perProcessor else standaloneFeatureLines
        if (evidence.isEmpty()) return emptySet()

        val common = evidence.reduce { acc, features -> acc intersect features }
        return buildSet {
            if ("asimddp" in common || "dotprod" in common) add("dotprod")
            if ("i8mm" in common) add("i8mm")
            if ("asimdhp" in common || "fp16" in common) add("fp16")
        }
    }
}
