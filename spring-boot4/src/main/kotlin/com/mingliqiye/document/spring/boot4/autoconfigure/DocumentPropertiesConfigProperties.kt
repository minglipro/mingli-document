package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.properties.PropertiesConfigBuilder
import com.mingliqiye.document.format.properties.PropertiesReadFeature
import com.mingliqiye.document.format.properties.PropertiesWriteFeature
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `document.config.properties.*` Java Properties 专属配置。
 *
 * 未设置的选项保持 [com.mingliqiye.document.format.properties.PropertiesConfig]
 * 的默认值。
 */
@ConfigurationProperties(prefix = "document.config.properties")
public open class DocumentPropertiesConfigProperties {

    /** 逻辑路径分隔符。 */
    public var pathSeparator: String? = null

    /** 路径分隔符转义字符。 */
    public var pathSeparatorEscapeChar: Char? = null

    /** 数组起始下标。 */
    public var firstArrayOffset: Int? = null

    /** key/value 分隔符。 */
    public var keyValueSeparator: String? = null

    /** 行结束符。 */
    public var lineEnding: String? = null

    /** 行缩进。 */
    public var lineIndentation: String? = null

    /** 头部注释。 */
    public var header: String? = null

    /** key 前缀。 */
    public var prefix: String? = null

    /** 最大嵌套深度。 */
    public var maxDepth: Int? = null

    /** 显式开启的 Properties 读取特性。 */
    public var readFeatures: Set<PropertiesReadFeature>? = null

    /** 显式开启的 Properties 写出特性。 */
    public var writeFeatures: Set<PropertiesWriteFeature>? = null

    /**
     * 应用到 Properties 配置构建器。
     *
     * @param builder Properties 配置构建器
     * @return 当前构建器
     */
    public fun applyTo(builder: PropertiesConfigBuilder): PropertiesConfigBuilder {
        pathSeparator?.let(builder::pathSeparator)
        pathSeparatorEscapeChar?.let(builder::pathSeparatorEscapeChar)
        firstArrayOffset?.let(builder::firstArrayOffset)
        keyValueSeparator?.let(builder::keyValueSeparator)
        lineEnding?.let(builder::lineEnding)
        lineIndentation?.let(builder::lineIndentation)
        header?.let(builder::header)
        prefix?.let(builder::prefix)
        maxDepth?.let(builder::maxDepth)
        readFeatures?.forEach { builder.enable(it) }
        writeFeatures?.forEach { builder.enable(it) }
        return builder
    }
}
