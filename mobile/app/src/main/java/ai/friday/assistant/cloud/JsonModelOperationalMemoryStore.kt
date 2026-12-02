package ai.friday.assistant.cloud

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Durable, atomic on-device store for model-operation experience. */
class JsonModelOperationalMemoryStore(
    private val file: File,
    private val nowMs: () -> Long = { 0L }
) {
    private val lock = Any()

    fun load(): ModelOperationalSnapshot? = synchronized(lock) {
        if (!file.isFile) return@synchronized null
        runCatching { decode(JSONObject(file.readText(Charsets.UTF_8))) }
            .getOrElse {
                // Never destroy evidence silently: preserve corrupt state for diagnosis.
                val backup = File(file.parentFile, file.name + ".corrupt-" + nowMs())
                runCatching { file.copyTo(backup, overwrite = false) }
                null
            }
    }

    fun save(snapshot: ModelOperationalSnapshot) = synchronized(lock) {
        val root = encode(snapshot)
        val parent = file.absoluteFile.parentFile
        parent?.mkdirs()
        val temporary = File(parent, file.name + ".tmp")
        FileOutputStream(temporary).use { output ->
            output.write(root.toString().toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        try {
            Files.move(
                temporary.toPath(), file.toPath(),
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun encode(snapshot: ModelOperationalSnapshot) = JSONObject().apply {
        put("schema", 1)
        put("observationsSeen", snapshot.observationsSeen)
        put("updatedAtMs", snapshot.updatedAtMs)
        put("profiles", JSONArray().apply {
            snapshot.profiles.forEach { profile ->
                put(JSONObject().apply {
                    put("modelId", profile.modelId)
                    put("providerId", profile.providerId)
                    put("skills", JSONArray(profile.skills.map { it.name }))
                    put("contextTokens", profile.contextTokens)
                    put("supportsStreaming", profile.supportsStreaming)
                    put("estimatedCostPerThousandTokens", profile.estimatedCostPerThousandTokens)
                    put("privacyTier", profile.privacyTier)
                })
            }
        })
        put("performance", encodeStats(snapshot.performance))
        put("skillEvidence", encodeStats(snapshot.skillEvidence))
    }

    private fun encodeStats(stats: Map<String, LearnedPerformance>) = JSONArray().apply {
        stats.forEach { (key, value) ->
            put(JSONObject().apply {
                put("key", key)
                put("attempts", value.attempts)
                put("successes", value.successes)
                put("qualityEwma", value.qualityEwma)
                put("latencyEwmaMs", value.latencyEwmaMs)
                put("costEwma", value.costEwma)
                put("verifiedAttempts", value.verifiedAttempts)
                put("lastObservedAtMs", value.lastObservedAtMs)
            })
        }
    }

    private fun decode(root: JSONObject): ModelOperationalSnapshot {
        require(root.optInt("schema") == 1) { "unsupported model operational memory schema" }
        val profilesJson = root.optJSONArray("profiles") ?: JSONArray()
        val profiles = (0 until profilesJson.length()).map { index ->
            val item = profilesJson.getJSONObject(index)
            val skillsJson = item.optJSONArray("skills") ?: JSONArray()
            val skills = (0 until skillsJson.length()).mapNotNull { skillIndex ->
                runCatching { ModelSkill.valueOf(skillsJson.getString(skillIndex)) }.getOrNull()
            }.toSet()
            ModelProfile(
                modelId = item.getString("modelId"),
                providerId = item.getString("providerId"),
                skills = skills,
                contextTokens = item.getInt("contextTokens"),
                supportsStreaming = item.optBoolean("supportsStreaming"),
                estimatedCostPerThousandTokens = item.optDouble("estimatedCostPerThousandTokens"),
                privacyTier = item.optInt("privacyTier")
            )
        }
        return ModelOperationalSnapshot(
            profiles = profiles,
            performance = decodeStats(root.optJSONArray("performance")),
            skillEvidence = decodeStats(root.optJSONArray("skillEvidence")),
            observationsSeen = root.optLong("observationsSeen"),
            updatedAtMs = root.optLong("updatedAtMs")
        )
    }

    private fun decodeStats(array: JSONArray?): Map<String, LearnedPerformance> {
        if (array == null) return emptyMap()
        val result = linkedMapOf<String, LearnedPerformance>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            result[item.getString("key")] = LearnedPerformance(
                attempts = item.optLong("attempts"),
                successes = item.optLong("successes"),
                qualityEwma = item.optDouble("qualityEwma", 0.5),
                latencyEwmaMs = item.optDouble("latencyEwmaMs"),
                costEwma = item.optDouble("costEwma"),
                verifiedAttempts = item.optLong("verifiedAttempts"),
                lastObservedAtMs = item.optLong("lastObservedAtMs")
            )
        }
        return result
    }
}
