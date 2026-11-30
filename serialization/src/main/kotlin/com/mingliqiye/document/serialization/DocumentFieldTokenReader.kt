package com.mingliqiye.document.serialization

/**
 * 支持按字段名直接推进的对象 Token 读取器。
 *
 * 通用映射器在对象字段循环中可跳过 `FIELD_NAME` / `END_OBJECT` 两次状态机推进；
 * 不支持或当前策略不安全时由实现返回 `false`，映射器回退标准路径。
 */
public interface DocumentFieldTokenReader : DocumentTokenReader {

    /**
     * 当前读取器是否支持安全的字段名快速迭代。
     *
     * 例如重复 key 需要特殊处理时返回 `false`。
     */
    public val fastFieldNames: Boolean

    /**
     * 前进到下一个字段名，并消费字段名后的冒号。
     *
     * 当前对象的字段结束后返回 `null`，同时消费对象结束 `}`。
     *
     * @return 字段名；对象结束返回 `null`
     */
    public fun nextFieldName(): String?
}
