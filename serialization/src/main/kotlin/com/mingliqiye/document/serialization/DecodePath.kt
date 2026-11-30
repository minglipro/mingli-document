package com.mingliqiye.document.serialization

/**
 * Token 解码期间复用的懒路径构建器。
 *
 * 用紧凑的分段数组记录路径，只在错误或需要回退 Node 时才生成字符串；
 * 正常情况下每个字段只写一个数组槽，不分配字符串、不复制路径。
 */
internal class DecodePath(private val root: String) {

    private var kinds = ByteArray(8)
    private var fields = arrayOfNulls<String>(8)
    private var indexes = IntArray(8)
    private var literals = arrayOfNulls<String>(8)
    private var size = 0

    fun mark(): Int = size

    fun field(name: String) {
        ensure(size + 1)
        kinds[size] = FIELD
        fields[size] = name
        size++
    }

    fun index(index: Int) {
        ensure(size + 1)
        kinds[size] = INDEX
        indexes[size] = index
        size++
    }

    fun literal(text: String) {
        ensure(size + 1)
        kinds[size] = LITERAL
        literals[size] = text
        size++
    }

    fun truncate(mark: Int) {
        size = mark
    }

    override fun toString(): String {
        if (size == 0) {
            return root
        }
        val builder = StringBuilder(root.length + size * 8)
        builder.append(root)
        for (index in 0 until size) {
            when (kinds[index]) {
                FIELD -> builder.append('.').append(fields[index])
                INDEX -> builder.append('[').append(indexes[index]).append(']')
                else -> builder.append(literals[index])
            }
        }
        return builder.toString()
    }

    private fun ensure(capacity: Int) {
        if (capacity <= kinds.size) {
            return
        }
        var newCapacity = kinds.size * 2
        while (newCapacity < capacity) {
            newCapacity *= 2
        }
        kinds = kinds.copyOf(newCapacity)
        fields = fields.copyOf(newCapacity)
        indexes = indexes.copyOf(newCapacity)
        literals = literals.copyOf(newCapacity)
    }

    private companion object {
        const val FIELD: Byte = 0
        const val INDEX: Byte = 1
        const val LITERAL: Byte = 2
    }
}
