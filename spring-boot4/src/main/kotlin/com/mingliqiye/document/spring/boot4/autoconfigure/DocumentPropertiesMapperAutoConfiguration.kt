package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.properties.PropertiesConfig
import com.mingliqiye.document.format.properties.PropertiesMapper
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Spring Boot 4 Java Properties Mapper 自动配置。
 *
 * 创建名为 `documentPropertiesMapper` 的 [PropertiesMapper] Bean，并注册
 * [PropertiesWebMvcConfigurer]。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.properties.PropertiesMapper"])
@ConditionalOnProperty(prefix = "document.config.properties", name = ["autoconfigure"], havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(DocumentPropertiesConfigProperties::class)
public open class DocumentPropertiesMapperAutoConfiguration {

    /**
     * 创建 Properties Mapper。
     *
     * @param builders 业务声明的 Builder 扩展
     * @param configProperties 通用配置
     * @param propertiesProperties Properties 专属配置
     * @return Properties Mapper
     */
    @Bean("documentPropertiesMapper")
    @ConditionalOnMissingBean(PropertiesMapper::class)
    public open fun documentPropertiesMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
        propertiesProperties: DocumentPropertiesConfigProperties,
    ): PropertiesMapper {
        val mapperConfig = PropertiesConfig.builder()
            .baseConfig(configProperties.toMapperConfig())
            .also(propertiesProperties::applyTo)
            .build()
        val mapperBuilder = PropertiesMapper.builder().config(mapperConfig)
        for (customizer in builders.orderedStream().toList()) {
            customizer.customize(mapperBuilder, mapperConfig)
        }
        return mapperBuilder.build()
    }

    /**
     * 注册 Properties Web MVC 配置器。
     *
     * @param propertiesMapper Properties Mapper
     * @return MVC 配置器
     */
    @Bean
    public open fun propertiesWebMvcConfigurer(propertiesMapper: PropertiesMapper): WebMvcConfigurer = PropertiesWebMvcConfigurer(propertiesMapper)
}
