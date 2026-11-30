package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.json.DuplicateKeyPolicy
import com.mingliqiye.document.format.json.JsonConfigBuilder
import com.mingliqiye.document.format.json.JsonReadFeature
import com.mingliqiye.document.format.json.JsonWriteFeature
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `document.config.json.*` JSON 专属配置。
 *
 * 未设置的选项保持 [com.mingliqiye.document.format.json.JsonConfig] 的默认值。
 */
@ConfigurationProperties(prefix = "document.config.json")
public open class DocumentJsonConfigProperties {

    /** `format()` 是否输出格式化 JSON。 */
    public var pretty: Boolean? = null

    /** 是否允许 JSONC 注释。 */
    public var allowComments: Boolean? = null

    /** 重复 key 处理策略。 */
    public var duplicateKeyPolicy: DuplicateKeyPolicy? = null

    /** 最大嵌套深度。 */
    public var maxDepth: Int? = null

    /** 显式开启的 JSON 读取特性。 */
    public var readFeatures: Set<JsonReadFeature>? = null

    /** 显式开启的 JSON 写出特性。 */
    public var writeFeatures: Set<JsonWriteFeature>? = null

    /**
     * 应用到 JSON 配置构建器。
     *
     * @param builder JSON 配置构建器
     * @return 当前构建器
     */
    public fun applyTo(builder: JsonConfigBuilder): JsonConfigBuilder {
        pretty?.let(builder::pretty)
        allowComments?.let(builder::allowComments)
        duplicateKeyPolicy?.let(builder::duplicateKeyPolicy)
        maxDepth?.let(builder::maxDepth)
        readFeatures?.forEach { builder.enable(it) }
        writeFeatures?.forEach { builder.enable(it) }
        return builder
    }
}
