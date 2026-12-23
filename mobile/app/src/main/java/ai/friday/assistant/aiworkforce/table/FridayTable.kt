package ai.friday.assistant.aiworkforce.table

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import org.json.JSONObject
import java.io.File
import java.io.IOException

enum class SeatPresence { HERE, AWAY, BUSY, RATE_LIMITED, OFFLINE, DISABLED }
enum class SeatStance { AGREE, DISPUTE, ADD, UNSPECIFIED }
enum class SeatDataClass { PUBLIC, SANITIZED, PRIVATE, SENSITIVE }

data class SeatRoleCard(val role: String, val instruction: String) {
    init {
        require(role.length in 2..40 && instruction.length in 1..600)
    }
}

data class SeatRequest(
    val turnId: String,
    val digest: String,
    val delta: String,
    val roleCard: SeatRoleCard,
    val dataClass: SeatDataClass,
    val externallyShareable: Boolean
)

data class SeatReply(
    val seatId: String,
    val provider: String,
    val model: String,
    val utterance: String?,
    val passed: Boolean,
    val presence: SeatPresence,
    val transport: String,
    val receivedAtEpochMs: Long,
    val error: String? = null,
    val stance: SeatStance = SeatStance.UNSPECIFIED,
    val stanceReason: String? = null
)

interface IntelligenceSeat {
    val id: String
    suspend fun presence(): SeatPresence
    suspend fun speak(request: SeatRequest): SeatReply
}

/** Friday's single append-only local Table transcript. */
class FridayTableLog(context: Context) {
    private val file = File(context.filesDir, "friday-development/table/conversation.jsonl")

    @Synchronized
    fun append(event: JSONObject) {
        val parent = file.parentFile ?: error("Table log has no parent directory.")
        if (!parent.exists() && !parent.mkdirs()) throw IOException("Cannot create Table log directory.")
        val safe = JSONObject(event.toString())
            .put("sequence", nextSequence())
            .put("recorded_at_epoch_ms", System.currentTimeMillis())
        file.appendText(safe.toString() + "\n", Charsets.UTF_8)
    }

    @Synchronized
    fun readRecent(limit: Int = 100): List<JSONObject> {
        require(limit in 1..500)
        if (!file.isFile) return emptyList()
        return file.useLines { lines ->
            lines.filter { it.isNotBlank() }.toList().takeLast(limit).map { JSONObject(it) }
        }
    }

    private fun nextSequence(): Long = if (!file.isFile) 1L else {
        file.useLines { lines -> lines.count { it.isNotBlank() }.toLong() + 1L }
    }
}

internal fun failedSeatReply(seatId: String, failure: Exception): SeatReply = SeatReply(
    seatId = seatId,
    provider = "unknown",
    model = "unknown",
    utterance = null,
    passed = false,
    presence = SeatPresence.AWAY,
    transport = "seat-error",
    receivedAtEpochMs = System.currentTimeMillis(),
    error = failure.message?.take(240) ?: "Seat request failed."
)

/** Local Friday conducts: it decides if a public guest is worth waking. */
class FridayTableConductor(
    private val guestSeats: List<IntelligenceSeat>,
    private val log: FridayTableLog,
    private val shouldConsult: (SeatRequest, String) -> Boolean = { _, _ -> true }
) {
    suspend fun consultPublicGuest(
        request: SeatRequest,
        localSummary: String
    ): List<SeatReply> {
        log.append(JSONObject()
            .put("type", "friday_local_turn")
            .put("turn_id", request.turnId)
            .put("summary", localSummary.take(1_200)))
        if (request.dataClass != SeatDataClass.PUBLIC || !request.externallyShareable) return emptyList()
        if (!shouldConsult(request, localSummary)) {
            log.append(JSONObject()
                .put("type", "guest_consult_skipped")
                .put("turn_id", request.turnId)
                .put("reason", "Friday local conductor decided this turn did not need a guest."))
            return emptyList()
        }
        return supervisorScope {
            val arrivals = Channel<SeatReply>(capacity = guestSeats.size)
            guestSeats.forEach { seat ->
                launch(Dispatchers.IO) {
                    val reply = try {
                        seat.speak(request)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        failedSeatReply(seat.id, failure)
                    }
                    arrivals.send(reply)
                }
            }
            val replies = mutableListOf<SeatReply>()
            repeat(guestSeats.size) {
                val reply = arrivals.receive()
                replies += reply
                log.append(JSONObject()
                    .put("type", "seat_reply")
                    .put("turn_id", request.turnId)
                    .put("seat_id", reply.seatId)
                    .put("provider", reply.provider)
                    .put("model", reply.model)
                    .put("utterance", reply.utterance ?: JSONObject.NULL)
                    .put("stance", reply.stance.name)
                    .put("stance_reason", reply.stanceReason ?: JSONObject.NULL)
                    .put("pass", reply.passed)
                    .put("presence", reply.presence.name)
                    .put("transport", reply.transport)
                    .put("error", reply.error ?: JSONObject.NULL))
            }
            arrivals.close()
            replies
        }
    }
}
