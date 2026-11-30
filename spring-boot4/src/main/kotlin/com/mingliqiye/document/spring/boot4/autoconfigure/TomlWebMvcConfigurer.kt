package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.toml.TomlMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentHttpMessageConverter
import org.springframework.http.MediaType
import org.springframework.http.converter.HttpMessageConverters
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * TOML 转换器注册器。
 *
 * 把基于 [TomlMapper] 的 [DocumentHttpMessageConverter] 加入 Spring MVC。
 */
public open class TomlWebMvcConfigurer(private val tomlMapper: TomlMapper) : WebMvcConfigurer {

    override fun configureMessageConverters(builder: HttpMessageConverters.ServerBuilder) {
        builder.addCustomConverter(
            DocumentHttpMessageConverter(
                tomlMapper,
                MediaType.parseMediaType("application/toml"),
                MediaType.parseMediaType("text/toml"),
                MediaType.parseMediaType("application/x-toml"),
            ),
        )
    }
}
