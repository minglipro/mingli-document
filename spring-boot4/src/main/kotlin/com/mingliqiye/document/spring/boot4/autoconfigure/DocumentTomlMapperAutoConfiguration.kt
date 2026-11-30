package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.toml.TomlMapper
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
 * Spring Boot 4 TOML Mapper 自动配置。
 *
 * 创建名为 `documentTomlMapper` 的 [TomlMapper] Bean，并注册
 * [TomlWebMvcConfigurer]。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.toml.TomlMapper"])
@ConditionalOnProperty(
    prefix = "mingli.document.http",
    name = ["enabled"],
    havingValue = "true",
    matchIfMissing = true,
)
public open class DocumentTomlMapperAutoConfiguration {

    @Bean("documentTomlMapper")
    @ConditionalOnMissingBean(TomlMapper::class)
    public open fun documentTomlMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
    ): TomlMapper = TomlMapper.builder().customizeAndBuild(configProperties, builders)

    @Bean
    public open fun tomlWebMvcConfigurer(tomlMapper: TomlMapper): WebMvcConfigurer = TomlWebMvcConfigurer(tomlMapper)
}
