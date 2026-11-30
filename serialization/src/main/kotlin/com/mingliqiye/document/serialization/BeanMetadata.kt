package com.mingliqiye.document.serialization

import com.mingliqiye.document.annotation.DocumentIncludePolicy

/**
 * 预编译的 Bean 元数据。
 *
 * 每个类型只构建一次，序列化与反序列化共用。
 */
internal class BeanMetadata(
    val properties: List<BeanPropertyAccessor>,
    val knownFields: Set<String>,
    val creator: BeanCreatorMetadata?,
    val writerPlans: List<BeanWriterPlan>,
) {

    val readableProperties: List<BeanPropertyAccessor> = properties.filter { it.canRead }

    private val propertiesByName: Map<String, BeanPropertyAccessor> =
        properties.associateBy { it.metadata.documentName }

    /** 按文档字段名查找属性。 */
    fun property(name: String): BeanPropertyAccessor? = propertiesByName[name]
}

/**
 * 预编译的 Bean 写出计划。
 *
 * 属性名、include 策略和自定义 serializer 在首次构建元数据时确定，
 * 写出时不再逐字段查注解与缓存。
 */
internal class BeanWriterPlan(
    val accessor: BeanPropertyAccessor,
    val metadata: DocumentProperty,
    val documentName: String,
    val includePolicy: DocumentIncludePolicy?,
    val serializer: DocumentBaseSerializer<*>?,
    val writeKind: BeanWriteKind,
)

/** 预编译的标量写出方式；`GENERIC` 走完整 `writeValue`。 */
internal enum class BeanWriteKind {
    GENERIC,
    STRING,
    BOOLEAN,
    INT,
    LONG,
    DOUBLE,
}

/**
 * Token 直读路径的预编译属性计划。
 */
internal class BeanTokenPropertyPlan(
    val accessor: BeanPropertyAccessor,
    val rawType: Class<*>,
    val kind: TokenValueKind,
    val elementType: java.lang.reflect.Type? = null,
)

/** Token 标量属性的读取方式。 */
internal enum class TokenValueKind {
    STRING,
    BOOLEAN,
    NUMBER,
    BINARY,
    ENUM,
    COLLECTION,
    BEAN,
}
