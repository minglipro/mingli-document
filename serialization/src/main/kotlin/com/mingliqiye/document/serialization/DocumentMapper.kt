package com.mingliqiye.document.serialization

import com.mingliqiye.document.annotation.DocumentCreator
import com.mingliqiye.document.annotation.DocumentName
import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.core.NullNode
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.Reader
import java.io.Writer
import java.lang.reflect.Type
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.IdentityHashMap

/**
 * Java 实体与 [Node] 树之间的通用映射器基类。
 *
 * 该模块只负责实体与树之间的转换，不绑定 JSON/YAML/XML；具体格式由
 * `format-json`、`format-yaml` 等模块提供 [DocumentMapper] 子类。
 *
 * 支持的 Java 类型：
 * - 基本类型及包装类型、String、枚举、BigDecimal、BigInteger
 * - 数组、Collection、Map
 * - 标准 Java Bean（public getter/setter、public 字段，或无参构造器）
 * - 通过 [com.mingliqiye.document.annotation.DocumentCreator] 标注构造器的不可变 Bean：
 *   按构造参数名（[DocumentName] 或 `-parameters` 保留的参数名）从文档取值，
 *   支持泛型、嵌套 Bean、集合、Map、可空与基本类型；构造参数与属性同名时，
 *   参数的 [DocumentName] 同时用于写出，保证读写字段名对称。
 * - 通过 [com.mingliqiye.document.annotation.DocumentBuilder] 静态工厂 + Builder 模式
 *   创建的不可变 Bean：没有 [com.mingliqiye.document.annotation.DocumentCreator] 构造器且
 *   没有无参构造器时，先调用静态工厂方法创建 Builder，按普通 Bean 规则填充 Builder，
 *   再调用 [com.mingliqiye.document.annotation.DocumentBuild] 标注的构建方法
 *   （未标注时回退到无参 `build()`）得到目标对象。
 * - Java record（运行在 JDK 16+ 时）：组件访问器（`name()` 形式）作为可读属性写出；
 *   反序列化优先使用 `@DocumentCreator` 构造器，没有标注时按 canonical constructor
 *   的组件顺序注入，组件名默认作为文档字段名（可用 [DocumentName] 覆盖）。
 * - 只读属性（没有 setter 且不是可写构造参数）：序列化正常写出；反序列化跳过该字段
 *   而不是当作未知字段报错；存在 canonical / [DocumentCreator] 构造器时按参数注入。
 * - 通过 [merge] 把文档树合并到已有对象，保留文档中没有出现的字段。
 * - 通过 [DocumentMapperConfig.beanValidator] 在根对象序列化入口与反序列化出口执行一次
 *   Bean 校验（嵌套对象与内部编解码器回调不会重复校验），校验失败抛
 *   [DocumentSerializationException]。
 * - 通过配置显式注册的多态基类/接口（字段声明为基类时写入/读取子类型信息）
 *
 * 优先使用 [com.mingliqiye.document.annotation.DocumentCreator] 构造器；没有标注的实体
 * 仍使用无参构造器 + setter；嵌套泛型属性需要通过 getter/setter 的泛型信息解析。
 *
 * 实现侧：本类直接继承 [DocumentMapperCore] 并实现 [DocumentMapperApi]，公开 API 的实现集中
 * 在本类；节点/Bean 编解码引擎按职责拆分到同包的 internal 扩展文件（清单见
 * [DocumentMapperCore] 的 KDoc），避免出现超大单文件。
 */
public abstract class DocumentMapper protected constructor(
    /** 格式名称，例如 json、yaml。 */
    formatName: String,
    parseText: (String) -> Node,
    writeText: (Node, Boolean) -> String,
    serializers: Map<Class<*>, DocumentBaseSerializer<*>>,
    deserializers: Map<Class<*>, DocumentBaseDeserializer<*>>,
    objectInstantiator: ObjectInstantiator?,
    propertyMetadataResolver: PropertyMetadataResolver?,
    config: DocumentMapperConfig,
    parseBytes: ((ByteArray) -> Node)? = null,
    writeBytes: ((Node, Boolean) -> ByteArray)? = null,
) : DocumentMapperCore(
    DocumentMapperComponents(
        formatName,
        parseText,
        writeText,
        serializers,
        deserializers,
        objectInstantiator,
        propertyMetadataResolver,
        config,
        parseBytes,
        writeBytes,
    ),
),
    DocumentMapperApi {

    /**
     * 创建不带文本编解码能力的映射器基类构造器。
     *
     * @param formatName 格式名称
     * @param parseText 文本解析函数
     * @param writeText 文本写出函数
     */
    protected constructor(
        formatName: String,
        parseText: (String) -> Node,
        writeText: (Node, Boolean) -> String,
    ) : this(formatName, parseText, writeText, emptyMap(), emptyMap(), null, null, DocumentMapperConfig.empty())

    /** 创建绑定目标类型（[Class]）的对象读取器。 */
    override fun <T> readerFor(targetType: Class<T>): DocumentObjectReader<T> = DocumentObjectReader(this, DocumentTypeReference.of(targetType))

    /** 创建绑定目标泛型类型的对象读取器。 */
    override fun <T> readerFor(targetType: DocumentTypeReference<T>): DocumentObjectReader<T> = DocumentObjectReader(this, targetType)

    /** 创建紧凑风格的对象写出器。 */
    override fun writer(): DocumentObjectWriter = DocumentObjectWriter(this, pretty = false)

    /** 创建格式化（pretty）风格的对象写出器。 */
    override fun writerWithDefaultPrettyPrinter(): DocumentObjectWriter = DocumentObjectWriter(this, pretty = true)

    // ---------------------------------------------------------------------------
    // 序列化：Java 对象 -> 文档树（DocumentMapperSerializeApi）
    // ---------------------------------------------------------------------------

    /**
     * 将 Java 对象序列化为文档树。
     *
     * [DocumentMapperConfig.writeReferences] 开启时按对象身份写出本地 `$ref`：
     * 同一对象只在首次出现处展开，再次出现时写出 `{"$ref":"#/首次路径"}`，循环引用
     * 也会以引用代替环形展开。关闭时保持原有循环检测行为。该能力只作用于
     * Node/[toNode] 路径，流式 [writeTo] 路径不参与引用写出。
     *
     * @param value Java 对象
     * @return 文档树
     * @throws DocumentSerializationException 序列化失败、存在循环引用或配置了
     * [DocumentMapperConfig.beanValidator] 且根对象校验失败时抛出
     */
    override fun toNode(value: Any?): Node = validatingSerializationRoot(value) {
        val references = if (mapperConfiguration.writeReferences) IdentityReferenceTracker() else null
        val node = serializeValue(value, IdentityHashMap(), 0, null, "$", references = references)
        NodeLimits.validate(node, mapperConfiguration.maxNodeDepth, mapperConfiguration.maxNodeCount, mapperConfiguration.maxStringLength)
        node
    }

    /** 将任意对象转换为文档树；等价于 [toNode]。 */
    override fun valueToTree(value: Any?): Node = toNode(value)

    // ---------------------------------------------------------------------------
    // 反序列化：文档树 -> Java 对象（DocumentMapperDeserializeApi）
    // ---------------------------------------------------------------------------

    /**
     * 将文档树反序列化为指定 Java 类型。
     *
     * @param node 文档树
     * @param targetType 目标类型
     * @return Java 对象
     * @throws DocumentSerializationException 反序列化失败或根对象校验失败时抛出
     */
    override fun <T> fromNode(node: Node, targetType: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return validatingDeserializationRoot {
            NodeLimits.validate(node, mapperConfiguration.maxNodeDepth, mapperConfiguration.maxNodeCount, mapperConfiguration.maxStringLength)
            val source = if (mapperConfiguration.resolveReferences) ReferenceResolver.resolve(node, mapperConfiguration.remoteReferenceResolver) else node
            deserializeValue(source, targetType, "$")
        } as T
    }

    /**
     * 将文档树反序列化为指定泛型类型。
     *
     * @param node 文档树
     * @param targetType 目标泛型类型，例如 List&lt;String&gt;
     * @return Java 对象
     * @throws DocumentSerializationException 反序列化失败或根对象校验失败时抛出
     */
    public fun fromNode(node: Node, targetType: Type): Any? = validatingDeserializationRoot {
        deserializeValue(node, targetType, "$")
    }

    /**
     * 将文档树反序列化为指定泛型类型。
     *
     * @param node 文档树
     * @param targetType 目标类型引用
     * @return Java 对象
     * @throws DocumentSerializationException 反序列化失败或根对象校验失败时抛出
     */
    override fun <T> fromNode(node: Node, targetType: DocumentTypeReference<T>): T {
        @Suppress("UNCHECKED_CAST")
        return validatingDeserializationRoot {
            NodeLimits.validate(node, mapperConfiguration.maxNodeDepth, mapperConfiguration.maxNodeCount, mapperConfiguration.maxStringLength)
            val source = if (mapperConfiguration.resolveReferences) ReferenceResolver.resolve(node, mapperConfiguration.remoteReferenceResolver) else node
            deserializeValue(source, targetType.type, "$")
        } as T
    }

    /**
     * 将任意对象转换为指定 Java 类型。
     *
     * @param source 源对象，可以是 Java 实体或 [Node]
     * @param destinationClass 目标类型
     * @return 目标对象
     */
    override fun <D> convert(source: Any?, destinationClass: Class<D>): D = fromNode(toNode(source), destinationClass)

    /**
     * 将任意对象转换为指定泛型类型。
     *
     * @param source 源对象，可以是 Java 实体或 [Node]
     * @param destinationType 目标类型引用
     * @return 目标对象
     */
    override fun <D> convert(source: Any?, destinationType: DocumentTypeReference<D>): D = fromNode(toNode(source), destinationType)

    /** 将文档树转换为指定 Java 类型；等价于 `fromNode(node, targetType)`。 */
    override fun <T> treeToValue(node: Node, targetType: Class<T>): T = fromNode(node, targetType)

    /** 将文档树转换为指定泛型类型；等价于 `fromNode(node, targetType)`。 */
    override fun <T> treeToValue(node: Node, targetType: DocumentTypeReference<T>): T = fromNode(node, targetType)

    /** 将覆盖文档合并到已有对象；等价于 `merge(toNode(overrides), target)`。 */
    override fun <T> updateValue(target: T, overrides: Any?): T = merge(toNode(overrides), target)

    /** 将任意对象转换为指定 Java 类型；等价于 [convert]。 */
    override fun <D> convertValue(source: Any?, destinationClass: Class<D>): D = convert(source, destinationClass)

    /** 将任意对象转换为指定泛型类型；等价于 [convert]。 */
    override fun <D> convertValue(source: Any?, destinationType: DocumentTypeReference<D>): D = convert(source, destinationType)

    /**
     * 把文档树合并到已有对象，文档中没有出现的字段保持目标对象的原值。
     *
     * 可变 Bean 就地修改并返回同一实例；不可变 Bean（record、
     * [com.mingliqiye.document.annotation.DocumentCreator] 构造器 Bean、
     * [com.mingliqiye.document.annotation.DocumentBuilder] Bean）通过
     * “已有对象序列化结果 + 文档字段覆盖”重建实例后返回，原实例不变。
     *
     * @param node 合并来源文档树，必须是对象节点
     * @param target 已存在的目标对象
     * @param policy 合并策略，默认 [MergePolicy.REPLACE]
     * @return 合并后的对象
     * @throws DocumentSerializationException 节点不是对象、目标为 `null`，
     *   或目标类型不支持合并时抛出
     */
    override fun <T> merge(node: Node, target: T, policy: MergePolicy): T {
        val instance: Any = target ?: throw DocumentSerializationException("Merge target must not be null")
        NodeLimits.validate(node, mapperConfiguration.maxNodeDepth, mapperConfiguration.maxNodeCount, mapperConfiguration.maxStringLength)
        val source = if (mapperConfiguration.resolveReferences) ReferenceResolver.resolve(node, mapperConfiguration.remoteReferenceResolver) else node
        @Suppress("UNCHECKED_CAST")
        return mergeValue(source, instance, instance.javaClass, DecodePath("$"), policy) as T
    }

    // ---------------------------------------------------------------------------
    // 文本 API：String / Reader（DocumentMapperTextApi）
    // ---------------------------------------------------------------------------

    /** 将文本解析为文档树；读取规则与 `parse` 一致，顶层 `null` 返回 [NullNode.INSTANCE]。 */
    override fun readTree(source: String): Node = parse(source, Any::class.java) as? Node ?: NullNode.INSTANCE

    /** 从字符流解析文档树；只支持文本格式。 */
    override fun readTree(reader: Reader): Node = parse(reader, Any::class.java) as? Node ?: NullNode.INSTANCE

    /** 将文档树写为文本；等价于 `format(node)`。 */
    override fun writeTree(node: Node): String = format(node)

    /** 将文本解析为 Java 实体；等价于 `parse(source, targetType)`。 */
    override fun <T> readValue(source: String, targetType: Class<T>): T = parse(source, targetType)

    /** 将文本解析为指定泛型类型。 */
    override fun <T> readValue(source: String, targetType: DocumentTypeReference<T>): T = parse(source, targetType)

    /** 从字符流解析 Java 实体；只支持文本格式。 */
    override fun <T> readValue(reader: Reader, targetType: Class<T>): T = parse(reader, targetType)

    /** 从字符流解析指定泛型类型；只支持文本格式。 */
    override fun <T> readValue(reader: Reader, targetType: DocumentTypeReference<T>): T = parse(reader, targetType)

    /** 将任意对象写为文本；等价于 [format]。 */
    override fun writeValueAsString(value: Any?): String = format(value)

    // ---------------------------------------------------------------------------
    // 字节流 API：ByteArray / InputStream / File / Path（DocumentMapperStreamApi）
    // ---------------------------------------------------------------------------

    /** 将字节数组解析为文档树；顶层 `null` 返回 [NullNode.INSTANCE]。 */
    override fun readTree(source: ByteArray): Node = parse(source, Any::class.java) as? Node ?: NullNode.INSTANCE

    /** 从文件解析文档树。 */
    override fun readTree(file: File): Node = parse(file, Any::class.java) as? Node ?: NullNode.INSTANCE

    /** 从路径解析文档树。 */
    override fun readTree(path: Path): Node = parse(path, Any::class.java) as? Node ?: NullNode.INSTANCE

    /** 从输入流解析文档树。 */
    override fun readTree(input: InputStream): Node = parse(input, Any::class.java) as? Node ?: NullNode.INSTANCE

    /** 将文档树写为字节数组；等价于 `formatBytes(node)`。 */
    override fun writeTreeAsBytes(node: Node): ByteArray = formatBytes(node)

    /** 将字节数组解析为 Java 实体。 */
    override fun <T> readValue(source: ByteArray, targetType: Class<T>): T = parse(source, targetType)

    /** 将字节数组解析为指定泛型类型。 */
    override fun <T> readValue(source: ByteArray, targetType: DocumentTypeReference<T>): T = parse(source, targetType)

    /** 从文件解析 Java 实体。 */
    override fun <T> readValue(file: File, targetType: Class<T>): T = parse(file, targetType)

    /** 从文件解析指定泛型类型。 */
    override fun <T> readValue(file: File, targetType: DocumentTypeReference<T>): T = parse(file, targetType)

    /** 从路径解析 Java 实体。 */
    override fun <T> readValue(path: Path, targetType: Class<T>): T = parse(path, targetType)

    /** 从路径解析指定泛型类型。 */
    override fun <T> readValue(path: Path, targetType: DocumentTypeReference<T>): T = parse(path, targetType)

    /** 从输入流解析 Java 实体。 */
    override fun <T> readValue(input: InputStream, targetType: Class<T>): T = parse(input, targetType)

    /** 从输入流解析指定泛型类型。 */
    override fun <T> readValue(input: InputStream, targetType: DocumentTypeReference<T>): T = parse(input, targetType)

    /** 将任意对象写为字节数组；等价于 [formatBytes]。 */
    override fun writeValueAsBytes(value: Any?): ByteArray = formatBytes(value)

    // ---------------------------------------------------------------------------
    // 格式化 API：文本、字节、文件、路径、输出流、字符流（DocumentMapperFormatApi）
    // ---------------------------------------------------------------------------

    /**
     * 将 Java 实体序列化为字节数组。
     *
     * @param value Java 实体
     * @return 二进制内容
     */
    override fun formatBytes(value: Any?): ByteArray {
        val writer = writeBytes
        if (writer != null) {
            return writer(toNode(value), false)
        }
        if (usesTextFormat) {
            return format(value).toByteArray(mapperConfiguration.fileCharset)
        }
        throw DocumentSerializationException("$formatName mapper does not support binary writing")
    }

    /**
     * 使用格式写出函数将 Java 实体序列化为文本。
     *
     * @param value Java 实体
     * @return 格式文本
     * @throws DocumentSerializationException 序列化失败时抛出
     */
    override fun format(value: Any?): String = writeText(toNode(value), false)

    /**
     * 使用格式写出函数将 Java 实体序列化为格式化文本。
     *
     * @param value Java 实体
     * @return 格式化文本
     * @throws DocumentSerializationException 序列化失败时抛出
     */
    override fun formatPretty(value: Any?): String = writeText(toNode(value), true)

    override fun format(value: Any?, file: File) {
        format(value, file.toPath())
    }

    override fun format(value: Any?, path: Path) {
        writeFile(path, outputBytes(value))
    }

    override fun format(value: Any?, output: OutputStream) {
        val streaming = createStreamingTokenWriter(output, prettyOutputEnabled())
        if (streaming != null) {
            writeTo(value, streaming)
            streaming.flush()
            output.flush()
            return
        }
        output.write(outputBytes(value))
        output.flush()
    }

    override fun format(value: Any?, writer: Writer) {
        if (!usesTextFormat) {
            throw DocumentSerializationException("$formatName mapper does not support character streams")
        }
        writer.write(format(value))
        writer.flush()
    }

    override fun formatPretty(value: Any?, file: File) {
        formatPretty(value, file.toPath())
    }

    override fun formatPretty(value: Any?, path: Path) {
        writeFile(path, prettyBytes(value))
    }

    override fun formatPretty(value: Any?, output: OutputStream) {
        val streaming = createStreamingTokenWriter(output, true)
        if (streaming != null) {
            writeTo(value, streaming)
            streaming.flush()
            output.flush()
            return
        }
        output.write(prettyBytes(value))
        output.flush()
    }

    override fun formatPretty(value: Any?, writer: Writer) {
        if (!usesTextFormat) {
            throw DocumentSerializationException("$formatName mapper does not support character streams")
        }
        writer.write(formatPretty(value))
        writer.flush()
    }

    private fun prettyBytes(value: Any?): ByteArray {
        if (!usesTextFormat) {
            throw DocumentSerializationException("$formatName mapper does not support pretty printing")
        }
        return formatPretty(value).toByteArray(mapperConfiguration.fileCharset)
    }

    private fun outputBytes(value: Any?): ByteArray = if (usesTextFormat) {
        format(value).toByteArray(mapperConfiguration.fileCharset)
    } else {
        formatBytes(value)
    }

    private fun writeFile(path: Path, bytes: ByteArray) {
        val absolute = path.toAbsolutePath()
        val parent = absolute.parent
        if (mapperConfiguration.createParentDirectories && parent != null) {
            Files.createDirectories(parent)
        }
        if (!mapperConfiguration.atomicFileWrite) {
            Files.write(path, bytes)
            return
        }
        val directory = parent ?: throw DocumentSerializationException("Cannot resolve parent directory for $path")
        val temporary = Files.createTempFile(directory, ".${absolute.fileName}.", ".tmp")
        try {
            Files.write(temporary, bytes)
            try {
                Files.move(temporary, absolute, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    // ---------------------------------------------------------------------------
    // 解析 API：文本、字节、文件、路径、输入流、字符流（DocumentMapperParseApi）
    // ---------------------------------------------------------------------------

    /**
     * 使用格式解析函数将文本解析为 Java 实体。
     *
     * @param source 格式文本
     * @param targetType 目标类型
     * @return Java 实体
     * @throws DocumentSerializationException 反序列化失败时抛出
     */
    override fun <T> parse(source: String, targetType: Class<T>): T {
        checkInputSize(source.length.toLong())
        createTextTokenReader(source)?.let { return fromTokens(it, targetType) }
        return fromNode(parseText(source), targetType)
    }

    /**
     * 使用格式解析函数将文本解析为指定泛型类型。
     *
     * @param source 格式文本
     * @param targetType 目标类型引用
     * @return Java 实体
     * @throws DocumentSerializationException 反序列化失败时抛出
     */
    override fun <T> parse(source: String, targetType: DocumentTypeReference<T>): T {
        checkInputSize(source.length.toLong())
        createTextTokenReader(source)?.let { return fromTokens(it, targetType) }
        return fromNode(parseText(source), targetType)
    }

    /**
     * 将字节数组解析为 Java 实体。
     *
     * @param source 二进制内容
     * @param targetType 目标类型
     * @return Java 实体
     */
    override fun <T> parse(source: ByteArray, targetType: Class<T>): T {
        checkInputSize(source.size.toLong())
        createTokenReader(source)?.let { return fromTokens(it, targetType) }
        parseBytes?.let { return fromNode(it(source), targetType) }
        if (usesTextFormat) {
            return parse(String(source, mapperConfiguration.fileCharset), targetType)
        }
        throw DocumentSerializationException("$formatName mapper does not support binary parsing")
    }

    /**
     * 将字节数组解析为指定泛型类型。
     *
     * @param source 二进制内容
     * @param targetType 目标类型引用
     * @return Java 实体
     */
    override fun <T> parse(source: ByteArray, targetType: DocumentTypeReference<T>): T {
        checkInputSize(source.size.toLong())
        createTokenReader(source)?.let { return fromTokens(it, targetType) }
        parseBytes?.let { return fromNode(it(source), targetType) }
        if (usesTextFormat) {
            return parse(String(source, mapperConfiguration.fileCharset), targetType)
        }
        throw DocumentSerializationException("$formatName mapper does not support binary parsing")
    }

    override fun <T> parse(file: File, targetType: Class<T>): T = parse(file.toPath(), targetType)

    override fun <T> parse(file: File, targetType: DocumentTypeReference<T>): T = parse(file.toPath(), targetType)

    override fun <T> parse(path: Path, targetType: Class<T>): T = parse(path, DocumentTypeReference.of(targetType))

    override fun <T> parse(path: Path, targetType: DocumentTypeReference<T>): T {
        checkInputSize(Files.size(path))
        return parseBytesOrText(Files.readAllBytes(path), targetType)
    }

    override fun <T> parse(input: InputStream, targetType: Class<T>): T = parse(input, DocumentTypeReference.of(targetType))

    override fun <T> parse(input: InputStream, targetType: DocumentTypeReference<T>): T {
        val bytes = input.readBytes()
        checkInputSize(bytes.size.toLong())
        return parseBytesOrText(bytes, targetType)
    }

    override fun <T> parse(reader: Reader, targetType: Class<T>): T = parse(reader, DocumentTypeReference.of(targetType))

    override fun <T> parse(reader: Reader, targetType: DocumentTypeReference<T>): T {
        if (!usesTextFormat) {
            throw DocumentSerializationException("$formatName mapper does not support character streams")
        }
        val source = reader.readText()
        checkInputSize(source.length.toLong())
        return parse(source, targetType)
    }

    private fun <T> parseBytesOrText(bytes: ByteArray, targetType: DocumentTypeReference<T>): T {
        checkInputSize(bytes.size.toLong())
        return if (usesTextFormat) {
            parse(String(bytes, mapperConfiguration.fileCharset), targetType)
        } else {
            parse(bytes, targetType)
        }
    }
}
