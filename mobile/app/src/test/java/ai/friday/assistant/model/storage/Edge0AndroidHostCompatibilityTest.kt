package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Edge0AndroidHostCompatibilityTest {
    private fun compatibleFacts() = Edge0AndroidHostFacts(
        supportedAbis = listOf("arm64-v8a", "x86_64"),
        sdkInt = 35,
        cpuFeatures = setOf("dotprod", "i8mm", "fp16"),
        availableBytes = 64L * 1024L * 1024L * 1024L
    )

    @Test
    fun `accepts host facts meeting every declared prerequisite`() {
        assertEquals(
            Edge0AndroidHostAssessment.Compatible,
            Edge0AndroidHostCompatibility.assess(compatibleFacts())
        )
    }

    @Test
    fun `rejects incompatible ABI and old Android API`() {
        val result = Edge0AndroidHostCompatibility.assess(
            compatibleFacts().copy(supportedAbis = listOf("armeabi-v7a"), sdkInt = 27)
        ) as Edge0AndroidHostAssessment.Incompatible
        assertTrue(result.reasons.any { it.contains("arm64-v8a") })
        assertTrue(result.reasons.any { it.contains("API 28") })
    }

    @Test
    fun `rejects missing CPU feature evidence rather than guessing compatibility`() {
        val result = Edge0AndroidHostCompatibility.assess(
            compatibleFacts().copy(cpuFeatures = setOf("dotprod", "fp16"))
        ) as Edge0AndroidHostAssessment.Incompatible
        assertEquals(
            listOf("CPU feature evidence is missing: i8mm."),
            result.reasons
        )
    }

    @Test
    fun `rejects insufficient free storage for the selected asset size`() {
        val result = Edge0AndroidHostCompatibility.assess(
            compatibleFacts().copy(availableBytes = 100L),
            requiredAssetBytes = 101L
        ) as Edge0AndroidHostAssessment.Incompatible
        assertTrue(result.reasons.single().contains("need 101 bytes, have 100"))
    }

    @Test
    fun `maps Android ARM cpuinfo aliases to the normalized Edge0 feature set`() {
        val cpuInfo = """
            processor : 0
            Features : fp asimd asimdhp asimddp i8mm aes
            processor : 1
            Features : fp asimd asimdhp asimddp i8mm aes
        """.trimIndent()

        assertEquals(
            setOf("dotprod", "i8mm", "fp16"),
            Edge0AndroidHostProbe.parseCpuInfo(cpuInfo)
        )
    }

    @Test
    fun `uses the intersection of processor features on heterogeneous hosts`() {
        val cpuInfo = """
            processor : 0
            Features : fp asimd asimdhp asimddp i8mm
            processor : 1
            Features : fp asimd asimdhp asimddp
        """.trimIndent()

        assertEquals(
            setOf("dotprod", "fp16"),
            Edge0AndroidHostProbe.parseCpuInfo(cpuInfo)
        )
    }

    @Test
    fun `fails closed when cpuinfo is absent or incomplete`() {
        assertTrue(Edge0AndroidHostProbe.parseCpuInfo("").isEmpty())
        assertTrue(
            Edge0AndroidHostProbe.parseCpuInfo(
                "processor : 0\\nFeatures : fp asimd asimdhp asimddp i8mm\\nprocessor : 1"
            ).isEmpty()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects negative asset requirements`() {
        Edge0AndroidHostCompatibility.assess(compatibleFacts(), requiredAssetBytes = -1L)
    }
}
