package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.serialization.DocumentMapperBuilder
import com.mingliqiye.document.serialization.DocumentMapperConfig
import com.mingliqiye.document.spring.boot4.autoconfigure.json.JsonWebMvcConfigurer
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Spring Boot 4 JSON Mapper 自动配置。
 *
 * 创建名为 `documentJsonMapper` 的 [JsonMapper] Bean，并注册
 * [JsonWebMvcConfigurer] 把 JSON 转换器加入 Spring MVC。
 *
 * 可通过 [DocumentBuilder] Bean 定制 Mapper Builder。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.json.JsonMapper"])
@ConditionalOnProperty(prefix = "mingli.document.http", name = ["enabled"], havingValue = "true", matchIfMissing = true)
public open class DocumentJsonMapperAutoConfiguration {

    /**
     * 创建 JSON Mapper。
     *
     * 如果应用中已存在 [JsonMapper] Bean，则跳过自动创建。
     *
     * @param builders 业务声明的 Builder 扩展
     * @return JSON Mapper
     */
    @Bean("documentJsonMapper")
    @ConditionalOnMissingBean(JsonMapper::class)
    public open fun documentJsonMapper(builders: ObjectProvider<DocumentBuilder>): JsonMapper {
        val builderList = builders.orderedStream().toList()
        val mapperConfig = DocumentMapperConfig.empty()
        val mapperBuilder: DocumentMapperBuilder<*> = JsonMapper.builder().config(mapperConfig)
        for (builder in builderList) {
            builder.customize(mapperBuilder, mapperConfig)
        }
        return try {
            mapperBuilder.build() as JsonMapper
        } catch (e: ClassCastException) {
            throw ClassCastException("DocumentMapperBuilder is Not JsonMapperBuilder: ${e.message}")
        }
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
