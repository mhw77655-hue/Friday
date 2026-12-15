package ai.friday.assistant.model.storage

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ImportedModelVaultPathPolicyTest {
    @Test
    fun acceptsRegularDirectChildOfPrivateVault() {
        val root = Files.createTempDirectory("friday-vault-policy").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val model = File(vault, "model.gguf").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        assertNotNull(ImportedModelVaultPathPolicy.resolve(vault, model, "model.gguf"))
        root.deleteRecursively()
    }

    @Test
    fun rejectsSameNamedFileOutsidePrivateVault() {
        val root = Files.createTempDirectory("friday-vault-outside").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val outside = File(root, "model.gguf").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        assertNull(ImportedModelVaultPathPolicy.resolve(vault, outside, "model.gguf"))
        root.deleteRecursively()
    }

    @Test
    fun rejectsTraversalAndSeparatorBasedRegistryNames() {
        val root = Files.createTempDirectory("friday-vault-traversal").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val model = File(vault, "model.gguf").apply { writeBytes(byteArrayOf(1)) }

        assertNull(ImportedModelVaultPathPolicy.resolve(vault, model, "../model.gguf"))
        assertNull(ImportedModelVaultPathPolicy.resolve(vault, model, "nested/model.gguf"))
        root.deleteRecursively()
    }

    @Test
    fun rejectsSymbolicLinkUsedAsTheVaultRoot() {
        val root = Files.createTempDirectory("friday-vault-root-symlink").toFile()
        val realVault = File(root, "real-vault").apply { mkdirs() }
        val model = File(realVault, "model.gguf").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val linkedVault = File(root, "linked-vault")
        Files.createSymbolicLink(linkedVault.toPath(), realVault.toPath())

        assertNull(ImportedModelVaultPathPolicy.resolve(linkedVault, File(linkedVault, model.name), model.name))
        root.deleteRecursively()
    }

    @Test
    fun rejectsSymbolicLinkEvenWhenItTargetsAFileInsideTheVault() {
        val root = Files.createTempDirectory("friday-vault-symlink").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val target = File(vault, "target.gguf").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val link = File(vault, "model.gguf")
        Files.createSymbolicLink(link.toPath(), target.toPath())

        assertNull(ImportedModelVaultPathPolicy.resolve(vault, link, "model.gguf"))
        root.deleteRecursively()
    }
}
