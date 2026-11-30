package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.serialization.kotlin.addKotlinModule
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean

/**
 * Kotlin 类型支持自动配置。
 *
 * 当 classpath 上存在 `kotlin-module` 时，向所有文本格式 Mapper 注册
 * [com.mingliqiye.document.serialization.kotlin.kotlinModule]，
 * 使 data class、value class、Kotlin object 等类型无需手动配置。
 *
 * 该模块是可选依赖；未引入 `kotlin-module` 时自动配置不会生效。
 */
@AutoConfiguration
@ConditionalOnClass(name = ["com.mingliqiye.document.serialization.kotlin.SpringBootKotlinModule"])
@ConditionalOnProperty(prefix = "document.config.kotlin", name = ["autoconfigure"], havingValue = "true", matchIfMissing = true)
public open class DocumentKotlinAutoConfiguration {

    /**
     * 注册 Kotlin 类型支持模块。
     *
     * @return Mapper 扩展点
     */
    @Bean("documentKotlin")
    public open fun documentKotlin(): DocumentBuilder = DocumentBuilder { mapperBuilder, _ ->
        mapperBuilder.addKotlinModule()
    }
}
