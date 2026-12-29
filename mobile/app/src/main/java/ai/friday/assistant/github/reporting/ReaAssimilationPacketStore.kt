package ai.friday.assistant.github.reporting

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.json.JSONArray
import org.json.JSONObject

/**
 * Durable, private inbox for REA evidence that Friday has not yet assimilated.
 * Packets are evidence only; this store never applies their contents to memory or code.
 */
class ReaAssimilationPacketStore(context: Context) {
    private val appContext = context.applicationContext

    data class StoredPacket(
        val investigationId: String,
        val packetId: String,
        val targetLocator: String,
        val findingCount: Int,
        val evidenceCount: Int,
        val candidateCount: Int,
        val filePath: String
    )

    fun save(investigationId: String, json: String): StoredPacket {
        validateInvestigationId(investigationId)
        val packet = validatePacket(json)
        val bytes = json.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size > MAX_PACKET_BYTES) {
            throw IOException("REA assimilation packet exceeds the local storage limit.")
        }

        val directory = File(appContext.filesDir, PACKET_DIRECTORY)
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IOException("Friday could not create the private REA packet directory.")
        }
        val destination = File(directory, investigationId + ".json")
        val temporary = File(directory, investigationId + ".tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            Files.move(
                temporary.toPath(),
                destination.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (failure: Exception) {
            temporary.delete()
            throw IOException("Friday could not persist the REA assimilation packet.", failure)
        }

        return StoredPacket(
            investigationId = investigationId,
            packetId = packet.getString("packet_id"),
            targetLocator = packet.getJSONObject("target").getString("locator"),
            findingCount = packet.optJSONArray("findings")?.length() ?: 0,
            evidenceCount = packet.getJSONArray("evidence_records").length(),
            candidateCount = packet.getJSONArray("capability_candidates").length(),
            filePath = destination.absolutePath
        )
    }

    fun read(investigationId: String): String? {
        validateInvestigationId(investigationId)
        val file = packetFile(investigationId)
        if (!file.isFile) return null
        if (file.length() > MAX_PACKET_BYTES.toLong()) {
            throw IOException("Stored REA assimilation packet exceeds the local read limit.")
        }
        val json = file.readText(StandardCharsets.UTF_8)
        validatePacket(json)
        return json
    }

    fun exists(investigationId: String): Boolean {
        validateInvestigationId(investigationId)
        return packetFile(investigationId).isFile
    }

    private fun packetFile(investigationId: String) =
        File(File(appContext.filesDir, PACKET_DIRECTORY), investigationId + ".json")

    private fun validateInvestigationId(value: String) {
        require(value.matches(Regex("[A-Za-z0-9._-]{8,80}"))) {
            "REA investigation id is malformed."
        }
    }

    companion object {
        private const val PACKET_DIRECTORY = "rea-assimilation/packets"
        private const val MAX_PACKET_BYTES = 16 * 1024 * 1024
        private const val PACKET_SCHEMA = "friday.rea-assimilation/v1"

        /**
         * REA targets are typed and open-ended, but every locator must be safe
         * and every immutable artifact target must carry a content identity.
         * This store never fetches the locator; source acquisition is a separate,
         * target-specific and permission-gated workflow.
         */
        private fun validateTarget(target: JSONObject) {
            val kind = target.optString("kind")
            require(kind.matches(Regex("[a-z][a-z0-9-]{0,63}"))) {
                "REA target kind is malformed."
            }
            val locator = target.optString("locator")
            require(locator.isNotBlank() && locator.length <= 2_048) {
                "REA target locator is missing or too long."
            }
            val uri = runCatching { URI(locator) }
                .getOrElse { throw IOException("REA target locator is malformed.", it) }
            val scheme = uri.scheme?.lowercase()
            when (scheme) {
                "https" -> require(
                    !uri.isOpaque && !uri.host.isNullOrBlank() &&
                        uri.userInfo == null && uri.port in setOf(-1, 443) &&
                        uri.rawFragment == null && uri.rawQuery == null
                ) { "REA HTTPS target locator must be public, canonical and credential-free." }
                "sha256" -> require(
                    uri.isOpaque && uri.schemeSpecificPart.matches(Regex("[0-9a-f]{64}"))
                ) { "REA content-addressed target locator must contain a lowercase SHA-256 digest." }
                else -> throw IllegalArgumentException("REA target locator must use HTTPS or sha256.")
            }

            val artifactSha = target.optString("artifact_sha256").ifBlank { target.optString("sha256") }
            if (artifactSha.isNotBlank()) {
                require(artifactSha.matches(Regex("[0-9a-f]{64}"))) {
                    "REA artifact SHA-256 is malformed."
                }
            }
            if (scheme == "sha256" && artifactSha.isNotBlank()) {
                require(uri.schemeSpecificPart == artifactSha) {
                    "REA locator digest and artifact SHA-256 disagree."
                }
            }
            when (kind) {
                "website", "documentation", "research-paper", "standard" -> require(scheme == "https") {
                    "Public reference REA targets must use HTTPS."
                }
                "source-repository" -> require(
                    scheme == "https" && target.optString("commit_sha").ifBlank { target.optString("revision") }.matches(Regex("[0-9a-f]{40}"))
                ) { "Source repository REA targets require HTTPS and an exact commit SHA." }
                else -> require(
                    scheme == "sha256" || artifactSha.matches(Regex("[0-9a-f]{64}"))
                ) { "Non-reference REA targets require an immutable SHA-256 identity." }
            }
        }

        /** Shared validation used before both network acceptance and local persistence. */
        internal fun validatePacket(json: String): JSONObject {
            require(json.toByteArray(StandardCharsets.UTF_8).size <= MAX_PACKET_BYTES) {
                "REA assimilation packet exceeds the size limit."
            }
            val packet = runCatching { JSONObject(json) }
                .getOrElse { throw IOException("REA assimilation packet is not valid JSON.", it) }
            require(packet.optString("schema") == PACKET_SCHEMA) {
                "REA assimilation packet schema is unsupported."
            }
            require(packet.optString("packet_id").matches(Regex("rea_packet_[0-9a-f]{32}"))) {
                "REA assimilation packet id is invalid."
            }

            val target = packet.optJSONObject("target")
                ?: throw IOException("REA assimilation packet has no target identity.")
            validateTarget(target)

            val trust = packet.optJSONObject("trust")
                ?: throw IOException("REA assimilation packet is missing its trust boundary.")
            require(trust.optString("source_content") == "untrusted" &&
                !trust.optBoolean("model_or_tool_output_is_authority", true) &&
                !trust.optBoolean("executable_instructions", true)
            ) { "REA packet does not preserve Friday's untrusted-evidence boundary." }

            val assimilation = packet.optJSONObject("assimilation")
                ?: throw IOException("REA assimilation packet is missing its assimilation state.")
            require(!assimilation.optBoolean("execution_allowed", true)) {
                "REA evidence cannot authorize execution."
            }

            val records = packet.optJSONArray("evidence_records")
            val refs = packet.optJSONArray("evidence_refs")
            val rawResults = packet.optJSONArray("raw_results")
            require(records != null && records.length() > 0 &&
                refs != null && refs.length() > 0 &&
                rawResults != null && rawResults.length() > 0
            ) { "REA packet is missing its original evidence records or provenance references." }
            for (index in 0 until rawResults.length()) {
                val raw = rawResults.optJSONObject(index) ?: continue
                val rawHash = raw.optString("raw_result_sha256")
                if (rawHash.isNotBlank()) {
                    require(rawHash.matches(Regex("[0-9a-f]{64}"))) {
                        "REA raw-result reference has an invalid SHA-256 digest."
                    }
                    require(raw.optString("tool").isNotBlank()) {
                        "REA raw-result reference has no tool identity."
                    }
                    val entry = raw.optString("artifact_entry")
                    if (entry.isNotBlank()) {
                        require(entry.length <= 256 && !entry.startsWith("/") &&
                            !entry.contains("\\\\") &&
                            entry.split("/").all { part -> part.isNotBlank() && part != "." && part != ".." } &&
                            entry.matches(Regex("[A-Za-z0-9._/-]+"))
                        ) { "REA raw-result artifact entry is not a safe relative path." }
                    }
                }
            }
            val recordIds = linkedSetOf<String>()
            for (index in 0 until records.length()) {
                val record = records.optJSONObject(index)
                    ?: throw IOException("REA evidence record is not an object.")
                val evidenceId = record.optString("evidence_id").ifBlank { record.optString("id") }
                require(evidenceId.isNotBlank() && recordIds.add(evidenceId)) {
                    "REA evidence record IDs must be present and unique."
                }
            }
            for (index in 0 until refs.length()) {
                require(recordIds.contains(refs.optString(index))) {
                    "REA evidence reference does not resolve to a record in this packet."
                }
            }
            val externalRefs = packet.optJSONArray("external_evidence_refs") ?: JSONArray()
            val externalIds = linkedSetOf<String>()
            for (index in 0 until externalRefs.length()) {
                val externalId = externalRefs.optString(index)
                require(externalId.matches(Regex("ev_[0-9a-f]{64}")) &&
                    !recordIds.contains(externalId) && externalIds.add(externalId)
                ) { "REA external evidence references must be unique, valid and not masquerade as included records." }
            }

            val candidates = packet.optJSONArray("capability_candidates")
            val plan = packet.optJSONObject("adaptation_plan")
            val proposalIds = plan?.optJSONArray("proposal_ids")
            require(candidates != null &&
                plan != null &&
                plan.optBoolean("owner_review_required", false) &&
                !plan.optBoolean("execution_allowed", true) &&
                proposalIds != null && proposalIds.length() == candidates.length()
            ) { "REA packet is missing a bounded Friday-native adaptation plan." }
            val candidateIds = linkedSetOf<String>()
            for (index in 0 until candidates.length()) {
                val candidate = candidates.optJSONObject(index)
                    ?: throw IOException("REA capability candidate is not an object.")
                val candidateId = candidate.optString("candidate_id")
                require(candidateId.isNotBlank() && candidateIds.add(candidateId)) {
                    "REA capability candidate IDs must be present and unique."
                }
            }
            val plannedIds = linkedSetOf<String>()
            for (index in 0 until proposalIds.length()) {
                plannedIds.add(proposalIds.optString(index))
            }
            require(candidateIds == plannedIds) {
                "REA adaptation plan proposal IDs must exactly match the packet's candidate IDs."
            }

            return packet
        }
    }
}
