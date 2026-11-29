package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.core.NullNode
import java.io.Reader

/**
 * 文本 API：面向 String / Reader / Writer 的树与值便捷方法。
 */
public interface DocumentMapperTextApi :
    DocumentMapperParseApi,
    DocumentMapperFormatApi {
    /**
     * 将文本解析为文档树。
     *
     * 读取行为（格式语法、注释、重复 key、Node 限制等）与 Mapper 的 `parse` 完全一致；
     * 顶层文档为 `null` 时返回 [NullNode.INSTANCE]，而不是 `null`。
     *
     * @param source 格式文本
     * @return 文档树；文本内容为 `null` 时返回 `NullNode`
     */
    public fun readTree(source: String): Node = parse(source, Any::class.java) as? Node ?: NullNode.INSTANCE

    /**
     * 从字符流解析文档树。
     *
     * 只支持文本格式；调用方负责关闭 Reader。
     *
     * @param reader 字符输入流
     * @return 文档树
     */
    public fun readTree(reader: Reader): Node = parse(reader, Any::class.java) as? Node ?: NullNode.INSTANCE

    /**
     * 将文档树写为文本。
     *
     * 等价于 `format(node)`；`Node` 作为值直接写出，不当成 Bean 展开。
     *
     * @param node 文档树
     * @return 格式文本
     */
    public fun writeTree(node: Node): String = format(node)

    /**
     * 将文本解析为 Java 实体。
     *
     * 等价于 `parse(source, targetType)`。
     *
     * @param source 格式文本
     * @param targetType 目标类型
     * @return 目标对象
     */
    public fun <T> readValue(source: String, targetType: Class<T>): T = parse(source, targetType)

    /**
     * 将文本解析为指定泛型类型。
     *
     * @param source 格式文本
     * @param targetType 目标类型引用
     * @return 目标对象
     */
    public fun <T> readValue(source: String, targetType: DocumentTypeReference<T>): T = parse(source, targetType)

    /**
     * 从字符流解析 Java 实体。
     *
     * 只支持文本格式；调用方负责关闭 Reader。
     *
     * @param reader 字符输入流
     * @param targetType 目标类型
     * @return 目标对象
     */
    public fun <T> readValue(reader: Reader, targetType: Class<T>): T = parse(reader, targetType)

    /**
     * 从字符流解析指定泛型类型。
     *
     * 只支持文本格式；调用方负责关闭 Reader。
     *
     * @param reader 字符输入流
     * @param targetType 目标类型引用
     * @return 目标对象
     */
    public fun <T> readValue(reader: Reader, targetType: DocumentTypeReference<T>): T = parse(reader, targetType)

    /**
     * 将任意对象写为文本。
     *
     * 等价于 [format]。
     *
     * @param value 任意实体、集合、Map 或 Node
     * @return 格式文本
     */
    public fun writeValueAsString(value: Any?): String = format(value)
}
