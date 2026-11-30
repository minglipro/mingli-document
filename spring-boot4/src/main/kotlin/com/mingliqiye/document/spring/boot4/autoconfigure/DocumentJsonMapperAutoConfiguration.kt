package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.json.JsonConfig
import com.mingliqiye.document.format.json.JsonMapper
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Spring Boot 4 JSON Mapper 自动配置。
 *
 * 创建名为 `documentJsonMapper` 的 [JsonMapper] Bean，并注册
 * [JsonWebMvcConfigurer] 把 JSON 转换器加入 Spring MVC。
 *
 * 通用配置来自 `document.config.*`，JSON 专属配置来自 `document.config.json.*`。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.json.JsonMapper"])
@ConditionalOnProperty(prefix = "document.config.json", name = ["autoconfigure"], havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(DocumentJsonConfigProperties::class)
public open class DocumentJsonMapperAutoConfiguration {

    /**
     * 创建 JSON Mapper。
     *
     * 如果应用中已存在 [JsonMapper] Bean，则跳过自动创建。
     *
     * @param builders 业务声明的 Builder 扩展
     * @param configProperties 通用配置
     * @param jsonProperties JSON 专属配置
     * @return JSON Mapper
     */
    @Bean("documentJsonMapper")
    @ConditionalOnMissingBean(JsonMapper::class)
    public open fun documentJsonMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
        jsonProperties: DocumentJsonConfigProperties,
    ): JsonMapper {
        val mapperConfig = JsonConfig.builder()
            .baseConfig(configProperties.toMapperConfig())
            .also(jsonProperties::applyTo)
            .build()
        val mapperBuilder = JsonMapper.builder().config(mapperConfig)
        for (customizer in builders.orderedStream().toList()) {
            customizer.customize(mapperBuilder, mapperConfig)
        }
        return mapperBuilder.build()
    }

    /**
     * 注册 JSON Web MVC 配置器。
     *
     * @param jsonMapper JSON Mapper
     * @return MVC 配置器
     */
    @Bean
    public open fun jsonWebMvcConfigurer(jsonMapper: JsonMapper): WebMvcConfigurer = JsonWebMvcConfigurer(jsonMapper)
}
