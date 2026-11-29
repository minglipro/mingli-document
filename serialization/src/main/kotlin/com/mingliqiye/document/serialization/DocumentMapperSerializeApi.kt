package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.Node

/**
 * 序列化 API：Java 实体 / 树 -> 文档树。
 *
 * 文本/字节输出由格式化与文本/字节流 API 提供。
 */
public interface DocumentMapperSerializeApi : DocumentMapperFormatApi {

    /** 将 Java 对象序列化为文档树。 */
    public fun toNode(value: Any?): Node

    /** 将任意对象转换为文档树；等价于 [toNode]。 */
    public fun valueToTree(value: Any?): Node = toNode(value)
}
