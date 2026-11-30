package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.yaml.YamlConfigBuilder
import com.mingliqiye.document.format.yaml.YamlFlowStyle
import com.mingliqiye.document.format.yaml.YamlReadFeature
import com.mingliqiye.document.format.yaml.YamlWriteFeature
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `document.config.yaml.*` YAML 专属配置。
 *
 * 未设置的选项保持 [com.mingliqiye.document.format.yaml.YamlConfig] 的默认值。
 */
@ConfigurationProperties(prefix = "document.config.yaml")
public open class DocumentYamlConfigProperties {

    /** 是否使用块格式输出。 */
    public var pretty: Boolean? = null

    /** 单文档非标量 alias 最大数量；`0` 表示默认。 */
    public var maxAliases: Int? = null

    /** 是否允许未知自定义 tag。 */
    public var allowCustomTags: Boolean? = null

    /** 是否允许重复 key。 */
    public var allowDuplicateKeys: Boolean? = null

    /** 单文档 code point 上限；`0` 表示不限制。 */
    public var codePointLimit: Int? = null

    /** 输出缩进。 */
    public var indent: Int? = null

    /** 输出行宽；`0` 表示默认。 */
    public var lineWidth: Int? = null

    /** 是否允许非 ASCII 字符。 */
    public var allowUnicode: Boolean? = null

    /** 是否显式输出文档结束标记。 */
    public var explicitEnd: Boolean? = null

    /** 默认 flow style；不设置保持默认。 */
    public var defaultFlowStyle: YamlFlowStyle? = null

    /** 显式开启的 YAML 读取特性。 */
    public var readFeatures: Set<YamlReadFeature>? = null

    /** 显式开启的 YAML 写出特性。 */
    public var writeFeatures: Set<YamlWriteFeature>? = null

    /**
     * 应用到 YAML 配置构建器。
     *
     * @param builder YAML 配置构建器
     * @return 当前构建器
     */
    public fun applyTo(builder: YamlConfigBuilder): YamlConfigBuilder {
        pretty?.let(builder::pretty)
        maxAliases?.let(builder::maxAliases)
        allowCustomTags?.let(builder::allowCustomTags)
        allowDuplicateKeys?.let(builder::allowDuplicateKeys)
        codePointLimit?.let(builder::codePointLimit)
        indent?.let(builder::indent)
        lineWidth?.let(builder::lineWidth)
        allowUnicode?.let(builder::allowUnicode)
        explicitEnd?.let(builder::explicitEnd)
        defaultFlowStyle?.let(builder::defaultFlowStyle)
        readFeatures?.forEach { builder.enable(it) }
        writeFeatures?.forEach { builder.enable(it) }
        return builder
    }
}
