package com.aitradx.model

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GgufHeaderVerifierTest {
    private fun header(
        magic: String = "GGUF",
        version: Int = 3,
        tensors: Long = 32,
        metadata: Long = 12
    ): ByteArray = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        .put(magic.toByteArray(Charsets.US_ASCII))
        .putInt(version)
        .putLong(tensors)
        .putLong(metadata)
        .array()

    private fun withFile(bytes: ByteArray, block: (File) -> Unit) {
        val file = File.createTempFile("aitradx-gguf", ".gguf")
        try {
            file.writeBytes(bytes)
            block(file)
        } finally {
            file.delete()
        }
    }

    @Test fun acceptsSupportedV3Header() = withFile(header()) {
        assertTrue(GgufHeaderVerifier.verify(it))
    }

    @Test fun acceptsSupportedV2Header() = withFile(header(version = 2)) {
        assertTrue(GgufHeaderVerifier.verify(it))
    }

    @Test fun rejectsWrongMagic() = withFile(header(magic = "GGML")) {
        assertFalse(GgufHeaderVerifier.verify(it))
    }

    @Test fun rejectsUnsupportedVersion() = withFile(header(version = 4)) {
        assertFalse(GgufHeaderVerifier.verify(it))
    }

    @Test fun rejectsEmptyOrNegativeTensorCount() {
        withFile(header(tensors = 0)) { assertFalse(GgufHeaderVerifier.verify(it)) }
        withFile(header(tensors = -1)) { assertFalse(GgufHeaderVerifier.verify(it)) }
    }

    @Test fun rejectsExcessiveMetadataCount() = withFile(header(metadata = 1_000_001)) {
        assertFalse(GgufHeaderVerifier.verify(it))
    }

    @Test fun rejectsTruncatedHeader() = withFile(header().copyOf(23)) {
        assertFalse(GgufHeaderVerifier.verify(it))
    }
}
