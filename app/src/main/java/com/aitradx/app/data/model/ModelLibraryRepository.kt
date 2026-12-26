package com.aitradx.app.data.model

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import com.aitradx.model.GgufHeaderVerifier
import com.aitradx.model.ModelArtifact
import com.aitradx.model.ModelArtifactVerifier
import com.aitradx.model.ModelFormat
import com.aitradx.model.VerifiedFileArtifactStager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class ModelLibraryEntry(
    val displayName: String,
    val format: ModelFormat,
    val sizeBytes: Long,
    val sha256: String,
    val localPath: String,
    val integrityVerified: Boolean
)

/** Imports GGUF files into app-private storage; this is not a native inference backend. */
class ModelLibraryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val libraryDirectory = File(appContext.filesDir, "model-library")
    private val incomingDirectory = File(appContext.cacheDir, "model-import")
    private val stager by lazy { VerifiedFileArtifactStager(libraryDirectory) }

    suspend fun importGguf(uri: Uri): ModelLibraryEntry = withContext(Dispatchers.IO) {
        require(uri.scheme == "content") { "Select a document from the Android file picker" }
        require(libraryDirectory.exists() || libraryDirectory.mkdirs()) { "Cannot create the private model library" }
        require(incomingDirectory.exists() || incomingDirectory.mkdirs()) { "Cannot create the temporary import directory" }

        val displayName = queryDisplayName(uri)
        val temporary = File.createTempFile("model-import-", ".part", incomingDirectory)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var copied = 0L
            val input = appContext.contentResolver.openInputStream(uri)
                ?: error("The selected document cannot be opened")
            input.use { source ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        copied = Math.addExact(copied, count.toLong())
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            require(copied >= 24L && copied == temporary.length()) { "The selected model is empty or incomplete" }
            require(GgufHeaderVerifier.verify(temporary)) {
                "Invalid GGUF fixed header; MLC, LiteRT and other formats are not accepted here"
            }

            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            val artifact = ModelArtifact(
                id = sha256,
                displayName = displayName,
                format = ModelFormat.GGUF,
                localPath = temporary.absolutePath,
                sizeBytes = copied,
                sha256 = sha256
            )
            val staged = stager.stage(artifact)
            persistMetadata(sha256, displayName, copied)
            ModelLibraryEntry(displayName, ModelFormat.GGUF, copied, sha256, staged.localPath, true)
        } finally {
            temporary.delete()
        }
    }

    suspend fun list(): List<ModelLibraryEntry> = withContext(Dispatchers.IO) {
        if (!libraryDirectory.isDirectory) return@withContext emptyList()
        libraryDirectory.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.mapNotNull(::readEntry)
            ?.sortedBy { it.displayName.lowercase() }
            ?.toList()
            .orEmpty()
    }

    private fun queryDisplayName(uri: Uri): String {
        val fromProvider = appContext.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
        val candidate = fromProvider?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()?.take(120)
        return candidate?.takeIf { it.isNotBlank() } ?: "Imported GGUF model"
    }

    private fun persistMetadata(sha256: String, displayName: String, sizeBytes: Long) {
        val atomic = AtomicFile(File(libraryDirectory, "$sha256.json"))
        val payload = JSONObject()
            .put("schemaVersion", 1)
            .put("displayName", displayName)
            .put("format", ModelFormat.GGUF.name)
            .put("sizeBytes", sizeBytes)
            .put("sha256", sha256)
            .toString().toByteArray(Charsets.UTF_8)
        val output = atomic.startWrite()
        try {
            output.write(payload)
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
    }

    private fun readEntry(metadataFile: File): ModelLibraryEntry? = runCatching {
        val json = JSONObject(metadataFile.readText(Charsets.UTF_8))
        require(json.optInt("schemaVersion") == 1)
        val name = json.getString("displayName")
        val size = json.getLong("sizeBytes")
        val sha = json.getString("sha256")
        require(sha.matches(Regex("[a-fA-F0-9]{64}")) && size > 0L)
        val modelFile = File(libraryDirectory, "$sha.gguf")
        val verified = modelFile.isFile && modelFile.length() == size &&
            ModelArtifactVerifier.verify(modelFile, sha) && GgufHeaderVerifier.verify(modelFile)
        ModelLibraryEntry(name, ModelFormat.GGUF, size, sha, modelFile.absolutePath, verified)
    }.getOrNull()
}
