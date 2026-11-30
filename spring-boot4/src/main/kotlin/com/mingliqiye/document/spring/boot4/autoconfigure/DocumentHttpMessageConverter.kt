package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.serialization.DocumentMapperApi
import org.springframework.http.HttpInputMessage
import org.springframework.http.HttpOutputMessage
import org.springframework.http.MediaType
import org.springframework.http.converter.AbstractGenericHttpMessageConverter
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.http.converter.HttpMessageNotWritableException
import java.lang.reflect.Type

/**
 * 基于 [com.mingliqiye.document.serialization.DocumentMapperApi] 的通用 Spring `HttpMessageConverter`。
 *
 * JSON/XML 各自通过构造器传入对应 Mapper 与媒体类型；实现
 * `AbstractGenericHttpMessageConverter`，支持泛型目标类型。
 *
 * @param mapper 文档 Mapper
 * @param mediaTypes 支持的媒体类型
 */
public class DocumentHttpMessageConverter(
    private val mapper: DocumentMapperApi,
    vararg mediaTypes: MediaType,
) : AbstractGenericHttpMessageConverter<Any>(*mediaTypes) {

    /**
     * 是否支持目标类型。
     *
     * 不支持 `ByteArray`，其余类型交给 Mapper 处理。
     */
    override fun supports(clazz: Class<*>): Boolean = clazz != ByteArray::class.java

    /**
     * 按 Class 读取请求体。
     */
    override fun readInternal(clazz: Class<*>, inputMessage: HttpInputMessage): Any = read(clazz, clazz, inputMessage)

    /**
     * 按实际 Type 写出响应体。
     */
    override fun writeInternal(value: Any, type: Type?, outputMessage: HttpOutputMessage) {
        try {
            outputMessage.body.write(mapper.formatBytes(value))
        } catch (e: Exception) {
            throw HttpMessageNotWritableException("Cannot write document: ${e.message}", e)
        }
    }

    /**
     * 按完整 [Type] 读取请求体，支持泛型。
     */
    override fun read(type: Type, contextClass: Class<*>?, inputMessage: HttpInputMessage): Any = try {
        mapper.parse<Any>(inputMessage.body.readBytes(), DocumentTypeReference.of<Any>(type))
    } catch (e: Exception) {
        throw HttpMessageNotReadableException("Cannot read document: ${e.message}", e, inputMessage)
    }

    /**
     * 无 Type 信息时的写出入口。
     */
    override fun writeInternal(value: Any, outputMessage: HttpOutputMessage) {
        writeInternal(value, value.javaClass, outputMessage)
    }
}
