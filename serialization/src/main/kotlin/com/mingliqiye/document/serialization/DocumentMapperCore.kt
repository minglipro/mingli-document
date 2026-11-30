package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.beans.PropertyDescriptor
import java.io.OutputStream
import java.lang.reflect.Constructor
import java.lang.reflect.Type
import java.util.IdentityHashMap
import java.util.concurrent.ConcurrentHashMap

internal const val MAX_SERIALIZATION_DEPTH = 128

/**
 * [DocumentMapper] 的实现基类：持有构造参数、缓存、protected hooks、根校验与跨层桥接入口。
 *
 * [DocumentMapper] 直接继承本类并实现 [DocumentMapperApi]，公开 API 的实现集中在
 * `DocumentMapper.kt`；为避免单文件过大，节点/Bean 编解码引擎按职责拆分到同包的
 * internal 文件（均为 `internal fun DocumentMapperCore.xxx(...)` 顶层扩展，调用方以
 * 隐式 receiver 使用）：
 * - `DocumentMapperBeanMetadata.kt`：属性/Bean/构造器/Builder 元数据与缓存
 * - `DocumentMapperSerializationEngine.kt`：Node 序列化与多态/包含策略
 * - `DocumentMapperDeserializationEngine.kt`：Node 反序列化与构造注入/缺失字段
 * - `DocumentMapperValueReader.kt`：DocumentValueReader 流式读取路径
 * - `DocumentMapperTokenReader.kt`：DocumentTokenReader Token 读取路径
 * - `DocumentMapperStreamWriter.kt`：DocumentValueWriter 流式写出路径
 * - `DocumentMapperMergeEngine.kt`：merge 合并细节
 * - `DocumentMapperConversionSupport.kt`：类型/Converter/集合/枚举/实例化工具
 *
 * 本类实现聚合接口 [DocumentMapperApi]，使 [DocumentMapper] 的公开 API 实现可以在
 * 本类作用域内调用引擎方法。
 */

public abstract class DocumentMapperCore internal constructor(
    components: DocumentMapperComponents,
) : DocumentMapperApi {

    /** 格式名称，例如 json、yaml。 */
    public val formatName: String = components.formatName

    internal val parseText: (String) -> Node = components.parseText

    internal val writeText: (Node, Boolean) -> String = components.writeText

    internal val serializers: Map<Class<*>, DocumentBaseSerializer<*>> = components.serializers

    internal val deserializers: Map<Class<*>, DocumentBaseDeserializer<*>> = components.deserializers

    internal val objectInstantiator: ObjectInstantiator? = components.objectInstantiator

    internal val propertyMetadataResolver: PropertyMetadataResolver? = components.propertyMetadataResolver

    internal val mapperConfiguration: DocumentMapperConfig = components.config

    internal val parseBytes: ((ByteArray) -> Node)? = components.parseBytes

    internal val writeBytes: ((Node, Boolean) -> ByteArray)? = components.writeBytes

    /** 该 Mapper 是否使用文本文件/流的 UTF-8 语义；二进制 Mapper 覆盖为 false。 */
    protected open val usesTextFormat: Boolean = true

    /**
     * 当前 Mapper 的默认写出是否使用 pretty 格式。
     */
    protected open fun prettyOutputEnabled(): Boolean = false

    /**
     * 创建直接写入输出流的 Token 写出器。
     *
     * 返回 `null` 时回退到先构造完整 String/ByteArray 再写出。
     *
     * @param output 目标输出流；调用方负责关闭
     * @param pretty 是否 pretty 输出
     * @return 流式 Token 写出器或 `null`
     */
    protected open fun createStreamingTokenWriter(output: OutputStream, pretty: Boolean): DocumentTokenWriter? = null

    internal val propertyCache = ConcurrentHashMap<Class<*>, List<PropertyDescriptor>>()

    internal val constructorCache = ConcurrentHashMap<Class<*>, Constructor<*>>()

    internal val beanCreatorCache = ConcurrentHashMap<Class<*>, Any>()

    internal val beanConstructionCache = ConcurrentHashMap<Class<*>, Boolean>()

    internal val noBeanCreator = Any()

    internal val beanBuilderCache = ConcurrentHashMap<Class<*>, Any>()

    internal val beanBuilderForCache = ConcurrentHashMap<Class<*>, Any>()

    internal val noBeanBuilder = Any()

    internal val noArgConstructorCache = ConcurrentHashMap<Class<*>, Boolean>()

    internal val documentPropertyCache = ConcurrentHashMap<Class<*>, ConcurrentHashMap<String, DocumentProperty>>()

    internal val beanMetadataCache = ConcurrentHashMap<Class<*>, BeanMetadata>()

    @Volatile
    internal var recentBeanMetadataType: Class<*>? = null

    @Volatile
    internal var recentBeanMetadata: BeanMetadata? = null

    @Volatile
    internal var secondBeanMetadataType: Class<*>? = null

    @Volatile
    internal var secondBeanMetadata: BeanMetadata? = null

    internal val hasSerializers = serializers.isNotEmpty()

    internal val hasDeserializers = deserializers.isNotEmpty()

    internal val converterCache = ConcurrentHashMap<Class<*>, Any>()

    internal val propertyConverterCache = ConcurrentHashMap<DocumentProperty, Any>()

    internal val propertySerializerCache = ConcurrentHashMap<DocumentProperty, Any>()

    internal val propertyDeserializerCache = ConcurrentHashMap<DocumentProperty, Any>()

    internal val classIncludePolicyCache = ConcurrentHashMap<Class<*>, Any>()

    internal val tokenPropertyPlanCache = ConcurrentHashMap<Class<*>, Map<BeanPropertyAccessor, BeanTokenPropertyPlan>>()

    internal val noConverter = Any()

    /**
     * 当前线程是否已处于一次带校验的根操作内。
     *
     * 生成式编解码器、值类转换器等内部实现会回调公开的 [toNode]/[fromNode]；
     * 这些嵌套调用不应再次触发 Bean 校验，由该标记保证每次根操作只校验一次。
     */
    private val beanValidationScope: ThreadLocal<Boolean> = ThreadLocal()

    /**
     * 序列化根入口：先校验根对象，再在“已校验”作用域内执行序列化。
     */
    protected fun <T> validatingSerializationRoot(value: Any?, block: () -> T): T {
        if (!beanValidationEnabled()) {
            return block()
        }
        validateRootBean(value)
        beanValidationScope.set(java.lang.Boolean.TRUE)
        try {
            return block()
        } finally {
            beanValidationScope.remove()
        }
    }

    /**
     * 反序列化根出口：在“已校验”作用域内完成反序列化，最后校验结果对象。
     */
    protected fun <T> validatingDeserializationRoot(block: () -> T): T {
        if (!beanValidationEnabled()) {
            return block()
        }
        beanValidationScope.set(java.lang.Boolean.TRUE)
        try {
            val result = block()
            validateRootBean(result)
            return result
        } finally {
            beanValidationScope.remove()
        }
    }

    /** 是否需要在当前调用层执行根对象校验；嵌套调用返回 `false`。 */
    private fun beanValidationEnabled(): Boolean = mapperConfiguration.beanValidator != null && beanValidationScope.get() == null

    /**
     * 调用配置的校验器校验根对象。
     *
     * 校验器直接抛出的 [DocumentSerializationException] 原样传播；其他异常包装为
     * [DocumentSerializationException] 并通过 cause 保留原始异常。
     */
    private fun validateRootBean(value: Any?) {
        val validator = mapperConfiguration.beanValidator ?: return
        if (value == null) {
            return
        }
        try {
            validator.validate(value)
        } catch (e: DocumentSerializationException) {
            throw e
        } catch (e: Exception) {
            throw DocumentSerializationException("Bean validation failed for ${value.javaClass.name}", e)
        }
    }

    /**
     * 按当前配置校验 Node 树深度/节点数；供文本格式 Token 路径使用。
     */
    protected fun validateNodeLimits(node: Node) {
        NodeLimits.validate(node, mapperConfiguration.maxNodeDepth, mapperConfiguration.maxNodeCount, mapperConfiguration.maxStringLength)
    }

    /**
     * 为文本格式创建 Token Reader。
     *
     * 返回 `null` 时回退到 Node 解析函数。
     *
     * @param source 文本内容
     * @return Token Reader 或 `null`
     */
    protected open fun createTextTokenReader(source: String): DocumentTokenReader? = null

    /**
     * 为二进制格式创建 Token Reader。
     *
     * 返回 `null` 时回退到 Node 解析函数。
     *
     * @param source 二进制内容
     * @return Token Reader 或 `null`
     */
    protected open fun createTokenReader(source: ByteArray): DocumentTokenReader? = null

    protected fun checkInputSize(size: Long) {
        val limit = mapperConfiguration.maxInputSize
        if (limit > 0 && size > limit) {
            throw DocumentSerializationException("Input size $size exceeds maxInputSize $limit")
        }
    }

    /**
     * 直接从流式读取器反序列化实体，不构建完整文档树。
     *
     * @param reader 格式读取器
     * @param targetType 目标类型
     * @return 实体
     * @throws DocumentSerializationException 反序列化失败或根对象校验失败时抛出
     */
    public fun <T> readFrom(reader: DocumentValueReader, targetType: DocumentTypeReference<T>): T {
        @Suppress("UNCHECKED_CAST")
        return validatingDeserializationRoot {
            readValue(reader, targetType.type, null, "$")
        } as T
    }

    internal fun readValueForInstantiator(
        reader: DocumentValueReader,
        targetType: Type,
        property: DocumentProperty?,
        path: String,
    ): Any? = readValue(reader, targetType, property, path)

    internal fun readTokenValueForInstantiator(
        reader: DocumentTokenReader,
        targetType: Type,
        property: DocumentProperty?,
        path: DecodePath,
    ): Any? = readTokenValue(reader, targetType, property, path)

    /**
     * 从 Token 流反序列化为指定类型。
     *
     * @param reader Token 读取器
     * @param targetType 目标类型
     * @return Java 实体
     */
    public fun <T> fromTokens(reader: DocumentTokenReader, targetType: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return fromTokens(reader, targetType as Type) as T
    }

    /**
     * 从 Token 流反序列化为指定泛型类型。
     *
     * @param reader Token 读取器
     * @param targetType 目标类型引用
     * @return Java 实体
     */
    public fun <T> fromTokens(reader: DocumentTokenReader, targetType: DocumentTypeReference<T>): T {
        @Suppress("UNCHECKED_CAST")
        return fromTokens(reader, targetType.type) as T
    }

    /**
     * 从 Token 流反序列化为指定 [Type]。
     *
     * @param reader Token 读取器
     * @param targetType 目标类型
     * @return Java 实体
     * @throws DocumentSerializationException 反序列化失败或根对象校验失败时抛出
     */
    public fun fromTokens(reader: DocumentTokenReader, targetType: Type): Any? = validatingDeserializationRoot {
        reader.nextToken() ?: throw DocumentSerializationException("Empty token stream")
        val result = readTokenValue(reader, targetType, null, DecodePath("$"))
        if (reader.nextToken() != null) {
            throw DocumentSerializationException("Unexpected trailing token content")
        }
        result
    }

    /**
     * 直接写出实体，不构建完整文档树。
     *
     * 流式路径不支持对象身份引用：即使配置了
     * [DocumentMapperConfig.writeReferences]，本方法仍按原有行为直接展开每个对象，
     * 循环引用继续抛出 [DocumentSerializationException]。需要 `$ref` 写出时使用
     * [toNode] 路径。
     *
     * @param value 任意实体、集合、Map 或 [Node]
     * @param writer 格式写出器
     * @throws DocumentSerializationException 序列化失败或配置了
     * [DocumentMapperConfig.beanValidator] 且根对象校验失败时抛出
     */
    public fun writeTo(value: Any?, writer: DocumentValueWriter) {
        validatingSerializationRoot(value) {
            writeValue(value, IdentityHashMap(), 0, null, DecodePath("$"), writer)
        }
    }

    /**
     * 供 [InstantiationContext] 递归反序列化构造参数。
     */
    internal fun deserializeForInstantiator(node: Node, targetType: Type, path: String): Any? = deserializeValue(node, targetType, path)
}
