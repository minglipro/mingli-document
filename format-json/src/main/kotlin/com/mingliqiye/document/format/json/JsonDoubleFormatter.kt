package com.mingliqiye.document.format.json

import java.util.concurrent.ConcurrentHashMap

/**
 * JSON 浮点数文本格式化。
 *
 * 使用 JDK 自带的 `Double.toString` 生成可往返的最短十进制表示，避免依赖
 * 第三方库的内部包；非有限值由写出器在调用前拒绝。
 *
 * 对重复出现的浮点值做有界缓存，避免反复进入 `FloatingDecimal`；
 * 缓存上限固定，不会随着输入无限增长。
 */
internal object JsonDoubleFormatter {

    private const val MAX_CACHE_SIZE = 4096

    private val cache = ConcurrentHashMap<Double, String>(MAX_CACHE_SIZE)

    fun format(value: Double): String {
        val cached = cache[value]
        if (cached != null) {
            return cached
        }
        val text = java.lang.Double.toString(value)
        if (cache.size < MAX_CACHE_SIZE) {
            cache.putIfAbsent(value, text)
        }
        return text
    }
}
