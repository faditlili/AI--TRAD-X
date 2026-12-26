package com.aitradx.model

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GgufHeaderVerifierTest {
    private fun withFile(block: (File) -> Unit) {
        val file = File.createTempFile("aitradx-gguf", ".gguf")
        try { block(file) } finally { file.delete() }
    }

    @Test fun acceptsStructurallyValidV3AndV2Files() {
        withFile { file ->
            GgufTestFixture.write(file)
            val inspection = GgufHeaderVerifier.inspect(file)
            assertNotNull(inspection)
            assertEquals(3, inspection.version)
            assertEquals(1L, inspection.tensorCount)
            assertEquals(1L, inspection.metadataCount)
            assertEquals(32L, inspection.alignment)
            // 24-byte header + 33-byte metadata + 40-byte tensor descriptor,
            // rounded up to the next 32-byte GGUF alignment boundary.
            assertEquals(128L, inspection.tensorDataOffset)
        }
        withFile { file ->
            GgufTestFixture.write(file, version = 2)
            assertTrue(GgufHeaderVerifier.verify(file))
        }
    }

    @Test fun rejectsWrongMagicAndUnsupportedVersion() {
        withFile { file ->
            GgufTestFixture.write(file, magic = "GGML")
            assertFalse(GgufHeaderVerifier.verify(file))
        }
        withFile { file ->
            GgufTestFixture.write(file, version = 4)
            assertFalse(GgufHeaderVerifier.verify(file))
        }
    }

    @Test fun rejectsEmptyTensorAndMetadataTables() {
        withFile { file ->
            GgufTestFixture.write(file, tensorCount = 0)
            assertFalse(GgufHeaderVerifier.verify(file))
        }
        withFile { file ->
            GgufTestFixture.write(file, metadataCount = 0)
            assertFalse(GgufHeaderVerifier.verify(file))
        }
    }

    @Test fun rejectsTruncatedHeaderAndTensorPayload() {
        withFile { file ->
            GgufTestFixture.write(file)
            file.writeBytes(file.readBytes().copyOf(23))
            assertFalse(GgufHeaderVerifier.verify(file))
        }
        withFile { file ->
            GgufTestFixture.write(file)
            file.writeBytes(file.readBytes().copyOf(150))
            assertFalse(GgufHeaderVerifier.verify(file))
        }
    }

    @Test fun rejectsInvalidAlignmentAndUnsupportedTensorTypes() {
        withFile { file ->
            GgufTestFixture.write(file, alignment = 3)
            assertFalse(GgufHeaderVerifier.verify(file))
        }
        withFile { file ->
            GgufTestFixture.write(file, tensorType = 999)
            assertFalse(GgufHeaderVerifier.verify(file))
        }
    }

    @Test fun rejectsOverlappingTensorPayloads() {
        withFile { file ->
            GgufTestFixture.write(file, tensorCount = 2, tensorOffsets = listOf(0L, 0L))
            assertFalse(GgufHeaderVerifier.verify(file))
        }
    }

    @Test fun rejectsExcessiveMetadataCountWithoutUnboundedAllocation() {
        withFile { file ->
            GgufTestFixture.write(file, metadataCount = 100_001)
            assertFalse(GgufHeaderVerifier.verify(file))
        }
    }
}
