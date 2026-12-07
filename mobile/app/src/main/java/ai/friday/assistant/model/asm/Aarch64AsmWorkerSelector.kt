package ai.friday.assistant.model.asm

import java.io.File

/**
 * Selects the strongest AArch64 worker that is safe for every CPU the process
 * may run on. The optimized binary requires ARMv8.2 dot-product and LSE
 * atomics; the portable ARMv8.0 binary remains the unconditional fallback.
 *
 * Linux exposes the process-wide common CPU feature set in /proc/cpuinfo.
 * Intersecting every Features record is deliberately conservative on
 * heterogeneous big.LITTLE devices: one weaker core means portable mode.
 */
internal object Aarch64AsmWorkerSelector {
    const val PORTABLE_WORKER = "libfriday_asm_worker.so"
    const val OPTIMIZED_WORKER = "libfriday_asm_worker_fast.so"

    private val requiredOptimizedFeatures = setOf("asimddp", "atomics")
    private val featuresLine = Regex("(?im)^\\s*Features\\s*:\\s*(.*?)\\s*$")

    fun supportsOptimizedWorker(primaryAbi: String?, cpuInfo: String): Boolean {
        if (primaryAbi != "arm64-v8a") return false
        val featureSets = featuresLine.findAll(cpuInfo)
            .map { match ->
                match.groupValues[1]
                    .split(Regex("\\s+"))
                    .filter(String::isNotBlank)
                    .toSet()
            }
            .toList()
        if (featureSets.isEmpty()) return false

        // A worker can migrate between online cores. Require the baseline ISA
        // on every reported CPU rather than trusting the first big core.
        return featureSets.all { features ->
            requiredOptimizedFeatures.all(features::contains)
        }
    }

    fun select(
        nativeLibraryDir: File,
        supportedAbis: List<String>,
        cpuInfo: String
    ): File {
        if (supportedAbis.firstOrNull() != "arm64-v8a") {
            throw IllegalStateException(
                "Friday's bundled assembly inference worker requires the arm64-v8a ABI; " +
                    "this process uses ${supportedAbis.firstOrNull() ?: "unknown"}."
            )
        }
        val portable = File(nativeLibraryDir, PORTABLE_WORKER)
        val optimized = File(nativeLibraryDir, OPTIMIZED_WORKER)

        if (supportsOptimizedWorker(supportedAbis.firstOrNull(), cpuInfo) &&
            optimized.isFile && optimized.canExecute()
        ) {
            return optimized
        }
        if (portable.isFile && portable.canExecute()) return portable

        throw IllegalStateException(
            "Friday's packaged AArch64 inference worker is missing or not executable."
        )
    }
}
