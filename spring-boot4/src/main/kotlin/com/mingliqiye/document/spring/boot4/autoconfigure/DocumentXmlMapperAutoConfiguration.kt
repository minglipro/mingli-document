package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.xml.XmlConfig
import com.mingliqiye.document.format.xml.XmlMapper
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Spring Boot 4 XML Mapper 自动配置。
 *
 * 创建名为 `documentXmlMapper` 的 [XmlMapper] Bean，并注册
 * [XmlWebMvcConfigurer] 把 XML 转换器加入 Spring MVC。
 *
 * 通用配置来自 `document.config.*`，XML 专属配置来自 `document.config.xml.*`。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.xml.XmlMapper"])
@ConditionalOnProperty(prefix = "document.config.xml", name = ["autoconfigure"], havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(DocumentXmlConfigProperties::class)
public open class DocumentXmlMapperAutoConfiguration {

    /**
     * 创建 XML Mapper。
     *
     * 如果应用中已存在 [XmlMapper] Bean，则跳过自动创建。
     *
     * @param builders 业务声明的 Builder 扩展
     * @param configProperties 通用配置
     * @param xmlProperties XML 专属配置
     * @return XML Mapper
     */
    @Bean("documentXmlMapper")
    @ConditionalOnMissingBean(XmlMapper::class)
    public open fun documentXmlMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
        xmlProperties: DocumentXmlConfigProperties,
    ): XmlMapper {
        val mapperConfig = XmlConfig.builder()
            .baseConfig(configProperties.toMapperConfig())
            .also(xmlProperties::applyTo)
            .build()
        val mapperBuilder = XmlMapper.builder().config(mapperConfig)
        for (customizer in builders.orderedStream().toList()) {
            customizer.customize(mapperBuilder, mapperConfig)
        }
        return mapperBuilder.build()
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
