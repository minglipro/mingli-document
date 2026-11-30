package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.xml.XmlMapper
import com.mingliqiye.document.serialization.DocumentMapperBuilder
import com.mingliqiye.document.serialization.DocumentMapperConfig
import com.mingliqiye.document.spring.boot4.autoconfigure.xml.XmlWebMvcConfigurer
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Spring Boot 4 XML Mapper 自动配置。
 *
 * 创建名为 `documentXmlMapper` 的 [XmlMapper] Bean，并注册
 * [XmlWebMvcConfigurer] 把 XML 转换器加入 Spring MVC。
 *
 * 可通过 [DocumentBuilder] Bean 定制 Mapper Builder。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.xml.XmlMapper"])
@ConditionalOnProperty(prefix = "mingli.document.http", name = ["enabled"], havingValue = "true", matchIfMissing = true)
public open class DocumentXmlMapperAutoConfiguration {

    /**
     * 创建 XML Mapper。
     *
     * 如果应用中已存在 [XmlMapper] Bean，则跳过自动创建。
     *
     * @param builders 业务声明的 Builder 扩展
     * @return XML Mapper
     */
    @Bean("documentXmlMapper")
    @ConditionalOnMissingBean(XmlMapper::class)
    public open fun documentXmlMapper(builders: ObjectProvider<DocumentBuilder>): XmlMapper {
        val builderList = builders.orderedStream().toList()
        val mapperConfig = DocumentMapperConfig.empty()
        val mapperBuilder: DocumentMapperBuilder<*> = XmlMapper.builder().config(mapperConfig)
        for (builder in builderList) {
            builder.customize(mapperBuilder, mapperConfig)
        }
        return try {
            mapperBuilder.build() as XmlMapper
        } catch (e: ClassCastException) {
            throw ClassCastException("DocumentMapperBuilder is Not XmlMapperBuilder: ${e.message}")
        }
    }

    /**
     * 注册 XML Web MVC 配置器。
     *
     * @param xmlMapper XML Mapper
     * @return MVC 配置器
     */
    @Bean
    public open fun xmlWebMvcConfigurer(xmlMapper: XmlMapper): WebMvcConfigurer = XmlWebMvcConfigurer(xmlMapper)
}
