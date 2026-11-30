package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.toml.TomlConfig
import com.mingliqiye.document.format.toml.TomlMapper
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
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
@ConditionalOnProperty(prefix = "document.config.toml", name = ["autoconfigure"], havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(DocumentTomlConfigProperties::class)
public open class DocumentTomlMapperAutoConfiguration {

    /**
     * 创建 TOML Mapper。
     *
     * @param builders 业务声明的 Builder 扩展
     * @param configProperties 通用配置
     * @param tomlProperties TOML 专属配置
     * @return TOML Mapper
     */
    @Bean("documentTomlMapper")
    @ConditionalOnMissingBean(TomlMapper::class)
    public open fun documentTomlMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
        tomlProperties: DocumentTomlConfigProperties,
    ): TomlMapper {
        val mapperConfig = TomlConfig.builder()
            .baseConfig(configProperties.toMapperConfig())
            .also(tomlProperties::applyTo)
            .build()
        val mapperBuilder = TomlMapper.builder().config(mapperConfig)
        for (customizer in builders.orderedStream().toList()) {
            customizer.customize(mapperBuilder, mapperConfig)
        }
        return mapperBuilder.build()
    }

    /**
     * 注册 TOML Web MVC 配置器。
     *
     * @param tomlMapper TOML Mapper
     * @return MVC 配置器
     */
    @Bean
    public open fun tomlWebMvcConfigurer(tomlMapper: TomlMapper): WebMvcConfigurer = TomlWebMvcConfigurer(tomlMapper)
}
