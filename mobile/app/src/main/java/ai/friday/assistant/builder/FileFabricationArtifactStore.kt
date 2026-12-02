package ai.friday.assistant.builder

import java.io.File
import java.io.FileOutputStream
import java.util.Base64
import java.util.Properties

/**
 * App-private durable artifact store for Fabricator.
 *
 * Candidate bytes are immutable and content-addressed. The current pointer is
 * promoted with compare-and-swap semantics and an atomic same-directory rename.
 * The store never loads or executes a candidate; a separate runtime loader must
 * verify target compatibility and sandbox policy before activation.
 */
class FileFabricationArtifactStore(private val root: File) : FabricationArtifactStore {
    private val lock = Any()

    override suspend fun current(capability: String): FabricationCurrent? =
        synchronized(lock) { currentLocked(capability) }

    /** Non-suspending disk read used only while holding the store monitor. */
    private fun currentLocked(capability: String): FabricationCurrent? {
        validateCapability(capability)
        val pointer = pointerFile(capability)
        if (!pointer.isFile) return null
        val p = Properties().apply { pointer.inputStream().use { load(it) } }
        val artifactId = required(p, "artifactId")
        val version = required(p, "version")
        val quality = required(p, "quality").toDoubleOrNull()
            ?.takeIf { it.isFinite() } ?: error("Corrupt Fabricator quality score")
        check(artifactFile(capability, artifactId).isFile) { "Current Fabricator artifact is missing" }
        return FabricationCurrent(artifactId, version, quality)
    }

    override suspend fun stage(
        request: FabricationRequest,
        artifact: FabricatedArtifact
    ): FabricationStage = synchronized(lock) {
        validateCapability(request.capability)
        require(artifact.capability == request.capability)
        require(artifact.bytes.isNotEmpty())
        val digest = FabricatorEngine.sha256(artifact.bytes)
        require(digest.equals(artifact.sha256, ignoreCase = true)) { "Artifact digest mismatch" }
        val directory = capabilityDirectory(request.capability).resolve("artifacts")
        check(directory.exists() || directory.mkdirs()) { "Cannot create Fabricator artifact directory" }
        val destination = File(directory, "$digest.bin")
        if (!destination.exists()) writeDurably(destination, artifact.bytes)
        else check(FabricatorEngine.sha256(destination.readBytes()) == digest) {
            "Existing content-addressed artifact failed integrity verification"
        }
        FabricationStage(digest, artifact.copy(artifactId = digest, bytes = artifact.bytes.copyOf()))
    }

    override suspend fun promote(stage: FabricationStage, expectedCurrentVersion: String?): Boolean =
        synchronized(lock) {
            val capability = stage.artifact.capability
            validateCapability(capability)
            val artifact = stage.artifact
            val digest = FabricatorEngine.sha256(artifact.bytes)
            if (digest != stage.stageId || !digest.equals(artifact.sha256, ignoreCase = true)) return@synchronized false
            val stored = artifactFile(capability, digest)
            if (!stored.isFile || FabricatorEngine.sha256(stored.readBytes()) != digest) return@synchronized false

            val current = currentLocked(capability)
            if (current?.version != expectedCurrentVersion) return@synchronized false
            val file = pointerFile(capability)
            val previous = current
            if (previous != null) {
                writePropertiesAtomically(historyFile(capability), Properties().apply {
                    setProperty("previousArtifactId", previous.artifactId)
                    setProperty("previousVersion", previous.version)
                    setProperty("previousQuality", previous.qualityScore.toString())
                })
            }
            val pointer = Properties().apply {
                setProperty("artifactId", digest)
                setProperty("version", artifact.version)
                setProperty("quality", stage.qualityScore.toString())
                setProperty("target", artifact.target.name)
            }
            writePropertiesAtomically(file, pointer)
            true
        }

    override suspend fun discard(stage: FabricationStage) {
        // Immutable staged bytes may be shared by concurrent candidates. Keep
        // content-addressed blobs; garbage collection can remove unreferenced
        // blobs later after a complete reference scan.
    }

    override suspend fun rollback(capability: String, failedArtifactId: String): Boolean =
        synchronized(lock) {
            validateCapability(capability)
            val current = currentLocked(capability) ?: return@synchronized false
            if (current.artifactId != failedArtifactId) return@synchronized false
            val history = historyFile(capability)
            if (!history.isFile) return@synchronized false
            val p = Properties().apply { history.inputStream().use { load(it) } }
            val previousId = p.getProperty("previousArtifactId") ?: return@synchronized false
            val previousVersion = p.getProperty("previousVersion") ?: return@synchronized false
            val previousQuality = p.getProperty("previousQuality") ?: "0.0"
            if (!artifactFile(capability, previousId).isFile) return@synchronized false
            writePropertiesAtomically(pointerFile(capability), Properties().apply {
                setProperty("artifactId", previousId)
                setProperty("version", previousVersion)
                setProperty("quality", previousQuality)
            })
            true
        }

    private fun capabilityDirectory(capability: String) =
        File(root, Base64.getUrlEncoder().withoutPadding().encodeToString(capability.toByteArray(Charsets.UTF_8)))

    private fun pointerFile(capability: String) = File(capabilityDirectory(capability), "current.properties")
    private fun historyFile(capability: String) = File(capabilityDirectory(capability), "previous.properties")
    private fun artifactFile(capability: String, id: String) =
        File(File(capabilityDirectory(capability), "artifacts"), "$id.bin")

    private fun validateCapability(value: String) {
        require(value.isNotBlank() && value.length <= 256)
    }

    private fun required(p: Properties, key: String) =
        p.getProperty(key)?.takeIf { it.isNotBlank() } ?: error("Missing Fabricator pointer field: $key")

    private fun writeDurably(file: File, bytes: ByteArray) {
        val temp = File(file.parentFile, file.name + ".tmp")
        try {
            FileOutputStream(temp).use { out -> out.write(bytes); out.fd.sync() }
            if (!temp.renameTo(file)) error("Cannot atomically publish Fabricator artifact")
        } finally { if (temp.exists()) temp.delete() }
    }

    private fun writePropertiesAtomically(file: File, properties: Properties) {
        val parent = file.parentFile ?: error("Fabricator pointer requires parent directory")
        check(parent.exists() || parent.mkdirs()) { "Cannot create Fabricator pointer directory" }
        val temp = File(parent, file.name + ".tmp")
        val backup = File(parent, file.name + ".previous-tmp")
        try {
            FileOutputStream(temp).use { out -> properties.store(out, "Friday Fabricator pointer"); out.fd.sync() }
            if (file.exists() && !file.renameTo(backup)) error("Cannot preserve prior Fabricator pointer")
            if (!temp.renameTo(file)) {
                if (backup.exists()) backup.renameTo(file)
                error("Cannot promote Fabricator pointer")
            }
            if (backup.exists()) backup.delete()
        } finally {
            if (temp.exists()) temp.delete()
            if (backup.exists() && file.exists()) backup.delete()
        }
    }
}
