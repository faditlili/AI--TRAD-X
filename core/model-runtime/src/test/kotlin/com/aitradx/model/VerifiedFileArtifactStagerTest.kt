package com.aitradx.model

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VerifiedFileArtifactStagerTest {
    @Test
    fun stagesValidGgufAndReusesTheContentAddressedEntry() = withFixture { _, cache, artifact ->
        val stager = VerifiedFileArtifactStager(cache)
        val first = stager.stage(artifact)
        val second = stager.stage(artifact)
        assertEquals(first.localPath, second.localPath)
        assertEquals(artifact.sha256 + ".gguf", File(first.localPath).name)
        assertTrue(ModelArtifactVerifier.verify(File(first.localPath), artifact.sha256))
        assertTrue(GgufHeaderVerifier.verify(File(first.localPath)))
        assertFalse(File(first.localPath).canWrite())
        assertEquals(1, cache.listFiles()?.count { it.isFile } ?: 0)
    }

    @Test
    fun rejectsIncorrectExpectedDigestWithoutLeavingStagedFiles() = withFixture { _, cache, artifact ->
        assertFailsWith<IllegalArgumentException> {
            VerifiedFileArtifactStager(cache).stage(artifact.copy(sha256 = "0".repeat(64)))
        }
        assertEquals(0, cache.listFiles()?.size ?: 0)
    }

    @Test
    fun rejectsMalformedContainerWithoutLeavingStagedFiles() = withFixture { source, cache, artifact ->
        source.writeBytes("not-a-gguf-container".toByteArray())
        val malformed = artifact.copy(sizeBytes = source.length(), sha256 = sha256(source))
        assertFailsWith<IllegalArgumentException> { VerifiedFileArtifactStager(cache).stage(malformed) }
        assertEquals(0, cache.listFiles()?.size ?: 0)
    }

    @Test
    fun rejectsTamperedContentAddressedCacheEntry() = withFixture { _, cache, artifact ->
        val staged = VerifiedFileArtifactStager(cache).stage(artifact)
        File(staged.localPath).setWritable(true, true)
        File(staged.localPath).writeBytes("tampered".toByteArray())
        assertFailsWith<IllegalArgumentException> { VerifiedFileArtifactStager(cache).stage(artifact) }
    }

    @Test
    fun removesTemporaryPartFileAfterFailedCopyValidation() = withFixture { source, cache, artifact ->
        GgufTestFixture.write(source)
        source.writeBytes(source.readBytes().also { it[it.lastIndex] = 1 })
        val changed = artifact.copy(sizeBytes = source.length())
        assertFailsWith<IllegalArgumentException> { VerifiedFileArtifactStager(cache).stage(changed) }
        assertTrue(cache.listFiles().orEmpty().none { it.name.endsWith(".part") })
    }

    private fun withFixture(block: (File, File, ModelArtifact) -> Unit) {
        val source = File.createTempFile("aitradx-stager-source", ".gguf")
        val cache = Files.createTempDirectory("aitradx-stager-cache").toFile()
        try {
            GgufTestFixture.write(source)
            val artifact = ModelArtifact(
                id = "stager-fixture",
                displayName = "Stager fixture",
                format = ModelFormat.GGUF,
                localPath = source.absolutePath,
                sizeBytes = source.length(),
                sha256 = sha256(source)
            )
            block(source, cache, artifact)
        } finally {
            source.delete()
            cache.deleteRecursively()
        }
    }

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
}
