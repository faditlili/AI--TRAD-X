package com.aitradx.model

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Copies verified model bytes into an app-private, caller-owned immutable cache.
 * The directory must be private to this application; do not point it at shared storage.
 */
class VerifiedFileArtifactStager(private val cacheDirectory: File) {
    @Synchronized
    fun stage(artifact: ModelArtifact): ModelArtifact {
        val root = cacheDirectory.canonicalFile
        if (!root.exists()) require(root.mkdirs()) { "cannot create private model cache" }
        require(root.isDirectory && root.canWrite()) { "model cache is not writable" }

        val extension = when (artifact.format) {
            ModelFormat.GGUF -> ".gguf"
            ModelFormat.MLC -> ".mlc"
            ModelFormat.LITERT -> ".tflite"
            ModelFormat.UNKNOWN -> ".bin"
        }
        val target = File(root, artifact.sha256.lowercase() + extension)
        require(target.canonicalFile.parentFile == root) { "invalid model cache target" }

        if (target.exists()) {
            require(!Files.isSymbolicLink(target.toPath())) { "model cache target must not be a symbolic link" }
            require(target.length() == artifact.sizeBytes && ModelArtifactVerifier.verify(target, artifact.sha256)) {
                "existing staged artifact failed integrity verification"
            }
            require(validFormatHeader(target, artifact.format)) { "staged model header is invalid for its declared format" }
            return artifact.copy(localPath = target.absolutePath)
        }

        val source = File(artifact.localPath)
        require(source.isFile && source.canRead()) { "model artifact is not a readable local file" }
        require(source.length() == artifact.sizeBytes) { "model artifact size mismatch" }
        require(validFormatHeader(source, artifact.format)) { "model header is invalid for its declared format" }

        val temporary = File.createTempFile(".aitradx-stage-", ".part", root)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var copied = 0L
            FileInputStream(source).use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied = Math.addExact(copied, count.toLong())
                        require(copied <= artifact.sizeBytes) { "source changed while staging" }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            val copiedHash = digest.digest().joinToString("") { "%02x".format(it) }
            require(copied == artifact.sizeBytes && copiedHash.equals(artifact.sha256, ignoreCase = true)) {
                "model artifact changed or failed checksum during staging"
            }
            require(validFormatHeader(temporary, artifact.format)) { "staged model header is invalid for its declared format" }
            require(temporary.setReadable(true, true)) { "cannot set staged artifact read permission" }
            require(temporary.setWritable(false, false)) { "cannot make staged artifact read-only" }

            try {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } catch (race: java.nio.file.FileAlreadyExistsException) {
                require(target.isFile && target.length() == artifact.sizeBytes &&
                    ModelArtifactVerifier.verify(target, artifact.sha256) &&
                    validFormatHeader(target, artifact.format)) {
                    "concurrent staged artifact failed integrity verification"
                }
            }
            require(!Files.isSymbolicLink(target.toPath()) && target.isFile &&
                target.length() == artifact.sizeBytes && ModelArtifactVerifier.verify(target, artifact.sha256) &&
                validFormatHeader(target, artifact.format)) {
                "staged artifact failed final integrity verification"
            }
            require(target.setReadable(true, true))
            require(target.setWritable(false, false))
            return artifact.copy(localPath = target.absolutePath)
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun validFormatHeader(file: File, format: ModelFormat): Boolean =
        when (format) {
            ModelFormat.GGUF -> GgufHeaderVerifier.verify(file)
            // These formats remain unavailable until dedicated parsers validate their
            // container metadata and payload structure. UNKNOWN is never stageable.
            ModelFormat.MLC, ModelFormat.LITERT, ModelFormat.UNKNOWN -> false
        }
}
