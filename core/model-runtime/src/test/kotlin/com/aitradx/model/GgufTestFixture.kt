package com.aitradx.model

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal object GgufTestFixture {
    fun write(
        file: File,
        version: Int = 3,
        magic: String = "GGUF",
        tensorCount: Long = 1L,
        metadataCount: Long = 1L,
        alignment: Long = 32L,
        tensorOffsets: List<Long> = listOf(0L),
        tensorType: Long = 0L,
        dimensions: List<Long> = listOf(32L),
        payloadBytes: Int = 128
    ): File {
        val bytes = ByteArrayOutputStream()
        val output = DataOutputStream(bytes)
        fun u32(value: Long) {
            output.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value.toInt()).array())
        }
        fun u64(value: Long) {
            output.write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(value).array())
        }
        fun string(value: String) {
            val encoded = value.toByteArray(Charsets.UTF_8)
            u64(encoded.size.toLong())
            output.write(encoded)
        }
        output.write(magic.toByteArray(Charsets.US_ASCII))
        u32(version.toLong())
        u64(tensorCount)
        u64(metadataCount)
        if (metadataCount > 0) {
            string("general.alignment")
            u32(4L)
            u32(alignment)
        }
        repeat(tensorOffsets.size) { index ->
            string("weight-$index")
            u32(dimensions.size.toLong())
            dimensions.forEach(::u64)
            u32(tensorType)
            u64(tensorOffsets[index])
        }
        while (bytes.size() % alignment.toInt().coerceAtLeast(1) != 0) output.writeByte(0)
        repeat(payloadBytes) { output.writeByte(0) }
        file.writeBytes(bytes.toByteArray())
        return file
    }
}
