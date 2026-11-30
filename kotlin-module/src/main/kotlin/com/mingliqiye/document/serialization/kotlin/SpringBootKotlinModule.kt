package com.mingliqiye.document.serialization.kotlin

/**
 * Spring Boot 自动配置的 Kotlin 模块标记类。
 *
 * `spring-boot4` 的 `DocumentKotlinAutoConfiguration` 通过 `@ConditionalOnClass`
 * 检测本类是否存在，从而判断业务项目是否引入了 `kotlin-module`。
 *
 * 本类不承载运行逻辑，仅为自动配置提供稳定的类名锚点；业务代码不应直接使用。
 */
public class SpringBootKotlinModule
