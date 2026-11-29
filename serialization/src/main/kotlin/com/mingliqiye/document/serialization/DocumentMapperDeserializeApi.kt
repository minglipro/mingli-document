package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.core.Node

/**
 * 反序列化 API：文档树 -> Java 实体。
 *
 * 文本/字节解析由解析与文本/字节流 API 提供。
 */
public interface DocumentMapperDeserializeApi : DocumentMapperParseApi {

    /** 将文档树反序列化为指定 Java 类型。 */
    public fun <T> fromNode(node: Node, targetType: Class<T>): T

    /** 将文档树反序列化为指定泛型类型。 */
    public fun <T> fromNode(node: Node, targetType: DocumentTypeReference<T>): T

    /** 将文档树转换为指定 Java 类型；等价于 `fromNode`。 */
    public fun <T> treeToValue(node: Node, targetType: Class<T>): T = fromNode(node, targetType)

    /** 将文档树转换为指定泛型类型；等价于 `fromNode`。 */
    public fun <T> treeToValue(node: Node, targetType: DocumentTypeReference<T>): T = fromNode(node, targetType)

    /** 将任意对象转换为指定 Java 类型。 */
    public fun <D> convert(source: Any?, destinationClass: Class<D>): D

    /** 将任意对象转换为指定泛型类型。 */
    public fun <D> convert(source: Any?, destinationType: DocumentTypeReference<D>): D

    /** 将文档树合并到已有对象。 */
    public fun <T> merge(node: Node, target: T): T = merge(node, target, MergePolicy.REPLACE)

    /** 按指定策略将文档树合并到已有对象。 */
    public fun <T> merge(node: Node, target: T, policy: MergePolicy): T

    /** 将覆盖文档合并到已有对象。 */
    public fun <T> updateValue(target: T, overrides: Any?): T

    /** 将任意对象转换为指定 Java 类型；等价于 [convert]。 */
    public fun <D> convertValue(source: Any?, destinationClass: Class<D>): D = convert(source, destinationClass)

    /** 将任意对象转换为指定泛型类型；等价于 [convert]。 */
    public fun <D> convertValue(source: Any?, destinationType: DocumentTypeReference<D>): D = convert(source, destinationType)
}
