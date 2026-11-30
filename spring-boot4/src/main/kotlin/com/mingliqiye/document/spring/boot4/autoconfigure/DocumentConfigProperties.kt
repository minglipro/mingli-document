package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.serialization.DeserializationFeature
import com.mingliqiye.document.serialization.DocumentMapperConfig
import com.mingliqiye.document.serialization.MissingFieldPolicy
import com.mingliqiye.document.serialization.PropertyNamingStrategy
import org.springframework.boot.context.properties.ConfigurationProperties
import java.nio.charset.Charset

/**
 * `document.config.*` Spring Boot 配置项。
 *
 * 用于创建全部文本格式 Mapper 共用的 [DocumentMapperConfig]：
 *
 * ```yaml
 * document:
 *   config:
 *     missing-field-policy: keep-default
 *     fail-on-unknown-fields: false
 *     write-nulls: true
 *     naming-strategy: snake_case
 * ```
 *
 * 字段级转换器、多态子类型、远程引用解析器等无法通过 YAML 表达的配置，
 * 继续通过 [DocumentBuilder] 扩展点设置。
 *
 * JSON / XML / YAML / TOML / CSV / Properties 自动配置都会读取本配置。
 */
@ConfigurationProperties(prefix = "document.config")
public open class DocumentConfigProperties {

    /** 缺少字段时的处理策略，默认 `KEEP_DEFAULT`。 */
    public var missingFieldPolicy: MissingFieldPolicy = MissingFieldPolicy.KEEP_DEFAULT

    /** 遇到未知字段时是否抛出异常，默认 `false`。 */
    public var failOnUnknownFields: Boolean = false

    /** Bean 字段为 null 时是否写出，默认 `true`。 */
    public var writeNulls: Boolean = true

    /** 未标注 `@DocumentName` 时的字段命名策略，默认 `AS_IS`。 */
    public var namingStrategy: PropertyNamingStrategy = PropertyNamingStrategy.AS_IS

    /** 文本文件/流读写字符集，默认 UTF-8。 */
    public var fileCharset: Charset = Charsets.UTF_8

    /** 写文件时是否使用临时文件 + 原子替换，默认 `false`。 */
    public var atomicFileWrite: Boolean = false

    /** 写文件时是否自动创建父目录，默认 `false`。 */
    public var createParentDirectories: Boolean = false

    /** 单次输入最大字节数；`0` 表示不限制。 */
    public var maxInputSize: Long = 0L

    /** Node 树中单个字符串最大长度；`0` 表示不限制。 */
    public var maxStringLength: Int = 0

    /** Node 树最大深度；`0` 表示不限制。 */
    public var maxNodeDepth: Int = 0

    /** Node 树最大节点数；`0` 表示不限制。 */
    public var maxNodeCount: Long = 0L

    /** 是否在反序列化前解析本地 `$ref`，默认 `false`。 */
    public var resolveReferences: Boolean = false

    /** 是否在序列化时按对象身份写出本地 `$ref`，默认 `false`。 */
    public var writeReferences: Boolean = false

    /** 显式开启的反序列化特性，默认空集合。 */
    public var deserializationFeatures: Set<DeserializationFeature> = emptySet()

    /**
     * 转换为 Mapper 配置。
     *
     * 每次调用都会创建新的 [DocumentMapperConfig]。
     *
     * @return Mapper 配置
     */
    public fun toMapperConfig(): DocumentMapperConfig {
        val builder = DocumentMapperConfig.builder()
            .missingFieldPolicy(missingFieldPolicy)
            .failOnUnknownFields(failOnUnknownFields)
            .writeNulls(writeNulls)
            .namingStrategy(namingStrategy)
            .fileCharset(fileCharset)
            .atomicFileWrite(atomicFileWrite)
            .createParentDirectories(createParentDirectories)
            .maxInputSize(maxInputSize)
            .maxStringLength(maxStringLength)
            .maxNodeDepth(maxNodeDepth)
            .maxNodeCount(maxNodeCount)
            .resolveReferences(resolveReferences)
            .writeReferences(writeReferences)
        for (feature in deserializationFeatures) {
            builder.enable(feature)
        }
        return builder.build()
    }
}
