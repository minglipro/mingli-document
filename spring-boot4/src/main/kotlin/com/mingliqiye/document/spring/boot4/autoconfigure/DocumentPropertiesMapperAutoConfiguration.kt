package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.properties.PropertiesMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentBuilder
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentConfigProperties
import com.mingliqiye.document.spring.boot4.autoconfigure.customizeAndBuild
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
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
@ConditionalOnProperty(
    prefix = "mingli.document.http",
    name = ["enabled"],
    havingValue = "true",
    matchIfMissing = true,
)
public open class DocumentPropertiesMapperAutoConfiguration {

    @Bean("documentPropertiesMapper")
    @ConditionalOnMissingBean(PropertiesMapper::class)
    public open fun documentPropertiesMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
    ): PropertiesMapper = PropertiesMapper.builder().customizeAndBuild(configProperties, builders)

    @Bean
    public open fun propertiesWebMvcConfigurer(propertiesMapper: PropertiesMapper): WebMvcConfigurer = PropertiesWebMvcConfigurer(propertiesMapper)
}
