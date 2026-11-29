package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.core.NullNode
import java.io.File
import java.io.InputStream
import java.nio.file.Path

/**
 * 字节流 API：面向 ByteArray / InputStream / OutputStream / 文件与路径的树与值便捷方法。
 */
public interface DocumentMapperStreamApi :
    DocumentMapperParseApi,
    DocumentMapperFormatApi {
    /**
     * 将字节数组解析为文档树。
     *
     * 文本格式按配置字符集解码，二进制格式按原始字节读取；顶层文档为 `null` 时返回
     * [NullNode.INSTANCE]。
     *
     * @param source 二进制内容
     * @return 文档树
     */
    public fun readTree(source: ByteArray): Node = parse(source, Any::class.java) as? Node ?: NullNode.INSTANCE

    /**
     * 从文件解析文档树。
     *
     * @param file 输入文件
     * @return 文档树
     */
    public fun readTree(file: File): Node = parse(file, Any::class.java) as? Node ?: NullNode.INSTANCE

    /**
     * 从路径解析文档树。
     *
     * @param path 输入路径
     * @return 文档树
     */
    public fun readTree(path: Path): Node = parse(path, Any::class.java) as? Node ?: NullNode.INSTANCE

    /**
     * 从输入流解析文档树。
     *
     * 调用方负责关闭流。
     *
     * @param input 输入流
     * @return 文档树
     */
    public fun readTree(input: InputStream): Node = parse(input, Any::class.java) as? Node ?: NullNode.INSTANCE

    /**
     * 将文档树写为字节数组。
     *
     * 等价于 `formatBytes(node)`；文本格式按配置字符集编码（JSON 固定 UTF-8），
     * 二进制格式写原始字节。
     *
     * @param node 文档树
     * @return 二进制内容
     */
    public fun writeTreeAsBytes(node: Node): ByteArray = formatBytes(node)

    /**
     * 将字节数组解析为 Java 实体。
     *
     * @param source 二进制内容
     * @param targetType 目标类型
     * @return 目标对象
     */
    public fun <T> readValue(source: ByteArray, targetType: Class<T>): T = parse(source, targetType)

    /**
     * 将字节数组解析为指定泛型类型。
     *
     * @param source 二进制内容
     * @param targetType 目标类型引用
     * @return 目标对象
     */
    public fun <T> readValue(source: ByteArray, targetType: DocumentTypeReference<T>): T = parse(source, targetType)

    /**
     * 从文件解析 Java 实体。
     *
     * @param file 输入文件
     * @param targetType 目标类型
     * @return 目标对象
     */
    public fun <T> readValue(file: File, targetType: Class<T>): T = parse(file, targetType)

    /**
     * 从文件解析指定泛型类型。
     *
     * @param file 输入文件
     * @param targetType 目标类型引用
     * @return 目标对象
     */
    public fun <T> readValue(file: File, targetType: DocumentTypeReference<T>): T = parse(file, targetType)

    /**
     * 从路径解析 Java 实体。
     *
     * @param path 输入路径
     * @param targetType 目标类型
     * @return 目标对象
     */
    public fun <T> readValue(path: Path, targetType: Class<T>): T = parse(path, targetType)

    /**
     * 从路径解析指定泛型类型。
     *
     * @param path 输入路径
     * @param targetType 目标类型引用
     * @return 目标对象
     */
    public fun <T> readValue(path: Path, targetType: DocumentTypeReference<T>): T = parse(path, targetType)

    /**
     * 从输入流解析 Java 实体。
     *
     * 调用方负责关闭流。
     *
     * @param input 输入流
     * @param targetType 目标类型
     * @return 目标对象
     */
    public fun <T> readValue(input: InputStream, targetType: Class<T>): T = parse(input, targetType)

    /**
     * 从输入流解析指定泛型类型。
     *
     * 调用方负责关闭流。
     *
     * @param input 输入流
     * @param targetType 目标类型引用
     * @return 目标对象
     */
    public fun <T> readValue(input: InputStream, targetType: DocumentTypeReference<T>): T = parse(input, targetType)

    /**
     * 将任意对象写为字节数组。
     *
     * 等价于 [formatBytes]。
     *
     * @param value 任意实体、集合、Map 或 Node
     * @return 二进制内容
     */
    public fun writeValueAsBytes(value: Any?): ByteArray = formatBytes(value)
}
