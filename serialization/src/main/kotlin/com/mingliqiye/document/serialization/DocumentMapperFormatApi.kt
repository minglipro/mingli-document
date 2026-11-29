package com.mingliqiye.document.serialization

import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.io.File
import java.io.OutputStream
import java.io.Writer
import java.nio.file.Path

/**
 * 格式化 API：把 Java 实体格式化为文本、字节、文件、路径、输出流或字符流。
 */
public interface DocumentMapperFormatApi {
    /**
     * 将 Java 实体序列化为文本。
     *
     * @param value Java 实体
     * @return 格式文本
     */
    public fun format(value: Any?): String

    /**
     * 将 Java 实体序列化为字节数组。
     *
     * 只有二进制格式的 Mapper 支持；文本格式默认抛出异常。
     *
     * @param value Java 实体
     * @return 二进制内容
     */
    public fun formatBytes(value: Any?): ByteArray = throw DocumentSerializationException("${this.javaClass.name} does not support binary writing")

    /**
     * 将 Java 实体序列化为格式化文本。
     *
     * @param value Java 实体
     * @return 格式化文本
     */
    public fun formatPretty(value: Any?): String

    /**
     * 将 Java 实体以格式化形式写入文件。
     */
    public fun formatPretty(value: Any?, file: File) {
        file.writeBytes(formatPretty(value).toByteArray(Charsets.UTF_8))
    }

    /**
     * 将 Java 实体以格式化形式写入路径。
     */
    public fun formatPretty(value: Any?, path: Path) {
        java.nio.file.Files.write(path, formatPretty(value).toByteArray(Charsets.UTF_8))
    }

    /**
     * 将 Java 实体以格式化形式写入输出流。
     *
     * 调用方负责关闭流；本方法只 flush。
     */
    public fun formatPretty(value: Any?, output: OutputStream) {
        output.write(formatPretty(value).toByteArray(Charsets.UTF_8))
        output.flush()
    }

    /**
     * 将 Java 实体以格式化形式写入字符流。
     *
     * 只支持文本格式；调用方负责关闭 Writer。
     */
    public fun formatPretty(value: Any?, writer: Writer) {
        writer.write(formatPretty(value))
        writer.flush()
    }

    /**
     * 将 Java 实体写入文件。
     */
    public fun format(value: Any?, file: File)

    /**
     * 将 Java 实体写入路径。
     */
    public fun format(value: Any?, path: Path)

    /**
     * 将 Java 实体写入输出流。
     *
     * 调用方负责关闭流；本方法只 flush。
     */
    public fun format(value: Any?, output: OutputStream)

    /**
     * 将 Java 实体写入字符流。
     *
     * 只支持文本格式；调用方负责关闭 Writer。
     */
    public fun format(value: Any?, writer: Writer)
}
