package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.csv.CsvMapper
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
@ConditionalOnProperty(
    prefix = "mingli.document.http",
    name = ["enabled"],
    havingValue = "true",
    matchIfMissing = true,
)
public open class DocumentCsvMapperAutoConfiguration {

    @Bean("documentCsvMapper")
    @ConditionalOnMissingBean(CsvMapper::class)
    public open fun documentCsvMapper(
        builders: ObjectProvider<DocumentBuilder>,
        configProperties: DocumentConfigProperties,
    ): CsvMapper = CsvMapper.builder().customizeAndBuild(configProperties, builders)

    @Bean
    public open fun csvWebMvcConfigurer(csvMapper: CsvMapper): WebMvcConfigurer = CsvWebMvcConfigurer(csvMapper)
}
