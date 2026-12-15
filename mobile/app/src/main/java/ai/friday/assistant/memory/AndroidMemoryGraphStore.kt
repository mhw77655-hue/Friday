package ai.friday.assistant.memory

import android.content.Context
import android.database.Cursor
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Production Android-native [MemoryGraphStore] backed by
 * [android.database.sqlite.SQLiteDatabase] (real Android SQLite, no JDBC, no
 * desktop-glibc binaries). This is the implementation that ships in the APK;
 * the JVM unit tests exercise the same contract via a pure-Kotlin zero-JDBC
 * reference store (FakeMemoryGraphStore) because android.database.sqlite is not
 * available on the JVM unit-test runtime.
 *
 * Bi-temporal validity: every row carries validFrom/validUntil. A contradicting
 * fact (same subject+predicate) with an open-ended validUntil supersedes the old
 * row by setting its validUntil (it is kept, never hard-deleted), matching the
 * project-wide principle that entities are decayed/superseded, never deleted.
 */
class AndroidMemoryGraphStore(
    context: Context,
    dbName: String = "galaxy_memory_graph.db",
    private val clock: () -> Long = { System.currentTimeMillis() }
) : MemoryGraphStore {

    private val helper = object : SQLiteOpenHelper(context, dbName, null, SCHEMA_VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(CREATE_NODES)
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_nodes_subject_pred ON nodes(subject, predicate)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_nodes_valid ON nodes(validFrom, validUntil)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // CORRECTION-CHAIN: v1 -> v2 adds the forward supersession pointer, the
            // accessibility axis and the six split signals. Every existing row
            // keeps its value: each new column is nullable and a superseded row
            // with no known successor simply keeps supersededBy = NULL. A column
            // the device's database already carries is left exactly as it is.
            if (oldVersion < 2) {
                val present = existingColumnNames(db)
                for (column in V2_ADDED_COLUMNS) {
                    if (column.substringBefore(' ') !in present) {
                        db.execSQL("ALTER TABLE nodes ADD COLUMN $column")
                    }
                }
            }
            if (oldVersion < 3) {
                val present = existingColumnNames(db)
                for (column in V3_ADDED_COLUMNS) {
                    if (column.substringBefore(' ') !in present) {
                        db.execSQL("ALTER TABLE nodes ADD COLUMN $column")
                    }
                }
            }
        }
    }

    private val db: SQLiteDatabase = helper.writableDatabase

    override fun addFact(subject: String, predicate: String, `object`: String, source: String): String {
        val now = clock()
        val id = java.util.UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            // Supersede-not-overwrite: the open row for this slot is closed AND
            // pointed at the node that replaces it, in the same transaction.
            db.execSQL(
                "UPDATE nodes SET validUntil = ?, supersededBy = ? " +
                    "WHERE subject = ? AND predicate = ? AND validUntil IS NULL",
                arrayOf<Any>(now, id, subject, predicate)
            )
            db.execSQL(
                "INSERT INTO nodes (id, subject, predicate, object, source, validFrom, validUntil) VALUES (?,?,?,?,?,?,NULL)",
                arrayOf<Any>(id, subject, predicate, `object`, source, now)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return id
    }

    override fun query(
        subject: String?,
        predicate: String?,
        asOfTime: Long
    ): List<MemoryNode> {
        val where = buildList {
            if (subject != null) add("subject = ?")
            if (predicate != null) add("predicate = ?")
            add("validFrom <= ?")
            add("(validUntil IS NULL OR validUntil > ?)")
        }.joinToString(" AND ")
        val args = buildList {
            if (subject != null) add(subject)
            if (predicate != null) add(predicate)
            add(asOfTime)
            add(asOfTime)
        }.map { it as Any }.toTypedArray()

        return queryNodes(
            "SELECT $NODE_COLUMNS FROM nodes " +
                "WHERE $where ORDER BY validFrom ASC", args
        )
    }

    override fun getHistory(subject: String, predicate: String): List<MemoryNode> {
        return queryNodes(
            "SELECT $NODE_COLUMNS FROM nodes " +
                "WHERE subject = ? AND predicate = ? ORDER BY validFrom ASC",
            arrayOf(subject, predicate)
        )
    }

    override fun nodeCount(): Long {
        val cursor = db.rawQuery("SELECT COUNT(*) FROM nodes", null)
        return try {
            cursor.moveToFirst()
            cursor.getLong(0)
        } finally {
            cursor.close()
        }
    }

    override fun allNodes(): List<MemoryNode> =
        queryNodes("SELECT $NODE_COLUMNS FROM nodes ORDER BY validFrom ASC", emptyArray())

    // Redact every plaintext carrier, including superseded rows. Preserve row
    // identity and existing validity boundaries; close current rows at now.
    override fun removeContaining(text: String): Int {
        val needle = text.trim()
        if (needle.isEmpty()) return 0
        val where = "(instr(lower(subject), lower(?)) > 0 OR " +
            "instr(lower(predicate), lower(?)) > 0 OR " +
            "instr(lower(object), lower(?)) > 0 OR " +
            "instr(lower(source), lower(?)) > 0)"
        val args = arrayOf(needle, needle, needle, needle)
        val count = db.rawQuery(
            "SELECT COUNT(*) FROM nodes WHERE $where",
            args
        ).use { cursor -> cursor.moveToFirst(); cursor.getLong(0) }.toInt()
        if (count > 0) {
            db.execSQL(
                "UPDATE nodes SET subject = '[redacted]', predicate = '[redacted]', " +
                    "object = '[redacted]', source = '[redacted]', " +
                    "embedding = NULL, embeddingModelId = NULL, " +
                    "validUntil = COALESCE(validUntil, ?) WHERE $where",
                arrayOf<Any>(clock(), needle, needle, needle, needle)
            )
        }
        return count
    }

    // CORRECTION-CHAIN: the six split signals are stored field-by-field, never as
    // one collapsed number, and the accessibility axis is a SEPARATE seam so a
    // consolidation pass can move accessibility without ever reaching a signal.
    override fun recordSignals(id: String, profile: SignalProfile): Boolean {
        db.execSQL(
            "UPDATE nodes SET relevance = ?, importance = ?, uncertainty = ?, " +
                "novelty = ?, consent = ?, cost = ? WHERE id = ?",
            arrayOf<Any>(
                profile.relevance.toDouble(),
                profile.importance.toDouble(),
                profile.uncertainty.toDouble(),
                profile.novelty.toDouble(),
                profile.consent.toDouble(),
                profile.cost.toDouble(),
                id
            )
        )
        return true
    }

    override fun setAccessibility(id: String, accessibility: Float): Boolean {
        db.execSQL(
            "UPDATE nodes SET accessibility = ? WHERE id = ?",
            arrayOf<Any>(accessibility.toDouble(), id)
        )
        return true
    }

    override fun updateEmbedding(id: String, modelId: String, embedding: FloatArray): Boolean {
        require(modelId.isNotBlank() && modelId.length <= 200)
        require(embedding.size in 8..16_384 && embedding.size % 8 == 0)
        require(embedding.all { it.isFinite() })
        val bytes = ByteBuffer.allocate(embedding.size * Float.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
        embedding.forEach { bytes.putFloat(it) }
        val values = ContentValues().apply {
            put("embedding", bytes.array())
            put("embeddingModelId", modelId)
        }
        return db.update("nodes", values, "id = ?", arrayOf(id)) > 0
    }

    private fun queryNodes(sql: String, args: Array<out Any>): List<MemoryNode> {
        val out = mutableListOf<MemoryNode>()
        val cursor = db.rawQuery(sql, args.map { it.toString() }.toTypedArray())
        try {
            while (cursor.moveToNext()) {
                out.add(
                    MemoryNode(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        subject = cursor.getString(cursor.getColumnIndexOrThrow("subject")),
                        predicate = cursor.getString(cursor.getColumnIndexOrThrow("predicate")),
                        `object` = cursor.getString(cursor.getColumnIndexOrThrow("object")),
                        source = cursor.getString(cursor.getColumnIndexOrThrow("source")),
                        validFrom = cursor.getLong(cursor.getColumnIndexOrThrow("validFrom")),
                        validUntil = cursor.longOrNull("validUntil"),
                        supersededBy = cursor.stringOrNull("supersededBy"),
                        accessibility = cursor.floatOrNull("accessibility"),
                        embedding = cursor.blobOrNull("embedding")?.let(::decodeEmbedding),
                        embeddingModelId = cursor.stringOrNull("embeddingModelId"),
                        relevance = cursor.floatOrNull("relevance"),
                        importance = cursor.floatOrNull("importance"),
                        uncertainty = cursor.floatOrNull("uncertainty"),
                        novelty = cursor.floatOrNull("novelty"),
                        consent = cursor.floatOrNull("consent"),
                        cost = cursor.floatOrNull("cost")
                    )
                )
            }
        } finally {
            cursor.close()
        }
        return out
    }

    private fun Cursor.longOrNull(column: String): Long? {
        val idx = getColumnIndexOrThrow(column)
        return if (isNull(idx)) null else getLong(idx)
    }

    private fun Cursor.stringOrNull(column: String): String? {
        val idx = getColumnIndexOrThrow(column)
        return if (isNull(idx)) null else getString(idx)
    }

    private fun Cursor.floatOrNull(column: String): Float? {
        val idx = getColumnIndexOrThrow(column)
        return if (isNull(idx)) null else getFloat(idx)
    }

    private fun Cursor.blobOrNull(column: String): ByteArray? {
        val idx = getColumnIndexOrThrow(column)
        return if (isNull(idx)) null else getBlob(idx)
    }

    private fun decodeEmbedding(bytes: ByteArray): FloatArray? {
        if (bytes.isEmpty() || bytes.size % Float.SIZE_BYTES != 0) return null
        val dimension = bytes.size / Float.SIZE_BYTES
        if (dimension !in 8..16_384 || dimension % 8 != 0) return null
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val values = FloatArray(dimension)
        for (index in values.indices) {
            val value = buffer.float
            if (!value.isFinite()) return null
            values[index] = value
        }
        return values
    }

    override fun close() {
        try {
            db.close()
            helper.close()
        } catch (_: Throwable) {
        }
    }

    private companion object {
        /**
         * The column names SQLite reports for [CREATE_NODES] on this device's
         * database, so a v1 -> v2 upgrade adds only the columns that are truly
         * missing instead of relying on ALTER throwing for the ones that are not.
         */
        private fun existingColumnNames(db: SQLiteDatabase): Set<String> {
            val cursor = db.rawQuery("PRAGMA table_info(nodes)", null)
            return try {
                val nameIdx = cursor.getColumnIndexOrThrow("name")
                val names = mutableSetOf<String>()
                while (cursor.moveToNext()) names.add(cursor.getString(nameIdx))
                names
            } finally {
                cursor.close()
            }
        }

        /**
         * v2 = v1 + the forward supersession pointer, the accessibility axis and
         * the six split signals. Bumping the version is what makes the
         * onUpgrade ALTERs run on a device that already has a v1 database.
         */
        const val SCHEMA_VERSION = 3

        const val CREATE_NODES =
            "CREATE TABLE nodes (" +
                "id TEXT PRIMARY KEY, " +
                "subject TEXT NOT NULL, " +
                "predicate TEXT NOT NULL, " +
                "object TEXT NOT NULL, " +
                "source TEXT NOT NULL DEFAULT '', " +
                "validFrom INTEGER NOT NULL, " +
                "validUntil INTEGER, " +
                // v2: supersession pointer + accessibility axis + the six split
                // signals, all nullable so a fresh row needs no value for them.
                "supersededBy TEXT, " +
                "accessibility REAL, " +
                "relevance REAL, " +
                "importance REAL, " +
                "uncertainty REAL, " +
                "novelty REAL, " +
                "consent REAL, " +
                "cost REAL, " +
                "embedding BLOB, " +
                "embeddingModelId TEXT)"

        /** Added in v2; nullable so every existing row keeps its values. */
        val V2_ADDED_COLUMNS = listOf(
            "supersededBy TEXT",
            "accessibility REAL",
            "relevance REAL",
            "importance REAL",
            "uncertainty REAL",
            "novelty REAL",
            "consent REAL",
            "cost REAL"
        )

        /** Added in v3; vector identity prevents cross-model embedding reuse. */
        val V3_ADDED_COLUMNS = listOf(
            "embedding BLOB",
            "embeddingModelId TEXT"
        )

        /** Every column a read maps back into a [MemoryNode], in one place. */
        const val NODE_COLUMNS =
            "id, subject, predicate, object, source, validFrom, validUntil, " +
                "supersededBy, accessibility, relevance, importance, uncertainty, novelty, consent, cost, embedding, embeddingModelId"
    }
}
