package com.aitradx.model

import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Performs bounded GGUF header validation before a file is staged.
 *
 * This deliberately validates only the fixed header. It does not claim to parse
 * metadata, tensor descriptors, offsets, or tensor payloads; a native backend
 * must still reject malformed or unsupported files during model initialization.
 */
object GgufHeaderVerifier {
    private const val HEADER_BYTES = 24
    private const val MAX_TENSORS = 10_000_000L
    private const val MAX_METADATA_ENTRIES = 1_000_000L

    fun verify(file: File): Boolean {
        if (!file.isFile || !file.canRead() || file.length() < HEADER_BYTES) return false
        return try {
            val header = ByteArray(HEADER_BYTES)
            DataInputStream(FileInputStream(file)).use { it.readFully(header) }
            if (header[0] != 'G'.code.toByte() ||
                header[1] != 'G'.code.toByte() ||
                header[2] != 'U'.code.toByte() ||
                header[3] != 'F'.code.toByte()
            ) return false

            val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            buffer.position(4)
            val version = buffer.int
            val tensorCount = buffer.long
            val metadataCount = buffer.long

            version in 2..3 &&
                tensorCount in 1..MAX_TENSORS &&
                metadataCount in 1..MAX_METADATA_ENTRIES
        } catch (_: Exception) {
            false
        }
    }
}
