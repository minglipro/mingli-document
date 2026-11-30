package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.serialization.DocumentMapperBuilder
import com.mingliqiye.document.serialization.DocumentMapperConfig

/**
 * Spring Boot 中自定义 JSON / XML Mapper 的扩展点。
 *
 * 业务模块可以声明一个或多个 [DocumentBuilder] Bean，自动配置会按 Ordered 顺序
 * 把它们应用到 `JsonMapper` / `XmlMapper` 的 Builder 上。
 *
 * @see DocumentMapperBuilder
 * @see DocumentMapperConfig
 */
@FunctionalInterface
public fun interface DocumentBuilder {
    /**
     * 自定义 Mapper Builder。
     *
     * @param mapperBuilder 当前格式的 Mapper Builder；JSON/XML 自动配置各自传入对应 Builder
     * @param mapperConfig 创建 Mapper 时使用的配置快照
     */
    public fun customize(mapperBuilder: DocumentMapperBuilder<*>, mapperConfig: DocumentMapperConfig)
}
