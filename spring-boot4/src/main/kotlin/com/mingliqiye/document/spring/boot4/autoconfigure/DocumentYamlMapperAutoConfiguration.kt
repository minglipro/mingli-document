package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.yaml.YamlMapper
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
 * Spring Boot 4 YAML Mapper 自动配置。
 *
 * 创建名为 `documentYamlMapper` 的 [YamlMapper] Bean，并注册
 * [YamlWebMvcConfigurer]。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.yaml.YamlMapper"])
@ConditionalOnProperty(
    prefix = "mingli.document.http",
    name = ["enabled"],
    havingValue = "true",
    matchIfMissing = true,
)
public open class DocumentYamlMapperAutoConfiguration {

    @Bean("documentYamlMapper")
    @ConditionalOnMissingBean(YamlMapper::class)
    public open fun documentYamlMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
    ): YamlMapper = YamlMapper.builder().customizeAndBuild(configProperties, builders)

    @Bean
    public open fun yamlWebMvcConfigurer(yamlMapper: YamlMapper): WebMvcConfigurer = YamlWebMvcConfigurer(yamlMapper)
}
