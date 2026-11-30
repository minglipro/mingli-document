package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.yaml.YamlConfig
import com.mingliqiye.document.format.yaml.YamlMapper
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Spring Boot 4 YAML Mapper 自动配置。
 *
 * 创建名为 `documentYamlMapper` 的 [YamlMapper] Bean，并注册
 * [YamlWebMvcConfigurer]。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.yaml.YamlMapper"])
@ConditionalOnProperty(prefix = "document.config.yaml", name = ["autoconfigure"], havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(DocumentYamlConfigProperties::class)
public open class DocumentYamlMapperAutoConfiguration {

    /**
     * 创建 YAML Mapper。
     *
     * @param builders 业务声明的 Builder 扩展
     * @param configProperties 通用配置
     * @param yamlProperties YAML 专属配置
     * @return YAML Mapper
     */
    @Bean("documentYamlMapper")
    @ConditionalOnMissingBean(YamlMapper::class)
    public open fun documentYamlMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
        yamlProperties: DocumentYamlConfigProperties,
    ): YamlMapper {
        val mapperConfig = YamlConfig.builder()
            .baseConfig(configProperties.toMapperConfig())
            .also(yamlProperties::applyTo)
            .build()
        val mapperBuilder = YamlMapper.builder().config(mapperConfig)
        for (customizer in builders.orderedStream().toList()) {
            customizer.customize(mapperBuilder, mapperConfig)
        }
        return mapperBuilder.build()
    }

    /**
     * 注册 YAML Web MVC 配置器。
     *
     * @param yamlMapper YAML Mapper
     * @return MVC 配置器
     */
    @Bean
    public open fun yamlWebMvcConfigurer(yamlMapper: YamlMapper): WebMvcConfigurer = YamlWebMvcConfigurer(yamlMapper)
}
