package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.serialization.DocumentMapper
import com.mingliqiye.document.serialization.DocumentMapperBuilder
import org.springframework.beans.factory.ObjectProvider

/**
 * 按 Spring Boot 配置创建 Mapper 的共享逻辑。
 *
 * 先应用 `document.config.*` 生成的 [com.mingliqiye.document.serialization.DocumentMapperConfig]，
 * 再按 Ordered 顺序执行所有 [DocumentBuilder] 扩展，最后构建 Mapper。
 *
 * @param configProperties 通用 Mapper 配置
 * @param builders Builder 扩展
 * @return 构建完成的 Mapper
 */
internal fun <M : DocumentMapper> DocumentMapperBuilder<M>.customizeAndBuild(
    configProperties: DocumentConfigProperties,
    builders: ObjectProvider<DocumentBuilder>,
): M {
    val config = configProperties.toMapperConfig()
    config(config)
    for (customizer in builders.orderedStream().toList()) {
        customizer.customize(this, config)
    }
    return build()
}
