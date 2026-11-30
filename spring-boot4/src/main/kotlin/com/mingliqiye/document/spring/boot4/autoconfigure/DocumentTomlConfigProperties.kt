package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.toml.TomlConfigBuilder
import com.mingliqiye.document.format.toml.TomlOrphanCommentPolicy
import com.mingliqiye.document.format.toml.TomlReadFeature
import com.mingliqiye.document.format.toml.TomlWriteFeature
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `document.config.toml.*` TOML 专属配置。
 *
 * 未设置的选项保持 [com.mingliqiye.document.format.toml.TomlConfig] 的默认值。
 */
@ConfigurationProperties(prefix = "document.config.toml")
public open class DocumentTomlConfigProperties {

    /** 最大嵌套深度。 */
    public var maxDepth: Int? = null

    /** 注释保留策略。 */
    public var orphanCommentPolicy: TomlOrphanCommentPolicy? = null

    /** 是否保留空行。 */
    public var preserveBlankLines: Boolean? = null

    /** 输出是否以换行结尾。 */
    public var trailingNewline: Boolean? = null

    /** 显式开启的 TOML 读取特性。 */
    public var readFeatures: Set<TomlReadFeature>? = null

    /** 显式开启的 TOML 写出特性。 */
    public var writeFeatures: Set<TomlWriteFeature>? = null

    /**
     * 应用到 TOML 配置构建器。
     *
     * @param builder TOML 配置构建器
     * @return 当前构建器
     */
    public fun applyTo(builder: TomlConfigBuilder): TomlConfigBuilder {
        maxDepth?.let(builder::maxDepth)
        orphanCommentPolicy?.let(builder::orphanCommentPolicy)
        preserveBlankLines?.let(builder::preserveBlankLines)
        trailingNewline?.let(builder::trailingNewline)
        readFeatures?.forEach { builder.enable(it) }
        writeFeatures?.forEach { builder.enable(it) }
        return builder
    }
}
