package com.aitradx.model

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.HashSet

/** Bounded structural validation of GGUF v2/v3 metadata and tensor payload ranges. */
data class GgufInspection(
    val version: Int,
    val tensorCount: Long,
    val metadataCount: Long,
    val alignment: Long,
    val tensorDataOffset: Long,
    val fileSize: Long,
    val architecture: String? = null,
    val layerCount: Long? = null,
    val embeddingLength: Long? = null,
    val attentionHeadCount: Long? = null,
    val keyValueHeadCount: Long? = null,
    val contextLength: Long? = null,
    val keyLength: Long? = null,
    val valueLength: Long? = null
)

object GgufHeaderVerifier {
    private const val MAX_TENSORS = 250_000L
    private const val MAX_METADATA_ENTRIES = 100_000L
    private const val MAX_STRING_BYTES = 1_048_576L
    private const val MAX_ARRAY_ELEMENTS = 1_000_000L
    private const val MAX_ALIGNMENT = 4096L
    private const val MAX_METADATA_SECTION_BYTES = 64L * 1024 * 1024
    private const val MAX_TENSOR_DESCRIPTOR_BYTES = 64L * 1024 * 1024

    private data class TensorRange(val start: Long, val end: Long)
    private val tensorTypes = mapOf(
        0L to (1L to 4L), 1L to (1L to 2L), 2L to (32L to 18L), 3L to (32L to 20L),
        6L to (32L to 22L), 7L to (32L to 24L), 8L to (32L to 34L), 9L to (32L to 40L),
        10L to (256L to 84L), 11L to (256L to 110L), 12L to (256L to 144L),
        13L to (256L to 176L), 14L to (256L to 210L), 15L to (256L to 292L),
        16L to (256L to 66L), 17L to (256L to 74L), 18L to (256L to 98L),
        19L to (256L to 50L), 20L to (32L to 18L), 21L to (256L to 110L),
        22L to (256L to 82L), 23L to (256L to 136L), 24L to (1L to 1L),
        25L to (1L to 2L), 26L to (1L to 4L), 27L to (1L to 8L),
        28L to (1L to 8L), 29L to (256L to 56L), 30L to (1L to 2L)
    )

    fun verify(file: File): Boolean = inspect(file) != null

    fun inspect(file: File): GgufInspection? {
        if (!file.isFile || !file.canRead() || file.length() < 24L) return null
        return try {
            RandomAccessFile(file, "r").use { input ->
                val fileSize = input.length()
                val magic = ByteArray(4)
                input.readFully(magic)
                require(magic.contentEquals(byteArrayOf(71, 71, 85, 70)))
                val version = readU32(input).toInt()
                require(version == 2 || version == 3)
                val tensorCount = readU64(input)
                val metadataCount = readU64(input)
                require(tensorCount in 1..MAX_TENSORS)
                require(metadataCount in 1..MAX_METADATA_ENTRIES)

                var alignment = 32L
                val metadataStart = input.filePointer
                val metadataKeys = HashSet<String>()
                var architecture: String? = null
                val numericMetadata = HashMap<String, Long>()
                var keyLength: Long? = null
                var valueLength: Long? = null
                repeat(metadataCount.toInt()) {
                    val key = readString(input, fileSize, 4096L)
                    require(key.isNotBlank() && metadataKeys.add(key)) { "empty or duplicate GGUF metadata key" }
                    val type = readU32(input)
                    when {
                        key == "general.alignment" -> {
                            require(type == 4L) { "GGUF alignment must be UINT32" }
                            alignment = readU32(input)
                            require(alignment in 1..MAX_ALIGNMENT && alignment and (alignment - 1) == 0L)
                        }
                        key == "general.architecture" -> {
                            require(type == 8L) { "GGUF architecture must be a string" }
                            architecture = readString(input, fileSize, 256L)
                            require(!architecture.isNullOrBlank())
                        }
                        key.endsWith(".block_count") || key.endsWith(".embedding_length") ||
                            key.endsWith(".attention.head_count") || key.endsWith(".attention.head_count_kv") ||
                            key.endsWith(".context_length") ->
                            numericMetadata[key] = readPositiveIntegerMetadata(input, type, fileSize)
                        key.endsWith(".attention.key_length") ->
                            keyLength = readPositiveIntegerMetadata(input, type, fileSize)
                        key.endsWith(".attention.value_length") ->
                            valueLength = readPositiveIntegerMetadata(input, type, fileSize)
                        else -> skipValue(input, type, fileSize, 0)
                    }
                    require(input.filePointer - metadataStart <= MAX_METADATA_SECTION_BYTES) {
                        "GGUF metadata section exceeds validation budget"
                    }
                }

                val tensorDescriptorStart = input.filePointer
                val ranges = ArrayList<TensorRange>(tensorCount.toInt())
                val tensorNames = HashSet<String>()
                repeat(tensorCount.toInt()) {
                    val name = readString(input, fileSize, 4096L)
                    require(name.isNotBlank() && tensorNames.add(name)) { "empty or duplicate GGUF tensor name" }
                    val dimensions = readU32(input)
                    require(dimensions in 1L..4L)
                    var elements = 1L
                    repeat(dimensions.toInt()) {
                        val dimension = readU64(input)
                        require(dimension > 0L)
                        elements = Math.multiplyExact(elements, dimension)
                    }
                    val type = readU32(input)
                    val block = tensorTypes[type] ?: error("unsupported GGML tensor type: $type")
                    require(elements % block.first == 0L) { "tensor element count is not block aligned" }
                    val bytes = Math.multiplyExact(elements / block.first, block.second)
                    val offset = readU64(input)
                    require(offset % alignment == 0L) { "tensor offset is not GGUF-aligned" }
                    ranges += TensorRange(offset, Math.addExact(offset, bytes))
                    require(input.filePointer - tensorDescriptorStart <= MAX_TENSOR_DESCRIPTOR_BYTES) {
                        "GGUF tensor descriptor section exceeds validation budget"
                    }
                }

                val dataOffset = align(input.filePointer, alignment)
                require(dataOffset <= fileSize) { "GGUF tensor data section is truncated" }
                val sorted = ranges.sortedBy { it.start }
                var previousEnd = 0L
                sorted.forEach { range ->
                    require(range.start >= previousEnd) { "overlapping GGUF tensor ranges" }
                    val absoluteEnd = Math.addExact(dataOffset, range.end)
                    require(Math.addExact(dataOffset, range.start) < fileSize && absoluteEnd <= fileSize) {
                        "GGUF tensor payload exceeds file bounds"
                    }
                    previousEnd = range.end
                }
                val arch = architecture
                GgufInspection(
                    version, tensorCount, metadataCount, alignment, dataOffset, fileSize,
                    architecture = arch,
                    layerCount = arch?.let { numericMetadata["$it.block_count"] },
                    embeddingLength = arch?.let { numericMetadata["$it.embedding_length"] },
                    attentionHeadCount = arch?.let { numericMetadata["$it.attention.head_count"] },
                    keyValueHeadCount = arch?.let { numericMetadata["$it.attention.head_count_kv"] },
                    contextLength = arch?.let { numericMetadata["$it.context_length"] },
                    keyLength = keyLength,
                    valueLength = valueLength
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun skipValue(input: RandomAccessFile, type: Long, fileSize: Long, depth: Int) {
        require(depth <= 1) { "nested GGUF arrays are not supported" }
        when (type) {
            0L, 1L -> skip(input, 1L, fileSize)
            7L -> {
                require(input.filePointer < fileSize)
                val value = input.readUnsignedByte()
                require(value == 0 || value == 1) { "invalid GGUF boolean" }
            }
            2L, 3L -> skip(input, 2L, fileSize)
            4L, 5L, 6L -> skip(input, 4L, fileSize)
            10L, 11L, 12L -> skip(input, 8L, fileSize)
            8L -> readString(input, fileSize, MAX_STRING_BYTES)
            9L -> {
                val elementType = readU32(input)
                require(elementType != 9L) { "nested GGUF arrays are unsupported" }
                val count = readU64(input)
                require(count <= MAX_ARRAY_ELEMENTS)
                repeat(count.toInt()) { skipValue(input, elementType, fileSize, depth + 1) }
            }
            else -> error("unknown GGUF metadata value type: $type")
        }
    }

    private fun readPositiveIntegerMetadata(input: RandomAccessFile, type: Long, fileSize: Long): Long {
        val value = when (type) {
            0L -> input.readUnsignedByte().toLong()
            1L -> input.readByte().toLong()
            2L -> java.lang.Short.reverseBytes(input.readShort()).toLong() and 0xffffL
            3L -> java.lang.Short.reverseBytes(input.readShort()).toLong()
            4L -> readU32(input)
            5L -> Integer.reverseBytes(input.readInt()).toLong()
            10L -> readU64(input)
            11L -> java.lang.Long.reverseBytes(input.readLong())
            else -> {
                skipValue(input, type, fileSize, 0)
                error("GGUF model dimension metadata must be an integer")
            }
        }
        require(value > 0L) { "GGUF model dimensions must be positive" }
        return value
    }

    private fun readString(input: RandomAccessFile, fileSize: Long, maxBytes: Long): String {
        val length = readU64(input)
        require(length <= maxBytes && length <= fileSize - input.filePointer)
        val bytes = ByteArray(length.toInt())
        input.readFully(bytes)
        return StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    }

    private fun readU32(input: RandomAccessFile): Long =
        Integer.toUnsignedLong(Integer.reverseBytes(input.readInt()))

    private fun readU64(input: RandomAccessFile): Long {
        val value = java.lang.Long.reverseBytes(input.readLong())
        require(value >= 0L) { "GGUF unsigned integer exceeds supported file range" }
        return value
    }

    private fun skip(input: RandomAccessFile, bytes: Long, fileSize: Long) {
        require(bytes >= 0L && input.filePointer <= fileSize - bytes) { "truncated GGUF metadata" }
        input.seek(input.filePointer + bytes)
    }

    private fun align(value: Long, alignment: Long): Long =
        Math.multiplyExact(Math.addExact(value, alignment - 1L) / alignment, alignment)
}
