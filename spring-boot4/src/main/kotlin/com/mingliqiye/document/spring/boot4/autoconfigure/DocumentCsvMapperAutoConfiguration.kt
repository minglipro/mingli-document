package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.csv.CsvConfig
import com.mingliqiye.document.format.csv.CsvMapper
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Spring Boot 4 CSV Mapper 自动配置。
 *
 * 创建名为 `documentCsvMapper` 的 [CsvMapper] Bean，并注册
 * [CsvWebMvcConfigurer]。
 *
 * CSV 的列定义通常依赖业务 Schema；需要固定表头/列顺序时，自行声明
 * [CsvMapper] Bean，自动配置不会覆盖用户 Bean。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.format.csv.CsvMapper"])
@ConditionalOnProperty(prefix = "document.config.csv", name = ["autoconfigure"], havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(DocumentCsvConfigProperties::class)
public open class DocumentCsvMapperAutoConfiguration {

    /**
     * 创建 CSV Mapper。
     *
     * @param builders 业务声明的 Builder 扩展
     * @param configProperties 通用配置
     * @param csvProperties CSV 专属配置
     * @return CSV Mapper
     */
    @Bean("documentCsvMapper")
    @ConditionalOnMissingBean(CsvMapper::class)
    public open fun documentCsvMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
        csvProperties: DocumentCsvConfigProperties,
    ): CsvMapper {
        val mapperConfig = CsvConfig.builder()
            .baseConfig(configProperties.toMapperConfig())
            .also(csvProperties::applyTo)
            .build()
        val mapperBuilder = CsvMapper.builder().config(mapperConfig)
        for (customizer in builders.orderedStream().toList()) {
            customizer.customize(mapperBuilder, mapperConfig)
        }
        return mapperBuilder.build()
    }

    /**
     * 注册 CSV Web MVC 配置器。
     *
     * @param csvMapper CSV Mapper
     * @return MVC 配置器
     */
    @Bean
    public open fun csvWebMvcConfigurer(csvMapper: CsvMapper): WebMvcConfigurer = CsvWebMvcConfigurer(csvMapper)
}
