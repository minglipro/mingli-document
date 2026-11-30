package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.csv.CsvConfigBuilder
import com.mingliqiye.document.format.csv.CsvNestedMode
import com.mingliqiye.document.format.csv.CsvReadFeature
import com.mingliqiye.document.format.csv.CsvWriteFeature
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `document.config.csv.*` CSV 专属配置。
 *
 * 未设置的选项保持 [com.mingliqiye.document.format.csv.CsvConfig] 的默认值。
 *
 * `CsvSchema` 是复杂对象，不通过本类绑定；需要固定 Schema 时自行声明
 * `CsvMapper` Bean。
 */
@ConfigurationProperties(prefix = "document.config.csv")
public open class DocumentCsvConfigProperties {

    /** 字段分隔符。 */
    public var delimiter: Char? = null

    /** 是否使用表头。 */
    public var header: Boolean? = null

    /** 嵌套单元格模式。 */
    public var nestedMode: CsvNestedMode? = null

    /** 最大嵌套深度。 */
    public var maxDepth: Int? = null

    /** 显式开启的 CSV 读取特性。 */
    public var readFeatures: Set<CsvReadFeature>? = null

    /** 显式开启的 CSV 写出特性。 */
    public var writeFeatures: Set<CsvWriteFeature>? = null

    /**
     * 应用到 CSV 配置构建器。
     *
     * @param builder CSV 配置构建器
     * @return 当前构建器
     */
    public fun applyTo(builder: CsvConfigBuilder): CsvConfigBuilder {
        delimiter?.let(builder::delimiter)
        header?.let(builder::header)
        nestedMode?.let(builder::nestedMode)
        maxDepth?.let(builder::maxDepth)
        readFeatures?.forEach { builder.enable(it) }
        writeFeatures?.forEach { builder.enable(it) }
        return builder
    }
}
