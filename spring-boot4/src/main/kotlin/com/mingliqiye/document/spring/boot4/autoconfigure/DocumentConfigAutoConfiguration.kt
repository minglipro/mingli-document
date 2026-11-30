package com.mingliqiye.document.spring.boot4.autoconfigure

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.context.properties.EnableConfigurationProperties

/**
 * `document.config.*` 配置属性自动配置。
 *
 * 注册 [DocumentConfigProperties]，供 JSON/XML Mapper 自动配置创建
 * [com.mingliqiye.document.serialization.DocumentMapperConfig]。
 */
@AutoConfiguration
@EnableConfigurationProperties(DocumentConfigProperties::class)
public open class DocumentConfigAutoConfiguration
