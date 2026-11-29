package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.io.File
import java.io.InputStream
import java.io.Reader
import java.nio.file.Path

/**
 * 解析 API：把文本、字节、文件、路径、输入流或字符流解析为 Java 实体。
 */
public interface DocumentMapperParseApi {
    /**
     * 将文本解析为 Java 实体。
     *
     * @param source 格式文本
     * @param targetType 目标类型
     * @return Java 实体
     */
    public fun <T> parse(source: String, targetType: Class<T>): T

    /**
     * 将文本解析为指定泛型类型。
     *
     * @param source 格式文本
     * @param targetType 目标类型引用
     * @return Java 实体
     */
    public fun <T> parse(source: String, targetType: DocumentTypeReference<T>): T

    /**
     * 将字节数组解析为 Java 实体。
     *
     * 只有二进制格式的 Mapper 支持；文本格式默认抛出异常。
     *
     * @param source 二进制内容
     * @param targetType 目标类型
     * @return Java 实体
     */
    public fun <T> parse(source: ByteArray, targetType: Class<T>): T = throw DocumentSerializationException("${this.javaClass.name} does not support binary parsing")

    /**
     * 将字节数组解析为指定泛型类型。
     *
     * @param source 二进制内容
     * @param targetType 目标类型引用
     * @return Java 实体
     */
    public fun <T> parse(source: ByteArray, targetType: DocumentTypeReference<T>): T = throw DocumentSerializationException("${this.javaClass.name} does not support binary parsing")

    /**
     * 从文件解析 Java 实体。
     *
     * 文本格式按 UTF-8 读取，二进制格式按字节读取。
     */
    public fun <T> parse(file: File, targetType: Class<T>): T

    /**
     * 从文件解析指定泛型类型。
     */
    public fun <T> parse(file: File, targetType: DocumentTypeReference<T>): T

    /**
     * 从路径解析 Java 实体。
     */
    public fun <T> parse(path: Path, targetType: Class<T>): T

    /**
     * 从路径解析指定泛型类型。
     */
    public fun <T> parse(path: Path, targetType: DocumentTypeReference<T>): T

    /**
     * 从输入流解析 Java 实体。
     *
     * 文本格式按 UTF-8 解码；调用方负责关闭流。
     */
    public fun <T> parse(input: InputStream, targetType: Class<T>): T

    /**
     * 从输入流解析指定泛型类型。
     */
    public fun <T> parse(input: InputStream, targetType: DocumentTypeReference<T>): T

    /**
     * 从字符流解析 Java 实体。
     *
     * 只支持文本格式；调用方负责关闭 Reader。
     */
    public fun <T> parse(reader: Reader, targetType: Class<T>): T

    /**
     * 从字符流解析指定泛型类型。
     */
    public fun <T> parse(reader: Reader, targetType: DocumentTypeReference<T>): T
}
