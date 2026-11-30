package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.xml.XmlConfigBuilder
import com.mingliqiye.document.format.xml.XmlMixedContentPolicy
import com.mingliqiye.document.format.xml.XmlNamespaceMode
import com.mingliqiye.document.format.xml.XmlReadFeature
import com.mingliqiye.document.format.xml.XmlWriteFeature
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `document.config.xml.*` XML 专属配置。
 *
 * 未设置的选项保持 [com.mingliqiye.document.format.xml.XmlConfig] 的默认值。
 */
@ConfigurationProperties(prefix = "document.config.xml")
public open class DocumentXmlConfigProperties {

    /** 写出根元素名。 */
    public var rootName: String? = null

    /** 属性字段前缀；不设置时保持默认。 */
    public var attributePrefix: String? = null

    /** 是否启用属性模式。 */
    public var attributeMode: Boolean? = null

    /** 是否启用命名空间感知。 */
    public var namespaceAware: Boolean? = null

    /** 命名空间表示模式。 */
    public var namespaceMode: XmlNamespaceMode? = null

    /** 文本字段名。 */
    public var textKey: String? = null

    /** 数组元素字段名。 */
    public var itemsKey: String? = null

    /** 混合内容有序数组字段名。 */
    public var contentKey: String? = null

    /** 混合内容处理策略。 */
    public var mixedContentPolicy: XmlMixedContentPolicy? = null

    /** 最大嵌套深度。 */
    public var maxDepth: Int? = null

    /** 是否写出类型属性。 */
    public var typeAttributes: Boolean? = null

    /** 数组/集合是否默认使用 wrapper 元素。 */
    public var defaultUseWrapper: Boolean? = null

    /** 显式开启的 XML 读取特性。 */
    public var readFeatures: Set<XmlReadFeature>? = null

    /** 显式开启的 XML 写出特性。 */
    public var writeFeatures: Set<XmlWriteFeature>? = null

    /**
     * 应用到 XML 配置构建器。
     *
     * @param builder XML 配置构建器
     * @return 当前构建器
     */
    public fun applyTo(builder: XmlConfigBuilder): XmlConfigBuilder {
        rootName?.let(builder::rootName)
        attributePrefix?.let(builder::attributePrefix)
        attributeMode?.let(builder::attributeMode)
        namespaceAware?.let(builder::namespaceAware)
        namespaceMode?.let(builder::namespaceMode)
        textKey?.let(builder::textKey)
        itemsKey?.let(builder::itemsKey)
        contentKey?.let(builder::contentKey)
        mixedContentPolicy?.let(builder::mixedContentPolicy)
        maxDepth?.let(builder::maxDepth)
        typeAttributes?.let(builder::typeAttributes)
        defaultUseWrapper?.let(builder::defaultUseWrapper)
        readFeatures?.forEach { builder.enable(it) }
        writeFeatures?.forEach { builder.enable(it) }
        return builder
    }
}
