package com.mingliqiye.document.contract

/**
 * 枚举值提供接口。
 *
 * 枚举实现该接口后，文档序列化会写入 [getEnumValue] 返回的值，而不是枚举常量名；
 * 反序列化时按同一值匹配枚举常量。
 *
 * ```kotlin
 * enum class Status(val code: String) : DocumentEnum<String> {
 *     ACTIVE("active"),
 *     DISABLED("disabled");
 *
 *     override fun getEnumValue(): String = code
 * }
 * ```
 *
 * @param T 枚举对外的值类型
 */
public interface DocumentEnum<T> {

    /**
     * 返回该枚举常量在文档中使用的值。
     */
    public fun getEnumValue(): T
}
