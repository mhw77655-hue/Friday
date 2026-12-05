package ai.friday.assistant.model.storage

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * Resolves registry filenames only to regular, direct children of Friday's
 * private model vault. It rejects traversal, symbolic links and lookalike
 * files outside the vault before a registered model can be verified/activated.
 */
internal object ImportedModelVaultPathPolicy {
    fun resolve(vaultRoot: File, candidate: File, expectedFileName: String): File? {
        if (!expectedFileName.matches(Regex("[A-Za-z0-9._-]+")) ||
            expectedFileName == "." || expectedFileName == ".."
        ) return null

        val rootPath = runCatching { vaultRoot.canonicalFile }.getOrNull() ?: return null
        if (Files.isSymbolicLink(vaultRoot.toPath()) ||
            !Files.isDirectory(rootPath.toPath(), LinkOption.NOFOLLOW_LINKS)
        ) return null

        val candidatePath = candidate.toPath()
        if (Files.isSymbolicLink(candidatePath) ||
            !Files.isRegularFile(candidatePath, LinkOption.NOFOLLOW_LINKS)
        ) return null

        val resolved = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        if (resolved.name != expectedFileName ||
            !resolved.path.startsWith(rootPath.path + File.separator)
        ) return null

        return resolved
    }
}
