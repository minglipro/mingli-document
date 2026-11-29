package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.DocumentTypeReference

/**
 * Java 实体与文档树之间的映射 API。
 *
 * 按方向拆分为 [DocumentMapperSerializeApi] / [DocumentMapperDeserializeApi]，
 * 按形态拆分为 [DocumentMapperTextApi] / [DocumentMapperStreamApi]，
 * 后者继续组合 [DocumentMapperParseApi] / [DocumentMapperFormatApi]。
 */
public interface DocumentMapperApi :
    DocumentMapperSerializeApi,
    DocumentMapperDeserializeApi,
    DocumentMapperTextApi,
    DocumentMapperStreamApi {

    /** 创建绑定目标类型的对象读取器。 */
    public fun <T> readerFor(targetType: Class<T>): DocumentObjectReader<T> = DocumentObjectReader(this, DocumentTypeReference.of(targetType))

    /** 创建绑定目标泛型类型的对象读取器。 */
    public fun <T> readerFor(targetType: DocumentTypeReference<T>): DocumentObjectReader<T> = DocumentObjectReader(this, targetType)

    /** 创建紧凑风格的对象写出器。 */
    public fun writer(): DocumentObjectWriter = DocumentObjectWriter(this, pretty = false)

    /** 创建格式化（pretty）风格的对象写出器。 */
    public fun writerWithDefaultPrettyPrinter(): DocumentObjectWriter = DocumentObjectWriter(this, pretty = true)
}
